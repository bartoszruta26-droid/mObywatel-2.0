// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Collections

enum class ModelSigningKeyStatus { ACTIVE, REVOKED }

/**
 * Explicit capabilities carried by root-signed trust-bundle schema version 2.
 * These are authorization labels, not proof that a lifecycle protocol is wired.
 */
enum class ModelSigningKeyUsage(val wireValue: String) {
    CHECKPOINT("checkpoint"),
    MANIFEST("manifest"),
    REVOCATION("revocation"),
    TRANSITION("transition");

    companion object {
        fun fromWireValue(value: String): ModelSigningKeyUsage? =
            values().firstOrNull { it.wireValue == value }
    }
}

/**
 * A monotonic checkpoint binds the key-bundle version to the digest of its exact
 * signed bytes. Version-only anchors permit same-version equivocation.
 */
data class ModelTrustCheckpoint(val version: Long, val bundleSha256: String?) {
    init {
        require(version >= 0L) { "Wersja kotwicy nie może być ujemna." }
        if (version == 0L) {
            require(bundleSha256 == null) { "Pusta kotwica nie może zawierać skrótu pakietu." }
        } else {
            require(bundleSha256 != null && Regex("^[0-9a-f]{64}$").matches(bundleSha256)) {
                "Kotwica musi wiązać wersję z kanonicznym SHA-256 pakietu."
            }
        }
    }
}

/**
 * Production implementations MUST atomically persist both version and digest
 * outside the app-data rollback domain (hardware-backed or an authenticated
 * remote checkpoint). A file-only implementation does not satisfy this contract.
 * advanceTo must reject lower versions and same-version checkpoints with a
 * different digest. There is deliberately no insecure file-backed default.
 */
interface ModelTrustVersionAnchor {
    fun readCheckpoint(): ModelTrustCheckpoint
    fun advanceTo(checkpoint: ModelTrustCheckpoint)
}

data class ModelSigningKey(
    val keyId: String,
    val publicKey: PublicKey,
    val status: ModelSigningKeyStatus,
    val usages: Set<ModelSigningKeyUsage>
)

/**
 * A transition signature accepted by the current trust bundle for the TRANSITION
 * capability. This does not establish chain continuity, scope, epoch/sequence
 * freshness, or acceptance of the transition into persistent state.
 */
class AuthorizedAiReleaseKeyTransitionSignature internal constructor(
    record: ParsedAiReleaseKeyTransitionRecord,
    val trustBundleVersion: Long,
    val trustBundleSha256: String
) {
    // Authorization covers this exact snapshot. A generated data-class copy()
    // or a mutable list alias must not let callers replace signed fields.
    val record: ParsedAiReleaseKeyTransitionRecord = record.copy(
        usages = Collections.unmodifiableList(ArrayList(record.usages))
    )
}

/**
 * A revocation signature accepted by the current trust bundle for the REVOCATION
 * capability. This does not establish chain continuity, target-state mutation,
 * scope, or freshness.
 */
class AuthorizedAiReleaseKeyRevocationSignature internal constructor(
    val record: ParsedAiReleaseKeyRevocationRecord,
    val trustBundleVersion: Long,
    val trustBundleSha256: String
)

/** Cryptographic provenance captured from one verified manifest and trust checkpoint. */
data class ModelManifestProvenance internal constructor(
    val manifestSha256: String,
    val signingKeyId: String,
    val trustBundleVersion: Long,
    val trustBundleSha256: String,
    val manifestRevision: Long? = null
) {
    init {
        require(Regex("^[0-9a-f]{64}$").matches(manifestSha256))
        require(signingKeyId.isNotBlank() && signingKeyId.length <= 64)
        require(trustBundleVersion > 0L)
        require(Regex("^[0-9a-f]{64}$").matches(trustBundleSha256))
        require(manifestRevision == null || manifestRevision > 0L)
    }
}

/** Result type is created only by ModelManifestTrustStore after signature verification. */
data class VerifiedModelManifest internal constructor(
    val manifest: AiModelManifest,
    val provenance: ModelManifestProvenance
)

/**
 * A trust bundle is accepted only when its exact UTF-8 bytes are signed by the
 * application-pinned root key. The root key is deliberately injected: this
 * module does not invent or ship a production trust anchor.
 */
class ModelManifestTrustStore(
    private val stateFile: File,
    private val pinnedRootKey: PublicKey,
    private val checkpointAnchor: ModelTrustVersionAnchor
) {
    private data class StoredTrustBundle(
        val bundle: JSONObject,
        val version: Long,
        val bundleSha256: String
    )
    private val lock = Any()
    private val rootSignatureBytes = (pinnedRootKey as? RSAPublicKey)?.let { root ->
        val bits = root.modulus.bitLength()
        require(bits in MIN_RSA_BITS..MAX_RSA_BITS) {
            "Zakotwiczony klucz główny RSA musi mieć od 2048 do 8192 bitów."
        }
        (bits + 7) / 8
    } ?: throw IllegalArgumentException("Klucz główny magazynu zaufania musi być kluczem RSA.")
    private val maxRootSignatureBase64Chars = ((rootSignatureBytes + 2) / 3) * 4

    fun currentVersion(): Long = synchronized(lock) { readTrustedState()?.version ?: 0L }

    /**
     * Compatibility accessor intentionally grants manifest verification only.
     * Call trustedKeyForUsage when a caller needs another explicit capability.
     */
    fun trustedKey(keyId: String): PublicKey? =
        trustedKeyForUsage(keyId, ModelSigningKeyUsage.MANIFEST)?.publicKey

    /**
     * Returns an active root-authenticated key only when the signed bundle grants
     * the requested usage. Legacy schema-v1 entries are manifest-only.
     */
    fun trustedKeyForUsage(keyId: String, usage: ModelSigningKeyUsage): ModelSigningKey? =
        synchronized(lock) {
            val stored = readTrustedState() ?: return@synchronized null
            trustedKeyForUsage(stored, keyId, usage)
        }

    private fun trustedKeyForUsage(
        stored: StoredTrustBundle,
        keyId: String,
        usage: ModelSigningKeyUsage
    ): ModelSigningKey? {
        val keys = stored.bundle.getJSONArray("keys")
        for (index in 0 until keys.length()) {
            val item = keys.getJSONObject(index)
            if (item.getString("keyId") == keyId) {
                val status = runCatching {
                    ModelSigningKeyStatus.valueOf(item.getString("status"))
                }.getOrElse {
                    throw ModelManifestException("Nieznany status klucza podpisującego.", it)
                }
                if (status != ModelSigningKeyStatus.ACTIVE) return null
                val usages = keyUsagesForEntry(stored.bundle, item)
                if (usage !in usages) return null
                return ModelSigningKey(
                    keyId = keyId,
                    publicKey = decodeRsaKey(item.getString("publicKeyX509")),
                    status = status,
                    usages = usages
                )
            }
        }
        return null
    }

    /**
     * Parse and verify one canonical transition payload using an ACTIVE issuer
     * authorized for TRANSITION by the same root-signed bundle snapshot. Parsing,
     * key lookup, authorization and signature verification run under the keyring
     * lock, so revocation cannot race the verification operation.
     *
     * The returned wrapper proves signature and usage authorization only. A
     * separate lifecycle state machine must validate epoch, sequence, predecessor
     * digest, repository/product scope, time policy and target-key continuity.
     */
    fun verifyAuthorizedTransition(
        payloadBytes: ByteArray,
        signatureBase64: String
    ): AuthorizedAiReleaseKeyTransitionSignature = synchronized(lock) {
        val exactPayload = payloadBytes.copyOf()
        val record = AiReleaseKeyLifecycleRecordParser.parseTransition(exactPayload)
        val state = readTrustedState()
            ?: throw ModelManifestException("Brak zaufanego pakietu kluczy dla rekordu przejścia.")
        val issuer = trustedKeyForUsage(state, record.issuerKeyId, ModelSigningKeyUsage.TRANSITION)
            ?: throw ModelManifestException(
                "Wystawca rekordu przejścia nie istnieje, jest unieważniony albo nie ma uprawnienia transition."
            )
        val delegatedUsages = record.usages.mapNotNull { ModelSigningKeyUsage.fromWireValue(it) }.toSet()
        if (delegatedUsages.size != record.usages.size || !issuer.usages.containsAll(delegatedUsages)) {
            throw ModelManifestException(
                "Rekord przejścia nie może delegować zastosowań spoza uprawnień wystawcy."
            )
        }
        AiReleaseKeyLifecycleSignatureVerifier.verifyTransitionSignature(
            exactPayload,
            signatureBase64,
            issuer.publicKey
        )
        AuthorizedAiReleaseKeyTransitionSignature(record, state.version, state.bundleSha256)
    }

    /**
     * Parse and verify one canonical revocation payload using an ACTIVE issuer
     * authorized for REVOCATION by the same root-signed bundle snapshot.
     * This verifies authorization and signature only; it does not apply the
     * revocation or validate the revocation sequence/checkpoint.
     */
    fun verifyAuthorizedRevocation(
        payloadBytes: ByteArray,
        signatureBase64: String
    ): AuthorizedAiReleaseKeyRevocationSignature = synchronized(lock) {
        val exactPayload = payloadBytes.copyOf()
        val record = AiReleaseKeyLifecycleRecordParser.parseRevocation(exactPayload)
        val state = readTrustedState()
            ?: throw ModelManifestException("Brak zaufanego pakietu kluczy dla rekordu unieważnienia.")
        val issuer = trustedKeyForUsage(state, record.issuerKeyId, ModelSigningKeyUsage.REVOCATION)
            ?: throw ModelManifestException(
                "Wystawca rekordu unieważnienia nie istnieje, jest unieważniony albo nie ma uprawnienia revocation."
            )
        AiReleaseKeyLifecycleSignatureVerifier.verifyRevocationSignature(
            exactPayload,
            signatureBase64,
            issuer.publicKey
        )
        AuthorizedAiReleaseKeyRevocationSignature(record, state.version, state.bundleSha256)
    }

    /**
     * Runs a short local transition-state commit while trust-bundle installation
     * and revocation are excluded by the same lock. The callback must not perform
     * network I/O or long-running work.
     */
    internal fun <T> withAuthorizedTransition(
        payloadBytes: ByteArray,
        signatureBase64: String,
        action: (AuthorizedAiReleaseKeyTransitionSignature) -> T
    ): T = synchronized(lock) {
        action(verifyAuthorizedTransition(payloadBytes, signatureBase64))
    }

    /** Runs a short local revocation-state commit under the trust-store lock. */
    internal fun <T> withAuthorizedRevocation(
        payloadBytes: ByteArray,
        signatureBase64: String,
        action: (AuthorizedAiReleaseKeyRevocationSignature) -> T
    ): T = synchronized(lock) {
        action(verifyAuthorizedRevocation(payloadBytes, signatureBase64))
    }

    /**
     * Rejects replay/rollback and binds the signed bundle to an independent
     * monotonic checkpoint before replacing the app-private copy. If the process
     * stops after advancing the anchor but before the file commit, only the exact
     * anchored bundle can be reinstalled to recover.
     */
    fun installSignedBundle(bundleBytes: ByteArray, signatureBase64: String): Long = synchronized(lock) {
        require(bundleBytes.isNotEmpty() && bundleBytes.size <= MAX_BUNDLE_BYTES) {
            "Pakiet kluczy jest pusty albo przekracza limit."
        }
        val parsed = verifyRootSignedBundle(bundleBytes, signatureBase64)
        validateBundle(parsed)

        val version = requiredInteger(parsed, "version")
        val candidate = ModelTrustCheckpoint(version, sha256(bundleBytes))
        val anchor = checkpointAnchor.readCheckpoint()
        val exactAnchoredCandidate = version == anchor.version &&
            candidate.bundleSha256 == anchor.bundleSha256
        val stored = try {
            readState()
        } catch (failure: IllegalStateException) {
            // A crash during a non-atomic filesystem fallback may leave an unreadable
            // app-private envelope. Recovery is safe only when the candidate exactly
            // matches the already committed external checkpoint.
            if (!exactAnchoredCandidate) throw failure
            null
        }

        if (stored != null && stored.version > anchor.version) {
            throw ModelManifestException("Zapisany pakiet wyprzedza kotwicę monotoniczną; stan odrzucono.")
        }

        val storedMatchesAnchor = when {
            stored == null -> anchor.version == 0L && anchor.bundleSha256 == null
            else -> stored.version == anchor.version && stored.bundleSha256 == anchor.bundleSha256
        }

        if (storedMatchesAnchor) {
            if (version <= anchor.version) {
                throw ModelManifestException("Odrzucono cofnięcie lub ponowne użycie wersji pakietu kluczy.")
            }
            stored?.let { validateKeyLifecycle(it.bundle, parsed) }
            try {
                checkpointAnchor.advanceTo(candidate)
            } catch (failure: Exception) {
                throw ModelManifestException("Nie udało się bezpiecznie przesunąć kotwicy monotonicznej.", failure)
            }
            persist(bundleBytes, signatureBase64)
            return@synchronized version
        }

        val exactAnchoredRecovery = version == anchor.version &&
            candidate.bundleSha256 == anchor.bundleSha256 &&
            (stored == null || stored.version < anchor.version ||
                (stored.version == anchor.version && stored.bundleSha256 != anchor.bundleSha256))
        if (exactAnchoredRecovery) {
            persist(bundleBytes, signatureBase64)
            return@synchronized version
        }

        throw ModelManifestException(
            "Pakiet kluczy nie odpowiada zabezpieczonej kotwicy; wymagane jest odzyskanie dokładnego podpisanego pakietu."
        )
    }

    /** Verify against the same immutable, root-authenticated trust snapshot used for provenance. */
    fun verifyManifest(manifestBytes: ByteArray, signatureBase64: String, keyId: String): AiModelManifest =
        verifyManifestWithProvenance(manifestBytes, signatureBase64, keyId).manifest

    internal fun verifyManifestWithProvenance(
        manifestBytes: ByteArray, signatureBase64: String, keyId: String
    ): VerifiedModelManifest = synchronized(lock) {
        require(manifestBytes.isNotEmpty() && manifestBytes.size <= AiModelManifestParser.MAX_MANIFEST_BYTES) {
            "Manifest jest pusty albo przekracza limit."
        }
        val bytes = manifestBytes.copyOf()
        val state = readTrustedState()
            ?: throw ModelManifestException("Magazyn nie zawiera zaufanego pakietu kluczy.")
        val key = trustedKeyForUsage(state, keyId, ModelSigningKeyUsage.MANIFEST)?.publicKey
            ?: throw ModelManifestException("Klucz podpisujący nie istnieje, został unieważniony albo nie ma uprawnienia manifest.")
        val manifest = SignedModelManifestVerifier.verify(
            bytes, signatureBase64, Base64.getEncoder().encodeToString(key.encoded)
        )
        VerifiedModelManifest(manifest, ModelManifestProvenance(
            manifestSha256 = sha256(bytes),
            signingKeyId = keyId,
            trustBundleVersion = state.version,
            trustBundleSha256 = state.bundleSha256,
            manifestRevision = manifest.revision
        ))
    }

    /** Short local commit under the same trust-store lock. Never perform network I/O here. */
    internal fun <T> withVerifiedManifest(
        manifestBytes: ByteArray, signatureBase64: String, keyId: String,
        action: (VerifiedModelManifest) -> T
    ): T = synchronized(lock) {
        action(verifyManifestWithProvenance(manifestBytes, signatureBase64, keyId))
    }

    /**
     * Key IDs are immutable identities. A key must remain present in subsequent
     * bundles, and REVOKED is terminal; the entry is retained as a signed tombstone.
     * Rotation therefore uses a new key ID instead of re-binding or reactivating
     * an old identity.
     */
    private fun validateKeyLifecycle(previous: JSONObject, candidate: JSONObject) {
        val previousKeys = previous.getJSONArray("keys")
        val candidateKeys = candidate.getJSONArray("keys")
        val candidateById = HashMap<String, JSONObject>()
        for (index in 0 until candidateKeys.length()) {
            val entry = candidateKeys.getJSONObject(index)
            candidateById[entry.getString("keyId")] = entry
        }

        for (index in 0 until previousKeys.length()) {
            val oldEntry = previousKeys.getJSONObject(index)
            val keyId = oldEntry.getString("keyId")
            val newEntry = candidateById[keyId]
                ?: throw ModelManifestException(
                    "Wpis klucza $keyId musi pozostać w pakiecie jako jawny wpis zaufania lub tombstone."
                )
            val oldKey = decodeRsaKey(oldEntry.getString("publicKeyX509"))
            val newKey = decodeRsaKey(newEntry.getString("publicKeyX509"))
            if (!oldKey.encoded.contentEquals(newKey.encoded)) {
                throw ModelManifestException(
                    "Identyfikator klucza $keyId nie może zostać przypisany do innego klucza publicznego."
                )
            }
            if (oldEntry.getString("status") == ModelSigningKeyStatus.REVOKED.name &&
                newEntry.getString("status") != ModelSigningKeyStatus.REVOKED.name
            ) {
                throw ModelManifestException(
                    "Unieważniony klucz $keyId nie może zostać ponownie aktywowany."
                )
            }
            val previousUsages = keyUsagesForEntry(previous, oldEntry)
            val candidateUsages = keyUsagesForEntry(candidate, newEntry)
            if (!previousUsages.containsAll(candidateUsages)) {
                throw ModelManifestException(
                    "Zastosowania istniejącego klucza $keyId nie mogą być rozszerzane; użyj nowego keyId."
                )
            }
        }
    }

    /**
     * Schema v1 predates usage metadata and is deliberately interpreted as
     * manifest-only. Schema v2 requires an explicit, non-empty, unique,
     * ASCII-sorted usage array for every key.
     */
    private fun keyUsagesForEntry(
        bundle: JSONObject,
        item: JSONObject
    ): Set<ModelSigningKeyUsage> {
        return when (bundle.optInt("schemaVersion", -1)) {
            SCHEMA_VERSION -> {
                if (item.has("usages")) {
                    throw ModelManifestException(
                        "Pakiet v1 nie może zawierać niewersjonowanego pola usages."
                    )
                }
                setOf(ModelSigningKeyUsage.MANIFEST)
            }
            SCHEMA_VERSION_WITH_USAGE -> {
                val values = item.optJSONArray("usages")
                    ?: throw ModelManifestException("Brak jawnej listy zastosowań klucza.")
                if (values.length() !in 1..ModelSigningKeyUsage.values().size) {
                    throw ModelManifestException("Nieprawidłowa liczba zastosowań klucza.")
                }
                val result = linkedSetOf<ModelSigningKeyUsage>()
                var previousWireValue: String? = null
                for (index in 0 until values.length()) {
                    val wireValue = values.opt(index) as? String
                        ?: throw ModelManifestException("Zastosowanie klucza musi być tekstem.")
                    if (previousWireValue != null && previousWireValue >= wireValue) {
                        throw ModelManifestException(
                            "Zastosowania klucza muszą być unikalne i uporządkowane rosnąco."
                        )
                    }
                    val usage = ModelSigningKeyUsage.fromWireValue(wireValue)
                        ?: throw ModelManifestException("Nieznane zastosowanie klucza.")
                    result.add(usage)
                    previousWireValue = wireValue
                }
                result
            }
            else -> throw ModelManifestException("Nieobsługiwana wersja zastosowań klucza.")
        }
    }

    private fun hasExactKeys(value: JSONObject, expected: Set<String>): Boolean {
        if (value.length() != expected.size) return false
        val actual = HashSet<String>()
        val iterator = value.keys()
        while (iterator.hasNext()) actual.add(iterator.next())
        return actual == expected
    }

    private fun verifyRootSignedBundle(bundleBytes: ByteArray, signatureBase64: String): JSONObject {
        if (signatureBase64.length > maxRootSignatureBase64Chars) {
            throw ModelManifestException("Podpis pakietu kluczy przekracza limit dla zakotwiczonego klucza RSA.")
        }
        val signatureBytes = decodeBase64(signatureBase64, "podpis pakietu kluczy")
        if (signatureBytes.size != rootSignatureBytes) {
            throw ModelManifestException("Nieprawidłowa długość podpisu pakietu kluczy.")
        }
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(pinnedRootKey)
        verifier.update(bundleBytes)
        if (!verifier.verify(signatureBytes)) {
            throw ModelManifestException("Podpis pakietu kluczy nie jest prawidłowy.")
        }
        return StrictJsonObjectDecoder.decodeObject(
            bundleBytes,
            MAX_BUNDLE_BYTES,
            "pakiet kluczy"
        )
    }

    private fun readTrustedState(): StoredTrustBundle? {
        val stored = readState()
        val anchor = checkpointAnchor.readCheckpoint()
        if (stored == null) {
            if (anchor.version == 0L && anchor.bundleSha256 == null) return null
            throw IllegalStateException("Brak zapisanego pakietu odpowiadającego kotwicy monotonicznej.")
        }
        if (stored.version != anchor.version || stored.bundleSha256 != anchor.bundleSha256) {
            throw IllegalStateException("Wykryto rollback albo rozbieżność pakietu względem kotwicy monotonicznej.")
        }
        return stored
    }

    private fun readState(): StoredTrustBundle? {
        if (!stateFile.isFile) return null
        return try {
            // Odczyt jest ograniczony strumieniowo, aby uszkodzony lub podmieniony
            // plik nie wymusił nieograniczonej alokacji pamięci przez readText().
            val envelopeBytes = FileInputStream(stateFile).use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var totalBytes = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    totalBytes += count
                    if (totalBytes > MAX_PERSISTED_ENVELOPE_BYTES) {
                        throw ModelManifestException("Zapisany pakiet zaufania przekracza limit rozmiaru.")
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            val envelope = StrictJsonObjectDecoder.decodeObject(
                envelopeBytes,
                MAX_PERSISTED_ENVELOPE_BYTES,
                "koperta magazynu zaufania"
            )
            val bytes = decodeBase64(envelope.getString("bundleBase64"), "zapisany pakiet kluczy")
            val signature = envelope.getString("signatureBase64")
            val parsed = verifyRootSignedBundle(bytes, signature).also(::validateBundle)
            StoredTrustBundle(parsed, parsed.getLong("version"), sha256(bytes))
        } catch (failure: Exception) {
            throw IllegalStateException("Stan zaufanych kluczy jest uszkodzony albo ma nieprawidłowy podpis.", failure)
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { byte -> "%02x".format(byte) }

    private fun requiredInteger(value: JSONObject, field: String): Long {
        val raw = try {
            value.get(field)
        } catch (failure: Exception) {
            throw ModelManifestException("Brak wymaganego pola liczbowego: $field.", failure)
        }
        val number = raw as? Number
            ?: throw ModelManifestException("Pole $field musi być liczbą całkowitą JSON.")
        val encoded = number.toString()
        if (!CANONICAL_INTEGER.matches(encoded)) {
            throw ModelManifestException("Pole $field musi mieć kanoniczny zapis całkowity.")
        }
        return encoded.toLongOrNull()
            ?: throw ModelManifestException("Pole $field przekracza zakres Long.")
    }

    private fun validateBundle(parsed: JSONObject) {
        val schemaVersionValue = requiredInteger(parsed, "schemaVersion")
        if (schemaVersionValue !in SCHEMA_VERSION.toLong()..SCHEMA_VERSION_WITH_USAGE.toLong()) {
            throw ModelManifestException("Nieobsługiwana wersja pakietu kluczy.")
        }
        val schemaVersion = schemaVersionValue.toInt()
        if (schemaVersion == SCHEMA_VERSION_WITH_USAGE &&
            !hasExactKeys(parsed, setOf("schemaVersion", "version", "keys"))
        ) {
            throw ModelManifestException("Pakiet v2 zawiera brakujące albo nieznane pola główne.")
        }
        if (requiredInteger(parsed, "version") <= 0L) {
            throw ModelManifestException("Wersja pakietu kluczy musi być dodatnią liczbą całkowitą.")
        }
        val entries = parsed.optJSONArray("keys")
            ?: throw ModelManifestException("Brak listy kluczy w pakiecie.")
        if (entries.length() !in 1..MAX_KEYS) {
            throw ModelManifestException("Nieprawidłowa liczba kluczy.")
        }

        val identities = HashSet<String>()
        val fingerprints = HashSet<String>()
        for (index in 0 until entries.length()) {
            val item = entries.optJSONObject(index)
                ?: throw ModelManifestException("Nieprawidłowy wpis klucza podpisującego.")
            if (schemaVersion == SCHEMA_VERSION_WITH_USAGE &&
                !hasExactKeys(item, setOf("keyId", "publicKeyX509", "status", "usages"))
            ) {
                throw ModelManifestException("Wpis klucza v2 zawiera brakujące albo nieznane pola.")
            }
            val id = item.optString("keyId", "")
            if (!KEY_ID_PATTERN.matches(id) || !identities.add(id)) {
                throw ModelManifestException("Nieprawidłowy lub powtórzony identyfikator klucza.")
            }
            val key = decodeRsaKey(item.optString("publicKeyX509", ""))
            val fingerprint = java.security.MessageDigest.getInstance("SHA-256")
                .digest(key.encoded)
                .joinToString("") { byte -> "%02x".format(byte) }
            if (!fingerprints.add(fingerprint)) {
                throw ModelManifestException("Ten sam klucz publiczny występuje pod różnymi identyfikatorami.")
            }
            runCatching {
                ModelSigningKeyStatus.valueOf(item.optString("status", ""))
            }.getOrElse {
                throw ModelManifestException("Nieznany status klucza podpisującego.")
            }
            keyUsagesForEntry(parsed, item)
        }
    }

    private fun persist(bundleBytes: ByteArray, signatureBase64: String) {
        val parent = stateFile.absoluteFile.parentFile
            ?: throw IllegalStateException("Brak katalogu magazynu zaufania.")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IllegalStateException("Nie można utworzyć katalogu magazynu zaufania.")
        }
        val temporary = File(parent, ".${stateFile.name}.${System.nanoTime()}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                val envelopeBytes = JSONObject()
                    .put("bundleBase64", Base64.getEncoder().encodeToString(bundleBytes))
                    .put("signatureBase64", signatureBase64)
                    .toString()
                    .toByteArray(Charsets.UTF_8)
                require(envelopeBytes.size <= MAX_PERSISTED_ENVELOPE_BYTES) {
                    "Zapisany pakiet zaufania przekracza limit rozmiaru."
                }
                output.write(envelopeBytes)
                output.fd.sync()
            }
            try {
                java.nio.file.Files.move(temporary.toPath(), stateFile.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(temporary.toPath(), stateFile.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun decodeRsaKey(encoded: String): PublicKey {
        val bytes = decodeBase64(encoded, "klucz publiczny")
        val key = runCatching {
            KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(bytes))
        }.getOrElse { throw ModelManifestException("Nieprawidłowy klucz RSA w pakiecie.", it) }
        val rsa = key as? RSAPublicKey
            ?: throw ModelManifestException("Klucz publiczny nie jest kluczem RSA.")
        if (rsa.modulus.bitLength() !in MIN_RSA_BITS..MAX_RSA_BITS ||
            key.encoded.size !in 128..MAX_KEY_BYTES) {
            throw ModelManifestException("Klucz RSA ma niedozwolony rozmiar lub algorytm.")
        }
        return key
    }

    private fun decodeBase64(value: String, field: String): ByteArray =
        runCatching { Base64.getDecoder().decode(value) }
            .getOrElse { throw ModelManifestException("Nieprawidłowy zapis Base64: $field.", it) }

    companion object {
        /** Legacy signed bundles: active keys are implicitly manifest-only. */
        const val SCHEMA_VERSION = 1
        /** Signed bundles with explicit per-key capabilities. */
        const val SCHEMA_VERSION_WITH_USAGE = 2
        const val MAX_BUNDLE_BYTES = 256 * 1024
        const val MAX_PERSISTED_ENVELOPE_BYTES = 384 * 1024
        const val MAX_KEYS = 64
        const val MAX_KEY_BYTES = 16 * 1024
        const val MIN_RSA_BITS = 2048
        const val MAX_RSA_BITS = 8192
        private val KEY_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")
        private val CANONICAL_INTEGER = Regex("^(0|[1-9][0-9]*)$")
    }
}
