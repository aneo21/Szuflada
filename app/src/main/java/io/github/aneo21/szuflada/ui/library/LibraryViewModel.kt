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
package io.github.aneo21.szuflada.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.AlbumSummary
import io.github.aneo21.szuflada.data.ArtistSummary
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.PlaylistEntity
import io.github.aneo21.szuflada.data.PlaylistEntry
import io.github.aneo21.szuflada.data.PlaylistRepository
import io.github.aneo21.szuflada.data.PlaylistSummary
import io.github.aneo21.szuflada.data.TrackEntity
import io.github.aneo21.szuflada.playback.PlaybackConnection
import io.github.aneo21.szuflada.playback.toMediaItem
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** An album or artist opened from the library, shown as a list of its tracks. */
sealed interface LibrarySelection {
    val title: String

    data class Album(override val title: String) : LibrarySelection

    data class Artist(override val title: String) : LibrarySelection

    data class Playlist(val id: Long, override val title: String) : LibrarySelection
}

/** What "Add to playlist" was chosen for. */
sealed interface AddTarget {
    data class Tracks(val tracks: List<TrackEntity>) : AddTarget

    data class Album(val name: String) : AddTarget

    data class Artist(val name: String) : AddTarget
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: LibraryRepository,
    private val playbackConnection: PlaybackConnection,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    val query = MutableStateFlow("")
    val selection = MutableStateFlow<LibrarySelection?>(null)

    /** Index of the selected library tab. Kept here so it survives opening an album. */
    val tab = MutableStateFlow(0)

    val tracks: StateFlow<List<TrackEntity>> = query
        .flatMapLatest { repository.search(it) }
        .asState(emptyList())

    val albums: StateFlow<List<AlbumSummary>> = query
        .flatMapLatest { repository.searchAlbums(it) }
        .asState(emptyList())

    val artists: StateFlow<List<ArtistSummary>> = query
        .flatMapLatest { repository.searchArtists(it) }
        .asState(emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = query
        .flatMapLatest { playlistRepository.search(it) }
        .asState(emptyList())

    /** All playlists, for the "Add to playlist" choice. */
    val allPlaylists: StateFlow<List<PlaylistEntity>> = playlistRepository.all().asState(emptyList())

    /** Tracks of the open playlist with their place ids, so one copy of a repeated track can be removed. */
    val playlistEntries: StateFlow<List<PlaylistEntry>> = selection
        .flatMapLatest { if (it is LibrarySelection.Playlist) playlistRepository.entries(it.id) else flowOf(emptyList()) }
        .asState(emptyList())

    val selectionTracks: StateFlow<List<TrackEntity>> = selection
        .flatMapLatest {
            when (it) {
                is LibrarySelection.Album -> repository.tracksOfAlbum(it.title)
                is LibrarySelection.Artist -> repository.tracksOfArtist(it.title)
                is LibrarySelection.Playlist -> playlistRepository.entries(it.id).map { entries -> entries.map { e -> e.track } }
                null -> flowOf(emptyList())
            }
        }
        .asState(emptyList())

    /** Set while the "Add to playlist" choice is shown. */
    val addTarget = MutableStateFlow<AddTarget?>(null)

    fun requestAddToPlaylist(target: AddTarget) {
        addTarget.value = target
    }

    fun cancelAddToPlaylist() {
        addTarget.value = null
    }

    /** Adds what was chosen to [playlistId], or to a new playlist named [newName]. */
    fun addToPlaylist(playlistId: Long?, newName: String? = null) {
        val target = addTarget.value ?: return
        addTarget.value = null
        viewModelScope.launch {
            val ids = tracksOf(target).map { it.id }
            when {
                playlistId != null -> playlistRepository.add(playlistId, ids)
                !newName.isNullOrBlank() -> playlistRepository.create(newName, ids)
            }
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { playlistRepository.create(name) }
    }

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch { playlistRepository.rename(id, name) }
        val current = selection.value
        if (current is LibrarySelection.Playlist && current.id == id) selection.value = current.copy(title = name)
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { playlistRepository.delete(id) }
        if ((selection.value as? LibrarySelection.Playlist)?.id == id) closeSelection()
    }

    fun removeFromPlaylist(entry: PlaylistEntry) {
        viewModelScope.launch { playlistRepository.removeEntry(entry.itemId) }
    }

    /** Saves the order the user dragged the playlist into. */
    fun savePlaylistOrder(entries: List<PlaylistEntry>) {
        viewModelScope.launch { playlistRepository.reorder(entries.map { it.itemId }) }
    }

    fun enqueuePlaylist(id: Long, playNext: Boolean) {
        viewModelScope.launch { enqueue(playlistRepository.tracksOf(id), playNext) }
    }

    private suspend fun tracksOf(target: AddTarget): List<TrackEntity> = when (target) {
        is AddTarget.Tracks -> target.tracks
        is AddTarget.Album -> repository.tracksOfAlbum(target.name).first()
        is AddTarget.Artist -> repository.tracksOfArtist(target.name).first()
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun open(value: LibrarySelection) {
        selection.value = value
    }

    fun closeSelection() {
        selection.value = null
    }

    fun refresh() {
        viewModelScope.launch { repository.refreshLocal() }
    }

    fun enqueue(tracks: List<TrackEntity>, playNext: Boolean) {
        playbackConnection.enqueue(tracks, playNext)
    }

    fun enqueueAlbum(name: String, playNext: Boolean) {
        viewModelScope.launch { enqueue(repository.tracksOfAlbum(name).first(), playNext) }
    }

    fun enqueueArtist(name: String, playNext: Boolean) {
        viewModelScope.launch { enqueue(repository.tracksOfArtist(name).first(), playNext) }
    }

    /** Queues [tracks] and starts playing from [index]. */
    fun play(tracks: List<TrackEntity>, index: Int) {
        val controller = playbackConnection.controller.value ?: return
        if (index !in tracks.indices) return
        controller.setMediaItems(tracks.map { it.toMediaItem() }, index, 0)
        controller.prepare()
        controller.play()
    }

    private fun <T> Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}