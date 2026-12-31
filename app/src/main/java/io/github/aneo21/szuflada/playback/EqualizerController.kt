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

import android.media.audiofx.Equalizer
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import io.github.aneo21.szuflada.data.DEFAULT_LONG_FORM_MINUTES
import io.github.aneo21.szuflada.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TAG = "SzufladaEq"

/**
 * Drives the system equalizer attached to the player. Music and long recordings each have their
 * own preset; the right one is applied whenever the track changes.
 */
@OptIn(UnstableApi::class)
class EqualizerController(
    private val player: ExoPlayer,
    private val scope: CoroutineScope,
    private val settings: SettingsRepository,
    private val info: EqualizerInfo,
) {
    private var equalizer: Equalizer? = null
    private var bands: EqBands? = null
    private var musicPreset = EqPreset.NORMAL
    private var longFormPreset = EqPreset.NORMAL
    private var customMusic: List<Int> = emptyList()
    private var customLongForm: List<Int> = emptyList()
    private var thresholdMinutes = DEFAULT_LONG_FORM_MINUTES

    fun start() {
        scope.launch { settings.eqMusic.collect { musicPreset = it; apply() } }
        scope.launch { settings.eqLongForm.collect { longFormPreset = it; apply() } }
        scope.launch { settings.eqCustomMusic.collect { customMusic = it; apply() } }
        scope.launch { settings.eqCustomLongForm.collect { customLongForm = it; apply() } }
        scope.launch { settings.longFormMinutes.collect { thresholdMinutes = it; apply() } }
        player.addListener(
            object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) = attach(audioSessionId)

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) apply()
                }

                override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) = apply()
            },
        )
        attach(player.audioSessionId)
    }

    fun release() {
        equalizer?.release()
        equalizer = null
    }

    private fun attach(sessionId: Int) {
        release()
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        try {
            val eq = Equalizer(0, sessionId)
            val range = eq.bandLevelRange
            val centers = (0 until eq.numberOfBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
            equalizer = eq
            bands = EqBands(centers, range[0].toInt(), range[1].toInt()).also { info.publish(EqAvailability.Ready(it)) }
            apply()
        } catch (e: RuntimeException) {
            // Some devices do not offer the effect for apps.
            Log.w(TAG, "Equalizer not available", e)
            info.publish(EqAvailability.Unsupported)
        }
    }

    private fun currentDurationMs(): Long =
        player.duration.takeIf { it != C.TIME_UNSET } ?: player.mediaMetadata.durationMs ?: 0L

    private fun apply() {
        val eq = equalizer ?: return
        val b = bands ?: return
        val longForm = isLongForm(currentDurationMs(), thresholdMinutes)
        val preset = if (longForm) longFormPreset else musicPreset
        val custom = if (longForm) customLongForm else customMusic
        try {
            if (preset == EqPreset.NORMAL) {
                eq.enabled = false
                return
            }
            bandLevels(preset, b.centerHz, b.minMb, b.maxMb, custom).forEachIndexed { band, level ->
                eq.setBandLevel(band.toShort(), level.toShort())
            }
            eq.enabled = true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not set the equalizer", e)
        }
    }
}