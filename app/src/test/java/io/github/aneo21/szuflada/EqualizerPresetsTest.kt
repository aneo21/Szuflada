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
package io.github.aneo21.szuflada

import io.github.aneo21.szuflada.playback.EqPreset
import io.github.aneo21.szuflada.playback.bandLevels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualizerPresetsTest {
    // A common 5-band layout: 60 Hz, 230 Hz, 910 Hz, 3.6 kHz, 14 kHz, range -15..+15 dB.
    private val bands = listOf(60, 230, 910, 3_600, 14_000)

    @Test
    fun normalIsFlat() {
        assertEquals(listOf(0, 0, 0, 0, 0), bandLevels(EqPreset.NORMAL, bands, -1500, 1500))
    }

    @Test
    fun speechCutsLowsAndLiftsVoice() {
        val levels = bandLevels(EqPreset.SPEECH, bands, -1500, 1500)
        assertTrue(levels[0] < 0)
        assertTrue(levels[3] > 0)
    }

    @Test
    fun bassAndTrebleLiftTheirEnd() {
        val bass = bandLevels(EqPreset.BASS, bands, -1500, 1500)
        val treble = bandLevels(EqPreset.TREBLE, bands, -1500, 1500)
        assertTrue(bass.first() > bass.last())
        assertTrue(treble.last() > treble.first())
    }

    @Test
    fun levelsStayInTheDeviceRange() {
        val levels = bandLevels(EqPreset.BASS, bands, -300, 300)
        // +6 dB and +5.5 dB are cut down to the +3 dB the device allows.
        assertEquals(listOf(300, 300), levels.take(2))
        assertTrue(levels.all { it in -300..300 })
    }

    @Test
    fun customUsesStoredLevelsAndZeroForMissingBands() {
        assertEquals(listOf(100, -200, 0, 0, 0), bandLevels(EqPreset.CUSTOM, bands, -1500, 1500, listOf(100, -200)))
    }
}