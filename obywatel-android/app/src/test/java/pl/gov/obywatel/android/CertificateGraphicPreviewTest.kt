// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertTrue
import org.junit.Test

class CertificateGraphicPreviewTest {
    @Test
    fun signaturePreviewProducesSafeSvgAndEscapesUserText() {
        val svg = makeTextSignatureSvg("Anna <Kowalska> & Syn", "#183A63", "script").toString(Charsets.UTF_8)

        assertTrue(svg.startsWith("<svg"))
        assertTrue(svg.contains("Anna &lt;Kowalska&gt; &amp; Syn"))
        assertTrue(svg.contains("viewBox=\"0 0 1200 340\""))
    }

    @Test
    fun stampPreviewSupportsEveryConfiguredShapeAndEscapesText() {
        listOf("circle", "oval", "rectangle").forEach { shape ->
            val svg = makeStampSvg(
                organization = "Fundacja <Aria>",
                centerText = "WZÓR & TEST",
                identifier = "PL-01",
                color = "#244B75",
                shape = shape,
                motif = "rosette",
                motifPosition = "center",
                distressed = false,
                fontStyle = "serif"
            ).toString(Charsets.UTF_8)

            assertTrue("SVG must be generated for $shape", svg.startsWith("<svg"))
            assertTrue("Organization text must be escaped", svg.contains("Fundacja &lt;Aria&gt;"))
            assertTrue("Center text must be escaped", svg.contains("WZÓR &amp; TEST"))
        }
    }
}
