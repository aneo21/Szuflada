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
package io.github.aneo21.szuflada.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.AlbumSummary
import io.github.aneo21.szuflada.data.ArtistSummary
import io.github.aneo21.szuflada.data.LibraryRepository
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** An album or artist opened from the library, shown as a list of its tracks. */
sealed interface LibrarySelection {
    val title: String

    data class Album(override val title: String) : LibrarySelection

    data class Artist(override val title: String) : LibrarySelection
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: LibraryRepository,
    private val playbackConnection: PlaybackConnection,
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

    val selectionTracks: StateFlow<List<TrackEntity>> = selection
        .flatMapLatest {
            when (it) {
                is LibrarySelection.Album -> repository.tracksOfAlbum(it.title)
                is LibrarySelection.Artist -> repository.tracksOfArtist(it.title)
                null -> flowOf(emptyList())
            }
        }
        .asState(emptyList())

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