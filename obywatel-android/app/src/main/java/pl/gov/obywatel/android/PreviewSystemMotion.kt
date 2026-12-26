// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.runtime.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner

internal object ApplicationMotionScale : androidx.compose.ui.MotionDurationScale {
    override val scaleFactor: Float get() = 1f
}

@Composable
internal fun rememberPreviewMotionEnvironment(): PreviewMotionEnvironment {
    val owner = LocalLifecycleOwner.current
    var resumed by remember(owner) { mutableStateOf(false) }
    LifecycleResumeEffect(owner, lifecycleOwner = owner) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    return PreviewMotionEnvironment(allowed = true, resumed = resumed)
}
