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
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import io.github.aneo21.szuflada.onedrive.GraphClient
import io.github.aneo21.szuflada.onedrive.ONEDRIVE_SCHEME
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

private const val NOTIFICATION_ART_SIZE = 512

/**
 * Loads artwork for the notification and lock screen. An audio file from MediaStore has its cover
 * read through the system thumbnail API. Other uris go to the default loader.
 */
@OptIn(UnstableApi::class)
class SzufladaBitmapLoader(
    private val context: Context,
    private val graph: GraphClient,
) : BitmapLoader {

    private val delegate = DataSourceBitmapLoader.Builder(context).build()
    private val executor = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun supportsMimeType(mimeType: String): Boolean = delegate.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = delegate.decodeBitmap(data)

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        if (uri.scheme == ONEDRIVE_SCHEME) {
            executor.submit<Bitmap> {
                val bytes = runBlocking { graph.coverBytes(checkNotNull(uri.lastPathSegment)) }
                checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Not an image" }
            }
        } else if (uri.authority == MediaStore.AUTHORITY) {
            executor.submit<Bitmap> {
                context.contentResolver.loadThumbnail(uri, Size(NOTIFICATION_ART_SIZE, NOTIFICATION_ART_SIZE), null)
            }
        } else {
            delegate.loadBitmap(uri)
        }
}