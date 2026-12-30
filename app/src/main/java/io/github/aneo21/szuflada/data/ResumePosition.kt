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

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

/** Where playback of a long track (audiobook chapter, podcast) stopped. */
@Entity(tableName = "resume_positions")
data class ResumePosition(
    @PrimaryKey val trackId: Long,
    val positionMs: Long,
    val updatedAt: Long,
)

@Dao
interface ResumePositionDao {
    @Query("SELECT positionMs FROM resume_positions WHERE trackId = :trackId")
    suspend fun positionOf(trackId: Long): Long?

    @Upsert
    suspend fun save(position: ResumePosition)

    @Query("DELETE FROM resume_positions WHERE trackId = :trackId")
    suspend fun delete(trackId: Long)
}