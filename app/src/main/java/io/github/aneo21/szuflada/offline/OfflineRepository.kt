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
import androidx.media3.datasource.cache.Cache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.aneo21.szuflada.data.TrackEntity
import io.github.aneo21.szuflada.onedrive.oneDriveUri
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface OfflineState {
    data object Queued : OfflineState

    /** [percent] is 0..100, or null while the size is not known yet. */
    data class Downloading(val percent: Float?) : OfflineState

    data object Completed : OfflineState

    data object Failed : OfflineState
}

/** Overall state of a group of tracks, such as a folder. Null from [aggregateOffline] means "idle". */
sealed interface FolderOffline {
    /** The folder content is being listed, nothing is downloading yet. */
    data object Preparing : FolderOffline

    /** [fraction] is 0..1 over all tracks of the group. */
    data class InProgress(val fraction: Float) : FolderOffline

    data object Done : FolderOffline
}

/**
 * Combines the states of [ids] into one: done when all are downloaded, in progress while any is
 * queued or downloading, null otherwise (not started, failed, or no tracks).
 */
fun aggregateOffline(ids: Collection<String>, states: Map<String, OfflineState>): FolderOffline? {
    if (ids.isEmpty()) return null
    var completed = 0
    var active = false
    var partial = 0f
    for (id in ids) {
        when (val state = states[id]) {
            OfflineState.Completed -> completed++
            OfflineState.Queued -> active = true
            is OfflineState.Downloading -> {
                active = true
                partial += (state.percent ?: 0f) / 100f
            }
            OfflineState.Failed, null -> Unit
        }
    }
    return when {
        completed == ids.size -> FolderOffline.Done
        active -> FolderOffline.InProgress((completed + partial) / ids.size)
        else -> null
    }
}

private const val PROGRESS_POLL_MS = 1_000L

/** Downloads OneDrive tracks for offline playback and tells the UI how each one is doing. */
@OptIn(UnstableApi::class)
@Singleton
class OfflineRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val manager: DownloadManager,
    @Named(DOWNLOAD_CACHE) private val cache: Cache,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _states = MutableStateFlow<Map<String, OfflineState>>(emptyMap())

    /** Keyed by the OneDrive item id, which is also the download id. */
    val states: StateFlow<Map<String, OfflineState>> = _states.asStateFlow()

    init {
        manager.addListener(
            object : DownloadManager.Listener {
                override fun onDownloadChanged(
                    downloadManager: DownloadManager,
                    download: Download,
                    finalException: Exception?,
                ) = update(download)

                override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                    _states.update { it - download.request.id }
                }
            },
        )
        manager.currentDownloads.forEach(::update)
        scope.launch(Dispatchers.IO) {
            runCatching {
                manager.downloadIndex.getDownloads().use { cursor ->
                    while (cursor.moveToNext()) update(cursor.download)
                }
            }
        }
        scope.launch {
            while (true) {
                delay(PROGRESS_POLL_MS)
                manager.currentDownloads.forEach(::update)
            }
        }
    }

    private fun update(download: Download) {
        val state = when (download.state) {
            Download.STATE_COMPLETED -> OfflineState.Completed
            Download.STATE_DOWNLOADING ->
                OfflineState.Downloading(download.percentDownloaded.takeIf { it >= 0 })
            Download.STATE_FAILED -> OfflineState.Failed
            Download.STATE_REMOVING -> null
            else -> OfflineState.Queued
        }
        _states.update { current ->
            if (state == null) current - download.request.id else current + (download.request.id to state)
        }
    }

    /** Starts downloads. Tracks that are queued, downloading or finished are left alone. */
    fun download(tracks: List<TrackEntity>) {
        val current = _states.value
        tracks.filter { current[it.sourceId].let { s -> s == null || s == OfflineState.Failed } }.forEach { track ->
            val request = DownloadRequest.Builder(track.sourceId, oneDriveUri(track.sourceId)).build()
            DownloadService.sendAddDownload(context, OfflineDownloadService::class.java, request, true)
        }
    }

    fun remove(sourceId: String) {
        DownloadService.sendRemoveDownload(context, OfflineDownloadService::class.java, sourceId, false)
    }

    fun removeAll() {
        DownloadService.sendRemoveAllDownloads(context, OfflineDownloadService::class.java, false)
    }

    /** Disk space taken by downloaded files, in bytes. */
    fun usedBytes(): Long = cache.cacheSpace
}