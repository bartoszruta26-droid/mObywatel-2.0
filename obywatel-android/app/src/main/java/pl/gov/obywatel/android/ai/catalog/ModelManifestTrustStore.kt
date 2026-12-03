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

enum class ModelSigningKeyStatus { ACTIVE, REVOKED }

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
    val status: ModelSigningKeyStatus
)

/** Monotonic revision and digest of the exact signed catalog manifest. */
data class ModelManifestCheckpoint(
    val revision: Long,
    val manifestSha256: String
) {
    init {
        require(revision > 0L) { "Rewizja manifestu musi być dodatnia." }
        require(Regex("^[0-9a-f]{64}$").matches(manifestSha256)) {
            "Checkpoint manifestu musi zawierać kanoniczny SHA-256."
        }
    }
}

/**
 * Supplies a checkpoint from an independent authenticated release authority.
 * Production providers must be monotonic and bind revision to exact manifest bytes.
 * A private app file or an initially empty local checkpoint is not sufficient.
 * Updates must synchronize on this instance or override withCheckpoint.
 */
interface ModelManifestFreshnessAnchor {
    fun readCheckpoint(): ModelManifestCheckpoint

    fun <T> withCheckpoint(action: (ModelManifestCheckpoint) -> T): T =
        synchronized(this) { action(readCheckpoint()) }
}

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

    fun trustedKey(keyId: String): PublicKey? = synchronized(lock) {
        val state = readTrustedState()?.bundle ?: return@synchronized null
        val keys = state.getJSONArray("keys")
        for (index in 0 until keys.length()) {
            val item = keys.getJSONObject(index)
            if (item.getString("keyId") == keyId) {
                if (item.getString("status") != ModelSigningKeyStatus.ACTIVE.name) return@synchronized null
                return@synchronized decodeRsaKey(item.getString("publicKeyX509"))
            }
        }
        null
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

        val version = parsed.getLong("version")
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

        stored?.let { validateKeyLifecycle(it.bundle, parsed) }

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


    /**
     * Key IDs are immutable identities. A key must remain present in subsequent
     * bundles, and REVOKED is terminal; the entry is retained as a signed tombstone.
     * Rotation therefore uses a new key ID instead of re-binding or reactivating
     * an old identity.
     */
    private fun validateKeyLifecycle(previous: JSONObject, candidate: JSONObject) {
        val previousKeys = previous.getJSONArray("keys")
        val candidateKeys = candidate.getJSONArray("keys")
        val candidateById = mutableMapOf<String, JSONObject>()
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
        }
    }

    /** Verify a manifest and capture the exact trust state used for verification. */
    fun verifyManifest(
        manifestBytes: ByteArray,
        signatureBase64: String,
        keyId: String
    ): AiModelManifest = verifyManifestWithProvenance(manifestBytes, signatureBase64, keyId).manifest

    /**
     * Revalidates the persisted root-signed key bundle and the manifest while holding
     * the same lock used by keyring updates. The returned proof is bound to both the
     * exact manifest bytes and the exact monotonic trust checkpoint.
     */
    internal fun verifyManifestWithProvenance(
        manifestBytes: ByteArray,
        signatureBase64: String,
        keyId: String
    ): VerifiedModelManifest = synchronized(lock) {
        val state = readTrustedState()
            ?: throw ModelManifestException("Magazyn nie zawiera jeszcze zaufanego pakietu kluczy.")
        val keys = state.bundle.getJSONArray("keys")
        var keyEntry: JSONObject? = null
        for (index in 0 until keys.length()) {
            val candidate = keys.getJSONObject(index)
            if (candidate.getString("keyId") == keyId) {
                keyEntry = candidate
                break
            }
        }
        val entry = keyEntry
            ?: throw ModelManifestException("Klucz podpisujący nie istnieje albo został unieważniony.")
        if (entry.getString("status") != ModelSigningKeyStatus.ACTIVE.name) {
            throw ModelManifestException("Klucz podpisujący nie istnieje albo został unieważniony.")
        }
        val key = decodeRsaKey(entry.getString("publicKeyX509"))
        val manifest = SignedModelManifestVerifier.verify(
            manifestBytes,
            signatureBase64,
            Base64.getEncoder().encodeToString(key.encoded)
        )
        VerifiedModelManifest(
            manifest = manifest,
            provenance = ModelManifestProvenance(
                manifestSha256 = sha256(manifestBytes),
                signingKeyId = keyId,
                trustBundleVersion = state.version,
                trustBundleSha256 = state.bundleSha256,
                manifestRevision = manifest.revision
            )
        )
    }

    /** Runs a short local commit while keyring updates are excluded. */
    internal fun <T> withVerifiedManifest(
        manifestBytes: ByteArray,
        signatureBase64: String,
        keyId: String,
        action: (VerifiedModelManifest) -> T
    ): T = synchronized(lock) {
        action(verifyManifestWithProvenance(manifestBytes, signatureBase64, keyId))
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
        return try {
            JSONObject(bundleBytes.toString(Charsets.UTF_8))
        } catch (failure: Exception) {
            throw ModelManifestException("Nieprawidłowy pakiet kluczy.", failure)
        }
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
            val envelope = JSONObject(String(envelopeBytes, Charsets.UTF_8))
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

    private fun validateBundle(parsed: JSONObject) {
        if (parsed.optInt("schemaVersion", -1) != SCHEMA_VERSION) {
            throw ModelManifestException("Nieobsługiwana wersja pakietu kluczy.")
        }
        if (parsed.optLong("version", -1L) <= 0L) {
            throw ModelManifestException("Wersja pakietu kluczy musi być dodatnia.")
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
        const val SCHEMA_VERSION = 1
        const val MAX_BUNDLE_BYTES = 256 * 1024
        const val MAX_PERSISTED_ENVELOPE_BYTES = 384 * 1024
        const val MAX_KEYS = 64
        const val MAX_KEY_BYTES = 16 * 1024
        const val MIN_RSA_BITS = 2048
        const val MAX_RSA_BITS = 8192
        private val KEY_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")
    }
}
