// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test

class OdsDocumentReferenceTest {
    @Test fun resolution() { assertEquals("https://docs.un.org/en/A/RES/55/2", OdsDocumentReference.parse("A/RES/55/2")?.officialLink.toString()) }
    @Test fun normalize() { assertEquals("A/RES/55/2", OdsDocumentReference.parse(" a/res/55/2 ")?.symbol) }
    @Test fun language() { assertEquals("/fr/A/RES/55/2", OdsDocumentReference.parse("A/RES/55/2", UnDocumentLanguage.FRENCH)?.officialLink?.path) }
    @Test fun rejectUrl() { assertNull(OdsDocumentReference.parse("https://example.com/a")) }
    @Test fun rejectQueryFragment() { assertNull(OdsDocumentReference.parse("A/1?x=y")); assertNull(OdsDocumentReference.parse("A/1#part")) }
    @Test fun rejectRelativeSegments() { assertNull(OdsDocumentReference.parse("A/../1")); assertNull(OdsDocumentReference.parse("A/./1")) }
    @Test fun rejectEncodedInput() { assertNull(OdsDocumentReference.parse("A/%2F/1")) }
    @Test fun lengthLimit() { assertNull(OdsDocumentReference.parse("A/" + "B".repeat(121))) }
}
