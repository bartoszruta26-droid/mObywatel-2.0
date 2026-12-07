// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class AiReleaseKeyLifecycleStateValidatorTest {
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

    private val rootFingerprint = "a".repeat(64)
    private val firstSuccessorFingerprint = "b".repeat(64)
    private val secondSuccessorFingerprint = "c".repeat(64)
    private val trustBundleDigest = "d".repeat(64)

    private fun state(
        rootUsages: Set<ModelSigningKeyUsage> = ModelSigningKeyUsage.values().toSet(),
        transitionSequence: Long = 0L,
        transitionSha256: String? = null,
        revocationSequence: Long = 0L,
        revocationSha256: String? = null,
        additionalKeys: Map<String, AiReleaseKeyLifecycleKeyState> = emptyMap(),
        trustBundleVersion: Long = 7L,
        trustDigest: String = trustBundleDigest
    ): AiReleaseKeyLifecycleState {
        val root = AiReleaseKeyLifecycleKeyState(
            keyId = "root-release",
            publicKeySha256 = rootFingerprint,
            algorithm = "SHA256withRSA",
            usages = rootUsages,
            notBeforeEpochSeconds = 1L,
            notAfterEpochSeconds = 10_000_000_000L,
            isRoot = true
        )
        return AiReleaseKeyLifecycleState(
            rootEpoch = 1L,
            repositoryId = 1432331942L,
            productId = "obywatel-android",
            trustBundleVersion = trustBundleVersion,
            trustBundleSha256 = trustDigest,
            transitionSequence = transitionSequence,
            transitionSha256 = transitionSha256,
            revocationSequence = revocationSequence,
            revocationSha256 = revocationSha256,
            keyEntries = mapOf(root.keyId to root) + additionalKeys
        )
    }

    private fun transitionPayload(overrides: Map<String, String> = emptyMap()): ByteArray {
        val values = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-transition",
            "rootEpoch" to "1",
            "sequence" to "1",
            "issuerKeyId" to "root-release",
            "issuerPublicKeySha256" to rootFingerprint,
            "subjectKeyId" to "release-1",
            "subjectAlgorithm" to "SHA256withRSA",
            "subjectPublicKeySha256" to firstSuccessorFingerprint,
            "usages" to "checkpoint,manifest,revocation,transition",
            "repositoryId" to "1432331942",
            "productId" to "obywatel-android",
            "issuedAtEpochSeconds" to "100",
            "notBeforeEpochSeconds" to "110",
            "notAfterEpochSeconds" to "200",
            "overlapUntilEpochSeconds" to "0",
            "previousTransitionSha256" to "-",
            "reason" to "scheduled-rotation"
        )
        overrides.forEach { (key, value) -> values[key] = value }
        return transitionFields.joinToString("\n", postfix = "\n") { key ->
            key + "=" + values.getValue(key)
        }.toByteArray(Charsets.US_ASCII)
    }

    private fun secondTransitionPayload(
        previousDigest: String,
        overrides: Map<String, String> = emptyMap()
    ): ByteArray {
        val values = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-transition",
            "rootEpoch" to "1",
            "sequence" to "2",
            "issuerKeyId" to "release-1",
            "issuerPublicKeySha256" to firstSuccessorFingerprint,
            "subjectKeyId" to "release-2",
            "subjectAlgorithm" to "SHA256withRSA",
            "subjectPublicKeySha256" to secondSuccessorFingerprint,
            "usages" to "manifest",
            "repositoryId" to "1432331942",
            "productId" to "obywatel-android",
            "issuedAtEpochSeconds" to "120",
            "notBeforeEpochSeconds" to "130",
            "notAfterEpochSeconds" to "190",
            "overlapUntilEpochSeconds" to "0",
            "previousTransitionSha256" to previousDigest,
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
            "issuerKeyId" to "root-release",
            "issuerPublicKeySha256" to rootFingerprint,
            "revokedKeyId" to "release-1",
            "revokedKeyPublicKeySha256" to firstSuccessorFingerprint,
            "scope" to "all",
            "reason" to "compromised",
            "issuedAtEpochSeconds" to "150",
            "previousRevocationSha256" to "-",
            "repositoryId" to "1432331942",
            "productId" to "obywatel-android"
        )
        overrides.forEach { (key, value) -> values[key] = value }
        return revocationFields.joinToString("\n", postfix = "\n") { key ->
            key + "=" + values.getValue(key)
        }.toByteArray(Charsets.US_ASCII)
    }

    private fun digest(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun authorizedTransition(
        payload: ByteArray,
        trustVersion: Long = 7L,
        trustDigest: String = trustBundleDigest
    ): AuthorizedAiReleaseKeyTransitionSignature =
        AuthorizedAiReleaseKeyTransitionSignature(
            AiReleaseKeyLifecycleRecordParser.parseTransition(payload),
            trustVersion,
            trustDigest
        )

    private fun authorizedRevocation(
        payload: ByteArray,
        trustVersion: Long = 7L,
        trustDigest: String = trustBundleDigest
    ): AuthorizedAiReleaseKeyRevocationSignature =
        AuthorizedAiReleaseKeyRevocationSignature(
            AiReleaseKeyLifecycleRecordParser.parseRevocation(payload),
            trustVersion,
            trustDigest
        )

    private fun assertRejected(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected ModelManifestException.")
        } catch (_: ModelManifestException) {
            // Expected fail-closed validation result.
        }
    }

    private fun acceptFirstTransition(
        initial: AiReleaseKeyLifecycleState = state()
    ): Pair<AiReleaseKeyLifecycleState, ByteArray> {
        val payload = transitionPayload()
        val result = AiReleaseKeyLifecycleStateValidator.applyTransition(
            initial,
            authorizedTransition(payload)
        )
        return result.state to payload
    }

    @Test
    fun appliesNextTransitionAndAddsImmutableChildIdentity() {
        val payload = transitionPayload()
        val result = AiReleaseKeyLifecycleStateValidator.applyTransition(
            state(),
            authorizedTransition(payload)
        )

        assertEquals(AiReleaseKeyLifecycleDisposition.APPLIED, result.disposition)
        assertEquals(1L, result.state.transitionSequence)
        assertEquals(digest(payload), result.state.transitionSha256)
        assertEquals("root-release", result.state.keys.getValue("release-1").parentKeyId)
        assertEquals(firstSuccessorFingerprint, result.state.keys.getValue("release-1").publicKeySha256)
        assertEquals(
            setOf(
                ModelSigningKeyUsage.CHECKPOINT,
                ModelSigningKeyUsage.MANIFEST,
                ModelSigningKeyUsage.REVOCATION,
                ModelSigningKeyUsage.TRANSITION
            ),
            result.state.keys.getValue("release-1").usages
        )
    }

    @Test
    fun exactLatestTransitionReplayIsIdempotent() {
        val (afterFirst, payload) = acceptFirstTransition()
        val replay = AiReleaseKeyLifecycleStateValidator.applyTransition(
            afterFirst,
            authorizedTransition(payload)
        )

        assertEquals(AiReleaseKeyLifecycleDisposition.IDEMPOTENT_REPLAY, replay.disposition)
        assertEquals(afterFirst.transitionSequence, replay.state.transitionSequence)
        assertEquals(afterFirst.transitionSha256, replay.state.transitionSha256)
        assertEquals(afterFirst.keys.keys, replay.state.keys.keys)
    }

    @Test
    fun sameSequenceWithDifferentPayloadIsEquivocation() {
        val (afterFirst, _) = acceptFirstTransition()
        val alternative = transitionPayload(mapOf("reason" to "policy-change"))

        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                afterFirst,
                authorizedTransition(alternative)
            )
        }
    }

    @Test
    fun rejectsSequenceRollbackGapAndBrokenPredecessor() {
        val (afterFirst, firstPayload) = acceptFirstTransition()
        val secondPayload = secondTransitionPayload(digest(firstPayload))
        val afterSecond = AiReleaseKeyLifecycleStateValidator.applyTransition(
            afterFirst,
            authorizedTransition(secondPayload)
        ).state

        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                afterSecond,
                authorizedTransition(firstPayload)
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(
                    secondTransitionPayload("e".repeat(64))
                )
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                afterFirst,
                authorizedTransition(
                    secondTransitionPayload("e".repeat(64))
                )
            )
        }
    }

    @Test
    fun transitionChainIsBoundToRootEpochRepositoryAndProduct() {
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(transitionPayload(mapOf("rootEpoch" to "2")))
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(transitionPayload(mapOf("repositoryId" to "1432331943")))
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(transitionPayload(mapOf("productId" to "other-product")))
            )
        }
    }

    @Test
    fun authorizedSignatureMustUseExactTrustBundleSnapshot() {
        val payload = transitionPayload()
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(payload, trustVersion = 8L)
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(payload, trustDigest = "e".repeat(64))
            )
        }
    }

    @Test
    fun transitionRequiresKnownActiveIssuerWithMatchingFingerprintAndUsage() {
        val noTransition = state(setOf(ModelSigningKeyUsage.MANIFEST))
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                noTransition,
                authorizedTransition(transitionPayload())
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(
                    transitionPayload(mapOf("issuerPublicKeySha256" to "e".repeat(64)))
                )
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(
                    transitionPayload(mapOf("issuerKeyId" to "unknown-issuer"))
                )
            )
        }
    }

    @Test
    fun transitionCannotEscalateUsagesOrUseUnsupportedSuccessorAlgorithm() {
        val limitedRoot = state(
            setOf(ModelSigningKeyUsage.MANIFEST, ModelSigningKeyUsage.TRANSITION)
        )
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                limitedRoot,
                authorizedTransition(transitionPayload())
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(
                    transitionPayload(mapOf("subjectAlgorithm" to "Ed25519"))
                )
            )
        }
    }

    @Test
    fun successorValidityCannotOutliveIssuerOrStartBeforeIssuer() {
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(),
                authorizedTransition(
                    transitionPayload(mapOf("notAfterEpochSeconds" to "10000000001"))
                )
            )
        }
        val lateRoot = AiReleaseKeyLifecycleKeyState(
            keyId = "root-release",
            publicKeySha256 = rootFingerprint,
            algorithm = "SHA256withRSA",
            usages = ModelSigningKeyUsage.values().toSet(),
            notBeforeEpochSeconds = 150L,
            notAfterEpochSeconds = 10_000_000_000L,
            isRoot = true
        )
        val lateState = AiReleaseKeyLifecycleState(
            rootEpoch = 1L,
            repositoryId = 1432331942L,
            productId = "obywatel-android",
            trustBundleVersion = 7L,
            trustBundleSha256 = trustBundleDigest,
            transitionSequence = 0L,
            transitionSha256 = null,
            revocationSequence = 0L,
            revocationSha256 = null,
            keyEntries = mapOf(lateRoot.keyId to lateRoot)
        )
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                lateState,
                authorizedTransition(transitionPayload())
            )
        }
    }

    @Test
    fun transitionRejectsReusedKeyIdOrPublicKeyFingerprint() {
        val existing = AiReleaseKeyLifecycleKeyState(
            keyId = "legacy-release",
            publicKeySha256 = "e".repeat(64),
            algorithm = "SHA256withRSA",
            usages = setOf(ModelSigningKeyUsage.MANIFEST),
            notBeforeEpochSeconds = 1L,
            notAfterEpochSeconds = 500L
        )
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(additionalKeys = mapOf(existing.keyId to existing)),
                authorizedTransition(
                    transitionPayload(mapOf("subjectKeyId" to "legacy-release"))
                )
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                state(additionalKeys = mapOf(existing.keyId to existing)),
                authorizedTransition(
                    transitionPayload(mapOf("subjectPublicKeySha256" to existing.publicKeySha256))
                )
            )
        }
    }

    @Test
    fun revocationMarksTargetAndEveryDelegatedDescendant() {
        val (afterFirst, firstPayload) = acceptFirstTransition()
        val secondPayload = secondTransitionPayload(
            digest(firstPayload),
            mapOf("usages" to "revocation")
        )
        val afterSecond = AiReleaseKeyLifecycleStateValidator.applyTransition(
            afterFirst,
            authorizedTransition(secondPayload)
        ).state
        val revocation = revocationPayload()
        val result = AiReleaseKeyLifecycleStateValidator.applyRevocation(
            afterSecond,
            authorizedRevocation(revocation)
        )

        assertEquals(AiReleaseKeyLifecycleDisposition.APPLIED, result.disposition)
        assertEquals(1L, result.state.revocationSequence)
        assertEquals(digest(revocation), result.state.revocationSha256)
        assertTrue(result.state.keys.getValue("release-1").revoked)
        assertTrue(result.state.keys.getValue("release-2").revoked)
        assertFalse(result.state.keys.getValue("root-release").revoked)
        assertEquals(2L, result.state.transitionSequence)
    }

    @Test
    fun exactLatestRevocationReplayIsIdempotentAndAlternativeIsRejected() {
        val (afterFirst, _) = acceptFirstTransition()
        val revocation = revocationPayload()
        val afterRevocation = AiReleaseKeyLifecycleStateValidator.applyRevocation(
            afterFirst,
            authorizedRevocation(revocation)
        ).state
        val replay = AiReleaseKeyLifecycleStateValidator.applyRevocation(
            afterRevocation,
            authorizedRevocation(revocation)
        )
        assertEquals(AiReleaseKeyLifecycleDisposition.IDEMPOTENT_REPLAY, replay.disposition)

        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyRevocation(
                afterRevocation,
                authorizedRevocation(
                    revocationPayload(mapOf("reason" to "retired"))
                )
            )
        }
    }

    @Test
    fun revocationRequiresKnownTargetMatchingFingerprintAndNonRootTarget() {
        val (afterFirst, _) = acceptFirstTransition()
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyRevocation(
                afterFirst,
                authorizedRevocation(
                    revocationPayload(mapOf("revokedKeyId" to "unknown-key"))
                )
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyRevocation(
                afterFirst,
                authorizedRevocation(
                    revocationPayload(mapOf("revokedKeyPublicKeySha256" to "e".repeat(64)))
                )
            )
        }
        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyRevocation(
                afterFirst,
                authorizedRevocation(
                    revocationPayload(
                        mapOf(
                            "revokedKeyId" to "root-release",
                            "revokedKeyPublicKeySha256" to rootFingerprint
                        )
                    )
                )
            )
        }
    }

    @Test
    fun revokedIssuerCannotAuthorizeAnotherTransition() {
        val (afterFirst, firstPayload) = acceptFirstTransition()
        val secondPayload = secondTransitionPayload(digest(firstPayload))
        val afterSecond = AiReleaseKeyLifecycleStateValidator.applyTransition(
            afterFirst,
            authorizedTransition(secondPayload)
        ).state
        val afterRevocation = AiReleaseKeyLifecycleStateValidator.applyRevocation(
            afterSecond,
            authorizedRevocation(revocationPayload())
        ).state
        val thirdPayload = secondTransitionPayload(
            digest(secondPayload),
            mapOf(
                "sequence" to "3",
                "issuerKeyId" to "release-1",
                "issuerPublicKeySha256" to firstSuccessorFingerprint,
                "subjectKeyId" to "release-3",
                "subjectPublicKeySha256" to "f".repeat(64),
                "issuedAtEpochSeconds" to "160",
                "notBeforeEpochSeconds" to "170",
                "notAfterEpochSeconds" to "180"
            )
        )

        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyTransition(
                afterRevocation,
                authorizedTransition(thirdPayload)
            )
        }
    }

    @Test
    fun descendantCannotRevokeItsOwnAncestor() {
        val (afterFirst, firstPayload) = acceptFirstTransition()
        val secondPayload = secondTransitionPayload(
            digest(firstPayload),
            mapOf("usages" to "revocation")
        )
        val afterSecond = AiReleaseKeyLifecycleStateValidator.applyTransition(
            afterFirst,
            authorizedTransition(secondPayload)
        ).state
        val selfRevokingAncestor = revocationPayload(
            mapOf(
                "issuerKeyId" to "release-2",
                "issuerPublicKeySha256" to secondSuccessorFingerprint
            )
        )

        assertRejected {
            AiReleaseKeyLifecycleStateValidator.applyRevocation(
                afterSecond,
                authorizedRevocation(selfRevokingAncestor)
            )
        }
    }

    @Test
    fun constructorRejectsDuplicateFingerprintsAndDelegationCycles() {
        val duplicate = AiReleaseKeyLifecycleKeyState(
            keyId = "duplicate-key",
            publicKeySha256 = rootFingerprint,
            algorithm = "SHA256withRSA",
            usages = setOf(ModelSigningKeyUsage.MANIFEST),
            notBeforeEpochSeconds = 1L,
            notAfterEpochSeconds = 500L
        )
        assertThrows(IllegalArgumentException::class.java) {
            state(additionalKeys = mapOf(duplicate.keyId to duplicate))
        }

        val root = AiReleaseKeyLifecycleKeyState(
            keyId = "root-release",
            publicKeySha256 = rootFingerprint,
            algorithm = "SHA256withRSA",
            usages = ModelSigningKeyUsage.values().toSet(),
            notBeforeEpochSeconds = 1L,
            notAfterEpochSeconds = 10_000_000_000L,
            isRoot = true
        )
        val child = AiReleaseKeyLifecycleKeyState(
            keyId = "child",
            publicKeySha256 = "b".repeat(64),
            algorithm = "SHA256withRSA",
            usages = setOf(ModelSigningKeyUsage.MANIFEST),
            notBeforeEpochSeconds = 1L,
            notAfterEpochSeconds = 500L,
            parentKeyId = "grandchild"
        )
        val grandchild = AiReleaseKeyLifecycleKeyState(
            keyId = "grandchild",
            publicKeySha256 = "c".repeat(64),
            algorithm = "SHA256withRSA",
            usages = setOf(ModelSigningKeyUsage.MANIFEST),
            notBeforeEpochSeconds = 1L,
            notAfterEpochSeconds = 500L,
            parentKeyId = "child"
        )
        assertThrows(IllegalArgumentException::class.java) {
            AiReleaseKeyLifecycleState(
                rootEpoch = 1L,
                repositoryId = 1432331942L,
                productId = "obywatel-android",
                trustBundleVersion = 7L,
                trustBundleSha256 = trustBundleDigest,
                transitionSequence = 0L,
                transitionSha256 = null,
                revocationSequence = 0L,
                revocationSha256 = null,
                keyEntries = mapOf(
                    root.keyId to root,
                    child.keyId to child,
                    grandchild.keyId to grandchild
                )
            )
        }
    }

    @Test
    fun transitionAndRevocationChainsAdvanceIndependently() {
        val (afterFirst, firstPayload) = acceptFirstTransition()
        val revocation = revocationPayload()
        val afterRevocation = AiReleaseKeyLifecycleStateValidator.applyRevocation(
            afterFirst,
            authorizedRevocation(revocation)
        ).state

        assertEquals(1L, afterRevocation.transitionSequence)
        assertEquals(digest(firstPayload), afterRevocation.transitionSha256)
        assertEquals(1L, afterRevocation.revocationSequence)
        assertEquals(digest(revocation), afterRevocation.revocationSha256)
        assertNull(state().transitionSha256)
    }
}
