// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.*
import org.bouncycastle.cert.X509v2CRLBuilder
import org.bouncycastle.cert.jcajce.JcaX509CRLConverter
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.cert.X509CRL
import java.util.Date

class MailSmimeTrustTest {
    private val now = Date()
    private val rootName = X500Name("CN=Test CA")
    private val rootKey = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val leafKey = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private fun date(delta: Long) = Date(now.time + delta)
    private fun signer() = JcaContentSignerBuilder("SHA256withRSA").build(rootKey.private)
    private val root = JcaX509CertificateConverter().getCertificate(JcaX509v3CertificateBuilder(rootName,
        BigInteger.ONE, date(-120000), date(120000), rootName, rootKey.public)
        .addExtension(Extension.basicConstraints, true, BasicConstraints(true))
        .addExtension(Extension.keyUsage, true, KeyUsage(KeyUsage.keyCertSign or KeyUsage.cRLSign))
        .build(signer()))
    private fun leaf(emailProtection: Boolean = true, expired: Boolean = false) =
        JcaX509CertificateConverter().getCertificate(JcaX509v3CertificateBuilder(rootName,
            BigInteger.TWO, date(-120000), date(if (expired) -60000 else 120000), X500Name("CN=Recipient"), leafKey.public)
            .addExtension(Extension.basicConstraints, true, BasicConstraints(false))
            .addExtension(Extension.keyUsage, true, KeyUsage(KeyUsage.keyEncipherment))
            .addExtension(Extension.extendedKeyUsage, false, ExtendedKeyUsage(if (emailProtection)
                KeyPurposeId.id_kp_emailProtection else KeyPurposeId.id_kp_serverAuth))
            .build(signer()))
    private fun crl(revoked: Boolean = false, stale: Boolean = false): X509CRL {
        val builder = X509v2CRLBuilder(rootName, date(-120000)).setNextUpdate(date(if (stale) -60000 else 120000))
        if (revoked) builder.addCRLEntry(BigInteger.TWO, date(-90000), CRLReason.keyCompromise)
        return JcaX509CRLConverter().getCRL(builder.build(signer()))
    }

    @Test fun explicitAnchorAndFreshCrlAreRequired() {
        val cert = leaf()
        check(mailValidateSmimeCertificate(listOf(cert), setOf(root), listOf(crl()), now) == cert)
        check(runCatching { mailValidateSmimeCertificate(listOf(cert), emptySet(), listOf(crl()), now) }.isFailure)
        check(runCatching { mailValidateSmimeCertificate(listOf(cert), setOf(root), emptyList(), now) }.isFailure)
        check(runCatching { mailValidateSmimeCertificate(listOf(cert), setOf(root), listOf(crl(stale = true)), now) }.isFailure)
        check(runCatching { mailValidateSmimeCertificate(listOf(cert), setOf(root), listOf(crl(revoked = true)), now) }.isFailure)
    }

    @Test fun rejectsExpiredOrWrongPurposeCertificatesAndAnchorAsLeaf() {
        check(runCatching { mailValidateSmimeCertificate(listOf(leaf(expired = true)), setOf(root), listOf(crl()), now) }.isFailure)
        check(runCatching { mailValidateSmimeCertificate(listOf(leaf(emailProtection = false)), setOf(root), listOf(crl()), now) }.isFailure)
        check(runCatching { mailValidateSmimeCertificate(listOf(root), setOf(root), listOf(crl()), now) }.isFailure)
        check(runCatching { mailValidateSmimeCertificate(emptyList(), setOf(root), listOf(crl()), now) }.isFailure)
    }
}
