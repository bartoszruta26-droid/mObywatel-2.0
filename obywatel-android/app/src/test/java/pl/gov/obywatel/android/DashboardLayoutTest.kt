// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class DashboardLayoutTest {
    private val known = setOf("a", "b", "c", "d")
    private val layout = DashboardLayout("c|a|vat_group|b|d", "c,b|a,d")
    private val fields = mapOf(DashboardLayout.FIELD to layout.encode(), "firstNames" to "Anna")

    @Test fun vcardAndProtectedBackupPreserveOrderAndStacks() {
        val vcard = VCardCodec.encodeArchive(fields)
        assertEquals(layout, DashboardLayout.fromArchive(VCardCodec.decodeForImport(vcard), known))
        val password = "test-backup-layout".toCharArray()
        val bytes = PortableArchiveIO.encodeProtected(fields, password)
        assertEquals(layout, DashboardLayout.fromArchive(PortableArchiveIO.decodeProtected(bytes, password), known))
    }

    @Test fun automaticSnapshotPreservesLayout() {
        val password = "test-recovery-layout".toCharArray()
        val bytes = EncryptedArchiveCodec.encrypt(RecoverySnapshotCodec.payload(fields), password)
        assertEquals(layout, DashboardLayout.fromArchive(RecoverySnapshotCodec.decode(bytes, password), known))
    }

    @Test fun missingOldLayoutDiffersFromDeliberatelyEmptyLayout() {
        assertNull(DashboardLayout.fromArchive(emptyMap(), known))
        val empty = DashboardLayout("", "")
        assertEquals(empty, DashboardLayout.fromArchive(mapOf(DashboardLayout.FIELD to empty.encode()), known))
    }

    @Test fun removeObsoleteAndDuplicateTiles() {
        val old = DashboardLayout("a|old|b|a", "a,b,old|c,b,d")
        assertEquals(DashboardLayout("a|b", "a,b|c,d"),
            DashboardLayout.fromArchive(mapOf(DashboardLayout.FIELD to old.encode()), known))
    }
}
