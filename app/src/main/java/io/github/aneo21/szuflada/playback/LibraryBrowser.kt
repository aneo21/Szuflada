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

import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.PlaylistRepository
import io.github.aneo21.szuflada.data.TrackEntity
import kotlinx.coroutines.flow.first

/** Content style hints understood by Android Auto. */
private const val CONTENT_STYLE_BROWSABLE = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"
private const val CONTENT_STYLE_PLAYABLE = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
private const val STYLE_LIST = 1

/** Builds the library tree for Android Auto and other media browsers. */
class LibraryBrowser(
    private val context: Context,
    private val library: LibraryRepository,
    private val playlists: PlaylistRepository,
) {
    fun root(): MediaItem = folder(BrowseIds.ROOT, context.getString(R.string.app_name), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
        .buildUpon()
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(context.getString(R.string.app_name))
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                .setExtras(
                    Bundle().apply {
                        putInt(CONTENT_STYLE_BROWSABLE, STYLE_LIST)
                        putInt(CONTENT_STYLE_PLAYABLE, STYLE_LIST)
                    },
                )
                .build(),
        )
        .build()

    /** Children of [parentId], or null when the id is unknown. */
    suspend fun children(parentId: String): List<MediaItem>? {
        if (parentId == BrowseIds.ROOT) {
            return listOf(
                folder(BrowseIds.PLAYLISTS, context.getString(R.string.library_tab_playlists), MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                folder(BrowseIds.ALBUMS, context.getString(R.string.library_tab_albums), MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
                folder(BrowseIds.ARTISTS, context.getString(R.string.library_tab_artists), MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS),
                folder(BrowseIds.TRACKS, context.getString(R.string.library_tab_tracks), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
            )
        }
        return when (val folder = BrowseIds.parseFolder(parentId) ?: return null) {
            BrowseIds.Folder.Playlists -> playlists.search("").first().map {
                folder(BrowseIds.playlist(it.id), it.name, MediaMetadata.MEDIA_TYPE_PLAYLIST, subtitle = countLabel(it.trackCount))
            }
            BrowseIds.Folder.Albums -> library.searchAlbums("").first().map {
                folder(BrowseIds.album(it.name), it.name, MediaMetadata.MEDIA_TYPE_ALBUM, subtitle = it.artist)
            }
            BrowseIds.Folder.Artists -> library.searchArtists("").first().map {
                folder(BrowseIds.artist(it.name), it.name, MediaMetadata.MEDIA_TYPE_ARTIST, subtitle = countLabel(it.trackCount))
            }
            else -> tracksOf(folder).map { playable(parentId, it) }
        }
    }

    /** The tracks a folder plays, in order. */
    suspend fun tracksOf(folder: BrowseIds.Folder): List<TrackEntity> = when (folder) {
        BrowseIds.Folder.Tracks -> library.search("").first()
        is BrowseIds.Folder.Playlist -> playlists.tracksOf(folder.id)
        is BrowseIds.Folder.Album -> library.tracksOfAlbum(folder.name).first()
        is BrowseIds.Folder.Artist -> library.tracksOfArtist(folder.name).first()
        else -> emptyList()
    }

    /** Tracks whose title, artist or album contains [query], for voice search. */
    suspend fun search(query: String): List<TrackEntity> = library.search(query).first()

    private fun countLabel(count: Int) =
        context.resources.getQuantityString(R.plurals.track_count, count, count)

    private fun folder(id: String, title: String, type: Int, subtitle: String? = null): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(type)
                    .build(),
            )
            .build()

    private fun playable(folderId: String, track: TrackEntity): MediaItem {
        val item = track.toMediaItem()
        return item.buildUpon()
            .setMediaId(BrowseIds.track(folderId, track.id))
            .setMediaMetadata(
                item.mediaMetadata.buildUpon()
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .setSubtitle(track.artist)
                    .build(),
            )
            .build()
    }
}