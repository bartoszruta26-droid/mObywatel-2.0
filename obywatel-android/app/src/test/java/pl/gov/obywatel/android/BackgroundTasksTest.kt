// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class BackgroundTasksTest {
    @Test fun leavingScreenDoesNotCancelTaskOrStartDuplicate() = runBlocking {
        val owner = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val state = BackgroundCatalog()
        val gate = CompletableDeferred<Unit>()
        var starts = 0
        val screen = launch {
            state.start(owner) { starts++; gate.await(); listOf("Kurs") }
            state.start(owner) { error("duplicate") }
            awaitCancellation()
        }
        yield()
        val task = requireNotNull(state.job)
        screen.cancelAndJoin()
        assertTrue(task.isActive)
        gate.complete(Unit)
        task.join()
        assertEquals(1, starts)
        assertEquals(listOf("Kurs"), state.titles)
        assertNull(state.job)
        owner.cancel()
    }

    @Test fun catalogDecodingAndErrors() {
        assertEquals(listOf("Łódź"), catalogNames(CommunicationApiService.JOOMLA,
            """{"data":[{"attributes":{"title":"Łódź"}}]}"""))
        assertEquals(listOf("Kurs"), catalogNames(CommunicationApiService.MOODLE, """[{"fullname":"Kurs"}]"""))
        assertTrue(runCatching { catalogNames(CommunicationApiService.MOODLE, """{"exception":"error"}""") }.isFailure)
    }

    @Test fun tokensAreNeverInUrls() {
        val moodle = CommunicationApiProfile(CommunicationApiService.MOODLE,
            "https://example.org/webservice/rest/server.php", "fake-token")
        val joomla = CommunicationApiProfile(CommunicationApiService.JOOMLA,
            "https://example.org/api/index.php/v1/content/articles", "fake-token")
        assertFalse(catalogRequest(moodle, 15).url.toString().contains("fake-token"))
        assertEquals("50", catalogRequest(joomla, offset = 50).url.queryParameter("list[start]"))
        assertFalse(catalogRequest(joomla).url.toString().contains("fake-token"))
    }
}
