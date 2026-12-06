// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SqliteLifecycleCheckpointTest {
    @get:Rule val folder = TemporaryFolder()
    private val initial = AiReleaseKeyLifecycleCheckpoint(
        1, 42, "fixture", 3, "a".repeat(64), 1, "b".repeat(64), 0, null
    )

    // Checkpoint strings are restricted to product IDs and lowercase hex.
    private fun encode(c: AiReleaseKeyLifecycleCheckpoint) = listOf(
        c.rootEpoch, c.repositoryId, c.productId, c.trustBundleVersion, c.trustBundleSha256,
        c.transitionSequence, c.transitionSha256, c.revocationSequence, c.revocationSha256
    ).joinToString("|")

    private fun open() = DriverManager.getConnection("jdbc:sqlite:" + folder.root.resolve("anchor.db"))

    private fun initialize() = open().use { db ->
        db.createStatement().use { it.execute("CREATE TABLE anchor (id INTEGER PRIMARY KEY CHECK(id=1), tuple TEXT NOT NULL)") }
        db.prepareStatement("INSERT INTO anchor VALUES (1, ?)").use {
            it.setString(1, encode(initial))
            it.executeUpdate()
        }
    }

    private fun replace(db: Connection, expected: AiReleaseKeyLifecycleCheckpoint, next: AiReleaseKeyLifecycleCheckpoint): Boolean {
        AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance(expected, next)
        return db.prepareStatement("UPDATE anchor SET tuple=? WHERE id=1 AND tuple=?").use {
            it.setString(1, encode(next))
            it.setString(2, encode(expected))
            it.executeUpdate() == 1
        }
    }

    private fun read() = open().use { read(it) }

    private fun read(db: Connection): String =
        db.createStatement().use { statement ->
            statement.executeQuery("SELECT tuple FROM anchor WHERE id=1").use { rows ->
                check(rows.next())
                rows.getString(1)
            }
        }

    @Test fun independentConnectionsCommitOnlyOneSuccessorOfTheSameTuple() {
        initialize()
        val contenders = listOf(
            initial.copy(transitionSequence = 2, transitionSha256 = "c".repeat(64)),
            initial.copy(revocationSequence = 1, revocationSha256 = "d".repeat(64))
        )
        val ready = CyclicBarrier(2)
        val workers = Executors.newFixedThreadPool(2)
        try {
            val attempts = contenders.map { next ->
                workers.submit<Boolean> {
                    open().use { db ->
                        ready.await(10, TimeUnit.SECONDS)
                        replace(db, initial, next)
                    }
                }
            }
            val winner = contenders.zip(attempts.map { it.get(15, TimeUnit.SECONDS) }).single { it.second }.first
            assertEquals(encode(winner), read())
        } finally {
            workers.shutdownNow()
        }
    }

    @Test fun competingConnectionCannotObserveOrReplaceAnUncommittedSuccessor() {
        initialize()
        val accepted = initial.copy(revocationSequence = 1, revocationSha256 = "e".repeat(64))
        val competing = initial.copy(transitionSequence = 2, transitionSha256 = "c".repeat(64))
        open().use { writer ->
            open().use { contender ->
                contender.createStatement().use { it.execute("PRAGMA busy_timeout=0") }
                writer.autoCommit = false
                assertTrue(replace(writer, initial, accepted))
                assertEquals(encode(initial), read())
                val busy = assertThrows(SQLException::class.java) {
                    replace(contender, initial, competing)
                }
                assertEquals(5, busy.errorCode) // SQLITE_BUSY
                writer.commit()
                assertFalse(replace(contender, initial, competing))
                assertEquals(encode(accepted), read())
            }
        }
    }

    @Test fun staleWalReaderMustReleaseItsSnapshotBeforeRetrying() {
        initialize()
        val accepted = initial.copy(revocationSequence = 1, revocationSha256 = "e".repeat(64))
        val competing = initial.copy(transitionSequence = 2, transitionSha256 = "c".repeat(64))
        open().use { reader ->
            reader.createStatement().use { statement ->
                statement.executeQuery("PRAGMA journal_mode=WAL").use { rows ->
                    assertTrue(rows.next())
                    assertEquals("wal", rows.getString(1))
                }
            }
            reader.autoCommit = false
            assertEquals(encode(initial), read(reader))
            open().use { writer -> assertTrue(replace(writer, initial, accepted)) }
            assertEquals(encode(initial), read(reader))
            val failure = assertThrows(SQLException::class.java) { replace(reader, initial, competing) }
            assertEquals(5, failure.errorCode and 0xff) // SQLITE_BUSY, including SQLITE_BUSY_SNAPSHOT
            reader.rollback()
            assertFalse(replace(reader, initial, competing))
            assertEquals(encode(accepted), read(reader))
        }
    }

    @Test fun restoringAnOlderClosedDatabaseAlsoRestoresItsLocalCasPredecessor() {
        initialize()
        val database = folder.root.resolve("anchor.db")
        val backup = database.copyTo(folder.root.resolve("before-advance.db"))
        val accepted = initial.copy(revocationSequence = 1, revocationSha256 = "e".repeat(64))
        open().use { assertTrue(replace(it, initial, accepted)) }
        assertEquals(encode(accepted), read())

        // All connections are closed. Restore only this test's private database.
        backup.copyTo(database, overwrite = true)
        assertEquals(encode(initial), read())
        val following = accepted.copy(revocationSequence = 2, revocationSha256 = "f".repeat(64))
        open().use { db ->
            assertFalse(replace(db, accepted, following))
            assertTrue(replace(db, initial, accepted))
        }
        assertEquals(encode(accepted), read())
    }

    @Test fun retryWithOriginalPredecessorCannotReplaceOrRepeatAnAlreadyCommittedAdvance() {
        initialize()
        val accepted = initial.copy(revocationSequence = 1, revocationSha256 = "e".repeat(64))
        open().use { db ->
            db.autoCommit = false
            assertTrue(replace(db, initial, accepted))
            db.commit()
        }
        // A restarted caller has the old request but never observed its acknowledgement.
        val competing = initial.copy(transitionSequence = 2, transitionSha256 = "f".repeat(64))
        open().use { db ->
            assertFalse(replace(db, initial, accepted))
            assertFalse(replace(db, initial, competing))
        }
        assertEquals(encode(accepted), read())
    }

    @Test fun processDeathBeforeAndAfterCommitHasDifferentDurableOutcomes() {
        initialize()
        val accepted = initial.copy(revocationSequence = 1, revocationSha256 = "e".repeat(64))
        val classes = listOf(CheckpointCrashWriter::class.java, org.sqlite.JDBC::class.java,
            Class.forName("org.slf4j.LoggerFactory"))
        val classpath = classes.joinToString(java.io.File.pathSeparator) {
            java.io.File(it.protectionDomain.codeSource.location.toURI()).absolutePath
        }
        for (stage in listOf("before-commit", "after-commit")) {
            val diagnostic = folder.root.resolve("child-" + stage + ".txt")
            val process = ProcessBuilder(java.io.File(System.getProperty("java.home"), "bin/java").path,
                "-cp", classpath, CheckpointCrashWriter::class.java.name, folder.root.resolve("anchor.db").path,
                encode(initial), encode(accepted), stage).redirectErrorStream(true).redirectOutput(diagnostic).start()
            try {
                assertTrue("Child process did not terminate", process.waitFor(20, TimeUnit.SECONDS))
                assertEquals(diagnostic.readText(), 23, process.exitValue())
            } finally {
                process.destroyForcibly()
            }
            assertEquals(encode(if (stage == "before-commit") initial else accepted), read())
        }
        open().use { assertFalse(replace(it, initial, accepted)) }
    }

    @Test fun reopeningAfterAnUncommittedWriteKeepsTheExactPredecessor() {
        initialize()
        val next = initial.copy(revocationSequence = 1, revocationSha256 = "e".repeat(64))
        open().use { db ->
            db.autoCommit = false
            assertTrue(replace(db, initial, next))
        }
        assertEquals(encode(initial), read())
        open().use { db ->
            val divergent = initial.copy(transitionSha256 = "f".repeat(64))
            val divergentNext = divergent.copy(revocationSequence = 1, revocationSha256 = "e".repeat(64))
            assertFalse(replace(db, divergent, divergentNext))
            assertEquals(encode(initial), read())
            assertTrue(replace(db, initial, next))
        }
        assertEquals(encode(next), read())
    }
}
