// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import java.util.UUID

internal enum class InboxCategory(val label: String) {
    CHATBOT("Asystenci i chatboty"), AUTOPILOT("AutoPilot"), REMINDER("Przypomnienia"), SYSTEM("Aplikacja")
}

internal data class InboxEntry(
    val id: String, val category: InboxCategory, val title: String, val body: String,
    val createdAt: Long, val dueAt: Long?, val read: Boolean
)

internal fun hasUnreadInbox(entries: List<InboxEntry>, now: Long): Boolean =
    entries.any { !it.read && (it.dueAt == null || it.dueAt <= now) }

internal object AppNotificationInbox {
    private val version = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val changes: kotlinx.coroutines.flow.StateFlow<Long> get() = version
    private val store = EncryptedFieldMapStore("owd.notification.inbox.v1", "notification-inbox.enc")
    private const val LIMIT = 200

    @Synchronized
    fun list(context: Context): List<InboxEntry> = store.loadStrict(context).map { (id, fields) ->
        InboxEntry(id, InboxCategory.valueOf(fields.getValue("category")),
            fields.getValue("title"), fields.getValue("body"), fields.getValue("created").toLong(),
            fields["due"]?.toLong(), fields.getValue("read").toBooleanStrict())
    }.sortedByDescending { it.createdAt }

    private fun save(context: Context, entries: List<InboxEntry>) {
        store.save(context, entries.associate { e -> e.id to buildMap {
            put("category", e.category.name); put("title", e.title); put("body", e.body)
            put("created", e.createdAt.toString()); put("read", e.read.toString())
            e.dueAt?.let { put("due", it.toString()) }
        } })
        version.value++
    }

    @Synchronized
    fun markShownRead(context: Context, ids: Set<String>) {
        val records = list(context)
        save(context, records.map {
            if (it.id in ids && it.dueAt == null) it.copy(read = true) else it
        })
    }

    /** Local producers only. No unverified external event is accepted as a chatbot message. */
    @Synchronized
    fun add(context: Context, category: InboxCategory, title: String, body: String,
            dueAt: Long? = null, now: Long = System.currentTimeMillis()): String {
        require(title.isNotBlank() && title.length <= 120 && body.length <= 4096)
        require(dueAt == null || (category == InboxCategory.REMINDER && dueAt > now))
        val existing = list(context)
        // Do not silently evict pending reminders or unread messages.
        val retained = if (existing.size >= LIMIT) {
            val removable = existing.lastOrNull { it.read && it.dueAt == null }
                ?: error("Skrzynka jest pełna. Usuń przeczytane wpisy.")
            existing.filterNot { it.id == removable.id }
        } else existing
        val id = UUID.randomUUID().toString()
        save(context, retained + InboxEntry(id, category, title, body, now, dueAt, false))
        return id
    }

    @Synchronized
    fun markRead(context: Context, id: String) {
        save(context, list(context).map { if (it.id == id) it.copy(read = true) else it })
    }

    @Synchronized
    fun remove(context: Context, id: String) {
        save(context, list(context).filterNot { it.id == id })
    }

    @Synchronized
    fun markDue(context: Context, id: String, now: Long): Boolean {
        val records = list(context)
        val record = records.firstOrNull { it.id == id } ?: return false
        if (record.dueAt == null || record.dueAt > now) return false
        save(context, records.map { if (it.id == id) it.copy(dueAt = null, read = false) else it })
        return true
    }
}
