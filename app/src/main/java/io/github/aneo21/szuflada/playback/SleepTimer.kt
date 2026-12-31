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
package io.github.aneo21.szuflada.playback

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SleepTimerState {
    data object Off : SleepTimerState

    data class Countdown(val remainingMs: Long) : SleepTimerState

    data object EndOfTrack : SleepTimerState
}

private const val FADE_MS = 5_000L
private const val TICK_MS = 250L
private const val END_MARGIN_MS = 400L

/**
 * Pauses playback after a delay or at the end of the current track. It lives in the app process,
 * which the playback service keeps alive, so it also works when the screen is off.
 */
@Singleton
class SleepTimer @Inject constructor(
    private val connection: PlaybackConnection,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private val _state = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    fun start(minutes: Int) {
        reset()
        val end = SystemClock.elapsedRealtime() + minutes * 60_000L
        job = scope.launch {
            while (true) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0) break
                _state.value = SleepTimerState.Countdown(left)
                // Fade out over the last seconds so that the sound does not stop abruptly.
                if (left < FADE_MS) setVolume(left.toFloat() / FADE_MS)
                delay(TICK_MS)
            }
            finish()
        }
    }

    fun startAtEndOfTrack() {
        reset()
        val startItem = uid(connection.controller.value?.currentMediaItem)
        _state.value = SleepTimerState.EndOfTrack
        job = scope.launch {
            while (true) {
                delay(TICK_MS)
                val controller = connection.controller.value ?: break
                if (uid(controller.currentMediaItem) != startItem) break
                val duration = controller.duration
                val speed = controller.playbackParameters.speed
                if (duration != C.TIME_UNSET && duration - controller.currentPosition <= END_MARGIN_MS * speed) break
            }
            finish()
        }
    }

    fun cancel() = reset()

    private fun reset() {
        job?.cancel()
        job = null
        setVolume(1f)
        _state.value = SleepTimerState.Off
    }

    private fun finish() {
        connection.controller.value?.pause()
        job = null
        setVolume(1f)
        _state.value = SleepTimerState.Off
    }

    private fun setVolume(volume: Float) {
        connection.controller.value?.let { runCatching { it.volume = volume.coerceIn(0f, 1f) } }
    }

    private fun uid(item: MediaItem?): Long? = item?.mediaMetadata?.extras?.getLong(QUEUE_UID_KEY)
}