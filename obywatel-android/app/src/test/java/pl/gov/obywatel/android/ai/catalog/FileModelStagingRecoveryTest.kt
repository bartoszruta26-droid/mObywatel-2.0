// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class FileModelStagingRecoveryTest {
    @get:Rule val folder = TemporaryFolder()

    private fun version(root: File) = File(root, "staging-model/1.0")
    private fun payload(root: File) = File(version(root), ".model-owned-v1.part")
    private fun marker(root: File) = File(version(root), ".model-owned-v1.owner")
    private fun ownership() = "mObywatel-model-staging-v1\nstaging-model\n1.0\n"
    private fun install(root: File) = FileModelArtifactStore(root).install(
        StagingProcessWriter.model, ByteArrayInputStream(StagingProcessWriter.bytes)
    )

    private fun child(root: File, mode: String, ready: File): Process {
        // Gradle test workers may not include test/runtime classes in java.class.path.
        val locations = listOf(StagingProcessWriter::class.java, FileModelArtifactStore::class.java,
            kotlin.Unit::class.java, org.json.JSONObject::class.java)
            .map { File(it.protectionDomain.codeSource.location.toURI()).absolutePath }
        val classpath = (locations + System.getProperty("java.class.path"))
            .distinct().joinToString(File.pathSeparator)
        return ProcessBuilder(File(System.getProperty("java.home"), "bin/java").absolutePath,
            "-cp", classpath, StagingProcessWriter::class.java.name,
            root.absolutePath, mode, ready.absolutePath)
            .redirectErrorStream(true).redirectOutput(File(folder.root, "child-$mode.log")).start()
    }

    @Test
    fun activeOtherProcessIsProtectedAndKilledProcessStagingIsReclaimedOnRetry() {
        val root = folder.newFolder("models")
        val ready = File(folder.root, "ready")
        val process = child(root, "hold", ready)
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            while (!ready.exists() && process.isAlive && System.nanoTime() < deadline) Thread.sleep(10)
            assertTrue("Child writer did not reach staged payload", ready.exists())
            assertTrue(payload(root).isFile)
            assertEquals(8192L, payload(root).length())
            assertEquals(ownership(), marker(root).readText())

            assertThrows(IllegalStateException::class.java) { install(root) }
            assertThrows(IllegalStateException::class.java) {
                FileModelArtifactStore(root).remove("staging-model", "1.0", isActive = false)
            }
            assertEquals(8192L, payload(root).length())
            assertTrue(marker(root).isFile)
        } finally {
            process.destroyForcibly()
            assertTrue(process.waitFor(10, TimeUnit.SECONDS))
        }
        // The killed JVM cannot run finally. Only the next lock owner can reclaim it.
        assertTrue(payload(root).isFile)
        assertArrayEquals(StagingProcessWriter.bytes, install(root).readBytes())
        assertFalse(payload(root).exists())
        assertFalse(marker(root).exists())
    }

    @Test
    fun competingInstancesCannotDeleteStagingOrReleaseItsProcessLock() {
        val root = folder.newFolder("models")
        val reading = CountDownLatch(1)
        val release = CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        val input = object : ByteArrayInputStream(StagingProcessWriter.bytes) {
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (pos >= 8192) {
                    reading.countDown()
                    check(release.await(10, TimeUnit.SECONDS))
                }
                return super.read(bytes, offset, length)
            }
        }
        val installation = worker.submit<File> {
            FileModelArtifactStore(root).install(StagingProcessWriter.model, input)
        }
        try {
            assertTrue(reading.await(10, TimeUnit.SECONDS))
            assertThrows(IllegalStateException::class.java) { install(root) }
            assertThrows(IllegalStateException::class.java) {
                FileModelArtifactStore(root).remove("staging-model", "1.0", isActive = false)
            }
            // A rejected same-JVM operation must not close a second channel and
            // accidentally drop the active writer's process-scoped OS lock.
            val probe = child(root, "probe", File(folder.root, "unused"))
            try {
                assertTrue(probe.waitFor(10, TimeUnit.SECONDS))
                assertEquals(23, probe.exitValue())
            } finally {
                if (probe.isAlive) probe.destroyForcibly()
            }
            assertEquals(8192L, payload(root).length())
            release.countDown()
            assertArrayEquals(StagingProcessWriter.bytes, installation.get(10, TimeUnit.SECONDS).readBytes())
        } finally {
            release.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    @Test
    fun legacyAndForeignTemporaryFilesAreNeverAdopted() {
        val root = folder.newFolder("models")
        assertTrue(version(root).mkdirs())
        val legacy = File(version(root), ".model-123456789.part").apply { writeText("legacy") }
        val foreign = File(version(root), "foreign.part").apply { writeText("foreign") }
        assertArrayEquals(StagingProcessWriter.bytes, install(root).readBytes())
        assertEquals("legacy", legacy.readText())
        assertEquals("foreign", foreign.readText())
    }

    @Test
    fun interruptedMarkerPublicationCannotBlockRetry() {
        val root = folder.newFolder("models")
        assertTrue(version(root).mkdirs())
        // Snapshot after creating a unique marker temporary, before atomic publication.
        val interrupted = File(version(root), ".model-owner-4ac7a196-296e-4268-a5ca-3bc9c9b63176.tmp")
            .apply { writeText("mObywatel-model-") }
        assertArrayEquals(StagingProcessWriter.bytes, install(root).readBytes())
        assertEquals("mObywatel-model-", interrupted.readText())
        assertFalse(marker(root).exists())
    }

    @Test
    fun reservedPayloadWithoutValidOwnershipIsPreserved() {
        val root = folder.newFolder("models")
        assertTrue(version(root).mkdirs())
        payload(root).writeText("unknown owner")
        assertThrows(IllegalArgumentException::class.java) { install(root) }
        assertFalse(marker(root).exists())
        marker(root).writeText("mObywatel-model-staging-v1\nanother-model\n1.0\n")
        assertThrows(IllegalArgumentException::class.java) { install(root) }
        assertEquals("unknown owner", payload(root).readText())
        assertTrue(marker(root).readText().contains("another-model"))
    }

    @Test
    fun stagingAndOwnershipSymlinksNeverAuthorizeCleanup() {
        val root = folder.newFolder("models")
        assertTrue(version(root).mkdirs())
        val outside = File(folder.root, "outside").apply { writeText("preserved") }
        marker(root).writeText(ownership())
        Files.createSymbolicLink(payload(root).toPath(), outside.toPath())
        assertThrows(IllegalArgumentException::class.java) { install(root) }
        assertEquals("preserved", outside.readText())
        assertTrue(Files.isSymbolicLink(payload(root).toPath()))
        Files.delete(payload(root).toPath())
        Files.delete(marker(root).toPath())
        val outsideOwner = File(folder.root, "outside-owner").apply { writeText(ownership()) }
        Files.createSymbolicLink(marker(root).toPath(), outsideOwner.toPath())
        assertThrows(IllegalArgumentException::class.java) { install(root) }
        assertEquals(ownership(), outsideOwner.readText())
        assertTrue(Files.isSymbolicLink(marker(root).toPath()))
    }

    @Test
    fun markerOnlyRecoveryPreservesCommittedModelAndAllowsRetryBeforePayload() {
        val root = folder.newFolder("models")
        assertTrue(version(root).mkdirs())
        marker(root).writeText(ownership()) // Process stopped before creating the payload.
        val installed = install(root)
        assertArrayEquals(StagingProcessWriter.bytes, installed.readBytes())
        marker(root).writeText(ownership()) // Process stopped after atomic rename.
        assertThrows(IllegalStateException::class.java) { install(root) }
        assertArrayEquals(StagingProcessWriter.bytes, installed.readBytes())
        assertFalse(marker(root).exists())
    }

    @Test
    fun symlinkAtPersistentLockPathIsRejectedWithoutTouchingItsTarget() {
        val root = folder.newFolder("models")
        val modelDirectory = File(root, "staging-model").apply { mkdirs() }
        val outside = File(folder.root, "outside-lock").apply { writeText("preserved") }
        val lock = File(modelDirectory, ".model-install-1.0.lock")
        Files.createSymbolicLink(lock.toPath(), outside.toPath())
        assertThrows(java.io.IOException::class.java) { install(root) }
        assertEquals("preserved", outside.readText())
        assertTrue(Files.isSymbolicLink(lock.toPath()))
    }
}

/** Real process fixture: the parent can terminate it without running finally. */
object StagingProcessWriter {
    val bytes = ByteArray(16 * 1024) { (it % 251).toByte() }
    val model = AiModelDescriptor(
        id = "staging-model", version = "1.0", task = AiModelTask.LLM,
        displayName = "Staging fixture", languages = setOf("pl"), runtimeId = "llama.cpp",
        artifactFormat = "GGUF", artifactSizeBytes = bytes.size.toLong(),
        sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) },
        minimumRamBytes = null, requiredAbis = emptySet(), licenseId = "Apache-2.0",
        sourceUri = "https://example.invalid/model", capabilities = emptySet()
    )

    @JvmStatic fun main(args: Array<String>) {
        val root = File(args[0])
        if (args[1] == "probe") {
            try {
                FileModelArtifactStore(root).install(model, ByteArrayInputStream(bytes))
            } catch (_: IllegalStateException) {
                System.exit(23)
            }
            return
        }
        val input = object : ByteArrayInputStream(bytes) {
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (pos >= 8192) {
                    File(args[2]).writeText("ready")
                    check(System.`in`.read() >= 0) // Parent holds stdin open until forceful termination.
                }
                return super.read(bytes, offset, length)
            }
        }
        FileModelArtifactStore(root).install(model, input)
    }
}
