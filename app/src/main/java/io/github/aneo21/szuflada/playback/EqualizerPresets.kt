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

import kotlin.math.ln
import kotlin.math.roundToInt

enum class EqPreset { NORMAL, SPEECH, BASS, TREBLE, CUSTOM }

/** Gain in dB at a frequency in Hz; between the points the curve is linear in log frequency. */
private val CURVES: Map<EqPreset, List<Pair<Double, Double>>> = mapOf(
    // Less rumble, clearer voice.
    EqPreset.SPEECH to listOf(60.0 to -6.0, 150.0 to -4.0, 400.0 to 0.0, 1_000.0 to 2.0, 3_000.0 to 4.0, 8_000.0 to 1.0, 16_000.0 to 0.0),
    EqPreset.BASS to listOf(60.0 to 6.0, 150.0 to 5.0, 400.0 to 2.0, 1_000.0 to 0.0, 16_000.0 to 0.0),
    EqPreset.TREBLE to listOf(60.0 to 0.0, 1_000.0 to 0.0, 3_000.0 to 2.0, 8_000.0 to 5.0, 16_000.0 to 6.0),
)

private fun curveAt(points: List<Pair<Double, Double>>, hz: Double): Double {
    if (hz <= points.first().first) return points.first().second
    if (hz >= points.last().first) return points.last().second
    val upper = points.indexOfFirst { it.first >= hz }
    val (f0, g0) = points[upper - 1]
    val (f1, g1) = points[upper]
    val t = (ln(hz) - ln(f0)) / (ln(f1) - ln(f0))
    return g0 + (g1 - g0) * t
}

/**
 * Band levels in millibels for [preset] on a device whose bands have [centerHz] and allow
 * [minMb]..[maxMb]. [custom] holds the user's levels for [EqPreset.CUSTOM]; missing bands are 0.
 */
fun bandLevels(preset: EqPreset, centerHz: List<Int>, minMb: Int, maxMb: Int, custom: List<Int> = emptyList()): List<Int> =
    centerHz.mapIndexed { band, hz ->
        val mb = when (preset) {
            EqPreset.NORMAL -> 0
            EqPreset.CUSTOM -> custom.getOrElse(band) { 0 }
            else -> (curveAt(CURVES.getValue(preset), hz.toDouble()) * 100).roundToInt()
        }
        mb.coerceIn(minMb, maxMb)
    }