// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.bouncycastle.asn1.cms.AuthEnvelopedData
import org.bouncycastle.asn1.cms.CMSObjectIdentifiers
import org.bouncycastle.asn1.cms.ContentInfo
import org.bouncycastle.asn1.cms.GCMParameters
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers
import org.bouncycastle.asn1.pkcs.RSAESOAEPparams
import org.bouncycastle.asn1.x509.AlgorithmIdentifier
import org.bouncycastle.cms.CMSAlgorithm
import org.bouncycastle.cms.CMSAuthEnvelopedData
import org.bouncycastle.cms.CMSAuthEnvelopedDataGenerator
import org.bouncycastle.cms.CMSProcessableByteArray
import org.bouncycastle.cms.jcajce.JceCMSContentEncryptorBuilder
import org.bouncycastle.cms.jcajce.JceKeyTransAuthEnvelopedRecipient
import org.bouncycastle.cms.jcajce.JceKeyTransRecipientId
import org.bouncycastle.cms.jcajce.JceKeyTransRecipientInfoGenerator
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.OutputAEADEncryptor
import org.bouncycastle.operator.jcajce.JceAsymmetricKeyWrapper
import java.security.AlgorithmParameters
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.MGF1ParameterSpec
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

internal fun mailContentEncryptionEnabled(debugBuild: Boolean, productionApproved: Boolean): Boolean =
    !debugBuild && productionApproved

/** S/MIME 4.0 authenticated CMS envelope. The caller must independently verify recipient
 * identity and certificate trust before invoking encrypt. This does not sign a message.
 * No network or key persistence; not yet connected to the transport or receiving UI.
 */
internal object MailSmimeCipher {
    private const val MAX_MIME_BYTES = 24 * 1024 * 1024
    private const val MAX_CMS_BYTES = MAX_MIME_BYTES + 2 * 1024 * 1024
    private const val MAX_RECIPIENTS = 50
    private val provider by lazy { BouncyCastleProvider() }
    private val random by lazy { SecureRandom() }
    private val oaep = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT)

    fun encrypt(mime: ByteArray, recipients: List<X509Certificate>): ByteArray {
        require(mime.size in 1..MAX_MIME_BYTES)
        require(recipients.size in 1..MAX_RECIPIENTS)
        require(recipients.map { it.issuerX500Principal to it.serialNumber }.distinct().size == recipients.size)
        val generator = CMSAuthEnvelopedDataGenerator()
        for (cert in recipients) {
            cert.checkValidity()
            require(cert.basicConstraints == -1)
            require((cert.publicKey as? RSAPublicKey)?.modulus?.bitLength() ?: 0 >= 2048)
            cert.keyUsage?.let { require(it.getOrElse(2) { false }) }
            cert.extendedKeyUsage?.let { require("1.3.6.1.5.5.7.3.4" in it) }
            val wrapper = JceAsymmetricKeyWrapper(oaep, cert.publicKey).setProvider(provider).setSecureRandom(random)
            generator.addRecipientInfoGenerator(JceKeyTransRecipientInfoGenerator(cert, wrapper).setProvider(provider))
        }
        val parameters = AlgorithmParameters.getInstance("GCM", provider).apply {
            init(GCMParameterSpec(128, ByteArray(12).also(random::nextBytes)))
        }
        val encryptor = JceCMSContentEncryptorBuilder(CMSAlgorithm.AES256_GCM)
            .setProvider(provider).setSecureRandom(random).setAlgorithmParameters(parameters).build() as OutputAEADEncryptor
        return generator.generate(CMSProcessableByteArray(mime), encryptor).encoded.also { inspect(it) }
    }

    private fun inspect(encoded: ByteArray): CMSAuthEnvelopedData {
        require(encoded.size in 1..MAX_CMS_BYTES)
        val info = ContentInfo.getInstance(encoded)
        require(info.contentType == CMSObjectIdentifiers.authEnvelopedData)
        val data = AuthEnvelopedData.getInstance(info.content)
        val algorithm = data.authEncryptedContentInfo.contentEncryptionAlgorithm
        require(algorithm.algorithm == CMSAlgorithm.AES256_GCM)
        val parameters = GCMParameters.getInstance(algorithm.parameters)
        require(parameters.nonce.size == 12 && parameters.icvLen == 16 && data.mac.octets.size == 16)
        require(data.recipientInfos.size() in 1..MAX_RECIPIENTS)
        return CMSAuthEnvelopedData(info)
    }

    fun decrypt(encoded: ByteArray, certificate: X509Certificate, key: PrivateKey): ByteArray {
        val data = inspect(encoded)
        val recipient = requireNotNull(data.recipientInfos.get(JceKeyTransRecipientId(certificate)))
        val algorithm = recipient.keyEncryptionAlgorithm
        require(algorithm.algorithm == PKCSObjectIdentifiers.id_RSAES_OAEP)
        val parameters = RSAESOAEPparams.getInstance(algorithm.parameters)
        require(parameters.hashAlgorithm.algorithm == NISTObjectIdentifiers.id_sha256)
        require(parameters.maskGenAlgorithm.algorithm == PKCSObjectIdentifiers.id_mgf1)
        require(AlgorithmIdentifier.getInstance(parameters.maskGenAlgorithm.parameters).algorithm == NISTObjectIdentifiers.id_sha256)
        require(parameters.pSourceAlgorithm == RSAESOAEPparams.DEFAULT_P_SOURCE_ALGORITHM)
        return recipient.getContent(JceKeyTransAuthEnvelopedRecipient(key).setProvider(provider))
            .also { require(it.size in 1..MAX_MIME_BYTES) }
    }
}
