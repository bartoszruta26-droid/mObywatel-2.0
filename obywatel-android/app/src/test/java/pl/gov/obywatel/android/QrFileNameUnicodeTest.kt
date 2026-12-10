// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QrFileNameUnicodeTest {
    @Test fun preservesSupplementaryCharactersAndExtension() {
        assertEquals("notatka-📚.txt", QrFileProtocol.safeName("../notatka-📚.txt"))
        assertEquals("📚.md", QrFileProtocol.safeName("📚.md"))
        assertEquals("𐐷.txt", QrFileProtocol.safeName("𐐷.txt"))
        val data = "Przykładowy tekst".toByteArray()
        val tx = QrFileProtocol.encode("notatka-📚.txt", "text/plain", data)
        val result = requireNotNull(QrFileProtocol.Receiver().accept(tx.single()))
        assertEquals("notatka-📚.txt", result.meta.name)
        assertArrayEquals(data, result.bytes)
    }

    @Test fun truncatesOnlyBetweenCodePointsAndKeepsByteLimit() {
        val exact = "a".repeat(72) + "📚.txt"
        val result = QrFileProtocol.safeName("a".repeat(72) + "📚b.txt")
        assertEquals(exact, result)
        assertEquals(80, result.toByteArray(Charsets.UTF_8).size)
        assertEquals("a".repeat(73) + ".txt",
            QrFileProtocol.safeName("a".repeat(73) + "📚b.txt"))
        assertEquals("📚".repeat(19) + ".txt", QrFileProtocol.safeName("📚".repeat(40) + ".txt"))
    }

    @Test fun retainsExistingSanitizationAndDiscardsUnpairedSurrogates() {
        assertEquals("ab.txt", QrFileProtocol.safeName("a\uD800b\uDC00.txt"))
        assertEquals("abc.txt", QrFileProtocol.safeName("../a:b?c.txt"))
        assertEquals("odebrany-plik.txt", QrFileProtocol.safeName(".txt"))
    }
}
