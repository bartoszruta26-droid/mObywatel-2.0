// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PadAccelerationTest {
    @Test fun sharedMemoryAndThermalLimits() {
        for (heat in -1..6) for (mb in 0..8000 step 10) {
            val available = mb * 1000000L
            val expected = when {
                heat >= 3 || mb < 3268 -> 0
                heat < 0 || heat == 2 || mb < 3800 -> 2
                heat == 0 && mb >= 4500 -> 8
                else -> 4
            }
            assertEquals(expected, PadAcceleration.layers(available, 500000000L, 2000000000L, heat, false))
            assertEquals(0, PadAcceleration.layers(available, 0L, 1L, heat, true))
            assertEquals(mb > 1984 && heat in 0..2,
                PadAcceleration.allowVoice(available, 500000000L, 1100000000L, heat))
        }
    }
}
