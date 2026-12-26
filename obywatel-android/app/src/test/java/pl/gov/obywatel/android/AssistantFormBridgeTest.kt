// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AssistantFormBridgeTest {
    private val fields = listOf("Nazwa", "Uwagi")
    private val input = listOf("uwagi: czas 14:30", "nazwa: Próba")
    @Test fun extraNamesCannotShadowNumbersOrLabels() {
        assertTrue(validExtraName("Miejsce odbioru", fields))
        for (name in listOf("", "UWAGI", "1", "A:B", "A\nB", "x".repeat(81)))
            assertFalse(validExtraName(name,fields))
    }
    @Test fun attachmentKeepsPolishCharactersAndEmbeddedColons() {
        val lines = attachmentLines("\uFEFF Nazwa: Łódź\r\n\n Uwagi: 12:45 ").lines()
        assertEquals(mapOf(0 to "Łódź",1 to "12:45"), exactFormLines(fields,lines))
        assertTrue(runCatching { attachmentLines("x".repeat(32001)) }.isFailure)
    }
    @Test fun matchingCopiesOnlyOriginalValues() {
        val expected = mapOf(0 to "Próba", 1 to "czas 14:30")
        assertEquals(expected, matchFormLines(fields,input,"1=2\n2=1"))
        assertEquals(expected, exactFormLines(fields,input))
        assertEquals(mapOf(0 to "A"), exactFormLines(fields,listOf("1: A")))
    }
    @Test fun ambiguousOrGeneratedValuesFailClosed() {
        assertTrue(exactFormLines(listOf("X","X"),listOf("X: A")).isEmpty())
        for (text in listOf("1=1","0=1","3=1","1=99","1=1\n2=1","1=1\n1=2","1=inne","1=1\nZapisz"))
            assertTrue(matchFormLines(fields,input,text).isEmpty())
    }
    @Test fun commandsOnlySelectCatalogQuery() {
        assertEquals("paszport",documentQuery("Otwórz kafelek paszport"))
        assertEquals("",documentQuery("/dokumenty"))
        assertNull(documentQuery("/dokumentacja"))
        assertNull(documentQuery("Wpisz /dokumenty"))
    }
}
