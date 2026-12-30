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
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.playback.PlaybackConnection
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NowPlayingViewModel @Inject constructor(
    private val playbackConnection: PlaybackConnection,
) : ViewModel() {

    val state: StateFlow<NowPlayingState> = playbackConnection.controller
        .flatMapLatest { controller -> controller?.nowPlayingFlow() ?: flowOf(NowPlayingState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowPlayingState())

    fun togglePlayPause() {
        val controller = playbackConnection.controller.value ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun skipToPrevious() {
        playbackConnection.controller.value?.seekToPrevious()
    }

    fun skipToNext() {
        playbackConnection.controller.value?.seekToNext()
    }

    fun seekTo(positionMs: Long) {
        playbackConnection.controller.value?.seekTo(positionMs)
    }
}