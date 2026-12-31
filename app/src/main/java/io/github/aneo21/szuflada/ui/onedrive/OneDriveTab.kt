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
package io.github.aneo21.szuflada.ui.onedrive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.offline.FolderOffline
import io.github.aneo21.szuflada.offline.OfflineState
import io.github.aneo21.szuflada.offline.aggregateOffline
import io.github.aneo21.szuflada.onedrive.OneDriveAccount

/** Folder browser for the signed-in OneDrive. Tapping a file plays it with its folder as the queue. */
@Composable
fun OneDriveTab(
    modifier: Modifier = Modifier,
    viewModel: OneDriveBrowserViewModel = hiltViewModel(),
) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val offline by viewModel.offline.collectAsStateWithLifecycle()
    val folders by viewModel.folderOffline.collectAsStateWithLifecycle()

    BackHandler(enabled = state.path.size > 1) { viewModel.up() }

    if (account !is OneDriveAccount.SignedIn) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (account is OneDriveAccount.Unknown) {
                    stringResource(R.string.settings_onedrive_loading)
                } else {
                    stringResource(R.string.onedrive_sign_in_hint)
                },
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        val current = state.path.last()
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (state.path.size > 1) {
                IconButton(onClick = { viewModel.up() }) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.onedrive_up))
                }
            }
            Text(
                if (state.path.size > 1) current.name else stringResource(R.string.onedrive_root),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp),
            )
            val audioIds = state.items.filter { it.isAudio }.map { it.id }
            if (audioIds.isNotEmpty()) {
                GroupDownloadButton(
                    state = aggregateOffline(audioIds, offline),
                    description = stringResource(R.string.onedrive_download_here),
                    onDownload = viewModel::downloadHere,
                )
            }
        }
        if (state.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        state.error?.let { message ->
            Column(modifier = Modifier.padding(16.dp)) {
                Text(message, color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::retry, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.onedrive_retry))
                }
            }
        }
        if (!state.loading && state.error == null && state.items.isEmpty()) {
            Text(stringResource(R.string.onedrive_empty), modifier = Modifier.padding(16.dp))
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.items, key = { it.id }) { item ->
                ListItem(
                    leadingContent = {
                        Icon(
                            painterResource(if (item.isFolder) R.drawable.ic_folder else R.drawable.ic_music_note),
                            contentDescription = null,
                        )
                    },
                    headlineContent = { Text(if (item.isFolder) item.name else item.title ?: item.name) },
                    supportingContent = item.artist?.takeIf { !item.isFolder }?.let { artist -> { Text(artist) } },
                    trailingContent = {
                        if (item.isFolder) {
                            GroupDownloadButton(
                                state = folders[item.id],
                                description = stringResource(R.string.onedrive_download_folder),
                                onDownload = { viewModel.downloadFolder(item) },
                            )
                        } else {
                            OfflineButton(
                                state = offline[item.id],
                                onDownload = { viewModel.download(item) },
                                onRemove = { viewModel.removeOffline(item) },
                            )
                        }
                    },
                    modifier = Modifier.clickable {
                        if (item.isFolder) viewModel.open(item) else viewModel.play(item)
                    },
                )
            }
        }
    }
}

/** Download button that becomes a progress ring while downloading and a check mark when done. */
@Composable
private fun OfflineButton(state: OfflineState?, onDownload: () -> Unit, onRemove: () -> Unit) {
    when (state) {
        null, OfflineState.Failed -> IconButton(onClick = onDownload) {
            Icon(painterResource(R.drawable.ic_download), stringResource(R.string.onedrive_download))
        }
        OfflineState.Queued -> IconButton(onClick = onRemove) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        is OfflineState.Downloading -> IconButton(onClick = onRemove) {
            val percent = state.percent
            if (percent == null) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                CircularProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
        OfflineState.Completed -> {
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        painterResource(R.drawable.ic_check_circle),
                        stringResource(R.string.offline_downloaded),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.offline_remove)) },
                        onClick = {
                            menu = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Download button for a folder. While the folder is being prepared or downloaded it shows progress
 * and does nothing when tapped, so a running download cannot be started again.
 */
@Composable
private fun GroupDownloadButton(state: FolderOffline?, description: String, onDownload: () -> Unit) {
    when (state) {
        null -> IconButton(onClick = onDownload) {
            Icon(painterResource(R.drawable.ic_download), description)
        }
        FolderOffline.Preparing -> IconButton(onClick = {}, enabled = false) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        is FolderOffline.InProgress -> IconButton(onClick = {}, enabled = false) {
            CircularProgressIndicator(
                progress = { state.fraction },
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
            )
        }
        FolderOffline.Done -> IconButton(onClick = {}, enabled = false) {
            Icon(
                painterResource(R.drawable.ic_check_circle),
                stringResource(R.string.offline_downloaded),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}