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

import io.github.aneo21.szuflada.playback.BrowseIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowseIdsTest {
    @Test
    fun foldersRoundTrip() {
        assertEquals(BrowseIds.Folder.Playlist(7), BrowseIds.parseFolder(BrowseIds.playlist(7)))
        assertEquals(BrowseIds.Folder.Album("Blue | Red"), BrowseIds.parseFolder(BrowseIds.album("Blue | Red")))
        assertEquals(BrowseIds.Folder.Artist("AC/DC"), BrowseIds.parseFolder(BrowseIds.artist("AC/DC")))
        assertEquals(BrowseIds.Folder.Tracks, BrowseIds.parseFolder(BrowseIds.TRACKS))
        assertNull(BrowseIds.parseFolder("something"))
    }

    @Test
    fun trackKeepsItsFolderEvenWithABarInTheName() {
        val id = BrowseIds.track(BrowseIds.album("Blue | Red"), 42)
        assertEquals(BrowseIds.album("Blue | Red") to 42L, BrowseIds.parseTrack(id))
    }

    @Test
    fun plainIdsAreNotTracks() {
        assertNull(BrowseIds.parseTrack("42"))
        assertNull(BrowseIds.parseTrack(BrowseIds.ALBUMS))
    }
}