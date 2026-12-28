// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Boundary between the SAF stream, portable encryption and the vCard payload. */
internal object PortableArchiveIO {
    const val MIN_NEW_PASSWORD_LENGTH = 12
    const val LEGACY_MAX_BYTES = 256 * 1024 * 1024

    // Recognize the family, not just version 1. Unknown versions must never
    // be passed to the legacy contact decoder.
    fun hasEncryptedMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x4f.toByte() && bytes[1] == 0x57.toByte() &&
            bytes[2] == 0x44.toByte() && bytes[3] == 0x42.toByte()

    fun readBounded(input: InputStream, limit: Int): ByteArray {
        require(limit > 0)
        val buffer = ByteArray(8192)
        val output = ByteArrayOutputStream()
        try {
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    val byte = input.read()
                    if (byte < 0) break
                    require(total < limit) { "Plik przekracza dopuszczalny rozmiar." }
                    output.write(byte)
                    total++
                } else {
                    require(count <= limit - total) { "Plik przekracza dopuszczalny rozmiar." }
                    output.write(buffer, 0, count)
                    total += count
                }
            }
            return output.toByteArray()
        } finally {
            buffer.fill(0)
        }
    }

    fun readForImport(input: InputStream): ByteArray {
        val stream = java.io.PushbackInputStream(input, 4)
        val prefix = ByteArray(4)
        var count = 0
        while (count < prefix.size) {
            val value = stream.read()
            if (value < 0) break
            prefix[count++] = value.toByte()
        }
        stream.unread(prefix, 0, count)
        val limit = if (count == prefix.size && hasEncryptedMagic(prefix)) {
            EncryptedArchiveCodec.MAX_ENVELOPE_BYTES
        } else LEGACY_MAX_BYTES
        return readBounded(stream, limit)
    }

    fun encodeProtected(fields: Map<String, String>, password: CharArray): ByteArray {
        require(password.size in MIN_NEW_PASSWORD_LENGTH..1024) {
            "Hasło nowego archiwum musi mieć od 12 do 1024 znaków."
        }
        require(password.any { !it.isWhitespace() }) {
            "Hasło nie może składać się wyłącznie z białych znaków."
        }
        val max = EncryptedArchiveCodec.MAX_PAYLOAD_BYTES
        require(fields.entries.sumOf { (key, value) -> key.length.toLong() + value.length } <= max.toLong()) {
            "Dane przekraczają limit 64 MiB kopii zapasowej."
        }
        val encoded = VCardCodec.encodeArchive(fields)
        val payload = encoded.toByteArray(Charsets.UTF_8)
        return try {
            require(payload.size <= EncryptedArchiveCodec.MAX_PAYLOAD_BYTES) {
                "Kopia przekracza limit 64 MiB."
            }
            // Do not write a backup that cannot reproduce the source fields.
            require(decodePayload(payload) == fields) {
                "Weryfikacja treści kopii nie powiodła się."
            }
            EncryptedArchiveCodec.encrypt(payload, password)
        } finally {
            payload.fill(0)
        }
    }

    fun decodeProtected(envelope: ByteArray, password: CharArray): Map<String, String> {
        val payload = EncryptedArchiveCodec.decrypt(envelope, password)
        return try {
            decodePayload(payload)
        } finally {
            payload.fill(0)
        }
    }

    private fun decodePayload(payload: ByteArray): Map<String, String> {
        val raw = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(payload)).toString()
        return VCardCodec.decodeArchive(raw)
    }

    fun decodeLegacy(bytes: ByteArray, onProgress: (Int) -> Unit = {}): Map<String, String> {
        require(!hasEncryptedMagic(bytes)) { "Archiwum chronione wymaga hasła." }
        require(bytes.isNotEmpty() && bytes.size <= LEGACY_MAX_BYTES) { "Nieprawidłowy rozmiar vCard." }
        val raw = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        }.getOrElse { String(bytes, java.nio.charset.Charset.forName("windows-1250")) }
        return VCardCodec.decodeForImport(raw, onProgress) - ProtectedAccounts.FIELD
    }
}
