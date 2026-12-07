// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.MessageDigest

class AiReleaseKeyLifecycleRecordParserTest {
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

    private fun transitionPayload(overrides: Map<String, String> = emptyMap()): ByteArray {
        val values = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-transition",
            "rootEpoch" to "1",
            "sequence" to "1",
            "issuerKeyId" to "root-release",
            "issuerPublicKeySha256" to "a".repeat(64),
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
        return transitionFields.joinToString("\n", postfix = "\n") { key ->
            key + "=" + values.getValue(key)
        }.toByteArray(Charsets.US_ASCII)
    }

    private fun revocationPayload(overrides: Map<String, String> = emptyMap()): ByteArray {
        val values = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-revocation",
            "rootEpoch" to "1",
            "sequence" to "1",
            "issuerKeyId" to "release-2026-q4",
            "issuerPublicKeySha256" to "a".repeat(64),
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
        return revocationFields.joinToString("\n", postfix = "\n") { key ->
            key + "=" + values.getValue(key)
        }.toByteArray(Charsets.US_ASCII)
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun assertTransitionRejected(bytes: ByteArray) {
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleRecordParser.parseTransition(bytes)
        }
    }

    private fun assertRevocationRejected(bytes: ByteArray) {
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleRecordParser.parseRevocation(bytes)
        }
    }

    @Test
    fun parsesCanonicalTransitionAndHashesExactPayloadBytes() {
        val bytes = transitionPayload()
        val record = AiReleaseKeyLifecycleRecordParser.parseTransition(bytes)

        assertEquals(1L, record.rootEpoch)
        assertEquals(1L, record.sequence)
        assertEquals("root-release", record.issuerKeyId)
        assertEquals("release-2026-q4", record.subjectKeyId)
        assertEquals(listOf("checkpoint", "manifest", "transition"), record.usages)
        assertEquals(1432331942L, record.repositoryId)
        assertEquals("obywatel-android", record.productId)
        assertNull(record.previousTransitionSha256)
        assertEquals(sha256(bytes), record.payloadSha256)
        assertEquals(false, record.payloadSha256 == sha256(bytes.copyOf(bytes.size - 1)))
    }

    @Test
    fun acceptsSchemaAllowedEd25519IdentifierAndBoundedOverlap() {
        val record = AiReleaseKeyLifecycleRecordParser.parseTransition(
            transitionPayload(mapOf(
                "subjectAlgorithm" to "Ed25519",
                "overlapUntilEpochSeconds" to "1800000900"
            ))
        )
        assertEquals("Ed25519", record.subjectAlgorithm)
        assertEquals(1800000900L, record.overlapUntilEpochSeconds)
    }

    @Test
    fun parsesCanonicalRevocationAndHashesExactPayloadBytes() {
        val bytes = revocationPayload()
        val record = AiReleaseKeyLifecycleRecordParser.parseRevocation(bytes)

        assertEquals(1L, record.rootEpoch)
        assertEquals(1L, record.sequence)
        assertEquals("release-2026-q3", record.revokedKeyId)
        assertEquals("all", record.scope)
        assertEquals("compromised", record.reason)
        assertNull(record.previousRevocationSha256)
        assertEquals(sha256(bytes), record.payloadSha256)
    }

    @Test
    fun acceptsSecondSequenceOnlyWithCanonicalPreviousDigest() {
        val digest = "c".repeat(64)
        val transition = AiReleaseKeyLifecycleRecordParser.parseTransition(
            transitionPayload(mapOf("sequence" to "2", "previousTransitionSha256" to digest))
        )
        val revocation = AiReleaseKeyLifecycleRecordParser.parseRevocation(
            revocationPayload(mapOf("sequence" to "2", "previousRevocationSha256" to digest))
        )
        assertEquals(digest, transition.previousTransitionSha256)
        assertEquals(digest, revocation.previousRevocationSha256)
    }

    @Test
    fun rejectsMalformedByteEncodingAndLineEndings() {
        val validTransition = transitionPayload()
        val validRevocation = revocationPayload()
        val withBom = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + validTransition
        val nonAscii = validTransition.toString(Charsets.US_ASCII)
            .replace("rootEpoch=1", "rootEpoch=ą").toByteArray(Charsets.UTF_8)
        val crlf = validTransition.toString(Charsets.US_ASCII)
            .replace("\n", "\r\n").toByteArray(Charsets.US_ASCII)
        val missingLf = validTransition.copyOf(validTransition.size - 1)
        val doubleLf = validTransition + byteArrayOf(0x0a)
        val tab = validTransition.toString(Charsets.US_ASCII)
            .replace("productId=obywatel-android", "productId=obywatel\tandroid")
            .toByteArray(Charsets.US_ASCII)
        val trailingSpace = validTransition.toString(Charsets.US_ASCII)
            .replace("productId=obywatel-android", "productId=obywatel-android ")
            .toByteArray(Charsets.US_ASCII)

        listOf(withBom, nonAscii, crlf, missingLf, doubleLf, tab, trailingSpace).forEach {
            assertTransitionRejected(it)
        }
        assertRevocationRejected(validRevocation.copyOf(validRevocation.size - 1))
    }

    @Test
    fun rejectsWrongDomainSchemaOrderDuplicateMissingAndExtraFields() {
        val valid = transitionPayload().toString(Charsets.US_ASCII)
        val wrongDomain = valid.replace(
            "domain=ai-release-key-transition",
            "domain=ai-model-manifest-checkpoint"
        ).toByteArray(Charsets.US_ASCII)
        val wrongSchema = valid.replace("schemaVersion=1", "schemaVersion=2")
            .toByteArray(Charsets.US_ASCII)
        val reordered = valid.replace(
            "rootEpoch=1\nsequence=1",
            "sequence=1\nrootEpoch=1"
        ).toByteArray(Charsets.US_ASCII)
        val duplicate = valid.replace(
            "sequence=1\n",
            "rootEpoch=1\n"
        ).toByteArray(Charsets.US_ASCII)
        val missing = valid.replace("reason=scheduled-rotation\n", "")
            .toByteArray(Charsets.US_ASCII)
        val extra = (valid + "unexpected=value\n").toByteArray(Charsets.US_ASCII)

        listOf(wrongDomain, wrongSchema, reordered, duplicate, missing, extra).forEach {
            assertTransitionRejected(it)
        }
    }

    @Test
    fun rejectsMalformedIdentifiersFingerprintsAndAlgorithm() {
        val invalid = listOf(
            transitionPayload(mapOf("issuerKeyId" to "../root")),
            transitionPayload(mapOf("subjectKeyId" to "release key")),
            transitionPayload(mapOf("issuerPublicKeySha256" to "A".repeat(64))),
            transitionPayload(mapOf("subjectPublicKeySha256" to "b".repeat(63))),
            transitionPayload(mapOf("subjectAlgorithm" to "SHA512withRSA")),
            transitionPayload(mapOf("productId" to "Obywatel-Android")),
            transitionPayload(mapOf("productId" to "obywatel android")),
            transitionPayload(mapOf("subjectKeyId" to "root-release")),
            transitionPayload(mapOf("subjectPublicKeySha256" to "a".repeat(64)))
        )
        invalid.forEach(::assertTransitionRejected)
    }

    @Test
    fun rejectsUnknownDuplicateOrUnsortedUsages() {
        listOf(
            "unknown,manifest",
            "manifest,manifest",
            "transition,manifest",
            "checkpoint,manifest,transition,unknown",
            ""
        ).forEach { usage ->
            assertTransitionRejected(transitionPayload(mapOf("usages" to usage)))
        }
    }

    @Test
    fun rejectsNonCanonicalOrOutOfRangeIntegerFields() {
        listOf(
            transitionPayload(mapOf("rootEpoch" to "0")),
            transitionPayload(mapOf("rootEpoch" to "01")),
            transitionPayload(mapOf("sequence" to "+1")),
            transitionPayload(mapOf("sequence" to "9223372036854775808")),
            transitionPayload(mapOf("repositoryId" to "0")),
            transitionPayload(mapOf("issuedAtEpochSeconds" to "1.0")),
            transitionPayload(mapOf("overlapUntilEpochSeconds" to "00"))
        ).forEach(::assertTransitionRejected)
    }

    @Test
    fun rejectsInvalidTransitionTimeAndOverlapRelations() {
        listOf(
            transitionPayload(mapOf("issuedAtEpochSeconds" to "1800000400")),
            transitionPayload(mapOf(
                "notBeforeEpochSeconds" to "1831536000",
                "notAfterEpochSeconds" to "1831536000"
            )),
            transitionPayload(mapOf("overlapUntilEpochSeconds" to "1800000200")),
            transitionPayload(mapOf("overlapUntilEpochSeconds" to "1831536001"))
        ).forEach(::assertTransitionRejected)
    }

    @Test
    fun rejectsSequenceOneWithPreviousDigestAndLaterSequenceWithoutIt() {
        assertTransitionRejected(
            transitionPayload(mapOf("previousTransitionSha256" to "c".repeat(64)))
        )
        assertTransitionRejected(
            transitionPayload(mapOf("sequence" to "2", "previousTransitionSha256" to "-"))
        )
        assertRevocationRejected(
            revocationPayload(mapOf("sequence" to "2", "previousRevocationSha256" to "-"))
        )
    }

    @Test
    fun rejectsTransitionAndRevocationPayloadsOverSizeLimit() {
        assertTransitionRejected(ByteArray(AiReleaseKeyLifecycleRecordParser.MAX_RECORD_BYTES + 1) { 0x41 })
        assertRevocationRejected(ByteArray(AiReleaseKeyLifecycleRecordParser.MAX_RECORD_BYTES + 1) { 0x41 })
    }

    @Test
    fun rejectsRevocationScopeReasonFingerprintAndIdentifierErrors() {
        listOf(
            revocationPayload(mapOf("scope" to "manifest-only")),
            revocationPayload(mapOf("reason" to "unknown")),
            revocationPayload(mapOf("revokedKeyPublicKeySha256" to "B".repeat(64))),
            revocationPayload(mapOf("revokedKeyId" to "../old")),
            revocationPayload(mapOf("issuerKeyId" to ""))
        ).forEach(::assertRevocationRejected)
    }

    @Test
    fun rejectsWrongRevocationDomainAndNonCanonicalPreviousDigest() {
        val wrongDomain = revocationPayload().toString(Charsets.US_ASCII)
            .replace("domain=ai-release-key-revocation", "domain=ai-release-key-transition")
            .toByteArray(Charsets.US_ASCII)
        assertRevocationRejected(wrongDomain)
        assertRevocationRejected(
            revocationPayload(mapOf("previousRevocationSha256" to "C".repeat(64)))
        )
    }
}
