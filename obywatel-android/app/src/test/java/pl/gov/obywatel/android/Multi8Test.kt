// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class Multi8Test {
    @Test fun hardwareFallbackAndTempo() {
        val all = listOf("CPU","GPU","DSP","NNAPI","NNAPI_FP16")
        assertEquals(listOf("NNAPI","NNAPI_FP16","GPU","DSP","CPU"),multi8Route("AUTO",null,all))
        assertEquals("DSP",multi8Route("AUTO","DSP",all).first())
        assertEquals("CPU",multi8Route("AUTO","CPU",all).first())
        assertEquals("NNAPI",multi8Route("AUTO","DSP",all-"DSP").first())
        assertEquals(listOf("CPU"),multi8Route("CPU",null,all))
        assertEquals(listOf("GPU","NNAPI","NNAPI_FP16","DSP","CPU"),multi8Route("GPU",null,all))
        assertEquals(listOf(readerMasteringRateFilter(92000),"atempo=0.75","apad=pad_dur=0.1"),
            readerOutputFilters(92000,.75f,100))
        assertEquals(listOf(readerMasteringRateFilter(92000)),readerOutputFilters(92000,1f,0))
    }

    @Test fun longReadingPreservesOrderAndPauseBoundaries() {
        val sentences = List(1800) { "Zdanie $it." }
        for (mode in TtsReadingPlanner.modes.keys) {
            val chunks = TtsReadingPlanner.group(sentences,ReaderStyle(readMode=mode),152)
            assertEquals(sentences.joinToString(" "),chunks.joinToString(" "))
            assertTrue(chunks.all { it.length <= 152 })
        }
    }

    @Test fun planningAndAcousticProfile() {
        val lines = listOf("Dr.", "Kowalski pracuje.", "Wraca.", "Śpi.")
        fun plan(mode:String) = TtsReadingPlanner.group(lines,ReaderStyle(readMode=mode),160)
        assertEquals(3,plan("ONE").size)
        assertEquals("Dr. Kowalski pracuje.",plan("ONE").first())
        assertEquals(lines.joinToString(" "),plan("PARA").single())
        assertEquals(2,TtsReadingPlanner.group(List(6) { "Zdanie." },ReaderStyle(readMode="THREE"),160).size)
        assertEquals(4,TtsReadingPlanner.group(List(4) { "Zdanie." },ReaderStyle(lastRtf=1.4f),160).size)
        val sine = FloatArray(24000) { kotlin.math.sin(it * 2.0 * Math.PI * 125 / 24000).toFloat() }
        val stats = TtsProsody.measure(sine)
        assertEquals(125.0,stats.first(),3.0)
        assertTrue(stats.all { it.isFinite() })
        assertTrue(runCatching { TtsProsody.measure(FloatArray(24000)) }.isFailure)
    }

    @Test fun adaptiveSegmentsAndStudioRate() {
        val long = "słowo ".repeat(120)
        val limit = multi8Limit(long,1f)
        assertTrue(limit > multi8Limit(long,.6f))
        assertTrue(limit > multi8Limit("1234 ".repeat(150),1f))
        assertEquals(long,speechParts(long,limit).joinToString(""))
        assertTrue(speechParts(long,limit).all { it.length <= limit })
        assertEquals("aresample=92000:resampler=soxr:precision=20",readerMasteringRateFilter(92000))
        assertTrue(readerEncoding(AudioExport.WAV).contains("92000"))
        assertTrue(readerEncoding(AudioExport.MP3).contains("48000"))
    }

    @Test fun masteringNeutralAndSpeechPreset() {
        assertTrue(masteringFilters(VoiceMastering()).isEmpty())
        val chain = masteringFilters(VoiceMastering.narration)
        assertEquals(9, chain.size)
        assertTrue(chain.first().startsWith("highpass=f=65"))
        assertTrue(chain.any { it.startsWith("equalizer=f=3200:") })
        assertTrue(chain[chain.lastIndex - 1].startsWith("deesser="))
        assertTrue(chain.last().startsWith("acompressor="))
        assertEquals("aresample=96000:resampler=soxr:precision=28", readerMasteringRateFilter(96000))
        assertTrue(READER_PEAK_LIMIT.contains("limit=0.891"))
        assertTrue(masteringFilters(VoiceMastering(bass = 100f)).single().endsWith("g=9.000"))
    }

    @Test fun directPiperScalesAndBlendStrength() {
        assertArrayEquals(floatArrayOf(.3f, 1f, .3f), multi8Scales(ReaderStyle()), .0001f)
        assertArrayEquals(floatArrayOf(.4f, .5f, 1.1f),
            multi8Scales(ReaderStyle(rate = 2f, piperNoise = .4f, piperRhythm = 1.1f)), .0001f)
        val weights = DoubleArray(8) { if (it == 2) .25 else if (it == 3) .75 else 0.0 }
        assertNull(multi8Strength(2, weights, 0f))
        assertArrayEquals(weights, multi8Strength(2, weights, 1f)!!, .00001)
        val half = multi8Strength(2, weights, .5f)!!
        assertEquals(.625, half[2], .00001)
        assertEquals(.375, half[3], .00001)
        assertTrue(Multi8.validBinding("0"))
        assertTrue(Multi8.validBinding("2|" + weights.joinToString(",")))
        assertFalse(Multi8.validBinding("9"))
        assertFalse(Multi8.validBinding("2|0.1,0.2"))
    }

    @Test fun nativePiperWaveRate() {
        val file = java.io.File.createTempFile("multi8-rate", ".wav")
        try {
            writeVoiceWave(FloatArray(Multi8.RATE) { if (it % 2 == 0) .1f else -.1f }, file, Multi8.RATE)
            val info = ReaderWave.read(file)
            assertEquals(Multi8.RATE, info.rate)
            assertEquals(Multi8.RATE.toLong(), info.frames)
            assertEquals(16, info.bits)
        } finally { file.delete() }
    }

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
