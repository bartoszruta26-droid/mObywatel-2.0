// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class InstalledModelMaintenanceTest {
    @get:Rule val folder = TemporaryFolder()
    private val bytes = "verified model payload".toByteArray()
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }

    private data class Fixture(
        val registryFile: File,
        val registry: FileInstalledModelRegistry,
        val store: FileModelArtifactStore,
        val maintenance: InstalledModelMaintenance
    )

    private fun fixture(): Fixture {
        val modelDirectory = File(folder.root, "ai-models")
        val registryFile = File(modelDirectory, "installed-models.json")
        return Fixture(
            registryFile,
            FileInstalledModelRegistry(registryFile),
            FileModelArtifactStore(File(modelDirectory, "artifacts")),
            FileInstalledModelMaintenance.forAppFiles(folder.root)
        )
    }

    private fun install(f: Fixture, id: String = "demo", version: String = "1.0"): InstalledModelRecord {
        val model = AiModelDescriptor(
            id, version, AiModelTask.LLM, id, setOf("pl"), "test-runtime", "GGUF",
            bytes.size.toLong(), sha, null, emptySet(), "Apache-2.0",
            "https://models.example.org/model.gguf", emptySet()
        )
        val artifact = f.store.install(model, ByteArrayInputStream(bytes))
        return InstalledModelRecord(id, version, artifact.absolutePath, sha, 123L, AiModelTask.LLM)
            .also(f.registry::upsert)
    }

    @Test
    fun removesOnlyRequestedInactiveVersionAndKeepsOtherInstallations() {
        val f = fixture()
        val first = install(f)
        val second = install(f, version = "2.0")
        val unrelated = install(f, id = "unrelated")
        f.registry.setActive(second.id, second.version)

        assertTrue(f.maintenance.remove(first.id, first.version))

        assertFalse(File(first.artifactPath).parentFile!!.exists())
        assertArrayEquals(bytes, File(second.artifactPath).readBytes())
        assertArrayEquals(bytes, File(unrelated.artifactPath).readBytes())
        assertEquals(setOf(second.copy(active = true), unrelated), f.maintenance.installed().toSet())
    }

    @Test
    fun rejectsModelActivatedAfterTheListWasDisplayed() {
        val f = fixture()
        val record = install(f)
        assertFalse(f.maintenance.installed().single().active)
        f.registry.setActive(record.id, record.version)
        val registryBefore = f.registryFile.readBytes()

        assertThrows(IllegalArgumentException::class.java) {
            f.maintenance.remove(record.id, record.version)
        }

        assertArrayEquals(registryBefore, f.registryFile.readBytes())
        assertArrayEquals(bytes, File(record.artifactPath).readBytes())
    }

    @Test
    fun missingDirectoryClearsOnlyItsInactiveRecordAndRepeatedRemovalIsIdempotent() {
        val f = fixture()
        val missing = install(f)
        val remaining = install(f, version = "2.0")
        assertTrue(File(missing.artifactPath).parentFile!!.deleteRecursively())

        assertTrue(f.maintenance.remove(missing.id, missing.version))
        assertEquals(listOf(remaining), f.maintenance.installed())
        val registryBefore = f.registryFile.readBytes()
        assertFalse(f.maintenance.remove(missing.id, missing.version))
        assertArrayEquals(registryBefore, f.registryFile.readBytes())
        assertArrayEquals(bytes, File(remaining.artifactPath).readBytes())
    }

    @Test
    fun foreignRecordPathNeverAuthorizesDeletingEitherFileOrRegistryEntry() {
        val f = fixture()
        val record = install(f)
        val outside = File(folder.newFolder("outside"), "model.bin").apply { writeBytes(bytes) }
        f.registry.upsert(record.copy(artifactPath = outside.absolutePath))
        val registryBefore = f.registryFile.readBytes()

        assertThrows(ModelManifestException::class.java) {
            f.maintenance.remove(record.id, record.version)
        }

        assertArrayEquals(registryBefore, f.registryFile.readBytes())
        assertArrayEquals(bytes, outside.readBytes())
        assertArrayEquals(bytes, File(record.artifactPath).readBytes())
    }

    @Test
    fun deletionFailurePreservesRegistryEntryAndOtherVersion() {
        val f = fixture()
        val record = install(f)
        val remaining = install(f, version = "2.0")
        val directory = File(record.artifactPath).parentFile!!
        val displaced = File(directory.parentFile, "preserved-version")
        assertTrue(directory.renameTo(displaced))
        directory.writeText("not a directory")
        val registryBefore = f.registryFile.readBytes()

        assertThrows(IllegalArgumentException::class.java) {
            f.maintenance.remove(record.id, record.version)
        }

        assertArrayEquals(registryBefore, f.registryFile.readBytes())
        assertEquals("not a directory", directory.readText())
        assertArrayEquals(bytes, File(displaced, "model.bin").readBytes())
        assertArrayEquals(bytes, File(remaining.artifactPath).readBytes())
    }

    @Test
    fun missingArtifactRootClearsInactiveRecord() {
        val f = fixture()
        val record = install(f)
        val root = File(record.artifactPath).parentFile!!.parentFile!!.parentFile!!
        assertTrue(root.deleteRecursively())
        assertTrue(f.maintenance.remove(record.id, record.version))
        assertTrue(f.maintenance.installed().isEmpty())
    }

    @Test
    fun nonDirectoryArtifactRootPreservesRegistryAndFiles() {
        val f = fixture()
        val record = install(f)
        val root = File(record.artifactPath).parentFile!!.parentFile!!.parentFile!!
        val displaced = File(root.parentFile, "preserved-artifacts")
        assertTrue(root.renameTo(displaced))
        root.writeText("not a directory")
        val before = f.registryFile.readBytes()

        assertThrows(IllegalArgumentException::class.java) {
            f.maintenance.remove(record.id, record.version)
        }

        assertArrayEquals(before, f.registryFile.readBytes())
        assertEquals("not a directory", root.readText())
        assertArrayEquals(bytes, File(displaced, "${record.id}/${record.version}/model.bin").readBytes())
    }

    @Test
    fun damagedInactiveArtifactCanStillBeRemoved() {
        val f = fixture()
        val record = install(f)
        File(record.artifactPath).writeBytes(byteArrayOf())

        assertTrue(f.maintenance.remove(record.id, record.version))

        assertFalse(File(record.artifactPath).parentFile!!.exists())
        assertTrue(f.maintenance.installed().isEmpty())
    }

    @Test
    fun separateRegistryInstancesSerializeActivationWithRemoval() {
        val f = fixture()
        val record = install(f)
        // A lexical alias must still share the same registry transaction.
        val secondRegistry = FileInstalledModelRegistry(
            File(f.registryFile.parentFile, "./${f.registryFile.name}")
        )
        val maintenance = FileInstalledModelMaintenance(secondRegistry, f.store)
        val started = CountDownLatch(1)
        val entered = CountDownLatch(1)
        val failure = AtomicReference<Throwable?>()
        val remover = Thread {
            started.countDown()
            try {
                secondRegistry.withExclusiveAccess {
                    entered.countDown()
                    maintenance.remove(record.id, record.version)
                }
            } catch (problem: Throwable) {
                failure.set(problem)
            }
        }
        try {
            f.registry.withExclusiveAccess {
                remover.start()
                assertTrue(started.await(5, TimeUnit.SECONDS))
                assertFalse("Removal must wait for the other registry transaction",
                    entered.await(200, TimeUnit.MILLISECONDS))
                f.registry.setActive(record.id, record.version)
            }
            remover.join(5_000)
            assertFalse("Removal did not finish", remover.isAlive)
            assertTrue(failure.get() is IllegalArgumentException)
            assertTrue(f.registry.list().single().active)
            assertArrayEquals(bytes, File(record.artifactPath).readBytes())
        } finally {
            remover.join(5_000)
        }
    }
}
