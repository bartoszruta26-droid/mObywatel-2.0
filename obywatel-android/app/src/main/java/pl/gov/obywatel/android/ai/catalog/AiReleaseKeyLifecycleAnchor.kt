// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

/**
 * Durable checkpoint for the complete accepted release-key lifecycle state.
 *
 * The checkpoint binds the two independent record chains to the exact trust
 * bundle snapshot against which their signatures were authorized.
 */
data class AiReleaseKeyLifecycleCheckpoint(
    val rootEpoch: Long,
    val repositoryId: Long,
    val productId: String,
    val trustBundleVersion: Long,
    val trustBundleSha256: String,
    val transitionSequence: Long,
    val transitionSha256: String?,
    val revocationSequence: Long,
    val revocationSha256: String?
) {
    init {
        require(rootEpoch > 0L) { "Epoka root musi być dodatnia." }
        require(repositoryId > 0L) { "Identyfikator repozytorium musi być dodatni." }
        require(PRODUCT_ID_PATTERN.matches(productId)) { "Nieprawidłowy identyfikator produktu." }
        require(trustBundleVersion > 0L) { "Wersja pakietu zaufania musi być dodatnia." }
        require(SHA256_PATTERN.matches(trustBundleSha256)) {
            "Skrót pakietu zaufania musi być kanonicznym SHA-256."
        }
        require(transitionSequence >= 0L && revocationSequence >= 0L) {
            "Sekwencje cyklu życia nie mogą być ujemne."
        }
        require((transitionSequence == 0L) == (transitionSha256 == null)) {
            "Sekwencja przejść i jej skrót muszą być obecne albo nieobecne łącznie."
        }
        require((revocationSequence == 0L) == (revocationSha256 == null)) {
            "Sekwencja unieważnień i jej skrót muszą być obecne albo nieobecne łącznie."
        }
        transitionSha256?.let {
            require(SHA256_PATTERN.matches(it)) { "Nieprawidłowy skrót ostatniego przejścia." }
        }
        revocationSha256?.let {
            require(SHA256_PATTERN.matches(it)) { "Nieprawidłowy skrót ostatniego unieważnienia." }
        }
    }

    fun requireMatchesTrustBundle(checkpoint: ModelTrustCheckpoint) {
        if (trustBundleVersion != checkpoint.version ||
            trustBundleSha256 != checkpoint.bundleSha256
        ) {
            throw ModelManifestException(
                "Checkpoint cyklu życia nie odpowiada monotonicznej kotwicy pakietu zaufania."
            )
        }
    }

    companion object {
        private val PRODUCT_ID_PATTERN = Regex("^[a-z0-9][a-z0-9._-]{0,63}$")
        private val SHA256_PATTERN = Regex("^[0-9a-f]{64}$")

        fun from(state: AiReleaseKeyLifecycleState): AiReleaseKeyLifecycleCheckpoint =
            AiReleaseKeyLifecycleCheckpoint(
                rootEpoch = state.rootEpoch,
                repositoryId = state.repositoryId,
                productId = state.productId,
                trustBundleVersion = state.trustBundleVersion,
                trustBundleSha256 = state.trustBundleSha256,
                transitionSequence = state.transitionSequence,
                transitionSha256 = state.transitionSha256,
                revocationSequence = state.revocationSequence,
                revocationSha256 = state.revocationSha256
            )
    }
}

/**
 * Contract for a lifecycle checkpoint provider.
 *
 * Production implementations must share a durable monotonic storage boundary
 * with the ModelTrustVersionAnchor methods inherited from this interface. The
 * complete tuple must be committed atomically outside the application-data
 * rollback domain, for example by a verified hardware-backed monotonic service
 * or an authenticated remote checkpoint bound to this installation/device.
 *
 * A file in app-private storage, even with atomic rename and a valid signature,
 * does not satisfy this contract. There is deliberately no file-backed or
 * in-memory production default. An implementation must reject rollback and
 * equivocation using [AiReleaseKeyLifecycleCheckpointPolicy] and must fail
 * closed if the provider is unavailable.
 *
 * Updating the trust-bundle checkpoint and lifecycle checkpoint may occur in
 * separate calls, but both must use the same monotonic durable state. During an
 * intermediate mismatch, callers must reject lifecycle-dependent operations
 * until both snapshots match exactly.
 */
interface AiReleaseKeyLifecycleAnchor : ModelTrustVersionAnchor {
    fun readLifecycleCheckpoint(): AiReleaseKeyLifecycleCheckpoint

    /**
     * Atomically advances the complete lifecycle tuple. The implementation
     * must atomically compare the complete stored tuple with [expected] and
     * durably commit [next] only if they match. A competing writer, stale
     * validated predecessor, or unavailable trusted storage MUST fail closed
     * without mutating the checkpoint. Revalidation against merely the current
     * sequence number is insufficient: predecessor hashes are part of the CAS.
     *
     * The caller must validate the signed lifecycle record against [expected]
     * before invoking this method. Implementations must execute the equality
     * check and [AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance] against
     * the same isolated durable snapshot as the atomic write.
     */
    fun advanceLifecycleCheckpoint(
        expected: AiReleaseKeyLifecycleCheckpoint,
        next: AiReleaseKeyLifecycleCheckpoint
    )
}

/**
 * Shared monotonicity policy for implementations of [AiReleaseKeyLifecycleAnchor].
 *
 * This policy validates ordering only. It does not provide durable storage,
 * hardware isolation, remote authentication or protection against restoration
 * of an older anchor implementation.
 */
object AiReleaseKeyLifecycleCheckpointPolicy {
    fun validateAdvance(
        current: AiReleaseKeyLifecycleCheckpoint,
        next: AiReleaseKeyLifecycleCheckpoint
    ) {
        if (next.rootEpoch != current.rootEpoch) {
            fail("Zmiana epoki root wymaga odrębnej procedury odzyskiwania.")
        }
        if (next.repositoryId != current.repositoryId || next.productId != current.productId) {
            fail("Checkpoint nie może zmienić zakresu repozytorium ani produktu.")
        }
        if (next.trustBundleVersion < current.trustBundleVersion) {
            fail("Odrzucono rollback wersji pakietu zaufania.")
        }
        if (next.trustBundleVersion == current.trustBundleVersion &&
            next.trustBundleSha256 != current.trustBundleSha256
        ) {
            fail("Wykryto equivocation pakietu zaufania przy tej samej wersji.")
        }

        validateChainAdvance(
            name = "przejść",
            currentSequence = current.transitionSequence,
            currentDigest = current.transitionSha256,
            nextSequence = next.transitionSequence,
            nextDigest = next.transitionSha256
        )
        validateChainAdvance(
            name = "unieważnień",
            currentSequence = current.revocationSequence,
            currentDigest = current.revocationSha256,
            nextSequence = next.revocationSequence,
            nextDigest = next.revocationSha256
        )
    }

    /**
     * Checks a proposed atomic replacement against the exact predecessor
     * used to validate the signed record. Providers MUST perform this check
     * inside their isolated durable compare-and-swap transaction.
     */
    fun validateCompareAndSwap(
        stored: AiReleaseKeyLifecycleCheckpoint,
        expected: AiReleaseKeyLifecycleCheckpoint,
        next: AiReleaseKeyLifecycleCheckpoint
    ) {
        if (stored != expected) {
            fail("Checkpoint zmienił się od chwili walidacji poprzednika; odrzucono konkurencyjny zapis.")
        }
        validateAdvance(stored, next)
    }

    private fun validateChainAdvance(
        name: String,
        currentSequence: Long,
        currentDigest: String?,
        nextSequence: Long,
        nextDigest: String?
    ) {
        if (nextSequence < currentSequence) {
            fail("Odrzucono rollback sekwencji " + name + ".")
        }
        if (nextSequence == currentSequence) {
            if (nextDigest != currentDigest) {
                fail("Wykryto equivocation łańcucha " + name + ".")
            }
            return
        }
        if (currentSequence == Long.MAX_VALUE || nextSequence != currentSequence + 1L) {
            fail("Checkpoint pomija co najmniej jedno ogniwo łańcucha " + name + ".")
        }
        if (nextDigest == null) {
            fail("Nowe ogniwo łańcucha " + name + " nie ma skrótu payloadu.")
        }
    }

    private fun fail(message: String): Nothing =
        throw ModelManifestException(message)
}
