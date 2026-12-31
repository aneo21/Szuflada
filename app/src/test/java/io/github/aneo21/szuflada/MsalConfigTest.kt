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

import io.github.aneo21.szuflada.onedrive.msalRedirectUri
import org.junit.Assert.assertEquals
import org.junit.Test

class MsalConfigTest {
    @Test
    fun redirectMatchesTheOneRegisteredInAzure() {
        assertEquals(
            "msauth://io.github.aneo21.szuflada/%2FV8xAyZktc%2FPMiTxHSZTVt4COE4%3D",
            msalRedirectUri("io.github.aneo21.szuflada", "/V8xAyZktc/PMiTxHSZTVt4COE4="),
        )
    }
}