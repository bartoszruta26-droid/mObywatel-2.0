// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object AssistantHistoryStore {
    private val encrypted = EncryptedFieldMapStore("owd.assistant.history.v1", "assistant-history.enc")
    @Synchronized fun load(context: Context): AssistantHistory {
        val records = encrypted.loadStrict(context)
        val raw = records["history"]?.get("json") ?: return AssistantHistory()
        val root = JSONObject(raw)
        require(root.getInt("version") == 1)
        val p = root.getJSONArray("projects")
        val c = root.getJSONArray("chats")
        require(p.length() <= 100 && c.length() <= 200)
        val projects = (0 until p.length()).map { i ->
            val o = p.getJSONObject(i)
            AssistantProject(o.getString("id"), o.getString("name"), o.optString("parent").takeIf { it.isNotBlank() })
        }
        val chats = (0 until c.length()).map { i ->
            val o = c.getJSONObject(i)
            val m = o.getJSONArray("messages")
            require(m.length() <= 200)
            AssistantConversation(o.getString("id"), o.getString("title"), o.optString("project").takeIf { it.isNotBlank() },
                o.getLong("updated"), (0 until m.length()).map { j ->
                    val item = m.getJSONObject(j)
                    AssistantHistoryMessage(item.getBoolean("user"), item.getString("text"))
                })
        }
        require(projects.map { it.id }.distinct().size == projects.size && chats.map { it.id }.distinct().size == chats.size)
        return AssistantHistory(projects, chats, root.optString("default").takeIf { it.isNotBlank() },
            root.optString("last").takeIf { it.isNotBlank() }).also { history ->
            projects.forEach { history.projectPath(it.id) }
            chats.forEach { history.projectPath(it.projectId) }
        }
    }

    @Synchronized fun update(context: Context, transform: (AssistantHistory) -> AssistantHistory): AssistantHistory {
        val next = transform(load(context))
        val root = JSONObject().put("version", 1).put("default", next.defaultId.orEmpty()).put("last", next.lastId.orEmpty())
        val p = JSONArray()
        next.projects.forEach { p.put(JSONObject().put("id", it.id).put("name", it.name).put("parent", it.parentId.orEmpty())) }
        val c = JSONArray()
        next.chats.forEach { chat ->
            val m = JSONArray()
            chat.messages.forEach { m.put(JSONObject().put("user", it.user).put("text", it.text)) }
            c.put(JSONObject().put("id", chat.id).put("title", chat.title).put("project", chat.projectId.orEmpty())
                .put("updated", chat.updatedAt).put("messages", m))
        }
        root.put("projects", p).put("chats", c)
        encrypted.save(context, mapOf("history" to mapOf("json" to root.toString())))
        return next
    }

    fun newId(): String = UUID.randomUUID().toString()
}
