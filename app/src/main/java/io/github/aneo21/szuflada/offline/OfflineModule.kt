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
package io.github.aneo21.szuflada.offline

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.scheduler.Requirements
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.aneo21.szuflada.onedrive.GraphClient
import io.github.aneo21.szuflada.onedrive.OneDriveDataSourceResolver
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Named
import javax.inject.Singleton

const val DOWNLOAD_CACHE = "download_cache"
const val UPSTREAM = "upstream"

private const val MAX_PARALLEL_DOWNLOADS = 2

/**
 * Downloaded OneDrive files live in a [Cache] that is never evicted. Playback reads from it first
 * and goes to the network for anything missing.
 */
@Module
@InstallIn(SingletonComponent::class)
@OptIn(UnstableApi::class)
object OfflineModule {

    @Provides
    @Singleton
    fun provideDatabaseProvider(@ApplicationContext context: Context): DatabaseProvider =
        StandaloneDatabaseProvider(context)

    @Provides
    @Singleton
    @Named(DOWNLOAD_CACHE)
    fun provideDownloadCache(
        @ApplicationContext context: Context,
        databaseProvider: DatabaseProvider,
    ): Cache = SimpleCache(File(context.filesDir, "offline"), NoOpCacheEvictor(), databaseProvider)

    /** Opens `http(s)`, `content` and `file` uris, and turns `onedrive://` uris into fresh links. */
    @Provides
    @Singleton
    @Named(UPSTREAM)
    fun provideUpstream(@ApplicationContext context: Context, graph: GraphClient): DataSource.Factory =
        ResolvingDataSource.Factory(DefaultDataSource.Factory(context), OneDriveDataSourceResolver(graph))

    @Provides
    @Singleton
    fun provideDownloadManager(
        @ApplicationContext context: Context,
        databaseProvider: DatabaseProvider,
        @Named(DOWNLOAD_CACHE) cache: Cache,
        @Named(UPSTREAM) upstream: DataSource.Factory,
    ): DownloadManager = DownloadManager(
        context,
        databaseProvider,
        cache,
        upstream,
        Executors.newFixedThreadPool(MAX_PARALLEL_DOWNLOADS),
    ).apply {
        maxParallelDownloads = MAX_PARALLEL_DOWNLOADS
        requirements = Requirements(Requirements.NETWORK)
    }
}