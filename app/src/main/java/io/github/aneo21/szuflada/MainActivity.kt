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

import android.Manifest
import android.app.SearchManager
import android.content.Intent
import android.provider.MediaStore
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
import kotlinx.coroutines.flow.MutableSharedFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var playbackConnection: PlaybackConnection
    @Inject lateinit var oneDriveIndexer: OneDriveIndexer
    @Inject lateinit var carBluetoothMonitor: CarBluetoothMonitor

    /** Asks the UI to show the player, for example after a tap on the playback notification. */
    private val openPlayerRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (savedInstanceState == null) handleSearch(intent)
        val openPlayerAtStart = savedInstanceState == null &&
            (intent?.action == ACTION_OPEN_PLAYER || intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
        setContent {
            SzufladaTheme {
                SzufladaApp(openPlayerAtStart = openPlayerAtStart, openPlayerRequests = openPlayerRequests)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_OPEN_PLAYER) openPlayerRequests.tryEmit(Unit)
        if (handleSearch(intent)) openPlayerRequests.tryEmit(Unit)
    }

    /** Handles "Play ... on Szuflada". Returns true when the intent was such a request. */
    private fun handleSearch(intent: Intent?): Boolean {
        if (intent?.action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) return false
        playbackConnection.playFromSearch(intent.getStringExtra(SearchManager.QUERY))
        return true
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

    companion object {
        /** Intent action used by the playback notification and the lock screen. */
        const val ACTION_OPEN_PLAYER = "io.github.aneo21.szuflada.OPEN_PLAYER"
    }
}