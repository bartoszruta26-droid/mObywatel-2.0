// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.util.Collections
import java.util.LinkedHashMap

/**
 * One key identity in the locally reconstructed lifecycle graph.
 *
 * Bootstrap entries must come from an independently authenticated root
 * configuration or trust bundle. Descendants are added only after their
 * transition record has been authorized and accepted by the validator.
 */
data class AiReleaseKeyLifecycleKeyState(
    val keyId: String,
    val publicKeySha256: String,
    val algorithm: String,
    val usages: Set<ModelSigningKeyUsage>,
    val notBeforeEpochSeconds: Long,
    val notAfterEpochSeconds: Long,
    val parentKeyId: String? = null,
    val isRoot: Boolean = false,
    val revoked: Boolean = false
)

/**
 * Immutable input/output state for the pure lifecycle validator.
 *
 * The state is bound to one exact root-authenticated trust-bundle version and
 * digest. Callers must rebuild or explicitly re-authorize this state when that
 * snapshot changes. The key map is defensively copied.
 *
 * This object is not a persistence layer or a monotonic rollback anchor. Its
 * initial instance must come from independently authenticated bootstrap
 * material; a file-only copy is not a security boundary.
 */
class AiReleaseKeyLifecycleState(
    val rootEpoch: Long,
    val repositoryId: Long,
    val productId: String,
    val trustBundleVersion: Long,
    val trustBundleSha256: String,
    val transitionSequence: Long,
    val transitionSha256: String?,
    val revocationSequence: Long,
    val revocationSha256: String?,
    keyEntries: Map<String, AiReleaseKeyLifecycleKeyState>
) {
    val keys: Map<String, AiReleaseKeyLifecycleKeyState> =
        Collections.unmodifiableMap(
            LinkedHashMap(
                keyEntries.mapValues { (_, key) ->
                    key.copy(usages = Collections.unmodifiableSet(LinkedHashSet(key.usages)))
                }
            )
        )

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
        require(keys.isNotEmpty()) { "Stan cyklu życia wymaga co najmniej jednego klucza bootstrap." }
        require(keys.values.any { it.isRoot }) { "Stan cyklu życia wymaga klucza root bootstrap." }

        val fingerprints = HashSet<String>()
        keys.forEach { (mapKey, key) ->
            require(mapKey == key.keyId && KEY_ID_PATTERN.matches(key.keyId)) {
                "Mapa kluczy zawiera niezgodny lub nieprawidłowy keyId."
            }
            require(SHA256_PATTERN.matches(key.publicKeySha256)) {
                "Klucz ma nieprawidłowy odcisk SHA-256."
            }
            require(fingerprints.add(key.publicKeySha256)) {
                "Ten sam odcisk klucza publicznego występuje pod więcej niż jednym keyId."
            }
            require(key.algorithm == RSA_SHA256_ALGORITHM) {
                "Stan może zawierać wyłącznie algorytm aktualnie obsługiwany przez weryfikator: RSA/SHA-256."
            }
            require(key.usages.isNotEmpty()) { "Klucz nie ma żadnego zastosowania." }
            require(key.notBeforeEpochSeconds > 0L &&
                key.notBeforeEpochSeconds < key.notAfterEpochSeconds) {
                "Klucz ma nieprawidłowy okres obowiązywania."
            }
            require(!key.isRoot || key.parentKeyId == null) {
                "Klucz root nie może mieć delegującego rodzica."
            }
            require(key.parentKeyId != key.keyId) { "Klucz nie może być własnym rodzicem." }
            key.parentKeyId?.let { parentId ->
                require(keys.containsKey(parentId)) { "Brak rodzica w grafie delegacji kluczy." }
            }
        }

        // Reject cycles before ancestry checks or cascading revocation.
        keys.values.forEach { key ->
            val visited = HashSet<String>()
            var current: AiReleaseKeyLifecycleKeyState? = key
            while (current?.parentKeyId != null) {
                require(visited.add(current.keyId)) { "Wykryto cykl w grafie delegacji kluczy." }
                current = keys[current.parentKeyId]
            }
        }
    }

    internal fun afterTransition(
        sequence: Long,
        digest: String,
        updatedKeys: Map<String, AiReleaseKeyLifecycleKeyState>
    ): AiReleaseKeyLifecycleState = AiReleaseKeyLifecycleState(
        rootEpoch = rootEpoch,
        repositoryId = repositoryId,
        productId = productId,
        trustBundleVersion = trustBundleVersion,
        trustBundleSha256 = trustBundleSha256,
        transitionSequence = sequence,
        transitionSha256 = digest,
        revocationSequence = revocationSequence,
        revocationSha256 = revocationSha256,
        keyEntries = updatedKeys
    )

    internal fun afterRevocation(
        sequence: Long,
        digest: String,
        updatedKeys: Map<String, AiReleaseKeyLifecycleKeyState>
    ): AiReleaseKeyLifecycleState = AiReleaseKeyLifecycleState(
        rootEpoch = rootEpoch,
        repositoryId = repositoryId,
        productId = productId,
        trustBundleVersion = trustBundleVersion,
        trustBundleSha256 = trustBundleSha256,
        transitionSequence = transitionSequence,
        transitionSha256 = transitionSha256,
        revocationSequence = sequence,
        revocationSha256 = digest,
        keyEntries = updatedKeys
    )

    companion object {
        private val PRODUCT_ID_PATTERN = Regex("^[a-z0-9][a-z0-9._-]{0,63}$")
        private val KEY_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")
        private val SHA256_PATTERN = Regex("^[0-9a-f]{64}$")
        private const val RSA_SHA256_ALGORITHM = "SHA256withRSA"
    }
}

enum class AiReleaseKeyLifecycleDisposition {
    APPLIED,
    IDEMPOTENT_REPLAY
}

data class AiReleaseKeyLifecycleValidationResult(
    val state: AiReleaseKeyLifecycleState,
    val disposition: AiReleaseKeyLifecycleDisposition
)

/**
 * Validates continuity and applies one already-authorized lifecycle record to
 * an immutable in-memory state value.
 *
 * The input wrappers can only be produced by ModelManifestTrustStore in normal
 * application code. This validator additionally checks that the wrapper was
 * authorized against the exact trust-bundle snapshot bound to the state.
 *
 * No clock, filesystem, network or platform keystore is accessed here. The
 * validator checks issuer/subject validity intervals against each other and
 * checks issuedAt against the issuer interval, but does not establish current
 * time or freshness. It is not a substitute for trusted time or a durable
 * monotonic anchor.
 */
object AiReleaseKeyLifecycleStateValidator {
    private const val RSA_SHA256_ALGORITHM = "SHA256withRSA"
    private val SHA256_PATTERN = Regex("^[0-9a-f]{64}$")

    /**
     * Accepts exactly the next transition in the current root epoch and chain.
     * A byte-identical replay of the latest transition is idempotent. Older
     * records, same-sequence alternatives, gaps and broken predecessor links
     * are rejected.
     */
    fun applyTransition(
        state: AiReleaseKeyLifecycleState,
        authorized: AuthorizedAiReleaseKeyTransitionSignature
    ): AiReleaseKeyLifecycleValidationResult {
        val record = authorized.record
        requireAuthorizedBundle(state, authorized.trustBundleVersion, authorized.trustBundleSha256)
        requireScope(state, record.rootEpoch, record.repositoryId, record.productId, "przejścia")

        if (isIdempotentReplay(
                incomingSequence = record.sequence,
                incomingDigest = record.payloadSha256,
                currentSequence = state.transitionSequence,
                currentDigest = state.transitionSha256,
                previousDigest = record.previousTransitionSha256,
                chainName = "przejść"
            )) {
            return AiReleaseKeyLifecycleValidationResult(
                state,
                AiReleaseKeyLifecycleDisposition.IDEMPOTENT_REPLAY
            )
        }

        val issuer = requireIssuer(
            state,
            record.issuerKeyId,
            record.issuerPublicKeySha256,
            ModelSigningKeyUsage.TRANSITION,
            record.issuedAtEpochSeconds
        )
        val delegatedUsages = record.usages.map { value ->
            ModelSigningKeyUsage.fromWireValue(value)
                ?: fail("Rekord przejścia zawiera nieznane zastosowanie klucza.")
        }.toSet()
        if (!issuer.usages.containsAll(delegatedUsages)) {
            fail("Delegacja rozszerza zastosowania poza uprawnienia wystawcy.")
        }
        if (record.subjectAlgorithm != RSA_SHA256_ALGORITHM) {
            fail("Algorytm następcy nie jest jeszcze obsługiwany przez weryfikator aplikacji.")
        }
        if (record.notBeforeEpochSeconds < issuer.notBeforeEpochSeconds ||
            record.notAfterEpochSeconds > issuer.notAfterEpochSeconds ||
            (record.overlapUntilEpochSeconds != 0L &&
                record.overlapUntilEpochSeconds > issuer.notAfterEpochSeconds)
        ) {
            fail("Delegacja następcy wykracza poza okres obowiązywania wystawcy.")
        }
        if (state.keys.containsKey(record.subjectKeyId) ||
            state.keys.values.any { it.publicKeySha256 == record.subjectPublicKeySha256 }
        ) {
            fail("Identyfikator lub odcisk następcy był już użyty; tożsamości kluczy są niezmienne.")
        }

        val updatedKeys = LinkedHashMap(state.keys)
        updatedKeys[record.subjectKeyId] = AiReleaseKeyLifecycleKeyState(
            keyId = record.subjectKeyId,
            publicKeySha256 = record.subjectPublicKeySha256,
            algorithm = record.subjectAlgorithm,
            usages = delegatedUsages,
            notBeforeEpochSeconds = record.notBeforeEpochSeconds,
            notAfterEpochSeconds = record.notAfterEpochSeconds,
            parentKeyId = issuer.keyId,
            isRoot = false,
            revoked = false
        )
        return AiReleaseKeyLifecycleValidationResult(
            state.afterTransition(record.sequence, record.payloadSha256, updatedKeys),
            AiReleaseKeyLifecycleDisposition.APPLIED
        )
    }

    /**
     * Accepts exactly the next revocation record. Revoking a delegated key also
     * revokes every descendant in the current delegation graph, preventing a
     * child key from remaining usable after its parent is withdrawn.
     *
     * Root-key recovery is intentionally outside this v1 operation.
     */
    fun applyRevocation(
        state: AiReleaseKeyLifecycleState,
        authorized: AuthorizedAiReleaseKeyRevocationSignature
    ): AiReleaseKeyLifecycleValidationResult {
        val record = authorized.record
        requireAuthorizedBundle(state, authorized.trustBundleVersion, authorized.trustBundleSha256)
        requireScope(state, record.rootEpoch, record.repositoryId, record.productId, "unieważnienia")

        if (isIdempotentReplay(
                incomingSequence = record.sequence,
                incomingDigest = record.payloadSha256,
                currentSequence = state.revocationSequence,
                currentDigest = state.revocationSha256,
                previousDigest = record.previousRevocationSha256,
                chainName = "unieważnień"
            )) {
            return AiReleaseKeyLifecycleValidationResult(
                state,
                AiReleaseKeyLifecycleDisposition.IDEMPOTENT_REPLAY
            )
        }

        val issuer = requireIssuer(
            state,
            record.issuerKeyId,
            record.issuerPublicKeySha256,
            ModelSigningKeyUsage.REVOCATION,
            record.issuedAtEpochSeconds
        )
        val target = state.keys[record.revokedKeyId]
            ?: fail("Unieważnienie wskazuje nieznany keyId.")
        if (target.publicKeySha256 != record.revokedKeyPublicKeySha256) {
            fail("Odcisk unieważnianego klucza nie odpowiada znanej tożsamości.")
        }
        if (target.isRoot) {
            fail("Unieważnienie klucza root wymaga odrębnej procedury odzyskiwania root.")
        }
        if (target.revoked) {
            fail("Klucz został już unieważniony przez wcześniejszy rekord.")
        }

        val revokedIds = descendantsIncluding(state, target.keyId)
        if (issuer.keyId in revokedIds) {
            fail("Wystawca nie może unieważnić własnego klucza ani jednego ze swoich przodków.")
        }
        val updatedKeys = state.keys.mapValues { (keyId, key) ->
            if (keyId in revokedIds) key.copy(revoked = true) else key
        }
        return AiReleaseKeyLifecycleValidationResult(
            state.afterRevocation(record.sequence, record.payloadSha256, updatedKeys),
            AiReleaseKeyLifecycleDisposition.APPLIED
        )
    }

    private fun requireIssuer(
        state: AiReleaseKeyLifecycleState,
        keyId: String,
        fingerprint: String,
        usage: ModelSigningKeyUsage,
        issuedAt: Long
    ): AiReleaseKeyLifecycleKeyState {
        val issuer = state.keys[keyId] ?: fail("Wystawca nie występuje w zaakceptowanym grafie kluczy.")
        if (issuer.publicKeySha256 != fingerprint) {
            fail("Odcisk wystawcy nie odpowiada zaakceptowanej tożsamości klucza.")
        }
        if (issuer.algorithm != RSA_SHA256_ALGORITHM) {
            fail("Algorytm wystawcy nie jest obsługiwany przez bieżący weryfikator.")
        }
        if (usage !in issuer.usages) {
            fail("Wystawca nie ma wymaganego uprawnienia: " + usage.wireValue + ".")
        }
        if (issuer.revoked || !hasActiveAncestry(state, issuer)) {
            fail("Wystawca lub jeden z jego kluczy nadrzędnych jest unieważniony.")
        }
        if (issuedAt !in issuer.notBeforeEpochSeconds..issuer.notAfterEpochSeconds) {
            fail("Czas wystawienia rekordu leży poza okresem obowiązywania wystawcy.")
        }
        return issuer
    }

    private fun hasActiveAncestry(
        state: AiReleaseKeyLifecycleState,
        key: AiReleaseKeyLifecycleKeyState
    ): Boolean {
        var current = key
        val visited = HashSet<String>()
        while (true) {
            if (current.revoked || !visited.add(current.keyId)) return false
            val parentId = current.parentKeyId ?: return true
            current = state.keys[parentId] ?: return false
        }
    }

    private fun descendantsIncluding(
        state: AiReleaseKeyLifecycleState,
        ancestorKeyId: String
    ): Set<String> {
        val result = linkedSetOf(ancestorKeyId)
        var changed: Boolean
        do {
            changed = false
            state.keys.values.forEach { key ->
                val parentId = key.parentKeyId
                if (parentId != null && parentId in result && result.add(key.keyId)) {
                    changed = true
                }
            }
        } while (changed)
        return result
    }

    private fun isIdempotentReplay(
        incomingSequence: Long,
        incomingDigest: String,
        currentSequence: Long,
        currentDigest: String?,
        previousDigest: String?,
        chainName: String
    ): Boolean {
        if (incomingSequence < currentSequence) {
            fail("Odrzucono rollback sekwencji " + chainName + ".")
        }
        if (incomingSequence == currentSequence) {
            if (incomingDigest == currentDigest) return true
            fail("Wykryto equivocation: różne rekordy mają tę samą sekwencję " + chainName + ".")
        }
        if (currentSequence == Long.MAX_VALUE || incomingSequence != currentSequence + 1L) {
            fail("Brakujący rekord w łańcuchu " + chainName + "; wymagane jest dokładnie następne ogniwo.")
        }
        if (previousDigest != currentDigest) {
            fail("Skrót poprzedniego rekordu nie odpowiada aktualnemu łańcuchowi " + chainName + ".")
        }
        return false
    }

    private fun requireAuthorizedBundle(
        state: AiReleaseKeyLifecycleState,
        version: Long,
        digest: String
    ) {
        if (version != state.trustBundleVersion ||
            !SHA256_PATTERN.matches(digest) ||
            digest != state.trustBundleSha256
        ) {
            fail("Podpis rekordu został autoryzowany względem innego pakietu zaufania.")
        }
    }

    private fun requireScope(
        state: AiReleaseKeyLifecycleState,
        rootEpoch: Long,
        repositoryId: Long,
        productId: String,
        recordName: String
    ) {
        if (rootEpoch != state.rootEpoch) {
            fail("Zmiana epoki root wymaga odrębnej procedury odzyskiwania.")
        }
        if (repositoryId != state.repositoryId || productId != state.productId) {
            fail("Rekord " + recordName + " ma zakres innego repozytorium lub produktu.")
        }
    }

    private fun fail(message: String): Nothing =
        throw ModelManifestException(message)
}
