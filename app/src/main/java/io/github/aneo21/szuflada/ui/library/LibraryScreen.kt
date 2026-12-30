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
package io.github.aneo21.szuflada.ui.library

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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

private enum class LibraryTab(val label: Int) {
    TRACKS(R.string.library_tab_tracks),
    ALBUMS(R.string.library_tab_albums),
    ARTISTS(R.string.library_tab_artists),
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
    if (current != null) {
        SelectionDetail(current, viewModel, modifier)
    } else {
        LibraryHome(viewModel, modifier)
    }
}

@Composable
private fun LibraryHome(viewModel: LibraryViewModel, modifier: Modifier) {
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            label = { Text(stringResource(R.string.library_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        PrimaryTabRow(selectedTabIndex = tab) {
            LibraryTab.entries.forEach { entry ->
                Tab(
                    selected = tab == entry.ordinal,
                    onClick = { viewModel.tab.value = entry.ordinal },
                    text = { Text(stringResource(entry.label)) },
                )
            }
        }
        when (LibraryTab.entries[tab]) {
            LibraryTab.TRACKS -> {
                val tracks by viewModel.tracks.collectAsStateWithLifecycle()
                TrackList(tracks) { index -> viewModel.play(tracks, index) }
            }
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
                            modifier = Modifier.clickable { viewModel.open(LibrarySelection.Album(album.name)) },
                        )
                    }
                }
            }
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
        Button(
            onClick = { viewModel.play(tracks, 0) },
            enabled = tracks.isNotEmpty(),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(stringResource(R.string.library_play_all))
        }
        TrackList(tracks, showAlbum = selection is LibrarySelection.Artist) { index ->
            viewModel.play(tracks, index)
        }
    }
}

@Composable
private fun TrackList(
    tracks: List<TrackEntity>,
    showAlbum: Boolean = false,
    onPlay: (Int) -> Unit,
) {
    EmptyHint(tracks.isEmpty())
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            val subtitle = if (showAlbum) track.album else track.artist
            ListItem(
                headlineContent = { Text(track.title) },
                supportingContent = subtitle?.let { text -> { Text(text) } },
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