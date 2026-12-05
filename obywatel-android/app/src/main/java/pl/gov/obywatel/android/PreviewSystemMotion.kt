// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.animation.ValueAnimator
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle

private fun readPreviewMotionAllowed(context: Context): Boolean = try {
    isPreviewMotionAllowed(Settings.Global.getFloat(
        context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
    ))
} catch (_: SecurityException) {
    ValueAnimator.areAnimatorsEnabled()
}

/** Observe the system animation preference only while the host screen is resumed. */
@Composable
internal fun rememberPreviewMotionEnvironment(): PreviewMotionEnvironment {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var environment by remember(context, owner) {
        mutableStateOf(PreviewMotionEnvironment(
            allowed = readPreviewMotionAllowed(context),
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ))
    }
    LifecycleResumeEffect(context, owner, lifecycleOwner = owner) {
        var observing = true
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                if (observing) environment = environment.copy(allowed = readPreviewMotionAllowed(context))
            }
        }
        val registered = try {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer
            )
            true
        } catch (_: SecurityException) {
            false
        }
        environment = PreviewMotionEnvironment(readPreviewMotionAllowed(context), resumed = true)
        onPauseOrDispose {
            observing = false
            environment = environment.copy(resumed = false)
            if (registered) resolver.unregisterContentObserver(observer)
        }
    }
    return environment
}
