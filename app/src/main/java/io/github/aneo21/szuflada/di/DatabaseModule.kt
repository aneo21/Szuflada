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
package io.github.aneo21.szuflada.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.aneo21.szuflada.data.FolderMemberDao
import io.github.aneo21.szuflada.data.MIGRATION_1_2
import io.github.aneo21.szuflada.data.MIGRATION_2_3
import io.github.aneo21.szuflada.data.MIGRATION_3_4
import io.github.aneo21.szuflada.data.MIGRATION_4_5
import io.github.aneo21.szuflada.data.MIGRATION_5_6
import io.github.aneo21.szuflada.data.PlaylistDao
import io.github.aneo21.szuflada.data.ResumePositionDao
import io.github.aneo21.szuflada.data.SzufladaDatabase
import io.github.aneo21.szuflada.data.TrackDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SzufladaDatabase =
        Room.databaseBuilder(context, SzufladaDatabase::class.java, "szuflada.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            .build()

    @Provides
    fun provideTrackDao(db: SzufladaDatabase): TrackDao = db.trackDao()

    @Provides
    fun providePlaylistDao(db: SzufladaDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideResumePositionDao(db: SzufladaDatabase): ResumePositionDao = db.resumePositionDao()

    @Provides
    fun provideFolderMemberDao(db: SzufladaDatabase): FolderMemberDao = db.folderMemberDao()
}