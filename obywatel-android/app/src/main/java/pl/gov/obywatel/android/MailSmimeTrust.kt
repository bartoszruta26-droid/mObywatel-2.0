// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.cert.CertPathValidator
import java.security.cert.CertificateFactory
import java.security.cert.CertStore
import java.security.cert.CollectionCertStoreParameters
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.security.cert.X509CRL
import java.security.interfaces.RSAPublicKey
import java.util.Date

/** Restricted S/MIME profile. Only explicitly provisioned CA anchors and supplied CRLs;
 * PKIX validates signatures, constraints and revocation. No soft-fail or system trust fallback.
 * Address binding is a separate required check before encryption. Not wired to transport.
 */
internal fun mailValidateSmimeCertificate(chain: List<X509Certificate>, anchors: Set<X509Certificate>,
    crls: List<X509CRL>, now: Date = Date()): X509Certificate {
    require(chain.size in 1..8 && anchors.size in 1..32 && crls.size in 1..64)
    val instant = Date(now.time)
    val leaf = chain.first()
    require(leaf.basicConstraints == -1 && leaf.keyUsage?.getOrElse(2) { false } == true)
    require(leaf.extendedKeyUsage?.contains("1.3.6.1.5.5.7.3.4") == true)
    require(((leaf.publicKey as? RSAPublicKey)?.modulus?.bitLength() ?: 0) >= 2048)
    require(chain.none { it in anchors })
    chain.forEach { it.checkValidity(instant) }
    anchors.forEach {
        it.checkValidity(instant)
        require(it.basicConstraints >= 0 && it.keyUsage?.getOrElse(5) { false } == true)
    }
    val currentCrls = crls.filter { !it.thisUpdate.after(instant) && it.nextUpdate?.after(instant) == true }
    require(currentCrls.isNotEmpty())
    val provider = BouncyCastleProvider()
    val path = CertificateFactory.getInstance("X.509", provider).generateCertPath(chain)
    val params = PKIXParameters(anchors.map { TrustAnchor(it, null) }.toSet()).apply {
        date = instant
        isRevocationEnabled = true
        addCertStore(CertStore.getInstance("Collection", CollectionCertStoreParameters(currentCrls)))
    }
    CertPathValidator.getInstance("PKIX", provider).validate(path, params)
    return leaf
}
