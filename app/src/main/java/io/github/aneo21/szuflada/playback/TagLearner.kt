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

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.onedrive.ONEDRIVE_SCHEME
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * OneDrive does not report tags for many files, so the library only knows their file names.
 * When such a file plays, the player reads its tags; this class stores them in the library
 * and shows them for the item that is playing.
 */
@OptIn(UnstableApi::class)
class TagLearner(
    private val player: Player,
    private val scope: CoroutineScope,
    private val repository: LibraryRepository,
) {
    private val done = HashSet<String>()

    fun start() {
        player.addListener(
            object : Player.Listener {
                override fun onTracksChanged(tracks: Tracks) = learn()

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) learn()
                }
            },
        )
    }

    private fun learn() {
        if (player.playbackState != Player.STATE_READY) return
        val item = player.currentMediaItem ?: return
        if (item.localConfiguration?.uri?.scheme != ONEDRIVE_SCHEME) return
        val id = item.mediaId.toLongOrNull() ?: return
        val uid = item.mediaMetadata.extras?.getLong(QUEUE_UID_KEY)?.toString() ?: item.mediaId
        if (!done.add(uid)) return

        val builder = MediaMetadata.Builder()
        player.currentTracks.groups.forEach { group ->
            for (i in 0 until group.length) {
                val metadata = group.getTrackFormat(i).metadata ?: continue
                for (j in 0 until metadata.length()) metadata.get(j).populateMediaMetadata(builder)
            }
        }
        val tags = builder.build()
        val title = tags.title?.toString()?.takeIf { it.isNotBlank() }
        val artist = (tags.artist ?: tags.albumArtist)?.toString()?.takeIf { it.isNotBlank() }
        val album = tags.albumTitle?.toString()?.takeIf { it.isNotBlank() }
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        val number = (tags.discNumber ?: 0) * 1000 + (tags.trackNumber ?: 0)

        scope.launch { repository.saveTags(id, title, artist, album, duration, number) }

        if (title == null && artist == null && album == null) return
        val shown = item.mediaMetadata
        if (title == shown.title?.toString() && artist == shown.artist?.toString() && album == shown.albumTitle?.toString()) return
        val updated = item.buildUpon()
            .setMediaMetadata(
                shown.buildUpon().apply {
                    title?.let { setTitle(it) }
                    artist?.let { setArtist(it) }
                    album?.let { setAlbumTitle(it) }
                }.build(),
            )
            .build()
        // Same uri, so the player keeps playing without loading the file again.
        player.replaceMediaItem(player.currentMediaItemIndex, updated)
    }
}