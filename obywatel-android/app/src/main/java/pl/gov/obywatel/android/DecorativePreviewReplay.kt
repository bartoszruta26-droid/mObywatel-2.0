// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Independent, decorative UI motion; never changes credential data or verification. */
@Stable
internal class DecorativeReplayState {
    var request by mutableLongStateOf(0L)
        private set
    val progress = Animatable(0f)
    private var handledRequest = 0L

    fun replay() {
        request++
    }

    fun takeReplay(): Boolean {
        if (handledRequest == request) return false
        handledRequest = request
        return true
    }
}

@Composable
internal fun DecorativePreviewReplay(
    allowed: Boolean,
    state: DecorativeReplayState = remember { DecorativeReplayState() }
) {
    LaunchedEffect(state, state.request, allowed) {
        val replay = state.takeReplay()
        state.progress.snapTo(0f)
        if (allowed && replay) {
            state.progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(1500, easing = FastOutSlowInEasing)
            )
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(20.dp)
                .graphicsLayer {
                    rotationZ = if (allowed) state.progress.value * 360f else 0f
                }
                .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(4.dp))
        )
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = { state.replay() }, enabled = allowed) {
            Text("Animuj dekorację")
        }
    }
}
