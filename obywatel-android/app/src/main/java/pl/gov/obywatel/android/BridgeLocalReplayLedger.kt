// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException

internal enum class BridgeReplayReservation { RESERVED, ALREADY_SEEN, FULL, INVALID_KEY, UNAVAILABLE }

/**
 * Standalone local-model replay reservation store. A reservation is NOT a receipt,
 * authorization or a proof of execution. No caller-supplied payloads or grants are stored.
 * The database is caller-owned; the caller must explicitly initialize a new empty store.
 * No automatic repair, deletion, eviction, network access or production wiring.
 */
internal class BridgeLocalReplayLedger(
    private val database: SQLiteDatabase,
    private val maxEntries: Int = 64
) {
    init { require(maxEntries in 1..256) }

    fun reserve(key: String): BridgeReplayReservation {
        if (!KEY.matches(key)) return BridgeReplayReservation.INVALID_KEY
        return try {
            // A nested transaction cannot guarantee a durable reservation at return.
            if (database.inTransaction()) return BridgeReplayReservation.UNAVAILABLE
            database.beginTransaction()
            try {
                val exists = database.rawQuery(
                    "SELECT 1 FROM bridge_local_replay_v1 WHERE operation_digest = ?", arrayOf(key)
                ).use { it.moveToFirst() }
                val result = if (exists) BridgeReplayReservation.ALREADY_SEEN else {
                    val count = database.rawQuery("SELECT COUNT(*) FROM bridge_local_replay_v1", null)
                        .use { cursor -> check(cursor.moveToFirst()); cursor.getLong(0) }
                    if (count >= maxEntries) BridgeReplayReservation.FULL else {
                        database.insertOrThrow(TABLE, null, ContentValues().apply {
                            put("operation_digest", key)
                        })
                        // INSERT can be silently ignored (e.g. a trigger). Verify the row
                        // inside this transaction before reporting a committed reservation.
                        check(database.rawQuery(
                            "SELECT 1 FROM bridge_local_replay_v1 WHERE operation_digest = ?", arrayOf(key)
                        ).use { it.moveToFirst() })
                        BridgeReplayReservation.RESERVED
                    }
                }
                database.setTransactionSuccessful()
                result
            } finally {
                database.endTransaction()
            }
        } catch (_: SQLiteException) {
            BridgeReplayReservation.UNAVAILABLE
        } catch (_: IllegalStateException) {
            BridgeReplayReservation.UNAVAILABLE
        }
    }

    companion object {
        private const val TABLE = "bridge_local_replay_v1"
        private val KEY = Regex("[0-9a-f]{64}")

        /** For a deliberately new empty local test store only; never use as recovery. */
        fun initializeEmpty(database: SQLiteDatabase) {
            database.execSQL("CREATE TABLE bridge_local_replay_v1 (operation_digest TEXT NOT NULL PRIMARY KEY CHECK(length(operation_digest) = 64))")
        }
    }
}
