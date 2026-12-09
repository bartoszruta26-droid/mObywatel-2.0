// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AndroidIntegrationExecutionPlanTest {
    @Test fun everyCapabilityHasFourUniqueTasksAndSpecificAcceptance() {
        val caps = AndroidIntegrationPlan.capabilities
        assertEquals(caps.map { it.id }.toSet(), AndroidIntegrationExecutionPlan.work.keys)
        val tasks = caps.flatMap { AndroidIntegrationExecutionPlan.taskIds(it.id) }
        assertEquals(372, tasks.size)
        assertEquals(tasks.size, tasks.toSet().size)
        assertTrue(caps.all { AndroidIntegrationExecutionPlan.acceptanceFor(it.id).isNotBlank() })
    }

    @Test fun dependencyGraphIsCompleteAndAcyclic() {
        val graph = AndroidIntegrationExecutionPlan.prerequisites
        assertEquals(AndroidIntegrationPlan.entries.map { it.id }.toSet(), graph.keys)
        assertTrue(graph.values.flatten().all { it in graph.keys })
        val visited = mutableSetOf<String>()
        val visiting = mutableSetOf<String>()
        fun walk(id: String) {
            if (id in visited) return
            assertTrue("Cycle at $id", visiting.add(id))
            graph.getValue(id).forEach { walk(it) }
            visiting.remove(id)
            visited.add(id)
        }
        graph.keys.forEach { walk(it) }
        assertEquals(graph.keys, visited)
    }
}
