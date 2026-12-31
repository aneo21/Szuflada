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
package io.github.aneo21.szuflada.ui.settings

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.DEFAULT_LONG_FORM_MINUTES
import io.github.aneo21.szuflada.data.SettingsRepository
import io.github.aneo21.szuflada.car.CarBluetoothMonitor
import io.github.aneo21.szuflada.data.CarDevice
import io.github.aneo21.szuflada.data.DEFAULT_LOCAL_FOLDERS
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.LocalFolder
import io.github.aneo21.szuflada.data.LocalSource
import io.github.aneo21.szuflada.data.OneDriveFolder
import io.github.aneo21.szuflada.onedrive.DriveItem
import io.github.aneo21.szuflada.playback.EqAvailability
import io.github.aneo21.szuflada.playback.EqPreset
import io.github.aneo21.szuflada.playback.EqualizerInfo
import io.github.aneo21.szuflada.onedrive.GraphClient
import io.github.aneo21.szuflada.ui.onedrive.Folder
import io.github.aneo21.szuflada.data.SourceType
import io.github.aneo21.szuflada.offline.OfflineRepository
import io.github.aneo21.szuflada.onedrive.IndexState
import io.github.aneo21.szuflada.onedrive.OneDriveIndexer
import io.github.aneo21.szuflada.onedrive.OneDriveAccount
import io.github.aneo21.szuflada.onedrive.OneDriveAuth
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val oneDriveAuth: OneDriveAuth,
    private val offlineRepository: OfflineRepository,
    private val indexer: OneDriveIndexer,
    private val carMonitor: CarBluetoothMonitor,
    private val repository: LibraryRepository,
    private val localSource: LocalSource,
    private val graph: GraphClient,
    equalizerInfo: EqualizerInfo,
) : ViewModel() {

    // --- Equalizer ---

    val eqAvailability: StateFlow<EqAvailability> = equalizerInfo.state

    val eqMusic: StateFlow<EqPreset> = settings.eqMusic
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EqPreset.NORMAL)

    val eqLongForm: StateFlow<EqPreset> = settings.eqLongForm
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EqPreset.NORMAL)

    val eqCustomMusic: StateFlow<List<Int>> = settings.eqCustomMusic
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val eqCustomLongForm: StateFlow<List<Int>> = settings.eqCustomLongForm
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setEqPreset(longForm: Boolean, preset: EqPreset) {
        viewModelScope.launch { settings.setEqPreset(longForm, preset) }
    }

    /** Stores one band of the user's own setting; the other bands keep their levels. */
    fun resetEqCustom(longForm: Boolean) {
        viewModelScope.launch { settings.setEqCustom(longForm, emptyList()) }
    }

    fun setEqBand(longForm: Boolean, band: Int, levelMb: Int, bandCount: Int) {
        viewModelScope.launch {
            val current = if (longForm) settings.eqCustomLongForm.first() else settings.eqCustomMusic.first()
            val levels = current.toMutableList()
            while (levels.size < bandCount) levels += 0
            levels[band] = levelMb
            settings.setEqCustom(longForm, levels)
        }
    }

    // --- Folders on the phone ---

    val localFolders: StateFlow<Set<String>> = settings.localFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DEFAULT_LOCAL_FOLDERS)

    /** Folders that hold music, loaded when the tab opens. */
    val localFolderOptions = MutableStateFlow<List<LocalFolder>>(emptyList())

    val localTrackCount: StateFlow<Int> = repository.countOf(SourceType.LOCAL)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun loadLocalFolders() {
        viewModelScope.launch {
            localFolderOptions.value = runCatching { localSource.folders() }.getOrDefault(emptyList())
        }
    }

    fun toggleLocalFolder(path: String) {
        viewModelScope.launch {
            val current = settings.localFolders.first()
            settings.setLocalFolders(if (path in current) current - path else current + path)
            repository.refreshLocal()
        }
    }

    fun rescanLocal() {
        viewModelScope.launch {
            repository.refreshLocal()
            loadLocalFolders()
        }
    }

    // --- OneDrive folders ---

    val oneDriveFolders: StateFlow<List<OneDriveFolder>> = settings.oneDriveFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun removeOneDriveFolder(folder: OneDriveFolder) {
        viewModelScope.launch {
            settings.setOneDriveFolders(settings.oneDriveFolders.first().filter { it.id != folder.id })
            indexer.resync()
        }
    }

    /** Folder picker: the path from the drive root, or null while the picker is closed. */
    val pickerPath = MutableStateFlow<List<Folder>?>(null)
    val pickerFolders = MutableStateFlow<List<DriveItem>>(emptyList())
    val pickerLoading = MutableStateFlow(false)
    val pickerError = MutableStateFlow<String?>(null)
    private var pickerJob: Job? = null

    fun openPicker() {
        pickerPath.value = listOf(Folder(null, ""))
        loadPicker(null)
    }

    fun pickerOpen(folder: DriveItem) {
        pickerPath.value = pickerPath.value.orEmpty() + Folder(folder.id, folder.name)
        loadPicker(folder.id)
    }

    fun pickerUp() {
        val path = pickerPath.value ?: return
        if (path.size <= 1) return
        pickerPath.value = path.dropLast(1)
        loadPicker(path.dropLast(1).last().id)
    }

    /** Adds the folder open in the picker to the library folders. */
    fun pickerChoose() {
        val current = pickerPath.value?.lastOrNull() ?: return
        val id = current.id ?: return
        closePicker()
        viewModelScope.launch {
            val folders = settings.oneDriveFolders.first()
            if (folders.none { it.id == id }) {
                settings.setOneDriveFolders(folders + OneDriveFolder(id, current.name))
                indexer.resync()
            }
        }
    }

    fun closePicker() {
        pickerJob?.cancel()
        pickerPath.value = null
        pickerFolders.value = emptyList()
    }

    private fun loadPicker(folderId: String?) {
        pickerJob?.cancel()
        pickerLoading.value = true
        pickerError.value = null
        pickerFolders.value = emptyList()
        pickerJob = viewModelScope.launch {
            try {
                pickerFolders.value = graph.listChildren(folderId).filter { it.isFolder }.sortedBy { it.name.lowercase() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pickerError.value = e.message ?: e.toString()
            } finally {
                pickerLoading.value = false
            }
        }
    }

    val indexState: StateFlow<IndexState> = indexer.state

    val oneDriveTrackCount: StateFlow<Int> = repository.countOf(SourceType.ONEDRIVE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun syncOneDrive() = indexer.sync()

    val carDevice: StateFlow<CarDevice?> = settings.carDevice
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun pairedDevices(): List<CarDevice> = carMonitor.pairedDevices()

    fun setCarDevice(device: CarDevice?) {
        viewModelScope.launch { settings.setCarDevice(device) }
    }

    val longFormMinutes: StateFlow<Int> = settings.longFormMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DEFAULT_LONG_FORM_MINUTES)

    fun setLongFormMinutes(minutes: Int) {
        viewModelScope.launch { settings.setLongFormMinutes(minutes) }
    }

    /** Disk space used by downloaded OneDrive files, in bytes. */
    val offlineBytes = MutableStateFlow(0L)

    val showCovers: StateFlow<Boolean> = settings.showCovers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val oneDrive: StateFlow<OneDriveAccount> = oneDriveAuth.account

    /** Text of the last sign-in failure, null when there is none. */
    val oneDriveError = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            runCatching { oneDriveAuth.initialize() }
                .onFailure { oneDriveError.value = it.message }
        }
    }

    fun refreshOfflineBytes() {
        offlineBytes.value = offlineRepository.usedBytes()
    }

    fun removeAllOffline() {
        offlineRepository.removeAll()
        viewModelScope.launch {
            // Removal runs in the download service. Check the size again once it had time to finish.
            delay(1_500)
            refreshOfflineBytes()
        }
    }

    fun setShowCovers(enabled: Boolean) {
        viewModelScope.launch { settings.setShowCovers(enabled) }
    }

    fun signInOneDrive(activity: Activity) {
        oneDriveError.value = null
        viewModelScope.launch {
            runCatching { oneDriveAuth.signIn(activity) }
                .onSuccess { indexer.sync() }
                .onFailure {
                    if (it !is OneDriveAuth.SignInCancelled) oneDriveError.value = it.message ?: it.toString()
                }
        }
    }

    fun signOutOneDrive() {
        oneDriveError.value = null
        viewModelScope.launch {
            runCatching { oneDriveAuth.signOut() }
                .onSuccess {
                    // Nothing of the signed-out account stays on the phone.
                    indexer.clear()
                    offlineRepository.removeAll()
                    refreshOfflineBytes()
                }
                .onFailure { oneDriveError.value = it.message ?: it.toString() }
        }
    }
}