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
        if (!motionAllowed) {
            Text(
                "Animacje wyłączone w ustawieniach systemu",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (animationEnabled && sensorState == PreviewSensorState.UNAVAILABLE) {
            Text(
                "Podgląd bez czujnika ruchu",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (animationEnabled && sensorState == PreviewSensorState.INTERRUPTED) {
            Text(
                "Dopływ danych z czujnika ruchu został przerwany",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (animationEnabled && sensorState == PreviewSensorState.DELAYED) {
            Text(
                "Czujnik ruchu nie przesłał jeszcze danych",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (animationEnabled && sensorState == PreviewSensorState.AWAITING_SAMPLE) {
            // A short-lived startup state should not interrupt a screen reader.
            Text(
                "Oczekiwanie na dane czujnika ruchu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
