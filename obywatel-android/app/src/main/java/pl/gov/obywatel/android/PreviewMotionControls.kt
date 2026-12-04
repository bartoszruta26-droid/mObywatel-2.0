// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val previewMotionButtonBackground = Color(0xFF2167BA)
internal val previewMotionButtonForeground = Color.White

@Composable
internal fun PreviewMotionControls(
    animationEnabled: Boolean,
    sensorState: PreviewSensorState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    motionAllowed: Boolean = true
) {
    var lastNotice by remember { mutableStateOf(PreviewSensorNotice.NONE) }
    val notice = nextPreviewSensorNotice(lastNotice, animationEnabled, sensorState, motionAllowed)
    // Remember only a status presented by a successful composition. Never store sensor samples.
    if (lastNotice != notice) SideEffect { lastNotice = notice }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Button(
            onClick = onToggle,
            enabled = motionAllowed,
            modifier = Modifier.semantics {
                stateDescription = when {
                    !motionAllowed -> "Animacja niedostępna"
                    animationEnabled -> "Animacja włączona"
                    else -> "Animacja wyłączona"
                }
            },
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = previewMotionButtonBackground,
                contentColor = previewMotionButtonForeground
            ),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp)
        ) {
            Text(
                if (animationEnabled && motionAllowed) "Wyłącz animację" else "Animuj",
                fontWeight = FontWeight.SemiBold
            )
        }
        val noticeText = notice.text
        if (noticeText != null) {
            // Keep warning and recovery at the same text position so the live region is updated.
            Text(
                noticeText,
                modifier = if (notice.polite) {
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                } else {
                    Modifier
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
