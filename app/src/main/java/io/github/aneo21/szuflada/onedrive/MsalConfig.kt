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
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import io.github.aneo21.szuflada.BuildConfig
import java.io.File
import java.net.URLEncoder

/** Id of the app registration in Microsoft Entra (Azure). It is public, not a secret. */
const val MSAL_CLIENT_ID = "b937e69d-9381-4d42-892c-8c0078ee52cc"

/** The redirect MSAL returns to; it must match a redirect registered in Azure for this signing key. */
fun msalRedirectUri(packageName: String, signatureHash: String): String =
    "msauth://$packageName/${URLEncoder.encode(signatureHash, "UTF-8")}"

/**
 * Writes the MSAL configuration for the key this build is signed with and returns the file.
 * The hash comes from the build (see app/build.gradle.kts), so debug and release builds each
 * use their own redirect without editing files by hand.
 */
fun writeMsalConfig(context: Context): File {
    val config = JsonObject().apply {
        addProperty("client_id", MSAL_CLIENT_ID)
        addProperty("authorization_user_agent", "DEFAULT")
        addProperty("redirect_uri", msalRedirectUri(context.packageName, BuildConfig.MSAL_SIGNATURE_HASH))
        addProperty("account_mode", "SINGLE")
        addProperty("broker_redirect_uri_registered", false)
        add(
            "authorities",
            JsonArray().apply {
                add(
                    JsonObject().apply {
                        addProperty("type", "AAD")
                        add("audience", JsonObject().apply { addProperty("type", "PersonalMicrosoftAccount") })
                    },
                )
            },
        )
    }
    return File(context.noBackupFilesDir, "msal_config.json").apply { writeText(config.toString()) }
}