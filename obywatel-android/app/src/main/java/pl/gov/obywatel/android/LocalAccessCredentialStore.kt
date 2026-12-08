// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal enum class LocalAccessMode { PIN, PASSWORD }
internal enum class LocalAccessResult { SUCCESS, INVALID, THROTTLED, NOT_CONFIGURED }

/** App-local verifier plus Keystore-encrypted PIN for explicitly requested portable archives. */
internal object LocalAccessCredentialStore {
    private const val PREFS = "local_access_credentials_v1"
    private const val ALIAS = "owd.local_access.verifier.v1"
    private const val ITERATIONS = 600_000
    private const val MODE = "mode"
    private const val SALT = "salt"
    private const val TAG = "tag"
    private const val FAILURES = "failures"
    private const val RETRY_AT = "retry_at"
    private val random = SecureRandom()
    private val portablePin = EncryptedFieldMapStore("owd.local_access.portable_pin.v1", "local-access-portable-pin.enc")

    internal const val ARCHIVE_PIN = "localAccessPinArchive"

    private fun rememberPin(context: Context, pin: CharArray) {
        if (!validSecret(LocalAccessMode.PIN, pin)) return
        val next = mapOf("local" to mapOf("pin" to String(pin)))
        if (portablePin.loadStrict(context) != next) portablePin.save(context, next)
    }

    /** Never returns passwords, Android credentials, or an unverified legacy PIN. */
    @Synchronized fun archivePin(context: Context): String? {
        val configured = mode(context) ?: return ""
        if (configured != LocalAccessMode.PIN) return null
        val pin = portablePin.loadStrict(context)["local"]?.get("pin") ?: return null
        val chars = pin.toCharArray()
        try {
            if (!validSecret(LocalAccessMode.PIN, chars)) return null
            val p = prefs(context)
            val salt = Base64.getDecoder().decode(checkNotNull(p.getString(SALT, null)))
            val expected = Base64.getDecoder().decode(checkNotNull(p.getString(TAG, null)))
            val actual = verifier(chars, salt, configured, key(false))
            try { return pin.takeIf { MessageDigest.isEqual(actual, expected) } }
            finally { actual.fill(0); expected.fill(0) }
        } finally { chars.fill(0.toChar()) }
    }

    internal fun validArchivePin(pin: String): Boolean = pin.length <= 8 && pin.all { it in '0'..'9' }

    @Synchronized fun preflightArchivePin(context: Context, pin: String) {
        require(validArchivePin(pin)) { "Nieprawidłowy PIN archiwum." }
        // Existing local protection cannot be silently replaced by imported text.
        if (mode(context) != null) require(archivePin(context) == pin) { "Najpierw ustaw zgodny PIN w ustawieniach aplikacji." }
    }

    @Synchronized fun restoreArchivePin(context: Context, pin: String) {
        preflightArchivePin(context, pin)
        if (mode(context) == null && pin.isNotEmpty()) {
            val chars = pin.toCharArray()
            try { check(configure(context, LocalAccessMode.PIN, chars, null) == LocalAccessResult.SUCCESS) }
            finally { chars.fill(0.toChar()) }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun validSecret(mode: LocalAccessMode, secret: CharArray): Boolean = when (mode) {
        LocalAccessMode.PIN -> secret.size in 1..8 && secret.all { it in '0'..'9' }
        LocalAccessMode.PASSWORD -> secret.size in 10..128 && secret.any { !it.isWhitespace() }
    }

    // Previously saved 9–12 digit PINs remain usable until the owner changes them.
    internal fun validExistingSecret(mode: LocalAccessMode, secret: CharArray): Boolean =
        validSecret(mode, secret) || (mode == LocalAccessMode.PIN && secret.size in 9..12 &&
            secret.all { it in '0'..'9' })

    /** Empty PIN is a request to disable the local lock, never an enrolled verifier. */
    @Synchronized
    fun disable(context: Context, current: CharArray?): LocalAccessResult {
        if (mode(context) == null) return LocalAccessResult.SUCCESS
        if (current == null) return LocalAccessResult.INVALID
        val result = verify(context, current)
        if (result != LocalAccessResult.SUCCESS) return result
        // Clear the portable PIN only after the verifier has been disabled.
        check(prefs(context).edit().remove(MODE).remove(SALT).remove(TAG)
            .remove(FAILURES).remove(RETRY_AT).commit())
        portablePin.save(context, emptyMap())
        runCatching { AutomaticRecoveryStore.request(context) }
        return LocalAccessResult.SUCCESS
    }

    /** Corrupt or incomplete records fail closed, not as unconfigured. */
    @Synchronized
    fun mode(context: Context): LocalAccessMode? {
        val p = prefs(context)
        if (!p.contains(MODE) && !p.contains(SALT) && !p.contains(TAG)) return null
        val mode = LocalAccessMode.valueOf(checkNotNull(p.getString(MODE, null)))
        check(p.contains(SALT) && p.contains(TAG)) { "Niekompletny zapis blokady lokalnej." }
        return mode
    }

    internal fun retryDelayMillis(failures: Int): Long {
        if (failures < 5) return 0
        val exponent = ((failures - 5) / 5).coerceIn(0, 7)
        return (30_000L shl exponent).coerceAtMost(3_600_000L)
    }

    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        check(create && !store.containsAlias(ALIAS)) { "Brak klucza blokady lokalnej." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setDigests(KeyProperties.DIGEST_SHA256).setKeySize(256).build())
        }.generateKey()
    }

    private fun verifier(secret: CharArray, salt: ByteArray, mode: LocalAccessMode, key: SecretKey): ByteArray {
        val spec = PBEKeySpec(secret, salt, ITERATIONS, 256)
        val derived = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        try {
            return Mac.getInstance("HmacSHA256").run {
                init(key)
                update("owd-local-access-v1|${mode.name}|".toByteArray(Charsets.UTF_8))
                update(salt)
                doFinal(derived)
            }
        } finally {
            derived.fill(0)
        }
    }

    @Synchronized
    fun verify(context: Context, secret: CharArray): LocalAccessResult {
        val mode = mode(context) ?: return LocalAccessResult.NOT_CONFIGURED
        val p = prefs(context)
        val now = System.currentTimeMillis()
        if (p.getLong(RETRY_AT, 0) > now) return LocalAccessResult.THROTTLED
        val salt = Base64.getDecoder().decode(checkNotNull(p.getString(SALT, null)))
        val expected = Base64.getDecoder().decode(checkNotNull(p.getString(TAG, null)))
        check(salt.size == 16 && expected.size == 32)
        val matches = if (validExistingSecret(mode, secret)) {
            val actual = verifier(secret, salt, mode, key(false))
            try { MessageDigest.isEqual(actual, expected) } finally { actual.fill(0) }
        } else false
        expected.fill(0)
        if (matches) {
            check(p.edit().remove(FAILURES).remove(RETRY_AT).commit())
            if (mode == LocalAccessMode.PIN) runCatching { rememberPin(context, secret) }
            return LocalAccessResult.SUCCESS
        }
        val failures = (p.getInt(FAILURES, 0).coerceIn(0, 1000) + 1).coerceAtMost(1000)
        check(p.edit().putInt(FAILURES, failures)
            .putLong(RETRY_AT, now + retryDelayMillis(failures)).commit())
        return LocalAccessResult.INVALID
    }

    /** A change requires the previously configured secret. No silent reset path. */
    @Synchronized
    fun configure(context: Context, mode: LocalAccessMode, secret: CharArray, current: CharArray?): LocalAccessResult {
        if (mode == LocalAccessMode.PIN && secret.isEmpty()) return disable(context, current)
        require(validSecret(mode, secret))
        val existing = mode(context)
        if (existing != null) {
            if (current == null) return LocalAccessResult.INVALID
            val result = verify(context, current)
            if (result != LocalAccessResult.SUCCESS) return result
        }
        val salt = ByteArray(16).also(random::nextBytes)
        val tag = verifier(secret, salt, mode, key(existing == null))
        try {
            check(prefs(context).edit()
                .putString(MODE, mode.name)
                .putString(SALT, Base64.getEncoder().encodeToString(salt))
                .putString(TAG, Base64.getEncoder().encodeToString(tag))
                .remove(FAILURES).remove(RETRY_AT).commit())
        } finally {
            tag.fill(0)
        }
        if (mode == LocalAccessMode.PIN) rememberPin(context, secret) else portablePin.save(context, emptyMap())
        runCatching { AutomaticRecoveryStore.request(context) }
        return LocalAccessResult.SUCCESS
    }
}
