// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException
import org.junit.Test

class MailOutboxRecoveryNoticeTest {
    @Test fun distinguishesNoInterruptedRecordsFromBusyAndRecovered() {
        check(mailOutboxRecoveryNotice { 0 }.isEmpty())
        check(mailOutboxRecoveryNotice { null } == "Trwa inna operacja kolejki. Odśwież skrzynkę nadawczą później.")
        val recovered = mailOutboxRecoveryNotice { 3 }
        check("3" in recovered && "niepewny" in recovered && "Nie ponawiaj" in recovered)
    }

    @Test fun failureIsReportedWithoutExposingExceptionOrSuppressingCancellation() {
        val notice = mailOutboxRecoveryNotice { error("private data") }
        check(notice == "Nie można uzgodnić kolejki. Sprawdź skrzynkę nadawczą przed ponowieniem wiadomości.")
        check("private data" !in notice)
        check(mailOutboxRecoveryNotice { -1 } == notice)
        val cancellation = CancellationException("cancelled")
        check(runCatching { mailOutboxRecoveryNotice { throw cancellation } }.exceptionOrNull() === cancellation)
    }
}
