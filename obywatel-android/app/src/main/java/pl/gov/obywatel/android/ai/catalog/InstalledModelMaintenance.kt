// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.io.File

/** Local maintenance grants no authority to install or activate a model.
 * Call from an IO dispatcher: registry and artifact operations access disk. */
interface InstalledModelMaintenance {
    fun installed(): List<InstalledModelRecord>
    fun deactivate(modelId: String, version: String): Boolean
    fun remove(modelId: String, version: String): Boolean
}

class FileInstalledModelMaintenance(
    private val registry: FileInstalledModelRegistry,
    private val artifactStore: FileModelArtifactStore
) : InstalledModelMaintenance {
    override fun installed(): List<InstalledModelRecord> = registry.list()

    override fun deactivate(modelId: String, version: String): Boolean = registry.withModelOperation(modelId, version) {
        registry.deactivate(modelId, version)
    }

    override fun remove(modelId: String, version: String): Boolean = registry.withModelOperation(modelId, version) {
        registry.withExclusiveAccess {
            val record = registry.list().singleOrNull { it.id == modelId && it.version == version }
                ?: return@withExclusiveAccess false
            // The confirmation dialog may have been opened before this model was
            // selected. Re-read under the same monitor used by setActive/upsert.
            require(!record.active) { "Nie można usunąć aktywnego modelu. Najpierw go dezaktywuj albo wybierz inny model." }
            artifactStore.requireManagedArtifactPath(modelId, version, record.artifactPath)
            // Missing files can be the result of an interrupted removal. A real
            // deletion error propagates before the registry entry is removed.
            artifactStore.remove(modelId, version, isActive = false)
            registry.remove(modelId, version)
            true
        }
    }

    companion object {
        /** The catalog's existing registry remains at ai-models/installed-models.json. */
        fun forAppFiles(appFilesDirectory: File): FileInstalledModelMaintenance {
            val directory = File(appFilesDirectory, "ai-models")
            return FileInstalledModelMaintenance(
                FileInstalledModelRegistry(File(directory, "installed-models.json")),
                FileModelArtifactStore(File(directory, "artifacts"))
            )
        }
    }
}
