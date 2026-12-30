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

import android.Manifest
import android.content.pm.PackageManager
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.core.content.ContextCompat
import android.text.format.Formatter
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.onedrive.OneDriveAccount

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val showCovers by viewModel.showCovers.collectAsStateWithLifecycle()
    val oneDrive by viewModel.oneDrive.collectAsStateWithLifecycle()
    val oneDriveError by viewModel.oneDriveError.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val context = LocalContext.current
    val offlineBytes by viewModel.offlineBytes.collectAsStateWithLifecycle()
    val longFormMinutes by viewModel.longFormMinutes.collectAsStateWithLifecycle()
    val indexState by viewModel.indexState.collectAsStateWithLifecycle()
    val oneDriveTracks by viewModel.oneDriveTrackCount.collectAsStateWithLifecycle()
    var confirmRemoval by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.refreshOfflineBytes() }

    if (confirmRemoval) {
        AlertDialog(
            onDismissRequest = { confirmRemoval = false },
            title = { Text(stringResource(R.string.settings_offline_remove_title)) },
            text = { Text(stringResource(R.string.settings_offline_remove_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemoval = false
                        viewModel.removeAllOffline()
                    },
                ) { Text(stringResource(R.string.settings_offline_remove_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoval = false }) {
                    Text(stringResource(R.string.settings_offline_remove_cancel))
                }
            },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_onedrive_title)) },
            supportingContent = {
                Text(
                    oneDriveError
                        ?: when (val account = oneDrive) {
                            is OneDriveAccount.SignedIn ->
                                stringResource(R.string.settings_onedrive_signed_in, account.username)
                            OneDriveAccount.SignedOut -> stringResource(R.string.settings_onedrive_signed_out)
                            OneDriveAccount.Unknown -> stringResource(R.string.settings_onedrive_loading)
                        },
                )
            },
            trailingContent = {
                when (oneDrive) {
                    is OneDriveAccount.SignedIn -> OutlinedButton(onClick = viewModel::signOutOneDrive) {
                        Text(stringResource(R.string.settings_onedrive_sign_out))
                    }
                    OneDriveAccount.SignedOut -> OutlinedButton(
                        onClick = { activity?.let(viewModel::signInOneDrive) },
                    ) {
                        Text(stringResource(R.string.settings_onedrive_sign_in))
                    }
                    OneDriveAccount.Unknown -> Unit
                }
            },
        )
        if (oneDrive is OneDriveAccount.SignedIn) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_index_title)) },
                supportingContent = {
                    Text(
                        when {
                            indexState.running ->
                                stringResource(R.string.settings_index_running, indexState.found)
                            indexState.error != null ->
                                stringResource(R.string.settings_index_error, indexState.error.orEmpty())
                            else -> {
                                val count = pluralStringResource(R.plurals.track_count, oneDriveTracks, oneDriveTracks)
                                val last = indexState.lastSyncAt
                                if (last == null) count
                                else stringResource(
                                    R.string.settings_index_done,
                                    count,
                                    DateUtils.getRelativeTimeSpanString(last).toString(),
                                )
                            }
                        },
                    )
                },
                trailingContent = {
                    OutlinedButton(onClick = viewModel::syncOneDrive, enabled = !indexState.running) {
                        Text(stringResource(R.string.settings_index_refresh))
                    }
                },
            )
        }
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_offline_title)) },
            supportingContent = {
                Text(stringResource(R.string.settings_offline_summary, Formatter.formatFileSize(context, offlineBytes)))
            },
            trailingContent = {
                OutlinedButton(onClick = { confirmRemoval = true }, enabled = offlineBytes > 0) {
                    Text(stringResource(R.string.settings_offline_remove_all))
                }
            },
        )
        CarSetting(viewModel)
        LongFormSetting(
            minutes = longFormMinutes,
            onChange = viewModel::setLongFormMinutes,
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_covers_title)) },
            supportingContent = { Text(stringResource(R.string.settings_covers_summary)) },
            trailingContent = {
                Switch(checked = showCovers, onCheckedChange = viewModel::setShowCovers)
            },
        )
    }
}

private val LONG_FORM_OPTIONS = listOf(5, 10, 20, 30, 0)

@Composable
private fun LongFormSetting(minutes: Int, onChange: (Int) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_longform_title)) },
        supportingContent = { Text(stringResource(R.string.settings_longform_summary)) },
        trailingContent = {
            Box {
                OutlinedButton(onClick = { menu = true }) {
                    Text(longFormLabel(minutes))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    LONG_FORM_OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(longFormLabel(option)) },
                            onClick = {
                                menu = false
                                onChange(option)
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun longFormLabel(minutes: Int): String =
    if (minutes == 0) stringResource(R.string.settings_longform_off)
    else stringResource(R.string.tools_sleep_minutes, minutes)

@Composable
private fun CarSetting(viewModel: SettingsViewModel) {
    val car by viewModel.carDevice.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) choosing = true
    }
    val context = LocalContext.current

    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_car_title)) },
        supportingContent = {
            Text(
                car?.let { stringResource(R.string.settings_car_selected, it.name) }
                    ?: stringResource(R.string.settings_car_off),
            )
        },
        trailingContent = {
            OutlinedButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) choosing = true else permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
                },
            ) {
                Text(stringResource(R.string.settings_car_choose))
            }
        },
    )

    if (choosing) {
        val devices = remember { viewModel.pairedDevices() }
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.settings_car_dialog_title)) },
            text = {
                if (devices.isEmpty()) {
                    Text(stringResource(R.string.settings_car_none_paired))
                } else {
                    LazyColumn {
                        items(devices, key = { it.address }) { device ->
                            ListItem(
                                headlineContent = { Text(device.name) },
                                modifier = Modifier.clickable {
                                    viewModel.setCarDevice(device)
                                    choosing = false
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosing = false }) {
                    Text(stringResource(R.string.settings_offline_remove_cancel))
                }
            },
            dismissButton = {
                if (car != null) {
                    TextButton(
                        onClick = {
                            viewModel.setCarDevice(null)
                            choosing = false
                        },
                    ) { Text(stringResource(R.string.settings_car_turn_off)) }
                }
            },
        )
    }
}