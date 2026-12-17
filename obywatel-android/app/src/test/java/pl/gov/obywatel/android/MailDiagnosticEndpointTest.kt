// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class MailDiagnosticEndpointTest {
    private val account = MailAccountConfig(imapHost = "fixture.invalid", imapPort = "993")

    @Test fun selectedPolicyDistinguishesTlsAndStartTlsWithoutNetwork() {
        assertEquals(DiagnosticProtocol.IMAP_TLS, mailDiagnosticEndpoint(account).protocol)
        assertEquals(DiagnosticProtocol.IMAP_STARTTLS, mailDiagnosticEndpoint(account.copy(imapPort = "143")).protocol)
        assertEquals(DiagnosticProtocol.POP3_TLS,
            mailDiagnosticEndpoint(account.copy(imapHost = "", pop3Port = "995")).protocol)
        assertEquals(DiagnosticProtocol.SMTP_STARTTLS, mailDiagnosticEndpoint(account.copy(smtpStartTls = true), true).protocol)
        assertEquals(DiagnosticProtocol.SMTP_TLS, mailDiagnosticEndpoint(account.copy(smtpStartTls = false), true).protocol)
        assertNull(mailDiagnosticEndpoint(account.copy(imapPort = "65536")).port)
    }

    @Test fun preflightUsesOneLocalOperationIdForBothEvents() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        assertEquals("synthetic-value", diagnoseMailSettingsPreflight(account.copy(imapPort = "143"), false, log) { "synthetic-value" })
        val events = log.state.value.events
        assertEquals(2, events.size)
        assertNotNull(events.first().operationId)
        assertEquals(events.first().operationId, events.last().operationId)
        assertTrue(events.all { it.protocol == DiagnosticProtocol.IMAP_STARTTLS })
        assertFalse(log.report().contains("synthetic-value"))
    }

    @Test fun folderDataIsNeverIncludedInReport() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val value = listOf("private-fixture-folder")
        assertSame(value, observeMailData(account, DiagnosticStage.MAIL_FOLDER_LIST, log) { value })
        assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.OK), log.state.value.events.map { it.outcome })
        assertFalse(log.report().contains("private-fixture"))
        assertFalse(log.report().contains("fixture.invalid"))
    }

    @Test fun attachmentReadLimitIsTypedAndExistingExceptionIsPreserved() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.DEBUG) }
        val failure = runCatching {
            observeMailData(account, DiagnosticStage.MAIL_ATTACHMENT_READ, log) {
                readMailBytes(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 2)
            }
        }.exceptionOrNull()
        assertTrue(failure is MailAttachmentLimitExceeded)
        assertTrue(failure is IllegalArgumentException)
        assertEquals(listOf(DiagnosticStage.MAIL_ATTACHMENT_READ, DiagnosticStage.MAIL_ATTACHMENT_LIMIT),
            log.state.value.events.map { it.stage })
        assertTrue(log.state.value.events.all { it.outcome == DiagnosticOutcome.ERROR })
    }

    @Test fun mailboxStagesPreserveValuesAndFailuresWithoutDisclosingContent() {
        val stages = listOf(
            DiagnosticStage.MAIL_UID_VALIDITY,
            DiagnosticStage.MAIL_MESSAGE_COUNT,
            DiagnosticStage.MAIL_IMAP_BOUNDARY,
            DiagnosticStage.MAIL_PAGE_SELECT,
            DiagnosticStage.MAIL_UID_FLAGS,
            DiagnosticStage.MAIL_ENVELOPE,
            DiagnosticStage.MAIL_POP_BOUNDARY,
            DiagnosticStage.MAIL_POP_UIDL,
            DiagnosticStage.MAIL_BODY_READ,
            DiagnosticStage.MAIL_SEEN_UPDATE,
            DiagnosticStage.MAIL_INDEX_READ,
            DiagnosticStage.MAIL_INDEX_WRITE,
            DiagnosticStage.MAIL_CACHE_READ,
            DiagnosticStage.MAIL_CACHE_WRITE,
            DiagnosticStage.MAIL_POP_LOOKUP,
            DiagnosticStage.MAIL_IDENTITY_CHECK,
            DiagnosticStage.MAIL_IMAP_LOOKUP,
            DiagnosticStage.MAIL_MOVE_TARGET,
            DiagnosticStage.MAIL_MOVE_CAPABILITY,
            DiagnosticStage.MAIL_MOVE_EXECUTE,
            DiagnosticStage.MAIL_FOLDER_CLOSE
        )
        for (stage in stages) {
            val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
            val config = if (stage.name.startsWith("MAIL_POP_")) account.copy(imapHost = "") else account
            val value = listOf("private-message-fixture")
            assertSame(value, observeMailData(config, stage, log) { value })
            val error = java.io.IOException("private-exception-fixture")
            val failure = runCatching { observeMailData<Unit>(config, stage, log) { throw error } }
            assertSame(error, failure.exceptionOrNull())
            val events = log.state.value.events
            assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.OK,
                DiagnosticOutcome.START, DiagnosticOutcome.ERROR), events.map { it.outcome })
            assertTrue(events.all { it.stage == stage && it.protocol == mailDiagnosticEndpoint(config).protocol })
            assertFalse(log.report().contains("private-"))
            assertFalse(log.report().contains("fixture.invalid"))
        }
    }

    @Test fun imapIdentityAcceptsBothUnsignedBoundaries() {
        validateMailIdentity(1L, 1L, 0xffff_ffffL)
        validateMailIdentity(0xffff_ffffL, 0xffff_ffffL, 1L)
    }

    @Test fun imapIdentityRejectsChangedFolderAndInvalidIdsEvenWhenEqual() {
        assertTrue(runCatching { validateMailIdentity(2L, 1L, 1L) }.exceptionOrNull() is IllegalArgumentException)
        for (invalid in listOf(-1L, 0L, 0x1_0000_0000L, Long.MAX_VALUE)) {
            assertTrue(runCatching { validateMailIdentity(invalid, invalid, 1L) }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(runCatching { validateMailIdentity(1L, 1L, invalid) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun disconnectDiagnosticsRespectDirectionAndHideFailureText() {
        val cases = listOf(
            Triple(account, false, DiagnosticProtocol.IMAP_TLS),
            Triple(account.copy(imapPort = "143"), false, DiagnosticProtocol.IMAP_STARTTLS),
            Triple(account.copy(imapHost = ""), false, DiagnosticProtocol.POP3_TLS),
            Triple(account.copy(smtpStartTls = true), true, DiagnosticProtocol.SMTP_STARTTLS),
            Triple(account.copy(smtpStartTls = false), true, DiagnosticProtocol.SMTP_TLS)
        )
        for ((config, outgoing, protocol) in cases) {
            val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
            val result = withMailConnection(config, outgoing, { throw java.io.IOException("private-close") }, log) {
                "private-result"
            }
            assertEquals("private-result", result)
            val stage = if (outgoing) DiagnosticStage.MAIL_TRANSPORT_CLOSE else DiagnosticStage.MAIL_STORE_CLOSE
            val events = log.state.value.events
            assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.ERROR), events.map { it.outcome })
            assertTrue(events.all { it.protocol == protocol && it.stage == stage })
            assertFalse(log.report().contains("private-"))
            assertFalse(log.report().contains("fixture.invalid"))
        }
    }
}
