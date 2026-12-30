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
package io.github.aneo21.szuflada.ui.settings

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aneo21.szuflada.data.DEFAULT_LONG_FORM_MINUTES
import io.github.aneo21.szuflada.data.SettingsRepository
import io.github.aneo21.szuflada.car.CarBluetoothMonitor
import io.github.aneo21.szuflada.data.CarDevice
import io.github.aneo21.szuflada.data.LibraryRepository
import io.github.aneo21.szuflada.data.SourceType
import io.github.aneo21.szuflada.offline.OfflineRepository
import io.github.aneo21.szuflada.onedrive.IndexState
import io.github.aneo21.szuflada.onedrive.OneDriveIndexer
import io.github.aneo21.szuflada.onedrive.OneDriveAccount
import io.github.aneo21.szuflada.onedrive.OneDriveAuth
import javax.inject.Inject
import kotlinx.coroutines.delay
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
    repository: LibraryRepository,
) : ViewModel() {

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