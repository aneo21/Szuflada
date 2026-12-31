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
package io.github.aneo21.szuflada.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.common.MediaItem
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import dagger.hilt.android.AndroidEntryPoint
import io.github.aneo21.szuflada.MainActivity
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.PlaylistRepository
import io.github.aneo21.szuflada.data.ResumePositionDao
import io.github.aneo21.szuflada.data.SettingsRepository
import io.github.aneo21.szuflada.data.TrackDao
import io.github.aneo21.szuflada.offline.DOWNLOAD_CACHE
import io.github.aneo21.szuflada.onedrive.GraphClient
import io.github.aneo21.szuflada.offline.UPSTREAM
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val SAVE_INTERVAL_MS = 5_000L
private const val ID_CHUNK_SIZE = 500
private const val SEEK_BACK_MS = 15_000L
private const val SEEK_FORWARD_MS = 30_000L

/**
 * Hosts the player and its media session so playback continues in the background
 * and can be controlled from the notification, lock screen and Bluetooth devices.
 * Also saves the queue and position, and restores them (paused) when the service starts.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaLibraryService() {

    @Inject lateinit var store: PlaybackStateStore
    @Inject lateinit var trackDao: TrackDao
    @Inject lateinit var resumePositions: ResumePositionDao
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var repository: LibraryRepository
    @Inject lateinit var graph: GraphClient
    @Inject lateinit var equalizerInfo: EqualizerInfo
    @Inject lateinit var playlistRepository: PlaylistRepository

    private val browser by lazy { LibraryBrowser(this, repository, playlistRepository) }

    private var equalizerController: EqualizerController? = null
    @Inject @Named(DOWNLOAD_CACHE) lateinit var downloadCache: Cache
    @Inject @Named(UPSTREAM) lateinit var upstream: DataSource.Factory

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaLibrarySession? = null

    /** Until the saved queue has been restored, an empty player must not erase it. */
    private var restoreDone = false

    override fun onCreate() {
        super.onCreate()
        // Read-only: streamed audio is not stored, only explicit downloads are in this cache.
        val dataSources = CacheDataSource.Factory()
            .setCache(downloadCache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSources))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(SEEK_BACK_MS)
            .setSeekForwardIncrementMs(SEEK_FORWARD_MS)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        LongFormManager(player, scope, resumePositions, settings).start()
        TagLearner(player, scope, repository).start()
        equalizerController = EqualizerController(player, scope, settings, equalizerInfo).also { it.start() }
        session = MediaLibrarySession.Builder(this, player, SessionCallback())
            .setBitmapLoader(SzufladaBitmapLoader(this, graph))
            .setSessionActivity(openPlayerIntent())
            .build()

        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_POSITION_DISCONTINUITY,
                        Player.EVENT_TIMELINE_CHANGED,
                        Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED,
                    )
                ) {
                    saveQueue(player)
                }
            }
        })
        scope.launch {
            while (isActive) {
                delay(SAVE_INTERVAL_MS)
                if (player.isPlaying) saveQueue(player)
            }
        }
        scope.launch {
            val restored = loadSavedQueue()
            if (restored != null && player.mediaItemCount == 0) {
                val items = restored.items
                player.setMediaItems(items.mediaItems, items.startIndex, items.startPositionMs)
                player.shuffleModeEnabled = restored.saved.shuffle
                player.repeatMode = restored.saved.repeatMode
                player.prepare()
            }
            restoreDone = true
        }
    }

    /** Opens the app on the player when the notification or the lock screen controls are tapped. */
    private fun openPlayerIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_PLAYER)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        equalizerController?.release()
        equalizerController = null
        session?.run {
            saveQueue(player)
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private fun saveQueue(player: Player) {
        if (player.mediaItemCount == 0) {
            if (restoreDone) scope.launch { store.clear() }
            return
        }
        val ids = (0 until player.mediaItemCount)
            .mapNotNull { player.getMediaItemAt(it).mediaId.toLongOrNull() }
        val queue = SavedQueue(
            ids,
            player.currentMediaItemIndex,
            player.currentPosition.coerceAtLeast(0),
            player.shuffleModeEnabled,
            player.repeatMode,
        )
        scope.launch { store.save(queue) }
    }

    private class Restored(
        val items: MediaSession.MediaItemsWithStartPosition,
        val saved: SavedQueue,
    )

    private suspend fun loadSavedQueue(): Restored? {
        val saved = store.load() ?: return null
        val byId = saved.trackIds.chunked(ID_CHUNK_SIZE)
            .flatMap { trackDao.getByIds(it) }
            .associateBy { it.id }
        val tracks = saved.trackIds.mapNotNull { byId[it] }
        if (tracks.isEmpty()) return null
        val savedTrackId = saved.trackIds.getOrNull(saved.index)
        val index = tracks.indexOfFirst { it.id == savedTrackId }
        return Restored(
            MediaSession.MediaItemsWithStartPosition(
                tracks.map { it.toMediaItem() },
                index.coerceAtLeast(0),
                if (index >= 0) saved.positionMs else 0,
            ),
            saved,
        )
    }

    private inner class SessionCallback : MediaLibrarySession.Callback {
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            scope.launch {
                val restored = loadSavedQueue()
                if (restored != null) {
                    future.set(restored.items)
                } else {
                    future.setException(UnsupportedOperationException("Nothing to resume"))
                }
            }
            return future
        }

        // --- Browsing, used by Android Auto ---

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            // The "recent" root is for resumption suggestions; resumption is handled by onPlaybackResumption.
            if (params?.isRecent == true) return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_NOT_SUPPORTED))
            return Futures.immediateFuture(LibraryResult.ofItem(this@PlaybackService.browser.root(), params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
            val children = this@PlaybackService.browser.children(parentId)
                ?: return@future LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
            val from = (page.toLong() * pageSize).coerceAtMost(children.size.toLong()).toInt()
            val to = (from + pageSize).coerceAtMost(children.size)
            LibraryResult.ofItemList(ImmutableList.copyOf(children.subList(from, to)), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = future {
            val item = resolveItems(listOf(MediaItem.Builder().setMediaId(mediaId).build())).firstOrNull()
            if (item != null) LibraryResult.ofItem(item, null) else LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = future { resolveItems(mediaItems) }

        /** A track chosen in a folder queues the whole folder and starts at that track. */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = future {
            val single = mediaItems.singleOrNull()
            val chosen = single?.mediaId?.let { BrowseIds.parseTrack(it) }
            val folder = chosen?.first?.let { BrowseIds.parseFolder(it) }
            if (chosen != null && folder != null) {
                val tracks = this@PlaybackService.browser.tracksOf(folder)
                val index = tracks.indexOfFirst { it.id == chosen.second }.coerceAtLeast(0)
                MediaSession.MediaItemsWithStartPosition(tracks.map { it.toMediaItem() }, index, C.TIME_UNSET)
            } else {
                MediaSession.MediaItemsWithStartPosition(resolveItems(mediaItems), startIndex, startPositionMs)
            }
        }
    }

    /**
     * Turns what a controller sent into playable items. Items from the app itself already have a uri;
     * Android Auto sends only ids or a voice search query.
     */
    private suspend fun resolveItems(items: List<MediaItem>): List<MediaItem> {
        if (items.all { it.localConfiguration != null }) return items
        val resolved = mutableListOf<MediaItem>()
        for (item in items) {
            val query = item.requestMetadata.searchQuery
            when {
                item.localConfiguration != null -> resolved += item
                query != null -> resolved += browser.search(query).map { it.toMediaItem() }
                else -> {
                    val id = BrowseIds.parseTrack(item.mediaId)?.second ?: item.mediaId.toLongOrNull()
                    val track = id?.let { trackDao.getByIds(listOf(it)).firstOrNull() }
                    if (track != null) {
                        resolved += track.toMediaItem()
                    } else {
                        BrowseIds.parseFolder(item.mediaId)?.let { folder -> resolved += browser.tracksOf(folder).map { it.toMediaItem() } }
                    }
                }
            }
        }
        return resolved
    }

    /** Runs [block] in the service scope and hands the result to Media3 as a future. */
    private fun <T> future(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        scope.launch {
            try {
                result.set(block())
            } catch (e: Exception) {
                result.setException(e)
            }
        }
        return result
    }
}