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

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import io.github.aneo21.szuflada.data.DEFAULT_LONG_FORM_MINUTES
import io.github.aneo21.szuflada.data.ResumePosition
import io.github.aneo21.szuflada.data.ResumePositionDao
import io.github.aneo21.szuflada.data.SettingsRepository
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val SAVE_INTERVAL_MS = 5_000L
private const val MIN_RESUME_MS = 5_000L
private const val FINISHED_MARGIN_MS = 10_000L
private const val AT_START_MS = 2_000L

/** Whether a track of [durationMs] counts as long-form, given the threshold in minutes (0 = off). */
fun isLongForm(durationMs: Long, thresholdMinutes: Int): Boolean =
    thresholdMinutes > 0 && durationMs >= thresholdMinutes * 60_000L

/**
 * Looks after long tracks such as audiobook chapters: remembers where each one stopped and starts
 * it there next time, and keeps one playback speed for long tracks and another for music.
 */
@OptIn(UnstableApi::class)
class LongFormManager(
    private val player: Player,
    private val scope: CoroutineScope,
    private val positions: ResumePositionDao,
    private val settings: SettingsRepository,
) {
    private var thresholdMinutes = DEFAULT_LONG_FORM_MINUTES
    private var speedLong = 1f
    private var speedShort = 1f

    /** The speed this class set last, so that its own changes are not saved as user choices. */
    private var expectedSpeed = 1f
    private var classifiedItem: Long? = null
    private var lastDurationMs = 0L

    fun start() {
        scope.launch { settings.longFormMinutes.collect { thresholdMinutes = it } }
        scope.launch { settings.speedLongForm.collect { speedLong = it } }
        scope.launch { settings.speedShort.collect { speedShort = it } }
        player.addListener(listener)
        scope.launch {
            while (isActive) {
                delay(SAVE_INTERVAL_MS)
                if (player.isPlaying) saveCurrent()
            }
        }
    }

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
            classifiedItem = null
            val id = mediaItem?.mediaId?.toLongOrNull() ?: return
            scope.launch {
                val saved = positions.positionOf(id) ?: return@launch
                val stillCurrent = player.currentMediaItem?.mediaId == mediaItem.mediaId
                if (stillCurrent && player.currentPosition < AT_START_MS) player.seekTo(saved)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) applySpeed()
        }

        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            val speed = playbackParameters.speed
            if (abs(speed - expectedSpeed) < 0.001f) return
            expectedSpeed = speed
            val longForm = isLongForm(currentDurationMs(), thresholdMinutes)
            scope.launch { settings.setSpeed(longForm, speed) }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val old = oldPosition.mediaItem ?: return
            val changedItem = oldPosition.mediaItemIndex != newPosition.mediaItemIndex ||
                old.mediaId != newPosition.mediaItem?.mediaId
            if (!changedItem) return
            val id = old.mediaId.toLongOrNull() ?: return
            if (!isLongForm(lastDurationMs, thresholdMinutes)) return
            scope.launch {
                // A track that played to its end starts from the beginning next time.
                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                    positions.delete(id)
                } else {
                    store(id, oldPosition.positionMs, lastDurationMs)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) saveCurrent()
        }
    }

    private fun currentDurationMs(): Long =
        player.duration.takeIf { it != C.TIME_UNSET }
            ?: player.mediaMetadata.durationMs
            ?: 0L

    private fun applySpeed() {
        val duration = currentDurationMs()
        lastDurationMs = duration
        val uid = player.currentMediaItem?.mediaMetadata?.extras?.getLong(QUEUE_UID_KEY, -1L) ?: return
        if (uid == classifiedItem) return
        classifiedItem = uid
        val target = if (isLongForm(duration, thresholdMinutes)) speedLong else speedShort
        if (abs(player.playbackParameters.speed - target) > 0.001f) {
            expectedSpeed = target
            player.setPlaybackSpeed(target)
        }
    }

    private fun saveCurrent() {
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val duration = currentDurationMs()
        lastDurationMs = duration
        if (!isLongForm(duration, thresholdMinutes)) return
        val position = player.currentPosition
        scope.launch { store(id, position, duration) }
    }

    private suspend fun store(id: Long, positionMs: Long, durationMs: Long) {
        when {
            durationMs > 0 && positionMs >= durationMs - FINISHED_MARGIN_MS -> positions.delete(id)
            positionMs >= MIN_RESUME_MS -> positions.save(ResumePosition(id, positionMs, System.currentTimeMillis()))
        }
    }
}