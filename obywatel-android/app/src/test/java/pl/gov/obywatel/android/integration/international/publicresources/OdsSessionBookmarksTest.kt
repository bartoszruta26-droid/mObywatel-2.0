// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test

class OdsSessionBookmarksTest {
    private val en = UnDocumentLanguage.ENGLISH
    private val fr = UnDocumentLanguage.FRENCH
    @Test fun startsEmpty() { assertTrue(OdsSessionBookmarks.empty().entries.isEmpty()) }
    @Test fun normalizedSymbol() { assertEquals("A/RES/55/2", OdsSessionBookmarks.empty().add(" a/res/55/2 ", en).entries.single().symbol) }
    @Test fun duplicateIgnored() { assertEquals(1, OdsSessionBookmarks.empty().add("A/1", en).add("a/1", en).entries.size) }
    @Test fun differentLanguageRetained() { assertEquals(2, OdsSessionBookmarks.empty().add("A/1", en).add("A/1", fr).entries.size) }
    @Test fun rejectsUrl() { assertTrue(OdsSessionBookmarks.empty().add("https://example.invalid/", en).entries.isEmpty()) }
    @Test fun rejectsTraversal() { assertTrue(OdsSessionBookmarks.empty().add("A/../1", en).entries.isEmpty()) }
    @Test fun removal() { val b = OdsSessionBookmarks.empty().add("A/1", en); assertTrue(b.remove(b.entries.single()).entries.isEmpty()) }
    @Test fun limit() { var b = OdsSessionBookmarks.empty(); repeat(60) { b = b.add("A/$it", en) }; assertEquals(50, b.entries.size) }
    @Test fun clear() { assertTrue(OdsSessionBookmarks.empty().add("A/1", en).clear().entries.isEmpty()) }
    @Test fun immutableUpdates() { val empty = OdsSessionBookmarks.empty(); val next = empty.add("A/1", en); assertTrue(empty.entries.isEmpty()); assertEquals(1, next.entries.size) }
}
