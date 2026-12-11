// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context

/** Explicit single-message submission; invoke on IO only after user confirmation.
 * No scheduler or retry. Recovery must not run while a sender is active.
 */
internal object MailOutboxSender {
    fun submit(context: Context, account: MailAccountConfig, password: String,
        draftId: String, revision: Long): MailOutboxExecution<MailSubmissionResult> {
        val config = account.validated()
        require(config.smtpHost.isNotBlank() && password.isNotBlank())
        // A busy gate means no record was claimed and no SMTP was attempted.
        return mailOutboxProcessGate.tryRun {
            mailExecuteOutboxAttempt(
                claim = { MailOutboxQueue.claim(context, config, draftId, revision) },
                send = { MailImapRepository.sendAttempt(config, password, it) },
                finish = { claim, completion -> MailOutboxQueue.finish(context, config, claim, completion) }
            )
        } ?: MailOutboxExecution.NotClaimed
    }
}
