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

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class TrackKey(val id: Long, val sourceId: String)

data class AlbumSummary(val name: String, val artist: String?, val trackCount: Int)

data class ArtistSummary(val name: String, val trackCount: Int)

@Dao
interface TrackDao {
    /** [pattern] is a LIKE pattern, see [escapeLike]. Empty pattern (`%%`) returns everything. */
    @Query(
        """
        SELECT * FROM tracks
        WHERE title LIKE :pattern ESCAPE '\' OR artist LIKE :pattern ESCAPE '\' OR album LIKE :pattern ESCAPE '\'
        ORDER BY title COLLATE NOCASE
        """,
    )
    fun search(pattern: String): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT album AS name, MIN(artist) AS artist, COUNT(*) AS trackCount FROM tracks
        WHERE album IS NOT NULL AND album LIKE :pattern ESCAPE '\'
        GROUP BY album ORDER BY album COLLATE NOCASE
        """,
    )
    fun searchAlbums(pattern: String): Flow<List<AlbumSummary>>

    @Query(
        """
        SELECT artist AS name, COUNT(*) AS trackCount FROM tracks
        WHERE artist IS NOT NULL AND artist LIKE :pattern ESCAPE '\'
        GROUP BY artist ORDER BY artist COLLATE NOCASE
        """,
    )
    fun searchArtists(pattern: String): Flow<List<ArtistSummary>>

    @Query("SELECT * FROM tracks WHERE album = :album ORDER BY trackNumber, title COLLATE NOCASE")
    fun observeByAlbum(album: String): Flow<List<TrackEntity>>

    @Query(
        "SELECT * FROM tracks WHERE artist = :artist " +
            "ORDER BY album COLLATE NOCASE, trackNumber, title COLLATE NOCASE",
    )
    fun observeByArtist(artist: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE sourceType = :type AND sourceId IN (:sourceIds)")
    suspend fun getBySourceIds(type: SourceType, sourceIds: List<String>): List<TrackEntity>

    @Query("SELECT id, sourceId FROM tracks WHERE sourceType = :type")
    suspend fun keysFor(type: SourceType): List<TrackKey>

    @Upsert
    suspend fun upsert(tracks: List<TrackEntity>)

    @Query("SELECT * FROM tracks WHERE sourceType = :type")
    suspend fun allOf(type: SourceType): List<TrackEntity>

    /** Stores what the player read from the file. Missing values keep what was known before. */
    @Query(
        """
        UPDATE tracks SET
            title = COALESCE(:title, title),
            artist = COALESCE(:artist, artist),
            album = COALESCE(:album, album),
            durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END,
            trackNumber = CASE WHEN :trackNumber > 0 THEN :trackNumber ELSE trackNumber END,
            tagged = 1
        WHERE id = :id
        """,
    )
    suspend fun saveTags(id: Long, title: String?, artist: String?, album: String?, durationMs: Long, trackNumber: Int)

    @Query(
        "SELECT artworkSourceId FROM tracks WHERE sourceType = 'ONEDRIVE' AND folderId = :folderId " +
            "AND artworkSourceId IS NOT NULL LIMIT 1",
    )
    suspend fun folderArtwork(folderId: String): String?

    @Query("UPDATE tracks SET artworkSourceId = :imageId WHERE sourceType = 'ONEDRIVE' AND folderId = :folderId")
    suspend fun setFolderArtwork(folderId: String, imageId: String)

    @Query("UPDATE tracks SET artworkSourceId = NULL WHERE artworkSourceId IN (:imageIds)")
    suspend fun clearArtwork(imageIds: List<String>)

    @Query("SELECT COUNT(*) FROM tracks WHERE sourceType = :type")
    fun observeCount(type: SourceType): Flow<Int>

    @Query("DELETE FROM tracks WHERE sourceType = :type AND sourceId IN (:sourceIds)")
    suspend fun deleteBySourceIds(type: SourceType, sourceIds: List<String>)

    @Query("DELETE FROM tracks WHERE sourceType = :type")
    suspend fun deleteBySource(type: SourceType)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}