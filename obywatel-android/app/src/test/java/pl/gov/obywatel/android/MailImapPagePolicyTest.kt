// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class MailImapPagePolicyTest {
    private fun rejects(block: () -> Unit) {
        assertTrue(runCatching(block).exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun invalidMetadataIsNotAnEmptyMailbox() {
        rejects { checkedImapCount(-1) }
        assertEquals(0, checkedImapCount(0))
        for (invalid in listOf(-1L, 0L, 0x1_0000_0000L)) {
            rejects { checkedImapValidity(invalid) }
            rejects { imapEndBeforeUid(1, invalid, {}) { 1L } }
            rejects { imapEndBeforeUid(1, 2L, {}) { invalid } }
        }
        assertEquals(0xffff_ffffL, checkedImapValidity(0xffff_ffffL))
    }

    @Test fun sparseBoundariesAgreeWithLinearScan() {
        for (size in 0..100) {
            val ids = LongArray(size) { 3L * it + 2 }
            for (boundary in 1L..305L) {
                assertEquals(ids.count { it < boundary }, imapEndBeforeUid(size, boundary, {}) { ids[it - 1] })
            }
        }
    }

    @Test fun maximumSequenceNumberDoesNotOverflow() {
        var calls = 0
        assertEquals(Int.MAX_VALUE, imapEndBeforeUid(Int.MAX_VALUE, 0xffff_ffffL, {}) {
            calls++
            it.toLong()
        })
        assertTrue(calls <= 31)
    }

    @Test fun cancellationStopsBeforeAndAfterLookup() {
        for (stop in 1..2) {
            var checks = 0
            var calls = 0
            val result = runCatching {
                imapEndBeforeUid(4, 3L, { if (++checks == stop) throw CancellationException() }) {
                    calls++
                    it.toLong()
                }
            }
            assertTrue(result.exceptionOrNull() is CancellationException)
            assertEquals(stop - 1, calls)
        }
    }

    @Test fun pageRejectsMissingRepeatedReversedOrOverlappingUids() {
        rejects { checkedImapPage(2, longArrayOf(1), null) }
        rejects { checkedImapPage(0, longArrayOf(), null) }
        for (ids in listOf(longArrayOf(1, 1), longArrayOf(3, 1), longArrayOf(0, 3),
            longArrayOf(1, 4), longArrayOf(1, 5), longArrayOf(1, 0x1_0000_0000L))) {
            rejects { checkedImapPage(2, ids, 4L) }
        }
        val ids = longArrayOf(1, 3)
        assertSame(ids, checkedImapPage(2, ids, 4L))
    }

    @Test fun inboxIsTheOnlyCaseInsensitiveTarget() {
        val folders = listOf("Archive", "Inbox", "archive")
        assertEquals(listOf("Inbox"), imapSyncTargets(folders, "INBOX", false))
        assertEquals(listOf("archive"), imapSyncTargets(folders, "archive", false))
        assertTrue(runCatching { imapSyncTargets(folders, "ARCHIVE", false) }.isFailure)
    }

    @Test fun missingSelectionDoesNotRedirectToAnotherMailbox() {
        val failure = runCatching { imapSyncTargets(listOf("INBOX"), "private-name", false) }
        assertTrue(failure.isFailure)
        assertFalse(failure.exceptionOrNull()?.message.orEmpty().contains("private-name"))
        rejects { imapSyncTargets(emptyList(), null, true) }
    }

    @Test fun defaultAndAllFolderSelectionPreserveServerNames() {
        val paths = listOf("Archive", "Inbox")
        assertEquals(listOf("Inbox"), imapSyncTargets(paths, null, false))
        assertEquals(listOf("Archive"), imapSyncTargets(paths.take(1), "", false))
        assertEquals(paths, imapSyncTargets(paths, "unavailable", true))
    }

    @Test fun checkpointRequiresTheSameValidMailbox() {
        checkImapCheckpoint(1L, 1L)
        rejects { checkImapCheckpoint(1L, 2L) }
        rejects { checkImapCheckpoint(0L, 0L) }
        rejects { checkImapCheckpoint(-1L, -1L) }
    }
}
