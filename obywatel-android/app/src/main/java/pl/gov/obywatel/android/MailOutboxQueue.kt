// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context

/** Coordinates the encrypted stores within one application process. No network activity. */
internal object MailOutboxQueue {
    private fun coordinator(context: Context, account: MailAccountConfig, requireSmtp: Boolean = true): MailOutboxCoordinator {
        val config = account.validated()
        if (requireSmtp) require(config.smtpHost.isNotBlank())
        val binding = mailOutboxBinding(config.address, config.login, config.smtpHost, config.smtpPort, config.smtpStartTls)
        val persistence = object : MailOutboxPersistence {
            override fun readRecord(id: String) = MailOutboxLedger.read(context, config, id)
            override fun readPayload(id: String) = MailOutboxPayloadStore.read(context, config, id)
            override fun savePayload(payload: MailOutboxPayload) = MailOutboxPayloadStore.saveNew(context, config, payload)
            override fun register(id: String, fingerprint: String) = MailOutboxLedger.register(context, config, id, fingerprint)
            override fun advance(id: String, revision: Long, event: MailOutboxEvent) =
                MailOutboxLedger.advance(context, config, id, revision, event)
        }
        return MailOutboxCoordinator(persistence, binding)
    }

    @Synchronized
    fun enqueue(context: Context, account: MailAccountConfig, draft: MailDraft): MailOutboxRecord =
        coordinator(context, account).enqueue(MailOutboxPayload.capture(draft))

    @Synchronized
    fun claim(context: Context, account: MailAccountConfig, id: String, revision: Long): MailOutboxClaim? =
        coordinator(context, account).claim(id, revision)

    /** Persist the result using the same account configuration as at claim time. No SMTP. */
    @Synchronized
    fun finish(context: Context, account: MailAccountConfig, claim: MailOutboxClaim,
        completion: MailOutboxCompletion): MailOutboxRecord? =
        coordinator(context, account).finish(claim, completion)

    /** Reconcile interrupted records only when no process-local sender is active.
     * Null means busy, not an empty queue. Never sends or requeues.
     */
    fun recoverInterrupted(context: Context, account: MailAccountConfig): Int? =
        mailOutboxProcessGate.tryRun {
            synchronized(this) {
                val config = account.validated()
                val coordinator = coordinator(context, config, requireSmtp = false)
                val interrupted = MailOutboxLedger.list(context, config).filter {
                    it.state == MailOutboxState.IN_FLIGHT
                }
                interrupted.forEach { checkNotNull(coordinator.recoverInterrupted(it)) }
                interrupted.size
            }
        }

    /** Null indicates busy or stale state. This does not start SMTP. */
    fun applyUserAction(context: Context, account: MailAccountConfig, observed: MailOutboxRecord,
        action: MailOutboxUserAction): MailOutboxRecord? =
        mailOutboxProcessGate.tryRun {
            synchronized(this) {
                val config = account.validated()
                // Cancellation is also allowed after SMTP settings were changed.
                // Requeue requires the original binding and a verified immutable copy.
                listOf(coordinator(context, config, requireSmtp = action == MailOutboxUserAction.REQUEUE)
                    .applyUserAction(observed, action))
            }
        }?.single()
}
