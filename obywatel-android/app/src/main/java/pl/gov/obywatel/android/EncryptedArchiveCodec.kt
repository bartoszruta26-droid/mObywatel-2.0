// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-portable authenticated envelope for local archive payloads.
 * Version 1 fixes the KDF parameters; never accept attacker-controlled work factors.
 * No disk I/O or store mutation occurs here. Callers must bound input before reading,
 * clear their password buffers, and validate the authenticated payload before import.
 */
internal object EncryptedArchiveCodec {
    private val MAGIC = byteArrayOf(0x4f, 0x57, 0x44, 0x42, 0x01)
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BYTES = 16
    private const val ITERATIONS = 600_000
    private const val KEY_BITS = 256
    private const val HEADER_BYTES = 5 + SALT_BYTES + NONCE_BYTES
    internal const val MAX_PAYLOAD_BYTES = 64 * 1024 * 1024
    internal const val MAX_ENVELOPE_BYTES = MAX_PAYLOAD_BYTES + HEADER_BYTES + TAG_BYTES
    private val random = SecureRandom()

    /** Recognize the format family even when the version byte is unsupported. */
    fun hasEnvelopePrefix(bytes: ByteArray): Boolean =
        bytes.size >= 4 && (0 until 4).all { bytes[it] == MAGIC[it] }

    fun encrypt(payload: ByteArray, password: CharArray): ByteArray {
        require(payload.isNotEmpty() && payload.size <= MAX_PAYLOAD_BYTES) { "Nieprawidłowy rozmiar archiwum." }
        checkPassword(password)
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val header = MAGIC + salt + nonce
        return header + crypt(Cipher.ENCRYPT_MODE, payload, 0, payload.size, password, salt, nonce, header)
    }

    /** Returns plaintext only after GCM authentication succeeds. */
    fun decrypt(envelope: ByteArray, password: CharArray): ByteArray {
        require(envelope.size in (HEADER_BYTES + TAG_BYTES + 1)..MAX_ENVELOPE_BYTES) { "Nieprawidłowy rozmiar archiwum." }
        checkPassword(password)
        require(MAGIC.indices.all { envelope[it] == MAGIC[it] }) { "Nieobsługiwany format archiwum." }
        val header = envelope.copyOfRange(0, HEADER_BYTES)
        val salt = header.copyOfRange(MAGIC.size, MAGIC.size + SALT_BYTES)
        val nonce = header.copyOfRange(MAGIC.size + SALT_BYTES, HEADER_BYTES)
        return crypt(Cipher.DECRYPT_MODE, envelope, HEADER_BYTES, envelope.size - HEADER_BYTES,
            password, salt, nonce, header)
    }

    private fun checkPassword(password: CharArray) {
        require(password.size in 1..1024) { "Nieprawidłowa długość hasła." }
    }

    private fun crypt(mode: Int, bytes: ByteArray, offset: Int, count: Int,
                      password: CharArray, salt: ByteArray, nonce: ByteArray, header: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
        val keyBytes = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BYTES * 8, nonce))
            cipher.updateAAD(header)
            return cipher.doFinal(bytes, offset, count)
        } finally {
            keyBytes.fill(0)
        }
    }
}
