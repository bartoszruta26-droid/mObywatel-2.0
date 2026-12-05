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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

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
    private fun race(vararg actions: () -> BridgeReplayReservation): List<BridgeReplayReservation> {
        val pool = Executors.newFixedThreadPool(actions.size)
        val ready = CountDownLatch(actions.size)
        val start = CountDownLatch(1)
        try {
            val tasks = actions.map { action ->
                pool.submit<BridgeReplayReservation> {
                    ready.countDown()
                    check(start.await(10, TimeUnit.SECONDS))
                    action()
                }
            }
            assertTrue("Workers not ready", ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            return tasks.map { it.get(20, TimeUnit.SECONDS) }
        } finally {
            start.countDown()
            pool.shutdownNow()
            check(pool.awaitTermination(25, TimeUnit.SECONDS))
        }
    }

    @Test fun concurrentSameKeyHasOnlyOneReservation() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val first = BridgeLocalReplayLedger(db, 2)
            val second = BridgeLocalReplayLedger(db, 2)
            val results = race({ first.reserve(key) }, { second.reserve(key) })
            assertEquals(1, results.count { it == BridgeReplayReservation.RESERVED })
            assertEquals(1, results.count { it == BridgeReplayReservation.ALREADY_SEEN })
            assertEquals(BridgeReplayReservation.ALREADY_SEEN, first.reserve(key))
            assertEquals(BridgeReplayReservation.RESERVED, second.reserve(other))
        }
    }

    @Test fun independentConnectionsRespectCapacity() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { firstDb ->
            BridgeLocalReplayLedger.initializeEmpty(firstDb)
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { secondDb ->
                val first = BridgeLocalReplayLedger(firstDb, 1)
                val second = BridgeLocalReplayLedger(secondDb, 1)
                val results = race({ first.reserve(key) }, { second.reserve(other) })
                assertEquals(1, results.count { it == BridgeReplayReservation.RESERVED })
                assertTrue(results.all { it in setOf(BridgeReplayReservation.RESERVED,
                    BridgeReplayReservation.FULL, BridgeReplayReservation.UNAVAILABLE) })
                // Reconcile after both transactions end, rather than assuming a failed contender won.
                val winner = if (results[0] == BridgeReplayReservation.RESERVED) key else other
                val loser = if (winner == key) other else key
                assertEquals(BridgeReplayReservation.ALREADY_SEEN, second.reserve(winner))
                assertEquals(BridgeReplayReservation.FULL, first.reserve(loser))
            }
        }
    }

    @Test fun repeatedInitializationCannotEraseExistingReservations() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val ledger = BridgeLocalReplayLedger(db)
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(key))
            try {
                BridgeLocalReplayLedger.initializeEmpty(db)
                fail("Existing schema must not be recreated")
            } catch (_: android.database.sqlite.SQLiteException) {
                // Expected: initialization deliberately has no recovery or overwrite semantics.
            }
            assertEquals(BridgeReplayReservation.ALREADY_SEEN, ledger.reserve(key))
        }
    }

    @Test fun readOnlyConnectionCannotReserveNewKey() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            assertEquals(BridgeReplayReservation.UNAVAILABLE, BridgeLocalReplayLedger(db).reserve(key))
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            assertEquals(BridgeReplayReservation.RESERVED, BridgeLocalReplayLedger(db).reserve(key))
        }
    }
    @Test fun silentlyIgnoredInsertDoesNotReportReservation() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val ledger = BridgeLocalReplayLedger(db, 2)
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(other))
            db.execSQL("CREATE TRIGGER ignore_fixture_insert BEFORE INSERT ON bridge_local_replay_v1 " +
                "BEGIN SELECT RAISE(IGNORE); END")
            assertEquals(BridgeReplayReservation.UNAVAILABLE, ledger.reserve(key))
            assertFalse(db.inTransaction())
            db.rawQuery("SELECT COUNT(*) FROM bridge_local_replay_v1", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1L, c.getLong(0))
            }
            db.execSQL("DROP TRIGGER ignore_fixture_insert")
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(key))
        }
    }
    @Test fun reservationSurvivesFreshSessionModelWithoutRestoringConsent() = withFile { file ->
        val caller = BridgeCaller("test-client", "test-session")
        val request = """{"protocolVersion":"1.0","requestId":"request-1","sessionId":"test-session","operationKey":"test-op","target":"mobywatel","command":"health","issuedAtMs":1000000,"expiresAtMs":1060000,"arguments":{}}""".toByteArray()
        val firstModel = BridgeLocalSessionModel()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            assertTrue(firstModel.confirmLocally(caller, setOf("health"), 999_000, 1_100_000))
            // A reservation is tested separately; it never grants authority.
            assertEquals(BridgeReplayReservation.RESERVED, BridgeLocalReplayLedger(db).reserve(key))
            assertEquals(BridgeResult.Health, firstModel.handle(request, caller, 1_000_050)?.result)
        }
        firstModel.close()
        val restarted = BridgeLocalSessionModel()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                assertEquals(BridgeReplayReservation.ALREADY_SEEN, BridgeLocalReplayLedger(db).reserve(key))
                assertEquals(BridgeResult.Failure(BridgeError.DENIED),
                    restarted.handle(request, caller, 1_000_051)?.result)
            }
        } finally { restarted.close() }
    }

    @Test fun rollbackAfterReservationCannotBeInferredFromLaterDatabaseFailure() = withFile { file ->
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            assertEquals(BridgeReplayReservation.RESERVED, BridgeLocalReplayLedger(db).reserve(key))
            db.execSQL("CREATE TRIGGER reject_later_fixture_insert BEFORE INSERT ON bridge_local_replay_v1 " +
                "BEGIN SELECT RAISE(ABORT, 'fixture failure'); END")
            assertEquals(BridgeReplayReservation.UNAVAILABLE, BridgeLocalReplayLedger(db).reserve(other))
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            val ledger = BridgeLocalReplayLedger(db)
            assertEquals(BridgeReplayReservation.ALREADY_SEEN, ledger.reserve(key))
            db.execSQL("DROP TRIGGER reject_later_fixture_insert")
            assertEquals(BridgeReplayReservation.RESERVED, ledger.reserve(other))
        }
    }

    @Test fun explicitLocalModelReservationRejectsPreviouslySeenDigestAfterReopen() = withFile { file ->
        val caller = BridgeCaller("test-client", "test-session")
        val request = """{"protocolVersion":"1.0","requestId":"request-1","sessionId":"test-session","operationKey":"test-op","target":"mobywatel","command":"health","issuedAtMs":1000000,"expiresAtMs":1060000,"arguments":{}}""".toByteArray()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            BridgeLocalReplayLedger.initializeEmpty(db)
            val model = BridgeLocalSessionModel(reserveLocal = BridgeLocalReplayLedger(db)::reserve)
            try {
                assertTrue(model.confirmLocally(caller, setOf("health"), 999_000, 1_100_000))
                val first = requireNotNull(model.handle(request, caller, 1_000_050))
                assertEquals(BridgeResult.Health, first.result)
                assertEquals(first, model.handle(request, caller, 1_000_051))
            } finally { model.close() }
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            val model = BridgeLocalSessionModel(reserveLocal = BridgeLocalReplayLedger(db)::reserve)
            try {
                // Simulate accidental reuse of the synthetic session in a new local fixture.
                assertTrue(model.confirmLocally(caller, setOf("health"), 999_000, 1_100_000))
                assertEquals(BridgeResult.Failure(BridgeError.DENIED),
                    model.handle(request, caller, 1_000_052)?.result)
            } finally { model.close() }
        }
    }
}
