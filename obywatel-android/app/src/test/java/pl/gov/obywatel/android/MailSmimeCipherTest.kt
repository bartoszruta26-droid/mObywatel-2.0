// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.bouncycastle.asn1.DEROctetString
import org.bouncycastle.asn1.cms.AuthEnvelopedData
import org.bouncycastle.asn1.cms.ContentInfo
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.util.Date

class MailSmimeCipherTest {
    private fun recipient(serial: Long) = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair().let { pair ->
        val subject = X500Name("CN=Test $serial")
        val now = System.currentTimeMillis()
        val certificate = JcaX509CertificateConverter().getCertificate(JcaX509v3CertificateBuilder(subject,
            BigInteger.valueOf(serial), Date(now - 60_000), Date(now + 600_000), subject, pair.public)
            .build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private)))
        certificate to pair.private
    }

    @Test fun encryptsForMultipleRecipientsWithFreshContentKey() {
        val (a, ka) = recipient(1)
        val (b, kb) = recipient(2)
        val (c, kc) = recipient(3)
        val clear = "Content-Type: text/plain; charset=UTF-8\r\n\r\nŻółć".toByteArray()
        val encrypted = MailSmimeCipher.encrypt(clear, listOf(a, b))
        check(!encrypted.contentEquals(clear))
        check(!MailSmimeCipher.encrypt(clear, listOf(a, b)).contentEquals(encrypted))
        check(MailSmimeCipher.decrypt(encrypted, a, ka).contentEquals(clear))
        check(MailSmimeCipher.decrypt(encrypted, b, kb).contentEquals(clear))
        check(runCatching { MailSmimeCipher.decrypt(encrypted, c, kc) }.isFailure)
        check(runCatching { MailSmimeCipher.decrypt(encrypted, a, kb) }.isFailure)
        check(runCatching { MailSmimeCipher.encrypt(clear, emptyList()) }.isFailure)
        check(runCatching { MailSmimeCipher.encrypt(clear, listOf(a, a)) }.isFailure)
    }

    @Test fun modifiedAuthenticationTagIsRejected() {
        val (cert, key) = recipient(4)
        val clear = "Content-Type: text/plain\r\n\r\nPrivate".toByteArray()
        val encrypted = MailSmimeCipher.encrypt(clear, listOf(cert))
        val info = ContentInfo.getInstance(encrypted)
        val data = AuthEnvelopedData.getInstance(info.content)
        val modified = data.mac.octets.copyOf().apply { this[0] = (this[0].toInt() xor 1).toByte() }
        val broken = ContentInfo(info.contentType, AuthEnvelopedData(data.originatorInfo, data.recipientInfos,
            data.authEncryptedContentInfo, data.authAttrs, DEROctetString(modified), data.unauthAttrs)).encoded
        check(runCatching { MailSmimeCipher.decrypt(broken, cert, key) }.isFailure)
        check(runCatching { MailSmimeCipher.decrypt(encrypted.copyOf(encrypted.size - 1), cert, key) }.isFailure)
    }

    @Test fun debugCanNeverActivateMessageEncryption() {
        check(!mailContentEncryptionEnabled(true, false))
        check(!mailContentEncryptionEnabled(true, true))
        check(!mailContentEncryptionEnabled(false, false))
        check(mailContentEncryptionEnabled(false, true))
    }
}
