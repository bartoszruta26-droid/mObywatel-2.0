// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AssistantTasksTest {
    @Test fun onlyExplicitCommandsRoute() {
        assertEquals("Poczta" to "", assistantRoute("Odbierz pocztę"))
        assertEquals("WWW" to "dowód", assistantRoute("/www dowód"))
        assertEquals("Android" to "Sprawdź", assistantRoute("/android Sprawdź"))
        assertEquals("ChatGPT" to "a b", assistantRoute("/chatgpt a b"))
        assertNull(assistantRoute("tekst /android restart"))
        assertNull(assistantRoute("/poczta wyślij"))
        assertNull(assistantRoute("/www2 test"))
    }
    @Test fun eachPromptFitsOrFailsWithoutTruncation() {
        for (task in AssistantTask.entries) {
            assertNull(task.prompt(""))
            assertNull(task.prompt("x".repeat(2000)))
            val source = "ż".repeat(1700)
            assertTrue(task.prompt(source)!!.endsWith(source))
        }
    }
}
