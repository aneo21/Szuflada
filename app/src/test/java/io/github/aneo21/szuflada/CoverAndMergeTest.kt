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
import io.github.aneo21.szuflada.data.TrackEntity
import io.github.aneo21.szuflada.data.mergeWith
import io.github.aneo21.szuflada.onedrive.DriveItem
import io.github.aneo21.szuflada.onedrive.parseChildren
import io.github.aneo21.szuflada.onedrive.pickCover
import io.github.aneo21.szuflada.ui.nowplaying.artworkKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverAndMergeTest {
    private fun image(id: String, name: String) =
        DriveItem(id, name, isFolder = false, isAudio = false, title = null, artist = null, album = null,
            durationMs = 0, trackNumber = 0, isImage = true)

    @Test
    fun usualCoverNameWins() {
        val cover = pickCover(listOf(image("1", "booklet.jpg"), image("2", "Folder.JPG"), image("3", "cover.png")))
        assertEquals("3", cover?.id)
    }

    @Test
    fun anyImageWhenNoUsualName() {
        assertEquals("1", pickCover(listOf(image("2", "scan2.jpg"), image("1", "scan1.jpg")))?.id)
        assertNull(pickCover(emptyList()))
    }

    @Test
    fun parsesParentAndImages() {
        val page = parseChildren(
            """{"value": [{"id": "I1", "name": "cover.jpg", "file": {"mimeType": "image/jpeg"},
                "parentReference": {"id": "F1"}}]}""",
        )
        assertTrue(page.items[0].isImage)
        assertEquals("F1", page.items[0].parentId)
    }

    private val base = TrackEntity(sourceType = SourceType.ONEDRIVE, sourceId = "A", title = "file name",
        artist = null, album = null, durationMs = 0)

    @Test
    fun learnedTagsSurviveReindexing() {
        val old = base.copy(id = 7, title = "Real title", artist = "Band", album = "Record", durationMs = 1000, tagged = true)
        val merged = mergeWith(base.copy(folderId = "F", artworkSourceId = "I"), old)
        assertEquals(7L, merged.id)
        assertEquals("Real title", merged.title)
        assertEquals("Band", merged.artist)
        assertEquals(1000L, merged.durationMs)
        assertTrue(merged.tagged)
        assertEquals("I", merged.artworkSourceId)
    }

    @Test
    fun coverIsKeptWhenNewDataDoesNotKnowIt() {
        val old = base.copy(id = 3, artworkSourceId = "I", folderId = "F")
        val merged = mergeWith(base, old)
        assertEquals("I", merged.artworkSourceId)
        assertEquals("F", merged.folderId)
    }

    @Test
    fun coverInsideFileWinsOverFolderImage() {
        val data = byteArrayOf(1, 2, 3)
        assertTrue(artworkKey("5", "onedrive://cover/I", data)!!.startsWith("data:"))
        assertEquals("content://media/1", artworkKey("5", "content://media/1", data))
        assertEquals("onedrive://cover/I", artworkKey("5", "onedrive://cover/I", null))
    }
}