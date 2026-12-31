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

import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NowPlayingState(
    val hasMedia: Boolean = false,
    val title: String = "",
    val artist: String? = null,
    val album: String? = null,
    val artworkUri: String? = null,
    /** Cover read from the file itself by the player, when there is no [artworkUri]. */
    val artworkData: ByteArray? = null,
    /** Changes only when the cover changes, so it can be compared cheaply. */
    val artworkKey: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
)

private const val POSITION_POLL_MS = 500L

/** Emits a snapshot on every player change, and while playing, every [POSITION_POLL_MS]. */
fun Player.nowPlayingFlow(): Flow<NowPlayingState> = callbackFlow {
    val player = this@nowPlayingFlow

    fun snapshot(): NowPlayingState {
        val metadata = player.mediaMetadata
        val duration = player.duration
        return NowPlayingState(
            hasMedia = player.currentMediaItem != null,
            title = metadata.title?.toString().orEmpty(),
            artist = metadata.artist?.toString(),
            album = metadata.albumTitle?.toString(),
            artworkUri = metadata.artworkUri?.toString(),
            artworkData = metadata.artworkData,
            artworkKey = artworkKey(player.currentMediaItem?.mediaId, metadata.artworkUri?.toString(), metadata.artworkData),
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = if (duration == C.TIME_UNSET) 0 else duration,
            speed = player.playbackParameters.speed,
        )
    }

    val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            trySend(snapshot())
        }
    }
    player.addListener(listener)
    trySend(snapshot())
    val ticker = launch {
        while (isActive) {
            delay(POSITION_POLL_MS)
            if (player.isPlaying) trySend(snapshot())
        }
    }
    awaitClose {
        ticker.cancel()
        player.removeListener(listener)
    }
}

/**
 * A cover inside the file wins over a OneDrive folder image. For local files the uri points to
 * the system thumbnail, which already prefers the cover inside the file.
 */
internal fun artworkKey(mediaId: String?, uri: String?, data: ByteArray?): String? = when {
    data != null && (uri == null || uri.startsWith("onedrive:")) -> "data:$mediaId:${data.size}:${data.contentHashCode()}"
    else -> uri
}