// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** A local accessibility message, separate from motion state and sensor inputs. */
internal enum class PreviewSensorNotice(val text: String?, val polite: Boolean) {
    NONE(null, false),
    SYSTEM_DISABLED("Animacje wyłączone w ustawieniach systemu", true),
    UNAVAILABLE("Podgląd bez czujnika ruchu", true),
    WAITING("Oczekiwanie na dane czujnika ruchu", false),
    DELAYED("Czujnik ruchu nie przesłał jeszcze danych", true),
    INTERRUPTED("Dopływ danych z czujnika ruchu został przerwany", true),
    RECOVERED("Czujnik ruchu przesyła dane", true)
}

internal fun nextPreviewSensorNotice(
    previous: PreviewSensorNotice,
    animationEnabled: Boolean,
    sensorState: PreviewSensorState,
    motionAllowed: Boolean
): PreviewSensorNotice {
    if (!motionAllowed) return PreviewSensorNotice.SYSTEM_DISABLED
    if (!animationEnabled) return PreviewSensorNotice.NONE

    return when (sensorState) {
        PreviewSensorState.INACTIVE -> PreviewSensorNotice.NONE
        PreviewSensorState.UNAVAILABLE -> PreviewSensorNotice.UNAVAILABLE
        PreviewSensorState.AWAITING_SAMPLE -> PreviewSensorNotice.WAITING
        PreviewSensorState.DELAYED -> PreviewSensorNotice.DELAYED
        PreviewSensorState.INTERRUPTED -> PreviewSensorNotice.INTERRUPTED
        PreviewSensorState.RECEIVING -> when (previous) {
            PreviewSensorNotice.DELAYED,
            PreviewSensorNotice.INTERRUPTED,
            PreviewSensorNotice.RECOVERED -> PreviewSensorNotice.RECOVERED
            else -> PreviewSensorNotice.NONE
        }
    }
}
