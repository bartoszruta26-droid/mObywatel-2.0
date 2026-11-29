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
import java.security.Signature
import java.util.Base64

class ModelManifestTrustStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    private fun keyPair(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun bundle(version: Long, keys: JSONArray): ByteArray =
        JSONObject().put("schemaVersion", ModelManifestTrustStore.SCHEMA_VERSION)
            .put("version", version).put("keys", keys).toString().toByteArray(Charsets.UTF_8)

    private fun entry(id: String, pair: KeyPair, status: String = "ACTIVE") =
        JSONObject().put("keyId", id)
            .put("publicKeyX509", Base64.getEncoder().encodeToString(pair.public.encoded))
            .put("status", status)

    private fun sign(bytes: ByteArray, root: KeyPair): String {
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(root.private)
        signer.update(bytes)
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    @Test
    fun acceptsRootSignedBundleAndPersistsTrustedKey() {
        val root = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "trust/keys.json")
        val store = ModelManifestTrustStore(file, root.public)
        val bytes = bundle(1, JSONArray().put(entry("catalog-2026-a", modelKey)))
        assertEquals(1L, store.installSignedBundle(bytes, sign(bytes, root)))
        assertEquals(modelKey.public, ModelManifestTrustStore(file, root.public).trustedKey("catalog-2026-a"))
    }

    @Test
    fun verifiesModelManifestOnlyThroughActiveKeyId() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = ModelManifestTrustStore(File(temporaryFolder.root, "manifest-trust.json"), root.public)
        val keyBundle = bundle(1, JSONArray().put(entry("catalog-active", modelKey)))
        store.installSignedBundle(keyBundle, sign(keyBundle, root))
        val manifest = JSONObject().put("schemaVersion", 1).put("models", JSONArray().put(
            JSONObject().put("id", "demo").put("version", "1.0").put("task", "llm")
                .put("displayName", "Demo").put("languages", JSONArray(listOf("pl")))
                .put("runtimeId", "test").put("artifactFormat", "GGUF")
                .put("artifactSizeBytes", 1).put("sha256", "a".repeat(64))
                .put("minimumRamBytes", JSONObject.NULL).put("requiredAbis", JSONArray())
                .put("licenseId", "Apache-2.0").put("sourceUri", "https://models.example.org/demo.gguf")
                .put("capabilities", JSONArray())
        )).toString().toByteArray(Charsets.UTF_8)
        assertEquals("demo", store.verifyManifest(manifest, sign(manifest, modelKey), "catalog-active").models.single().id)
        assertThrows(ModelManifestException::class.java) {
            store.verifyManifest(manifest, sign(manifest, modelKey), "unknown-key")
        }
    }

    @Test
    fun rejectsModifiedBundleAndSignatureFromUntrustedRoot() {
        val root = keyPair()
        val attacker = keyPair()
        val modelKey = keyPair()
        val file = File(temporaryFolder.root, "trust.json")
        val store = ModelManifestTrustStore(file, root.public)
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
        val store = ModelManifestTrustStore(file, root.public)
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
        val store = ModelManifestTrustStore(file, root.public)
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
    fun rejectsRsaKeysBelow2048Bits() {
        val root = keyPair()
        val weakPair = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair()
        val store = ModelManifestTrustStore(File(temporaryFolder.root, "weak-key.json"), root.public)
        val weakBundle = bundle(1, JSONArray().put(entry("weak-key", weakPair)))
        assertThrows(ModelManifestException::class.java) {
            store.installSignedBundle(weakBundle, sign(weakBundle, root))
        }
        assertEquals(0L, store.currentVersion())
    }

    @Test
    fun rejectsDuplicateKeyIdsAndAllowsBundleThatRevokesEverySigningKey() {
        val root = keyPair()
        val modelKey = keyPair()
        val store = ModelManifestTrustStore(File(temporaryFolder.root, "trust.json"), root.public)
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
}
