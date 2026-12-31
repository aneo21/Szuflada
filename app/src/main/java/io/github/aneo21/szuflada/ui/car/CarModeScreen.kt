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
package io.github.aneo21.szuflada.ui.car

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aneo21.szuflada.R
import io.github.aneo21.szuflada.ui.nowplaying.NowPlayingState
import io.github.aneo21.szuflada.ui.nowplaying.NowPlayingViewModel
import io.github.aneo21.szuflada.ui.nowplaying.formatTime

private val Background = Color.Black
private val Foreground = Color.White
private val Secondary = Color(0xFFBDBDBD)
private val ButtonFill = Color(0xFF2A2A2A)

/**
 * A simple, high-contrast player for use while driving: large text and buttons, no lists and no
 * typing. The screen stays on while it is shown.
 */
@Composable
fun CarModeScreen(viewModel: NowPlayingViewModel, onExit: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val longForm by viewModel.longForm.collectAsStateWithLifecycle()

    BackHandler(onBack = onExit)
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .systemBarsPadding()
            .padding(16.dp),
    ) {
        val landscape = maxWidth > maxHeight
        if (!state.hasMedia) {
            Text(
                stringResource(R.string.now_playing_empty),
                color = Foreground,
                fontSize = 24.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
        } else if (landscape) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize().padding(end = 56.dp),
            ) {
                TrackText(state, Modifier.weight(1f))
                Controls(state, longForm, viewModel, buttonSize = 88.dp, playSize = 120.dp)
            }
        } else {
            Column(
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            ) {
                TrackText(state, Modifier.fillMaxWidth())
                Controls(state, longForm, viewModel, buttonSize = 96.dp, playSize = 136.dp)
            }
        }

        IconButton(
            onClick = onExit,
            modifier = Modifier.align(Alignment.TopEnd).size(56.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_close),
                stringResource(R.string.car_mode_exit),
                tint = Foreground,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
private fun TrackText(state: NowPlayingState, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            state.title,
            color = Foreground,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        state.artist?.let {
            Text(
                it,
                color = Secondary,
                fontSize = 24.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (state.durationMs > 0) {
            LinearProgressIndicator(
                progress = { (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) },
                color = Foreground,
                trackColor = ButtonFill,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(state.positionMs), color = Secondary, fontSize = 18.sp)
                Text(formatTime(state.durationMs), color = Secondary, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun Controls(
    state: NowPlayingState,
    longForm: Boolean,
    viewModel: NowPlayingViewModel,
    buttonSize: Dp,
    playSize: Dp,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            CarButton(R.drawable.ic_skip_previous, stringResource(R.string.player_previous), buttonSize, viewModel::skipToPrevious)
            FilledIconButton(
                onClick = viewModel::togglePlayPause,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Foreground, contentColor = Background),
                modifier = Modifier.size(playSize),
            ) {
                Icon(
                    painterResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
                    modifier = Modifier.size(playSize * 0.6f),
                )
            }
            CarButton(R.drawable.ic_skip_next, stringResource(R.string.player_next), buttonSize, viewModel::skipToNext)
        }
        if (longForm) {
            Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                CarButton(R.drawable.ic_replay, stringResource(R.string.tools_skip_back), buttonSize, viewModel::seekBack)
                CarButton(R.drawable.ic_forward, stringResource(R.string.tools_skip_forward), buttonSize, viewModel::seekForward)
            }
        }
    }
}

@Composable
private fun CarButton(icon: Int, description: String, size: Dp, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = ButtonFill, contentColor = Foreground),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), description, modifier = Modifier.size(size * 0.5f))
        }
    }
}