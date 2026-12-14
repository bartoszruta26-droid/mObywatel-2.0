// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class MobywatelCommunicationSnapshotTest {
    private val components = listOf("MAIL", "NEXTCLOUD", "CARDDAV", "TOR", "AI", "MOODLE", "JOOMLA", "CHATGPT")

    private fun group(root: JSONObject, component: String): JSONObject {
        val array = root.getJSONArray("components")
        return (0 until array.length()).map { array.getJSONObject(it) }
            .single { it.getString("component") == component }
    }

    @Test fun emptySnapshotIsNotEvidenceOfConnectivity() {
        val root = JSONObject(MobywatelCommunicationSnapshot.encode(DiagnosticState()))
        assertEquals(setOf("schemaVersion", "kind", "source", "level", "components"), root.keys().asSequence().toSet())
        assertEquals(1, root.getInt("schemaVersion"))
        assertEquals("mobywatel.communication.snapshot", root.getString("kind"))
        assertEquals("ANDROID_LOCAL_UNVERIFIED", root.getString("source"))
        val array = root.getJSONArray("components")
        assertEquals(components, (0 until array.length()).map { array.getJSONObject(it).getString("component") })
        for (component in components) {
            val item = group(root, component)
            assertEquals(0, item.getInt("eventCount"))
            assertEquals(0, item.getInt("errorCount"))
            assertTrue(item.isNull("lastError"))
        }
    }

    @Test fun exportsOnlyAllowlistedGroupsAndAggregateCategories() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
            DiagnosticStage.CREDENTIAL_SELECTION, DiagnosticOutcome.OK, port = 993, operationId = 987654321)
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
            DiagnosticStage.CONNECT_AND_AUTH, DiagnosticOutcome.ERROR, error = DiagnosticError.AUTHENTICATION)
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MEDICAL, DiagnosticProtocol.LOCAL,
            DiagnosticStage.MEDICAL_ARCHIVE_DECRYPT, DiagnosticOutcome.ERROR, error = DiagnosticError.OTHER)
        val raw = MobywatelCommunicationSnapshot.encode(log.state.value)
        val root = JSONObject(raw)
        val mail = group(root, "MAIL")
        assertEquals(setOf("component", "eventCount", "errorCount", "lastError"), mail.keys().asSequence().toSet())
        assertEquals(2, mail.getInt("eventCount"))
        assertEquals(1, mail.getInt("errorCount"))
        assertEquals("AUTHENTICATION", mail.getString("lastError"))
        for (excluded in listOf("MEDICAL", "987654321", "993", "IMAP_TLS", "CREDENTIAL_SELECTION", "timestamp", "credentialScope"))
            assertFalse(raw.contains(excluded))
    }

    @Test fun snapshotUsesOnlyRetainedEventsAndKeepsLastErrorCategory() {
        val log = DiagnosticBuffer(capacity = 2).also { it.setLevel(DiagnosticLevel.DEBUG) }
        for (error in listOf(DiagnosticError.DNS, DiagnosticError.TLS, DiagnosticError.TIMEOUT)) {
            log.record(DiagnosticLevel.ERROR, DiagnosticComponent.TOR, DiagnosticProtocol.HTTPS,
                DiagnosticStage.HTTP_REQUEST, DiagnosticOutcome.ERROR, error = error)
        }
        val root = JSONObject(MobywatelCommunicationSnapshot.encode(log.state.value))
        assertEquals(2, group(root, "TOR").getInt("eventCount"))
        assertEquals(2, group(root, "TOR").getInt("errorCount"))
        assertEquals("TIMEOUT", group(root, "TOR").getString("lastError"))
    }

    @Test fun exportRemainsBoundedEvenForOversizedState() {
        val log = DiagnosticBuffer(capacity = 1000).also { it.setLevel(DiagnosticLevel.DEBUG) }
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
            DiagnosticStage.CONNECT_AND_AUTH, DiagnosticOutcome.ERROR, error = DiagnosticError.AUTHENTICATION)
        val event = log.state.value.events.single()
        val state = log.state.value.copy(events = listOf(event) +
            List(1000) { event.copy(component = DiagnosticComponent.AI, error = DiagnosticError.TIMEOUT) })
        val raw = MobywatelCommunicationSnapshot.encode(state)
        val root = JSONObject(raw)
        assertTrue(raw.toByteArray(Charsets.UTF_8).size <= 4096)
        assertEquals(0, group(root, "MAIL").getInt("eventCount"))
        assertEquals(1000, group(root, "AI").getInt("eventCount"))
        assertEquals(1000, group(root, "AI").getInt("errorCount"))
    }

    @Test fun errorWithoutCategoryAndDisabledLoggingRemainUnambiguous() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MOODLE, DiagnosticProtocol.HTTPS,
            DiagnosticStage.API_RESPONSE, DiagnosticOutcome.ERROR)
        log.setLevel(DiagnosticLevel.OFF)
        val root = JSONObject(MobywatelCommunicationSnapshot.encode(log.state.value))
        assertEquals("OFF", root.getString("level"))
        assertEquals(1, group(root, "MOODLE").getInt("errorCount"))
        assertTrue(group(root, "MOODLE").isNull("lastError"))
    }

    @Test fun nonCommunicationEventsDoNotEnterTheExportEvenWhenTheyDisplaceHistory() {
        val log = DiagnosticBuffer(capacity = 1).also { it.setLevel(DiagnosticLevel.DEBUG) }
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
            DiagnosticStage.CONNECT_AND_AUTH, DiagnosticOutcome.ERROR, error = DiagnosticError.AUTHENTICATION)
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MEDICAL, DiagnosticProtocol.LOCAL,
            DiagnosticStage.MEDICAL_ARCHIVE_DECRYPT, DiagnosticOutcome.ERROR, error = DiagnosticError.OTHER)
        val raw = MobywatelCommunicationSnapshot.encode(log.state.value)
        assertEquals(0, group(JSONObject(raw), "MAIL").getInt("eventCount"))
        assertFalse(raw.contains("MEDICAL"))
    }
}
