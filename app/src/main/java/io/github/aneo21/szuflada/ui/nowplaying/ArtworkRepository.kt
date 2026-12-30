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
package io.github.aneo21.szuflada.ui.nowplaying

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Size
import androidx.core.net.toUri
import androidx.palette.graphics.Palette
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val COVER_SIZE_PX = 800
private const val CACHE_SIZE = 6

/** A cover and the colour that dominates it (null when it has none that can be picked). */
class Artwork(val bitmap: Bitmap, val dominantColor: Int?)

/** Loads covers of local tracks through the system thumbnail API and keeps a few in memory. */
@Singleton
class ArtworkRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val cache = LruCache<String, Artwork>(CACHE_SIZE)

    /** Returns null when the file has no cover or it cannot be read. */
    suspend fun load(uri: String): Artwork? = withContext(Dispatchers.IO) {
        cache.get(uri)?.let { return@withContext it }
        runCatching {
            val bitmap = context.contentResolver.loadThumbnail(
                uri.toUri(),
                Size(COVER_SIZE_PX, COVER_SIZE_PX),
                null,
            )
            val palette = Palette.from(bitmap).generate()
            Artwork(bitmap, palette.dominantSwatch?.rgb ?: palette.getMutedColor(0).takeIf { it != 0 })
        }.getOrNull()?.also { cache.put(uri, it) }
    }
}