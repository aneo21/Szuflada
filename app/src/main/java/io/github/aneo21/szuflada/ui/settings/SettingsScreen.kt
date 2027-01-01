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

import android.Manifest
import android.content.pm.PackageManager
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.onedrive.OneDriveAccount
import io.github.aneo21.szuflada.playback.EqAvailability
import io.github.aneo21.szuflada.playback.EqPreset
import java.util.Locale
import kotlin.math.roundToInt

private enum class SettingsTab(val label: Int) {
    GENERAL(R.string.settings_tab_general),
    PHONE(R.string.settings_tab_phone),
    ONEDRIVE(R.string.settings_tab_onedrive),
}

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    var tab by rememberSaveable { mutableIntStateOf(SettingsTab.GENERAL.ordinal) }
    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            SettingsTab.entries.forEach { entry ->
                Tab(
                    selected = tab == entry.ordinal,
                    onClick = { tab = entry.ordinal },
                    text = { Text(stringResource(entry.label)) },
                )
            }
        }
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (SettingsTab.entries[tab]) {
                SettingsTab.GENERAL -> GeneralTab(viewModel)
                SettingsTab.PHONE -> PhoneTab(viewModel)
                SettingsTab.ONEDRIVE -> OneDriveTab(viewModel)
            }
        }
    }
}

// ---------------------------------------------------------------- General

@Composable
private fun GeneralTab(viewModel: SettingsViewModel) {
    val showCovers by viewModel.showCovers.collectAsStateWithLifecycle()
    val longFormMinutes by viewModel.longFormMinutes.collectAsStateWithLifecycle()
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_covers_title)) },
        supportingContent = { Text(stringResource(R.string.settings_covers_summary)) },
        trailingContent = { Switch(checked = showCovers, onCheckedChange = viewModel::setShowCovers) },
    )
    LongFormSetting(minutes = longFormMinutes, onChange = viewModel::setLongFormMinutes)
    CarSetting(viewModel)
    HorizontalDivider()
    EqualizerSection(viewModel)
    HorizontalDivider()
    var licenses by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_licenses_title)) },
        supportingContent = { Text(stringResource(R.string.settings_licenses_summary)) },
        modifier = Modifier.clickable { licenses = true },
    )
    if (licenses) LicensesDialog(onClose = { licenses = false })
    val uriHandler = LocalUriHandler.current
    val privacyUrl = stringResource(R.string.settings_privacy_url)
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_privacy_title)) },
        supportingContent = { Text(privacyUrl) },
        modifier = Modifier.clickable { uriHandler.openUri(privacyUrl) },
    )
}

private val EQ_LABELS = mapOf(
    EqPreset.NORMAL to R.string.eq_normal,
    EqPreset.SPEECH to R.string.eq_speech,
    EqPreset.BASS to R.string.eq_bass,
    EqPreset.TREBLE to R.string.eq_treble,
    EqPreset.CUSTOM to R.string.eq_custom,
)

@Composable
private fun EqualizerSection(viewModel: SettingsViewModel) {
    val availability by viewModel.eqAvailability.collectAsStateWithLifecycle()
    val music by viewModel.eqMusic.collectAsStateWithLifecycle()
    val longForm by viewModel.eqLongForm.collectAsStateWithLifecycle()
    val customMusic by viewModel.eqCustomMusic.collectAsStateWithLifecycle()
    val customLongForm by viewModel.eqCustomLongForm.collectAsStateWithLifecycle()

    SectionHeader(R.string.settings_eq_title, R.string.settings_eq_summary)
    if (availability is EqAvailability.Unsupported) {
        Text(stringResource(R.string.settings_eq_unsupported), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        return
    }
    // The sliders live in a dialog: on the scrolling settings page a vertical swipe would move them.
    var editing by remember { mutableStateOf<Boolean?>(null) }
    EqPresetRow(R.string.settings_eq_music, music, onEdit = { editing = false }) { viewModel.setEqPreset(false, it) }
    EqPresetRow(R.string.settings_eq_longform, longForm, onEdit = { editing = true }) { viewModel.setEqPreset(true, it) }

    editing?.let { forLongForm ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = {
                Text(stringResource(if (forLongForm) R.string.settings_eq_custom_longform else R.string.settings_eq_custom_music))
            },
            text = {
                CustomBands(availability, if (forLongForm) customLongForm else customMusic) { band, level, count ->
                    viewModel.setEqBand(forLongForm, band, level, count)
                }
            },
            confirmButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.settings_eq_done)) } },
            dismissButton = {
                TextButton(onClick = { viewModel.resetEqCustom(forLongForm) }) { Text(stringResource(R.string.settings_eq_reset)) }
            },
        )
    }
}

/**
 * Vertical sliders, one per band, with the highest frequency on the left and the lowest on the
 * right. The level is shown above each slider and the frequency below it.
 */
@Composable
private fun CustomBands(
    availability: EqAvailability,
    levels: List<Int>,
    onChange: (band: Int, levelMb: Int, bandCount: Int) -> Unit,
) {
    val bands = (availability as? EqAvailability.Ready)?.bands
    if (bands == null) {
        Text(stringResource(R.string.settings_eq_unknown), modifier = Modifier.padding(16.dp))
        return
    }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        bands.centerHz.indices.reversed().forEach { band ->
            var level by remember(band, levels) { mutableFloatStateOf(levels.getOrElse(band) { 0 }.toFloat()) }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.settings_eq_db, level / 100f), style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = level,
                    onValueChange = { level = it },
                    onValueChangeFinished = { onChange(band, level.roundToInt(), bands.centerHz.size) },
                    valueRange = bands.minMb.toFloat()..bands.maxMb.toFloat(),
                    modifier = Modifier.height(EQ_SLIDER_HEIGHT).vertical(),
                )
                Text(frequencyLabel(bands.centerHz[band]), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private val EQ_SLIDER_HEIGHT = 180.dp

/** Turns a horizontal component upright: its start goes to the bottom, its end to the top. */
private fun Modifier.vertical(): Modifier = this
    .graphicsLayer {
        rotationZ = 270f
        transformOrigin = TransformOrigin(0f, 0f)
    }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(
            Constraints(
                minWidth = constraints.minHeight,
                maxWidth = constraints.maxHeight,
                minHeight = constraints.minWidth,
                maxHeight = constraints.maxWidth,
            ),
        )
        layout(placeable.height, placeable.width) { placeable.place(-placeable.width, 0) }
    }
@Composable
private fun EqPresetRow(label: Int, value: EqPreset, onEdit: () -> Unit, onChange: (EqPreset) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(label)) },
        supportingContent = if (value == EqPreset.CUSTOM) {
            { TextButton(onClick = onEdit) { Text(stringResource(R.string.settings_eq_edit)) } }
        } else {
            null
        },
        trailingContent = {
            Box {
                OutlinedButton(onClick = { menu = true }) { Text(stringResource(EQ_LABELS.getValue(value))) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    EqPreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = { Text(stringResource(EQ_LABELS.getValue(preset))) },
                            onClick = {
                                menu = false
                                onChange(preset)
                                if (preset == EqPreset.CUSTOM) onEdit()
                            },
                        )
                    }
                }
            }
        },
    )
}

private fun frequencyLabel(hz: Int): String =
    if (hz < 1000) "$hz Hz" else String.format(Locale.getDefault(), "%.1f kHz", hz / 1000f)

private val LONG_FORM_OPTIONS = listOf(5, 10, 20, 30, 0)

@Composable
private fun LongFormSetting(minutes: Int, onChange: (Int) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_longform_title)) },
        supportingContent = { Text(stringResource(R.string.settings_longform_summary)) },
        trailingContent = {
            Box {
                OutlinedButton(onClick = { menu = true }) { Text(longFormLabel(minutes)) }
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
            ) { Text(stringResource(R.string.settings_car_choose)) }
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
                TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.settings_offline_remove_cancel)) }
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

// ---------------------------------------------------------------- On this phone

@Composable
private fun PhoneTab(viewModel: SettingsViewModel) {
    val selected by viewModel.localFolders.collectAsStateWithLifecycle()
    val options by viewModel.localFolderOptions.collectAsStateWithLifecycle()
    val count by viewModel.localTrackCount.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.loadLocalFolders() }

    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_local_library_title)) },
        supportingContent = { Text(pluralStringResource(R.plurals.track_count, count, count)) },
        trailingContent = {
            OutlinedButton(onClick = viewModel::rescanLocal) { Text(stringResource(R.string.settings_local_rescan)) }
        },
    )
    HorizontalDivider()
    SectionHeader(R.string.settings_local_folders_title, R.string.settings_local_folders_summary)
    if (options.isEmpty()) {
        Text(
            stringResource(R.string.settings_local_folders_none),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    options.forEach { folder ->
        val checked = folder.path in selected
        ListItem(
            headlineContent = { Text(folder.path.removeSuffix("/")) },
            supportingContent = { Text(pluralStringResource(R.plurals.track_count, folder.trackCount, folder.trackCount)) },
            leadingContent = { Checkbox(checked = checked, onCheckedChange = { viewModel.toggleLocalFolder(folder.path) }) },
            modifier = Modifier.clickable { viewModel.toggleLocalFolder(folder.path) },
        )
    }
}

// ---------------------------------------------------------------- OneDrive

@Composable
private fun OneDriveTab(viewModel: SettingsViewModel) {
    val oneDrive by viewModel.oneDrive.collectAsStateWithLifecycle()
    val oneDriveError by viewModel.oneDriveError.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_onedrive_title)) },
        supportingContent = {
            Text(
                oneDriveError
                    ?: when (val account = oneDrive) {
                        is OneDriveAccount.SignedIn -> stringResource(R.string.settings_onedrive_signed_in, account.username)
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
                OneDriveAccount.SignedOut -> OutlinedButton(onClick = { activity?.let(viewModel::signInOneDrive) }) {
                    Text(stringResource(R.string.settings_onedrive_sign_in))
                }
                OneDriveAccount.Unknown -> Unit
            }
        },
    )
    if (oneDrive !is OneDriveAccount.SignedIn) return

    HorizontalDivider()
    IndexItem(viewModel)
    HorizontalDivider()
    OneDriveFolders(viewModel)
    HorizontalDivider()
    OfflineItem(viewModel)
}

@Composable
private fun IndexItem(viewModel: SettingsViewModel) {
    val indexState by viewModel.indexState.collectAsStateWithLifecycle()
    val count by viewModel.oneDriveTrackCount.collectAsStateWithLifecycle()
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_index_title)) },
        supportingContent = {
            Text(
                when {
                    indexState.running -> stringResource(R.string.settings_index_running, indexState.found)
                    indexState.error != null -> stringResource(R.string.settings_index_error, indexState.error.orEmpty())
                    else -> {
                        val tracks = pluralStringResource(R.plurals.track_count, count, count)
                        val last = indexState.lastSyncAt
                        if (last == null) tracks
                        else stringResource(R.string.settings_index_done, tracks, DateUtils.getRelativeTimeSpanString(last).toString())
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

@Composable
private fun OneDriveFolders(viewModel: SettingsViewModel) {
    val folders by viewModel.oneDriveFolders.collectAsStateWithLifecycle()
    val pickerPath by viewModel.pickerPath.collectAsStateWithLifecycle()

    SectionHeader(R.string.settings_onedrive_folders_title, R.string.settings_onedrive_folders_summary)
    if (folders.isEmpty()) {
        ListItem(headlineContent = { Text(stringResource(R.string.settings_onedrive_folders_all)) })
    }
    folders.forEach { folder ->
        ListItem(
            leadingContent = { Icon(painterResource(R.drawable.ic_folder), contentDescription = null) },
            headlineContent = { Text(folder.name) },
            trailingContent = {
                IconButton(onClick = { viewModel.removeOneDriveFolder(folder) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.settings_onedrive_folders_remove))
                }
            },
        )
    }
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedButton(onClick = viewModel::openPicker) { Text(stringResource(R.string.settings_onedrive_folders_add)) }
    }

    if (pickerPath != null) FolderPicker(viewModel)
}

@Composable
private fun FolderPicker(viewModel: SettingsViewModel) {
    val path by viewModel.pickerPath.collectAsStateWithLifecycle()
    val folders by viewModel.pickerFolders.collectAsStateWithLifecycle()
    val loading by viewModel.pickerLoading.collectAsStateWithLifecycle()
    val error by viewModel.pickerError.collectAsStateWithLifecycle()
    val current = path?.lastOrNull()
    val atRoot = (path?.size ?: 1) <= 1

    AlertDialog(
        onDismissRequest = viewModel::closePicker,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!atRoot) {
                    IconButton(onClick = viewModel::pickerUp) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.onedrive_up))
                    }
                }
                Text(if (atRoot) stringResource(R.string.onedrive_root) else current?.name.orEmpty(), maxLines = 1)
            }
        },
        text = {
            Column {
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (!loading && error == null && folders.isEmpty()) {
                    Text(stringResource(R.string.settings_picker_no_subfolders))
                }
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        ListItem(
                            leadingContent = { Icon(painterResource(R.drawable.ic_folder), contentDescription = null) },
                            headlineContent = { Text(folder.name) },
                            modifier = Modifier.clickable { viewModel.pickerOpen(folder) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::pickerChoose, enabled = !atRoot) {
                Text(stringResource(R.string.settings_picker_choose))
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::closePicker) { Text(stringResource(R.string.settings_offline_remove_cancel)) }
        },
    )
}

@Composable
private fun OfflineItem(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val offlineBytes by viewModel.offlineBytes.collectAsStateWithLifecycle()
    var confirmRemoval by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.refreshOfflineBytes() }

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
                TextButton(onClick = { confirmRemoval = false }) { Text(stringResource(R.string.settings_offline_remove_cancel)) }
            },
        )
    }
}

// ---------------------------------------------------------------- Shared

@Composable
private fun SectionHeader(title: Int, summary: Int) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(summary), style = MaterialTheme.typography.bodySmall)
    }
}