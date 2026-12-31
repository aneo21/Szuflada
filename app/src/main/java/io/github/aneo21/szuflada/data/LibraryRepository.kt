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
package io.github.aneo21.szuflada.data

import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Escapes LIKE wildcards in [query] and wraps it as a "contains" pattern (escape char `\`). */
fun likePattern(query: String): String {
    val escaped = query.trim()
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")
    return "%$escaped%"
}

@Singleton
class LibraryRepository @Inject constructor(
    private val database: SzufladaDatabase,
    private val trackDao: TrackDao,
    private val folderMemberDao: FolderMemberDao,
    private val localSource: LocalSource,
) {
    fun search(query: String): Flow<List<TrackEntity>> = trackDao.search(likePattern(query))

    fun searchAlbums(query: String): Flow<List<AlbumSummary>> = trackDao.searchAlbums(likePattern(query))

    fun searchArtists(query: String): Flow<List<ArtistSummary>> = trackDao.searchArtists(likePattern(query))

    fun tracksOfAlbum(album: String): Flow<List<TrackEntity>> = trackDao.observeByAlbum(album)

    fun tracksOfArtist(artist: String): Flow<List<TrackEntity>> = trackDao.observeByArtist(artist)

    suspend fun refreshLocal() = refresh(localSource)

    fun countOf(type: SourceType): Flow<Int> = trackDao.observeCount(type)

    suspend fun saveTags(id: Long, title: String?, artist: String?, album: String?, durationMs: Long, trackNumber: Int) =
        trackDao.saveTags(id, title, artist, album, durationMs, trackNumber)

    suspend fun folderArtwork(folderId: String): String? = trackDao.folderArtwork(folderId)

    suspend fun setFolderArtwork(folderId: String, imageId: String) = trackDao.setFolderArtwork(folderId, imageId)

    suspend fun clearArtwork(imageIds: Collection<String>) =
        imageIds.toList().chunked(500).forEach { trackDao.clearArtwork(it) }

    suspend fun deleteTracks(type: SourceType, sourceIds: Collection<String>) {
        sourceIds.toList().chunked(500).forEach { trackDao.deleteBySourceIds(type, it) }
    }

    /** Forgets every track of [type], for example after signing out of OneDrive. */
    suspend fun clearSource(type: SourceType) {
        database.withTransaction {
            trackDao.deleteBySource(type)
            if (type == SourceType.ONEDRIVE) folderMemberDao.deleteAll()
        }
    }

    /** Remembers the audio files of a OneDrive folder after a complete listing of it. */
    suspend fun saveFolderMembers(folderId: String, itemIds: Collection<String>) =
        folderMemberDao.replace(folderId, itemIds)

    /** Audio file ids of each of [folderIds], for the folders that were listed before. */
    fun observeFolderMembers(folderIds: List<String>): Flow<Map<String, Set<String>>> =
        folderMemberDao.observe(folderIds).map { rows ->
            rows.groupBy({ it.folderId }, { it.itemId }).mapValues { it.value.toSet() }
        }

    /**
     * Saves [tracks] from one source and returns them with database ids, in the same order.
     * Existing tracks keep their ids. Nothing is removed.
     */
    suspend fun saveTracks(tracks: List<TrackEntity>): List<TrackEntity> {
        if (tracks.isEmpty()) return emptyList()
        return database.withTransaction {
            val type = tracks.first().sourceType
            val existing = tracks.map { it.sourceId }.chunked(500)
                .flatMap { trackDao.getBySourceIds(type, it) }
                .associateBy { it.sourceId }
            trackDao.upsert(tracks.map { mergeWith(it, existing[it.sourceId]) })
            val saved = tracks.map { it.sourceId }.chunked(500)
                .flatMap { trackDao.getBySourceIds(type, it) }
                .associateBy { it.sourceId }
            tracks.mapNotNull { saved[it.sourceId] }
        }
    }

    /** Replaces the stored tracks of [source] with a fresh scan, keeping ids of unchanged tracks. */
    private suspend fun refresh(source: MusicSource) = replaceSource(source.type, source.loadTracks())

    /** Makes [scanned] the complete set of tracks of [type]. Ids of tracks that stay are kept. */
    suspend fun replaceSource(type: SourceType, scanned: List<TrackEntity>) {
        database.withTransaction {
            val existing = trackDao.allOf(type).associateBy { it.sourceId }
            trackDao.upsert(scanned.map { mergeWith(it, existing[it.sourceId]) })
            val current = scanned.mapTo(HashSet()) { it.sourceId }
            existing.filterKeys { it !in current }.values
                .map { it.id }
                .chunked(500)
                .forEach { trackDao.deleteByIds(it) }
        }
    }
}

/**
 * Prepares [new] for saving over [old]. The database id stays. When the tags of the file were read
 * during playback, they win over what the index or the file name says. Folder and cover are kept
 * when the new data does not know them.
 */
internal fun mergeWith(new: TrackEntity, old: TrackEntity?): TrackEntity = when {
    old == null -> new
    old.tagged -> new.copy(
        id = old.id,
        title = old.title,
        artist = old.artist ?: new.artist,
        album = old.album ?: new.album,
        durationMs = if (old.durationMs > 0) old.durationMs else new.durationMs,
        trackNumber = if (old.trackNumber > 0) old.trackNumber else new.trackNumber,
        tagged = true,
        folderId = new.folderId ?: old.folderId,
        artworkSourceId = new.artworkSourceId ?: old.artworkSourceId,
    )
    else -> new.copy(
        id = old.id,
        folderId = new.folderId ?: old.folderId,
        artworkSourceId = new.artworkSourceId ?: old.artworkSourceId,
    )
}