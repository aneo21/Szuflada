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

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import dagger.hilt.android.AndroidEntryPoint
import io.github.aneo21.szuflada.car.CarBluetoothMonitor
import io.github.aneo21.szuflada.onedrive.OneDriveIndexer
import io.github.aneo21.szuflada.playback.PlaybackConnection
import io.github.aneo21.szuflada.ui.theme.SzufladaTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var playbackConnection: PlaybackConnection
    @Inject lateinit var oneDriveIndexer: OneDriveIndexer
    @Inject lateinit var carBluetoothMonitor: CarBluetoothMonitor

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            SzufladaTheme {
                SzufladaApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        playbackConnection.connect()
        oneDriveIndexer.syncIfDue()
        carBluetoothMonitor.start()
    }

    override fun onStop() {
        carBluetoothMonitor.stop()
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing) playbackConnection.disconnect()
        super.onDestroy()
    }
}