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
package io.github.aneo21.szuflada.ui.nowplaying

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import io.github.aneo21.szuflada.playback.QUEUE_UID_KEY
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class QueueItem(
    /** Unique within the queue, also when the same track is queued twice. */
    val uid: Long,
    val title: String,
    val artist: String?,
)

data class QueueState(
    val items: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

private fun MediaItem.toQueueItem(index: Int) = QueueItem(
    uid = mediaMetadata.extras?.getLong(QUEUE_UID_KEY, -1L)?.takeIf { it >= 0 } ?: -(index + 1L),
    title = mediaMetadata.title?.toString().orEmpty(),
    artist = mediaMetadata.artist?.toString(),
)

/** Emits the queue whenever it, the current item, or the shuffle and repeat modes change. */
fun Player.queueFlow(): Flow<QueueState> = callbackFlow {
    val player = this@queueFlow

    fun snapshot() = QueueState(
        items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).toQueueItem(it) },
        currentIndex = player.currentMediaItemIndex.takeIf { player.mediaItemCount > 0 } ?: -1,
        shuffle = player.shuffleModeEnabled,
        repeatMode = player.repeatMode,
    )

    val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                )
            ) {
                trySend(snapshot())
            }
        }
    }
    player.addListener(listener)
    trySend(snapshot())
    awaitClose { player.removeListener(listener) }
}