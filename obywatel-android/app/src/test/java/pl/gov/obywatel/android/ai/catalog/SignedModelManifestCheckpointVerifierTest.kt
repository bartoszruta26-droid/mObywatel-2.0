// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class SignedModelManifestCheckpointVerifierTest {
    private val nonce = "0123456789abcdefghijklmnopqrstuv"
    private val now = 1_800_000_000L

    private fun keyPair(bits: Int = 2_048): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(bits) }.generateKeyPair()

    private fun payload(
        revision: String = "12",
        digest: String = "a".repeat(64),
        requestNonce: String = nonce,
        issuedAt: String = (now - 10).toString(),
        expiresAt: String = (now + 120).toString()
    ): ByteArray = (
        "schemaVersion=2\n" +
            "domain=ai-model-manifest-checkpoint\n" +
            "revision=$revision\n" +
            "manifestSha256=$digest\n" +
            "nonce=$requestNonce\n" +
            "issuedAtEpochSeconds=$issuedAt\n" +
            "expiresAtEpochSeconds=$expiresAt\n"
        ).toByteArray(Charsets.US_ASCII)

    private fun sign(bytes: ByteArray, keyPair: KeyPair): String {
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(keyPair.private)
        signer.update(bytes)
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    private fun verify(
        bytes: ByteArray,
        pair: KeyPair,
        requestNonce: String = nonce,
        timestamp: Long = now,
        maxValidity: Long = 300L
    ) = SignedModelManifestCheckpointVerifier.verify(
        bytes, sign(bytes, pair), pair.public, requestNonce, timestamp, maxValidity
    )

    @Test
    fun createsCryptographicallySizedUrlSafeRequestNonce() {
        val generated = SignedModelManifestCheckpointVerifier.createRequestNonce()
        assertEquals(43, generated.length)
        assertEquals(true, generated.matches(Regex("^[A-Za-z0-9_-]{43}$")))
    }

    @Test
    fun acceptsFreshRootSignedNonceBoundCheckpoint() {
        val pair = keyPair()
        val checkpoint = verify(payload(), pair)
        assertEquals(12L, checkpoint.revision)
        assertEquals("a".repeat(64), checkpoint.manifestSha256)
    }

    @Test
    fun rejectsResponseCapturedForAnotherRequest() {
        val pair = keyPair()
        val captured = payload(requestNonce = "abcdefghijklmnopqrstuvwxyzABCDEF")
        assertThrows(ModelManifestException::class.java) {
            verify(captured, pair, requestNonce = nonce)
        }
    }

    @Test
    fun rejectsExpiredCheckpointBeyondClockSkew() {
        val pair = keyPair()
        val expired = payload(issuedAt = (now - 500).toString(), expiresAt = (now - 100).toString())
        assertThrows(ModelManifestException::class.java) { verify(expired, pair) }
    }

    @Test
    fun rejectsCheckpointIssuedTooFarInFuture() {
        val pair = keyPair()
        val future = payload(issuedAt = (now + 90).toString(), expiresAt = (now + 180).toString())
        assertThrows(ModelManifestException::class.java) { verify(future, pair) }
    }

    @Test
    fun rejectsExcessiveValidityWindow() {
        val pair = keyPair()
        val longLived = payload(issuedAt = (now - 1).toString(), expiresAt = (now + 600).toString())
        assertThrows(ModelManifestException::class.java) { verify(longLived, pair, maxValidity = 300L) }
    }

    @Test
    fun rejectsTamperedPayloadAndNonCanonicalFieldOrder() {
        val pair = keyPair()
        val original = payload()
        val signature = sign(original, pair)
        val revisionValueOffset = "schemaVersion=2\ndomain=ai-model-manifest-checkpoint\nrevision=".toByteArray(Charsets.US_ASCII).size
        val tampered = original.copyOf()
        tampered[revisionValueOffset] = 51.toByte()
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestCheckpointVerifier.verify(tampered, signature, pair.public, nonce, now)
        }

        val reordered = (
            "schemaVersion=2\n" +
                "domain=ai-model-manifest-checkpoint\n" +
                "manifestSha256=" + "a".repeat(64) + "\n" +
                "revision=12\n" +
                "nonce=$nonce\n" +
                "issuedAtEpochSeconds=${now - 10}\n" +
                "expiresAtEpochSeconds=${now + 120}\n"
            ).toByteArray(Charsets.US_ASCII)
        assertThrows(ModelManifestException::class.java) {
            verify(reordered, pair)
        }
    }

    @Test
    fun rejectsCrossProtocolDomainSubstitutionEvenWithValidPinnedRootSignature() {
        val pair = keyPair()
        val canonical = payload().toString(Charsets.US_ASCII)
        val wrongDomain = canonical.replace(
            "domain=ai-model-manifest-checkpoint\\n",
            "domain=ai-model-package\\n"
        )
        val missingDomain = canonical.replace("domain=ai-model-manifest-checkpoint\\n", "")
        val legacySchema = canonical.replace("schemaVersion=2\\n", "schemaVersion=1\\n")

        listOf(wrongDomain, missingDomain, legacySchema).forEach { text ->
            assertThrows(ModelManifestException::class.java) {
                verify(text.toByteArray(Charsets.US_ASCII), pair)
            }
        }
    }

    @Test
    fun rejectsMalformedNumbersDigestNonceAndMissingFinalLineFeed() {
        val pair = keyPair()
        val invalidPayloads = listOf(
            payload(revision = "0"),
            payload(revision = "9223372036854775808"),
            payload(digest = "A".repeat(64)),
            payload(requestNonce = "short"),
            payload().copyOf(payload().size - 1),
            payload().toString(Charsets.US_ASCII).replace("\n", "\r\n").toByteArray(Charsets.US_ASCII),
            (payload().toString(Charsets.US_ASCII) + "unexpected=field\n").toByteArray(Charsets.US_ASCII),
            payload().toString(Charsets.US_ASCII).replace("revision=12\n", "revision=12\n\n").toByteArray(Charsets.US_ASCII),
            payload(issuedAt = "1", expiresAt = Long.MAX_VALUE.toString())
        )
        invalidPayloads.forEach { bytes ->
            assertThrows(ModelManifestException::class.java) { verify(bytes, pair) }
        }
    }

    @Test
    fun rejectsWeakRootKeyAndInvalidSignature() {
        val weak = keyPair(1_024)
        val bytes = payload()
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestCheckpointVerifier.verify(bytes, sign(bytes, weak), weak.public, nonce, now)
        }

        val trusted = keyPair()
        val attacker = keyPair()
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestCheckpointVerifier.verify(bytes, sign(bytes, attacker), trusted.public, nonce, now)
        }
    }
}
