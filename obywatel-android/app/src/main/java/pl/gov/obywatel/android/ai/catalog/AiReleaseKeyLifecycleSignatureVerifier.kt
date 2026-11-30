// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64

/**
 * Verifies the detached RSA/SHA-256 signature of a canonical lifecycle payload.
 *
 * A successful result proves only that the supplied RSA key verifies the exact
 * payload bytes and matches the issuer fingerprint inside that payload. It does
 * NOT prove that the key is trusted, active, authorized for the transition or
 * revocation usage, in scope for this repository/product, or current.
 *
 * The caller must obtain the key from an independently authenticated trust store
 * and enforce issuer authorization before treating a record as trusted.
 */
object AiReleaseKeyLifecycleSignatureVerifier {
    const val MIN_RSA_MODULUS_BITS = 2_048
    const val MAX_RSA_MODULUS_BITS = 8_192
    const val MAX_PUBLIC_KEY_X509_BYTES = 16 * 1_024
    private val MIN_RSA_PUBLIC_EXPONENT = BigInteger.valueOf(65_537L)

    /**
     * Verifies a transition signature over the exact canonical payload bytes,
     * including the final LF. The issuer algorithm is selected from the supplied
     * key type, never from an untrusted transport field or the successor algorithm.
     */
    fun verifyTransitionSignature(
        payloadBytes: ByteArray,
        signatureBase64: String,
        issuerPublicKey: PublicKey
    ) {
        // Snapshot once so parsing and signature verification cannot observe
        // different contents if the caller mutates its ByteArray concurrently.
        val exactPayloadBytes = payloadBytes.copyOf()
        val record = AiReleaseKeyLifecycleRecordParser.parseTransition(exactPayloadBytes)
        verifyRsaSha256(
            payloadBytes = exactPayloadBytes,
            signatureBase64 = signatureBase64,
            issuerPublicKey = issuerPublicKey,
            expectedIssuerSha256 = record.issuerPublicKeySha256
        )
    }

    /** Verifies a revocation signature over the exact canonical payload bytes. */
    fun verifyRevocationSignature(
        payloadBytes: ByteArray,
        signatureBase64: String,
        issuerPublicKey: PublicKey
    ) {
        // Use the same immutable snapshot for parsing and signature verification.
        val exactPayloadBytes = payloadBytes.copyOf()
        val record = AiReleaseKeyLifecycleRecordParser.parseRevocation(exactPayloadBytes)
        verifyRsaSha256(
            payloadBytes = exactPayloadBytes,
            signatureBase64 = signatureBase64,
            issuerPublicKey = issuerPublicKey,
            expectedIssuerSha256 = record.issuerPublicKeySha256
        )
    }

    private fun verifyRsaSha256(
        payloadBytes: ByteArray,
        signatureBase64: String,
        issuerPublicKey: PublicKey,
        expectedIssuerSha256: String
    ) {
        if (payloadBytes.isEmpty() ||
            payloadBytes.size > AiReleaseKeyLifecycleRecordParser.MAX_RECORD_BYTES
        ) {
            fail("Payload podpisu jest pusty albo przekracza limit rozmiaru.")
        }

        val rsaKey = issuerPublicKey as? RSAPublicKey
            ?: fail("Weryfikacja cyklu życia kluczy obsługuje obecnie wyłącznie RSA.")

        val modulusBits = rsaKey.modulus.bitLength()
        if (modulusBits !in MIN_RSA_MODULUS_BITS..MAX_RSA_MODULUS_BITS) {
            fail("Klucz wystawcy RSA musi mieć od 2048 do 8192 bitów.")
        }
        if (rsaKey.publicExponent < MIN_RSA_PUBLIC_EXPONENT ||
            !rsaKey.publicExponent.testBit(0)
        ) {
            fail("Wykładnik publiczny RSA nie spełnia minimalnej polityki bezpieczeństwa.")
        }

        val encodedKey = issuerPublicKey.encoded?.copyOf()
            ?: fail("Klucz wystawcy nie udostępnia kodowania X.509.")
        if (encodedKey.size !in 128..MAX_PUBLIC_KEY_X509_BYTES) {
            fail("Kodowanie klucza wystawcy przekracza dozwolony rozmiar.")
        }

        val actualFingerprint = sha256(encodedKey)
        if (!MessageDigest.isEqual(
                actualFingerprint.toByteArray(StandardCharsets.US_ASCII),
                expectedIssuerSha256.toByteArray(StandardCharsets.US_ASCII)
            )
        ) {
            fail("Odcisk klucza wystawcy nie zgadza się z rekordem.")
        }

        val expectedSignatureBytes = (modulusBits + 7) / 8
        val maximumSignatureBase64Chars = ((expectedSignatureBytes + 2) / 3) * 4
        if (signatureBase64.isEmpty() ||
            signatureBase64.length > maximumSignatureBase64Chars
        ) {
            fail("Podpis jest pusty albo przekracza rozmiar wynikający z klucza RSA.")
        }

        val signatureBytes = runCatching {
            Base64.getDecoder().decode(signatureBase64)
        }.getOrElse {
            throw ModelManifestException("Nieprawidłowy zapis Base64 podpisu.", it)
        }

        if (signatureBytes.size != expectedSignatureBytes ||
            Base64.getEncoder().encodeToString(signatureBytes) != signatureBase64
        ) {
            fail("Podpis ma nieprawidłową długość albo niekanoniczny zapis Base64.")
        }

        val valid = runCatching {
            Signature.getInstance("SHA256withRSA").run {
                initVerify(rsaKey)
                update(payloadBytes)
                verify(signatureBytes)
            }
        }.getOrElse {
            throw ModelManifestException("Nie można zweryfikować podpisu RSA/SHA-256.", it)
        }

        if (!valid) {
            fail("Podpis nie obejmuje dokładnych bajtów payloadu.")
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun fail(message: String): Nothing =
        throw ModelManifestException(message)
}
