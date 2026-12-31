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
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** An audio file directly inside a OneDrive folder, as seen the last time the folder was listed. */
@Entity(tableName = "folder_members", primaryKeys = ["folderId", "itemId"])
data class FolderMemberEntity(
    val folderId: String,
    val itemId: String,
)

@Dao
abstract class FolderMemberDao {
    @Query("SELECT * FROM folder_members WHERE folderId IN (:folderIds)")
    abstract fun observe(folderIds: List<String>): Flow<List<FolderMemberEntity>>

    @Query("DELETE FROM folder_members")
    abstract suspend fun deleteAll()

    @Query("DELETE FROM folder_members WHERE folderId = :folderId")
    protected abstract suspend fun deleteFolder(folderId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insert(members: List<FolderMemberEntity>)

    /** Replaces what is known about [folderId] with a complete listing of its audio files. */
    @Transaction
    open suspend fun replace(folderId: String, itemIds: Collection<String>) {
        deleteFolder(folderId)
        insert(itemIds.map { FolderMemberEntity(folderId, it) })
    }
}