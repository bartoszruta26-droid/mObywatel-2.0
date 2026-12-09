// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AndroidIntegrationPlanTest {
    @Test fun deferredEntriesAreUniqueAndAiRemainsPriority() {
        val entries = AndroidIntegrationPlan.entries
        assertEquals(20, entries.size)
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
        assertEquals("AI", AndroidIntegrationPlan.developmentPriority)
        assertEquals("W przygotowaniu", AndroidIntegrationPlan.status)
        assertEquals("AI", entries.single { it.id == "AND-17" }.priority)
    }
    @Test fun allSixAuditSectionsHaveExplicitCapabilities() {
        val sections = AndroidIntegrationPlan.sections
        assertEquals((1..6).toList(), sections.map { it.number })
        assertEquals(listOf(14, 14, 10, 28, 12, 15), sections.map { it.capabilities.size })
        val capabilities = AndroidIntegrationPlan.capabilities
        assertEquals(93, capabilities.size)
        assertEquals(capabilities.size, capabilities.map { it.id }.toSet().size)
        assertEquals(AndroidIntegrationPlan.entries.map { it.id }.toSet(), capabilities.map { it.parentId }.toSet())
        assertTrue(capabilities.all { it.title.isNotBlank() && it.technology.isNotBlank() })
        val expectedBySection = listOf(
            setOf("share_single", "share_multiple", "view_external", "file_provider", "documents_provider", "saf", "create_document", "open_document", "open_tree", "share_receipt", "share_mail", "share_cloud", "share_messenger", "share_print"),
            setOf("provider_root", "provider_recent", "provider_search", "provider_receipts", "provider_signed", "provider_personal", "provider_church", "provider_professional", "provider_foundation", "provider_medical", "provider_certificates", "provider_archive", "provider_attachment", "provider_revoke"),
            setOf("receive_send", "receive_multiple", "receive_view", "receive_save", "receive_ocr", "receive_sign", "receive_verify", "receive_edit", "receive_print", "receive_qr"),
            setOf("print_framework", "pdf_sign", "pdf_verify", "photo_picker", "camera_scan", "contacts", "vcard", "calendar", "autofill", "credential_manager", "shortcuts", "widgets", "quick_settings", "biometric", "keystore", "work_manager", "bluetooth", "ble", "nfc", "app_links", "deep_links", "asr", "tts", "content_provider", "aidl", "notifications", "maps", "editors"),
            setOf("widget_identity", "widget_receipt", "widget_scan", "widget_sign", "widget_owd", "widget_mail", "widget_transactions", "widget_documents", "shortcut_receipt", "shortcut_scan", "shortcut_sign", "shortcut_identity"),
            setOf("nextcloud_files", "nextcloud_contacts", "nextcloud_calendar", "nextcloud_tables", "gmail", "thunderbird", "word", "collabora", "acrobat", "termux", "tasker", "macrodroid", "quick_share", "chatgpt", "autopilot")
        )
        sections.forEachIndexed { index, section ->
            assertEquals(expectedBySection[index], section.capabilities.map { it.id }.toSet())
        }
    }
    @Test fun everyCapabilityResolvesToItsOwnPreparationScreen() {
        AndroidIntegrationPlan.capabilities.forEach { entry ->
            assertEquals(entry, AndroidIntegrationPlan.findCapability(entry.id))
        }
        assertNull(AndroidIntegrationPlan.findCapability(null))
        assertNull(AndroidIntegrationPlan.findCapability("unknown"))
    }
    @Test fun everyCapabilityHasWorkSpecAndReleaseGates() {
        val expected = AndroidIntegrationPlan.entries.map { it.id }.toSet()
        val specs = AndroidIntegrationWorkPlan.specifications
        assertEquals(20, specs.size)
        assertEquals(expected, specs.map { it.parentId }.toSet())
        AndroidIntegrationPlan.capabilities.forEach { capability ->
            val spec = AndroidIntegrationWorkPlan.spec(capability.parentId)
            assertTrue(spec.flow.split(" → ").size >= 3)
            assertTrue(spec.input.isNotBlank() && spec.security.isNotBlank() && spec.acceptance.isNotBlank())
            assertTrue(AndroidIntegrationWorkPlan.sectionFor(capability) in 1..6)
            val gates = AndroidIntegrationWorkPlan.gatesFor(capability)
            assertEquals(IntegrationReleaseGate.READY, gates.last())
            assertEquals(capability.parentId != "AND-17", IntegrationReleaseGate.AI_FIRST in gates)
        }
        assertEquals(IntegrationReleaseGate.AI_FIRST, AndroidIntegrationWorkPlan.deferredGate)
        assertEquals(4, (1..6).mapNotNull { AndroidIntegrationWorkPlan.illustration(it) }.size)
    }
}
