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
package io.github.aneo21.szuflada.ui.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.PlaylistRepository
import io.github.aneo21.szuflada.data.SettingsRepository
import io.github.aneo21.szuflada.playback.PlaybackConnection
import io.github.aneo21.szuflada.playback.SleepTimer
import io.github.aneo21.szuflada.playback.SleepTimerState
import io.github.aneo21.szuflada.playback.isLongForm
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NowPlayingViewModel @Inject constructor(
    private val playbackConnection: PlaybackConnection,
    private val artworkRepository: ArtworkRepository,
    private val sleepTimer: SleepTimer,
    private val playlistRepository: PlaylistRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val sleepState: StateFlow<SleepTimerState> = sleepTimer.state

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
        state.distinctUntilChangedBy { it.artworkKey },
        settings.showCovers,
    ) { current, enabled -> current.takeIf { enabled && it.artworkKey != null } }
        .distinctUntilChangedBy { it?.artworkKey }
        .mapLatest { current ->
            val uri = current?.artworkUri
            val data = current?.artworkData
            val key = current?.artworkKey
            when {
                key == null -> null
                key.startsWith("data:") && data != null -> artworkRepository.decode(key, data)
                uri != null -> artworkRepository.load(uri)
                else -> null
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** True for long recordings such as audiobook chapters, which get the extra controls. */
    val longForm: StateFlow<Boolean> = combine(state.map { it.durationMs }, settings.longFormMinutes) {
            duration, minutes -> isLongForm(duration, minutes)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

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

    fun seekBack() {
        controller?.seekBack()
    }

    fun seekForward() {
        controller?.seekForward()
    }

    fun cycleSpeed() {
        val controller = controller ?: return
        val current = controller.playbackParameters.speed
        val next = SPEEDS.firstOrNull { it > current + 0.01f } ?: SPEEDS.first()
        controller.setPlaybackSpeed(next)
    }

    fun startSleepTimer(minutes: Int) = sleepTimer.start(minutes)

    fun sleepAtEndOfTrack() = sleepTimer.startAtEndOfTrack()

    fun cancelSleepTimer() = sleepTimer.cancel()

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

    /** Saves the queue, in its current order, as a new playlist. */
    fun saveQueueAsPlaylist(name: String) {
        val controller = controller ?: return
        val ids = (0 until controller.mediaItemCount).mapNotNull { controller.getMediaItemAt(it).mediaId.toLongOrNull() }
        if (ids.isEmpty()) return
        viewModelScope.launch { playlistRepository.create(name, ids) }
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

private val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
