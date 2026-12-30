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

import io.github.aneo21.szuflada.playback.decodeIds
import io.github.aneo21.szuflada.playback.encodeIds
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackStateStoreTest {
    @Test
    fun roundTrip() {
        val ids = listOf(3L, 1L, 42L)
        assertEquals(ids, decodeIds(encodeIds(ids)))
    }

    @Test
    fun emptyAndInvalidInput() {
        assertEquals(emptyList<Long>(), decodeIds(""))
        assertEquals(listOf(1L, 2L), decodeIds("1,x, 2,"))
    }
}