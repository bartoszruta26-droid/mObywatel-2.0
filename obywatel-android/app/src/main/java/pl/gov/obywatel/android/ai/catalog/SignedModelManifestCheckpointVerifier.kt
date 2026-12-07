// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.util.Base64

/**
 * Verifies a short-lived, nonce-bound checkpoint signed by the independently
 * provisioned release-authority root key. This is a protocol verifier, not a
 * network client or a persistent monotonic anchor.
 *
 * The signed payload is deliberately a small canonical ASCII record rather than
 * permissive JSON. Field order, separators and line endings are part of the
 * signature contract, preventing duplicate-key and parser-normalization ambiguity.
 */
object SignedModelManifestCheckpointVerifier {
    private val secureRandom = SecureRandom()

    /** Generate a fresh 256-bit request challenge encoded as URL-safe unpadded Base64. */
    fun createRequestNonce(): String {
        val randomBytes = ByteArray(32)
        secureRandom.nextBytes(randomBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes)
    }

    const val MAX_PAYLOAD_BYTES = 1_024
    const val MIN_RSA_BITS = 2_048
    const val MAX_RSA_BITS = 8_192
    const val DEFAULT_MAX_VALIDITY_SECONDS = 300L
    const val DEFAULT_CLOCK_SKEW_SECONDS = 30L

    /**
     * Expected payload (exact UTF-8/ASCII bytes, final LF required):
     * schemaVersion=2
     * domain=ai-model-manifest-checkpoint
     * revision=<positive decimal Long>
     * manifestSha256=<64 lowercase hexadecimal characters>
     * nonce=<32..128 URL-safe characters>
     * issuedAtEpochSeconds=<positive decimal Long>
     * expiresAtEpochSeconds=<positive decimal Long>
     */
    fun verify(
        payloadBytes: ByteArray,
        signatureBase64: String,
        pinnedRootKey: PublicKey,
        expectedNonce: String,
        nowEpochSeconds: Long,
        maxValiditySeconds: Long = DEFAULT_MAX_VALIDITY_SECONDS,
        clockSkewSeconds: Long = DEFAULT_CLOCK_SKEW_SECONDS
    ): ModelManifestCheckpoint {
        require(expectedNonce.matches(Regex("^[A-Za-z0-9_-]{32,128}$"))) {
            "Nonce żądania checkpointu ma nieprawidłowy format."
        }
        require(nowEpochSeconds > 0L) { "Nieprawidłowy czas weryfikacji." }
        require(maxValiditySeconds in 1L..3_600L) { "Nieprawidłowy limit ważności checkpointu." }
        require(clockSkewSeconds in 0L..300L) { "Nieprawidłowa tolerancja rozbieżności zegara." }
        require(payloadBytes.isNotEmpty() && payloadBytes.size <= MAX_PAYLOAD_BYTES) {
            "Podpisany checkpoint jest pusty albo przekracza limit rozmiaru."
        }

        val rsaKey = pinnedRootKey as? RSAPublicKey
            ?: throw ModelManifestException("Klucz główny checkpointu musi być kluczem RSA.")
        val modulusBits = rsaKey.modulus.bitLength()
        if (modulusBits !in MIN_RSA_BITS..MAX_RSA_BITS) {
            throw ModelManifestException("Klucz RSA checkpointu musi mieć od 2048 do 8192 bitów.")
        }

        val expectedSignatureBytes = (modulusBits + 7) / 8
        val maxSignatureChars = ((expectedSignatureBytes + 2) / 3) * 4
        if (signatureBase64.isEmpty() || signatureBase64.length > maxSignatureChars) {
            throw ModelManifestException("Podpis checkpointu jest pusty albo przekracza dopuszczalny rozmiar.")
        }
        val signatureBytes = runCatching { Base64.getDecoder().decode(signatureBase64) }
            .getOrElse { throw ModelManifestException("Nieprawidłowy zapis podpisu checkpointu.", it) }
        if (signatureBytes.size != expectedSignatureBytes ||
            Base64.getEncoder().encodeToString(signatureBytes) != signatureBase64) {
            throw ModelManifestException("Podpis checkpointu ma niekanoniczny zapis lub nieprawidłową długość.")
        }

        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(rsaKey)
        verifier.update(payloadBytes)
        val signatureValid = runCatching { verifier.verify(signatureBytes) }
            .getOrElse { throw ModelManifestException("Nie można zweryfikować podpisu checkpointu.", it) }
        if (!signatureValid) throw ModelManifestException("Podpis checkpointu jest nieprawidłowy.")

        val payload = parseCanonicalPayload(payloadBytes)
        if (!MessageDigest.isEqual(
                payload.nonce.toByteArray(StandardCharsets.US_ASCII),
                expectedNonce.toByteArray(StandardCharsets.US_ASCII)
            )) {
            throw ModelManifestException("Checkpoint nie odpowiada jednorazowemu nonce żądania.")
        }
        if (payload.expiresAt - payload.issuedAt > maxValiditySeconds) {
            throw ModelManifestException("Okres ważności checkpointu przekracza dozwolony limit.")
        }
        if (nowEpochSeconds < payload.issuedAt &&
            payload.issuedAt - nowEpochSeconds > clockSkewSeconds) {
            throw ModelManifestException("Checkpoint pochodzi z przyszłości względem zegara urządzenia.")
        }
        if (nowEpochSeconds > payload.expiresAt &&
            nowEpochSeconds - payload.expiresAt > clockSkewSeconds) {
            throw ModelManifestException("Checkpoint wygasł.")
        }
        return ModelManifestCheckpoint(payload.revision, payload.manifestSha256)
    }

    private data class ParsedPayload(
        val revision: Long,
        val manifestSha256: String,
        val nonce: String,
        val issuedAt: Long,
        val expiresAt: Long
    )

    private fun parseCanonicalPayload(bytes: ByteArray): ParsedPayload {
        if (bytes.any { (it.toInt() and 0xff) > 0x7f }) {
            throw ModelManifestException("Checkpoint musi być zapisany jako ASCII.")
        }
        val text = bytes.toString(StandardCharsets.US_ASCII)
        if (!text.endsWith('\n')) {
            throw ModelManifestException("Checkpoint musi kończyć się pojedynczym LF.")
        }
        val lines = text.dropLast(1).split('\n')
        if (lines.size != 7 ||
            lines[0] != "schemaVersion=2" ||
            lines[1] != "domain=ai-model-manifest-checkpoint" ||
            !lines[2].startsWith("revision=") ||
            !lines[3].startsWith("manifestSha256=") ||
            !lines[4].startsWith("nonce=") ||
            !lines[5].startsWith("issuedAtEpochSeconds=") ||
            !lines[6].startsWith("expiresAtEpochSeconds=")) {
            throw ModelManifestException("Checkpoint ma niekanoniczny format, domenę lub kolejność pól.")
        }
        val revisionText = lines[2].removePrefix("revision=")
        val digest = lines[3].removePrefix("manifestSha256=")
        val nonce = lines[4].removePrefix("nonce=")
        val issuedText = lines[5].removePrefix("issuedAtEpochSeconds=")
        val expiresText = lines[6].removePrefix("expiresAtEpochSeconds=")
        if (!revisionText.matches(Regex("^[1-9][0-9]{0,18}$")) ||
            !digest.matches(Regex("^[0-9a-f]{64}$")) ||
            !nonce.matches(Regex("^[A-Za-z0-9_-]{32,128}$")) ||
            !issuedText.matches(Regex("^[1-9][0-9]{0,18}$")) ||
            !expiresText.matches(Regex("^[1-9][0-9]{0,18}$"))) {
            throw ModelManifestException("Checkpoint zawiera pole o nieprawidłowym formacie.")
        }
        val revision = revisionText.toLongOrNull()
            ?: throw ModelManifestException("Rewizja checkpointu przekracza zakres.")
        val issuedAt = issuedText.toLongOrNull()
            ?: throw ModelManifestException("Czas wystawienia checkpointu przekracza zakres.")
        val expiresAt = expiresText.toLongOrNull()
            ?: throw ModelManifestException("Czas wygaśnięcia checkpointu przekracza zakres.")
        if (expiresAt < issuedAt) {
            throw ModelManifestException("Checkpoint wygasa przed chwilą wystawienia.")
        }
        return ParsedPayload(revision, digest, nonce, issuedAt, expiresAt)
    }
}
