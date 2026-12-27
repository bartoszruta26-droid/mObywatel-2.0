// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class AssistantHistoryMessage(val user: Boolean, val text: String, val endedByLimit: Boolean = false,
    val legalSources: String = "") {
    init { require(!user || !endedByLimit) }

    fun toJson(): JSONObject = JSONObject().put("user", user).put("text", text).apply {
        if (legalSources.isNotBlank()) put("legalSources", legalSources)
        if (endedByLimit) put("endedByLimit", true)
    }

    companion object {
        fun fromJson(item: JSONObject): AssistantHistoryMessage {
            val user = item.getBoolean("user")
            // Existing version-1 histories omit this optional flag.
            return AssistantHistoryMessage(user, item.getString("text"),
                endedByLimit = !user && item.opt("endedByLimit") == true,
                legalSources = if (user) "" else item.optString("legalSources", ""))
        }
    }
}
internal data class AssistantProject(val id: String, val name: String, val parentId: String?)
internal data class AssistantConversation(val id: String, val title: String, val projectId: String?,
    val updatedAt: Long, val messages: List<AssistantHistoryMessage> = emptyList())

internal data class AssistantHistory(
    val projects: List<AssistantProject> = emptyList(),
    val chats: List<AssistantConversation> = emptyList(),
    val defaultId: String? = null,
    val lastId: String? = null
) {
    fun openingChat(): String? = defaultId?.takeIf { id -> chats.any { it.id == id } }
        ?: lastId?.takeIf { id -> chats.any { it.id == id } }
        ?: chats.maxByOrNull { it.updatedAt }?.id

    fun projectPath(id: String?): String {
        if (id == null) return "Bez projektu"
        val names = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        var current = id
        while (current != null) {
            val currentId = requireNotNull(current)
            require(seen.add(currentId) && seen.size <= 8) { "Nieprawidłowa hierarchia projektów." }
            val project = projects.firstOrNull { it.id == currentId } ?: error("Brak projektu.")
            names.add(project.name)
            current = project.parentId
        }
        return names.asReversed().joinToString(" / ")
    }

    fun addProject(id: String, name: String, parent: String?): AssistantHistory {
        require(projects.size < 100 && projects.none { it.id == id })
        require(name.isNotBlank() && name.length <= 80)
        require(parent == null || projects.any { it.id == parent })
        val next = copy(projects = projects + AssistantProject(id, name.trim(), parent))
        next.projectPath(id)
        return next
    }

    fun addChat(id: String, project: String?, now: Long): AssistantHistory {
        require(chats.size < 200 && chats.none { it.id == id }) { "Osiągnięto limit rozmów." }
        require(project == null || projects.any { it.id == project })
        return copy(chats = chats + AssistantConversation(id, "Nowa rozmowa", project, now), lastId = id)
    }

    fun appendTurn(id: String, question: String, answer: String, now: Long, endedByLimit: Boolean = false, legalSources: String = ""): AssistantHistory {
        require(question.isNotBlank() && question.length <= 40000 && answer.isNotBlank() && answer.length <= 81920)
        val chat = chats.single { it.id == id }
        require(chat.messages.size <= 198) { "Limit 100 tur rozmowy. Utwórz nową rozmowę." }
        require(chats.sumOf { c -> c.messages.sumOf { it.text.length.toLong() } } +
            question.length + answer.length <= 4_000_000L) { "Limit historii. Usuń niepotrzebne rozmowy." }
        val changed = chat.copy(title = if (chat.messages.isEmpty() && chat.title == "Nowa rozmowa")
            question.replace(Regex("\\s+"), " ").take(80) else chat.title,
            updatedAt = now, messages = chat.messages + listOf(AssistantHistoryMessage(true, question), AssistantHistoryMessage(false, answer, endedByLimit, legalSources)))
        return copy(chats = chats.map { if (it.id == id) changed else it }, lastId = id)
    }

    fun moveChat(id: String, project: String?): AssistantHistory {
        require(project == null || projects.any { it.id == project })
        require(chats.any { it.id == id })
        return copy(chats = chats.map { if (it.id == id) it.copy(projectId = project) else it })
    }

    fun renameChat(id: String, title: String): AssistantHistory {
        require(title.isNotBlank() && title.length <= 80 && chats.any { it.id == id })
        return copy(chats = chats.map { if (it.id == id) it.copy(title = title.trim()) else it })
    }

    fun selectDefault(id: String?): AssistantHistory {
        require(id == null || chats.any { it.id == id })
        return copy(defaultId = id)
    }

    fun deleteChat(id: String): AssistantHistory = copy(chats = chats.filterNot { it.id == id },
        defaultId = defaultId.takeUnless { it == id }, lastId = lastId.takeUnless { it == id })

    fun deleteProject(id: String): AssistantHistory {
        // Removing a project never silently deletes a conversation or child project.
        require(chats.none { it.projectId == id } && projects.none { it.parentId == id }) { "Najpierw przenieś rozmowy i usuń puste podprojekty." }
        return copy(projects = projects.filterNot { it.id == id })
    }

    fun clearChats(): AssistantHistory = copy(chats = emptyList(), defaultId = null, lastId = null)
}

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
                    AssistantHistoryMessage.fromJson(item)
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
            chat.messages.forEach { m.put(it.toJson()) }
            c.put(JSONObject().put("id", chat.id).put("title", chat.title).put("project", chat.projectId.orEmpty())
                .put("updated", chat.updatedAt).put("messages", m))
        }
        root.put("projects", p).put("chats", c)
        encrypted.save(context, mapOf("history" to mapOf("json" to root.toString())))
        return next
    }

    fun newId(): String = UUID.randomUUID().toString()
}
