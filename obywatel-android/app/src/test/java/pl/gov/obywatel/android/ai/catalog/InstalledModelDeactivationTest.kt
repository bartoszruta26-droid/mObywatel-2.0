// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class InstalledModelDeactivationTest {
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

    private fun install(
        f: Fixture,
        id: String = "demo",
        version: String = "1.0",
        task: AiModelTask = AiModelTask.LLM
    ): InstalledModelRecord {
        val model = AiModelDescriptor(
            id, version, task, id, setOf("pl"), "test-runtime", "GGUF",
            bytes.size.toLong(), sha, null, emptySet(), "Apache-2.0",
            "https://models.example.org/model.gguf", emptySet()
        )
        val artifact = f.store.install(model, ByteArrayInputStream(bytes))
        return InstalledModelRecord(id, version, artifact.absolutePath, sha, 123L, task)
            .also(f.registry::upsert)
    }

    @Test
    fun persistsOnlyExactVersionsDeactivationAndPreservesOtherTasksAndArtifacts() {
        val f = fixture()
        val selected = install(f)
        install(f, version = "2.0")
        install(f, id = "other-language-model")
        val speechRecognition = install(f, id = "recognition", task = AiModelTask.ASR)
        val speechSynthesis = install(f, id = "synthesis", task = AiModelTask.TTS)
        f.registry.setActive(selected.id, selected.version)
        f.registry.setActive(speechRecognition.id, speechRecognition.version)
        f.registry.setActive(speechSynthesis.id, speechSynthesis.version)
        val before = f.registry.list()

        assertTrue(f.maintenance.deactivate(selected.id, selected.version))

        val expected = before.map { record ->
            if (record.id == selected.id && record.version == selected.version) {
                record.copy(active = false)
            } else record
        }
        assertEquals(expected, FileInstalledModelRegistry(f.registryFile).list())
        before.forEach { assertArrayEquals(bytes, File(it.artifactPath).readBytes()) }
    }

    @Test
    fun missingInactiveAndStaleSelectionsDoNotWriteOrDeactivateAReplacement() {
        val f = fixture()
        assertFalse(f.maintenance.deactivate("missing", "1.0"))
        assertFalse(f.registryFile.exists())
        assertFalse(f.registryFile.parentFile!!.exists())

        val staleSelection = install(f)
        val replacement = install(f, version = "2.0")
        f.registry.setActive(staleSelection.id, staleSelection.version)
        // A user selected a different version after the old confirmation opened.
        f.registry.setActive(replacement.id, replacement.version)
        val before = f.registryFile.readBytes()
        Files.setLastModifiedTime(f.registryFile.toPath(), FileTime.fromMillis(1_234_000L))
        val modifiedBefore = Files.getLastModifiedTime(f.registryFile.toPath())

        assertFalse(f.maintenance.deactivate(staleSelection.id, staleSelection.version))
        assertFalse(f.maintenance.deactivate("missing", replacement.version))
        assertFalse(f.maintenance.deactivate(replacement.id, "missing-version"))
        assertFalse(f.maintenance.deactivate(staleSelection.id, staleSelection.version))

        assertArrayEquals(before, f.registryFile.readBytes())
        assertEquals(modifiedBefore, Files.getLastModifiedTime(f.registryFile.toPath()))
        assertEquals(listOf(staleSelection, replacement.copy(active = true)), f.registry.list())
    }

    @Test
    fun missingArtifactCanBeDeactivatedThenRemovedInSeparateOperations() {
        val f = fixture()
        val record = install(f)
        f.registry.setActive(record.id, record.version)
        assertTrue(File(record.artifactPath).parentFile!!.deleteRecursively())

        assertThrows(IllegalArgumentException::class.java) {
            f.maintenance.remove(record.id, record.version)
        }
        assertTrue(f.maintenance.deactivate(record.id, record.version))
        assertEquals(listOf(record), f.registry.list())
        assertFalse(File(record.artifactPath).exists())
        assertTrue(f.maintenance.remove(record.id, record.version))
        assertTrue(f.registry.list().isEmpty())
        assertFalse(f.maintenance.remove(record.id, record.version))
    }

    @Test
    fun waitsForSameVersionLifecycleBeforeTakingTheRegistryMonitor() {
        val f = fixture()
        val record = install(f)
        f.registry.setActive(record.id, record.version)
        val alias = FileInstalledModelRegistry(File(f.registryFile.parentFile, "./${f.registryFile.name}"))
        val maintenance = FileInstalledModelMaintenance(alias, f.store)
        val started = CountDownLatch(1)
        val result = AtomicReference<Result<Boolean>?>()
        val readerFinished = CountDownLatch(1)
        val readerResult = AtomicReference<Result<List<InstalledModelRecord>>?>()
        val deactivator = Thread {
            started.countDown()
            result.set(runCatching { maintenance.deactivate(record.id, record.version) })
        }.apply { isDaemon = true }
        val reader = Thread {
            try {
                readerResult.set(runCatching { f.registry.list() })
            } finally {
                readerFinished.countDown()
            }
        }.apply { isDaemon = true }
        try {
            f.registry.withModelOperation(record.id, record.version) {
                deactivator.start()
                assertTrue(started.await(5, TimeUnit.SECONDS))
                awaitLifecycleWait(deactivator)
                // A waiting lifecycle operation must not hold the registry
                // monitor needed by the operation that currently owns the guard.
                reader.start()
                assertTrue("Registry reads blocked behind a lifecycle waiter",
                    readerFinished.await(5, TimeUnit.SECONDS))
                assertEquals(listOf(record.copy(active = true)), checkNotNull(readerResult.get()).getOrThrow())
            }
            deactivator.join(5_000)
            assertFalse("Deactivation did not finish", deactivator.isAlive)
            assertTrue(checkNotNull(result.get()).getOrThrow())
            assertEquals(listOf(record), f.registry.list())
            assertArrayEquals(bytes, File(record.artifactPath).readBytes())
        } finally {
            if (deactivator.isAlive) deactivator.interrupt()
            deactivator.join(5_000)
            if (reader.isAlive) reader.interrupt()
            reader.join(5_000)
        }
    }

    private fun awaitLifecycleWait(thread: Thread) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (System.nanoTime() < deadline) {
            if (thread.state == Thread.State.WAITING && thread.stackTrace.any {
                    it.className == "java.util.concurrent.locks.ReentrantLock" &&
                        it.methodName == "lockInterruptibly"
                }) return
            if (!thread.isAlive) throw AssertionError("Deactivation bypassed the lifecycle guard")
            Thread.sleep(1)
        }
        throw AssertionError("Deactivation did not wait for the lifecycle guard")
    }
}
