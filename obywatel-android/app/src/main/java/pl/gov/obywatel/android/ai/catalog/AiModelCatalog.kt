// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.URI
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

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
            .sortedWith(compareBy<AiModelDescriptor> { it.task.name }.thenBy { it.displayName.lowercase(Locale.ROOT) })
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

        if (!rootDirectory.exists() && !rootDirectory.mkdirs()) {
            throw IllegalStateException("Nie można utworzyć katalogu modeli.")
        }
        val root = rootDirectory.canonicalFile
        val unresolvedModelDirectory = File(root, model.id)
        require(!java.nio.file.Files.isSymbolicLink(unresolvedModelDirectory.toPath())) {
            "Katalog modelu nie może być dowiązaniem symbolicznym."
        }
        val modelDirectory = unresolvedModelDirectory.canonicalFile
        val unresolvedVersionDirectory = File(modelDirectory, model.version)
        require(!java.nio.file.Files.isSymbolicLink(unresolvedVersionDirectory.toPath())) {
            "Katalog wersji nie może być dowiązaniem symbolicznym."
        }
        val versionDirectory = unresolvedVersionDirectory.canonicalFile
        require(modelDirectory.toPath().startsWith(root.toPath())) { "Nieprawidłowa ścieżka modelu." }
        require(versionDirectory.toPath().startsWith(root.toPath())) { "Nieprawidłowa ścieżka wersji." }
        if (!modelDirectory.exists() && !modelDirectory.mkdirs()) {
            throw IllegalStateException("Nie można utworzyć katalogu modelu.")
        }
        return withVersionLock(versionDirectory) {
            require(!Files.isSymbolicLink(versionDirectory.toPath()) &&
                versionDirectory.canonicalFile == versionDirectory) { "Nieprawidłowa ścieżka wersji modelu." }
            Files.createDirectories(versionDirectory.toPath())
            installLocked(model, input, maximumBytes, versionDirectory)
        }
    }

    private fun installLocked(
        model: AiModelDescriptor,
        input: InputStream,
        maximumBytes: Long,
        versionDirectory: File
    ): File {
        val temporary = File(versionDirectory, STAGING_FILE)
        val owner = File(versionDirectory, STAGING_OWNER)
        val ownership = stagingOwnership(model.id, model.version)
        cleanOwnedStaging(temporary, owner, ownership)
        val destination = File(versionDirectory, "model.bin")
        if (java.nio.file.Files.exists(destination.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            throw IllegalStateException("Ta wersja modelu jest już zainstalowana lub jej ścieżka jest zajęta.")
        }
        val markerTemporary = File(versionDirectory, ".model-owner-${UUID.randomUUID()}.tmp")
        var ownsMarkerTemporary = false
        var ownsMarker = false
        var ownsTemporary = false
        var primaryFailure: Throwable? = null
        try {
            FileChannel.open(markerTemporary.toPath(), CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { channel ->
                ownsMarkerTemporary = true
                val bytes = ByteBuffer.wrap(ownership)
                while (bytes.hasRemaining()) channel.write(bytes)
                // Ownership must be durable before any large staging payload is written.
                channel.force(true)
            }
            // Publish only a complete marker. A kill during its write leaves a tiny,
            // unidentified .tmp file, which is preserved and does not block retry.
            Files.move(markerTemporary.toPath(), owner.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            ownsMarkerTemporary = false
            ownsMarker = true
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            input.use { source ->
                Files.newOutputStream(temporary.toPath(), CREATE_NEW, WRITE, NOFOLLOW_LINKS)
                    .also { ownsTemporary = true }.buffered().use { output ->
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
            if (total != model.artifactSizeBytes) {
                throw ModelManifestException("Rozmiar pobranego artefaktu jest niezgodny z manifestem.")
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(model.sha256, ignoreCase = true)) {
                throw ModelManifestException("Suma SHA-256 pobranego artefaktu jest niezgodna.")
            }
            moveStagedFile(temporary, destination)
            return destination
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                if (ownsMarker) {
                    if (ownsTemporary) Files.deleteIfExists(temporary.toPath())
                    Files.deleteIfExists(owner.toPath())
                }
                if (ownsMarkerTemporary) Files.deleteIfExists(markerTemporary.toPath())
            } catch (cleanupFailure: Exception) {
                // Keep the marker if bytes could not be removed. A later retry
                // can recover them; cleanup must not mask a committed artifact.
                primaryFailure?.takeIf { it !== cleanupFailure }?.addSuppressed(cleanupFailure)
            }
        }
    }

    private fun moveStagedFile(source: File, target: File) {
        try {
            Files.move(source.toPath(), target.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), target.toPath())
        }
    }

    /**
     * The lock inode is deliberately persistent and outside the removable version
     * directory. tryLock also excludes other JVMs; overlapping locks in this JVM
     * are a busy operation, never permission to clean another install's payload.
     */
    private fun <T> withVersionLock(versionDirectory: File, action: () -> T): T {
        val lockFile = File(versionDirectory.parentFile, ".model-install-${versionDirectory.name}.lock")
        // Do not open a second channel while this process owns the lock: closing
        // that channel can release process-scoped OS locks on some filesystems.
        val localLock = versionLocks.computeIfAbsent(lockFile.absolutePath) { ReentrantLock() }
        check(!localLock.isHeldByCurrentThread && localLock.tryLock()) {
            "Trwa inna operacja dla tej wersji modelu."
        }
        try {
            return FileChannel.open(lockFile.toPath(), CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
                val lock = try {
                    channel.tryLock()
                } catch (_: OverlappingFileLockException) {
                    null
                } ?: throw IllegalStateException("Trwa inna operacja dla tej wersji modelu.")
                lock.use { action() }
            }
        } finally {
            localLock.unlock()
        }
    }

    private fun stagingOwnership(modelId: String, version: String): ByteArray =
        "mObywatel-model-staging-v1\n$modelId\n$version\n".toByteArray(Charsets.UTF_8)

    /** Called only while owning the version lock; no timestamps or wildcard deletion. */
    private fun cleanOwnedStaging(temporary: File, owner: File, expected: ByteArray) {
        if (!Files.exists(owner.toPath(), NOFOLLOW_LINKS)) {
            require(!Files.exists(temporary.toPath(), NOFOLLOW_LINKS)) {
                "Plik tymczasowy modelu nie ma potwierdzenia własności."
            }
            return
        }
        require(Files.isRegularFile(owner.toPath(), NOFOLLOW_LINKS)) {
            "Nieprawidłowe potwierdzenie własności pliku tymczasowego."
        }
        // Bound the read and reject symlinks even if the entry changed after the check.
        val actual = ByteBuffer.allocate(expected.size + 1)
        FileChannel.open(owner.toPath(), READ, NOFOLLOW_LINKS).use { channel ->
            while (actual.hasRemaining() && channel.read(actual) >= 0) { /* bounded */ }
        }
        require(actual.position() == expected.size &&
            actual.array().copyOf(actual.position()).contentEquals(expected)) {
            "Plik tymczasowy należy do innej instalacji albo wersji protokołu."
        }
        if (Files.exists(temporary.toPath(), NOFOLLOW_LINKS)) {
            require(Files.isRegularFile(temporary.toPath(), NOFOLLOW_LINKS)) {
                "Plik tymczasowy modelu nie jest zwykłym plikiem."
            }
            Files.delete(temporary.toPath())
        }
        Files.delete(owner.toPath())
    }

    private companion object {
        const val STAGING_FILE = ".model-owned-v1.part"
        const val STAGING_OWNER = ".model-owned-v1.owner"
        val versionLocks = ConcurrentHashMap<String, ReentrantLock>()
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

    /** Path check only; recovery must still verify size, digest and current trust. */
    @Synchronized
    internal fun findManagedArtifact(modelId: String, version: String): File? {
        requireSafeId(modelId)
        requireSafeId(version)
        val root = rootDirectory.canonicalFile
        val modelDirectory = File(root, modelId)
        val versionDirectory = File(modelDirectory, version)
        val artifact = File(versionDirectory, "model.bin")
        if (listOf(modelDirectory, versionDirectory, artifact).any {
                java.nio.file.Files.isSymbolicLink(it.toPath())
            } || artifact.canonicalFile != artifact ||
            (modelDirectory.exists() && !modelDirectory.isDirectory) ||
            (versionDirectory.exists() && !versionDirectory.isDirectory)) {
            throw ModelManifestException("Nieprawidłowa ścieżka magazynu modelu.")
        }
        if (!java.nio.file.Files.exists(artifact.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) return null
        if (!artifact.isFile || artifact.length() <= 0L) {
            throw ModelManifestException("Plik modelu jest niedostępny lub uszkodzony.")
        }
        return artifact
    }

    @Synchronized
    fun remove(modelId: String, version: String, isActive: Boolean): Boolean {
        requireSafeId(modelId)
        requireSafeId(version)
        require(!isActive) { "Nie można usunąć aktywnego modelu." }
        val root = rootDirectory.canonicalFile
        val unresolvedModelDirectory = File(root, modelId)
        val unresolvedVersionDirectory = File(unresolvedModelDirectory, version)
        require(!java.nio.file.Files.isSymbolicLink(unresolvedModelDirectory.toPath()) &&
            !java.nio.file.Files.isSymbolicLink(unresolvedVersionDirectory.toPath())) {
            "Katalog modelu nie może być dowiązaniem symbolicznym."
        }
        val versionDirectory = unresolvedVersionDirectory.canonicalFile
        require(versionDirectory.toPath().startsWith(root.toPath())) { "Nieprawidłowa ścieżka modelu." }
        if (!versionDirectory.exists()) return false
        require(versionDirectory.isDirectory) { "Ścieżka modelu nie jest katalogiem." }
        return withVersionLock(versionDirectory) {
            // Do not follow symlinks to directories outside the managed version.
            java.nio.file.Files.walkFileTree(versionDirectory.toPath(),
                object : java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
                    override fun visitFile(
                        file: java.nio.file.Path,
                        attrs: java.nio.file.attribute.BasicFileAttributes
                    ): java.nio.file.FileVisitResult {
                        java.nio.file.Files.delete(file)
                        return java.nio.file.FileVisitResult.CONTINUE
                    }

                    override fun postVisitDirectory(
                        dir: java.nio.file.Path,
                        exc: java.io.IOException?
                    ): java.nio.file.FileVisitResult {
                        if (exc != null) throw exc
                        java.nio.file.Files.delete(dir)
                        return java.nio.file.FileVisitResult.CONTINUE
                    }
                })
            true
        }
    }

    private fun requireSafeId(value: String) {
        require(Regex("^[A-Za-z0-9][A-Za-z0-9._+-]{0,127}$").matches(value) &&
            value != "." && value != "..") { "Nieprawidłowy identyfikator modelu." }
    }
}

