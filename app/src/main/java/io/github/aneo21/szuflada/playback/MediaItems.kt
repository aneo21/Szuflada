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

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import io.github.aneo21.szuflada.data.SourceType
import io.github.aneo21.szuflada.data.TrackEntity
import io.github.aneo21.szuflada.onedrive.oneDriveCoverUri
import io.github.aneo21.szuflada.onedrive.oneDriveUri
import java.util.concurrent.atomic.AtomicLong

const val QUEUE_UID_KEY = "queue_uid"

private val nextUid = AtomicLong(1)

/**
 * The media id is the database id of the track, so queues can be saved and restored by id.
 * Each item also gets a unique queue id, because the same track may be queued more than once.
 */
fun TrackEntity.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(if (sourceType == SourceType.LOCAL) sourceId.toUri() else oneDriveUri(sourceId))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setDurationMs(durationMs.takeIf { it > 0 })
            .setArtworkUri(
                when (sourceType) {
                    SourceType.LOCAL -> sourceId.toUri()
                    SourceType.ONEDRIVE -> artworkSourceId?.let { oneDriveCoverUri(it) }
                },
            )
            .setExtras(Bundle().apply { putLong(QUEUE_UID_KEY, nextUid.getAndIncrement()) })
            .build(),
    )
    .build()