// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AssistantWebFormsTest {
    @Test fun onlyEditableTextAndNoImportedValues() {
        val page = assistantPage("""<form><label for="n">Imię</label><input id="n" value="private">
            <input type="hidden" name="hidden"><input type=password name=p>
            <input name="otp"><input name=x autocomplete="cc-number">
            <input readonly name=a><fieldset disabled><input name=b></fieldset>
            <textarea name="Uwagi">private</textarea></form><form><input type=email name=email></form>""")
        assertEquals(listOf(listOf("Imię","Uwagi"),listOf("email")),page.forms)
        assertFalse(page.text.contains("private"))
    }
    @Test fun assistantRoutesAndMapping() {
        assertEquals("karty\nSklep: A", documentQuery("/formularz karty\nSklep: A"))
        assertEquals("Nextcloud", documentQuery("/funkcje Nextcloud"))
        assertEquals("WWW" to "zdrowie", assistantRoute("otwórz przeglądarkę zdrowie"))
        assertEquals(mapOf(1 to "0012"), matchFormLines(listOf("Imię","Numer"),listOf("ID: 0012"),"2=1"))
        assertTrue(matchFormLines(listOf("Imię"),listOf("Imię: A"),"1=1\n2=1").isEmpty())
    }
}
