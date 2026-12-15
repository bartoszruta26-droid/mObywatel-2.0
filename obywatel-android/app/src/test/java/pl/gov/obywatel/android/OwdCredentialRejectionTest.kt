// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.PublicKey
import org.junit.Assert.*
import org.junit.Test

/** Only negative, synthetic cases. No issuer signing keys or usable credentials. */
class OwdCredentialRejectionTest {
    private val now = 2_000_000L
    private val candidate = OwdCredentialVerifier.SignedCredential(
        issuerId = "synthetic-untrusted-issuer",
        schema = "synthetic-test-only",
        issuedAtEpochSeconds = now - 100,
        validUntilEpochSeconds = now + 100,
        fields = emptyMap(),
        signatureBase64 = "invalid-test-value"
    )

    // These rejection paths must return before using any key material.
    private val unusableKey = object : PublicKey {
        override fun getAlgorithm(): String = error("Unexpected key access")
        override fun getFormat(): String = error("Unexpected key access")
        override fun getEncoded(): ByteArray = error("Unexpected key access")
    }

    private fun assertRejected(result: OwdCredentialVerifier.Result) {
        assertFalse(result.valid)
        assertEquals(DataProvenance.LOCAL_USER, result.provenance)
        assertNull(result.issuerId)
    }

    @Test fun unknownIssuerCannotBeTrusted() {
        assertRejected(OwdCredentialVerifier.verify(candidate, emptyMap(), now))
    }

    @Test fun unrelatedIssuerKeyCannotAuthorizeCandidate() {
        assertRejected(OwdCredentialVerifier.verify(candidate, mapOf("different-issuer" to unusableKey), now))
    }

    @Test fun blankSchemaIsRejectedBeforeKeyUse() {
        val invalid = candidate.copy(schema = " ")
        assertRejected(OwdCredentialVerifier.verify(invalid, mapOf(candidate.issuerId to unusableKey), now))
    }

    @Test fun blankIssuerCannotBeAcceptedEvenWithDirectoryEntry() {
        val invalid = candidate.copy(issuerId = "")
        assertRejected(OwdCredentialVerifier.verify(invalid, mapOf("" to unusableKey), now))
    }

    @Test fun unknownIssuerRejectionDoesNotExposeSyntheticFields() {
        val privateValue = "synthetic-private-value"
        val invalid = candidate.copy(fields = mapOf("synthetic-field" to privateValue))
        val result = OwdCredentialVerifier.verify(invalid, emptyMap(), now)
        assertRejected(result)
        assertFalse(result.reason.contains(privateValue))
        assertFalse(result.reason.contains(candidate.issuerId))
    }

    @Test fun expiredCredentialIsRejectedBeforeKeyUse() {
        val expired = candidate.copy(validUntilEpochSeconds = now)
        assertRejected(OwdCredentialVerifier.verify(expired, mapOf(candidate.issuerId to unusableKey), now))
    }

    @Test fun reversedValidityIntervalIsRejected() {
        val invalid = candidate.copy(issuedAtEpochSeconds = now + 30, validUntilEpochSeconds = now + 20)
        assertRejected(OwdCredentialVerifier.verify(invalid, mapOf(candidate.issuerId to unusableKey), now))
    }

    @Test fun futureIssueTimeBeyondToleranceIsRejected() {
        val invalid = candidate.copy(issuedAtEpochSeconds = now + 61, validUntilEpochSeconds = now + 120)
        assertRejected(OwdCredentialVerifier.verify(invalid, mapOf(candidate.issuerId to unusableKey), now))
    }
}
