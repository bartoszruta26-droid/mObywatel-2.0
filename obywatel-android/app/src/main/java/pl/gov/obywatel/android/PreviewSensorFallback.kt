// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Try supported sensors in preference order; a refused registration is not a session. */
internal fun <T : Any> registerPreviewSensor(candidates: List<T>, register: (T) -> Boolean): T? =
    candidates.distinct().firstOrNull { candidate ->
        try {
            register(candidate)
        } catch (_: SecurityException) {
            false
        }
    }
