// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/** Only opaque account/row hashes and authenticated ciphertext are stored in SQLite. */
internal object MailIndexStore {
    private const val ALIAS = "owd.mail.sqlite.index.v1"
    private val legacy = EncryptedFieldMapStore("owd.mail.index.v1", "mail-index.enc")

    private class Database(context: Context) : SQLiteOpenHelper(
        context, File(context.noBackupFilesDir, "mail-index-v2.db").absolutePath, null, 1
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE mail_rows(account TEXT NOT NULL, row_id TEXT NOT NULL, payload BLOB NOT NULL, PRIMARY KEY(account,row_id))")
        }
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = error("Nieobsługiwana migracja indeksu poczty.")
    }

    private fun key(create: Boolean): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        check(create && !ks.containsAlias(ALIAS)) { "Brak klucza indeksu poczty." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }

    private fun rowId(id: String): String = MessageDigest.getInstance("SHA-256")
        .digest(id.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun encode(account: String, id: String, fields: Map<String, String>, key: SecretKey): ByteArray {
        val payload = JSONObject().put("id", id).put("fields", JSONObject(fields)).toString().toByteArray(Charsets.UTF_8)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            cipher.updateAAD("$account:${rowId(id)}".toByteArray(Charsets.UTF_8))
            cipher.iv + cipher.doFinal(payload)
        } finally { payload.fill(0) }
    }

    private fun decode(account: String, hash: String, bytes: ByteArray, key: SecretKey): Pair<String, Map<String, String>> {
        require(bytes.size >= 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        cipher.updateAAD("$account:$hash".toByteArray(Charsets.UTF_8))
        val plain = cipher.doFinal(bytes, 12, bytes.size - 12)
        return try {
            val root = JSONObject(String(plain, Charsets.UTF_8))
            val id = root.getString("id")
            require(rowId(id) == hash)
            val fields = root.getJSONObject("fields")
            id to buildMap { fields.keys().forEach { k -> put(k, fields.getString(k)) } }
        } finally { plain.fill(0) }
    }

    private fun read(db: SQLiteDatabase, account: String, accept: (Map<String, String>) -> Boolean = { true }): Map<String, Map<String, String>> = buildMap {
        db.query("mail_rows", arrayOf("row_id", "payload"), "account=?", arrayOf(account), null, null, null).use { cursor ->
            if (cursor.moveToFirst()) {
                val secret = key(false)
                do {
                    val (id, fields) = decode(account, cursor.getString(0), cursor.getBlob(1), secret)
                    if (accept(fields)) put(id, fields)
                } while (cursor.moveToNext())
            }
        }
    }

    @Synchronized
    fun load(context: Context, account: String): Map<String, Map<String, String>> {
        val current = Database(context).use { read(it.readableDatabase, account) }
        if (current.isNotEmpty()) return current
        val old = legacy.loadStrict(context)
        if (old["meta"]?.get("account") != account) return emptyMap()
        save(context, account, old)
        return old
    }

    @Synchronized
    fun loadMatching(context: Context, account: String, accept: (Map<String, String>) -> Boolean): Map<String, Map<String, String>> =
        Database(context).use { read(it.readableDatabase, account, accept) }

    @Synchronized
    fun readRecord(context: Context, account: String, id: String): Map<String, String>? =
        Database(context).use { helper ->
            val hash = rowId(id)
            helper.readableDatabase.query("mail_rows", arrayOf("payload"), "account=? AND row_id=?",
                arrayOf(account, hash), null, null, null).use { cursor ->
                if (!cursor.moveToFirst()) null else decode(account, hash, cursor.getBlob(0), key(false)).second
            }
        }

    @Synchronized
    fun putRecord(context: Context, account: String, id: String, fields: Map<String, String>) {
        Database(context).use { helper ->
            val values = ContentValues().apply {
                put("account", account); put("row_id", rowId(id))
                put("payload", encode(account, id, fields, key(true)))
            }
            check(helper.writableDatabase.insertWithOnConflict("mail_rows", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        }
    }

    @Synchronized
    fun save(context: Context, account: String, rows: Map<String, Map<String, String>>, previousRows: Map<String, Map<String, String>>? = null) {
        require(rows["meta"]?.get("account") == account)
        Database(context).use { helper ->
            val db = helper.writableDatabase
            db.beginTransaction()
            try {
                val previous = previousRows ?: read(db, account)
                val secret = key(true)
                (previous.keys - rows.keys).forEach {
                    db.delete("mail_rows", "account=? AND row_id=?", arrayOf(account, rowId(it)))
                }
                rows.forEach { (id, fields) ->
                    if (previous[id] != fields) {
                        val values = ContentValues().apply {
                            put("account", account); put("row_id", rowId(id))
                            put("payload", encode(account, id, fields, secret))
                        }
                        check(db.insertWithOnConflict("mail_rows", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
                    }
                }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
    }
}
