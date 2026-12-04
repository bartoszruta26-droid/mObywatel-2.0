// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BridgeLocalReplayLedgerInstrumentedTest {
    private val key = BridgeReplayKey.from("test-client", "test-session", "test-op")!!
    private val other = BridgeReplayKey.from("test-client", "test-session", "test-op-2")!!

    private fun withFile(block: (File) -> Unit) {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val file = File.createTempFile("bridge-local-fixture-", ".db", dir)
        try { block(file) } finally { SQLiteDatabase.deleteDatabase(file) }
    }

    @Test fun reservationSurvivesReopeningDatabase() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            assertEquals(BridgeReplayReservation.RESERVED, BridgeLocalReplayLedger(db).reserve(key))
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            val ledger = BridgeLocalReplayLedger(db)
            assertEquals(BridgeReplayReservation.ALREADY_SEEN, ledger.reserve(key))
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(other))
        }
    }

    @Test fun capacityDoesNotEvictPreviouslyReservedKeys() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val ledger = BridgeLocalReplayLedger(db, 1)
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(key))
            assertEquals(BridgeReplayReservation.FULL, ledger.reserve(other))
            assertEquals(BridgeReplayReservation.ALREADY_SEEN, ledger.reserve(key))
        }
    }

    @Test fun invalidKeysAreRejectedWithoutConsumingCapacity() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val ledger = BridgeLocalReplayLedger(db, 1)
            assertEquals(BridgeReplayReservation.INVALID_KEY, ledger.reserve(""))
            assertEquals(BridgeReplayReservation.INVALID_KEY, ledger.reserve("a".repeat(65)))
            assertEquals(BridgeReplayReservation.INVALID_KEY, ledger.reserve("G".repeat(64)))
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(key))
        }
    }

    @Test fun missingSchemaDoesNotReinitializeAutomatically() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            assertEquals(BridgeReplayReservation.UNAVAILABLE, BridgeLocalReplayLedger(db).reserve(key))
            assertEquals(BridgeReplayReservation.UNAVAILABLE, BridgeLocalReplayLedger(db).reserve(key))
        }
    }

    @Test fun closedDatabaseFailsClosed() = withFile { file ->
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        BridgeLocalReplayLedger.initializeEmpty(db)
        val ledger = BridgeLocalReplayLedger(db)
        db.close()
        assertEquals(BridgeReplayReservation.UNAVAILABLE, ledger.reserve(key))
    }

    @Test fun storedFieldsContainOnlyDigest() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            assertEquals(BridgeReplayReservation.RESERVED, BridgeLocalReplayLedger(db).reserve(key))
            db.rawQuery("SELECT * FROM bridge_local_replay_v1", null).use { cursor ->
                assertEquals(listOf("operation_digest"), cursor.columnNames.toList())
                assertTrue(cursor.moveToFirst())
                assertEquals(key, cursor.getString(0))
                assertFalse(cursor.moveToNext())
            }
        }
    }
    @Test fun nestedTransactionCannotReportDurableReservation() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val ledger = BridgeLocalReplayLedger(db)
            db.beginTransaction()
            try {
                assertEquals(BridgeReplayReservation.UNAVAILABLE, ledger.reserve(key))
            } finally { db.endTransaction() }
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(key))
        }
    }

    @Test fun failedInsertRollsBackAndDoesNotConsumeCapacity() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val ledger = BridgeLocalReplayLedger(db, 1)
            db.execSQL("CREATE TRIGGER reject_fixture_insert BEFORE INSERT ON bridge_local_replay_v1 " +
                "BEGIN SELECT RAISE(ABORT, 'fixture failure'); END")
            assertEquals(BridgeReplayReservation.UNAVAILABLE, ledger.reserve(key))
            assertFalse(db.inTransaction())
            db.rawQuery("SELECT COUNT(*) FROM bridge_local_replay_v1", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0L, c.getLong(0))
            }
            db.execSQL("DROP TRIGGER reject_fixture_insert")
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(other))
            assertEquals(BridgeReplayReservation.FULL, ledger.reserve(key))
        }
    }
}
