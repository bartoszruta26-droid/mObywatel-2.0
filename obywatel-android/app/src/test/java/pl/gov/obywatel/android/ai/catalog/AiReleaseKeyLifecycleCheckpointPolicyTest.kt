// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AiReleaseKeyLifecycleCheckpointPolicyTest {
    private val trustDigest = "d".repeat(64)
    private val transitionDigest = "a".repeat(64)
    private val revocationDigest = "b".repeat(64)

    private fun checkpoint(
        rootEpoch: Long = 1L,
        repositoryId: Long = 1432331942L,
        productId: String = "obywatel-android",
        trustBundleVersion: Long = 7L,
        trustBundleSha256: String = trustDigest,
        transitionSequence: Long = 0L,
        transitionSha256: String? = null,
        revocationSequence: Long = 0L,
        revocationSha256: String? = null
    ) = AiReleaseKeyLifecycleCheckpoint(
        rootEpoch = rootEpoch,
        repositoryId = repositoryId,
        productId = productId,
        trustBundleVersion = trustBundleVersion,
        trustBundleSha256 = trustBundleSha256,
        transitionSequence = transitionSequence,
        transitionSha256 = transitionSha256,
        revocationSequence = revocationSequence,
        revocationSha256 = revocationSha256
    )

    @Test
    fun acceptsOneVerifiedAdvanceInEachIndependentChain() {
        val current = checkpoint()
        val next = checkpoint(
            trustBundleVersion = 8L,
            trustBundleSha256 = "e".repeat(64),
            transitionSequence = 1L,
            transitionSha256 = transitionDigest,
            revocationSequence = 1L,
            revocationSha256 = revocationDigest
        )

        AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(current, next)
    }

    @Test
    fun acceptsTrustBundleAdvanceWithoutChangingLifecycleSequences() {
        AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
            checkpoint(),
            checkpoint(
                trustBundleVersion = 8L,
                trustBundleSha256 = "e".repeat(64)
            )
        )
    }

    @Test
    fun acceptsExactIdempotentCheckpoint() {
        val current = checkpoint(
            transitionSequence = 1L,
            transitionSha256 = transitionDigest,
            revocationSequence = 1L,
            revocationSha256 = revocationDigest
        )
        AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(current, current.copy())
    }

    @Test
    fun rejectsTransitionAndRevocationRollback() {
        val current = checkpoint(
            transitionSequence = 1L,
            transitionSha256 = transitionDigest,
            revocationSequence = 1L,
            revocationSha256 = revocationDigest
        )
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                checkpoint(revocationSequence = 1L, revocationSha256 = revocationDigest)
            )
        }
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                checkpoint(transitionSequence = 1L, transitionSha256 = transitionDigest)
            )
        }
    }

    @Test
    fun rejectsSameSequenceEquivocationInEitherChain() {
        val current = checkpoint(
            transitionSequence = 1L,
            transitionSha256 = transitionDigest,
            revocationSequence = 1L,
            revocationSha256 = revocationDigest
        )
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                current.copy(transitionSha256 = "c".repeat(64))
            )
        }
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                current.copy(revocationSha256 = "c".repeat(64))
            )
        }
    }

    @Test
    fun rejectsSkippedLifecycleSequences() {
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                checkpoint(),
                checkpoint(transitionSequence = 2L, transitionSha256 = transitionDigest)
            )
        }
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                checkpoint(),
                checkpoint(revocationSequence = 2L, revocationSha256 = revocationDigest)
            )
        }
    }

    @Test
    fun rejectsRootEpochAndScopeChangesOutsideRecovery() {
        val current = checkpoint()
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                checkpoint(rootEpoch = 2L)
            )
        }
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                checkpoint(repositoryId = 1432331943L)
            )
        }
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                checkpoint(productId = "other-product")
            )
        }
    }

    @Test
    fun rejectsTrustBundleRollbackAndSameVersionDigestEquivocation() {
        val current = checkpoint()
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                checkpoint(trustBundleVersion = 6L)
            )
        }
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(
                current,
                checkpoint(trustBundleSha256 = "e".repeat(64))
            )
        }
    }

    @Test
    fun lifecycleCheckpointMustMatchTrustStoreMonotonicCheckpoint() {
        val lifecycle = checkpoint()
        lifecycle.requireMatchesTrustBundle(ModelTrustCheckpoint(7L, trustDigest))

        assertThrows(ModelManifestException::class.java) {
            lifecycle.requireMatchesTrustBundle(ModelTrustCheckpoint(8L, "e".repeat(64)))
        }
    }

    @Test
    fun checkpointCanBeDerivedFromValidatedLifecycleState() {
        val root = AiReleaseKeyLifecycleKeyState(
            keyId = "root-release",
            publicKeySha256 = "f".repeat(64),
            algorithm = "SHA256withRSA",
            usages = ModelSigningKeyUsage.values().toSet(),
            notBeforeEpochSeconds = 1L,
            notAfterEpochSeconds = 10_000_000_000L,
            isRoot = true
        )
        val state = AiReleaseKeyLifecycleState(
            rootEpoch = 1L,
            repositoryId = 1432331942L,
            productId = "obywatel-android",
            trustBundleVersion = 7L,
            trustBundleSha256 = trustDigest,
            transitionSequence = 1L,
            transitionSha256 = transitionDigest,
            revocationSequence = 2L,
            revocationSha256 = revocationDigest,
            keyEntries = mapOf(root.keyId to root)
        )

        val derived = AiReleaseKeyLifecycleCheckpoint.from(state)
        assertEquals(1L, derived.transitionSequence)
        assertEquals(2L, derived.revocationSequence)
        assertEquals(trustDigest, derived.trustBundleSha256)
        assertEquals(1L, derived.rootEpoch)
    }

    @Test
    fun rejectsCompetingWriterWithDifferentValidatedPredecessorDigest() {
        val expected = checkpoint(transitionSequence = 1L, transitionSha256 = "a".repeat(64))
        val stored = expected.copy(transitionSha256 = "b".repeat(64))
        val next = expected.copy(transitionSequence = 2L, transitionSha256 = "c".repeat(64))

        // Advance alone checks sequence ordering, not the signed record's predecessor.
        AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(stored, next)
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateCompareAndSwap(stored, expected, next)
        }
    }

    @Test
    fun acceptsExactPredecessorCompareAndSwap() {
        val expected = checkpoint(transitionSequence = 1L, transitionSha256 = "a".repeat(64))
        val next = expected.copy(transitionSequence = 2L, transitionSha256 = "c".repeat(64))
        AiReleaseKeyLifecycleCheckpointPolicy.validateCompareAndSwap(expected, expected.copy(), next)
    }

    @Test
    fun rejectsStaleExpectedPredecessorEvenWhenReplacementIsIdempotent() {
        val stored = checkpoint(transitionSequence = 1L, transitionSha256 = "a".repeat(64))
        val expected = checkpoint()
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateCompareAndSwap(stored, expected, stored)
        }
    }

    @Test
    fun rejectsRollbackAfterMatchingExpectedPredecessor() {
        val current = checkpoint(transitionSequence = 1L, transitionSha256 = "a".repeat(64))
        assertThrows(ModelManifestException::class.java) {
            AiReleaseKeyLifecycleCheckpointPolicy.validateCompareAndSwap(
                current, current, checkpoint()
            )
        }
    }

    @Test
    fun checkpointRejectsInvalidSequenceAndDigestPairing() {
        assertThrows(IllegalArgumentException::class.java) {
            checkpoint(transitionSequence = 0L, transitionSha256 = transitionDigest)
        }
        assertThrows(IllegalArgumentException::class.java) {
            checkpoint(revocationSequence = 1L, revocationSha256 = null)
        }
    }
}
