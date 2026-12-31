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

import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import java.io.IOException
import kotlinx.coroutines.runBlocking

const val ONEDRIVE_SCHEME = "onedrive"

/** The uri the player uses for a OneDrive file. The real link is looked up when it is opened. */
fun oneDriveUri(itemId: String): Uri =
    Uri.Builder().scheme(ONEDRIVE_SCHEME).authority("item").appendPath(itemId).build()

/** The uri of a OneDrive image used as a cover. Loaded through [GraphClient.coverBytes]. */
fun oneDriveCoverUri(imageId: String): Uri =
    Uri.Builder().scheme(ONEDRIVE_SCHEME).authority("cover").appendPath(imageId).build()

/** Replaces `onedrive://item/<id>` with a fresh download link. Runs on the player loading thread. */
@OptIn(UnstableApi::class)
class OneDriveDataSourceResolver(private val graph: GraphClient) : ResolvingDataSource.Resolver {

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.scheme != ONEDRIVE_SCHEME) return dataSpec
        val itemId = dataSpec.uri.lastPathSegment ?: throw IOException("Missing OneDrive item id")
        val link = try {
            runBlocking { graph.downloadUrl(itemId) }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("Could not get the OneDrive link", e)
        }
        return dataSpec.withUri(link.toUri())
    }
}