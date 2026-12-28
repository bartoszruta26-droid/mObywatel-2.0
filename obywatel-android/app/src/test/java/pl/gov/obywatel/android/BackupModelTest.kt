// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BackupModelTest {
    @Test fun onlyRestoreMatchingCatalogModelWithNoActiveSelection() {
        val pack = qwenPacks.first()
        val raw = BackupModel.snapshot(pack).getValue(BackupModel.FIELD)
        assertFalse(raw.contains("https://"))
        assertEquals(pack, BackupModel.match(raw, listOf(pack), null))
        assertNull(BackupModel.match(raw, listOf(pack), pack))
        assertNull(BackupModel.match(raw, emptyList(), null))
        assertNull(BackupModel.match(raw.replace(pack.parts.first().hash, "bad"), listOf(pack), null))
        assertNull(BackupModel.match(null, listOf(pack), null))
        assertTrue(BackupModel.snapshot(null).isEmpty())
    }
}
