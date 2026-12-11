// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.cert.X509Certificate
import java.util.Base64

internal data class MailPreparedMime(val entity: ByteArray, val encrypted: Boolean)

/** Prepares a complete MIME entity, including attachments. Outer message headers remain separate.
 * The future transport must supply certificates verified for every intended recipient and must
 * isolate blind recipients into separate envelopes before calling this function.
 */
internal fun mailPrepareMimeEntity(debugBuild: Boolean, productionApproved: Boolean, mime: ByteArray,
    trustedRecipients: () -> List<X509Certificate>): MailPreparedMime {
    if (!mailContentEncryptionEnabled(debugBuild, productionApproved)) return MailPreparedMime(mime.copyOf(), false)
    // Deliberately no plaintext fallback for missing keys, errors or encryption failure.
    val cms = MailSmimeCipher.encrypt(mime, trustedRecipients())
    val headers = "Content-Type: application/pkcs7-mime; smime-type=authEnveloped-data; name=smime.p7m\r\n" +
        "Content-Transfer-Encoding: base64\r\n" +
        "Content-Disposition: attachment; filename=smime.p7m\r\n\r\n"
    val encoded = Base64.getMimeEncoder(76, byteArrayOf(13, 10)).encode(cms)
    return MailPreparedMime(headers.toByteArray(Charsets.US_ASCII) + encoded + byteArrayOf(13, 10), true)
}
