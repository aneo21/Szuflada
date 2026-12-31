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

import com.google.gson.JsonParser
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val GRAPH = "https://graph.microsoft.com/v1.0"
private const val SELECT = "id,name,size,folder,file,audio"
private const val DOWNLOAD_URL_TTL_MS = 10 * 60 * 1000L

class GraphException(val status: Int, message: String) : IOException(message)

/** Reads a personal OneDrive through Microsoft Graph. Only `Files.Read` is requested. */
@Singleton
class GraphClient @Inject constructor(
    private val auth: OneDriveAuth,
) {
    private class CachedUrl(val url: String, val loadedAt: Long)

    private val downloadUrls = HashMap<String, CachedUrl>()

    /** Folders and files directly inside [folderId], or the drive root when null. */
    suspend fun listChildren(folderId: String?): List<DriveItem> {
        val parent = if (folderId == null) "root" else "items/${URLEncoder.encode(folderId, "UTF-8")}"
        var url: String? = "$GRAPH/me/drive/$parent/children?\$select=$SELECT&\$top=200"
        val result = mutableListOf<DriveItem>()
        while (url != null) {
            val page = parseChildren(get(url))
            result += page.items
            url = page.nextLink
        }
        return result
    }

    /**
     * Walks the whole drive or [folderId] with its subfolders (or the changes since [deltaLink]) page by page and returns the link for
     * the next incremental run. Throws [GraphException] with status 410 when a full resync is needed.
     */
    suspend fun delta(
        deltaLink: String?,
        folderId: String? = null,
        onPage: suspend (List<DriveItem>) -> Unit,
    ): String {
        val start = folderId?.let { "$GRAPH/me/drive/items/${URLEncoder.encode(it, "UTF-8")}/delta" }
            ?: "$GRAPH/me/drive/root/delta"
        var url: String? = deltaLink ?: start
        var next: String? = null
        while (url != null) {
            val page = parseChildren(get(url))
            onPage(page.items)
            next = page.deltaLink ?: next
            url = page.nextLink
        }
        return next ?: throw GraphException(500, "Graph did not return a delta link")
    }

    /**
     * A short-lived pre-authenticated link to the file content. Links expire, so they are
     * fetched when playback opens the file and kept only for a few minutes.
     */
    suspend fun downloadUrl(itemId: String): String {
        val now = System.currentTimeMillis()
        synchronized(downloadUrls) {
            downloadUrls[itemId]?.takeIf { now - it.loadedAt < DOWNLOAD_URL_TTL_MS }?.let { return it.url }
        }
        val encoded = URLEncoder.encode(itemId, "UTF-8")
        // The link is part of the default item response. It is not returned when fields are selected.
        val body = get("$GRAPH/me/drive/items/$encoded")
        val link = JsonParser.parseString(body).asJsonObject.get("@microsoft.graph.downloadUrl")
            ?.takeIf { !it.isJsonNull }?.asString
            ?: redirectLocation("$GRAPH/me/drive/items/$encoded/content")
            ?: throw GraphException(404, "No download link for this item")
        synchronized(downloadUrls) { downloadUrls[itemId] = CachedUrl(link, now) }
        return link
    }

    /** A cover image, as a large thumbnail when OneDrive has one, else the original file. */
    suspend fun coverBytes(imageId: String): ByteArray {
        val encoded = URLEncoder.encode(imageId, "UTF-8")
        return try {
            getBytes("$GRAPH/me/drive/items/$encoded/thumbnails/0/large/content")
        } catch (e: GraphException) {
            if (e.status != 404) throw e
            getBytes("$GRAPH/me/drive/items/$encoded/content")
        }
    }

    private suspend fun getBytes(url: String): ByteArray {
        val token = auth.accessToken()
        return withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                val status = connection.responseCode
                if (status !in 200..299) throw GraphException(status, "HTTP $status")
                connection.inputStream.use { it.readBytes() }
            } finally {
                connection.disconnect()
            }
        }
    }

    /** The `Location` of the redirect Graph answers with for file content, or null. */
    private suspend fun redirectLocation(url: String): String? {
        val token = auth.accessToken()
        return withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                if (connection.responseCode in 300..399) connection.getHeaderField("Location") else null
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun get(url: String): String {
        val token = auth.accessToken()
        return withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Accept", "application/json")
                val status = connection.responseCode
                if (status in 200..299) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    val error = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw GraphException(status, graphErrorMessage(error) ?: "HTTP $status")
                }
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun graphErrorMessage(body: String): String? = runCatching {
        JsonParser.parseString(body).asJsonObject.getAsJsonObject("error").get("message").asString
    }.getOrNull()
}