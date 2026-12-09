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
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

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
    private val lock = Any()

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

    fun remove(id: String, version: String) = synchronized(lock) {
        val records = list()
        require(records.none { it.id == id && it.version == version && it.active }) {
            "Nie można usunąć aktywnego modelu."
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

/** Keeps the partial file and validator metadata when a transfer is interrupted. */
class ResumableModelDownloader(
    private val workDirectory: File,
    private val maximumBytes: Long = AiModelManifestParser.MAX_ARTIFACT_BYTES,
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 30_000
) : ModelArtifactDownloader {
    @Synchronized
    override fun download(model: AiModelDescriptor): File {
        require(model.artifactSizeBytes in 1..maximumBytes) { "Nieprawidłowy rozmiar modelu." }
        val source = URI(model.sourceUri)
        require(source.scheme.equals("https", true) && !source.host.isNullOrBlank() &&
            source.userInfo == null && source.fragment == null) { "Źródło musi być bezpiecznym adresem HTTPS." }
        if (!workDirectory.exists() && !workDirectory.mkdirs()) {
            throw IllegalStateException("Nie można utworzyć katalogu pobierania.")
        }
        val safeName = "${model.id}-${model.version}".replace(Regex("[^A-Za-z0-9._+-]"), "_")
        val partial = File(workDirectory, "$safeName.part")
        val metadata = File(workDirectory, "$safeName.resume.json")
        val saved = if (partial.exists() && metadata.exists()) runCatching {
            JSONObject(metadata.readText()).takeIf { it.getString("source") == model.sourceUri }
        }.getOrNull() else null
        if (saved == null) {
            partial.delete()
            metadata.delete()
        }
        var offset = if (partial.exists()) partial.length() else 0L
        if (offset > model.artifactSizeBytes) {
            partial.delete()
            metadata.delete()
            offset = 0L
        }
        val validator = saved?.optString("etag").orEmpty().ifBlank { saved?.optString("lastModified").orEmpty() }
        var connection: HttpURLConnection? = null
        try {
            var current = source.toURL()
            for (redirectCount in 0..5) {
                val candidate = (current.openConnection() as HttpURLConnection).apply {
                    connectTimeout = connectTimeoutMillis
                    readTimeout = readTimeoutMillis
                    instanceFollowRedirects = false
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("User-Agent", "mObywatel-ModelCatalog/1.0")
                    if (offset > 0 && validator.isNotBlank()) {
                        setRequestProperty("Range", "bytes=$offset-")
                        val ifRange = saved?.optString("etag").orEmpty()
                            .ifBlank { saved?.optString("lastModified").orEmpty() }
                        if (ifRange.isNotBlank()) setRequestProperty("If-Range", ifRange)
                    }
                }
                candidate.connect()
                val code = candidate.responseCode
                if (code in 300..399) {
                    val location = candidate.getHeaderField("Location")
                        ?: throw ModelManifestException("Przekierowanie bez adresu docelowego.")
                    val redirected = URL(current, location)
                    require(redirected.protocol.equals("https", true) &&
                        redirected.host.equals(source.host, true) && redirected.port == source.port) {
                        "Źródło przekierowuje poza zaufany host HTTPS."
                    }
                    candidate.disconnect()
                    current = redirected
                } else {
                    connection = candidate
                    break
                }
            }
            val active = connection ?: throw ModelManifestException("Zbyt wiele przekierowań źródła modelu.")
            val status = active.responseCode
            require(status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_PARTIAL) {
                "Serwer zwrócił HTTP $status podczas pobierania modelu."
            }
            val append = status == HttpURLConnection.HTTP_PARTIAL && offset > 0
            if (append) {
                val range = active.getHeaderField("Content-Range").orEmpty()
                val match = Regex("^bytes (\\d+)-(\\d+)/(\\d+)$").matchEntire(range)
                    ?: throw ModelManifestException("Serwer zwrócił nieprawidłowy zakres wznowienia.")
                val rangeStart = match.groupValues[1].toLong()
                val rangeEnd = match.groupValues[2].toLong()
                val rangeTotal = match.groupValues[3].toLong()
                require(rangeStart == offset && rangeEnd >= rangeStart &&
                    rangeTotal == model.artifactSizeBytes && rangeEnd < rangeTotal) {
                    "Serwer zwrócił zakres niezgodny z manifestem."
                }
            } else {
                offset = 0L
                partial.delete()
            }
            val etag = active.getHeaderField("ETag").orEmpty()
            val lastModified = active.getHeaderField("Last-Modified").orEmpty()
            require(etag.isNotBlank() || lastModified.isNotBlank()) {
                "Serwer nie udostępnia walidatora wymaganego do bezpiecznego wznowienia."
            }
            if (append) {
                val previousEtag = saved?.optString("etag").orEmpty()
                val previousLastModified = saved?.optString("lastModified").orEmpty()
                val validatorUnchanged = if (previousEtag.isNotBlank()) {
                    etag == previousEtag
                } else {
                    previousLastModified.isNotBlank() && lastModified == previousLastModified
                }
                require(validatorUnchanged) {
                    "Wersja artefaktu na serwerze zmieniła się podczas pobierania; wznowienie odrzucono."
                }
            }
            metadata.writeText(JSONObject().put("source", model.sourceUri)
                .put("etag", etag).put("lastModified", lastModified).toString())
            val expectedRemaining = model.artifactSizeBytes - offset
            val declaredLength = active.getHeaderFieldLong("Content-Length", -1L)
            require(declaredLength < 0 || declaredLength <= expectedRemaining) {
                "Serwer deklaruje większy rozmiar niż manifest."
            }
            active.inputStream.use { input ->
                FileOutputStream(partial, append).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = offset
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        total += count
                        require(total <= model.artifactSizeBytes && total <= maximumBytes) {
                            "Pobrany plik przekracza rozmiar zadeklarowany w manifeście."
                        }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            if (partial.length() != model.artifactSizeBytes) {
                throw IOException("Pobieranie nie jest kompletne; plik tymczasowy zachowano do wznowienia.")
            }
            return partial
        } finally {
            connection?.disconnect()
        }
    }

    @Synchronized
    override fun discard(model: AiModelDescriptor) {
        val safeName = "${model.id}-${model.version}".replace(Regex("[^A-Za-z0-9._+-]"), "_")
        File(workDirectory, "$safeName.part").delete()
        File(workDirectory, "$safeName.resume.json").delete()
    }
}
