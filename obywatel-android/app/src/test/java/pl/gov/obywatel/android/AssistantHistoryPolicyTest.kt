// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AssistantHistoryPolicyTest {
    @Test fun defaultWinsOverLastOpenedAndDeletionFallsBack() {
        val history = AssistantHistory().addChat("a", null, 1).addChat("b", null, 2).selectDefault("a")
        assertEquals("a", history.openingChat())
        assertEquals("b", history.deleteChat("a").openingChat())
        assertNull(history.deleteChat("a").defaultId)
        assertNull(history.clearChats().openingChat())
    }
    @Test fun projectTreeAndMovingChatsPreserveConversation() {
        val history = AssistantHistory().addProject("p", "Budownictwo", null)
            .addProject("s", "Kaplica", "p").addChat("a", "p", 1)
            .appendTurn("a", "Termin zgłoszenia", "Sprawdź dokumenty", 2)
            .moveChat("a", "s").renameChat("a", "Terminy").selectDefault("a")
        assertEquals("Budownictwo / Kaplica", history.projectPath("s"))
        assertEquals("s", history.chats.single().projectId)
        assertEquals(2, history.chats.single().messages.size)
        assertEquals("Terminy", history.chats.single().title)
        assertTrue(runCatching { history.deleteProject("p") }.isFailure)
        assertTrue(runCatching { history.deleteProject("s") }.isFailure)
        assertEquals(2, history.clearChats().projects.size)
        assertTrue(history.deleteChat("a").deleteProject("s").deleteProject("p").projects.isEmpty())
    }
    @Test fun rejectInvalidParentAndDepthWithoutLosingOriginalState() {
        var h = AssistantHistory()
        repeat(8) { i -> h = h.addProject("p$i", "Poziom $i", if (i == 0) null else "p${i-1}") }
        assertTrue(runCatching { h.addProject("p8", "Za głęboko", "p7") }.isFailure)
        assertTrue(runCatching { h.addProject("x", "Nie istnieje", "absent") }.isFailure)
        assertEquals(8, h.projects.size)
    }
    @Test fun chatHistoryNeverSilentlyDropsEarlierMessages() {
        var h = AssistantHistory().addChat("a", null, 0)
        repeat(100) { i -> h = h.appendTurn("a", "Pytanie $i", "Odpowiedź $i", i.toLong()) }
        assertEquals(200, h.chats.single().messages.size)
        assertEquals("Pytanie 0", h.chats.single().messages.first().text)
        assertTrue(runCatching { h.appendTurn("a", "Jeszcze", "Odpowiedź", 101) }.isFailure)
    }
}
