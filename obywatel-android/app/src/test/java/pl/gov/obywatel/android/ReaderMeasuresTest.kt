// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ReaderMeasuresTest {
    @Test fun spokenMeasurements() {
        assertEquals("od dwóch do pięciu minut", ReaderScript.polish("2–5 min", true))
        assertEquals("od jednej do trzech sekund", ReaderScript.polish("1-3 s", true))
        assertEquals("dwie milisekundy", ReaderScript.polish("2 ms", false))
        assertEquals("dziewięćdziesiąt stopni", ReaderScript.polish("90°", true))
        assertEquals("dwadzieścia dwa stopnie Celsjusza", ReaderScript.polish("22°C", true))
    }

    @Test fun clinicalRatios() {
        assertEquals("pięć przecinek dwa milimola na litr", ReaderScript.polish("5.2 mmol/L", true))
        assertEquals("sto miligramów na decylitr", ReaderScript.polish("100 mg/dl", true))
        assertEquals("dwa mikrogramy na kilogram", ReaderScript.polish("2 µg/kg", true))
        assertEquals("dwadzieścia dwa kilogramy na metr kwadratowy", ReaderScript.polish("22 kg/m²", true))
        assertEquals("https://x.pl/2-5", ReaderScript.polish("https://x.pl/2-5", true))
    }
}
