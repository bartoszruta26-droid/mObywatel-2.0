// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.cert.X509Certificate

internal fun mailContentEncryptionEnabledForBuild(): Boolean =
    mailContentEncryptionEnabled(BuildConfig.DEBUG, BuildConfig.MAIL_CONTENT_ENCRYPTION_ENABLED)

/** Disabled by default; the future transport must verify all recipient certificates before use. */
internal fun mailPrepareMimeEntityForBuild(mime: ByteArray,
    trustedRecipients: () -> List<X509Certificate>): MailPreparedMime =
    mailPrepareMimeEntity(BuildConfig.DEBUG, BuildConfig.MAIL_CONTENT_ENCRYPTION_ENABLED, mime, trustedRecipients)
