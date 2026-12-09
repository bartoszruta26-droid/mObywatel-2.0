// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidIntegrationExecutionAssetTest {
    @Test fun packagedBacklogMatchesRuntimeCatalog() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val json = context.assets.open("content/android_integration_backlog.json").bufferedReader().use { JSONObject(it.readText()) }
        assertEquals("planning_only", json.getString("mode"))
        assertEquals("AI", json.getString("priority"))
        assertTrue(json.getBoolean("homeScreenExcluded"))
        val array = json.getJSONArray("capabilities")
        assertEquals(AndroidIntegrationPlan.capabilities.size, array.length())
        val ids = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            val entry = array.getJSONObject(i)
            val id = entry.getString("id")
            assertTrue(ids.add(id))
            assertEquals("planned", entry.getString("status"))
            assertEquals(AndroidIntegrationExecutionPlan.acceptanceFor(id), entry.getString("acceptance"))
            val tasks = entry.getJSONArray("tasks")
            assertEquals(AndroidIntegrationExecutionPlan.taskIds(id),
                (0 until tasks.length()).map { tasks.getJSONObject(it).getString("id") })
        }
        assertEquals(AndroidIntegrationExecutionPlan.work.keys, ids)
    }
}
