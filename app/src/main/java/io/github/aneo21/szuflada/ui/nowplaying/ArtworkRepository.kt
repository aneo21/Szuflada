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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.util.Size
import androidx.core.net.toUri
import androidx.palette.graphics.Palette
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.aneo21.szuflada.onedrive.GraphClient
import io.github.aneo21.szuflada.onedrive.ONEDRIVE_SCHEME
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
    private val graph: GraphClient,
) {
    private val cache = LruCache<String, Artwork>(CACHE_SIZE)

    /** Decodes a cover the player read from the file. [key] identifies it in the cache. */
    suspend fun decode(key: String, data: ByteArray): Artwork? = withContext(Dispatchers.Default) {
        cache.get(key)?.let { return@withContext it }
        runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, options)
            var sample = 1
            while (options.outWidth / (sample * 2) >= COVER_SIZE_PX && options.outHeight / (sample * 2) >= COVER_SIZE_PX) {
                sample *= 2
            }
            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return@runCatching null
            toArtwork(bitmap)
        }.getOrNull()?.also { cache.put(key, it) }
    }

    private fun toArtwork(bitmap: Bitmap): Artwork {
        val palette = Palette.from(bitmap).generate()
        return Artwork(bitmap, palette.dominantSwatch?.rgb ?: palette.getMutedColor(0).takeIf { it != 0 })
    }

    /** Returns null when the file has no cover or it cannot be read. */
    suspend fun load(uri: String): Artwork? = withContext(Dispatchers.IO) {
        cache.get(uri)?.let { return@withContext it }
        val parsed = uri.toUri()
        if (parsed.scheme == ONEDRIVE_SCHEME) {
            val imageId = parsed.lastPathSegment ?: return@withContext null
            val bytes = runCatching { graph.coverBytes(imageId) }.getOrNull() ?: return@withContext null
            return@withContext decode(uri, bytes)
        }
        runCatching {
            val bitmap = context.contentResolver.loadThumbnail(
                uri.toUri(),
                Size(COVER_SIZE_PX, COVER_SIZE_PX),
                null,
            )
            toArtwork(bitmap)
        }.getOrNull()?.also { cache.put(uri, it) }
    }
}