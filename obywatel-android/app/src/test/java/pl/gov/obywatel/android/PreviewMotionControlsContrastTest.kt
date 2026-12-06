// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewMotionControlsContrastTest {
    @Test fun enabledButtonMeetsNormalTextContrast() {
        val foreground = previewMotionButtonForeground.luminance()
        val background = previewMotionButtonBackground.luminance()
        val contrast = (maxOf(foreground, background) + 0.05f) /
            (minOf(foreground, background) + 0.05f)
        assertTrue("Motion control contrast: $contrast", contrast >= 4.5f)
    }
}
