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
package io.github.aneo21.szuflada

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.aneo21.szuflada.car.CarModeViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import io.github.aneo21.szuflada.ui.car.CarModeScreen
import io.github.aneo21.szuflada.ui.library.LibraryScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aneo21.szuflada.ui.nowplaying.MiniPlayer
import io.github.aneo21.szuflada.ui.nowplaying.NowPlayingScreen
import io.github.aneo21.szuflada.ui.nowplaying.NowPlayingViewModel
import io.github.aneo21.szuflada.ui.settings.SettingsScreen

enum class AppDestination(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    LIBRARY(R.string.nav_library, R.drawable.ic_library_music),
    NOW_PLAYING(R.string.nav_now_playing, R.drawable.ic_play_circle),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings),
}

/** How much of the cover colour is mixed into the background. Low enough to keep text readable. */
private const val TINT_STRENGTH = 0.4f

@Composable
fun SzufladaApp(
    openPlayerAtStart: Boolean = false,
    openPlayerRequests: Flow<Unit> = emptyFlow(),
) {
    var current by rememberSaveable {
        mutableStateOf(if (openPlayerAtStart) AppDestination.NOW_PLAYING else AppDestination.LIBRARY)
    }
    LaunchedEffect(openPlayerRequests) {
        openPlayerRequests.collect { current = AppDestination.NOW_PLAYING }
    }
    // Back from the player or Settings returns to the library; back in the library leaves the app.
    // Screens with their own back step (album, folder, open queue) handle it first.
    BackHandler(enabled = current != AppDestination.LIBRARY) { current = AppDestination.LIBRARY }
    var carMode by rememberSaveable { mutableStateOf(false) }
    // Car mode opened by the car connection closes again when the car disconnects.
    var carModeByConnection by rememberSaveable { mutableStateOf(false) }
    var lastCarConnected by rememberSaveable { mutableStateOf(false) }
    val carModeViewModel: CarModeViewModel = hiltViewModel()
    val carConnected by carModeViewModel.carConnected.collectAsStateWithLifecycle()
    LaunchedEffect(carConnected) {
        if (carConnected == lastCarConnected) return@LaunchedEffect
        lastCarConnected = carConnected
        if (carConnected && !carMode) {
            carMode = true
            carModeByConnection = true
        } else if (!carConnected && carModeByConnection) {
            carMode = false
            carModeByConnection = false
        }
    }
    val nowPlayingViewModel: NowPlayingViewModel = hiltViewModel()
    val playing by nowPlayingViewModel.state.collectAsStateWithLifecycle()
    val artwork by nowPlayingViewModel.artwork.collectAsStateWithLifecycle()

    if (carMode) {
        CarModeScreen(
            viewModel = nowPlayingViewModel,
            onExit = {
                carMode = false
                carModeByConnection = false
            },
        )
        return
    }

    val surface = MaterialTheme.colorScheme.surface
    val dominant = artwork?.dominantColor
    val tint by animateColorAsState(
        targetValue = if (current == AppDestination.NOW_PLAYING && dominant != null) {
            lerp(surface, Color(dominant), TINT_STRENGTH)
        } else {
            surface
        },
        label = "background tint",
    )

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestination.entries.forEach { destination ->
                item(
                    icon = {
                        Icon(
                            painterResource(destination.icon),
                            contentDescription = stringResource(destination.label),
                        )
                    },
                    label = { Text(stringResource(destination.label)) },
                    selected = destination == current,
                    onClick = { current = destination },
                )
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(tint, surface))),
        ) {
            Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Transparent) { innerPadding ->
                Column(modifier = Modifier.padding(innerPadding)) {
                    Box(modifier = Modifier.weight(1f)) {
                        when (current) {
                            AppDestination.LIBRARY -> LibraryScreen()
                            AppDestination.NOW_PLAYING -> NowPlayingScreen(onCarMode = { carMode = true })
                            AppDestination.SETTINGS -> SettingsScreen()
                        }
                    }
                    if (playing.hasMedia && current != AppDestination.NOW_PLAYING) {
                        MiniPlayer(
                            state = playing,
                            onTogglePlayPause = nowPlayingViewModel::togglePlayPause,
                            onOpen = { current = AppDestination.NOW_PLAYING },
                        )
                    }
                }
            }
        }
    }
}