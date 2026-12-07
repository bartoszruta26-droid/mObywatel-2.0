// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.util.Base64

class ModelManifestTrustStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    private class InMemoryTrustVersionAnchor(
        private var checkpoint: ModelTrustCheckpoint = ModelTrustCheckpoint(0L, null)
    ) : ModelTrustVersionAnchor {
        @Synchronized
        override fun readCheckpoint(): ModelTrustCheckpoint = checkpoint

        @Synchronized
        override fun advanceTo(checkpoint: ModelTrustCheckpoint) {
            check(checkpoint.version >= this.checkpoint.version) { "Kotwica nie może się cofać." }
            check(checkpoint.version != this.checkpoint.version || checkpoint == this.checkpoint) {
                "Ta sama wersja kotwicy nie może wskazywać innego pakietu."
            }
            this.checkpoint = checkpoint
        }
    }

    private fun trustStore(
        file: File,
        rootKey: PublicKey,
        anchor: InMemoryTrustVersionAnchor = InMemoryTrustVersionAnchor()
    ) = ModelManifestTrustStore(file, rootKey, anchor)

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun keyPair(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun bundle(
        version: Long,
        keys: JSONArray,
        schemaVersion: Int = ModelManifestTrustStore.SCHEMA_VERSION
    ): ByteArray =
        JSONObject().put("schemaVersion", schemaVersion)
            .put("version", version).put("keys", keys).toString().toByteArray(Charsets.UTF_8)

    private fun entry(
        id: String,
        pair: KeyPair,
        status: String = "ACTIVE",
        usages: List<String>? = null
    ): JSONObject {
        val result = JSONObject().put("keyId", id)
            .put("publicKeyX509", Base64.getEncoder().encodeToString(pair.public.encoded))
            .put("status", status)
        if (usages != null) result.put("usages", JSONArray(usages))
        return result
    }

    private fun sign(bytes: ByteArray, root: KeyPair): String {
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(root.private)
        signer.update(bytes)
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    private fun manifestBytes(): ByteArray {
        val model = JSONObject()
            .put("id", "demo").put("version", "1.0").put("task", "llm")
            .put("displayName", "Demo").put("languages", JSONArray(listOf("pl")))
            .put("runtimeId", "test").put("artifactFormat", "GGUF")
            .put("artifactSizeBytes", 1).put("sha256", "a".repeat(64))
            .put("minimumRamBytes", JSONObject.NULL).put("requiredAbis", JSONArray())
            .put("licenseId", "Apache-2.0")
            .put("sourceUri", "https://models.example.org/demo.gguf")
            .put("capabilities", JSONArray())
        return JSONObject().put("schemaVersion", 1).put("models", JSONArray().put(model))
            .toString().toByteArray(Charsets.UTF_8)
    }

    @Test
    fun verifiedCatalogRejectsStaleRevisionDigestAndRevokedKey() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "verified-catalog.json"), root.public)
        val keys = bundle(1, JSONArray().put(entry("catalog-a", modelKey)))
        store.installSignedBundle(keys, sign(keys, root))
        val bytes = JSONObject(manifestBytes().toString(Charsets.UTF_8))
            .put("revision", 7).toString().toByteArray(Charsets.UTF_8)
        val signature = sign(bytes, modelKey)
        val original = ModelManifestCheckpoint(7L, sha256(bytes))
        var current = original
        val freshness = object : ModelManifestFreshnessAnchor {
            override fun readCheckpoint() = current
        }
        val catalog = VerifiedAiModelCatalog.verify(bytes, signature, "catalog-a", store, freshness)
        assertEquals(7L, catalog.provenance.manifestRevision)
        assertEquals(sha256(bytes), catalog.provenance.manifestSha256)
        assertEquals(1L, catalog.provenance.trustBundleVersion)
        assertEquals("demo", catalog.find("demo", "1.0")?.id)
        catalog.assertCurrent()
        current = ModelManifestCheckpoint(8L, original.manifestSha256)
        assertThrows(ModelManifestException::class.java) { catalog.assertCurrent() }
        current = ModelManifestCheckpoint(7L, "b".repeat(64))
        assertThrows(ModelManifestException::class.java) { catalog.withCurrentProof { error("must not run") } }
        current = original
        val revoked = bundle(2, JSONArray().put(entry("catalog-a", modelKey, "REVOKED")))
        store.installSignedBundle(revoked, sign(revoked, root))
        assertThrows(ModelManifestException::class.java) { catalog.assertCurrent() }
    }

    @Test
    fun acceptsRootSignedBundleAndPersistsTrustedKey() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "trust/keys.json")
        val anchor = InMemoryTrustVersionAnchor()
        val store = trustStore(file, root.public, anchor)
        val bytes = bundle(1, JSONArray().put(entry("catalog-2026-a", modelKey)))
        assertEquals(1L, store.installSignedBundle(bytes, sign(bytes, root)))
        assertEquals(modelKey.public, trustStore(file, root.public, anchor).trustedKey("catalog-2026-a"))
    }

    @Test
    fun verifiesModelManifestOnlyThroughActiveKeyId() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "manifest-trust.json"), root.public)
        val keyBundle = bundle(1, JSONArray().put(entry("catalog-active", modelKey)))
        store.installSignedBundle(keyBundle, sign(keyBundle, root))
        val manifest = manifestBytes()
        assertEquals("demo", store.verifyManifest(manifest, sign(manifest, modelKey), "catalog-active").models.single().id)
        assertThrows(ModelManifestException::class.java) {
            store.verifyManifest(manifest, sign(manifest, modelKey), "unknown-key")
        }

        val revokedBundle = bundle(2, JSONArray().put(entry("catalog-active", modelKey, "REVOKED")))
        store.installSignedBundle(revokedBundle, sign(revokedBundle, root))
        assertThrows(ModelManifestException::class.java) {
            store.verifyManifest(manifest, sign(manifest, modelKey), "catalog-active")
        }
    }

    @Test
    fun rejectsModifiedBundleAndSignatureFromUntrustedRoot() {
        val root = keyPair()
        val attacker = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "trust.json")
        val store = trustStore(file, root.public)
        val bytes = bundle(1, JSONArray().put(entry("catalog-a", modelKey)))
        val signature = sign(bytes, attacker)
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(bytes, signature)
        }
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(bytes + byteArrayOf(0), sign(bytes, root))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun rejectsRollbackAndRevokedKeyCannotBeRetrieved() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "trust.json")
        val store = trustStore(file, root.public)
        val first = bundle(4, JSONArray().put(entry("catalog-a", modelKey)))
        store.installSignedBundle(first, sign(first, root))
        val revoked = bundle(5, JSONArray().put(entry("catalog-a", modelKey, "REVOKED")))
        store.installSignedBundle(revoked, sign(revoked, root))
        assertNull(store.trustedKey("catalog-a"))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(first, sign(first, root))
        }
        assertEquals(5L, store.currentVersion())
    }

    @Test
    fun persistedTrustBundleIsReverifiedAgainstPinnedRootOnEveryRead() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "tamper/trust.json")
        val store = trustStore(file, root.public)
        val bytes = bundle(1, JSONArray().put(entry("catalog-a", modelKey)))
        store.installSignedBundle(bytes, sign(bytes, root))

        val envelope = JSONObject(file.readText())
        val signature = envelope.getString("signatureBase64")
        envelope.put("signatureBase64", (if (signature.first() == 'A') "B" else "A") + signature.drop(1))
        file.writeText(envelope.toString())

        assertThrows(IllegalStateException::class.java) { store.currentVersion() }
        assertThrows(IllegalStateException::class.java) { store.trustedKey("catalog-a") }
    }

    @Test
    fun rejectsManifestSignatureLargerThanTheActiveRsaKeyAllows() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "oversized-manifest-signature.json"), root.public)
        val keyBundle = bundle(1, JSONArray().put(entry("catalog-a", modelKey)))
        store.installSignedBundle(keyBundle, sign(keyBundle, root))

        assertThrows(ModelManifestException::class.java) {
            store.verifyManifest(manifestBytes(), "A".repeat(4_096), "catalog-a")
        }
        assertEquals(1L, store.currentVersion())
    }

    @Test
    fun rejectsManifestSignatureWithWrongRsaByteLength() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "short-manifest-signature.json"), root.public)
        val keyBundle = bundle(1, JSONArray().put(entry("catalog-a", modelKey)))
        store.installSignedBundle(keyBundle, sign(keyBundle, root))
        val shortSignature = Base64.getEncoder().encodeToString(ByteArray(128))

        assertThrows(ModelManifestException::class.java) {
            store.verifyManifest(manifestBytes(), shortSignature, "catalog-a")
        }
        assertEquals(1L, store.currentVersion())
    }

    @Test
    fun rejectsRsaKeysBelow2048Bits() {
        val root = keyPair()
        val weakPair = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair()
        val store = trustStore(File(temporaryFolder.root, "weak-key.json"), root.public)
        val weakBundle = bundle(1, JSONArray().put(entry("weak-key", weakPair)))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(weakBundle, sign(weakBundle, root))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun rejectsOversizedRootSignatureBeforeDecoding() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "oversized-signature.json"), root.public)
        val bytes = bundle(1, JSONArray().put(entry("catalog-a", modelKey)))

        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(bytes, "A".repeat(4_096))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun rejectsOversizedPersistedEnvelopeWithoutReadingItUnbounded() {
        val root = keyPair()
        val file = File(temporaryFolder.root, "oversized/trust.json")
        assertTrue(file.parentFile!!.mkdirs())
        file.writeBytes(ByteArray(ModelManifestTrustStore.MAX_PERSISTED_ENVELOPE_BYTES + 1) { 0x20 })

        val store = trustStore(file, root.public)
        val failure = assertThrows(IllegalStateException::class.java) {
            store.currentVersion()
        }
        assertTrue(failure.cause is ModelManifestException)
    }

    @Test
    fun rejectsDuplicatePublicKeyMaterialUnderDifferentIds() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "duplicate-material.json"), root.public)
        val duplicateMaterial = bundle(1, JSONArray()
            .put(entry("catalog-a", modelKey))
            .put(entry("catalog-b", modelKey)))

        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(duplicateMaterial, sign(duplicateMaterial, root))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun revalidatesSignedBundlePolicyWhenReadingPersistedState() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "persisted-invalid/trust.json")
        val invalidBundle = bundle(1, JSONArray()
            .put(entry("duplicate", modelKey))
            .put(entry("duplicate", keyPair())))
        file.parentFile?.mkdirs()
        file.writeText(
            JSONObject()
                .put("bundleBase64", Base64.getEncoder().encodeToString(invalidBundle))
                .put("signatureBase64", sign(invalidBundle, root))
                .toString()
        )

        val store = trustStore(file, root.public)
        assertThrows(IllegalStateException::class.java) { store.currentVersion() }
        assertThrows(IllegalStateException::class.java) { store.trustedKey("duplicate") }
    }

    @Test
    fun rejectsDuplicateKeyIdsAndAllowsBundleThatRevokesEverySigningKey() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "trust.json"), root.public)
        val duplicate = bundle(1, JSONArray()
            .put(entry("same", modelKey)).put(entry("same", keyPair())))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(duplicate, sign(duplicate, root))
        }
        val allRevoked = bundle(1, JSONArray().put(entry("revoked", modelKey, "REVOKED")))
        assertEquals(1L, store.installSignedBundle(allRevoked, sign(allRevoked, root)))
        assertNull(store.trustedKey("revoked"))
        assertEquals(1L, store.currentVersion())
    }
    @Test
    fun rotatesSigningKeyAndRejectsRevokedKeyAfterPersistedReload() {
        val root = keyPair()
        val oldModelKey = keyPair()
        val newModelKey = keyPair()
        val file = File(temporaryFolder.root, "rotation/trust.json")
        val anchor = InMemoryTrustVersionAnchor()
        val store = trustStore(file, root.public, anchor)

        val initialBundle = bundle(10, JSONArray().put(entry("catalog-old", oldModelKey)))
        store.installSignedBundle(initialBundle, sign(initialBundle, root))
        val manifest = manifestBytes()
        assertEquals(
            "demo",
            store.verifyManifest(manifest, sign(manifest, oldModelKey), "catalog-old").models.single().id
        )

        val rotatedBundle = bundle(
            11,
            JSONArray()
                .put(entry("catalog-old", oldModelKey, "REVOKED"))
                .put(entry("catalog-new", newModelKey, "ACTIVE"))
        )
        store.installSignedBundle(rotatedBundle, sign(rotatedBundle, root))

        val reloadedStore = trustStore(file, root.public, anchor)
        assertEquals(11L, reloadedStore.currentVersion())
        assertNull(reloadedStore.trustedKey("catalog-old"))
        assertEquals(newModelKey.public, reloadedStore.trustedKey("catalog-new"))
        assertThrows(ModelManifestException::class.java) {
            reloadedStore.verifyManifest(manifest, sign(manifest, oldModelKey), "catalog-old")
        }
        assertEquals(
            "demo",
            reloadedStore.verifyManifest(manifest, sign(manifest, newModelKey), "catalog-new").models.single().id
        )
    }

    @Test
    fun revokedSigningKeyCannotBeReactivatedByALaterRootSignedBundle() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "terminal-revocation/trust.json")
        val store = trustStore(file, root.public)
        val active = bundle(1, JSONArray().put(entry("catalog-a", modelKey)))
        store.installSignedBundle(active, sign(active, root))
        val revoked = bundle(2, JSONArray().put(entry("catalog-a", modelKey, "REVOKED")))
        store.installSignedBundle(revoked, sign(revoked, root))

        val reactivated = bundle(3, JSONArray().put(entry("catalog-a", modelKey, "ACTIVE")))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(reactivated, sign(reactivated, root))
        }
        assertEquals(2L, store.currentVersion())
        assertNull(store.trustedKey("catalog-a"))
    }

    @Test
    fun requiresRevokedKeyTombstonesToRemainInLaterBundles() {
        val root = keyPair()
        val oldKey = keyPair()
        val newKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "revocation-tombstone/trust.json"), root.public)
        val active = bundle(1, JSONArray().put(entry("catalog-old", oldKey)))
        store.installSignedBundle(active, sign(active, root))
        val revoked = bundle(2, JSONArray().put(entry("catalog-old", oldKey, "REVOKED")))
        store.installSignedBundle(revoked, sign(revoked, root))

        val droppedTombstone = bundle(3, JSONArray().put(entry("catalog-new", newKey)))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(droppedTombstone, sign(droppedTombstone, root))
        }
        assertEquals(2L, store.currentVersion())
        assertNull(store.trustedKey("catalog-old"))
    }

    @Test
    fun rejectsRebindingAnExistingKeyIdToDifferentPublicKeyMaterial() {
        val root = keyPair()
        val originalKey = keyPair()
        val replacementKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "key-id-rebinding/trust.json"), root.public)
        val initial = bundle(1, JSONArray().put(entry("catalog-a", originalKey)))
        store.installSignedBundle(initial, sign(initial, root))

        val rebound = bundle(2, JSONArray().put(entry("catalog-a", replacementKey)))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(rebound, sign(rebound, root))
        }
        assertEquals(1L, store.currentVersion())
        assertEquals(originalKey.public, store.trustedKey("catalog-a"))
    }

    @Test
    fun rejectsReplayOfTheExactSameSignedBundleVersion() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "same-version-replay/trust.json"), root.public)
        val bytes = bundle(7, JSONArray().put(entry("catalog-a", modelKey)))
        val signature = sign(bytes, root)

        assertEquals(7L, store.installSignedBundle(bytes, signature))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(bytes, signature)
        }
        assertEquals(7L, store.currentVersion())
    }

    @Test
    fun rejectsRestoredOlderSignedBundleAfterMonotonicCheckpointAdvances() {
        val root = keyPair()
        val oldKey = keyPair()
        val newKey = keyPair()
        val file = File(temporaryFolder.root, "rollback/trust.json")
        val store = trustStore(file, root.public)

        val oldBundle = bundle(1, JSONArray().put(entry("old", oldKey)))
        store.installSignedBundle(oldBundle, sign(oldBundle, root))
        val oldEnvelope = file.readBytes()

        val currentBundle = bundle(2, JSONArray()
            .put(entry("old", oldKey, "REVOKED"))
            .put(entry("new", newKey)))
        store.installSignedBundle(currentBundle, sign(currentBundle, root))
        file.writeBytes(oldEnvelope)

        assertThrows(IllegalStateException::class.java) { store.currentVersion() }
        assertThrows(IllegalStateException::class.java) { store.trustedKey("old") }
    }

    @Test
    fun rejectsSameVersionBundleWithDifferentSignedBytes() {
        val root = keyPair()
        val firstKey = keyPair()
        val secondKey = keyPair()
        val file = File(temporaryFolder.root, "same-version-equivocation/trust.json")
        val store = trustStore(file, root.public)
        val first = bundle(9, JSONArray().put(entry("first", firstKey)))
        store.installSignedBundle(first, sign(first, root))

        val alternate = bundle(9, JSONArray().put(entry("second", secondKey)))
        file.writeText(
            JSONObject()
                .put("bundleBase64", Base64.getEncoder().encodeToString(alternate))
                .put("signatureBase64", sign(alternate, root))
                .toString()
        )

        assertThrows(IllegalStateException::class.java) { store.currentVersion() }
        assertThrows(IllegalStateException::class.java) { store.trustedKey("second") }
    }

    @Test
    fun recoversOnlyTheExactBundleAlreadyCommittedToTheMonotonicAnchor() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "anchor-recovery/trust.json")
        val bytes = bundle(12, JSONArray().put(entry("recovered", modelKey)))
        val signature = sign(bytes, root)
        val anchor = InMemoryTrustVersionAnchor(
            ModelTrustCheckpoint(12L, sha256(bytes))
        )
        file.parentFile?.mkdirs()
        file.writeText("interrupted local envelope")
        val store = trustStore(file, root.public, anchor)

        assertThrows(IllegalStateException::class.java) { store.currentVersion() }
        assertEquals(12L, store.installSignedBundle(bytes, signature))
        assertEquals(12L, store.currentVersion())
        assertEquals(modelKey.public, store.trustedKey("recovered"))
    }


    @Test
    fun legacySchemaV1KeysAreManifestOnly() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "legacy-manifest-only.json"), root.public)
        val bytes = bundle(1, JSONArray().put(entry("legacy-key", modelKey)))
        store.installSignedBundle(bytes, sign(bytes, root))

        val manifestKey = store.trustedKeyForUsage("legacy-key", ModelSigningKeyUsage.MANIFEST)
        assertNotNull(manifestKey)
        assertEquals(setOf(ModelSigningKeyUsage.MANIFEST), manifestKey!!.usages)
        assertNull(store.trustedKeyForUsage("legacy-key", ModelSigningKeyUsage.CHECKPOINT))
        assertNull(store.trustedKeyForUsage("legacy-key", ModelSigningKeyUsage.TRANSITION))
        assertNull(store.trustedKeyForUsage("legacy-key", ModelSigningKeyUsage.REVOCATION))
    }

    @Test
    fun schemaV2ReturnsOnlyExplicitlyGrantedUsages() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "explicit-usages.json"), root.public)
        val bytes = bundle(
            1,
            JSONArray().put(
                entry(
                    "lifecycle-key",
                    modelKey,
                    usages = listOf("checkpoint", "manifest", "revocation", "transition")
                )
            ),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )
        store.installSignedBundle(bytes, sign(bytes, root))

        val trusted = store.trustedKeyForUsage("lifecycle-key", ModelSigningKeyUsage.TRANSITION)
        assertNotNull(trusted)
        assertEquals(
            setOf(
                ModelSigningKeyUsage.CHECKPOINT,
                ModelSigningKeyUsage.MANIFEST,
                ModelSigningKeyUsage.REVOCATION,
                ModelSigningKeyUsage.TRANSITION
            ),
            trusted!!.usages
        )
        assertEquals(modelKey.public, trusted.publicKey)
        assertEquals(modelKey.public, store.trustedKey("lifecycle-key"))
    }

    @Test
    fun rejectsMissingUsageArrayInSchemaV2() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "missing-usages.json"), root.public)
        val bytes = bundle(
            1,
            JSONArray().put(entry("missing-usages", modelKey)),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )

        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(bytes, sign(bytes, root))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun rejectsUnknownDuplicateAndUnsortedUsageValues() {
        val invalidLists = listOf(
            listOf("manifest", "unknown"),
            listOf("manifest", "manifest"),
            listOf("transition", "manifest"),
            emptyList()
        )
        invalidLists.forEachIndexed { index, usages ->
            val root = keyPair()
            val modelKey = keyPair()
            val store = trustStore(File(temporaryFolder.root, "invalid-usages-$index.json"), root.public)
            val bytes = bundle(
                1,
                JSONArray().put(entry("invalid-$index", modelKey, usages = usages)),
                ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
            )
            assertThrows(ModelManifestException::class.java) {
                store.installSignedBundle(bytes, sign(bytes, root))
            }
            assertEquals(0L, store.currentVersion())
        }
    }

    @Test
    fun schemaV1RejectsUnversionedUsageExtension() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "unversioned-usages.json"), root.public)
        val bytes = bundle(
            1,
            JSONArray().put(entry("unversioned", modelKey, usages = listOf("manifest")))
        )

        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(bytes, sign(bytes, root))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun legacyKeyCannotGainLifecycleUsageDuringSchemaUpgrade() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "no-privilege-expansion.json"), root.public)
        val legacy = bundle(1, JSONArray().put(entry("legacy-key", modelKey)))
        store.installSignedBundle(legacy, sign(legacy, root))

        val elevated = bundle(
            2,
            JSONArray().put(
                entry("legacy-key", modelKey, usages = listOf("manifest", "transition"))
            ),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(elevated, sign(elevated, root))
        }
        assertEquals(1L, store.currentVersion())
        assertNull(store.trustedKeyForUsage("legacy-key", ModelSigningKeyUsage.TRANSITION))
    }

    @Test
    fun schemaUpgradeCanAddNewLifecycleKeyWithoutElevatingLegacyIdentity() {
        val root = keyPair()
        val legacyKey = keyPair()
        val lifecycleKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "new-lifecycle-identity.json"), root.public)
        val legacy = bundle(1, JSONArray().put(entry("legacy-key", legacyKey)))
        store.installSignedBundle(legacy, sign(legacy, root))

        val upgraded = bundle(
            2,
            JSONArray()
                .put(entry("legacy-key", legacyKey, usages = listOf("manifest")))
                .put(
                    entry(
                        "new-lifecycle-key",
                        lifecycleKey,
                        usages = listOf("revocation", "transition")
                    )
                ),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )
        store.installSignedBundle(upgraded, sign(upgraded, root))

        assertNotNull(store.trustedKeyForUsage("legacy-key", ModelSigningKeyUsage.MANIFEST))
        assertNull(store.trustedKeyForUsage("legacy-key", ModelSigningKeyUsage.TRANSITION))
        assertNull(store.trustedKeyForUsage("new-lifecycle-key", ModelSigningKeyUsage.MANIFEST))
        assertNotNull(store.trustedKeyForUsage("new-lifecycle-key", ModelSigningKeyUsage.TRANSITION))
        assertNotNull(store.trustedKeyForUsage("new-lifecycle-key", ModelSigningKeyUsage.REVOCATION))
    }

    @Test
    fun revokedKeyCannotBeReturnedForAnyUsage() {
        val root = keyPair()
        val revokedKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "revoked-usages.json"), root.public)
        val bytes = bundle(
            1,
            JSONArray().put(
                entry(
                    "revoked-lifecycle-key",
                    revokedKey,
                    status = "REVOKED",
                    usages = listOf("revocation", "transition")
                )
            ),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )
        store.installSignedBundle(bytes, sign(bytes, root))

        assertNull(store.trustedKeyForUsage("revoked-lifecycle-key", ModelSigningKeyUsage.TRANSITION))
        assertNull(store.trustedKeyForUsage("revoked-lifecycle-key", ModelSigningKeyUsage.REVOCATION))
    }

    @Test
    fun verifyManifestRequiresManifestUsageInSchemaV2() {
        val root = keyPair()
        val lifecycleKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "manifest-usage-required.json"), root.public)
        val bytes = bundle(
            1,
            JSONArray().put(
                entry("transition-only", lifecycleKey, usages = listOf("transition"))
            ),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )
        store.installSignedBundle(bytes, sign(bytes, root))

        val manifest = manifestBytes()
        assertThrows(ModelManifestException::class.java) {
            store.verifyManifest(
                manifest,
                sign(manifest, lifecycleKey),
                "transition-only"
            )
        }
    }


    @Test
    fun existingKeyMayLoseButCannotGainUsages() {
        val root = keyPair()
        val lifecycleKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "usage-reduction.json"), root.public)
        val initial = bundle(
            1,
            JSONArray().put(
                entry(
                    "scoped-key",
                    lifecycleKey,
                    usages = listOf("manifest", "transition")
                )
            ),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )
        store.installSignedBundle(initial, sign(initial, root))

        val reduced = bundle(
            2,
            JSONArray().put(
                entry("scoped-key", lifecycleKey, usages = listOf("manifest"))
            ),
            ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
        )
        store.installSignedBundle(reduced, sign(reduced, root))

        assertNotNull(store.trustedKeyForUsage("scoped-key", ModelSigningKeyUsage.MANIFEST))
        assertNull(store.trustedKeyForUsage("scoped-key", ModelSigningKeyUsage.TRANSITION))
        assertEquals(2L, store.currentVersion())
    }

    @Test
    fun rejectsDuplicateRootSignedBundleMembers() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "duplicate-bundle-member.json"), root.public)
        val entry = entry(
            "duplicate-key",
            modelKey,
            usages = listOf("manifest")
        ).toString()
        val payload = """{"schemaVersion":2,"version":1,"keys":[$entry],"schemaVersion":2}"""
            .toByteArray(Charsets.UTF_8)

        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(payload, sign(payload, root))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun rejectsFractionalSchemaAndVersionNumbers() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = trustStore(File(temporaryFolder.root, "fractional-version.json"), root.public)
        val entry = entry("integer-only", modelKey, usages = listOf("manifest")).toString()
        val payloads = listOf(
            """{"schemaVersion":2.0,"version":1,"keys":[$entry]}""",
            """{"schemaVersion":2,"version":1.5,"keys":[$entry]}"""
        )

        payloads.forEach { payloadText ->
            val payload = payloadText.toByteArray(Charsets.UTF_8)
            assertThrows(ModelManifestException::class.java) {
                store.installSignedBundle(payload, sign(payload, root))
            }
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun rejectsDuplicateMembersInPersistedTrustEnvelope() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "duplicate-envelope/trust.json")
        val anchor = InMemoryTrustVersionAnchor()
        val store = trustStore(file, root.public, anchor)
        val payload = bundle(1, JSONArray().put(entry("envelope-key", modelKey)))
        val signature = sign(payload, root)
        store.installSignedBundle(payload, signature)

        val encoded = Base64.getEncoder().encodeToString(payload)
        file.writeText(
            """{"bundleBase64":"$encoded","bundleBase64":"$encoded","signatureBase64":"$signature"}"""
        )

        assertThrows(IllegalStateException::class.java) {
            store.currentVersion()
        }
    }

}
