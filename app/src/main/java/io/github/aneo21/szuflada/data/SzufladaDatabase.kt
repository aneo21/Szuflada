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

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TrackEntity::class, FolderMemberEntity::class, ResumePosition::class], version = 5)
abstract class SzufladaDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao

    abstract fun folderMemberDao(): FolderMemberDao

    abstract fun resumePositionDao(): ResumePositionDao
}

/** Adds the track number used to order albums. Rescanning fills real values. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tracks ADD COLUMN trackNumber INTEGER NOT NULL DEFAULT 0")
    }
}

/** Adds the table that tells which audio files a OneDrive folder holds. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `folder_members` (`folderId` TEXT NOT NULL, " +
                "`itemId` TEXT NOT NULL, PRIMARY KEY(`folderId`, `itemId`))",
        )
    }
}

/** Adds the table with the resume positions of long tracks. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `resume_positions` (`trackId` INTEGER NOT NULL, " +
                "`positionMs` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))",
        )
    }
}

/** Adds the folder, the folder cover and the "tags read" flag to tracks. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tracks ADD COLUMN folderId TEXT")
        db.execSQL("ALTER TABLE tracks ADD COLUMN artworkSourceId TEXT")
        db.execSQL("ALTER TABLE tracks ADD COLUMN tagged INTEGER NOT NULL DEFAULT 0")
    }
}