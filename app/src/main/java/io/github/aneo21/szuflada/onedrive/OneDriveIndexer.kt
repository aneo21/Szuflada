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
package io.github.aneo21.szuflada.onedrive

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.SettingsRepository
import io.github.aneo21.szuflada.data.SourceType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IndexState(
    val running: Boolean = false,
    /** Audio files seen during the current run. */
    val found: Int = 0,
    val lastSyncAt: Long? = null,
    val error: String? = null,
)

private val Context.indexDataStore by preferencesDataStore(name = "onedrive_index")
private val DELTA_LINKS = stringPreferencesKey("delta_links")
private val LAST_SYNC = longPreferencesKey("last_sync")
private val FORMAT = intPreferencesKey("format")

/** Raised when the index stores more than before, so the next run reads everything again. */
private const val INDEX_FORMAT = 3

/** Key of the whole drive in the map of delta links. */
private const val WHOLE_DRIVE = "root"

private const val SYNC_INTERVAL_MS = 6 * 60 * 60 * 1000L

private val gson = Gson()
private val linksType = object : TypeToken<Map<String, String>>() {}.type

/**
 * Keeps a list of the audio files in OneDrive in the library, so they show up in search, albums
 * and artists. It reads the whole drive, or only the folders chosen in Settings (with their
 * subfolders). The first run reads everything, later runs only the changes (Graph delta).
 */
@Singleton
class OneDriveIndexer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: OneDriveAuth,
    private val graph: GraphClient,
    private val repository: LibraryRepository,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private val _state = MutableStateFlow(IndexState())
    val state: StateFlow<IndexState> = _state.asStateFlow()

    init {
        scope.launch {
            val last = context.indexDataStore.data.first()[LAST_SYNC]
            _state.update { it.copy(lastSyncAt = last) }
        }
    }

    /** Runs a sync when the last one is older than a few hours. Does nothing when signed out. */
    fun syncIfDue() {
        scope.launch {
            val prefs = context.indexDataStore.data.first()
            val last = prefs[LAST_SYNC] ?: 0L
            val outdated = prefs[LAST_SYNC] != null && prefs[FORMAT] != INDEX_FORMAT
            if (outdated || System.currentTimeMillis() - last >= SYNC_INTERVAL_MS) sync()
        }
    }

    fun sync() {
        if (job?.isActive == true) return
        job = scope.launch { run() }
    }

    /** Reads the chosen folders again from scratch, for example after the choice changed. */
    fun resync() {
        scope.launch {
            job?.cancelAndJoin()
            context.indexDataStore.edit { it.remove(DELTA_LINKS) }
            job = scope.launch { run() }
        }
    }

    /** Forgets the index, for example after signing out. */
    suspend fun clear() {
        job?.cancelAndJoin()
        context.indexDataStore.edit { it.clear() }
        repository.clearSource(SourceType.ONEDRIVE)
        _state.value = IndexState()
    }

    private suspend fun run() {
        runCatching { auth.initialize() }
        if (auth.account.value !is OneDriveAccount.SignedIn) return
        _state.update { it.copy(running = true, found = 0, error = null) }
        try {
            val scopes = settings.oneDriveFolders.first().map { it.id }.ifEmpty { listOf(WHOLE_DRIVE) }
            val prefs = context.indexDataStore.data.first()
            val links: Map<String, String> = prefs[DELTA_LINKS]
                ?.takeIf { prefs[FORMAT] == INDEX_FORMAT }
                ?.let { runCatching { gson.fromJson<Map<String, String>>(it, linksType) }.getOrNull() }
                .orEmpty()
            val next = if (scopes.all { it in links }) {
                try {
                    incrementalSync(scopes, links)
                } catch (e: GraphException) {
                    if (e.status != 410) throw e
                    fullSync(scopes)
                }
            } else {
                fullSync(scopes)
            }
            val now = System.currentTimeMillis()
            context.indexDataStore.edit {
                it[DELTA_LINKS] = gson.toJson(next)
                it[LAST_SYNC] = now
                it[FORMAT] = INDEX_FORMAT
            }
            _state.update { it.copy(running = false, lastSyncAt = now) }
        } catch (e: CancellationException) {
            _state.update { it.copy(running = false) }
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(running = false, error = e.message ?: e.toString()) }
        }
    }

    private fun folderOf(scope: String): String? = scope.takeIf { it != WHOLE_DRIVE }

    private suspend fun fullSync(scopes: List<String>): Map<String, String> {
        val audio = LinkedHashMap<String, DriveItem>()
        val images = HashMap<String, MutableList<DriveItem>>()
        val links = HashMap<String, String>()
        for (scope in scopes) {
            links[scope] = graph.delta(null, folderOf(scope)) { page ->
                page.forEach { item ->
                    val parent = item.parentId
                    when {
                        item.isAudio -> audio[item.id] = item
                        item.isImage && parent != null -> images.getOrPut(parent) { mutableListOf() } += item
                    }
                }
                _state.update { it.copy(found = audio.size) }
            }
        }
        val covers = images.mapValues { pickCover(it.value)?.id }
        repository.replaceSource(SourceType.ONEDRIVE, audio.values.map { it.toTrack(covers[it.parentId]) })
        return links
    }

    private suspend fun incrementalSync(scopes: List<String>, links: Map<String, String>): Map<String, String> {
        val next = HashMap<String, String>()
        for (scope in scopes) {
            next[scope] = graph.delta(links.getValue(scope), folderOf(scope)) { page ->
                val (removed, changed) = page.partition { it.deleted }
                val audio = changed.filter { it.isAudio }
                repository.saveTracks(audio.map { it.toTrack(it.parentId?.let { folder -> repository.folderArtwork(folder) }) })
                // A new cover name wins; any other image is used only when the folder has no cover yet.
                changed.filter { it.isImage }.forEach { image ->
                    val folder = image.parentId ?: return@forEach
                    if (isCoverName(image.name) || repository.folderArtwork(folder) == null) {
                        repository.setFolderArtwork(folder, image.id)
                    }
                }
                if (removed.isNotEmpty()) repository.clearArtwork(removed.map { it.id })
                // A file renamed to a non-audio name, deleted, or moved out of the folder leaves the library.
                val gone = removed.map { it.id } + changed.filter { !it.isFolder && !it.isAudio }.map { it.id }
                if (gone.isNotEmpty()) repository.deleteTracks(SourceType.ONEDRIVE, gone)
                _state.update { it.copy(found = it.found + audio.size) }
            }
        }
        return next
    }
}