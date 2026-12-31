/*
 * Szuflada - an MP3 player for local files and OneDrive.
 * Copyright (C) 2026 aneo21
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Additional permission under GNU GPL version 3 section 7
 *
 * If you modify this Program, or any covered work, by linking or combining it
 * with the Google Play services libraries (com.google.android.gms and
 * com.google.android.libraries.identity.googleid) or the Microsoft Display Mask
 * library (com.microsoft.device.display:display-mask), as used by the Microsoft
 * Authentication Library (MSAL), or with modified versions of those libraries,
 * containing parts covered by the terms of their respective licenses, the
 * licensors of this Program grant you additional permission to convey the
 * resulting work.
 */
package io.github.aneo21.szuflada.ui.onedrive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.OneDriveFolder
import io.github.aneo21.szuflada.data.SettingsRepository
import io.github.aneo21.szuflada.onedrive.DriveItem
import io.github.aneo21.szuflada.onedrive.GraphClient
import io.github.aneo21.szuflada.onedrive.OneDriveAccount
import io.github.aneo21.szuflada.onedrive.OneDriveAuth
import io.github.aneo21.szuflada.offline.FolderOffline
import io.github.aneo21.szuflada.offline.OfflineRepository
import io.github.aneo21.szuflada.offline.OfflineState
import io.github.aneo21.szuflada.offline.aggregateOffline
import io.github.aneo21.szuflada.onedrive.pickCover
import io.github.aneo21.szuflada.onedrive.toTrack
import io.github.aneo21.szuflada.playback.PlaybackConnection
import io.github.aneo21.szuflada.playback.toMediaItem
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A folder on the path from the drive root. The root has a null [id]. */
data class Folder(val id: String?, val name: String)

data class BrowserState(
    val path: List<Folder> = listOf(Folder(null, "")),
    val items: List<DriveItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    /** Image in the open folder used as the cover of its tracks. */
    val coverId: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OneDriveBrowserViewModel @Inject constructor(
    private val auth: OneDriveAuth,
    private val graph: GraphClient,
    private val repository: LibraryRepository,
    private val playbackConnection: PlaybackConnection,
    private val offlineRepository: OfflineRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    /** Folders chosen for the library. When there are any, the top level shows only them. */
    private var libraryFolders: List<OneDriveFolder> = emptyList()

    private val _state = MutableStateFlow(BrowserState())
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    val offline: StateFlow<Map<String, OfflineState>> = offlineRepository.states

    private val preparing = MutableStateFlow<Set<String>>(emptySet())

    private val folderMembers: Flow<Map<String, Set<String>>> = _state
        .map { state -> state.items.filter { it.isFolder }.map { it.id } }
        .distinctUntilChanged()
        .flatMapLatest { ids -> if (ids.isEmpty()) flowOf(emptyMap()) else repository.observeFolderMembers(ids) }

    /** Download state of the folder rows. Folders that are idle are missing from the map. */
    val folderOffline: StateFlow<Map<String, FolderOffline>> = combine(offline, folderMembers, preparing) {
            states, members, loading ->
        buildMap {
            loading.forEach { put(it, FolderOffline.Preparing) }
            members.forEach { (folderId, ids) ->
                aggregateOffline(ids, states)?.let { put(folderId, it) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val account: StateFlow<OneDriveAccount> = auth.account

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching { auth.initialize() }.onFailure { error -> fail(error) }
            combine(auth.account, settings.oneDriveFolders) { account, folders -> account to folders }
                .collect { (account, folders) ->
                    libraryFolders = folders
                    if (account is OneDriveAccount.SignedIn) {
                        _state.value = BrowserState()
                        load(null)
                    } else {
                        loadJob?.cancel()
                        _state.value = BrowserState()
                    }
                }
        }
    }

    fun open(folder: DriveItem) {
        val entry = Folder(folder.id, folder.name)
        _state.update { it.copy(path = it.path + entry, items = emptyList()) }
        load(entry.id)
    }

    /** Goes one folder up. Returns false when already at the root. */
    fun up(): Boolean {
        val path = _state.value.path
        if (path.size <= 1) return false
        val parent = path.dropLast(1)
        _state.update { it.copy(path = parent, items = emptyList()) }
        load(parent.last().id)
        return true
    }

    fun retry() = load(_state.value.path.last().id)

    /** Plays [item] and queues the other audio files of the same folder after it. */
    fun play(item: DriveItem) {
        val audio = _state.value.items.filter { it.isAudio }
        viewModelScope.launch {
            val tracks = repository.saveTracks(audio.map { it.toTrack(_state.value.coverId) })
            val index = tracks.indexOfFirst { it.sourceId == item.id }
            val controller = playbackConnection.controller.value
            if (index < 0 || controller == null) return@launch
            controller.setMediaItems(tracks.map { it.toMediaItem() }, index, 0)
            controller.prepare()
            controller.play()
        }
    }

    fun download(item: DriveItem) {
        viewModelScope.launch {
            offlineRepository.download(repository.saveTracks(listOf(item.toTrack(_state.value.coverId))))
        }
    }

    /** Downloads every audio file in the folder that is open now. */
    fun downloadHere() {
        val audio = _state.value.items.filter { it.isAudio }
        viewModelScope.launch {
            offlineRepository.download(repository.saveTracks(audio.map { it.toTrack(_state.value.coverId) }))
        }
    }

    /** Downloads the audio files directly inside [folder]. */
    fun downloadFolder(folder: DriveItem) {
        val known = folderOffline.value[folder.id]
        if (known != null) return
        preparing.update { it + folder.id }
        viewModelScope.launch {
            try {
                val children = graph.listChildren(folder.id)
                val cover = pickCover(children)?.id
                val audio = children.filter { it.isAudio }
                repository.saveFolderMembers(folder.id, audio.map { item -> item.id })
                offlineRepository.download(repository.saveTracks(audio.map { it.toTrack(_state.value.coverId) }))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            } finally {
                preparing.update { it - folder.id }
            }
        }
    }

    fun removeOffline(item: DriveItem) = offlineRepository.remove(item.id)

    private fun load(folderId: String?) {
        loadJob?.cancel()
        if (folderId == null && libraryFolders.isNotEmpty()) {
            // The top level lists the library folders; their content comes from OneDrive as usual.
            val items = libraryFolders.map {
                DriveItem(it.id, it.name, isFolder = true, isAudio = false, title = null, artist = null,
                    album = null, durationMs = 0, trackNumber = 0)
            }.sortedBy { it.name.lowercase() }
            _state.update { it.copy(items = items, loading = false, error = null, coverId = null) }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val all = graph.listChildren(folderId)
                val coverId = pickCover(all)?.id
                val items = all
                    .filter { it.isFolder || it.isAudio }
                    .sortedWith(compareByDescending<DriveItem> { it.isFolder }.thenBy { it.name.lowercase() })
                _state.update { it.copy(items = items, loading = false, coverId = coverId) }
                folderId?.let { repository.saveFolderMembers(it, items.filter { item -> item.isAudio }.map { item -> item.id }) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    private fun fail(error: Throwable) {
        _state.update { it.copy(loading = false, error = error.message ?: error.toString()) }
    }
}