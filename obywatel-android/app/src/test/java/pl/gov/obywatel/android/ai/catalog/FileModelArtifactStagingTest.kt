// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class FileModelArtifactStagingTest {
    @get:Rule val folder = TemporaryFolder()
    private val model = stagingTestModel()

    @Test(timeout = 25_000)
    fun processDeathReleasesLockAndNextRecoveryRemovesOnlyItsOwnedPartial() {
        val root = folder.newFolder("models")
        val ready = File(folder.root, "writer-ready")
        val log = File(folder.root, "writer.log")
        // Gradle test workers can have a bootstrap-only java.class.path.
        val classLocations = listOf(
            FileModelStagingCrashFixture::class.java, FileModelArtifactStore::class.java,
            Unit::class.java, JSONObject::class.java, org.junit.Assert::class.java
        ).map { File(it.protectionDomain.codeSource.location.toURI()).absolutePath }
        val classpath = (System.getProperty("java.class.path").split(File.pathSeparator) + classLocations)
            .filter { it.isNotBlank() }.distinct().joinToString(File.pathSeparator)
        val process = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").absolutePath,
            "-cp", classpath, FileModelStagingCrashFixture::class.java.name,
            root.absolutePath, ready.absolutePath
        ).redirectErrorStream(true).redirectOutput(log).start()
        val executor = Executors.newSingleThreadExecutor()
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            while (!ready.exists() && process.isAlive && System.nanoTime() < deadline) Thread.sleep(10)
            assertTrue("Writer did not reach staging: " + log.readText(), ready.exists())
            val directory = File(root, model.id + "/" + model.version)
            val part = directory.listFiles()!!.single { it.name.endsWith(".part") }
            val owner = directory.listFiles()!!.single { it.name.endsWith(".owner") }
            assertTrue(part.length() > 0L)
            val legacy = File(directory, ".model-12345.part").apply { writeText("unclaimed") }
            val recoveryStarted = CountDownLatch(1)
            val recovering = executor.submit<File?> {
                recoveryStarted.countDown()
                FileModelArtifactStore(root).findManagedArtifact(model.id, model.version)
            }
            assertTrue(recoveryStarted.await(5, TimeUnit.SECONDS))
            assertThrows(TimeoutException::class.java) { recovering.get(150, TimeUnit.MILLISECONDS) }
            assertTrue(part.exists())
            assertTrue(owner.exists())

            process.destroyForcibly()
            assertTrue(process.waitFor(10, TimeUnit.SECONDS))
            // The waiting JVM acquires the OS lock released by process death.
            assertNull(recovering.get(5, TimeUnit.SECONDS))
            assertFalse(part.exists())
            assertFalse(owner.exists())
            assertEquals("unclaimed", legacy.readText())
            val restarted = FileModelArtifactStore(root)
            assertArrayEquals(stagingTestBytes, restarted.install(model, ByteArrayInputStream(stagingTestBytes)).readBytes())
        } finally {
            if (process.isAlive) process.destroyForcibly()
            process.waitFor(5, TimeUnit.SECONDS)
            executor.shutdownNow()
            executor.awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun publishedArtifactReadDoesNotCreateLocksOrCleanStaging() {
        val root = folder.newFolder("models")
        val directory = File(root, model.id + "/" + model.version).apply { mkdirs() }
        val owned = ownedStaging(directory)
        val otherDirectory = File(root, model.id + "/2.0").apply { mkdirs() }
        val other = ownedStaging(otherDirectory, version = "2.0")
        val published = File(directory, "model.bin").apply { writeBytes(stagingTestBytes) }
        val legacy = File(directory, ".model-12345.part").apply { writeText("legacy") }
        val unmarked = File(directory, ".model-" + UUID.randomUUID() + ".part").apply { writeText("foreign") }
        val afterRename = ownedStaging(directory).also { assertTrue(it.first.delete()) }

        val store = FileModelArtifactStore(root)
        assertEquals(published, store.requireInstalledArtifact(model.id, model.version, published.absolutePath))

        assertFalse(File(root, ".installation-locks").exists())
        assertTrue(owned.first.exists())
        assertTrue(owned.second.exists())
        assertTrue(afterRename.second.exists())
        assertArrayEquals(stagingTestBytes, published.readBytes())
        // Only a later explicit installation attempt cleans these owned entries;
        // it must still reject replacing the already published model.bin.
        assertThrows(IllegalStateException::class.java) {
            store.install(model, ByteArrayInputStream(stagingTestBytes))
        }

        assertFalse(owned.first.exists())
        assertFalse(owned.second.exists())
        assertFalse(afterRename.second.exists())
        assertArrayEquals(stagingTestBytes, published.readBytes())
        assertEquals("legacy", legacy.readText())
        assertEquals("foreign", unmarked.readText())
        assertTrue(other.first.exists())
        assertTrue(other.second.exists())
    }

    @Test
    fun integrityFailureCleansOnlyTheNewOwnedStagingFiles() {
        val cases = listOf(
            model.copy(sha256 = "0".repeat(64)) to stagingTestBytes,
            model to stagingTestBytes.copyOf(stagingTestBytes.size - 1)
        )
        cases.forEachIndexed { index, (descriptor, payload) ->
            val root = folder.newFolder("failed-model-" + index)
            val directory = File(root, model.id + "/" + model.version).apply { mkdirs() }
            val legacy = File(directory, ".model-12345.part").apply { writeText("legacy") }
            val foreign = File(directory, ".model-" + UUID.randomUUID() + ".part").apply { writeText("foreign") }

            assertThrows(ModelManifestException::class.java) {
                FileModelArtifactStore(root).install(descriptor, ByteArrayInputStream(payload))
            }

            assertEquals(setOf(legacy.name, foreign.name), directory.list()!!.toSet())
            assertEquals("legacy", legacy.readText())
            assertEquals("foreign", foreign.readText())
            assertFalse(File(directory, "model.bin").exists())
        }
    }

    @Test
    fun invalidOwnersAndSymlinksAreUntouchedAndDoNotBlockANewInstall() {
        val root = folder.newFolder("models")
        val directory = File(root, model.id + "/" + model.version).apply { mkdirs() }
        val wrongVersion = ownedStaging(directory, version = "9.0")
        val partialOwner = ownedStaging(directory).also { it.second.writeText("obywatel-model-staging-v1\n") }
        val outside = File(folder.root, "outside.bin").apply { writeText("outside") }
        val linkedPart = ownedStaging(directory).also {
            assertTrue(it.first.delete())
            Files.createSymbolicLink(it.first.toPath(), outside.toPath())
        }
        val linkedOwner = ownedStaging(directory).also {
            val target = File(folder.root, "outside.owner").apply { writeBytes(it.second.readBytes()) }
            assertTrue(it.second.delete())
            Files.createSymbolicLink(it.second.toPath(), target.toPath())
        }
        val nonRegularPart = ownedStaging(directory).also {
            assertTrue(it.first.delete())
            assertTrue(it.first.mkdir())
            File(it.first, "keep.txt").writeText("keep")
        }

        val artifact = FileModelArtifactStore(root).install(model, ByteArrayInputStream(stagingTestBytes))

        assertArrayEquals(stagingTestBytes, artifact.readBytes())
        listOf(wrongVersion, partialOwner, linkedPart, linkedOwner, nonRegularPart).forEach {
            assertTrue(Files.exists(it.first.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
            assertTrue(Files.exists(it.second.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
        }
        assertEquals("outside", outside.readText())
        assertEquals("keep", File(nonRegularPart.first, "keep.txt").readText())
        assertEquals("partial", linkedOwner.first.readText())
    }

    @Test(timeout = 10_000)
    fun recoveryInAnotherStoreWaitsForTheActiveInstaller() {
        val root = folder.newFolder("models")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val installing = executor.submit<File> {
                FileModelArtifactStore(root).install(model, PausedStagingInput(entered, release))
            }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val directory = File(root, model.id + "/" + model.version)
            val part = directory.listFiles()!!.single { it.name.endsWith(".part") }
            val recoveryStarted = CountDownLatch(1)
            val recovering = executor.submit<File?> {
                recoveryStarted.countDown()
                FileModelArtifactStore(root).findManagedArtifact(model.id, model.version)
            }
            assertTrue(recoveryStarted.await(5, TimeUnit.SECONDS))
            assertThrows(TimeoutException::class.java) { recovering.get(150, TimeUnit.MILLISECONDS) }
            assertTrue(part.exists())

            release.countDown()
            val installed = installing.get(5, TimeUnit.SECONDS)
            assertEquals(installed, recovering.get(5, TimeUnit.SECONDS))
            assertArrayEquals(stagingTestBytes, installed.readBytes())
            assertFalse(part.exists())
        } finally {
            release.countDown()
            executor.shutdownNow()
            executor.awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test(timeout = 10_000)
    fun interruptedWaiterExitsWithoutChangingTheActiveInstallOrItsLock() {
        val root = folder.newFolder("models")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val waiterStarted = CountDownLatch(1)
        val waiterThread = AtomicReference<Thread>()
        val interruptPreserved = AtomicBoolean(false)
        val executor = Executors.newFixedThreadPool(2)
        val input = object : ByteArrayInputStream(stagingTestBytes) {
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (available() < stagingTestBytes.size) {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS)) { "Installer was not released." }
                }
                return super.read(bytes, offset, length)
            }
        }
        try {
            val installing = executor.submit<File> { FileModelArtifactStore(root).install(model, input) }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val directory = File(root, model.id + "/" + model.version)
            val part = directory.listFiles()!!.single { it.name.endsWith(".part") }
            val owner = directory.listFiles()!!.single { it.name.endsWith(".owner") }
            val partBytes = part.readBytes()
            val ownerBytes = owner.readBytes()
            assertTrue(partBytes.isNotEmpty())
            val lock = File(root, ".installation-locks").listFiles()!!.single()
            val lockIdentity = Files.readAttributes(lock.toPath(), BasicFileAttributes::class.java).fileKey()
            val interrupted = executor.submit<Throwable?> {
                waiterThread.set(Thread.currentThread())
                waiterStarted.countDown()
                try {
                    FileModelArtifactStore(root).findManagedArtifact(model.id, model.version)
                    null
                } catch (failure: Exception) {
                    interruptPreserved.set(Thread.currentThread().isInterrupted)
                    failure
                }
            }
            assertTrue(waiterStarted.await(5, TimeUnit.SECONDS))
            assertThrows(TimeoutException::class.java) { interrupted.get(100, TimeUnit.MILLISECONDS) }
            waiterThread.get().interrupt()
            assertTrue(interrupted.get(1, TimeUnit.SECONDS) is InterruptedException)
            assertTrue(interruptPreserved.get())
            assertFalse(installing.isDone)
            assertArrayEquals(partBytes, part.readBytes())
            assertArrayEquals(ownerBytes, owner.readBytes())
            assertTrue(lock.isFile)
            if (lockIdentity != null) {
                assertEquals(lockIdentity, Files.readAttributes(lock.toPath(), BasicFileAttributes::class.java).fileKey())
            }
            // Cancellation cannot unlock the writer, nor prevent a normal retry.
            val retrying = executor.submit<File?> {
                FileModelArtifactStore(root).findManagedArtifact(model.id, model.version)
            }
            assertThrows(TimeoutException::class.java) { retrying.get(100, TimeUnit.MILLISECONDS) }
            release.countDown()
            val installed = installing.get(5, TimeUnit.SECONDS)
            assertEquals(installed, retrying.get(5, TimeUnit.SECONDS))
            assertArrayEquals(stagingTestBytes, installed.readBytes())
        } finally {
            release.countDown()
            executor.shutdownNow()
            executor.awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test(timeout = 10_000)
    fun removalInAnotherStoreWaitsAndNeverUnlinksTheSharedLock() {
        val root = folder.newFolder("models")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val installing = executor.submit<File> {
                FileModelArtifactStore(root).install(model, PausedStagingInput(entered, release))
            }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val lock = File(root, ".installation-locks").listFiles()!!.single()
            val lockIdentity = Files.readAttributes(lock.toPath(), BasicFileAttributes::class.java).fileKey()
            val removalStarted = CountDownLatch(1)
            val removing = executor.submit<Boolean> {
                removalStarted.countDown()
                FileModelArtifactStore(root).remove(model.id, model.version, isActive = false)
            }
            assertTrue(removalStarted.await(5, TimeUnit.SECONDS))
            assertThrows(TimeoutException::class.java) { removing.get(150, TimeUnit.MILLISECONDS) }

            release.countDown()
            installing.get(5, TimeUnit.SECONDS)
            assertTrue(removing.get(5, TimeUnit.SECONDS))
            assertFalse(File(root, model.id + "/" + model.version).exists())
            assertTrue(lock.isFile)
            FileModelArtifactStore(root).install(model, ByteArrayInputStream(stagingTestBytes))
            if (lockIdentity != null) {
                assertEquals(lockIdentity, Files.readAttributes(lock.toPath(), BasicFileAttributes::class.java).fileKey())
            }
            assertThrows(IllegalArgumentException::class.java) {
                FileModelArtifactStore(root).remove(model.id, model.version, isActive = true)
            }
            assertArrayEquals(stagingTestBytes, File(root, model.id + "/" + model.version + "/model.bin").readBytes())
        } finally {
            release.countDown()
            executor.shutdownNow()
            executor.awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun symlinkedLockDirectoryCannotAuthorizeAnyCleanup() {
        val root = folder.newFolder("models")
        val directory = File(root, model.id + "/" + model.version).apply { mkdirs() }
        val owned = ownedStaging(directory)
        val outside = folder.newFolder("outside-locks")
        val sentinel = File(outside, "keep").apply { writeText("outside") }
        Files.createSymbolicLink(File(root, ".installation-locks").toPath(), outside.toPath())

        assertThrows(ModelManifestException::class.java) {
            FileModelArtifactStore(root).findManagedArtifact(model.id, model.version)
        }

        assertTrue(owned.first.exists())
        assertTrue(owned.second.exists())
        assertEquals("outside", sentinel.readText())
        assertEquals(listOf("keep"), outside.list()!!.toList())
    }

    private fun ownedStaging(directory: File, version: String = model.version): Pair<File, File> {
        val uuid = UUID.randomUUID().toString()
        val part = File(directory, ".model-$uuid.part").apply { writeText("partial") }
        val owner = File(directory, ".model-$uuid.owner").apply {
            writeText("obywatel-model-staging-v1\n" + model.id + "\n" + version + "\n" + part.name + "\n")
        }
        return part to owner
    }
}

private val stagingTestBytes = ByteArray(32 * 1024) { (it % 251).toByte() }

private fun stagingTestModel(): AiModelDescriptor = AiModelDescriptor(
    "demo", "1.0", AiModelTask.LLM, "demo", setOf("pl"), "test-runtime", "GGUF",
    stagingTestBytes.size.toLong(),
    MessageDigest.getInstance("SHA-256").digest(stagingTestBytes).joinToString("") { "%02x".format(it) },
    null, emptySet(), "Apache-2.0", "https://models.example.org/model.gguf", emptySet()
)

private class PausedStagingInput(
    private val entered: CountDownLatch,
    private val release: CountDownLatch
) : ByteArrayInputStream(stagingTestBytes) {
    private var paused = false
    override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
        if (!paused) {
            paused = true
            entered.countDown()
            check(release.await(5, TimeUnit.SECONDS)) { "Installer was not released." }
        }
        return super.read(bytes, offset, length)
    }
}

/** Separate JVM so destroyForcibly genuinely bypasses the store's finally/catch. */
object FileModelStagingCrashFixture {
    @JvmStatic
    fun main(arguments: Array<String>) {
        val root = File(arguments[0])
        val ready = File(arguments[1])
        val source = object : ByteArrayInputStream(stagingTestBytes) {
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (available() < stagingTestBytes.size) {
                    ready.writeText("ready")
                    CountDownLatch(1).await()
                }
                return super.read(bytes, offset, length)
            }
        }
        FileModelArtifactStore(root).install(stagingTestModel(), source)
    }
}
