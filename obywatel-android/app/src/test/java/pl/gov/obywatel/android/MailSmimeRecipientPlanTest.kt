// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.GeneralName
import org.bouncycastle.asn1.x509.GeneralNames
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.cert.X509Certificate
import java.util.Date

class MailSmimeRecipientPlanTest {
    private fun cert(serial: Long, vararg addresses: String): X509Certificate {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val subject = X500Name("CN=Test $serial")
        val now = System.currentTimeMillis()
        val builder = JcaX509v3CertificateBuilder(subject, BigInteger.valueOf(serial),
            Date(now - 60_000), Date(now + 600_000), subject, pair.public)
        if (addresses.isNotEmpty()) builder.addExtension(Extension.subjectAlternativeName, false,
            GeneralNames(addresses.map { GeneralName(GeneralName.rfc822Name, it) }.toTypedArray()))
        return JcaX509CertificateConverter().getCertificate(builder.build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private)))
    }

    @Test fun visibleAndBlindRecipientsHaveSeparateCertificatesAndEnvelopes() {
        val visible = cert(1, "A@example.org", "alias@example.org")
        val blind1 = cert(2, "b@example.org")
        val blind2 = cert(3, "c@example.org")
        val keys = mapOf("A@example.org" to visible, "alias@example.org" to visible,
            "b@example.org" to blind1, "c@example.org" to blind2)
        val lookups = mutableListOf<String>()
        val plan = mailSmimeRecipientPlan(listOf("A@EXAMPLE.ORG"), listOf("alias@example.org"),
            listOf("b@example.org", "c@example.org", "A@example.org", "b@EXAMPLE.ORG")) {
            lookups += it; keys[it]
        }
        check(plan.size == 3)
        check(plan[0].envelopeRecipients == listOf("A@EXAMPLE.ORG", "alias@example.org"))
        check(plan[0].certificates == listOf(visible))
        check(plan[1].envelopeRecipients == listOf("b@example.org") && plan[1].certificates == listOf(blind1))
        check(plan[2].envelopeRecipients == listOf("c@example.org") && plan[2].certificates == listOf(blind2))
        check(lookups == listOf("A@example.org", "alias@example.org", "b@example.org", "c@example.org"))
    }

    @Test fun refusesMissingOrMismatchedCertificateBeforeProducingAnyPlan() {
        val a = cert(4, "A@example.org")
        val noSan = cert(5)
        check(runCatching { mailSmimeRecipientPlan(listOf("A@example.org"), emptyList(), listOf("b@example.org")) {
            if (it == "A@example.org") a else null
        } }.isFailure)
        check(runCatching { mailSmimeRecipientPlan(listOf("a@example.org"), emptyList(), emptyList()) { a } }.isFailure)
        check(runCatching { mailSmimeRecipientPlan(listOf("A@example.org"), emptyList(), emptyList()) { noSan } }.isFailure)
        check(runCatching { mailSmimeRecipientPlan(emptyList(), emptyList(), emptyList()) { a } }.isFailure)
        check(runCatching { mailSmimeRecipientPlan(List(51) { "A@example.org" }, emptyList(), emptyList()) { a } }.isFailure)
        check(runCatching { mailSmimeRecipientPlan(listOf("A@example.org\n"), emptyList(), emptyList()) { a } }.isFailure)
        val blindOnly = mailSmimeRecipientPlan(emptyList(), emptyList(), listOf("A@example.org")) { a }
        check(blindOnly.single().envelopeRecipients == listOf("A@example.org"))
    }
}
