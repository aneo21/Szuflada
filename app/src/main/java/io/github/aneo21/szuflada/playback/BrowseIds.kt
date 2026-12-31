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

/**
 * Ids of the browse tree shown in Android Auto. Folders are "playlists", "playlist:<id>", "albums",
 * "album:<name>", "artists", "artist:<name>" and "tracks". A playable track is "<folder>|<track id>",
 * so choosing it can queue the whole folder and start at that track.
 */
object BrowseIds {
    const val ROOT = "root"
    const val PLAYLISTS = "playlists"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val TRACKS = "tracks"

    private const val PLAYLIST = "playlist:"
    private const val ALBUM = "album:"
    private const val ARTIST = "artist:"

    fun playlist(id: Long) = "$PLAYLIST$id"
    fun album(name: String) = "$ALBUM$name"
    fun artist(name: String) = "$ARTIST$name"
    fun track(folder: String, trackId: Long) = "$folder|$trackId"

    sealed interface Folder {
        data object Playlists : Folder
        data object Albums : Folder
        data object Artists : Folder
        data object Tracks : Folder
        data class Playlist(val id: Long) : Folder
        data class Album(val name: String) : Folder
        data class Artist(val name: String) : Folder
    }

    fun parseFolder(id: String): Folder? = when {
        id == PLAYLISTS -> Folder.Playlists
        id == ALBUMS -> Folder.Albums
        id == ARTISTS -> Folder.Artists
        id == TRACKS -> Folder.Tracks
        id.startsWith(PLAYLIST) -> id.removePrefix(PLAYLIST).toLongOrNull()?.let { Folder.Playlist(it) }
        id.startsWith(ALBUM) -> Folder.Album(id.removePrefix(ALBUM))
        id.startsWith(ARTIST) -> Folder.Artist(id.removePrefix(ARTIST))
        else -> null
    }

    /** Splits a playable id into its folder id and track id, or returns null for other ids. */
    fun parseTrack(id: String): Pair<String, Long>? {
        val split = id.lastIndexOf('|')
        if (split <= 0) return null
        val trackId = id.substring(split + 1).toLongOrNull() ?: return null
        return id.substring(0, split) to trackId
    }
}