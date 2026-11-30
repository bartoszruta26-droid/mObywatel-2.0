// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Parsed release-key records are untrusted data.
 *
 * This parser validates the exact canonical payload format only. It does not
 * verify detached signatures, resolve issuer permissions, validate public-key
 * fingerprints against key material, walk a trust chain, read a clock, or
 * persist sequence state. Callers must verify the signature over the original
 * bytes before using any parsed field to change trust state.
 */
data class ParsedAiReleaseKeyTransitionRecord internal constructor(
    val rootEpoch: Long,
    val sequence: Long,
    val issuerKeyId: String,
    val issuerPublicKeySha256: String,
    val subjectKeyId: String,
    val subjectAlgorithm: String,
    val subjectPublicKeySha256: String,
    val usages: List<String>,
    val repositoryId: Long,
    val productId: String,
    val issuedAtEpochSeconds: Long,
    val notBeforeEpochSeconds: Long,
    val notAfterEpochSeconds: Long,
    val overlapUntilEpochSeconds: Long,
    val previousTransitionSha256: String?,
    val reason: String,
    /** SHA-256 of the exact payload bytes, including the final LF. */
    val payloadSha256: String
)

/**
 * Parsed revocation records are untrusted until their detached signature and
 * issuer authorization have been verified by a separate trust-chain component.
 */
data class ParsedAiReleaseKeyRevocationRecord internal constructor(
    val rootEpoch: Long,
    val sequence: Long,
    val issuerKeyId: String,
    val issuerPublicKeySha256: String,
    val revokedKeyId: String,
    val revokedKeyPublicKeySha256: String,
    val scope: String,
    val reason: String,
    val issuedAtEpochSeconds: Long,
    val previousRevocationSha256: String?,
    val repositoryId: Long,
    val productId: String,
    /** SHA-256 of the exact payload bytes, including the final LF. */
    val payloadSha256: String
)

/**
 * Strict structural parser for version-1 release-key transition and revocation
 * payloads. The detached signature is intentionally not accepted here: it must
 * be checked against the exact original payload bytes by a separate verifier.
 */
object AiReleaseKeyLifecycleRecordParser {
    const val SCHEMA_VERSION = 1
    const val MAX_RECORD_BYTES = 4 * 1024

    private val transitionFields = listOf(
        "schemaVersion",
        "domain",
        "rootEpoch",
        "sequence",
        "issuerKeyId",
        "issuerPublicKeySha256",
        "subjectKeyId",
        "subjectAlgorithm",
        "subjectPublicKeySha256",
        "usages",
        "repositoryId",
        "productId",
        "issuedAtEpochSeconds",
        "notBeforeEpochSeconds",
        "notAfterEpochSeconds",
        "overlapUntilEpochSeconds",
        "previousTransitionSha256",
        "reason"
    )

    private val revocationFields = listOf(
        "schemaVersion",
        "domain",
        "rootEpoch",
        "sequence",
        "issuerKeyId",
        "issuerPublicKeySha256",
        "revokedKeyId",
        "revokedKeyPublicKeySha256",
        "scope",
        "reason",
        "issuedAtEpochSeconds",
        "previousRevocationSha256",
        "repositoryId",
        "productId"
    )

    private val positiveIntegerPattern = Regex("^[1-9][0-9]{0,18}$")
    private val nonNegativeIntegerPattern = Regex("^(0|[1-9][0-9]{0,18})$")
    private val sha256Pattern = Regex("^[0-9a-f]{64}$")
    private val keyIdPattern = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")
    private val productIdPattern = Regex("^[a-z0-9][a-z0-9._-]{0,63}$")
    private val allowedUsages = setOf("checkpoint", "manifest", "revocation", "transition")
    private val allowedSubjectAlgorithms = setOf("SHA256withRSA", "Ed25519")
    private val transitionReasons = setOf("scheduled-rotation", "incident-response", "policy-change")
    private val revocationReasons = setOf("compromised", "retired", "superseded", "policy-violation")

    fun parseTransition(payloadBytes: ByteArray): ParsedAiReleaseKeyTransitionRecord {
        val fields = parseCanonicalFields(
            payloadBytes,
            transitionFields,
            "ai-release-key-transition"
        )
        val rootEpoch = positiveLong(fields, "rootEpoch")
        val sequence = positiveLong(fields, "sequence")
        val issuerKeyId = keyId(fields, "issuerKeyId")
        val issuerFingerprint = sha256(fields, "issuerPublicKeySha256")
        val subjectKeyId = keyId(fields, "subjectKeyId")
        val subjectAlgorithm = fields.getValue("subjectAlgorithm")
        if (subjectAlgorithm !in allowedSubjectAlgorithms) {
            fail("Nieobsługiwany identyfikator algorytmu klucza następcy.")
        }
        val subjectFingerprint = sha256(fields, "subjectPublicKeySha256")
        if (subjectKeyId == issuerKeyId || subjectFingerprint == issuerFingerprint) {
            fail("Klucz następcy musi być odrębny od klucza wystawcy.")
        }

        val usagesText = fields.getValue("usages")
        val usages = usagesText.split(',')
        if (usages.isEmpty() || usages.any { it !in allowedUsages } ||
            usages.size != usages.distinct().size || usages != usages.sorted()) {
            fail("Lista zastosowań jest pusta, powtórzona, nieznana lub niekanonicznie uporządkowana.")
        }

        val repositoryId = positiveLong(fields, "repositoryId")
        val productId = productId(fields, "productId")
        val issuedAt = positiveLong(fields, "issuedAtEpochSeconds")
        val notBefore = positiveLong(fields, "notBeforeEpochSeconds")
        val notAfter = positiveLong(fields, "notAfterEpochSeconds")
        val overlapUntil = nonNegativeLong(fields, "overlapUntilEpochSeconds")
        if (issuedAt > notBefore || notBefore >= notAfter) {
            fail("Nieprawidłowa kolejność czasu wystawienia i okresu delegacji.")
        }
        if (overlapUntil != 0L && overlapUntil !in notBefore..notAfter) {
            fail("Koniec okresu nakładania musi mieścić się w okresie delegacji.")
        }

        val previous = previousDigest(
            sequence,
            fields.getValue("previousTransitionSha256"),
            "previousTransitionSha256"
        )
        val reason = fields.getValue("reason")
        if (reason !in transitionReasons) {
            fail("Nieznana przyczyna rotacji klucza.")
        }

        return ParsedAiReleaseKeyTransitionRecord(
            rootEpoch = rootEpoch,
            sequence = sequence,
            issuerKeyId = issuerKeyId,
            issuerPublicKeySha256 = issuerFingerprint,
            subjectKeyId = subjectKeyId,
            subjectAlgorithm = subjectAlgorithm,
            subjectPublicKeySha256 = subjectFingerprint,
            usages = usages,
            repositoryId = repositoryId,
            productId = productId,
            issuedAtEpochSeconds = issuedAt,
            notBeforeEpochSeconds = notBefore,
            notAfterEpochSeconds = notAfter,
            overlapUntilEpochSeconds = overlapUntil,
            previousTransitionSha256 = previous,
            reason = reason,
            payloadSha256 = sha256(payloadBytes)
        )
    }

    fun parseRevocation(payloadBytes: ByteArray): ParsedAiReleaseKeyRevocationRecord {
        val fields = parseCanonicalFields(
            payloadBytes,
            revocationFields,
            "ai-release-key-revocation"
        )
        val rootEpoch = positiveLong(fields, "rootEpoch")
        val sequence = positiveLong(fields, "sequence")
        val issuerKeyId = keyId(fields, "issuerKeyId")
        val issuerFingerprint = sha256(fields, "issuerPublicKeySha256")
        val revokedKeyId = keyId(fields, "revokedKeyId")
        val revokedFingerprint = sha256(fields, "revokedKeyPublicKeySha256")
        val scope = fields.getValue("scope")
        if (scope != "all") {
            fail("Wersja 1 obsługuje wyłącznie pełny zakres unieważnienia.")
        }
        val reason = fields.getValue("reason")
        if (reason !in revocationReasons) {
            fail("Nieznana przyczyna unieważnienia klucza.")
        }
        val issuedAt = positiveLong(fields, "issuedAtEpochSeconds")
        val previous = previousDigest(
            sequence,
            fields.getValue("previousRevocationSha256"),
            "previousRevocationSha256"
        )

        return ParsedAiReleaseKeyRevocationRecord(
            rootEpoch = rootEpoch,
            sequence = sequence,
            issuerKeyId = issuerKeyId,
            issuerPublicKeySha256 = issuerFingerprint,
            revokedKeyId = revokedKeyId,
            revokedKeyPublicKeySha256 = revokedFingerprint,
            scope = scope,
            reason = reason,
            issuedAtEpochSeconds = issuedAt,
            previousRevocationSha256 = previous,
            repositoryId = positiveLong(fields, "repositoryId"),
            productId = productId(fields, "productId"),
            payloadSha256 = sha256(payloadBytes)
        )
    }

    private fun parseCanonicalFields(
        payloadBytes: ByteArray,
        expectedFields: List<String>,
        expectedDomain: String
    ): Map<String, String> {
        if (payloadBytes.isEmpty() || payloadBytes.size > MAX_RECORD_BYTES) {
            fail("Rekord klucza jest pusty albo przekracza limit rozmiaru.")
        }
        if (payloadBytes.any { byte ->
                val value = byte.toInt() and 0xff
                value != 0x0a && value !in 0x21..0x7e
            }) {
            fail("Rekord klucza musi zawierać wyłącznie drukowalne ASCII i LF.")
        }
        if (payloadBytes.last().toInt() != 0x0a ||
            (payloadBytes.size > 1 && payloadBytes[payloadBytes.lastIndex - 1].toInt() == 0x0a)) {
            fail("Rekord klucza musi kończyć się dokładnie jednym LF.")
        }

        val lines = payloadBytes.toString(StandardCharsets.US_ASCII)
            .dropLast(1)
            .split('\n')
        if (lines.size != expectedFields.size) {
            fail("Rekord klucza ma nieprawidłową liczbę pól.")
        }

        val values = LinkedHashMap<String, String>(expectedFields.size)
        lines.forEachIndexed { index, line ->
            val separator = line.indexOf('=')
            if (separator <= 0 || separator != line.lastIndexOf('=')) {
                fail("Pole rekordu ma niekanoniczną składnię.")
            }
            val key = line.substring(0, separator)
            val value = line.substring(separator + 1)
            if (key != expectedFields[index] || value.isEmpty()) {
                fail("Rekord ma niekanoniczną kolejność pól albo pustą wartość.")
            }
            values[key] = value
        }

        if (values["schemaVersion"] != SCHEMA_VERSION.toString() ||
            values["domain"] != expectedDomain) {
            fail("Rekord ma nieobsługiwaną wersję schematu lub domenę.")
        }
        return values
    }

    private fun positiveLong(fields: Map<String, String>, name: String): Long {
        val value = fields.getValue(name)
        if (!positiveIntegerPattern.matches(value)) {
            fail("Pole liczbowe musi być dodatnią liczbą dziesiętną bez zer wiodących: " + name)
        }
        return value.toLongOrNull()
            ?: fail("Pole liczbowe przekracza zakres Long: " + name)
    }

    private fun nonNegativeLong(fields: Map<String, String>, name: String): Long {
        val value = fields.getValue(name)
        if (!nonNegativeIntegerPattern.matches(value)) {
            fail("Pole liczbowe ma niekanoniczny zapis: " + name)
        }
        return value.toLongOrNull()
            ?: fail("Pole liczbowe przekracza zakres Long: " + name)
    }

    private fun keyId(fields: Map<String, String>, name: String): String =
        fields.getValue(name).also {
            if (!keyIdPattern.matches(it)) fail("Nieprawidłowy identyfikator klucza: " + name)
        }

    private fun productId(fields: Map<String, String>, name: String): String =
        fields.getValue(name).also {
            if (!productIdPattern.matches(it)) fail("Nieprawidłowy identyfikator produktu.")
        }

    private fun sha256(fields: Map<String, String>, name: String): String =
        fields.getValue(name).also {
            if (!sha256Pattern.matches(it)) fail("Niekanoniczny SHA-256 w polu: " + name)
        }

    private fun previousDigest(sequence: Long, value: String, name: String): String? {
        if (sequence == 1L) {
            if (value != "-") fail("Pierwszy rekord sekwencji musi używać znacznika '-': " + name)
            return null
        }
        if (!sha256Pattern.matches(value)) {
            fail("Kolejny rekord sekwencji musi wskazywać SHA-256 poprzednika: " + name)
        }
        return value
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun fail(message: String): Nothing =
        throw ModelManifestException(message)
}
