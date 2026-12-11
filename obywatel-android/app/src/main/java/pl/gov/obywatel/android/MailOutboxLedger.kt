// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context

/** Encrypted metadata ledger. Does not submit mail or store an immutable message payload.
 *  Mutations are serialized within this application process; no cross-process claim is implied.
 */
internal object MailOutboxLedger {
    private fun namespace(account: MailAccountConfig) = "outbox:" + account.cacheIdentity()
    private fun binding(account: MailAccountConfig) = mailOutboxBinding(
        account.address, account.login, account.smtpHost, account.smtpPort, account.smtpStartTls
    )

    @Synchronized
    fun register(context: Context, account: MailAccountConfig, draftId: String, fingerprint: String): MailOutboxRecord {
        val config = account.validated()
        require(config.smtpHost.isNotBlank())
        val ns = namespace(config)
        MailIndexStore.readRecord(context, ns, draftId)?.let {
            val existing = MailOutboxRecord.decode(draftId, it)
            check(existing.binding == binding(config) && existing.payloadFingerprint == fingerprint)
            return existing
        }
        val record = MailOutboxRecord(draftId, binding(config), fingerprint)
        MailIndexStore.putRecord(context, ns, draftId, record.encode())
        return record
    }

    @Synchronized
    fun read(context: Context, account: MailAccountConfig, draftId: String): MailOutboxRecord? =
        MailIndexStore.readRecord(context, namespace(account.validated()), draftId)
            ?.let { MailOutboxRecord.decode(draftId, it) }

    @Synchronized
    fun list(context: Context, account: MailAccountConfig): List<MailOutboxRecord> =
        MailIndexStore.loadMatching(context, namespace(account.validated())) { it["type"]?.startsWith("outbox-state-") == true }
            .map { (id, fields) -> MailOutboxRecord.decode(id, fields) }

    @Synchronized
    fun advance(context: Context, account: MailAccountConfig, draftId: String,
        expectedRevision: Long, event: MailOutboxEvent): MailOutboxRecord? {
        val config = account.validated()
        val ns = namespace(config)
        val fields = MailIndexStore.readRecord(context, ns, draftId) ?: return null
        val current = MailOutboxRecord.decode(draftId, fields)
        val next = current.advance(expectedRevision, binding(config), event) ?: return null
        MailIndexStore.putRecord(context, ns, draftId, next.encode())
        return next
    }
}
