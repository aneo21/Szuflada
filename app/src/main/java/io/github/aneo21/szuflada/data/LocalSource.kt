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

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** A top-level folder on the phone that holds music, such as "Music/", with the number of tracks. */
data class LocalFolder(val path: String, val trackCount: Int)

/** The top-level folder of a MediaStore relative path: "Music/Rock/" gives "Music/". */
fun topFolder(relativePath: String?): String =
    relativePath.orEmpty().substringBefore('/').let { if (it.isEmpty()) "" else "$it/" }

/** Reads audio files indexed by the system [MediaStore]. Needs `READ_MEDIA_AUDIO`. */
@Singleton
class LocalSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) : MusicSource {

    override val type = SourceType.LOCAL

    /** Tracks from the folders chosen in Settings. */
    override suspend fun loadTracks(): List<TrackEntity> {
        val folders = settings.localFolders.first()
        return withContext(Dispatchers.IO) {
            val tracks = mutableListOf<TrackEntity>()
            query { cursor, columns ->
                if (topFolder(cursor.getString(columns.path)) !in folders) return@query
                val uri = ContentUris.withAppendedId(COLLECTION, cursor.getLong(columns.id))
                tracks += TrackEntity(
                    sourceType = type,
                    sourceId = uri.toString(),
                    title = cursor.getString(columns.title) ?: uri.lastPathSegment.orEmpty(),
                    artist = cursor.getString(columns.artist).takeUnless { it == MediaStore.UNKNOWN_STRING },
                    album = cursor.getString(columns.album).takeUnless { it == MediaStore.UNKNOWN_STRING },
                    durationMs = cursor.getLong(columns.duration),
                    trackNumber = cursor.getInt(columns.track),
                )
            }
            tracks
        }
    }

    /** All top-level folders that hold music, whether chosen or not. */
    suspend fun folders(): List<LocalFolder> = withContext(Dispatchers.IO) {
        val counts = HashMap<String, Int>()
        query { cursor, columns ->
            val folder = topFolder(cursor.getString(columns.path))
            if (folder.isNotEmpty()) counts[folder] = (counts[folder] ?: 0) + 1
        }
        counts.map { LocalFolder(it.key, it.value) }.sortedBy { it.path.lowercase() }
    }

    private class Columns(
        val id: Int, val title: Int, val artist: Int, val album: Int,
        val duration: Int, val track: Int, val path: Int,
    )

    private fun query(onRow: (android.database.Cursor, Columns) -> Unit) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.RELATIVE_PATH,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        context.contentResolver.query(COLLECTION, projection, selection, null, MediaStore.Audio.Media.TITLE)
            ?.use { cursor ->
                val columns = Columns(
                    id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID),
                    title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE),
                    artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST),
                    album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM),
                    duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION),
                    track = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK),
                    path = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH),
                )
                while (cursor.moveToNext()) onRow(cursor, columns)
            }
    }

    private companion object {
        val COLLECTION = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
}