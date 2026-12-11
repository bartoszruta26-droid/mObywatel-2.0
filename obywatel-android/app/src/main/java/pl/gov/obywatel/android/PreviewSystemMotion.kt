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

/** Missing or unreadable settings must not be interpreted as positive permission. */
private fun readPreviewMotionAllowed(context: Context): Boolean? = try {
    isPreviewMotionAllowed(Settings.Global.getFloat(
        context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE
    ))
} catch (_: Exception) {
    runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrNull()
}

/** Observe the system animation preference only while the host screen is resumed. */
@Composable
internal fun rememberPreviewMotionEnvironment(): PreviewMotionEnvironment {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var environment by remember(context, owner) {
        mutableStateOf(PreviewMotionEnvironment(allowed = false, resumed = false))
    }
    LifecycleResumeEffect(context, owner, lifecycleOwner = owner) {
        var observing = true
        val resolver = context.contentResolver
        fun publishPreference(registered: Boolean) {
            val preference = if (registered) readPreviewMotionAllowed(context) else null
            environment = observedPreviewMotionEnvironment(
                allowed = preference == true,
                resumed = true,
                observationAvailable = registered && preference != null
            )
            // Typed, non-sensitive event; no settings values or device identifiers.
            AppDiagnostics.log.record(
                if (environment.observation == PreviewMotionObservation.OBSERVATION_UNAVAILABLE)
                    DiagnosticLevel.ERROR else DiagnosticLevel.DEBUG,
                DiagnosticComponent.APP, DiagnosticProtocol.NONE, DiagnosticStage.APPLICATION,
                if (environment.observation == PreviewMotionObservation.OBSERVATION_UNAVAILABLE)
                    DiagnosticOutcome.ERROR else DiagnosticOutcome.OK,
                error = if (environment.observation == PreviewMotionObservation.OBSERVATION_UNAVAILABLE)
                    DiagnosticError.CONFIGURATION else null
            )
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                if (observing) publishPreference(true)
            }
        }
        val registered = try {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer
            )
            true
        } catch (_: Exception) {
            false
        }
        publishPreference(registered)
        onPauseOrDispose {
            observing = false
            environment = environment.copy(resumed = false)
            if (registered) runCatching { resolver.unregisterContentObserver(observer) }
        }
    }
    return environment
}
