// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

/** Detached RSA/SHA-256 signature over the exact UTF-8 manifest bytes. */
object SignedModelManifestVerifier {
    const val MAX_PUBLIC_KEY_X509_BYTES = 16 * 1024
    const val MIN_RSA_MODULUS_BITS = 2048
    const val MAX_RSA_MODULUS_BITS = 8192
    private const val MAX_PUBLIC_KEY_BASE64_CHARS = ((MAX_PUBLIC_KEY_X509_BYTES + 2) / 3) * 4

    fun verify(
        manifestBytes: ByteArray,
        signatureBase64: String,
        trustedRsaPublicKeyX509Base64: String
    ): AiModelManifest {
        require(manifestBytes.isNotEmpty() && manifestBytes.size <= AiModelManifestParser.MAX_MANIFEST_BYTES) {
            "Manifest jest pusty albo przekracza limit."
        }
        // Verify and parse the same immutable snapshot.
        val bytes = manifestBytes.copyOf()
        if (trustedRsaPublicKeyX509Base64.isEmpty() ||
            trustedRsaPublicKeyX509Base64.length > MAX_PUBLIC_KEY_BASE64_CHARS) {
            throw ModelManifestException("Zapis klucza publicznego jest pusty albo przekracza limit.")
        }
        val keyBytes = runCatching { Base64.getDecoder().decode(trustedRsaPublicKeyX509Base64) }
            .getOrElse { throw ModelManifestException("Nieprawidłowy zapis klucza publicznego.", it) }
        if (keyBytes.isEmpty() || keyBytes.size > MAX_PUBLIC_KEY_X509_BYTES) {
            throw ModelManifestException("Klucz publiczny przekracza limit rozmiaru.")
        }
        val rsaKey = runCatching {
            KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes)) as RSAPublicKey
        }.getOrElse { throw ModelManifestException("Nie można odczytać zaufanego klucza RSA.", it) }
        val modulusBits = rsaKey.modulus.bitLength()
        if (modulusBits !in MIN_RSA_MODULUS_BITS..MAX_RSA_MODULUS_BITS) {
            throw ModelManifestException("Klucz RSA musi mieć od 2048 do 8192 bitów.")
        }
        val expectedSignatureBytes = (modulusBits + 7) / 8
        val maximumSignatureBase64Chars = ((expectedSignatureBytes + 2) / 3) * 4
        if (signatureBase64.isEmpty() || signatureBase64.length > maximumSignatureBase64Chars) {
            throw ModelManifestException("Zapis podpisu jest pusty albo przekracza limit.")
        }
        val signatureBytes = runCatching { Base64.getDecoder().decode(signatureBase64) }
            .getOrElse { throw ModelManifestException("Nieprawidłowy zapis podpisu manifestu.", it) }
        if (signatureBytes.size != expectedSignatureBytes ||
            Base64.getEncoder().encodeToString(signatureBytes) != signatureBase64) {
            throw ModelManifestException("Podpis manifestu ma nieprawidłową długość lub zapis.")
        }
        val signatureValid = runCatching {
            Signature.getInstance("SHA256withRSA").apply {
                initVerify(rsaKey)
                update(bytes)
            }.verify(signatureBytes)
        }.getOrElse { throw ModelManifestException("Nie można zweryfikować podpisu manifestu.", it) }
        if (!signatureValid) {
            throw ModelManifestException("Podpis manifestu jest nieprawidłowy.")
        }
        return AiModelManifestParser.parse(bytes)
    }
}

/** Durable, atomic registry of installed model metadata. The registry never stores secrets. */
class FileInstalledModelRegistry(private val registryFile: File) {
    // Screens, installers and runtimes may hold separate registry instances.
    // Resolve the shared monitor lazily, on the caller's IO thread.
    private val canonicalRegistryPath by lazy { registryFile.canonicalPath }
    private val lock by lazy { sharedLock(canonicalRegistryPath) }

    /**
     * Serializes a model version's full lifecycle across instances in this process.
     * Enter before catalog/trust, registry-monitor or artifact-store locks. A
     * lifecycle callback must not re-enter an operation on the same version.
     */
    internal fun <T> withModelOperation(modelId: String, version: String, action: () -> T): T {
        val key = ModelOperationKey(canonicalRegistryPath, modelId, version)
        val operation = modelOperationLocks.computeIfAbsent(key) { ReentrantLock() }
        check(!operation.isHeldByCurrentThread) {
            "Operacja na tej wersji modelu już trwa w bieżącym wątku."
        }
        try {
            operation.lockInterruptibly()
        } catch (failure: InterruptedException) {
            Thread.currentThread().interrupt()
            throw failure
        }
        try {
            return action()
        } finally {
            operation.unlock()
        }
    }

    /** Keep an inactive-record check and its file/registry mutation indivisible
     * with respect to other registry users in this application process. */
    internal fun <T> withExclusiveAccess(action: () -> T): T = synchronized(lock) { action() }

    fun list(): List<InstalledModelRecord> = synchronized(lock) {
        if (!registryFile.exists()) return@synchronized emptyList()
        val root = runCatching { JSONObject(registryFile.readText(Charsets.UTF_8)) }
            .getOrElse { throw IllegalStateException("Rejestr modeli jest uszkodzony.", it) }
        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion == 1 || schemaVersion == 2) {
            "Nieobsługiwana wersja rejestru modeli."
        }
        val array = root.optJSONArray("models") ?: JSONArray()
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val task = if (!item.has("task") || item.isNull("task")) {
                null
            } else {
                runCatching { AiModelTask.valueOf(item.getString("task")) }
                    .getOrElse { throw IllegalStateException("Nieznane zadanie modelu w rejestrze.", it) }
            }
            InstalledModelRecord(
                id = item.getString("id"),
                version = item.getString("version"),
                artifactPath = item.getString("artifactPath"),
                sha256 = item.getString("sha256"),
                installedAtEpochMillis = item.getLong("installedAtEpochMillis"),
                task = task,
                // Legacy records without task metadata are deliberately inactive:
                // their previous global active flag cannot be mapped safely.
                active = task != null && item.optBoolean("active", false)
            )
        }
    }

    fun upsert(record: InstalledModelRecord) = synchronized(lock) {
        require(record.id.matches(Regex("^[A-Za-z0-9][A-Za-z0-9._+-]{0,127}$")))
        require(record.version.matches(Regex("^[A-Za-z0-9][A-Za-z0-9._+-]{0,127}$")))
        require(record.sha256.matches(Regex("^[0-9a-fA-F]{64}$")))
        require(record.task != null) { "Każdy nowy rekord modelu musi określać zadanie AI." }
        val records = list().filterNot { it.id == record.id && it.version == record.version } + record
        persist(records)
    }

    fun setActive(id: String, version: String) = synchronized(lock) {
        val records = list()
        val selected = records.singleOrNull { it.id == id && it.version == version }
            ?: throw IllegalArgumentException("Nie można aktywować modelu, którego nie ma w rejestrze.")
        val selectedTask = selected.task
            ?: throw IllegalStateException("Nie można aktywować rekordu bez przypisanego zadania AI.")
        // LLM, ASR and TTS each keep their own active model.
        persist(records.map { record ->
            if (record.task == selectedTask) {
                record.copy(active = record.id == id && record.version == version)
            } else {
                record
            }
        })
    }

    /** Clears only this installed version's selection, without choosing a replacement. */
    fun deactivate(id: String, version: String): Boolean = synchronized(lock) {
        val records = list()
        val selected = records.singleOrNull { it.id == id && it.version == version }
            ?: return@synchronized false
        if (!selected.active) return@synchronized false
        persist(records.map { record ->
            if (record.id == id && record.version == version) record.copy(active = false) else record
        })
        true
    }

    fun remove(id: String, version: String) = synchronized(lock) {
        val records = list()
        require(records.none { it.id == id && it.version == version && it.active }) {
            "Nie można usunąć aktywnego modelu. Najpierw go dezaktywuj albo wybierz inny model."
        }
        persist(records.filterNot { it.id == id && it.version == version })
    }

    private fun persist(records: List<InstalledModelRecord>) {
        val parent = registryFile.absoluteFile.parentFile
            ?: throw IllegalStateException("Brak katalogu rejestru.")
        if (!parent.exists() && !parent.mkdirs()) throw IllegalStateException("Nie można utworzyć katalogu rejestru.")
        val root = JSONObject().put("schemaVersion", 2)
        val array = JSONArray()
        records.forEach { record ->
            array.put(JSONObject()
                .put("id", record.id)
                .put("version", record.version)
                // Keep unclassified legacy records without guessing their task.
                // New upserts still require an explicit task.
                .put("task", record.task?.name ?: JSONObject.NULL)
                .put("artifactPath", record.artifactPath)
                .put("sha256", record.sha256.lowercase())
                .put("installedAtEpochMillis", record.installedAtEpochMillis)
                .put("active", record.task != null && record.active))
        }
        root.put("models", array)
        val temporary = File(parent, ".${registryFile.name}.${System.nanoTime()}.tmp")
        try {
            FileOutputStream(temporary).use {
                it.write(root.toString().toByteArray(Charsets.UTF_8))
                it.fd.sync()
            }
            try {
                java.nio.file.Files.move(temporary.toPath(), registryFile.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(temporary.toPath(), registryFile.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private data class ModelOperationKey(val registryPath: String, val modelId: String, val version: String)

    private companion object {
        val locksByPath = mutableMapOf<String, Any>()
        // Keep guards stable while another lifecycle caller may be waiting.
        val modelOperationLocks = ConcurrentHashMap<ModelOperationKey, ReentrantLock>()

        fun sharedLock(path: String): Any = synchronized(locksByPath) {
            locksByPath.getOrPut(path) { Any() }
        }
    }
}

data class InstalledModelRecord(
    val id: String,
    val version: String,
    val artifactPath: String,
    val sha256: String,
    val installedAtEpochMillis: Long,
    val task: AiModelTask? = null,
    val active: Boolean = false
)

/**
 * Resumable HTTPS downloader. Resume is accepted only for the same manifest URL
 * and a server validator (ETag or Last-Modified). Redirects may not change host,
 * scheme or port. Invoke from a worker/IO dispatcher, never the UI thread.
 */
interface ModelArtifactDownloader {
    fun download(model: AiModelDescriptor): File
    fun discard(model: AiModelDescriptor)
}

/** Keeps only safely resumable partial transfers. Completed bytes remain
 * subject to the signed manifest's size and digest checks before installation. */
class ResumableModelDownloader internal constructor(
    private val workDirectory: File,
    private val maximumBytes: Long,
    private val connectTimeoutMillis: Int,
    private val readTimeoutMillis: Int,
    private val connectionFactory: (URL) -> HttpURLConnection
) : ModelArtifactDownloader {
    constructor(
        workDirectory: File,
        maximumBytes: Long = AiModelManifestParser.MAX_ARTIFACT_BYTES,
        connectTimeoutMillis: Int = 15_000,
        readTimeoutMillis: Int = 30_000
    ) : this(workDirectory, maximumBytes, connectTimeoutMillis, readTimeoutMillis,
        { it.openConnection() as HttpURLConnection })

    private data class Validator(val header: String, val value: String)

    private fun validator(etag: String, lastModified: String): Validator? = when {
        // Weak entity tags cannot be used in If-Range.
        etag.length >= 2 && etag.startsWith('"') && etag.endsWith('"') &&
            etag.substring(1, etag.lastIndex).none { it == '"' || it.isWhitespace() || it.isISOControl() } ->
            Validator("ETag", etag)
        lastModified.isNotBlank() -> Validator("Last-Modified", lastModified)
        else -> null
    }

    private fun downloadKey(model: AiModelDescriptor): String {
        // Length prefixes distinguish e.g. (a-b, c) from (a, b-c).
        // A digest also keeps the filename within filesystem segment limits.
        val identity = "${model.id.length}:${model.id}${model.version.length}:${model.version}"
        return MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    @Synchronized
    override fun download(model: AiModelDescriptor): File {
        require(model.artifactSizeBytes in 1..maximumBytes) { "Nieprawidłowy rozmiar modelu." }
        require(Regex("^[0-9a-fA-F]{64}$").matches(model.sha256))
        val source = URI(model.sourceUri)
        require(source.scheme.equals("https", true) && !source.host.isNullOrBlank() &&
            source.userInfo == null && source.fragment == null) { "Źródło musi być bezpiecznym adresem HTTPS." }
        if (!workDirectory.exists() && !workDirectory.mkdirs()) {
            throw IllegalStateException("Nie można utworzyć katalogu pobierania.")
        }
        val key = downloadKey(model)
        val partial = File(workDirectory, "$key.part")
        val metadata = File(workDirectory, "$key.resume.json")
        require(!java.nio.file.Files.isSymbolicLink(partial.toPath()) &&
            !java.nio.file.Files.isSymbolicLink(metadata.toPath())) { "Nieprawidłowa ścieżka pliku tymczasowego." }

        fun resetPartial() {
            java.nio.file.Files.deleteIfExists(partial.toPath())
            java.nio.file.Files.deleteIfExists(metadata.toPath())
        }

        // A process may have stopped after writing the last byte. Verify a
        // complete local artifact rather than requesting an impossible range.
        if (partial.isFile && partial.length() == model.artifactSizeBytes) {
            val verified = ModelIntegrityVerifier.verify(
                FileInputStream(partial), model.artifactSizeBytes, model.sha256, maximumBytes
            )
            if (verified.matchesExpectedDigest) return partial
            resetPartial()
        }

        val saved = if (partial.isFile && metadata.isFile) runCatching {
            JSONObject(metadata.readText()).takeIf {
                it.getInt("schemaVersion") == 1 &&
                    it.getString("source") == model.sourceUri &&
                    it.getString("sha256").equals(model.sha256, ignoreCase = true) &&
                    it.getLong("artifactSizeBytes") == model.artifactSizeBytes &&
                    it.getString("resolvedSource").isNotBlank()
            }
        }.getOrNull() else null
        val resumeValidator = saved?.let { validator(it.optString("etag"), it.optString("lastModified")) }
        var offset = if (resumeValidator != null) partial.length() else 0L
        if (offset <= 0L || offset >= model.artifactSizeBytes) {
            resetPartial()
            offset = 0L
        }

        var connection: HttpURLConnection? = null
        try {
            var current = source.toURL()
            val sourcePort = if (source.port >= 0) source.port else 443
            for (redirectCount in 0..5) {
                val candidate = connectionFactory(current)
                connection = candidate // also close on connect, status or redirect validation failure
                candidate.apply {
                    connectTimeout = connectTimeoutMillis
                    readTimeout = readTimeoutMillis
                    instanceFollowRedirects = false
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("User-Agent", "mObywatel-ModelCatalog/1.0")
                    if (offset > 0) {
                        setRequestProperty("Range", "bytes=$offset-")
                        setRequestProperty("If-Range", requireNotNull(resumeValidator).value)
                    }
                }
                candidate.connect()
                val code = candidate.responseCode
                if (code in 300..399) {
                    val location = candidate.getHeaderField("Location")
                        ?: throw ModelManifestException("Przekierowanie bez adresu docelowego.")
                    val redirected = URL(current, location)
                    val redirectedPort = if (redirected.port >= 0) redirected.port else redirected.defaultPort
                    require(redirected.protocol.equals("https", true) &&
                        redirected.host.equals(source.host, true) && redirectedPort == sourcePort &&
                        redirected.userInfo == null && redirected.ref == null) {
                        "Źródło przekierowuje poza zaufany adres HTTPS."
                    }
                    candidate.disconnect()
                    connection = null
                    current = redirected
                } else {
                    break
                }
            }
            val active = connection ?: throw ModelManifestException("Zbyt wiele przekierowań źródła modelu.")
            val status = active.responseCode
            // The coordinator keeps resumable bytes on I/O failures. Temporary
            // server failures must not discard an otherwise valid partial file.
            // Leave retry timing to the caller; this method makes no automatic retry.
            when (status) {
                408, 429, 500, 502, 503, 504 ->
                    throw IOException("Przejściowy błąd HTTP $status podczas pobierania modelu.")
            }
            require(status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_PARTIAL) {
                "Serwer zwrócił HTTP $status podczas pobierania modelu."
            }
            val encoding = active.getHeaderField("Content-Encoding").orEmpty()
            require(encoding.isBlank() || encoding.equals("identity", true)) {
                "Serwer zwrócił nieobsługiwane kodowanie artefaktu."
            }
            val append = status == HttpURLConnection.HTTP_PARTIAL
            val expectedResponseBytes = if (append) {
                require(offset > 0 && resumeValidator != null && saved != null) {
                    "Serwer zwrócił niezamówiony zakres częściowy."
                }
                require(saved.getString("resolvedSource") == current.toExternalForm() &&
                    active.getHeaderField(resumeValidator.header) == resumeValidator.value) {
                    "Zmieniło się źródło lub wersja artefaktu; wznowienie odrzucono."
                }
                val range = active.getHeaderField("Content-Range").orEmpty()
                val match = Regex("^bytes (\\d+)-(\\d+)/(\\d+)$").matchEntire(range)
                    ?: throw ModelManifestException("Serwer zwrócił nieprawidłowy zakres wznowienia.")
                val rangeStart = match.groupValues[1].toLongOrNull()
                val rangeEnd = match.groupValues[2].toLongOrNull()
                val rangeTotal = match.groupValues[3].toLongOrNull()
                require(rangeStart == offset && rangeEnd != null && rangeEnd >= offset &&
                    rangeTotal == model.artifactSizeBytes && rangeEnd < model.artifactSizeBytes) {
                    "Serwer zwrócił zakres niezgodny z manifestem."
                }
                rangeEnd - offset + 1
            } else {
                // A 200 response to Range replaces, rather than appends to, the old transfer.
                offset = 0L
                model.artifactSizeBytes
            }

            val declaredLength = active.getHeaderFieldLong("Content-Length", -1L)
            require(declaredLength < 0 || declaredLength == expectedResponseBytes) {
                "Rozmiar odpowiedzi HTTP nie odpowiada zakresowi artefaktu."
            }
            if (!append) {
                resetPartial()
                val etag = active.getHeaderField("ETag").orEmpty()
                val lastModified = active.getHeaderField("Last-Modified").orEmpty()
                // A full transfer can be verified without a validator; if it is
                // interrupted, it must restart from zero rather than be resumed.
                if (validator(etag, lastModified) != null) {
                    metadata.writeText(JSONObject().put("schemaVersion", 1)
                        .put("source", model.sourceUri)
                        .put("resolvedSource", current.toExternalForm())
                        .put("sha256", model.sha256.lowercase())
                        .put("artifactSizeBytes", model.artifactSizeBytes)
                        .put("etag", etag).put("lastModified", lastModified).toString())
                }
            }
            var received = 0L
            active.inputStream.use { input ->
                FileOutputStream(partial, append).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        require(count.toLong() <= expectedResponseBytes - received) {
                            "Pobrane dane przekraczają zadeklarowany zakres HTTP."
                        }
                        received += count
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            if (received != expectedResponseBytes || partial.length() != model.artifactSizeBytes) {
                throw IOException("Pobieranie nie jest kompletne; ponowienie sprawdzi możliwość wznowienia.")
            }
            return partial
        } finally {
            connection?.disconnect()
        }
    }

    @Synchronized
    override fun discard(model: AiModelDescriptor) {
        val key = downloadKey(model)
        File(workDirectory, "$key.part").delete()
        File(workDirectory, "$key.resume.json").delete()
    }
}

