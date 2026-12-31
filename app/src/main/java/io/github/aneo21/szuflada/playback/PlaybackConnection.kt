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

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.aneo21.szuflada.data.TrackEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Connects the UI to [PlaybackService] and exposes the resulting [MediaController]. */
@Singleton
class PlaybackConnection @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var future: ListenableFuture<MediaController>? = null
    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val pending = MediaController.Builder(context, token).buildAsync()
        future = pending
        pending.addListener(
            {
                val controller = runCatching { pending.get() }.getOrNull()
                _controller.value = controller
                controller?.let { runPendingSearch(it) }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    /**
     * Adds [tracks] right after the current one when [playNext] is true, otherwise at the end.
     * With an empty queue the tracks become the queue, ready but paused.
     */
    fun enqueue(tracks: List<TrackEntity>, playNext: Boolean) {
        val controller = _controller.value ?: return
        if (tracks.isEmpty()) return
        val items = tracks.map { it.toMediaItem() }
        if (controller.mediaItemCount == 0) {
            controller.setMediaItems(items)
            controller.prepare()
        } else {
            val index = if (playNext) controller.currentMediaItemIndex + 1 else controller.mediaItemCount
            controller.addMediaItems(index, items)
        }
    }

    /**
     * Plays what matches [query] once the player is connected; an empty query resumes playback.
     * The playback service turns the query into tracks.
     */
    fun playFromSearch(query: String?) {
        pendingSearch = query.orEmpty()
        connect()
        _controller.value?.let { runPendingSearch(it) }
    }

    private var pendingSearch: String? = null

    private fun runPendingSearch(controller: MediaController) {
        val query = pendingSearch ?: return
        pendingSearch = null
        if (query.isBlank()) {
            if (controller.mediaItemCount == 0) controller.prepare()
            controller.play()
            return
        }
        val request = MediaItem.Builder()
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(query).build())
            .build()
        controller.setMediaItem(request)
        controller.prepare()
        controller.play()
    }

    fun disconnect() {
        future?.let(MediaController::releaseFuture)
        future = null
        _controller.value = null
    }
}