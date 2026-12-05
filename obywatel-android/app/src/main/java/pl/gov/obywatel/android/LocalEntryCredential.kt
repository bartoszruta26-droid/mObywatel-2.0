// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent

internal enum class LocalCredentialAvailability {
    REQUIRED, NOT_CONFIGURED, UNAVAILABLE
}

/** Device credentials are entered in Android's own trusted system UI, never in the app. */
internal object LocalEntryCredential {
    fun availability(context: Context): LocalCredentialAvailability =
        runCatching {
            val manager = context.getSystemService(KeyguardManager::class.java)
            when {
                manager == null -> LocalCredentialAvailability.UNAVAILABLE
                manager.isDeviceSecure -> LocalCredentialAvailability.REQUIRED
                else -> LocalCredentialAvailability.NOT_CONFIGURED
            }
        }.getOrDefault(LocalCredentialAvailability.UNAVAILABLE)

    @Suppress("DEPRECATION")
    fun confirmationIntent(context: Context): Intent? =
        runCatching {
            val manager = context.getSystemService(KeyguardManager::class.java)
            if (manager?.isDeviceSecure == true) {
                manager.createConfirmDeviceCredentialIntent(
                    "Odblokuj lokalne dane aplikacji",
                    "Użyj zabezpieczenia ekranu urządzenia."
                )
            } else null
        }.getOrNull()
}

/** Ignore unsolicited or stale activity results, including results after recreation. */
internal fun acceptLocalCredentialResult(
    pending: Boolean,
    atLoginScreen: Boolean,
    successful: Boolean
): Boolean = pending && atLoginScreen && successful
