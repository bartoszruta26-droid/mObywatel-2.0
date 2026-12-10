// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AssistantHistorySearchTest {
    @Test
    fun findsTitlesAndLaterQuestionsOrAnswersWithoutChangingTheHistory() {
        val titleOnly = conversation("title", "Sprawy: ŁÓDŹ", 1, "Pytanie ogólne", "Informacja")
        val question = conversation("question", "Sprawy rodzinne", 2,
            "Pierwsza sprawa", "Pierwsza odpowiedź", "Czy Łódź ma taki formularz?", "Łódź udostępnia formularz.")
        val answer = conversation("answer", "Adres urzędu", 3, "Gdzie złożyć pismo?", "Urząd: Łódź.")
        val both = conversation("both", "Łódź — terminy", 4, "Łódź: jakie są terminy?", "Sprawdź formularz.")
        val unrelated = conversation("unrelated", "Inna sprawa", 5, "Warszawa", "Informacja")
        val history = AssistantHistory(chats = listOf(titleOnly, question, answer, both, unrelated),
            defaultId = question.id, lastId = unrelated.id)
        val snapshot = history.copy(chats = history.chats.map { it.copy(messages = it.messages.toList()) })

        val matches = history.searchConversations("  łÓdŹ  ").associateBy { it.chat.id }

        assertEquals(setOf("title", "question", "answer", "both"), matches.keys)
        assertNull(matches.getValue("title").messageIndex)
        assertNull(matches.getValue("title").excerpt)
        assertEquals(2, matches.getValue("question").messageIndex)
        assertEquals(question.messages[2].text, matches.getValue("question").excerpt)
        assertEquals(1, matches.getValue("answer").messageIndex)
        assertEquals(answer.messages[1].text, matches.getValue("answer").excerpt)
        assertEquals(0, matches.getValue("both").messageIndex)
        assertSame(question, matches.getValue("question").chat)
        assertEquals(snapshot, history)
    }

    @Test
    fun literalSearchKeepsExactProjectScopeAndDefaultFirstRecentOrder() {
        val default = conversation("default", "[A+B]", 1).copy(projectId = "parent")
        val newer = conversation("newer", "[a+b] ponownie", 100).copy(projectId = "parent")
        val child = conversation("child", "[A+B] dziecko", 150).copy(projectId = "child")
        val other = conversation("other", "[a+b] inne", 200).copy(projectId = "other-project")
        val unassigned = conversation("unassigned", "[A+B] bez projektu", 10)
        val regexLike = conversation("unmatched", "AAAB", 300).copy(projectId = "parent")
        val history = AssistantHistory(
            projects = listOf(AssistantProject("parent", "Rodzina", null),
                AssistantProject("child", "Podprojekt", "parent"), AssistantProject("other-project", "Inne", null)),
            chats = listOf(unassigned, regexLike, newer, other, child, default), defaultId = default.id
        )

        assertEquals(listOf("default", "newer"),
            history.searchConversations("[a+b]", "parent", allProjects = false).map { it.chat.id })
        assertEquals(listOf("unassigned"),
            history.searchConversations("[a+b]", allProjects = false).map { it.chat.id })
        assertEquals(listOf("default", "other", "child", "newer", "unassigned"),
            history.searchConversations("[a+b]", "parent").map { it.chat.id })
    }

    @Test
    fun blankQueryListsConversationsWithoutInventingMessageMatches() {
        val older = conversation("older", "Starsza", 1, "Pierwsze pytanie", "Odpowiedź")
        val recent = conversation("recent", "Nowsza", 2, "Nowsze pytanie", "Odpowiedź")
        val assigned = conversation("project", "Projekt", 3).copy(projectId = "p")
        val history = AssistantHistory(projects = listOf(AssistantProject("p", "Projekt", null)),
            chats = listOf(recent, assigned, older), defaultId = older.id)

        val matches = history.searchConversations(" \n\t ", allProjects = false)

        assertEquals(listOf(older, recent), matches.map { it.chat })
        assertTrue(matches.all { it.messageIndex == null && it.excerpt == null })
        assertEquals(listOf(older, assigned, recent), history.searchConversations("").map { it.chat })
    }

    @Test
    fun boundedExcerptsKeepTheMatchedTextAndWholeUnicodeCharacters() {
        val term = "Łódź😀"
        val short = "🙂Przed $term po🚀"
        val exactlyAtLimit = "😀".repeat(155) + term
        val cases = listOf(
            short to term,
            exactlyAtLimit to term,
            (term + "🚀".repeat(220)) to term,
            ("😀".repeat(220) + term + "🚀".repeat(220)) to term,
            ("😀".repeat(220) + term) to term,
            ("😀".repeat(100) + "X".repeat(ASSISTANT_HISTORY_SEARCH_LIMIT) + "🚀".repeat(100)) to
                "X".repeat(ASSISTANT_HISTORY_SEARCH_LIMIT)
        )

        for ((text, query) in cases) {
            val excerpt = excerpt(text, query)
            assertTrue("The full UI-sized query must remain visible", excerpt.contains(query))
            assertTrue("Excerpt exceeds its display limit", excerpt.codePointCount(0, excerpt.length) <= 160)
            assertTrue("Excerpt split a surrogate pair", Charsets.UTF_8.newEncoder().canEncode(excerpt))
        }
        assertEquals(short, excerpt(short, term))
        assertEquals(exactlyAtLimit, excerpt(exactlyAtLimit, term))
        assertTrue(excerpt("😀".repeat(220) + term + "🚀".repeat(220), term).let {
            it.startsWith("…") && it.endsWith("…")
        })
    }

    @Test
    fun selectionChangesOnlyLastOpenedAndRejectsAChatDeletedAfterListing() {
        val displayed = AssistantHistory().addProject("p", "Projekt", null)
            .addChat("a", "p", 1).appendTurn("a", "Pytanie", "Odpowiedź", 2)
            .addChat("b", null, 3).selectDefault("b")

        val selected = displayed.selectChat("a")

        assertEquals(displayed.copy(lastId = "a"), selected)
        assertEquals("b", displayed.lastId)
        assertEquals("b", selected.openingChat())
        val latest = selected.deleteChat("a")
        val snapshot = latest.copy(chats = latest.chats.toList())
        assertThrows(IllegalArgumentException::class.java) { latest.selectChat("a") }
        assertEquals(snapshot, latest)
        assertNull(latest.lastId)
        assertEquals(listOf("b"), latest.chats.map { it.id })
    }

    private fun conversation(id: String, title: String, updated: Long, vararg messages: String) =
        AssistantConversation(id, title, null, updated,
            messages.mapIndexed { index, text -> AssistantHistoryMessage(index % 2 == 0, text) })

    private fun excerpt(text: String, query: String): String {
        val history = AssistantHistory(chats = listOf(conversation("excerpt", "Rozmowa", 0, text)))
        val match = history.searchConversations(query).single()
        assertEquals(0, match.messageIndex)
        return checkNotNull(match.excerpt)
    }
}
