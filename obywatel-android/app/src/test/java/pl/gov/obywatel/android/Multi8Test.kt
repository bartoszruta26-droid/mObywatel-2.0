// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class Multi8Test {
    @Test fun polishStressAndDigraphs() {
        assertEquals("dʑˈɛɲ dˈɔbrɨ.", Multi8Polish.phones("Dzień dobry."))
        assertEquals("tʃˈɛɕtɕ!", Multi8Polish.phones("Cześć!"))
        assertTrue(Multi8Polish.phones("Łódź").endsWith("tɕ"))
        assertTrue(Multi8Polish.phones("8").contains("ɕ"))
    }

    @Test fun idsRespectModelAlphabet() {
        val alphabet = "0123456789 !\"#\$'(),-.:;?^_abcdefhijklmnopqrstuvwxyzæçðøħŋœǀǁǂǃɐɑɒɓɔɕɖɗɘəɚɛɜɞɟɠɡɢɣɤɥɦɧɨɪɫɬɭɮɯɰɱɲɳɴɵɶɸɹɺɻɽɾʀʁʂʃʄʈʉʊʋʌʍʎʏʐʑʒʔʕʘʙʛʜʝʟʡʢʰʲˈˌːˑ˞ˤ̧̩̪̯̺̻̃βεθχᵻ↑↓ⱱ".mapIndexed { i, ch -> ch.toString() to i.toLong() }.toMap()
        val ids = Multi8Polish.ids("Zażółć gęślą jaźń. " + Multi8.PHRASE, alphabet)
        assertEquals(alphabet.getValue("^"), ids.first())
        assertEquals(alphabet.getValue("$"), ids.last())
        for (i in 1 until ids.lastIndex step 2) assertEquals(alphabet.getValue("_"), ids[i])
        assertTrue(runCatching { Multi8Polish.ids("   ", alphabet) }.isFailure)
    }
}
