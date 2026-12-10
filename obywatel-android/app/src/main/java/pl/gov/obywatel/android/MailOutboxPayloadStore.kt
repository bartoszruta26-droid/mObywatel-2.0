// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import java.util.UUID

/** Separate immutable encrypted snapshot; no SMTP activity and no automatic queue claim.
 *  Mutations are serialized inside the application process.
 */
internal object MailOutboxPayloadStore {
    private fun namespace(account: MailAccountConfig, id: String): String {
        require(UUID.fromString(id).toString() == id)
        return "outbox-payload:" + account.validated().cacheIdentity() + ":" + id
    }

    @Synchronized
    fun read(context: Context, account: MailAccountConfig, id: String): MailOutboxPayload? {
        val ns = namespace(account, id)
        val rows = MailIndexStore.loadMatching(context, ns) { true }
        return if (rows.isEmpty()) null else mailDecodeOutboxPayload(ns, id, rows)
    }

    @Synchronized
    fun saveNew(context: Context, account: MailAccountConfig, payload: MailOutboxPayload) {
        val id = payload.toDraft().id
        val ns = namespace(account, id)
        val existing = read(context, account, id)
        if (existing != null) {
            require(existing.fingerprint == payload.fingerprint) { "Nie można zmienić zapisanej kopii wiadomości." }
            return
        }
        MailIndexStore.save(context, ns, mailEncodeOutboxPayload(ns, payload))
        check(read(context, account, id)?.fingerprint == payload.fingerprint) { "Nie potwierdzono zapisu kopii wiadomości." }
    }
}
