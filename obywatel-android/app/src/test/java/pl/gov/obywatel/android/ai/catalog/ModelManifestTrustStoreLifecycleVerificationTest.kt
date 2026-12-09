// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.util.Base64

class ModelManifestTrustStoreLifecycleVerificationTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class InMemoryAnchor : ModelTrustVersionAnchor {
        private var checkpoint = ModelTrustCheckpoint(0L, null)

        override fun readCheckpoint(): ModelTrustCheckpoint = checkpoint

        override fun advanceTo(checkpoint: ModelTrustCheckpoint) {
            require(checkpoint.version > this.checkpoint.version)
            this.checkpoint = checkpoint
        }
    }

    private fun rsaKeyPair(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2_048) }.generateKeyPair()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun sign(bytes: ByteArray, privateKey: PrivateKey): String =
        Base64.getEncoder().encodeToString(
            Signature.getInstance("SHA256withRSA").run {
                initSign(privateKey)
                update(bytes)
                sign()
            }
        )

    private fun entry(
        keyId: String,
        key: PublicKey,
        usages: List<String>,
        status: String = "ACTIVE"
    ): JSONObject = JSONObject()
        .put("keyId", keyId)
        .put("publicKeyX509", Base64.getEncoder().encodeToString(key.encoded))
        .put("status", status)
        .put("usages", JSONArray(usages))

    private fun legacyEntry(
        keyId: String,
        key: PublicKey,
        status: String = "ACTIVE"
    ): JSONObject = JSONObject()
        .put("keyId", keyId)
        .put("publicKeyX509", Base64.getEncoder().encodeToString(key.encoded))
        .put("status", status)

    private fun bundle(
        version: Long,
        entries: JSONArray,
        schemaVersion: Int = ModelManifestTrustStore.SCHEMA_VERSION_WITH_USAGE
    ): ByteArray = JSONObject()
        .put("schemaVersion", schemaVersion)
        .put("version", version)
        .put("keys", entries)
        .toString()
        .toByteArray(Charsets.UTF_8)

    private fun store(name: String, root: KeyPair): ModelManifestTrustStore =
        ModelManifestTrustStore(
            File(temporaryFolder.root, name),
            root.public,
            InMemoryAnchor()
        )

    private fun transitionPayload(
        issuerKey: PublicKey,
        subjectKey: PublicKey,
        issuerKeyId: String = "release-authority",
        delegatedUsages: String = "transition"
    ): ByteArray {
        val fields = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-transition",
            "rootEpoch" to "1",
            "sequence" to "1",
            "issuerKeyId" to issuerKeyId,
            "issuerPublicKeySha256" to sha256(issuerKey.encoded),
            "subjectKeyId" to "successor-key",
            "subjectAlgorithm" to "SHA256withRSA",
            "subjectPublicKeySha256" to sha256(subjectKey.encoded),
            "usages" to delegatedUsages,
            "repositoryId" to "1432331942",
            "productId" to "obywatel-android",
            "issuedAtEpochSeconds" to "1800000000",
            "notBeforeEpochSeconds" to "1800000300",
            "notAfterEpochSeconds" to "1831536000",
            "overlapUntilEpochSeconds" to "0",
            "previousTransitionSha256" to "-",
            "reason" to "scheduled-rotation"
        )
        return fields.entries.joinToString("\n", postfix = "\n") { "${it.key}=${it.value}" }
            .toByteArray(Charsets.US_ASCII)
    }

    private fun revocationPayload(
        issuerKey: PublicKey,
        issuerKeyId: String = "release-authority",
        revokedKey: PublicKey
    ): ByteArray {
        val fields = linkedMapOf(
            "schemaVersion" to "1",
            "domain" to "ai-release-key-revocation",
            "rootEpoch" to "1",
            "sequence" to "1",
            "issuerKeyId" to issuerKeyId,
            "issuerPublicKeySha256" to sha256(issuerKey.encoded),
            "revokedKeyId" to "old-release-key",
            "revokedKeyPublicKeySha256" to sha256(revokedKey.encoded),
            "scope" to "all",
            "reason" to "compromised",
            "issuedAtEpochSeconds" to "1800000600",
            "previousRevocationSha256" to "-",
            "repositoryId" to "1432331942",
            "productId" to "obywatel-android"
        )
        return fields.entries.joinToString("\n", postfix = "\n") { "${it.key}=${it.value}" }
            .toByteArray(Charsets.US_ASCII)
    }

    @Test
    fun verifiesTransitionOnlyWhenIssuerHasTransitionUsageAndBindsTrustCheckpoint() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("transition-authorized.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("manifest", "transition")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = transitionPayload(issuer.public, successor.public)
        val result = store.verifyAuthorizedTransition(payload, sign(payload, issuer.private))

        assertEquals("successor-key", result.record.subjectKeyId)
        assertEquals("release-authority", result.record.issuerKeyId)
        assertEquals(1L, result.trustBundleVersion)
        assertEquals(sha256(bytes), result.trustBundleSha256)
    }

    @Test
    fun authorizedSignaturesDoNotExposePublicCopyFactories() {
        listOf(
            AuthorizedAiReleaseKeyTransitionSignature::class.java,
            AuthorizedAiReleaseKeyRevocationSignature::class.java
        ).forEach { type ->
            assertFalse("Verified fields must not be replaceable through ${type.simpleName}.copy",
                type.methods.any { it.name == "copy" || it.name.startsWith("copy\$") })
        }
    }

    @Test
    fun verifiedTransitionKeepsSignedUsagesReadOnly() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("transition-immutable.json", root)
        val bytes = bundle(1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("manifest", "transition"))))
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = transitionPayload(issuer.public, successor.public,
            delegatedUsages = "manifest,transition")
        val result = store.verifyAuthorizedTransition(payload, sign(payload, issuer.private))

        assertThrows(UnsupportedOperationException::class.java) {
            (result.record.usages as MutableList<String>)[0] = "checkpoint"
        }
        assertEquals(listOf("manifest", "transition"), result.record.usages)
        assertEquals(sha256(payload), result.record.payloadSha256)
    }

    @Test
    fun authorizedTransitionSnapshotsCallerOwnedUsages() {
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val parsed = AiReleaseKeyLifecycleRecordParser.parseTransition(
            transitionPayload(issuer.public, successor.public, delegatedUsages = "manifest,transition"))
        val sourceUsages = mutableListOf("manifest", "transition")
        val authorized = AuthorizedAiReleaseKeyTransitionSignature(
            parsed.copy(usages = sourceUsages), 1L, "a".repeat(64))

        sourceUsages[0] = "checkpoint"
        sourceUsages.clear()

        assertEquals(listOf("manifest", "transition"), authorized.record.usages)
        assertEquals(parsed.payloadSha256, authorized.record.payloadSha256)
    }

    @Test
    fun rejectsTransitionWhenIssuerHasOnlyManifestUsage() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("transition-denied.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("manifest")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = transitionPayload(
            issuer.public,
            successor.public,
            delegatedUsages = "manifest"
        )

        assertThrows(ModelManifestException::class.java) {
            store.verifyAuthorizedTransition(payload, sign(payload, issuer.private))
        }
    }

    @Test
    fun transitionCannotDelegateUsagesTheIssuerDoesNotPossess() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("transition-escalation.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("transition")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = transitionPayload(
            issuer.public,
            successor.public,
            delegatedUsages = "manifest,transition"
        )

        assertThrows(ModelManifestException::class.java) {
            store.verifyAuthorizedTransition(payload, sign(payload, issuer.private))
        }
    }

    @Test
    fun verifiesRevocationOnlyWhenIssuerHasRevocationUsage() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val revoked = rsaKeyPair()
        val store = store("revocation-authorized.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("revocation")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = revocationPayload(issuer.public, revokedKey = revoked.public)
        val result = store.verifyAuthorizedRevocation(payload, sign(payload, issuer.private))

        assertEquals("old-release-key", result.record.revokedKeyId)
        assertEquals(1L, result.trustBundleVersion)
        assertEquals(sha256(bytes), result.trustBundleSha256)

        val committedTarget = store.withAuthorizedRevocation(
            payload,
            sign(payload, issuer.private)
        ) { authorized ->
            authorized.record.revokedKeyId
        }
        assertEquals("old-release-key", committedTarget)
    }

    @Test
    fun rejectsRevocationWhenIssuerHasOnlyTransitionUsage() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val revoked = rsaKeyPair()
        val store = store("revocation-denied.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("transition")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = revocationPayload(issuer.public, revokedKey = revoked.public)

        assertThrows(ModelManifestException::class.java) {
            store.verifyAuthorizedRevocation(payload, sign(payload, issuer.private))
        }
    }

    @Test
    fun legacyV1KeysRemainManifestOnlyForLifecycleVerification() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("legacy-v1.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(legacyEntry("release-authority", issuer.public)),
            ModelManifestTrustStore.SCHEMA_VERSION
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = transitionPayload(
            issuer.public,
            successor.public,
            delegatedUsages = "manifest"
        )

        assertThrows(ModelManifestException::class.java) {
            store.verifyAuthorizedTransition(payload, sign(payload, issuer.private))
        }
    }

    @Test
    fun revokedIssuerCannotVerifyLifecycleRecord() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("revoked-issuer.json", root)
        val active = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("transition")))
        )
        store.installSignedBundle(active, sign(active, root.private))
        val revoked = bundle(
            2L,
            JSONArray().put(
                entry("release-authority", issuer.public, listOf("transition"), status = "REVOKED")
            )
        )
        store.installSignedBundle(revoked, sign(revoked, root.private))
        val payload = transitionPayload(issuer.public, successor.public)

        assertThrows(ModelManifestException::class.java) {
            store.verifyAuthorizedTransition(payload, sign(payload, issuer.private))
        }
    }

    @Test
    fun authorizedTransitionCallbackReceivesVerifiedRecordUnderStoreTransaction() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("transition-callback.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("transition")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = transitionPayload(issuer.public, successor.public)

        val committedSubject = store.withAuthorizedTransition(
            payload,
            sign(payload, issuer.private)
        ) { authorized ->
            assertEquals(1L, authorized.trustBundleVersion)
            authorized.record.subjectKeyId
        }

        assertEquals("successor-key", committedSubject)
    }

    @Test
    fun unauthorizedTransitionDoesNotInvokeStateCommitCallback() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("transition-callback-denied.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("manifest")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val payload = transitionPayload(
            issuer.public,
            successor.public,
            delegatedUsages = "manifest"
        )
        var callbackInvoked = false

        assertThrows(ModelManifestException::class.java) {
            store.withAuthorizedTransition(payload, sign(payload, issuer.private)) {
                callbackInvoked = true
            }
        }
        assertEquals(false, callbackInvoked)
    }

    @Test
    fun rejectsPayloadChangedAfterIssuerSignedIt() {
        val root = rsaKeyPair()
        val issuer = rsaKeyPair()
        val successor = rsaKeyPair()
        val store = store("changed-payload.json", root)
        val bytes = bundle(
            1L,
            JSONArray().put(entry("release-authority", issuer.public, listOf("transition")))
        )
        store.installSignedBundle(bytes, sign(bytes, root.private))
        val original = transitionPayload(issuer.public, successor.public)
        val signature = sign(original, issuer.private)
        val changed = original.toString(Charsets.US_ASCII)
            .replace("issuedAtEpochSeconds=1800000000", "issuedAtEpochSeconds=1800000001")
            .toByteArray(Charsets.US_ASCII)

        assertThrows(ModelManifestException::class.java) {
            store.verifyAuthorizedTransition(changed, signature)
        }
    }
}
