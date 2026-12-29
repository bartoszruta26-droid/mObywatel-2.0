// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class Multi8Test {
    @Test fun trainOnlyOneSpeakerRow() {
        val vectors = List(8) { i -> FloatArray(8) { if (i == it) 1f else 0f } }
        val goal = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f, 0f, 0f)
        val weights = multi8Fit(vectors, goal)
        assertEquals(1.0, weights.sum(), 0.00001)
        assertEquals(0.5, weights[3], 0.02)
        val rows = FloatArray(64) { if (it / 8 == it % 8) 1f else 0f }
        val mixed = multi8Mix(rows, 0, weights)
        assertEquals(1f, rows[0], 0f)
        assertArrayEquals(rows.copyOfRange(8,64), mixed.copyOfRange(8,64), 0f)
        assertTrue(voiceCosine(mixed.copyOfRange(0,8), goal) > 0.99)
        assertTrue(runCatching { multi8Mix(rows, 8, weights) }.isFailure)
    }

    @Test fun readOnlyNamedOnnxTable() {
        val file = java.io.File.createTempFile("table", ".onnx")
        try {
            val name = "emb_g.weight".toByteArray()
            fun block(tag: Int, bytes: ByteArray): ByteArray {
                val n = bytes.size
                val size = if (n < 128) byteArrayOf(n.toByte()) else byteArrayOf(
                    (128 or (n and 127)).toByte(), (n shr 7).toByte())
                return byteArrayOf(tag.toByte()) + size + bytes
            }
            val raw = java.nio.ByteBuffer.allocate(256).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            repeat(64) { raw.putFloat(it.toFloat()) }
            val tensor = byteArrayOf(8,8,8,8,16,1) + block(66, name) + block(74, raw.array())
            file.writeBytes(block(58, block(42, tensor)))
            val (key, rows) = Multi8Table.read(file)
            assertEquals("emb_g.weight", key)
            assertEquals(63f, rows.last(), 0f)
            file.writeBytes(block(58, block(42, tensor.copyOf(20))))
            assertTrue(runCatching { Multi8Table.read(file) }.isFailure)
        } finally { file.delete() }
    }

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
