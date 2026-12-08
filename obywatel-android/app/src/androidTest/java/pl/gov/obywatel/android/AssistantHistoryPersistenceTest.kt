// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AssistantHistoryPersistenceTest {
    @Test fun encryptedHistoryRetainsConversationAndDefaultAcrossReads() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val initial = AssistantHistoryStore.load(context)
        val project = AssistantHistoryStore.newId()
        val chat = AssistantHistoryStore.newId()
        try {
            AssistantHistoryStore.update(context) { it.addProject(project, "Test", null)
                .addChat(chat, project, 1L).appendTurn(chat, "Pytanie", "Odpowiedź", 2L).selectDefault(chat) }
            val saved = AssistantHistoryStore.load(context)
            assertEquals(chat, saved.openingChat())
            assertEquals("Odpowiedź", saved.chats.single { it.id == chat }.messages.last().text)
            AssistantHistoryStore.update(context) { it.deleteChat(chat).deleteProject(project) }
            assertTrue(AssistantHistoryStore.load(context).chats.none { it.id == chat })
        } finally {
            AssistantHistoryStore.update(context) { initial }
        }
    }
}
