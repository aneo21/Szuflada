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
package io.github.aneo21.szuflada.playback

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The bands of the device equalizer, as found by the playback service. */
data class EqBands(val centerHz: List<Int>, val minMb: Int, val maxMb: Int)

sealed interface EqAvailability {
    /** The player has not started yet, so the bands are not known. */
    data object Unknown : EqAvailability

    data object Unsupported : EqAvailability

    data class Ready(val bands: EqBands) : EqAvailability
}

/** Shares what the playback service learned about the equalizer with the settings screen. */
@Singleton
class EqualizerInfo @Inject constructor() {
    private val _state = MutableStateFlow<EqAvailability>(EqAvailability.Unknown)
    val state: StateFlow<EqAvailability> = _state.asStateFlow()

    fun publish(value: EqAvailability) {
        _state.value = value
    }
}