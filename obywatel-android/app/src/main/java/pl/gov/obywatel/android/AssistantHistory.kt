// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal const val ASSISTANT_HISTORY_SEARCH_LIMIT = 100
private const val HISTORY_EXCERPT_CODE_POINT_LIMIT = 160

internal data class AssistantHistoryMessage(val user: Boolean, val text: String)
internal data class AssistantProject(val id: String, val name: String, val parentId: String?)
internal data class AssistantConversation(val id: String, val title: String, val projectId: String?,
    val updatedAt: Long, val messages: List<AssistantHistoryMessage> = emptyList())

internal data class AssistantConversationMatch(
    val chat: AssistantConversation,
    val messageIndex: Int? = null,
    val excerpt: String? = null
)

internal data class AssistantHistory(
    val projects: List<AssistantProject> = emptyList(),
    val chats: List<AssistantConversation> = emptyList(),
    val defaultId: String? = null,
    val lastId: String? = null
) {
    fun openingChat(): String? = defaultId?.takeIf { id -> chats.any { it.id == id } }
        ?: lastId?.takeIf { id -> chats.any { it.id == id } }
        ?: chats.maxByOrNull { it.updatedAt }?.id

    /** Validate against the latest stored history before committing a UI selection. */
    fun selectChat(id: String): AssistantHistory {
        require(chats.any { it.id == id }) { "Wybrana rozmowa nie jest już dostępna." }
        return copy(lastId = id)
    }

    /** Literal, local search; its matches never change conversation or default metadata. */
    fun searchConversations(
        query: String,
        projectId: String? = null,
        allProjects: Boolean = true
    ): List<AssistantConversationMatch> {
        val term = query.trim()
        return chats.asSequence()
            .filter { allProjects || it.projectId == projectId }
            .mapNotNull { chat ->
                if (term.isEmpty()) return@mapNotNull AssistantConversationMatch(chat)
                val messageMatch = chat.messages.withIndex().firstNotNullOfOrNull { (index, message) ->
                    val offset = message.text.indexOf(term, ignoreCase = true)
                    if (offset >= 0) index to offset else null
                }
                if (messageMatch == null) {
                    if (chat.title.contains(term, ignoreCase = true)) AssistantConversationMatch(chat) else null
                } else {
                    val (index, offset) = messageMatch
                    AssistantConversationMatch(chat, index, historyMatchExcerpt(chat.messages[index].text, offset, term.length))
                }
            }
            .sortedWith(compareByDescending<AssistantConversationMatch> { it.chat.id == defaultId }
                .thenByDescending { it.chat.updatedAt })
            .toList()
    }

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

    fun appendTurn(id: String, question: String, answer: String, now: Long): AssistantHistory {
        require(question.isNotBlank() && question.length <= 2000 && answer.isNotBlank() && answer.length <= 16000)
        val chat = chats.single { it.id == id }
        require(chat.messages.size <= 198) { "Limit 100 tur rozmowy. Utwórz nową rozmowę." }
        require(chats.sumOf { c -> c.messages.sumOf { it.text.length.toLong() } } +
            question.length + answer.length <= 4_000_000L) { "Limit historii. Usuń niepotrzebne rozmowy." }
        val changed = chat.copy(title = if (chat.messages.isEmpty() && chat.title == "Nowa rozmowa")
            question.replace(Regex("\\s+"), " ").take(80) else chat.title,
            updatedAt = now, messages = chat.messages + listOf(AssistantHistoryMessage(true, question), AssistantHistoryMessage(false, answer)))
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

private fun historyMatchExcerpt(text: String, matchStart: Int, matchLength: Int): String {
    val total = text.codePointCount(0, text.length)
    if (total <= HISTORY_EXCERPT_CODE_POINT_LIMIT) return text
    // Keep source surrogate pairs intact even if a query contains only one half.
    val safeStart = if (matchStart > 0 && text[matchStart].isLowSurrogate() &&
        text[matchStart - 1].isHighSurrogate()) matchStart - 1 else matchStart
    val matchEnd = matchStart + matchLength
    val safeEnd = if (matchEnd < text.length && text[matchEnd].isLowSurrogate() &&
        text[matchEnd - 1].isHighSurrogate()) matchEnd + 1 else matchEnd
    val startInCodePoints = text.codePointCount(0, safeStart)
    val matchCodePoints = text.codePointCount(safeStart, safeEnd)
    // Reserve room for both ellipses; the full query fits within the UI's limit.
    val bodyLimit = HISTORY_EXCERPT_CODE_POINT_LIMIT - 2
    val contextBefore = (bodyLimit - matchCodePoints.coerceAtMost(bodyLimit)) / 2
    val first = (startInCodePoints - contextBefore).coerceIn(0, total - bodyLimit)
    val end = first + bodyLimit
    val firstChar = text.offsetByCodePoints(0, first)
    val endChar = text.offsetByCodePoints(firstChar, bodyLimit)
    return buildString {
        if (first > 0) append('…')
        append(text, firstChar, endChar)
        if (end < total) append('…')
    }
}
