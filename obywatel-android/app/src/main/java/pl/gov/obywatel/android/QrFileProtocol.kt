// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import java.util.zip.Deflater
import java.util.zip.InflaterInputStream
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream

/** Optical transfer, with two erasure-recovery frames per block. Not encryption/authentication. */
internal object QrFileProtocol {
    const val MAX_BYTES = 128 * 1024
    const val MAX_WIRE_BYTES = 64 * 1024
    const val MAX_SVG_BYTES = 32 * 1024
    const val GROUP = 12
    const val PREFIX = "OWDF2"
    enum class Profile(val chunk: Int, val correction: String) {
        ROBUST(750, "Q"), BALANCED(1350, "M"), DENSE(1800, "L")
    }
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()
    private fun b64(value: ByteArray) = encoder.encodeToString(value)
    private fun digest(value: ByteArray) = MessageDigest.getInstance("SHA-256").digest(value).joinToString("") { "%02x".format(it) }
    private fun crc(value: String) = CRC32().apply { update(value.toByteArray(Charsets.US_ASCII)) }.value.toString(16).padStart(8, '0')
    fun safeName(name: String): String {
        val leaf = name.substringAfterLast('/').substringAfterLast('\\')
            .filter { !it.isISOControl() && it !in "<>:\"|?*" }.trim()
        val suffix = leaf.substringAfterLast('.', "").let { if (it.lowercase(java.util.Locale.ROOT) in setOf("txt", "md", "doc", "docx", "csv", "xml", "svg")) ".$it" else "" }
        val stem = if (suffix.isEmpty()) leaf else leaf.dropLast(suffix.length)
        val out = StringBuilder()
        var bytes = suffix.toByteArray(Charsets.UTF_8).size
        var index = 0
        while (index < stem.length) {
            val codePoint = stem.codePointAt(index)
            index += Character.charCount(codePoint)
            if (codePoint in 0xD800..0xDFFF) continue
            val n = when {
                codePoint <= 0x7F -> 1
                codePoint <= 0x7FF -> 2
                codePoint <= 0xFFFF -> 3
                else -> 4
            }
            if (bytes + n > 80) break
            out.appendCodePoint(codePoint); bytes += n
        }
        return (out.toString().trim().takeUnless { it.isBlank() || it == "." || it == ".." } ?: "odebrany-plik") + suffix
    }
    private val allowed = mapOf(
        "txt" to "text/plain", "md" to "text/markdown", "csv" to "text/csv",
        "xml" to "application/xml", "svg" to "image/svg+xml",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    )
    val pickerTypes: Array<String> get() = (allowed.values + listOf("text/xml", "text/x-markdown", "application/octet-stream")).distinct().toTypedArray()
    private fun extension(name: String) = name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
    fun allowedMime(name: String): String = requireNotNull(allowed[extension(name)]) { "Dozwolone: TXT, MD, DOC, DOCX, CSV, XML, SVG." }
    fun fileLimit(name: String): Int {
        allowedMime(name)
        return if (extension(name) == "svg") MAX_SVG_BYTES else MAX_BYTES
    }
    private fun validateMime(name: String, mime: String): String {
        val expected = allowedMime(name)
        val actual = mime.substringBefore(';').trim().lowercase(java.util.Locale.ROOT)
        val aliases = when (extension(name)) {
            "xml" -> setOf("text/xml", "text/plain")
            "md" -> setOf("text/x-markdown", "text/plain")
            "csv" -> setOf("text/plain", "application/csv", "application/vnd.ms-excel")
            "svg" -> setOf("text/xml", "application/xml", "text/plain")
            else -> emptySet()
        }
        require(actual == expected || actual == "application/octet-stream" || actual in aliases) { "Typ pliku nie odpowiada rozszerzeniu." }
        return expected
    }
    private fun startsWith(bytes: ByteArray, signature: ByteArray) =
        bytes.size >= signature.size && signature.indices.all { bytes[it] == signature[it] }
    private fun validateContent(name: String, bytes: ByteArray) {
        require(bytes.size in 1..fileLimit(name)) { "Plik jest pusty lub przekracza limit rozmiaru." }
        when (extension(name)) {
            "doc" -> require(startsWith(bytes, byteArrayOf(0xd0.toByte(), 0xcf.toByte(), 0x11, 0xe0.toByte(), 0xa1.toByte(), 0xb1.toByte(), 0x1a, 0xe1.toByte()))) { "DOC nie ma sygnatury OLE." }
            "docx" -> {
                require(startsWith(bytes, byteArrayOf(0x50, 0x4b, 0x03, 0x04))) { "DOCX nie ma sygnatury ZIP." }
                var count = 0; var total = 0; var types = false; var document = false
                java.util.zip.ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                    val buffer = ByteArray(4096)
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        require(++count <= 256) { "Za dużo elementów DOCX." }
                        if (entry.name == "[Content_Types].xml") types = true
                        if (entry.name == "word/document.xml") document = true
                        while (true) {
                            val n = zip.read(buffer)
                            if (n < 0) break
                            total += n
                            require(total <= 8 * 1024 * 1024) { "Za duży rozpakowany DOCX." }
                        }
                        zip.closeEntry()
                    }
                }
                require(types && document) { "Brak wymaganych składników DOCX." }
            }
            else -> {
                val charset = when {
                    startsWith(bytes, byteArrayOf(0xff.toByte(), 0xfe.toByte())) -> Charsets.UTF_16LE
                    startsWith(bytes, byteArrayOf(0xfe.toByte(), 0xff.toByte())) -> Charsets.UTF_16BE
                    else -> Charsets.UTF_8
                }
                val text = charset.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
                require(text.isNotBlank() && text.none { it.isISOControl() && it !in "\r\n\t" }) { "Plik nie zawiera dozwolonego tekstu." }
                if (extension(name) in setOf("xml", "svg"))
                    require(text.trimStart().startsWith("<")) { "Brak tekstu XML." }
            }
        }
    }
    data class Metadata(val id: String, val name: String, val mime: String, val size: Int, val count: Int, val sha: String, val profile: Profile, val wireSize: Int, val compressed: Boolean) {
        val groups get() = (count + GROUP - 1) / GROUP
        val frameCount get() = count + if (count == 1) 0 else groups * 2
        fun length(index: Int) = minOf(profile.chunk, wireSize - index * profile.chunk)
    }
    // kind: 0 = data, 1 = XOR parity, 2 = weighted GF(256) parity; parity index is group number.
    data class Frame(val meta: Metadata, val kind: Int, val index: Int, val bytes: ByteArray)
    data class Received(val meta: Metadata, val bytes: ByteArray)

    // GF(256), primitive polynomial 0x11d. Distinct nonzero coefficients 1..12.
    private fun multiply(a0: Int, b0: Int): Int {
        var a = a0; var b = b0; var result = 0
        while (b != 0) {
            if ((b and 1) != 0) result = result xor a
            a = (a shl 1) xor if ((a and 128) != 0) 0x11d else 0
            b = b ushr 1
        }
        return result
    }
    private fun inverse(a: Int): Int {
        require(a != 0)
        var r = 1; var x = a; var p = 254
        while (p > 0) { if ((p and 1) != 0) r = multiply(r, x); x = multiply(x, x); p = p ushr 1 }
        return r
    }
    private fun xorWeighted(target: ByteArray, source: ByteArray, coefficient: Int, offset: Int = 0, length: Int = source.size) {
        for (i in 0 until length) target[i] = (target[i].toInt() xor multiply(source[offset + i].toInt() and 255, coefficient)).toByte()
    }
    class Transmission internal constructor(val meta: Metadata, private val bytes: ByteArray) : AbstractList<String>() {
        override val size get() = meta.frameCount
        private val header = listOf(PREFIX, meta.id, meta.profile.name, meta.size.toString(), meta.wireSize.toString(), if (meta.compressed) "Z" else "N", meta.sha,
            b64(meta.name.toByteArray(Charsets.UTF_8)), b64(meta.mime.toByteArray(Charsets.UTF_8))).joinToString(".")
        private fun data(index: Int) = bytes.copyOfRange(index * meta.profile.chunk, index * meta.profile.chunk + meta.length(index))
        override fun get(index: Int): String {
            require(index in 0 until size)
            // Interleave repair frames after each block to avoid waiting for the end of a large file.
            val group = index / (GROUP + 2)
            val slot = index % (GROUP + 2)
            val start = group * GROUP
            val n = minOf(GROUP, meta.count - start)
            val kind = if (slot < n) 0 else slot - n + 1
            val part = if (kind == 0) start + slot else group
            val body = if (kind == 0) data(part) else ByteArray(meta.profile.chunk).also { parity ->
                for (i in 0 until n) {
                    val partIndex = start + i
                    xorWeighted(parity, bytes, if (kind == 1) 1 else i + 1,
                        offset = partIndex * meta.profile.chunk, length = meta.length(partIndex))
                }
            }
            val raw = "$header.$kind.$part.${b64(body)}"
            return "$raw.${crc(raw)}"
        }
    }
    fun encode(name: String, mime: String, bytes: ByteArray, profile: Profile = Profile.BALANCED,
               compress: Boolean = false): Transmission {
        val canonicalName = safeName(name)
        val canonicalMime = validateMime(canonicalName, mime)
        validateContent(canonicalName, bytes)
        val packed = if (compress) ByteArrayOutputStream().let { out ->
            val deflater = Deflater(Deflater.BEST_COMPRESSION)
            try {
                DeflaterOutputStream(out, deflater).use { it.write(bytes) }
                out.toByteArray()
            } finally { deflater.end() }
        } else null
        val usePacked = packed != null && packed.size < bytes.size
        val wire = if (usePacked) requireNotNull(packed) else bytes.copyOf()
        require(wire.size <= MAX_WIRE_BYTES) { "Dane po kompresji przekraczają 64 KiB." }
        val count = (wire.size + profile.chunk - 1) / profile.chunk
        return Transmission(Metadata(UUID.randomUUID().toString().replace("-", ""), canonicalName, canonicalMime,
            bytes.size, count, digest(bytes), profile, wire.size, usePacked), wire)
    }
    fun decode(raw: String): Frame {
        require(raw.length <= 2953 && raw.startsWith("$PREFIX.")) { "Nieobsługiwany kod transferu." }
        val fields = raw.split('.')
        require(fields.size == 13 && crc(raw.substringBeforeLast('.')) == fields[12]) { "Błąd CRC ramki." }
        val id = fields[1]; val profile = Profile.valueOf(fields[2]); val size = fields[3].toInt()
        val wireSize = fields[4].toInt(); require(fields[5] == "N" || fields[5] == "Z")
        val compressed = fields[5] == "Z"; val sha = fields[6]
        require(id.matches(Regex("[a-f0-9]{32}")) && sha.matches(Regex("[a-f0-9]{64}")) && size in 1..MAX_BYTES)
        require(wireSize in 1..minOf(size, MAX_WIRE_BYTES) && (if (compressed) wireSize < size else wireSize == size))
        val count = (wireSize + profile.chunk - 1) / profile.chunk
        val name = decoder.decode(fields[7]).toString(Charsets.UTF_8)
        val mime = decoder.decode(fields[8]).toString(Charsets.UTF_8)
        require(name == safeName(name) && mime == allowedMime(name) && size <= fileLimit(name))
        val meta = Metadata(id, name, mime, size, count, sha, profile, wireSize, compressed)
        val kind = fields[9].toInt(); val index = fields[10].toInt()
        require(kind in 0..2 && if (kind == 0) index in 0 until count else count > 1 && index in 0 until meta.groups)
        val data = decoder.decode(fields[11])
        require(data.size == if (kind == 0) meta.length(index) else profile.chunk)
        return Frame(meta, kind, index, data)
    }
    // Reverse QR: bitmap of missing groups, tied to the exact transmission session.
    // A compact bitmap of missing groups, bounded by the 64 KiB wire limit.
    fun repairRequest(meta: Metadata, missing: List<Int>): String {
        require(missing.isNotEmpty() && missing.all { it in 0 until meta.count })
        val mask = ByteArray((meta.groups + 7) / 8)
        missing.forEach { index ->
            val g = index / GROUP
            mask[g / 8] = (mask[g / 8].toInt() or (1 shl (g % 8))).toByte()
        }
        val raw = "OWDR2.${meta.id}.${b64(mask)}"
        return "$raw.${crc(raw)}"
    }
    fun repairIndices(meta: Metadata, raw: String): List<Int> {
        require(raw.length <= 512)
        val fields = raw.split('.')
        require(fields.size == 4 && fields[0] == "OWDR2" && fields[1] == meta.id &&
            crc(raw.substringBeforeLast('.')) == fields[3])
        val mask = decoder.decode(fields[2])
        require(mask.size == (meta.groups + 7) / 8)
        require((meta.groups until mask.size * 8).none { g -> (mask[g / 8].toInt() and (1 shl (g % 8))) != 0 })
        return (0 until meta.groups).filter { g -> (mask[g / 8].toInt() and (1 shl (g % 8))) != 0 }
            .flatMap { g ->
                val from = g * (GROUP + 2)
                (from until minOf(from + GROUP + 2, meta.frameCount)).toList()
            }.also { require(it.isNotEmpty()) }
    }
    class Receiver {
        var meta: Metadata? = null
            private set
        private val chunks = mutableMapOf<Int, ByteArray>()
        private val parity = mutableMapOf<Pair<Int, Int>, ByteArray>()
        var recovered = 0
            private set
        var duplicates = 0
            private set
        val progress get() = chunks.size
        fun reset() { meta = null; chunks.clear(); parity.clear(); recovered = 0; duplicates = 0 }
        fun missing(): List<Int> = meta?.let { m -> (0 until m.count).filterNot(chunks::containsKey) }.orEmpty()
        private fun repair(m: Metadata, group: Int) {
            val start = group * GROUP; val end = minOf(start + GROUP, m.count)
            val missing = (start until end).filterNot(chunks::containsKey)
            if (missing.isEmpty() || missing.size > 2) return
            val p = parity[group to 1]?.copyOf()
            val q = parity[group to 2]?.copyOf()
            if (missing.size == 2 && (p == null || q == null)) return
            if (p == null && q == null) return
            for (i in start until end) chunks[i]?.let { data ->
                if (p != null) xorWeighted(p, data, 1)
                if (q != null) xorWeighted(q, data, i - start + 1)
            }
            val a = missing[0]; val ca = a - start + 1
            if (missing.size == 1) {
                val result = p ?: ByteArray(m.profile.chunk).also { out -> xorWeighted(out, requireNotNull(q), inverse(ca)) }
                chunks[a] = result.copyOf(m.length(a))
            } else {
                val b = missing[1]; val cb = b - start + 1
                val pp = requireNotNull(p); val qq = requireNotNull(q)
                // Q xor cb*P = (ca xor cb)*A; B = P xor A.
                xorWeighted(qq, pp, cb)
                val aa = ByteArray(m.profile.chunk).also { xorWeighted(it, qq, inverse(ca xor cb)) }
                xorWeighted(pp, aa, 1)
                chunks[a] = aa.copyOf(m.length(a)); chunks[b] = pp.copyOf(m.length(b))
            }
            recovered += missing.size
        }
        fun accept(raw: String): Received? {
            val f = decode(raw)
            require(meta == null || meta == f.meta) { "Inna sesja transferu." }
            meta = f.meta
            val previous = if (f.kind == 0) chunks[f.index] else parity[f.index to f.kind]
            if (previous != null) {
                require(previous.contentEquals(f.bytes)) { "Sprzeczna ramka." }
                duplicates++
            } else {
                if (f.kind == 0) chunks[f.index] = f.bytes else parity[f.index to f.kind] = f.bytes
                repair(f.meta, if (f.kind == 0) f.index / GROUP else f.index)
            }
            if (chunks.size != f.meta.count) return null
            val wire = ByteArray(f.meta.wireSize)
            for (i in 0 until f.meta.count) requireNotNull(chunks[i]).copyInto(wire, i * f.meta.profile.chunk)
            val result = if (f.meta.compressed) {
                val out = ByteArray(f.meta.size)
                InflaterInputStream(ByteArrayInputStream(wire)).use { input ->
                    var offset = 0
                    while (offset < out.size) {
                        val n = input.read(out, offset, out.size - offset)
                        require(n > 0) { "Niepełne dane po dekompresji." }
                        offset += n
                    }
                    require(input.read() == -1) { "Przekroczono deklarowany rozmiar." }
                }
                out
            } else wire
            require(digest(result) == f.meta.sha) { "Błąd SHA-256. Rozpocznij odbiór ponownie." }
            validateContent(f.meta.name, result)
            return Received(f.meta, result)
        }
    }
}
