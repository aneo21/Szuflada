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

import io.github.aneo21.szuflada.offline.FolderOffline
import io.github.aneo21.szuflada.offline.OfflineState
import io.github.aneo21.szuflada.offline.aggregateOffline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AggregateOfflineTest {
    @Test
    fun emptyGroupIsIdle() {
        assertNull(aggregateOffline(emptyList(), emptyMap()))
    }

    @Test
    fun allCompletedIsDone() {
        val states = mapOf("a" to OfflineState.Completed, "b" to OfflineState.Completed)
        assertEquals(FolderOffline.Done, aggregateOffline(listOf("a", "b"), states))
    }

    @Test
    fun progressCountsFinishedAndPartialTracks() {
        val states = mapOf(
            "a" to OfflineState.Completed,
            "b" to OfflineState.Downloading(50f),
            "c" to OfflineState.Queued,
            "d" to OfflineState.Queued,
        )
        val result = aggregateOffline(listOf("a", "b", "c", "d"), states) as FolderOffline.InProgress
        assertEquals(0.375f, result.fraction, 0.0001f)
    }

    @Test
    fun failedOrMissingTracksAreIdleWhenNothingRuns() {
        val states = mapOf("a" to OfflineState.Completed, "b" to OfflineState.Failed)
        assertNull(aggregateOffline(listOf("a", "b", "c"), states))
    }
}