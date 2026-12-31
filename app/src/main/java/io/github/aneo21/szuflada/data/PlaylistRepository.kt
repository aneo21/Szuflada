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
package io.github.aneo21.szuflada.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class PlaylistRepository @Inject constructor(
    private val dao: PlaylistDao,
) {
    fun search(query: String): Flow<List<PlaylistSummary>> = dao.search(likePattern(query))

    fun all(): Flow<List<PlaylistEntity>> = dao.observeAll()

    fun entries(playlistId: Long): Flow<List<PlaylistEntry>> = dao.observeEntries(playlistId)

    suspend fun tracksOf(playlistId: Long): List<TrackEntity> = dao.tracksOf(playlistId)

    /** Creates a playlist with [trackIds] and returns its id. */
    suspend fun create(name: String, trackIds: List<Long> = emptyList()): Long {
        val id = dao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = System.currentTimeMillis()))
        if (trackIds.isNotEmpty()) dao.append(id, trackIds)
        return id
    }

    suspend fun add(playlistId: Long, trackIds: List<Long>) {
        if (trackIds.isNotEmpty()) dao.append(playlistId, trackIds)
    }

    suspend fun rename(playlistId: Long, name: String) = dao.rename(playlistId, name.trim())

    suspend fun delete(playlistId: Long) = dao.delete(playlistId)

    suspend fun removeEntry(itemId: Long) = dao.removeItem(itemId)

    suspend fun reorder(itemIds: List<Long>) = dao.reorder(itemIds)
}