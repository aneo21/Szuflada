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

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.data.TrackEntity
import io.github.aneo21.szuflada.ui.onedrive.OneDriveTab

/** Library tabs are shown as icons so that all five fit; [label] names them for screen readers and search. */
private enum class LibraryTab(val label: Int, val icon: Int) {
    TRACKS(R.string.library_tab_tracks, R.drawable.ic_music_note),
    ALBUMS(R.string.library_tab_albums, R.drawable.ic_album),
    ARTISTS(R.string.library_tab_artists, R.drawable.ic_person),
    PLAYLISTS(R.string.library_tab_playlists, R.drawable.ic_queue_music),
    ONEDRIVE(R.string.library_tab_onedrive, R.drawable.ic_cloud),
}

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
    }

    if (!granted) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.library_permission_message))
            Button(
                onClick = { launcher.launch(Manifest.permission.READ_MEDIA_AUDIO) },
                modifier = Modifier.padding(top = 16.dp),
            ) {
                Text(stringResource(R.string.library_grant_permission))
            }
        }
        return
    }

    LaunchedEffect(Unit) { viewModel.refresh() }

    val selection by viewModel.selection.collectAsStateWithLifecycle()
    BackHandler(enabled = selection != null) { viewModel.closeSelection() }

    val current = selection
    when (current) {
        is LibrarySelection.Playlist -> PlaylistDetail(current, viewModel, modifier)
        null -> LibraryHome(viewModel, modifier)
        else -> SelectionDetail(current, viewModel, modifier)
    }
    AddToPlaylistHost(viewModel)
}

@Composable
private fun LibraryHome(viewModel: LibraryViewModel, modifier: Modifier) {
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        if (LibraryTab.entries[tab] != LibraryTab.ONEDRIVE) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                label = { Text(stringResource(R.string.library_search_in, stringResource(LibraryTab.entries[tab].label))) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        PrimaryTabRow(selectedTabIndex = tab) {
            LibraryTab.entries.forEach { entry ->
                Tab(
                    selected = tab == entry.ordinal,
                    onClick = { viewModel.tab.value = entry.ordinal },
                    icon = { Icon(painterResource(entry.icon), contentDescription = stringResource(entry.label)) },
                )
            }
        }
        when (LibraryTab.entries[tab]) {
            LibraryTab.TRACKS -> {
                val tracks by viewModel.tracks.collectAsStateWithLifecycle()
                TrackList(
                    tracks,
                    onEnqueue = { track, next -> viewModel.enqueue(listOf(track), next) },
                    onAddToPlaylist = { track -> viewModel.requestAddToPlaylist(AddTarget.Tracks(listOf(track))) },
                ) { index -> viewModel.play(tracks, index) }
            }
            LibraryTab.PLAYLISTS -> PlaylistsTab(viewModel)
            LibraryTab.ALBUMS -> {
                val albums by viewModel.albums.collectAsStateWithLifecycle()
                EmptyHint(albums.isEmpty())
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(albums, key = { it.name }) { album ->
                        val count = pluralStringResource(R.plurals.track_count, album.trackCount, album.trackCount)
                        ListItem(
                            headlineContent = { Text(album.name) },
                            supportingContent = {
                                Text(listOfNotNull(album.artist, count).joinToString(" · "))
                            },
                            trailingContent = {
                                RowMenu(
                                    onEnqueue = { next -> viewModel.enqueueAlbum(album.name, next) },
                                    onAddToPlaylist = { viewModel.requestAddToPlaylist(AddTarget.Album(album.name)) },
                                )
                            },
                            modifier = Modifier.clickable { viewModel.open(LibrarySelection.Album(album.name)) },
                        )
                    }
                }
            }
            LibraryTab.ONEDRIVE -> OneDriveTab()
            LibraryTab.ARTISTS -> {
                val artists by viewModel.artists.collectAsStateWithLifecycle()
                EmptyHint(artists.isEmpty())
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(artists, key = { it.name }) { artist ->
                        ListItem(
                            headlineContent = { Text(artist.name) },
                            supportingContent = {
                                Text(pluralStringResource(R.plurals.track_count, artist.trackCount, artist.trackCount))
                            },
                            trailingContent = {
                                RowMenu(
                                    onEnqueue = { next -> viewModel.enqueueArtist(artist.name, next) },
                                    onAddToPlaylist = { viewModel.requestAddToPlaylist(AddTarget.Artist(artist.name)) },
                                )
                            },
                            modifier = Modifier.clickable { viewModel.open(LibrarySelection.Artist(artist.name)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionDetail(
    selection: LibrarySelection,
    viewModel: LibraryViewModel,
    modifier: Modifier,
) {
    val tracks by viewModel.selectionTracks.collectAsStateWithLifecycle()
    Column(modifier = modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 16.dp)) {
            IconButton(onClick = viewModel::closeSelection) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.library_back))
            }
            Text(
                selection.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
        DetailActions(
            enabled = tracks.isNotEmpty(),
            onPlay = { viewModel.play(tracks, 0) },
            onEnqueue = { viewModel.enqueue(tracks, false) },
        )
        TrackList(
            tracks,
            showAlbum = selection is LibrarySelection.Artist,
            onEnqueue = { track, next -> viewModel.enqueue(listOf(track), next) },
            onAddToPlaylist = { track -> viewModel.requestAddToPlaylist(AddTarget.Tracks(listOf(track))) },
        ) { index -> viewModel.play(tracks, index) }
    }
}

@Composable
private fun TrackList(
    tracks: List<TrackEntity>,
    showAlbum: Boolean = false,
    onEnqueue: (TrackEntity, Boolean) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onPlay: (Int) -> Unit,
) {
    EmptyHint(tracks.isEmpty())
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            val subtitle = if (showAlbum) track.album else track.artist
            ListItem(
                headlineContent = { Text(track.title) },
                supportingContent = subtitle?.let { text -> { Text(text) } },
                trailingContent = {
                    RowMenu(onEnqueue = { next -> onEnqueue(track, next) }, onAddToPlaylist = { onAddToPlaylist(track) })
                },
                modifier = Modifier.clickable { onPlay(index) },
            )
        }
    }
}

@Composable
private fun EmptyHint(empty: Boolean) {
    if (empty) {
        Text(stringResource(R.string.library_empty), modifier = Modifier.padding(16.dp))
    }
}

/** "More" button with the queue actions. [onEnqueue] receives true for "play next". */
@Composable
internal fun RowMenu(
    onEnqueue: (playNext: Boolean) -> Unit,
    onAddToPlaylist: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: Int = R.string.playlist_remove_track,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.menu_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_play_next)) },
                onClick = {
                    expanded = false
                    onEnqueue(true)
                    Toast.makeText(context, R.string.queue_added_next, Toast.LENGTH_SHORT).show()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_add_to_queue)) },
                onClick = {
                    expanded = false
                    onEnqueue(false)
                    Toast.makeText(context, R.string.queue_added, Toast.LENGTH_SHORT).show()
                },
            )
            onAddToPlaylist?.let { add ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.playlist_add_to)) },
                    onClick = {
                        expanded = false
                        add()
                    },
                )
            }
            onRemove?.let { remove ->
                DropdownMenuItem(
                    text = { Text(stringResource(removeLabel)) },
                    onClick = {
                        expanded = false
                        remove()
                    },
                )
            }
        }
    }
}

/** Play and "add to queue" for an album, artist or playlist, as icon buttons. */
@Composable
internal fun DetailActions(enabled: Boolean, onPlay: () -> Unit, onEnqueue: () -> Unit) {
    val context = LocalContext.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        FilledIconButton(onClick = onPlay, enabled = enabled, modifier = Modifier.size(56.dp)) {
            Icon(
                painterResource(R.drawable.ic_play_arrow),
                stringResource(R.string.library_play_all),
                modifier = Modifier.size(32.dp),
            )
        }
        OutlinedIconButton(
            onClick = {
                onEnqueue()
                Toast.makeText(context, R.string.queue_added, Toast.LENGTH_SHORT).show()
            },
            enabled = enabled,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(painterResource(R.drawable.ic_playlist_add), stringResource(R.string.menu_add_to_queue))
        }
    }
}