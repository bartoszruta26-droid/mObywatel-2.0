// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context

internal object MailDraftStore {
    private fun namespace(account: MailAccountConfig) = "drafts:" + account.cacheIdentity()

    @Synchronized
    fun load(context: Context, account: MailAccountConfig): List<MailDraft> =
        MailIndexStore.load(context, namespace(account)).values.filter { it["type"] == "draft" }
            .sortedByDescending { it["updated"]?.toLongOrNull() ?: 0L }.map {
                MailDraft(to = it["to"].orEmpty(), subject = it["subject"].orEmpty(), text = it["text"].orEmpty(),
                    replyToMessageId = it["reply"].orEmpty().ifBlank { null },
                    receipts = MailReceiptOptions(it["dsn"].toBoolean(), it["mdn"].toBoolean()),
                    cc = it["cc"].orEmpty(), bcc = it["bcc"].orEmpty(), id = it.getValue("id"))
            }

    @Synchronized
    fun save(context: Context, account: MailAccountConfig, draft: MailDraft) {
        require(draft.attachments.isEmpty()) { "Szkic z załącznikami nie jest jeszcze obsługiwany." }
        val ns = namespace(account)
        val rows = MailIndexStore.load(context, ns).toMutableMap()
        rows["meta"] = mapOf("account" to ns)
        rows[draft.id] = mapOf("type" to "draft", "id" to draft.id, "to" to draft.to,
            "cc" to draft.cc, "bcc" to draft.bcc, "subject" to draft.subject, "text" to draft.text,
            "reply" to draft.replyToMessageId.orEmpty(), "dsn" to draft.receipts.delivery.toString(),
            "mdn" to draft.receipts.read.toString(), "updated" to System.currentTimeMillis().toString())
        MailIndexStore.save(context, ns, rows)
    }

    @Synchronized
    fun remove(context: Context, account: MailAccountConfig, id: String) {
        val ns = namespace(account)
        val rows = MailIndexStore.load(context, ns).toMutableMap()
        if (rows.remove(id) != null) {
            rows["meta"] = mapOf("account" to ns)
            MailIndexStore.save(context, ns, rows)
        }
    }
}

internal fun mailReplyDraft(header: MailHeader, ownAddress: String, all: Boolean): MailDraft {
    val to = mailAddresses(header.replyTo.ifBlank { header.sender }).filterNot { it.equals(ownAddress, true) }
    val cc = if (all) (mailAddresses(header.recipient) + mailAddresses(header.cc))
        .filterNot { address -> address.equals(ownAddress, true) || to.any { it.equals(address, true) } }
        .distinctBy { it.lowercase(java.util.Locale.ROOT) } else emptyList()
    return MailDraft(to = to.joinToString(", "), cc = cc.joinToString(", "),
        subject = if (header.subject.startsWith("Re:", true)) header.subject else "Re: " + header.subject,
        replyToMessageId = header.messageId.ifBlank { null })
}

internal fun mailForwardDraft(header: MailHeader, body: MailBody): MailDraft =
    MailDraft(subject = if (header.subject.startsWith("Fwd:", true)) header.subject else "Fwd: " + header.subject,
        text = ("\n\n--- Przekazana wiadomość ---\nOd: " + header.sender + "\nTemat: " + header.subject + "\n\n" +
            body.text + if (body.truncated) "\n[Podgląd skrócony]" else "").take(128 * 1024))
