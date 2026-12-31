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

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.google.gson.Gson
import io.github.aneo21.szuflada.playback.EqPreset
import com.google.gson.reflect.TypeToken
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Tracks of at least this many minutes count as long-form unless the setting says otherwise. */
const val DEFAULT_LONG_FORM_MINUTES = 10

data class CarDevice(val address: String, val name: String)

/** A OneDrive folder chosen for the library. */
data class OneDriveFolder(val id: String, val name: String)

/** Top-level folders on the phone scanned by default: the Android music folder. */
val DEFAULT_LOCAL_FOLDERS = setOf("Music/")

private val gson = Gson()
private val folderListType = object : TypeToken<List<OneDriveFolder>>() {}.type

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /** Album cover and a background tinted with its dominant colour. On by default. */
    val showCovers: Flow<Boolean> = context.settingsDataStore.data.map { it[SHOW_COVERS] ?: true }

    suspend fun setShowCovers(enabled: Boolean) {
        context.settingsDataStore.edit { it[SHOW_COVERS] = enabled }
    }

    /** Tracks at least this long count as long-form (audiobook, podcast). 0 turns the feature off. */
    val longFormMinutes: Flow<Int> = context.settingsDataStore.data.map { it[LONG_FORM_MINUTES] ?: DEFAULT_LONG_FORM_MINUTES }

    suspend fun setLongFormMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[LONG_FORM_MINUTES] = minutes }
    }

    /** Playback speed remembered separately for long-form tracks and for short ones (music). */
    val speedLongForm: Flow<Float> = context.settingsDataStore.data.map { it[SPEED_LONG] ?: 1f }

    val speedShort: Flow<Float> = context.settingsDataStore.data.map { it[SPEED_SHORT] ?: 1f }

    suspend fun setSpeed(longForm: Boolean, speed: Float) {
        context.settingsDataStore.edit { it[if (longForm) SPEED_LONG else SPEED_SHORT] = speed }
    }

    val eqMusic: Flow<EqPreset> = context.settingsDataStore.data.map { preset(it[EQ_MUSIC]) }

    val eqLongForm: Flow<EqPreset> = context.settingsDataStore.data.map { preset(it[EQ_LONG_FORM]) }

    /** The user's own band levels in millibels for music, one per device band. */
    val eqCustomMusic: Flow<List<Int>> = context.settingsDataStore.data.map { levels(it[EQ_CUSTOM]) }

    /** The user's own band levels in millibels for long recordings. */
    val eqCustomLongForm: Flow<List<Int>> = context.settingsDataStore.data.map { levels(it[EQ_CUSTOM_LONG]) }

    private fun levels(value: String?): List<Int> = value.orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }

    suspend fun setEqPreset(longForm: Boolean, preset: EqPreset) {
        context.settingsDataStore.edit { it[if (longForm) EQ_LONG_FORM else EQ_MUSIC] = preset.name }
    }

    suspend fun setEqCustom(longForm: Boolean, levels: List<Int>) {
        context.settingsDataStore.edit { it[if (longForm) EQ_CUSTOM_LONG else EQ_CUSTOM] = levels.joinToString(",") }
    }

    private fun preset(name: String?): EqPreset =
        EqPreset.entries.firstOrNull { it.name == name } ?: EqPreset.NORMAL

    /** Top-level folders on the phone (like "Music/") whose audio goes into the library. */
    val localFolders: Flow<Set<String>> = context.settingsDataStore.data.map { it[LOCAL_FOLDERS] ?: DEFAULT_LOCAL_FOLDERS }

    suspend fun setLocalFolders(folders: Set<String>) {
        context.settingsDataStore.edit { it[LOCAL_FOLDERS] = folders }
    }

    /** OneDrive folders whose audio (with subfolders) goes into the library. Empty means the whole drive. */
    val oneDriveFolders: Flow<List<OneDriveFolder>> = context.settingsDataStore.data.map { prefs ->
        prefs[ONEDRIVE_FOLDERS]?.let { runCatching { gson.fromJson<List<OneDriveFolder>>(it, folderListType) }.getOrNull() }
            .orEmpty()
    }

    suspend fun setOneDriveFolders(folders: List<OneDriveFolder>) {
        context.settingsDataStore.edit { it[ONEDRIVE_FOLDERS] = gson.toJson(folders) }
    }

    /** Bluetooth device of the car that turns car mode on, or null when the feature is off. */
    val carDevice: Flow<CarDevice?> = context.settingsDataStore.data.map { prefs ->
        prefs[CAR_ADDRESS]?.let { CarDevice(it, prefs[CAR_NAME].orEmpty()) }
    }

    suspend fun setCarDevice(device: CarDevice?) {
        context.settingsDataStore.edit {
            if (device == null) {
                it.remove(CAR_ADDRESS)
                it.remove(CAR_NAME)
            } else {
                it[CAR_ADDRESS] = device.address
                it[CAR_NAME] = device.name
            }
        }
    }

    private companion object {
        val SHOW_COVERS = booleanPreferencesKey("show_covers")
        val LONG_FORM_MINUTES = intPreferencesKey("long_form_minutes")
        val SPEED_LONG = floatPreferencesKey("speed_long_form")
        val SPEED_SHORT = floatPreferencesKey("speed_short")
        val CAR_ADDRESS = stringPreferencesKey("car_bt_address")
        val CAR_NAME = stringPreferencesKey("car_bt_name")
        val LOCAL_FOLDERS = stringSetPreferencesKey("local_folders")
        val EQ_MUSIC = stringPreferencesKey("eq_music")
        val EQ_LONG_FORM = stringPreferencesKey("eq_long_form")
        // Kept for music, as it was the only custom setting at first.
        val EQ_CUSTOM = stringPreferencesKey("eq_custom")
        val EQ_CUSTOM_LONG = stringPreferencesKey("eq_custom_long")
        val ONEDRIVE_FOLDERS = stringPreferencesKey("onedrive_folders")
    }
}