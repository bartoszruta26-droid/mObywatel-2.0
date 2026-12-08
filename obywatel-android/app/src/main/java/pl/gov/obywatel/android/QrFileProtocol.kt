// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.MessageDigest
import java.util.Base64
import java.util.UUID

/** Offline optical transfer. Integrity only, not encryption or sender authentication. */
internal object QrFileProtocol {
    const val MAX_BYTES = 64 * 1024
    const val CHUNK_BYTES = 600
    const val MAX_FRAMES = (MAX_BYTES + CHUNK_BYTES - 1) / CHUNK_BYTES
    const val PREFIX = "OWDF1"
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()
    private fun b64(value: ByteArray) = encoder.encodeToString(value)
    private fun digest(value: ByteArray) = MessageDigest.getInstance("SHA-256").digest(value).joinToString("") { "%02x".format(it) }
    fun safeName(name: String): String {
        val leaf = name.substringAfterLast('/').substringAfterLast('\\')
            .filter { !it.isISOControl() && it !in "<>:\"|?*" }.trim().take(100)
        return leaf.takeUnless { it.isBlank() || it == "." || it == ".." } ?: "odebrany-plik"
    }
    fun safeMime(mime: String): String = mime.takeIf { it.length <= 100 && it.matches(Regex("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+")) }
        ?: "application/octet-stream"
    data class Metadata(val id: String, val name: String, val mime: String, val size: Int, val count: Int, val sha: String)
    data class Frame(val meta: Metadata, val index: Int, val bytes: ByteArray)
    data class Received(val meta: Metadata, val bytes: ByteArray)
    fun encode(name: String, mime: String, bytes: ByteArray): List<String> {
        require(bytes.size in 1..MAX_BYTES) { "Plik musi mieć od 1 do 65536 bajtów." }
        val count = (bytes.size + CHUNK_BYTES - 1) / CHUNK_BYTES
        val id = UUID.randomUUID().toString().replace("-", "")
        val sha = digest(bytes)
        val header = listOf(PREFIX, id, count.toString(), bytes.size.toString(), sha,
            b64(safeName(name).toByteArray(Charsets.UTF_8)), b64(safeMime(mime).toByteArray(Charsets.UTF_8)))
        return (0 until count).map { i ->
            (header + i.toString() + b64(bytes.copyOfRange(i * CHUNK_BYTES, minOf(bytes.size, (i + 1) * CHUNK_BYTES)))).joinToString(".")
        }
    }
    fun decode(raw: String): Frame {
        require(raw.length <= 1600 && raw.startsWith("$PREFIX.")) { "Nieobsługiwany kod transferu." }
        val fields = raw.split('.')
        require(fields.size == 9)
        val id = fields[1]
        val count = fields[2].toInt()
        val size = fields[3].toInt()
        val sha = fields[4]
        require(id.matches(Regex("[a-f0-9]{32}")) && sha.matches(Regex("[a-f0-9]{64}")))
        require(size in 1..MAX_BYTES && count in 1..MAX_FRAMES && count == (size + CHUNK_BYTES - 1) / CHUNK_BYTES)
        val name = decoder.decode(fields[5]).toString(Charsets.UTF_8)
        val mime = decoder.decode(fields[6]).toString(Charsets.UTF_8)
        require(name == safeName(name) && mime == safeMime(mime))
        val index = fields[7].toInt()
        require(index in 0 until count)
        val data = decoder.decode(fields[8])
        require(data.size == minOf(CHUNK_BYTES, size - index * CHUNK_BYTES))
        return Frame(Metadata(id, name, mime, size, count, sha), index, data)
    }
    class Receiver {
        var meta: Metadata? = null
            private set
        private val chunks = mutableMapOf<Int, ByteArray>()
        val progress: Int get() = chunks.size
        fun reset() { meta = null; chunks.clear() }
        fun accept(raw: String): Received? {
            val frame = decode(raw)
            require(meta == null || meta == frame.meta) { "Inna sesja transferu; najpierw wyzeruj odbiór." }
            meta = frame.meta
            val previous = chunks[frame.index]
            require(previous == null || previous.contentEquals(frame.bytes)) { "Sprzeczna ramka." }
            chunks[frame.index] = frame.bytes
            if (chunks.size != frame.meta.count) return null
            val result = ByteArray(frame.meta.size)
            for (i in 0 until frame.meta.count) requireNotNull(chunks[i]).copyInto(result, i * CHUNK_BYTES)
            require(digest(result) == frame.meta.sha) { "Nieprawidłowa suma SHA-256. Rozpocznij odbiór ponownie." }
            return Received(frame.meta, result)
        }
    }
}
