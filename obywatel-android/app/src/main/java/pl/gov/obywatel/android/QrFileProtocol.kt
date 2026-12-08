// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream

/** Optical transfer, with two erasure-recovery frames per block. Not encryption/authentication. */
internal object QrFileProtocol {
    const val MAX_BYTES = 10 * 1024 * 1024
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
        val out = StringBuilder()
        var bytes = 0
        for (c in leaf) {
            if (c.isSurrogate()) continue
            val n = c.toString().toByteArray(Charsets.UTF_8).size
            if (bytes + n > 80) break
            out.append(c); bytes += n
        }
        return out.toString().trim().takeUnless { it.isBlank() || it == "." || it == ".." } ?: "odebrany-plik"
    }
    fun safeMime(mime: String): String = mime.takeIf { it.length <= 80 && it.matches(Regex("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+")) }
        ?: "application/octet-stream"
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
    private fun xorWeighted(target: ByteArray, source: ByteArray, coefficient: Int) {
        for (i in source.indices) target[i] = (target[i].toInt() xor multiply(source[i].toInt() and 255, coefficient)).toByte()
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
                for (i in 0 until n) xorWeighted(parity, data(start + i), if (kind == 1) 1 else i + 1)
            }
            val raw = "$header.$kind.$part.${b64(body)}"
            return "$raw.${crc(raw)}"
        }
    }
    fun encode(name: String, mime: String, bytes: ByteArray, profile: Profile = Profile.BALANCED,
               compress: Boolean = false): Transmission {
        require(bytes.size in 1..MAX_BYTES) { "Limit: 10 MiB." }
        val packed = if (compress) ByteArrayOutputStream().let { out ->
            DeflaterOutputStream(out).use { it.write(bytes) }; out.toByteArray()
        } else null
        val usePacked = packed != null && packed.size + 32 < bytes.size
        val wire = if (usePacked) requireNotNull(packed) else bytes.copyOf()
        val count = (wire.size + profile.chunk - 1) / profile.chunk
        return Transmission(Metadata(UUID.randomUUID().toString().replace("-", ""), safeName(name), safeMime(mime),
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
        require(wireSize in 1..size && (if (compressed) wireSize < size else wireSize == size))
        val count = (wireSize + profile.chunk - 1) / profile.chunk
        val name = decoder.decode(fields[7]).toString(Charsets.UTF_8)
        val mime = decoder.decode(fields[8]).toString(Charsets.UTF_8)
        require(name == safeName(name) && mime == safeMime(mime))
        val meta = Metadata(id, name, mime, size, count, sha, profile, wireSize, compressed)
        val kind = fields[9].toInt(); val index = fields[10].toInt()
        require(kind in 0..2 && if (kind == 0) index in 0 until count else count > 1 && index in 0 until meta.groups)
        val data = decoder.decode(fields[11])
        require(data.size == if (kind == 0) meta.length(index) else profile.chunk)
        return Frame(meta, kind, index, data)
    }
    // Reverse QR: bitmap of missing groups, tied to the exact transmission session.
    // Even the largest supported file needs only about 146 bytes of bitmap.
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
            return Received(f.meta, result)
        }
    }
}
