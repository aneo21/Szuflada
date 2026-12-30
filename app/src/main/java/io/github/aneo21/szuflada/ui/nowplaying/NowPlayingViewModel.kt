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
package io.github.aneo21.szuflada.ui.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.SettingsRepository
import io.github.aneo21.szuflada.playback.PlaybackConnection
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NowPlayingViewModel @Inject constructor(
    private val playbackConnection: PlaybackConnection,
    private val artworkRepository: ArtworkRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val showCovers: StateFlow<Boolean> = settings.showCovers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val state: StateFlow<NowPlayingState> = playbackConnection.controller
        .flatMapLatest { controller -> controller?.nowPlayingFlow() ?: flowOf(NowPlayingState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowPlayingState())

    val queue: StateFlow<QueueState> = playbackConnection.controller
        .flatMapLatest { controller -> controller?.queueFlow() ?: flowOf(QueueState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QueueState())

    /** Cover of the current track, null when covers are turned off or the track has none. */
    val artwork: StateFlow<Artwork?> = combine(
        state.map { it.artworkUri }.distinctUntilChanged(),
        settings.showCovers,
    ) { uri, enabled -> uri.takeIf { enabled } }
        .distinctUntilChanged()
        .mapLatest { uri -> uri?.let { artworkRepository.load(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val controller get() = playbackConnection.controller.value

    fun togglePlayPause() {
        val controller = controller ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun skipToPrevious() {
        controller?.seekToPrevious()
    }

    fun skipToNext() {
        controller?.seekToNext()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    fun jumpTo(index: Int) {
        val controller = controller ?: return
        controller.seekToDefaultPosition(index)
        controller.play()
    }

    fun remove(index: Int) {
        controller?.removeMediaItem(index)
    }

    fun move(from: Int, to: Int) {
        controller?.moveMediaItem(from, to)
    }

    fun clearQueue() {
        controller?.clearMediaItems()
    }

    fun setShuffle(enabled: Boolean) {
        controller?.shuffleModeEnabled = enabled
    }

    fun cycleRepeat() {
        val controller = controller ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
}