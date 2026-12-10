// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Compile-time policy only. The transport must not activate encryption before key management is ready. */
internal fun mailContentEncryptionEnabledForBuild(): Boolean =
    mailContentEncryptionEnabled(BuildConfig.DEBUG, BuildConfig.MAIL_CONTENT_ENCRYPTION_ENABLED)
