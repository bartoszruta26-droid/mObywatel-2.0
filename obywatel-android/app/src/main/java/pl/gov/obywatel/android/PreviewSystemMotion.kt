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

private fun readPreviewMotionAllowed(context: Context): Boolean = try {
    isPreviewMotionAllowed(Settings.Global.getFloat(
        context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
    ))
} catch (_: SecurityException) {
    ValueAnimator.areAnimatorsEnabled()
}

/** Observe the system animation preference only while the host screen is resumed. */
@Composable
internal fun rememberPreviewMotionAllowed(): Boolean {
    val context = LocalContext.current
    var allowed by remember(context) { mutableStateOf(readPreviewMotionAllowed(context)) }
    LifecycleResumeEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                allowed = readPreviewMotionAllowed(context)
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
        allowed = readPreviewMotionAllowed(context)
        onPauseOrDispose {
            if (registered) resolver.unregisterContentObserver(observer)
        }
    }
    return allowed
}
