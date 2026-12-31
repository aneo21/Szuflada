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
package io.github.aneo21.szuflada.ui.library

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.ui.common.NameDialog
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun PlaylistsTab(viewModel: LibraryViewModel) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            OutlinedButton(onClick = { creating = true }) { Text(stringResource(R.string.playlist_new)) }
        }
        if (playlists.isEmpty()) {
            Text(stringResource(R.string.playlist_none), modifier = Modifier.padding(16.dp))
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(playlists, key = { it.id }) { playlist ->
                ListItem(
                    headlineContent = { Text(playlist.name) },
                    supportingContent = {
                        Text(pluralStringResource(R.plurals.track_count, playlist.trackCount, playlist.trackCount))
                    },
                    trailingContent = {
                        RowMenu(onEnqueue = { next -> viewModel.enqueuePlaylist(playlist.id, next) })
                    },
                    modifier = Modifier.clickable { viewModel.open(LibrarySelection.Playlist(playlist.id, playlist.name)) },
                )
            }
        }
    }

    if (creating) {
        NameDialog(
            title = stringResource(R.string.playlist_new),
            confirmLabel = stringResource(R.string.playlist_create),
            onConfirm = {
                creating = false
                viewModel.createPlaylist(it)
            },
            onDismiss = { creating = false },
        )
    }
}

@Composable
internal fun PlaylistDetail(selection: LibrarySelection.Playlist, viewModel: LibraryViewModel, modifier: Modifier) {
    val entries by viewModel.playlistEntries.collectAsStateWithLifecycle()
    val tracks = entries.map { it.track }
    val context = LocalContext.current
    val resources = LocalResources.current
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = viewModel::closeSelection) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.library_back))
            }
            Text(
                selection.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.menu_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_rename)) },
                        onClick = {
                            menu = false
                            renaming = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_delete)) },
                        onClick = {
                            menu = false
                            deleting = true
                        },
                    )
                }
            }
        }
        DetailActions(
            enabled = tracks.isNotEmpty(),
            onPlay = { viewModel.play(tracks, 0) },
            onEnqueue = { viewModel.enqueue(tracks, false) },
        )
        if (entries.isEmpty()) {
            Text(stringResource(R.string.playlist_empty), modifier = Modifier.padding(16.dp))
        }
        // A local copy follows the finger while dragging; the order is saved when the drag ends.
        var ordered by remember { mutableStateOf(entries) }
        var dragging by remember { mutableStateOf(false) }
        LaunchedEffect(entries) { if (!dragging) ordered = entries }
        val listState = rememberLazyListState()
        val reorderable = rememberReorderableLazyListState(listState) { from, to ->
            ordered = ordered.toMutableList().apply { add(to.index, removeAt(from.index)) }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(ordered, key = { _, entry -> entry.itemId }) { index, entry ->
                ReorderableItem(reorderable, key = entry.itemId) { isDragging ->
                    Surface(shadowElevation = if (isDragging) 4.dp else 0.dp) {
                        ListItem(
                            headlineContent = { Text(entry.track.title) },
                            supportingContent = entry.track.artist?.let { artist -> { Text(artist) } },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RowMenu(
                                        onEnqueue = { next -> viewModel.enqueue(listOf(entry.track), next) },
                                        onRemove = { viewModel.removeFromPlaylist(entry) },
                                    )
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier.draggableHandle(
                                            onDragStarted = { dragging = true },
                                            onDragStopped = {
                                                dragging = false
                                                viewModel.savePlaylistOrder(ordered)
                                            },
                                        ),
                                    ) {
                                        Icon(painterResource(R.drawable.ic_drag_handle), stringResource(R.string.queue_reorder))
                                    }
                                }
                            },
                            modifier = Modifier.clickable { viewModel.play(ordered.map { it.track }, index) },
                        )
                    }
                }
            }
        }
    }

    if (renaming) {
        NameDialog(
            title = stringResource(R.string.playlist_rename),
            confirmLabel = stringResource(R.string.playlist_save),
            initial = selection.title,
            onConfirm = {
                renaming = false
                viewModel.renamePlaylist(selection.id, it)
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.playlist_delete)) },
            text = { Text(stringResource(R.string.playlist_delete_text, selection.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleting = false
                        viewModel.deletePlaylist(selection.id)
                    },
                ) { Text(stringResource(R.string.playlist_delete_confirm)) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** The "Add to playlist" choice: an existing playlist or a new one. */
@Composable
internal fun AddToPlaylistHost(viewModel: LibraryViewModel) {
    val target by viewModel.addTarget.collectAsStateWithLifecycle()
    if (target == null) return
    val playlists by viewModel.allPlaylists.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    var naming by remember { mutableStateOf(false) }

    if (naming) {
        NameDialog(
            title = stringResource(R.string.playlist_new),
            confirmLabel = stringResource(R.string.playlist_create),
            onConfirm = { name ->
                naming = false
                viewModel.addToPlaylist(null, name)
                Toast.makeText(context, resources.getString(R.string.playlist_added, name), Toast.LENGTH_SHORT).show()
            },
            onDismiss = {
                naming = false
                viewModel.cancelAddToPlaylist()
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = viewModel::cancelAddToPlaylist,
        title = { Text(stringResource(R.string.playlist_add_title)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.playlist_new)) },
                        modifier = Modifier.clickable { naming = true },
                    )
                }
                items(playlists, key = { it.id }) { playlist ->
                    ListItem(
                        headlineContent = { Text(playlist.name) },
                        modifier = Modifier.clickable {
                            viewModel.addToPlaylist(playlist.id)
                            Toast.makeText(
                                context,
                                resources.getString(R.string.playlist_added, playlist.name),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::cancelAddToPlaylist) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}