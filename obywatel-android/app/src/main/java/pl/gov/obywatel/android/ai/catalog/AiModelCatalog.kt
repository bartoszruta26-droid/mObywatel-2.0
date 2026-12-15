// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** A model task is independent from the runtime that happens to execute it. */
enum class AiModelTask { LLM, ASR, TTS, IMAGE, ANIMATION, EMBEDDING }

data class AiModelDescriptor(
    val id: String,
    val version: String,
    val task: AiModelTask,
    val displayName: String,
    val languages: Set<String>,
    val runtimeId: String,
    val artifactFormat: String,
    val artifactSizeBytes: Long,
    val sha256: String,
    val minimumRamBytes: Long?,
    val requiredAbis: Set<String>,
    val licenseId: String,
    val sourceUri: String,
    val capabilities: Set<String>
)

data class AiModelManifest(
    val schemaVersion: Int,
    val models: List<AiModelDescriptor>,
    val revision: Long? = null
)

class ModelManifestException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

/** Read-only catalog contract; UI and use cases do not depend on a concrete runtime. */
interface AiModelCatalog {
    fun list(task: AiModelTask? = null, language: String? = null): List<AiModelDescriptor>
    fun find(id: String, version: String): AiModelDescriptor?
}

class ManifestBackedAiModelCatalog(manifest: AiModelManifest) : AiModelCatalog {
    private val entries = manifest.models.associateBy { it.id to it.version }

    init {
        require(entries.size == manifest.models.size) { "Manifest zawiera powtórzone identyfikatory modeli." }
    }

    override fun list(task: AiModelTask?, language: String?): List<AiModelDescriptor> =
        entries.values
            .asSequence()
            .filter { task == null || it.task == task }
            .filter { language.isNullOrBlank() || language in it.languages }
            .sortedWith(compareBy<AiModelDescriptor> { it.task.name }
                .thenBy { it.displayName.lowercase(Locale.ROOT) }
                .thenBy { it.id }
                .thenBy { it.version })
            .toList()

    override fun find(id: String, version: String): AiModelDescriptor? = entries[id to version]
}

data class DeviceModelProfile(
    val supportedAbis: Set<String>,
    val availableRamBytes: Long,
    val availableStorageBytes: Long
)

data class ModelCompatibility(
    val compatible: Boolean,
    val reasons: List<String>
)

/** Conservative device gate; a runtime adapter may add stricter checks. */
object ModelCompatibilityChecker {
    /** Installation requires free space for the artifact that will be written. */
    fun check(model: AiModelDescriptor, device: DeviceModelProfile): ModelCompatibility =
        checkRequirements(model, device, requiresArtifactStorage = true)

    /** The verified artifact already occupies disk space. Runtime-specific cache
     * or scratch-space requirements remain the responsibility of the runtime. */
    fun checkForActivation(model: AiModelDescriptor, device: DeviceModelProfile): ModelCompatibility =
        checkRequirements(model, device, requiresArtifactStorage = false)

    private fun checkRequirements(
        model: AiModelDescriptor,
        device: DeviceModelProfile,
        requiresArtifactStorage: Boolean
    ): ModelCompatibility {
        val reasons = buildList {
            if (model.requiredAbis.isNotEmpty() &&
                model.requiredAbis.none { it in device.supportedAbis }) {
                add("Brak zgodnego ABI urządzenia.")
            }
            val requiredRam = model.minimumRamBytes
            if (requiredRam != null && device.availableRamBytes < requiredRam) {
                add("Za mało dostępnej pamięci RAM.")
            }
            if (requiresArtifactStorage && device.availableStorageBytes < model.artifactSizeBytes) {
                add("Za mało wolnego miejsca na artefakt modelu.")
            }
        }
        return ModelCompatibility(reasons.isEmpty(), reasons)
    }
}


/**
 * Strict parser for a small, data-only model manifest.
 *
 * The parser deliberately does not download artifacts, resolve URLs or execute
 * code. A manifest is untrusted input until its source and signature are checked.
 */
object AiModelManifestParser {
    const val CURRENT_SCHEMA_VERSION = 1
    const val MAX_MANIFEST_BYTES = 2 * 1024 * 1024
    const val MAX_MODELS = 1_000
    const val MAX_ARTIFACT_BYTES = 20L * 1024 * 1024 * 1024

    fun parse(json: String): AiModelManifest {
        if (json.length > MAX_MANIFEST_BYTES) {
            throw ModelManifestException("Manifest przekracza limit 2 MiB.")
        }
        return parse(json.toByteArray(Charsets.UTF_8))
    }

    fun parse(bytes: ByteArray): AiModelManifest {
        try {
            val root = StrictJsonObjectDecoder.decodeObject(bytes, MAX_MANIFEST_BYTES, "manifest modeli")
            val schemaVersion = root.integer("schemaVersion")
            if (schemaVersion != CURRENT_SCHEMA_VERSION.toLong()) {
                throw ModelManifestException("Nieobsługiwana wersja manifestu: $schemaVersion.")
            }
            val revision = if (root.has("revision")) root.integer("revision").also {
                if (it <= 0L) throw ModelManifestException("Rewizja manifestu musi być dodatnia.")
            } else null
            val entries = root.getJSONArray("models")
            if (entries.length() > MAX_MODELS) {
                throw ModelManifestException("Manifest zawiera zbyt wiele modeli.")
            }
            val models = ArrayList<AiModelDescriptor>(entries.length())
            val identities = HashSet<String>()
            for (index in 0 until entries.length()) {
                val descriptor = parseDescriptor(entries.getJSONObject(index))
                val identity = "${descriptor.id}:${descriptor.version}"
                if (!identities.add(identity)) {
                    throw ModelManifestException("Powtórzony model: $identity.")
                }
                models += descriptor
            }
            return AiModelManifest(CURRENT_SCHEMA_VERSION, models, revision)
        } catch (failure: ModelManifestException) {
            throw failure
        } catch (failure: JSONException) {
            throw ModelManifestException("Nieprawidłowa struktura manifestu: ${failure.message}", failure)
        } catch (failure: RuntimeException) {
            throw ModelManifestException("Nieprawidłowy manifest modelu: ${failure.message}", failure)
        }
    }

    private fun parseDescriptor(json: JSONObject): AiModelDescriptor {
        val id = json.requiredString("id")
        val version = json.requiredString("version")
        val task = runCatching {
            AiModelTask.valueOf(json.requiredString("task").uppercase(Locale.ROOT))
        }.getOrElse { throw ModelManifestException("Nieznane zadanie modelu.") }
        val size = json.integer("artifactSizeBytes")
        if (size <= 0L || size > MAX_ARTIFACT_BYTES) {
            throw ModelManifestException("Nieprawidłowy rozmiar artefaktu.")
        }
        val ram = if (json.isNull("minimumRamBytes") || !json.has("minimumRamBytes")) null
            else json.integer("minimumRamBytes").also {
                if (it <= 0L) throw ModelManifestException("minimumRamBytes musi być dodatnie.")
            }
        val sha = json.requiredString("sha256").lowercase(Locale.ROOT)
        if (!SHA256_PATTERN.matches(sha)) {
            throw ModelManifestException("SHA-256 musi zawierać dokładnie 64 znaki szesnastkowe.")
        }
        val source = json.requiredString("sourceUri")
        val uri = runCatching { URI(source) }.getOrElse {
            throw ModelManifestException("Nieprawidłowy adres źródła modelu.")
        }
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            uri.host.isNullOrBlank() || uri.userInfo != null || uri.fragment != null) {
            throw ModelManifestException("Źródło modelu musi być adresem HTTPS bez danych logowania i fragmentu.")
        }
        val licenseId = json.requiredString("licenseId")
        if (!LICENSE_PATTERN.matches(licenseId)) {
            throw ModelManifestException("Nieprawidłowy identyfikator licencji.")
        }
        return AiModelDescriptor(
            id = id.also { requireSafeSegment(it, "id") },
            version = version.also { requireSafeSegment(it, "version") },
            task = task,
            displayName = json.requiredString("displayName"),
            languages = json.stringSet("languages"),
            runtimeId = json.requiredString("runtimeId"),
            artifactFormat = json.requiredString("artifactFormat"),
            artifactSizeBytes = size,
            sha256 = sha,
            minimumRamBytes = ram,
            requiredAbis = json.stringSet("requiredAbis"),
            licenseId = licenseId,
            sourceUri = uri.toASCIIString(),
            capabilities = json.stringSet("capabilities")
        )
    }

    private fun JSONObject.integer(key: String): Long =
        (opt(key) as? Number)?.toString()?.toLongOrNull()
            ?: throw ModelManifestException("Pole '$key' wymaga całkowitej liczby JSON.")

    private fun JSONObject.requiredString(key: String): String {
        val value = (opt(key) as? String)?.trim().orEmpty()
        if (value.isEmpty() || value.length > 512) {
            throw ModelManifestException("Pole '$key' jest puste lub przekracza limit.")
        }
        return value
    }

    private fun JSONObject.stringSet(key: String): Set<String> {
        if (!has(key)) return emptySet()
        val array = optJSONArray(key) ?: throw ModelManifestException("Pole '$key' wymaga tablicy.")
        if (array.length() > 128) throw ModelManifestException("Pole '$key' zawiera zbyt wiele elementów.")
        return buildSet {
            for (index in 0 until array.length()) {
                val value = (array.opt(index) as? String)?.trim().orEmpty()
                if (value.isEmpty() || value.length > 128) {
                    throw ModelManifestException("Nieprawidłowy element pola '$key'.")
                }
                add(value)
            }
        }
    }

    private fun requireSafeSegment(value: String, field: String) {
        if (!SEGMENT_PATTERN.matches(value) || value == "." || value == "..") {
            throw ModelManifestException("Pole '$field' zawiera niedozwolone znaki.")
        }
    }

    private val SHA256_PATTERN = Regex("^[0-9a-fA-F]{64}$")
    private val LICENSE_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9.+-]{0,127}$")
    private val SEGMENT_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._+-]{0,127}$")
}

/** Streams an artifact once, enforcing both the declared and configured size. */
data class ArtifactVerification(
    val bytesRead: Long,
    val sha256: String,
    val matchesExpectedDigest: Boolean
)

object ModelIntegrityVerifier {
    fun verify(
        input: InputStream,
        expectedSizeBytes: Long,
        expectedSha256: String,
        maximumBytes: Long = AiModelManifestParser.MAX_ARTIFACT_BYTES
    ): ArtifactVerification {
        require(expectedSizeBytes > 0L) { "Oczekiwany rozmiar musi być dodatni." }
        require(maximumBytes > 0L && expectedSizeBytes <= maximumBytes) {
            "Artefakt przekracza skonfigurowany limit."
        }
        require(Regex("^[0-9a-fA-F]{64}$").matches(expectedSha256)) {
            "Nieprawidłowy oczekiwany SHA-256."
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        input.use { stream ->
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                total += count
                if (total > maximumBytes || total > expectedSizeBytes) {
                    throw ModelManifestException("Rzeczywisty rozmiar artefaktu przekracza limit.")
                }
                digest.update(buffer, 0, count)
            }
        }
        if (total != expectedSizeBytes) {
            throw ModelManifestException("Rozmiar artefaktu nie zgadza się z manifestem.")
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        return ArtifactVerification(total, actual, actual.equals(expectedSha256, ignoreCase = true))
    }
}

enum class ModelInstallState {
    AVAILABLE, QUEUED, DOWNLOADING, PAUSED, VERIFYING,
    CHECKING_COMPATIBILITY, INSTALLED, ACTIVE, FAILED, REMOVAL_PENDING
}

/** Explicit transition graph prevents accidental activation of unverified files. */
object ModelInstallStateMachine {
    private val transitions = mapOf(
        ModelInstallState.AVAILABLE to setOf(ModelInstallState.QUEUED),
        // Recovery skips downloading, but never verification or compatibility.
        ModelInstallState.QUEUED to setOf(ModelInstallState.DOWNLOADING, ModelInstallState.VERIFYING, ModelInstallState.AVAILABLE, ModelInstallState.FAILED),
        ModelInstallState.DOWNLOADING to setOf(ModelInstallState.PAUSED, ModelInstallState.VERIFYING, ModelInstallState.FAILED),
        ModelInstallState.PAUSED to setOf(ModelInstallState.DOWNLOADING, ModelInstallState.AVAILABLE, ModelInstallState.FAILED),
        ModelInstallState.VERIFYING to setOf(ModelInstallState.CHECKING_COMPATIBILITY, ModelInstallState.FAILED),
        ModelInstallState.CHECKING_COMPATIBILITY to setOf(ModelInstallState.INSTALLED, ModelInstallState.FAILED),
        ModelInstallState.INSTALLED to setOf(ModelInstallState.ACTIVE, ModelInstallState.REMOVAL_PENDING),
        ModelInstallState.ACTIVE to setOf(ModelInstallState.INSTALLED, ModelInstallState.REMOVAL_PENDING),
        ModelInstallState.FAILED to setOf(ModelInstallState.QUEUED, ModelInstallState.AVAILABLE),
        ModelInstallState.REMOVAL_PENDING to setOf(ModelInstallState.INSTALLED, ModelInstallState.ACTIVE)
    )

    fun canTransition(from: ModelInstallState, to: ModelInstallState): Boolean =
        to in transitions[from].orEmpty()

    fun transition(from: ModelInstallState, to: ModelInstallState): ModelInstallState {
        require(canTransition(from, to)) { "Niedozwolona zmiana stanu modelu: $from → $to." }
        return to
    }
}

/**
 * Stores verified model artifacts outside the APK-managed resources.
 * Installation is staged in the target directory and atomically renamed.
 * Existing versions are never silently overwritten.
 */
class FileModelArtifactStore(private val rootDirectory: File) {
    @Synchronized
    fun install(
        model: AiModelDescriptor,
        input: InputStream,
        maximumBytes: Long = AiModelManifestParser.MAX_ARTIFACT_BYTES
    ): File {
        requireSafeId(model.id)
        requireSafeId(model.version)
        require(model.artifactSizeBytes <= maximumBytes) { "Artefakt przekracza limit instalacji." }

        if (!rootDirectory.exists() && !rootDirectory.mkdirs() && !rootDirectory.isDirectory) {
            throw IllegalStateException("Nie można utworzyć katalogu modeli.")
        }
        return withVersionLock(model.id, model.version) { root ->
            val versionDirectory = versionDirectory(root, model.id, model.version, create = true)
            cleanupOwnedStaging(versionDirectory, model.id, model.version)
            val destination = File(versionDirectory, "model.bin")
            requireVacantDestination(destination)
            val operationId = UUID.randomUUID().toString()
            val temporary = File(versionDirectory, ".model-$operationId.part")
            val owner = File(versionDirectory, ".model-$operationId.owner")
            // Never adopt a pre-existing path, even if a generated name collides.
            check(!Files.exists(temporary.toPath(), NOFOLLOW_LINKS)) { "Ścieżka pliku tymczasowego jest zajęta." }
            var ownerCreated = false
            var temporaryCreated = false
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                input.use { source ->
                    FileChannel.open(owner.toPath(), CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { channel ->
                        ownerCreated = true
                        val bytes = ByteBuffer.wrap(stagingOwner(model.id, model.version, temporary.name))
                        while (bytes.hasRemaining()) channel.write(bytes)
                        // Payload bytes are never written before their owner is durable.
                        channel.force(true)
                    }
                    FileChannel.open(temporary.toPath(), CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { channel ->
                        temporaryCreated = true
                        Channels.newOutputStream(channel).buffered().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                val count = source.read(buffer)
                                if (count < 0) break
                                if (count == 0) continue
                                total += count
                                if (total > maximumBytes || total > model.artifactSizeBytes) {
                                    throw ModelManifestException("Pobrany artefakt przekracza zadeklarowany rozmiar.")
                                }
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                }
                if (total != model.artifactSizeBytes) {
                    throw ModelManifestException("Rozmiar pobranego artefaktu jest niezgodny z manifestem.")
                }
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(model.sha256, ignoreCase = true)) {
                    throw ModelManifestException("Suma SHA-256 pobranego artefaktu jest niezgodna.")
                }
                requireVacantDestination(destination)
                try {
                    Files.move(
                        temporary.toPath(), destination.toPath(),
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                    Files.move(temporary.toPath(), destination.toPath())
                }
                // A leftover owner after publication is harmless: a later explicit
                // install clears it only when its .part is absent, never model.bin.
                try {
                    owner.delete()
                } catch (_: SecurityException) {
                    // Best-effort metadata cleanup cannot undo publication.
                }
                destination
            } catch (failure: Throwable) {
                if (failure is InterruptedException) Thread.currentThread().interrupt()
                try {
                    if (temporaryCreated) {
                        removeOwnedStaging(temporary, owner)
                    } else if (ownerCreated) {
                        Files.deleteIfExists(owner.toPath())
                    }
                } catch (cleanupFailure: Throwable) {
                    throw stagingFailureWithCleanup(failure, cleanupFailure)
                }
                throw failure
            }
        }
    }

    /**
     * Resolve only the artifact managed by this store. Registry metadata alone
     * must never authorize opening an arbitrary file or following a symlink.
     */
    @Synchronized
    internal fun requireInstalledArtifact(modelId: String, version: String, recordedPath: String): File {
        requireManagedArtifactPath(modelId, version, recordedPath)
        val artifact = findManagedArtifact(modelId, version)
            ?: throw ModelManifestException("Plik zainstalowanego modelu jest niedostępny.")
        return artifact
    }

    /** Validate registry ownership without requiring healthy or existing bytes. */
    @Synchronized
    internal fun requireManagedArtifactPath(modelId: String, version: String, recordedPath: String) {
        requireSafeId(modelId)
        requireSafeId(version)
        val expected = File(File(File(rootDirectory.canonicalFile, modelId), version), "model.bin")
        val recorded = File(recordedPath)
        if (!recorded.isAbsolute || recorded.absoluteFile != expected) {
            throw ModelManifestException("Plik zainstalowanego modelu nie należy do oczekiwanego magazynu.")
        }
    }

    /**
     * Healthy published artifacts stay read-only, including on a full disk.
     * Recover this version's owned staging only when its artifact is absent.
     * The caller must still verify size, digest and current catalog trust.
     */
    @Synchronized
    internal fun findManagedArtifact(modelId: String, version: String): File? {
        requireSafeId(modelId)
        requireSafeId(version)
        val root = rootDirectory.canonicalFile
        if (!root.exists()) return null
        resolveManagedArtifact(root, modelId, version)?.let { return it }
        return withVersionLock(modelId, version) { root ->
            val versionDirectory = versionDirectory(root, modelId, version, create = false)
            if (!versionDirectory.exists()) return@withVersionLock null
            cleanupOwnedStaging(versionDirectory, modelId, version)
            resolveManagedArtifact(root, modelId, version)
        }
    }

    private fun resolveManagedArtifact(root: File, modelId: String, version: String): File? {
        val directory = versionDirectory(root, modelId, version, create = false)
        val artifact = File(directory, "model.bin")
        if (Files.isSymbolicLink(artifact.toPath()) || artifact.canonicalFile != artifact) {
            throw ModelManifestException("Nieprawidłowa ścieżka magazynu modelu.")
        }
        if (!Files.exists(artifact.toPath(), NOFOLLOW_LINKS)) return null
        if (!Files.isRegularFile(artifact.toPath(), NOFOLLOW_LINKS) || artifact.length() <= 0L) {
            throw ModelManifestException("Plik modelu jest niedostępny lub uszkodzony.")
        }
        return artifact
    }

    @Synchronized
    fun remove(modelId: String, version: String, isActive: Boolean): Boolean {
        requireSafeId(modelId)
        requireSafeId(version)
        require(!isActive) { "Nie można usunąć aktywnego modelu." }
        if (!requireDirectory(rootDirectory.canonicalFile, create = false)) return false
        return withVersionLock(modelId, version) { root ->
            val versionDirectory = versionDirectory(root, modelId, version, create = false)
            if (!requireDirectory(versionDirectory, create = false)) return@withVersionLock false
            // Do not follow symlinks to directories outside the managed version.
            Files.walkFileTree(versionDirectory.toPath(),
                object : java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
                    override fun visitFile(
                        file: java.nio.file.Path,
                        attrs: java.nio.file.attribute.BasicFileAttributes
                    ): java.nio.file.FileVisitResult {
                        Files.delete(file)
                        return java.nio.file.FileVisitResult.CONTINUE
                    }

                    override fun postVisitDirectory(
                        dir: java.nio.file.Path,
                        exc: IOException?
                    ): java.nio.file.FileVisitResult {
                        if (exc != null) throw exc
                        Files.delete(dir)
                        return java.nio.file.FileVisitResult.CONTINUE
                    }
                })
            true
        }
    }

    private fun <T> withVersionLock(modelId: String, version: String, operation: (File) -> T): T {
        val root = rootDirectory.canonicalFile
        require(root.isDirectory) { "Ścieżka magazynu modeli nie jest katalogiem." }
        val lockDirectory = File(root, ".installation-locks")
        requireDirectory(lockDirectory, create = true)
        val key = MessageDigest.getInstance("SHA-256")
            .digest("$modelId\n$version".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val lockFile = File(lockDirectory, "$key.lock")
        // JVM file locks overlap across channels, including different store instances.
        val monitor = versionLocks.computeIfAbsent(lockFile.absolutePath) { ReentrantLock() }
        check(!monitor.isHeldByCurrentThread) { "Operacja na tej wersji modelu już trwa w bieżącym wątku." }
        return monitor.withLock {
            requireDirectory(lockDirectory, create = false)
            if (Files.exists(lockFile.toPath(), NOFOLLOW_LINKS) &&
                (!Files.isRegularFile(lockFile.toPath(), NOFOLLOW_LINKS) || lockFile.length() != 0L)) {
                throw ModelManifestException("Nieprawidłowa ścieżka blokady instalacji.")
            }
            // Never unlink this file, including during remove(): waiters must keep
            // using the same inode after the version directory has been deleted.
            FileChannel.open(lockFile.toPath(), CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
                channel.lock().use { operation(root) }
            }
        }
    }

    private fun versionDirectory(root: File, modelId: String, version: String, create: Boolean): File {
        // Resolve only after acquiring the lock: a preceding removal may have
        // deleted these directories while this operation was waiting.
        val modelDirectory = File(root, modelId)
        requireDirectory(modelDirectory, create)
        return File(modelDirectory, version).also { requireDirectory(it, create) }
    }

    private fun requireDirectory(directory: File, create: Boolean): Boolean {
        if (Files.isSymbolicLink(directory.toPath()) || directory.canonicalFile != directory) {
            throw ModelManifestException("Katalog magazynu modelu nie może być dowiązaniem symbolicznym.")
        }
        if (create) {
            try {
                Files.createDirectory(directory.toPath())
            } catch (_: FileAlreadyExistsException) {
                // Another version can create the common model/lock directory.
            }
        }
        // Distinguish an absent directory from a failed filesystem inspection.
        // Files.exists can return false when an I/O failure prevents determining
        // existence; such a failure must never authorize registry deletion.
        val attributes = try {
            Files.readAttributes(directory.toPath(),
                java.nio.file.attribute.BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        } catch (missing: java.nio.file.NoSuchFileException) {
            if (create) throw missing
            null
        }
        if (attributes != null && !attributes.isDirectory) {
            throw ModelManifestException("Ścieżka magazynu modelu nie jest katalogiem.")
        }
        if (directory.canonicalFile != directory) {
            throw ModelManifestException("Nieprawidłowa ścieżka magazynu modelu.")
        }
        return attributes != null
    }

    private fun requireVacantDestination(destination: File) {
        check(!Files.exists(destination.toPath(), NOFOLLOW_LINKS)) {
            "Ta wersja modelu jest już zainstalowana lub jej ścieżka jest zajęta."
        }
    }

    private fun cleanupOwnedStaging(directory: File, modelId: String, version: String) {
        Files.newDirectoryStream(directory.toPath(), ".model-*.owner").use { owners ->
            for (path in owners) {
                val operationId = OWNER_FILE_PATTERN.matchEntire(path.fileName.toString())
                    ?.groupValues?.get(1) ?: continue
                val temporary = File(directory, ".model-$operationId.part")
                val expected = stagingOwner(modelId, version, temporary.name)
                if (!hasStagingOwner(path.toFile(), expected)) continue
                removeOwnedStaging(temporary, path.toFile())
            }
        }
        // Legacy .model-<nanoTime>.part and any unmarked/invalid entries have
        // no provable owner. Prefix, age, or location alone never authorize deletion.
    }

    private fun stagingOwner(modelId: String, version: String, fileName: String): ByteArray =
        "obywatel-model-staging-v1\n$modelId\n$version\n$fileName\n".toByteArray(Charsets.UTF_8)

    private fun hasStagingOwner(owner: File, expected: ByteArray): Boolean {
        if (!Files.isRegularFile(owner.toPath(), NOFOLLOW_LINKS)) return false
        return try {
            if (Files.size(owner.toPath()) != expected.size.toLong()) return false
            Files.newInputStream(owner.toPath(), READ, NOFOLLOW_LINKS).use { input ->
                val actual = ByteArray(expected.size)
                var offset = 0
                while (offset < actual.size) {
                    val count = input.read(actual, offset, actual.size - offset)
                    if (count < 0) return false
                    offset += count
                }
                actual.contentEquals(expected) && input.read() == -1
            }
        } catch (_: IOException) {
            // An incomplete owner write after process death is not authority.
            false
        }
    }

    private fun removeOwnedStaging(temporary: File, owner: File) {
        if (Files.notExists(temporary.toPath(), NOFOLLOW_LINKS)) {
            Files.deleteIfExists(owner.toPath())
        } else if (Files.isRegularFile(temporary.toPath(), NOFOLLOW_LINKS)) {
            // Keep the owner if payload deletion fails, so a later recovery can retry.
            Files.delete(temporary.toPath())
            Files.deleteIfExists(owner.toPath())
        }
    }

    private fun stagingFailureWithCleanup(primary: Throwable, cleanup: Throwable): Throwable {
        if (cleanup is InterruptedException) Thread.currentThread().interrupt()
        fun priority(failure: Throwable): Int = when {
            failure !is Exception -> 2
            failure is CancellationException || failure is InterruptedException -> 1
            else -> 0
        }
        // Match the coordinator: fatal > cancellation/interruption > ordinary.
        val result = if (priority(cleanup) > priority(primary)) cleanup else primary
        val secondary = if (result === primary) cleanup else primary
        if (secondary !== result && result.suppressed.none { it === secondary }) result.addSuppressed(secondary)
        return result
    }

    private fun requireSafeId(value: String) {
        require(Regex("^[A-Za-z0-9][A-Za-z0-9._+-]{0,127}$").matches(value) &&
            value != "." && value != "..") { "Nieprawidłowy identyfikator modelu." }
    }

    private companion object {
        val versionLocks = ConcurrentHashMap<String, ReentrantLock>()
        val OWNER_FILE_PATTERN = Regex(
            "^\\.model-([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\\.owner$"
        )
    }
}

