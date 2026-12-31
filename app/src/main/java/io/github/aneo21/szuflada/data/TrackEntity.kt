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
package io.github.aneo21.szuflada.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SourceType { LOCAL, ONEDRIVE }

@Entity(
    tableName = "tracks",
    indices = [Index(value = ["sourceType", "sourceId"], unique = true)],
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceType: SourceType,
    /** Content URI for local files, drive item id for OneDrive. */
    val sourceId: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    /** MediaStore value: disc * 1000 + track, so plain sorting keeps disc order. */
    @ColumnInfo(defaultValue = "0") val trackNumber: Int = 0,
    /** OneDrive folder that holds the file. */
    val folderId: String? = null,
    /** OneDrive id of an image in the same folder that serves as the cover. */
    val artworkSourceId: String? = null,
    /** True once title, artist and album were read from the file tags during playback. */
    @ColumnInfo(defaultValue = "0") val tagged: Boolean = false,
)