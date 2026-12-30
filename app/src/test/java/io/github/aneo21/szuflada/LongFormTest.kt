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
package io.github.aneo21.szuflada

import io.github.aneo21.szuflada.playback.isLongForm
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LongFormTest {
    @Test
    fun trackAtOrAboveThresholdIsLongForm() {
        assertTrue(isLongForm(10 * 60_000L, 10))
        assertTrue(isLongForm(31 * 60_000L, 10))
    }

    @Test
    fun shortTrackIsNot() {
        assertFalse(isLongForm(4 * 60_000L, 10))
    }

    @Test
    fun zeroThresholdTurnsItOff() {
        assertFalse(isLongForm(5 * 3_600_000L, 0))
    }

    @Test
    fun unknownDurationIsNotLongForm() {
        assertFalse(isLongForm(0L, 10))
    }
}