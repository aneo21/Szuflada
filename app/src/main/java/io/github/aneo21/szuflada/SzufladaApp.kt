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
package io.github.aneo21.szuflada

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import io.github.aneo21.szuflada.ui.PlaceholderScreen
import io.github.aneo21.szuflada.ui.library.LibraryScreen
import io.github.aneo21.szuflada.ui.nowplaying.NowPlayingScreen

enum class AppDestination(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    LIBRARY(R.string.nav_library, R.drawable.ic_home),
    NOW_PLAYING(R.string.nav_now_playing, R.drawable.ic_favorite),
    SETTINGS(R.string.nav_settings, R.drawable.ic_account_box),
}

@PreviewScreenSizes
@Composable
fun SzufladaApp() {
    var current by rememberSaveable { mutableStateOf(AppDestination.LIBRARY) }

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
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)
            when (current) {
                AppDestination.LIBRARY -> LibraryScreen(contentModifier)
                AppDestination.NOW_PLAYING -> NowPlayingScreen(contentModifier)
                AppDestination.SETTINGS ->
                    PlaceholderScreen(stringResource(R.string.nav_settings), contentModifier)
            }
        }
    }
}