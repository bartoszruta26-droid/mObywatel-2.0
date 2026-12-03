// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.util.Collections
import java.util.LinkedHashSet

/**
 * A catalog that can be consumed by installation code only after its exact manifest
 * bytes have been verified by the current root-authenticated trust store.
 *
 * The constructor is private. Call [verify] with the detached signature and active
 * signing-key identifier; no API accepts an already parsed manifest as proof.
 */
class VerifiedAiModelCatalog private constructor(
    manifestBytes: ByteArray,
    private val signatureBase64: String,
    private val signingKeyId: String,
    private val trustStore: ModelManifestTrustStore,
    manifest: AiModelManifest,
    val provenance: ModelManifestProvenance
) : AiModelCatalog {
    private val signedManifestBytes = manifestBytes.copyOf()
    private val delegate = ManifestBackedAiModelCatalog(immutableManifestCopy(manifest))

    override fun list(task: AiModelTask?, language: String?): List<AiModelDescriptor> =
        Collections.unmodifiableList(delegate.list(task, language))

    override fun find(id: String, version: String): AiModelDescriptor? =
        delegate.find(id, version)

    /** Fail closed if the signing key or any part of the trust checkpoint has changed. */
    fun assertCurrent() {
        val current = trustStore.verifyManifestWithProvenance(
            signedManifestBytes,
            signatureBase64,
            signingKeyId
        )
        requireSameProvenance(current)
    }

    /**
     * Executes a short local state change while the trust store excludes keyring
     * updates. Do not perform network or large-file I/O inside [action].
     */
    internal fun <T> withCurrentProof(action: () -> T): T =
        trustStore.withVerifiedManifest(
            signedManifestBytes,
            signatureBase64,
            signingKeyId
        ) { current ->
            requireSameProvenance(current)
            action()
        }

    private fun immutableManifestCopy(source: AiModelManifest): AiModelManifest {
        val descriptors = source.models.map { descriptor ->
            descriptor.copy(
                languages = Collections.unmodifiableSet(LinkedHashSet(descriptor.languages)),
                requiredAbis = Collections.unmodifiableSet(LinkedHashSet(descriptor.requiredAbis)),
                capabilities = Collections.unmodifiableSet(LinkedHashSet(descriptor.capabilities))
            )
        }
        return AiModelManifest(
            schemaVersion = source.schemaVersion,
            models = Collections.unmodifiableList(descriptors)
        )
    }

    private fun requireSameProvenance(current: VerifiedModelManifest) {
        if (current.provenance != provenance) {
            throw ModelManifestException(
                "Dowód pochodzenia katalogu wygasł po zmianie manifestu albo magazynu zaufania."
            )
        }
    }

    companion object {
        /**
         * The sole construction path: verifies the detached signature through the
         * current trust store and captures the manifest and keyring digests.
         */
        fun verify(
            manifestBytes: ByteArray,
            signatureBase64: String,
            signingKeyId: String,
            trustStore: ModelManifestTrustStore
        ): VerifiedAiModelCatalog {
            val immutableBytes = manifestBytes.copyOf()
            val verified = trustStore.verifyManifestWithProvenance(
                immutableBytes,
                signatureBase64,
                signingKeyId
            )
            return VerifiedAiModelCatalog(
                manifestBytes = immutableBytes,
                signatureBase64 = signatureBase64,
                signingKeyId = signingKeyId,
                trustStore = trustStore,
                manifest = verified.manifest,
                provenance = verified.provenance
            )
        }
    }
}
