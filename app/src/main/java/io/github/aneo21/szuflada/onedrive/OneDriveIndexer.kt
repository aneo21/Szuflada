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
 */
package io.github.aneo21.szuflada.onedrive

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.SourceType
import io.github.aneo21.szuflada.data.TrackEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
private val DELTA_LINK = stringPreferencesKey("delta_link")
private val LAST_SYNC = longPreferencesKey("last_sync")

private const val SYNC_INTERVAL_MS = 6 * 60 * 60 * 1000L

/**
 * Keeps a list of all audio files in OneDrive in the library, so they show up in search, albums
 * and artists. The first run reads the whole drive, later runs only the changes (Graph delta).
 */
@Singleton
class OneDriveIndexer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: OneDriveAuth,
    private val graph: GraphClient,
    private val repository: LibraryRepository,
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
            val last = context.indexDataStore.data.first()[LAST_SYNC] ?: 0L
            if (System.currentTimeMillis() - last >= SYNC_INTERVAL_MS) sync()
        }
    }

    fun sync() {
        if (job?.isActive == true) return
        job = scope.launch {
            runCatching { auth.initialize() }
            if (auth.account.value !is OneDriveAccount.SignedIn) return@launch
            _state.update { it.copy(running = true, found = 0, error = null) }
            try {
                val link = context.indexDataStore.data.first()[DELTA_LINK]
                val next = try {
                    if (link == null) fullSync() else incrementalSync(link)
                } catch (e: GraphException) {
                    if (e.status != 410) throw e
                    fullSync()
                }
                val now = System.currentTimeMillis()
                context.indexDataStore.edit {
                    it[DELTA_LINK] = next
                    it[LAST_SYNC] = now
                }
                _state.update { it.copy(running = false, lastSyncAt = now) }
            } catch (e: CancellationException) {
                _state.update { it.copy(running = false) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(running = false, error = e.message ?: e.toString()) }
            }
        }
    }

    /** Forgets the index, for example after signing out. */
    suspend fun clear() {
        job?.cancel()
        context.indexDataStore.edit { it.clear() }
        repository.clearSource(SourceType.ONEDRIVE)
        _state.value = IndexState()
    }

    private suspend fun fullSync(): String {
        val tracks = mutableListOf<TrackEntity>()
        val next = graph.delta(null) { page ->
            page.filter { it.isAudio }.forEach { tracks += it.toTrack() }
            _state.update { it.copy(found = tracks.size) }
        }
        repository.replaceSource(SourceType.ONEDRIVE, tracks)
        return next
    }

    private suspend fun incrementalSync(link: String): String = graph.delta(link) { page ->
        val (removed, changed) = page.partition { it.deleted }
        val audio = changed.filter { it.isAudio }
        repository.saveTracks(audio.map { it.toTrack() })
        // A file renamed to a non-audio name, or deleted, leaves the library.
        val gone = removed.map { it.id } + changed.filter { !it.isFolder && !it.isAudio }.map { it.id }
        if (gone.isNotEmpty()) repository.deleteTracks(SourceType.ONEDRIVE, gone)
        _state.update { it.copy(found = it.found + audio.size) }
    }
}