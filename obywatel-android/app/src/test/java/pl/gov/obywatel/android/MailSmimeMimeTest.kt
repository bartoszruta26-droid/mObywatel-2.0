// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.util.Base64
import java.util.Date

class MailSmimeMimeTest {
    private val mime = "Content-Type: multipart/mixed; boundary=example\r\n\r\n--example\r\nContent-Type: text/plain\r\n\r\nPRIVATE MESSAGE\r\n--example\r\nContent-Type: application/octet-stream\r\nContent-Transfer-Encoding: base64\r\n\r\nAQID\r\n--example--\r\n".toByteArray()

    @Test fun disabledBuildNeverConsultsCertificatesOrChangesMime() {
        var calls = 0
        for ((debug, approved) in listOf(true to false, true to true, false to false)) {
            val result = mailPrepareMimeEntity(debug, approved, mime) { calls++; error("Unexpected certificate lookup") }
            check(!result.encrypted)
            check(result.entity.contentEquals(mime))
            check(result.entity !== mime)
        }
        check(calls == 0)
    }

    @Test fun enabledBuildNeverFallsBackToPlaintextOnMissingCertificates() {
        check(runCatching { mailPrepareMimeEntity(false, true, mime) { emptyList() } }.isFailure)
        check(runCatching { mailPrepareMimeEntity(false, true, mime) { error("No trusted certificates") } }.isFailure)
    }

    @Test fun wrapsWholeMimeEntityIncludingAttachmentsInStandardSmimeType() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val subject = X500Name("CN=Test")
        val now = System.currentTimeMillis()
        val certificate = JcaX509CertificateConverter().getCertificate(JcaX509v3CertificateBuilder(subject,
            BigInteger.ONE, Date(now - 60_000), Date(now + 600_000), subject, pair.public)
            .build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private)))
        val result = mailPrepareMimeEntity(false, true, mime) { listOf(certificate) }
        check(result.encrypted)
        val output = result.entity.toString(Charsets.US_ASCII)
        val parts = output.split("\r\n\r\n", limit = 2)
        check(parts.size == 2)
        check("Content-Type: application/pkcs7-mime; smime-type=authEnveloped-data; name=smime.p7m" in parts[0])
        check("Content-Transfer-Encoding: base64" in parts[0])
        check("PRIVATE MESSAGE" !in output)
        check(parts[1].split("\r\n").all { it.length <= 76 })
        val cms = Base64.getMimeDecoder().decode(parts[1])
        check(MailSmimeCipher.decrypt(cms, certificate, pair.private).contentEquals(mime))
    }
}
