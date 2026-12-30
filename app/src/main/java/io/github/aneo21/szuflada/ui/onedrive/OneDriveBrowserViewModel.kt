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
 */
package io.github.aneo21.szuflada.ui.onedrive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.onedrive.DriveItem
import io.github.aneo21.szuflada.onedrive.GraphClient
import io.github.aneo21.szuflada.onedrive.OneDriveAccount
import io.github.aneo21.szuflada.onedrive.OneDriveAuth
import io.github.aneo21.szuflada.offline.OfflineRepository
import io.github.aneo21.szuflada.offline.OfflineState
import io.github.aneo21.szuflada.onedrive.toTrack
import io.github.aneo21.szuflada.playback.PlaybackConnection
import io.github.aneo21.szuflada.playback.toMediaItem
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A folder on the path from the drive root. The root has a null [id]. */
data class Folder(val id: String?, val name: String)

data class BrowserState(
    val path: List<Folder> = listOf(Folder(null, "")),
    val items: List<DriveItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class OneDriveBrowserViewModel @Inject constructor(
    private val auth: OneDriveAuth,
    private val graph: GraphClient,
    private val repository: LibraryRepository,
    private val playbackConnection: PlaybackConnection,
    private val offlineRepository: OfflineRepository,
) : ViewModel() {

    val offline: StateFlow<Map<String, OfflineState>> = offlineRepository.states

    val account: StateFlow<OneDriveAccount> = auth.account

    private val _state = MutableStateFlow(BrowserState())
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching { auth.initialize() }.onFailure { error -> fail(error) }
            auth.account.collect { account ->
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
            val tracks = repository.saveTracks(audio.map { it.toTrack() })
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
            offlineRepository.download(repository.saveTracks(listOf(item.toTrack())))
        }
    }

    /** Downloads every audio file in the folder that is open now. */
    fun downloadHere() {
        val audio = _state.value.items.filter { it.isAudio }
        viewModelScope.launch {
            offlineRepository.download(repository.saveTracks(audio.map { it.toTrack() }))
        }
    }

    /** Downloads the audio files directly inside [folder]. */
    fun downloadFolder(folder: DriveItem) {
        viewModelScope.launch {
            try {
                val audio = graph.listChildren(folder.id).filter { it.isAudio }
                offlineRepository.download(repository.saveTracks(audio.map { it.toTrack() }))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    fun removeOffline(item: DriveItem) = offlineRepository.remove(item.id)

    private fun load(folderId: String?) {
        loadJob?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val items = graph.listChildren(folderId)
                    .filter { it.isFolder || it.isAudio }
                    .sortedWith(compareByDescending<DriveItem> { it.isFolder }.thenBy { it.name.lowercase() })
                _state.update { it.copy(items = items, loading = false) }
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