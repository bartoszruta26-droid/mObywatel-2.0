// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A single immutable tilt pair is published per sensor sample. */
internal class PreviewTiltState {
    var value by mutableStateOf(PreviewTilt())
        private set

    fun update(tilt: PreviewTilt) {
        value = tilt
    }

    fun reset() {
        value = PreviewTilt()
    }
}
