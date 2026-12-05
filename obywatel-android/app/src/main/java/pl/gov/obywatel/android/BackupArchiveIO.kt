// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Bounded, storage-independent backup I/O. No profile or preferences are mutated. */
internal object BackupArchiveIO {
    const val MIN_NEW_PASSWORD_LENGTH = 12
    const val MAX_PASSWORD_LENGTH = 1024
    private const val LEGACY_LIMIT = 256 * 1024 * 1024

    sealed interface ImportInput {
        data class Legacy(val fields: Map<String, String>) : ImportInput
        data class Encrypted(val envelope: ByteArray) : ImportInput
    }

    fun read(input: InputStream, onProgress: (Int) -> Unit = {}): ImportInput {
        val buffered = BufferedInputStream(input)
        buffered.mark(4)
        val prefix = ByteArray(4)
        var count = 0
        while (count < prefix.size) {
            val value = buffered.read()
            if (value < 0) break
            prefix[count++] = value.toByte()
        }
        buffered.reset()
        val encrypted = count == prefix.size && EncryptedArchiveCodec.hasEnvelopePrefix(prefix)
        val bytes = readBounded(buffered, if (encrypted) EncryptedArchiveCodec.MAX_ENVELOPE_BYTES else LEGACY_LIMIT)
        require(bytes.isNotEmpty()) { "Wybrany plik jest pusty." }
        if (encrypted) return ImportInput.Encrypted(bytes)
        try {
            val text = runCatching { strictUtf8(bytes) }
                .getOrElse { String(bytes, java.nio.charset.Charset.forName("windows-1250")) }
            return ImportInput.Legacy(VCardCodec.decodeForImport(text, onProgress))
        } finally {
            bytes.fill(0)
        }
    }

    fun encodeEncrypted(fields: Map<String, String>, password: CharArray): ByteArray {
        require(password.size in MIN_NEW_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH) {
            "Hasło nowego archiwum musi mieć od 12 do 1024 znaków."
        }
        require(password.any { !it.isWhitespace() }) { "Hasło nie może składać się wyłącznie z białych znaków." }
        val max = EncryptedArchiveCodec.MAX_PAYLOAD_BYTES
        require(fields.entries.sumOf { (key, value) -> key.length.toLong() + value.length } <= max.toLong()) {
            "Dane przekraczają limit 64 MiB kopii zapasowej."
        }
        val payload = VCardCodec.encodeArchive(fields).toByteArray(Charsets.UTF_8)
        try {
            require(payload.size <= max) { "Archiwum przekracza limit 64 MiB." }
            // Validate before writing: an archive must preserve its snapshot.
            require(VCardCodec.decodeArchive(strictUtf8(payload)) == fields) {
                "Nie udało się potwierdzić zgodności danych archiwum."
            }
            return EncryptedArchiveCodec.encrypt(payload, password)
        } finally {
            payload.fill(0)
        }
    }

    fun decodeEncrypted(envelope: ByteArray, password: CharArray): Map<String, String> {
        val payload = EncryptedArchiveCodec.decrypt(envelope, password)
        try {
            return VCardCodec.decodeArchive(strictUtf8(payload))
        } finally {
            payload.fill(0)
        }
    }

    /** Caller owns the stream. Check the bound before copying each chunk. */
    fun readBounded(input: InputStream, limit: Int): ByteArray {
        require(limit >= 0)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        try {
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    val value = input.read()
                    if (value < 0) break
                    require(total < limit) { "Plik przekracza dopuszczalny rozmiar." }
                    output.write(value)
                    total++
                    continue
                }
                require(count <= limit - total) { "Plik przekracza dopuszczalny rozmiar." }
                output.write(buffer, 0, count)
                total += count
            }
            return output.toByteArray()
        } finally {
            buffer.fill(0)
        }
    }

    private fun strictUtf8(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes)).toString()
}
