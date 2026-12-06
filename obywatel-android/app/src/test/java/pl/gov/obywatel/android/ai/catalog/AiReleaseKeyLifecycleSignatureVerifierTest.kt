// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.util.Base64

class AiReleaseKeyLifecycleSignatureVerifierTest {
    private val transitionFields = listOf(
        "schemaVersion", "domain", "rootEpoch", "sequence", "issuerKeyId",
        "issuerPublicKeySha256", "subjectKeyId", "subjectAlgorithm",
        "subjectPublicKeySha256", "usages", "repositoryId", "productId",
        "issuedAtEpochSeconds", "notBeforeEpochSeconds", "notAfterEpochSeconds",
        "overlapUntilEpochSeconds", "previousTransitionSha256", "reason"
    )

    private val revocationFields = listOf(
        "schemaVersion", "domain", "rootEpoch", "sequence", "issuerKeyId",
        "issuerPublicKeySha256", "revokedKeyId", "revokedKeyPublicKeySha256",
        "scope", "reason", "issuedAtEpochSeconds", "previousRevocationSha256",
        "repositoryId", "productId"
    )

    private fun rsaKeyPair(bits: Int = 2_048): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(bits) }.generateKeyPair()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun transitionPayload(
        issuerKey: PublicKey,
        overrides: Map<String, String> = emptyMap()
    ): ByteArray {
        val values = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-transition",
            "rootEpoch" to "1",
            "sequence" to "1",
            "issuerKeyId" to "root-release",
            "issuerPublicKeySha256" to sha256(issuerKey.encoded),
            "subjectKeyId" to "release-2026-q4",
            "subjectAlgorithm" to "SHA256withRSA",
            "subjectPublicKeySha256" to "b".repeat(64),
            "usages" to "checkpoint,manifest,transition",
            "repositoryId" to "1432331942",
            "productId" to "obywatel-android",
            "issuedAtEpochSeconds" to "1800000000",
            "notBeforeEpochSeconds" to "1800000300",
            "notAfterEpochSeconds" to "1831536000",
            "overlapUntilEpochSeconds" to "0",
            "previousTransitionSha256" to "-",
            "reason" to "scheduled-rotation"
        )
        overrides.forEach { (key, value) -> values[key] = value }
        return transitionFields.joinToString("\n", postfix = "\n") { field ->
            field + "=" + values.getValue(field)
        }.toByteArray(Charsets.US_ASCII)
    }

    private fun revocationPayload(
        issuerKey: PublicKey,
        overrides: Map<String, String> = emptyMap()
    ): ByteArray {
        val values = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-revocation",
            "rootEpoch" to "1",
            "sequence" to "1",
            "issuerKeyId" to "release-2026-q4",
            "issuerPublicKeySha256" to sha256(issuerKey.encoded),
            "revokedKeyId" to "release-2026-q3",
            "revokedKeyPublicKeySha256" to "b".repeat(64),
            "scope" to "all",
            "reason" to "compromised",
            "issuedAtEpochSeconds" to "1800000600",
            "previousRevocationSha256" to "-",
            "repositoryId" to "1432331942",
            "productId" to "obywatel-android"
        )
        overrides.forEach { (key, value) -> values[key] = value }
        return revocationFields.joinToString("\n", postfix = "\n") { field ->
            field + "=" + values.getValue(field)
        }.toByteArray(Charsets.US_ASCII)
    }

    private fun sign(bytes: ByteArray, privateKey: PrivateKey): String =
        Base64.getEncoder().encodeToString(
            Signature.getInstance("SHA256withRSA").run {
                initSign(privateKey)
                update(bytes)
                sign()
            }
        )

    @Test
    fun acceptsTransitionSignatureOverExactCanonicalPayloadBytes() {
        val issuer = rsaKeyPair()
        val payload = transitionPayload(issuer.public)

        AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
            payload,
            sign(payload, issuer.private),
            issuer.public
        )

        assertEquals(
            sha256(issuer.public.encoded),
            AiReleaseKeyLifecycleRecordParser.parseTransition(payload).issuerPublicKeySha256
        )
    }

    @Test
    fun acceptsRevocationSignatureOverExactCanonicalPayloadBytes() {
        val issuer = rsaKeyPair()
        val payload = revocationPayload(issuer.public)

        AiReleaseKeyLifecycleSignatureVerifier.verifyRevocationSignature(
            payload,
            sign(payload, issuer.private),
            issuer.public
        )
    }

    @Test
    fun rejectsPayloadModifiedAfterItWasSigned() {
        val issuer = rsaKeyPair()
        val original = transitionPayload(issuer.public)
        val signature = sign(original, issuer.private)
        val modified = original.toString(Charsets.US_ASCII)
            .replace("issuedAtEpochSeconds=1800000000", "issuedAtEpochSeconds=1800000001")
            .toByteArray(Charsets.US_ASCII)

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                modified, signature, issuer.public
            )
        }
    }

    @Test
    fun rejectsSignatureCreatedByAnotherRsaKey() {
        val issuer = rsaKeyPair()
        val attacker = rsaKeyPair()
        val payload = transitionPayload(issuer.public)

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, sign(payload, attacker.private), issuer.public
            )
        }
    }

    @Test
    fun rejectsPayloadFingerprintMismatchEvenWhenSignatureIsValid() {
        val issuer = rsaKeyPair()
        val payload = transitionPayload(
            issuer.public,
            mapOf("issuerPublicKeySha256" to "c".repeat(64))
        )

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, sign(payload, issuer.private), issuer.public
            )
        }
    }

    @Test
    fun rejectsSignatureMadeOverPayloadWithoutFinalLineFeed() {
        val issuer = rsaKeyPair()
        val payload = transitionPayload(issuer.public)
        val signature = sign(payload.copyOf(payload.size - 1), issuer.private)

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, signature, issuer.public
            )
        }
    }

    @Test
    fun rejectsNonCanonicalBase64AndOversizedSignatureInput() {
        val issuer = rsaKeyPair()
        val payload = transitionPayload(issuer.public)
        val validSignature = sign(payload, issuer.private)

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, validSignature.dropLast(2), issuer.public
            )
        }
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, "A".repeat(4_096), issuer.public
            )
        }
    }

    @Test
    fun rejectsCanonicalBase64WithWrongRsaSignatureLength() {
        val issuer = rsaKeyPair()
        val payload = transitionPayload(issuer.public)
        val shortSignature = Base64.getEncoder().encodeToString(ByteArray(128))

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, shortSignature, issuer.public
            )
        }
    }

    @Test
    fun rejectsWeakRsaIssuerKeys() {
        val weakIssuer = rsaKeyPair(1_024)
        val payload = transitionPayload(weakIssuer.public)

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, sign(payload, weakIssuer.private), weakIssuer.public
            )
        }
    }

    @Test
    fun rejectsNonRsaIssuerKeyEvenWhenItsFingerprintMatches() {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(256)
        val issuer = generator.generateKeyPair()
        val payload = transitionPayload(issuer.public)

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, "not-used", issuer.public
            )
        }
    }

    @Test
    fun rejectsWrongDomainBeforeCheckingSignature() {
        val issuer = rsaKeyPair()
        val payload = transitionPayload(issuer.public).toString(Charsets.US_ASCII)
            .replace(
                "domain=ai-release-key-transition",
                "domain=ai-release-key-revocation"
            )
            .toByteArray(Charsets.US_ASCII)

        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
                payload, sign(payload, issuer.private), issuer.public
            )
        }
    }
}
