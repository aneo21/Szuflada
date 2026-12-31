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
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

/** One track in a playlist. The same track may be in a playlist more than once. */
@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        // A track that leaves the library also leaves its playlists.
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("trackId")],
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
)

data class PlaylistSummary(val id: Long, val name: String, val trackCount: Int)

/** A track of a playlist together with the id of its place in the playlist. */
data class PlaylistEntry(
    @ColumnInfo(name = "itemId") val itemId: Long,
    @Embedded val track: TrackEntity,
)

@Dao
abstract class PlaylistDao {
    @Query(
        """
        SELECT p.id AS id, p.name AS name, COUNT(i.id) AS trackCount
        FROM playlists p LEFT JOIN playlist_items i ON i.playlistId = p.id
        WHERE p.name LIKE :pattern ESCAPE '\'
        GROUP BY p.id ORDER BY p.name COLLATE NOCASE
        """,
    )
    abstract fun search(pattern: String): Flow<List<PlaylistSummary>>

    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE")
    abstract fun observeAll(): Flow<List<PlaylistEntity>>

    @Query(
        """
        SELECT i.id AS itemId, t.* FROM playlist_items i JOIN tracks t ON t.id = i.trackId
        WHERE i.playlistId = :playlistId ORDER BY i.position, i.id
        """,
    )
    abstract fun observeEntries(playlistId: Long): Flow<List<PlaylistEntry>>

    @Query(
        """
        SELECT t.* FROM playlist_items i JOIN tracks t ON t.id = i.trackId
        WHERE i.playlistId = :playlistId ORDER BY i.position, i.id
        """,
    )
    abstract suspend fun tracksOf(playlistId: Long): List<TrackEntity>

    @Insert
    abstract suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_items WHERE playlistId = :playlistId")
    protected abstract suspend fun lastPosition(playlistId: Long): Int

    @Insert
    protected abstract suspend fun insertItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_items WHERE id = :itemId")
    abstract suspend fun removeItem(itemId: Long)

    @Query("UPDATE playlist_items SET position = :position WHERE id = :itemId")
    protected abstract suspend fun setPosition(itemId: Long, position: Int)

    /** Stores [itemIds] as the new order of a playlist. */
    @Transaction
    open suspend fun reorder(itemIds: List<Long>) {
        itemIds.forEachIndexed { position, id -> setPosition(id, position) }
    }

    /** Adds [trackIds] at the end of the playlist, in this order. */
    @Transaction
    open suspend fun append(playlistId: Long, trackIds: List<Long>) {
        val start = lastPosition(playlistId) + 1
        insertItems(trackIds.mapIndexed { i, id -> PlaylistItemEntity(playlistId = playlistId, trackId = id, position = start + i) })
    }
}