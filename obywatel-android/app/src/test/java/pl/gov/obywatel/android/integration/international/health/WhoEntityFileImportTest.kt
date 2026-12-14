// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.junit.Assert.*
import org.junit.Test

class WhoEntityFileImportTest {
    private val raw = """{"@id":"http://id.who.int/icd/release/11/2026-01/icf/123","code":"TEST","title":{"@language":"en","@value":"Synthetic reference"}}"""
    @Test fun importsLocalEntity() { val r = HealthFileImport.readWhoEntity { raw.byteInputStream() }; assertEquals(HealthFileStatus.AVAILABLE, r.status); assertEquals(HealthReferenceSystem.ICF, r.reference?.system); assertNotNull(r.whoEntityId) }
    @Test fun acceptsBom() { assertEquals(HealthFileStatus.AVAILABLE, HealthFileImport.readWhoEntity { ("\uFEFF" + raw).byteInputStream() }.status) }
    @Test fun oversizedRejected() { assertEquals(HealthFileStatus.TOO_LARGE, HealthFileImport.readWhoEntity { " ".repeat(250001).byteInputStream() }.status) }
    @Test fun invalidEntityRejected() { assertEquals(HealthFileStatus.INVALID_DATA, HealthFileImport.readWhoEntity { "{}".byteInputStream() }.status) }
}
