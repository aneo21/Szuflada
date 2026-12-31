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

import io.github.aneo21.szuflada.data.SourceType
import io.github.aneo21.szuflada.onedrive.parseChildren
import io.github.aneo21.szuflada.onedrive.toTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphModelsTest {
    private val sample = """
        {
          "@odata.nextLink": "https://graph.microsoft.com/v1.0/next",
          "value": [
            {"id": "F1", "name": "Albums", "folder": {"childCount": 3}},
            {"id": "A1", "name": "song.mp3", "size": 100,
             "file": {"mimeType": "audio/mpeg"},
             "audio": {"title": "Song", "artist": "Band", "album": "Record",
                       "duration": 215000, "track": 3, "disc": 2}},
            {"id": "A2", "name": "plain.flac", "file": {"mimeType": "application/octet-stream"}},
            {"id": "D1", "name": "notes.txt", "file": {"mimeType": "text/plain"}}
          ]
        }
    """.trimIndent()

    @Test
    fun parsesFoldersAndAudio() {
        val page = parseChildren(sample)
        assertEquals("https://graph.microsoft.com/v1.0/next", page.nextLink)
        assertEquals(4, page.items.size)
        assertTrue(page.items[0].isFolder)
        assertFalse(page.items[0].isAudio)
        assertTrue(page.items[1].isAudio)
        assertTrue("an audio extension is enough", page.items[2].isAudio)
        assertFalse(page.items[3].isAudio)
    }

    @Test
    fun readsAudioFacet() {
        val item = parseChildren(sample).items[1]
        assertEquals("Song", item.title)
        assertEquals("Band", item.artist)
        assertEquals("Record", item.album)
        assertEquals(215000L, item.durationMs)
        assertEquals(2003, item.trackNumber)
    }

    @Test
    fun trackFallsBackToFileName() {
        val track = parseChildren(sample).items[2].toTrack()
        assertEquals(SourceType.ONEDRIVE, track.sourceType)
        assertEquals("A2", track.sourceId)
        assertEquals("plain", track.title)
        assertNull(track.artist)
    }

    @Test
    fun lastPageHasNoNextLink() {
        assertNull(parseChildren("""{"value": []}""").nextLink)
    }

    @Test
    fun deltaPageHasDeltaLinkAndDeletedItems() {
        val page = parseChildren(
            """
            {
              "@odata.deltaLink": "https://graph.microsoft.com/v1.0/delta?token=abc",
              "value": [
                {"id": "X1", "deleted": {"state": "deleted"}},
                {"id": "A1", "name": "song.mp3", "file": {"mimeType": "audio/mpeg"}}
              ]
            }
            """.trimIndent(),
        )
        assertEquals("https://graph.microsoft.com/v1.0/delta?token=abc", page.deltaLink)
        assertNull(page.nextLink)
        assertTrue(page.items[0].deleted)
        assertFalse(page.items[0].isAudio)
        assertFalse(page.items[1].deleted)
        assertTrue(page.items[1].isAudio)
    }
}