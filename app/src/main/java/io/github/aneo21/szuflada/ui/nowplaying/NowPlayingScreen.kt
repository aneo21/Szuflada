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
package io.github.aneo21.szuflada.ui.nowplaying

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedIconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.ui.common.NameDialog
import io.github.aneo21.szuflada.playback.SleepTimerState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun NowPlayingScreen(
    modifier: Modifier = Modifier,
    onCarMode: () -> Unit = {},
    viewModel: NowPlayingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    var queueExpanded by rememberSaveable { mutableStateOf(false) }
    var savingQueue by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val resources = LocalResources.current
    if (savingQueue) {
        NameDialog(
            title = stringResource(R.string.queue_save_playlist),
            confirmLabel = stringResource(R.string.playlist_save),
            onConfirm = { name ->
                savingQueue = false
                viewModel.saveQueueAsPlaylist(name)
                Toast.makeText(context, resources.getString(R.string.playlist_saved, name), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { savingQueue = false },
        )
    }
    val showCovers by viewModel.showCovers.collectAsStateWithLifecycle()
    val artwork by viewModel.artwork.collectAsStateWithLifecycle()
    val longForm by viewModel.longForm.collectAsStateWithLifecycle()
    val sleepState by viewModel.sleepState.collectAsStateWithLifecycle()

    if (!state.hasMedia) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.now_playing_empty))
        }
        return
    }

    BackHandler(enabled = queueExpanded) { queueExpanded = false }

    // The player keeps one layout. The queue is a panel at the bottom that, when expanded,
    // slides over the player instead of making it smaller.
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(bottom = QUEUE_HEADER_HEIGHT),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showCovers) {
                // The cover takes only the space left by the controls, so nothing is pushed off screen.
                Cover(artwork, modifier = Modifier.weight(1f, fill = false).padding(bottom = 24.dp))
            }
            TrackInfo(state)
            PositionBar(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                onSeek = viewModel::seekTo,
                modifier = Modifier.padding(top = 16.dp),
            )
            TransportControls(state.isPlaying, viewModel)
            ModeButtons(queue, viewModel)
            if (longForm) {
                LongFormTools(state.speed, sleepState, viewModel)
            }
        }

        IconButton(onClick = onCarMode, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
            Icon(painterResource(R.drawable.ic_directions_car), stringResource(R.string.car_mode_enter))
        }

        if (queueExpanded) {
            // Dims the player and collapses the queue when tapped.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { queueExpanded = false },
            )
        }

        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            tonalElevation = 3.dp,
            shadowElevation = if (queueExpanded) 8.dp else 0.dp,
            color = if (queueExpanded) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(if (queueExpanded) Modifier.fillMaxHeight(QUEUE_PANEL_FRACTION) else Modifier)
                .animateContentSize(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(QUEUE_HEADER_HEIGHT)
                        .clickable { queueExpanded = !queueExpanded },
                ) {
                    Text(
                        stringResource(R.string.queue_title_count, queue.items.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (queueExpanded) {
                        TextButton(onClick = { savingQueue = true }, enabled = queue.items.isNotEmpty()) {
                            Text(stringResource(R.string.queue_save_playlist))
                        }
                        TextButton(onClick = viewModel::clearQueue) {
                            Text(stringResource(R.string.queue_clear))
                        }
                    }
                    IconButton(onClick = { queueExpanded = !queueExpanded }) {
                        Icon(
                            painterResource(if (queueExpanded) R.drawable.ic_expand_more else R.drawable.ic_expand_less),
                            stringResource(if (queueExpanded) R.string.queue_collapse else R.string.queue_expand),
                        )
                    }
                }
                if (queueExpanded) {
                    QueueList(queue, viewModel, Modifier.weight(1f))
                }
            }
        }
    }
}

private val QUEUE_HEADER_HEIGHT = 56.dp

/** Share of the screen height the expanded queue covers. */
private const val QUEUE_PANEL_FRACTION = 0.75f
/** A rectangular cover, like a paper sleeve. Static: no animation. */
@Composable
private fun Cover(artwork: Artwork?, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .sizeIn(maxWidth = 280.dp, maxHeight = 280.dp)
            .aspectRatio(1f, matchHeightConstraintsFirst = true),
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork.bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cover_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    painterResource(R.drawable.ic_library_music),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(64.dp),
                )
            }
        }
    }
}

@Composable
private fun TrackInfo(state: NowPlayingState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            state.title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        state.artist?.let {
            Text(it, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        state.album?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun subtleOutline() = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

/** Play/pause in the middle and largest, previous and next smaller on its sides. */
@Composable
private fun TransportControls(isPlaying: Boolean, viewModel: NowPlayingViewModel) {
    val outline = subtleOutline()
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        OutlinedIconButton(onClick = viewModel::skipToPrevious, border = outline, modifier = Modifier.size(72.dp)) {
            Icon(
                painterResource(R.drawable.ic_skip_previous),
                stringResource(R.string.player_previous),
                modifier = Modifier.size(40.dp),
            )
        }
        OutlinedIconButton(onClick = viewModel::togglePlayPause, border = outline, modifier = Modifier.size(108.dp)) {
            Icon(
                painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                modifier = Modifier.size(80.dp),
            )
        }
        OutlinedIconButton(onClick = viewModel::skipToNext, border = outline, modifier = Modifier.size(72.dp)) {
            Icon(
                painterResource(R.drawable.ic_skip_next),
                stringResource(R.string.player_next),
                modifier = Modifier.size(40.dp),
            )
        }
    }
}

/** Small shuffle and repeat toggles with a subtle outline, shown under the transport controls. */
@Composable
private fun ModeButtons(queue: QueueState, viewModel: NowPlayingViewModel) {
    val outline = subtleOutline()
    val colors = IconButtonDefaults.outlinedIconToggleButtonColors(
        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    val repeatOn = queue.repeatMode != Player.REPEAT_MODE_OFF
    Row(
        horizontalArrangement = Arrangement.spacedBy(48.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        OutlinedIconToggleButton(
            checked = queue.shuffle,
            onCheckedChange = viewModel::setShuffle,
            colors = colors,
            border = outline,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_shuffle),
                stringResource(R.string.player_shuffle),
                modifier = Modifier.size(20.dp),
            )
        }
        OutlinedIconToggleButton(
            checked = repeatOn,
            onCheckedChange = { viewModel.cycleRepeat() },
            colors = colors,
            border = outline,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                painterResource(
                    if (queue.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat,
                ),
                stringResource(
                    when (queue.repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.string.player_repeat_one
                        Player.REPEAT_MODE_ALL -> R.string.player_repeat_all
                        else -> R.string.player_repeat_off
                    },
                ),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
@Composable
private fun QueueList(queue: QueueState, viewModel: NowPlayingViewModel, modifier: Modifier) {
    val listState = rememberLazyListState()
    // Local copy so the list follows the finger while dragging, before the player confirms.
    var items by remember { mutableStateOf(queue.items) }
    LaunchedEffect(queue.items) { items = queue.items }
    LaunchedEffect(queue.currentIndex) {
        if (queue.currentIndex >= 0) listState.animateScrollToItem(queue.currentIndex)
    }
    val reorderable = rememberReorderableLazyListState(listState) { from, to ->
        items = items.toMutableList().apply { add(to.index, removeAt(from.index)) }
        viewModel.move(from.index, to.index)
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxWidth()) {
        itemsIndexed(items, key = { _, item -> item.uid }) { index, item ->
            ReorderableItem(reorderable, key = item.uid) { dragging ->
                Surface(shadowElevation = if (dragging) 4.dp else 0.dp) {
                    ListItem(
                        headlineContent = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = item.artist?.let { artist ->
                            { Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { viewModel.remove(index) }) {
                                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.queue_remove))
                                }
                                IconButton(onClick = {}, modifier = Modifier.draggableHandle()) {
                                    Icon(painterResource(R.drawable.ic_drag_handle), stringResource(R.string.queue_reorder))
                                }
                            }
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = if (index == queue.currentIndex) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                ListItemDefaults.containerColor
                            },
                        ),
                        modifier = Modifier.clickable { viewModel.jumpTo(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PositionBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val shown = dragPosition ?: positionMs.toFloat()
    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = shown.coerceIn(0f, durationMs.coerceAtLeast(1).toFloat()),
            onValueChange = { dragPosition = it },
            onValueChangeFinished = {
                dragPosition?.let { onSeek(it.toLong()) }
                dragPosition = null
            },
            valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
            enabled = durationMs > 0,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(shown.toLong()), style = MaterialTheme.typography.bodySmall)
            Text(formatTime(durationMs), style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

/** Controls for audiobooks and podcasts: skip back and forward, speed and sleep timer. */
@Composable
private fun LongFormTools(speed: Float, sleep: SleepTimerState, viewModel: NowPlayingViewModel) {
    val outline = subtleOutline()
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        SkipButton(R.drawable.ic_replay, "15", stringResource(R.string.tools_skip_back), viewModel::seekBack)
        OutlinedButton(
            onClick = viewModel::cycleSpeed,
            border = outline,
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier.height(40.dp),
        ) {
            Text(stringResource(R.string.tools_speed_value, speed))
        }
        SleepButton(sleep, viewModel, outline)
        SkipButton(R.drawable.ic_forward, "30", stringResource(R.string.tools_skip_forward), viewModel::seekForward)
    }
}

@Composable
private fun SkipButton(icon: Int, label: String, description: String, onClick: () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        border = subtleOutline(),
        modifier = Modifier.size(44.dp).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(28.dp))
            Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SleepButton(sleep: SleepTimerState, viewModel: NowPlayingViewModel, outline: BorderStroke) {
    var menu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { menu = true },
            border = outline,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.height(40.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_bedtime),
                stringResource(R.string.tools_sleep_timer),
                modifier = Modifier.size(20.dp),
            )
            when (sleep) {
                is SleepTimerState.Countdown ->
                    Text(" " + formatTime(sleep.remainingMs), style = MaterialTheme.typography.labelLarge)
                SleepTimerState.EndOfTrack ->
                    Text(" " + stringResource(R.string.tools_sleep_track_short), style = MaterialTheme.typography.labelLarge)
                SleepTimerState.Off -> Unit
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            listOf(15, 30, 45, 60).forEach { minutes ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tools_sleep_minutes, minutes)) },
                    onClick = {
                        menu = false
                        viewModel.startSleepTimer(minutes)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.tools_sleep_end_of_track)) },
                onClick = {
                    menu = false
                    viewModel.sleepAtEndOfTrack()
                },
            )
            if (sleep != SleepTimerState.Off) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tools_sleep_cancel)) },
                    onClick = {
                        menu = false
                        viewModel.cancelSleepTimer()
                    },
                )
            }
        }
    }
}