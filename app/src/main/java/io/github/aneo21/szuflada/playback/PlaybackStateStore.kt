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
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

data class SavedQueue(
    val trackIds: List<Long>,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
)

fun encodeIds(ids: List<Long>): String = ids.joinToString(",")

fun decodeIds(value: String): List<Long> =
    value.split(',').mapNotNull { it.trim().toLongOrNull() }

private val Context.playbackDataStore by preferencesDataStore(name = "playback_state")

/** Remembers the queue, current track and position across app and service restarts. */
@Singleton
class PlaybackStateStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun save(queue: SavedQueue) {
        context.playbackDataStore.edit {
            it[QUEUE] = encodeIds(queue.trackIds)
            it[INDEX] = queue.index
            it[POSITION] = queue.positionMs
            it[SHUFFLE] = queue.shuffle
            it[REPEAT] = queue.repeatMode
        }
    }

    suspend fun clear() {
        context.playbackDataStore.edit { it.clear() }
    }

    suspend fun load(): SavedQueue? {
        val prefs = context.playbackDataStore.data.first()
        val ids = decodeIds(prefs[QUEUE].orEmpty())
        if (ids.isEmpty()) return null
        return SavedQueue(
            ids,
            prefs[INDEX] ?: 0,
            prefs[POSITION] ?: 0,
            prefs[SHUFFLE] ?: false,
            prefs[REPEAT] ?: 0,
        )
    }

    private companion object {
        val QUEUE = stringPreferencesKey("queue")
        val INDEX = intPreferencesKey("index")
        val POSITION = longPreferencesKey("position_ms")
        val SHUFFLE = booleanPreferencesKey("shuffle")
        val REPEAT = intPreferencesKey("repeat_mode")
    }
}