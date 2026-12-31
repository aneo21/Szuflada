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
package io.github.aneo21.szuflada.onedrive

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.github.aneo21.szuflada.data.SourceType
import io.github.aneo21.szuflada.data.TrackEntity

private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "m4b", "aac", "flac", "ogg", "opus", "wav")
private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

/** Usual names of a cover image stored next to the music, without the extension. */
private val COVER_NAMES = listOf("cover", "folder", "front", "album", "albumart", "albumartlarge")

/** A folder or file in OneDrive, reduced to what the app needs. */
data class DriveItem(
    val id: String,
    val name: String,
    val isFolder: Boolean,
    val isAudio: Boolean,
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    /** Disc * 1000 + track, as in the local library. */
    val trackNumber: Int,
    /** Set for items that a delta query reports as removed. */
    val deleted: Boolean = false,
    val parentId: String? = null,
    val isImage: Boolean = false,
)

fun isCoverName(name: String): Boolean = name.substringBeforeLast('.').lowercase() in COVER_NAMES

/** The image of a folder to use as its cover: a usual cover name first, else the first image by name. */
fun pickCover(images: List<DriveItem>): DriveItem? {
    val candidates = images.filter { it.isImage }
    return candidates
        .filter { isCoverName(it.name) }
        .minByOrNull { COVER_NAMES.indexOf(it.name.substringBeforeLast('.').lowercase()) }
        ?: candidates.minByOrNull { it.name.lowercase() }
}

data class ChildrenPage(val items: List<DriveItem>, val nextLink: String?, val deltaLink: String? = null)

private fun JsonObject.string(name: String): String? =
    get(name)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

private fun JsonObject.number(name: String): Long? =
    get(name)?.takeIf { it.isJsonPrimitive && !it.isJsonNull }?.asLong

private fun JsonElement.objectOrNull(): JsonObject? = takeIf { it.isJsonObject }?.asJsonObject

/** Parses a Microsoft Graph "children" response. Items that are neither folders nor audio are kept, filter later. */
fun parseChildren(json: String): ChildrenPage {
    val root = JsonParser.parseString(json).asJsonObject
    val items = root.getAsJsonArray("value").orEmpty().mapNotNull { element ->
        val item = element.objectOrNull() ?: return@mapNotNull null
        val id = item.string("id") ?: return@mapNotNull null
        val deleted = item.has("deleted")
        val name = item.string("name") ?: if (deleted) "" else return@mapNotNull null
        val file = item.get("file")?.objectOrNull()
        val audio = item.get("audio")?.objectOrNull()
        val extension = name.substringAfterLast('.', "").lowercase()
        val mime = file?.string("mimeType").orEmpty()
        DriveItem(
            id = id,
            name = name,
            isFolder = item.has("folder"),
            isAudio = !deleted && file != null && (mime.startsWith("audio/") || extension in AUDIO_EXTENSIONS),
            title = audio?.string("title"),
            artist = audio?.string("artist") ?: audio?.string("albumArtist"),
            album = audio?.string("album"),
            durationMs = audio?.number("duration") ?: 0L,
            trackNumber = ((audio?.number("disc") ?: 0L) * 1000 + (audio?.number("track") ?: 0L)).toInt(),
            deleted = deleted,
            parentId = item.get("parentReference")?.objectOrNull()?.string("id"),
            isImage = !deleted && file != null && (mime.startsWith("image/") || extension in IMAGE_EXTENSIONS),
        )
    }
    return ChildrenPage(items, root.string("@odata.nextLink"), root.string("@odata.deltaLink"))
}

private fun com.google.gson.JsonArray?.orEmpty(): List<JsonElement> = this?.toList() ?: emptyList()

/** [coverId] is the OneDrive id of the folder cover image, if there is one. */
fun DriveItem.toTrack(coverId: String? = null): TrackEntity = TrackEntity(
    sourceType = SourceType.ONEDRIVE,
    sourceId = id,
    title = title ?: name.substringBeforeLast('.'),
    artist = artist,
    album = album,
    durationMs = durationMs,
    trackNumber = trackNumber,
    folderId = parentId,
    artworkSourceId = coverId,
)