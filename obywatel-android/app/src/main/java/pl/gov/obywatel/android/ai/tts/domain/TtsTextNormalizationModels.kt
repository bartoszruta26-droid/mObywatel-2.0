// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

data class TtsTextSourceMapping(
    val outputStartUtf16: Int, val outputEndUtf16: Int,
    val sourceStartUtf16: Int, val sourceEndUtf16: Int,
    /** True only when output and source offsets correspond one-to-one. */
    val preservesOffsets: Boolean = false
) {
    init {
        require(outputStartUtf16 >= 0 && outputEndUtf16 > outputStartUtf16)
        require(sourceStartUtf16 >= 0 && sourceEndUtf16 > sourceStartUtf16)
        require(!preservesOffsets || outputEndUtf16 - outputStartUtf16 == sourceEndUtf16 - sourceStartUtf16)
    }
}

data class TtsTextNormalizationResult(
    val text: String,
    val sourceLengthUtf16: Int,
    val mappings: List<TtsTextSourceMapping>,
    val prosodyPlan: TtsProsodyPlan = TtsProsodyPlan.EMPTY
) {
    init {
        require(sourceLengthUtf16 >= 0)
        require(prosodyPlan.normalizedTextLengthUtf16 == text.length)
        require(prosodyPlan.sourceLengthUtf16 == sourceLengthUtf16)
        require(text.isEmpty() == mappings.isEmpty())
        require(text.isEmpty() == (sourceLengthUtf16 == 0))
        var previousOutputEnd = 0
        var previousSourceEnd = 0
        for (mapping in mappings) {
            require(mapping.outputStartUtf16 == previousOutputEnd)
            require(mapping.outputEndUtf16 <= text.length)
            require(mapping.sourceStartUtf16 == previousSourceEnd)
            require(mapping.sourceEndUtf16 <= sourceLengthUtf16)
            previousOutputEnd = mapping.outputEndUtf16
            previousSourceEnd = mapping.sourceEndUtf16
        }
        require(previousOutputEnd == text.length)
        require(previousSourceEnd == sourceLengthUtf16)
    }

    fun sourceRangeForOutput(startUtf16: Int, endUtf16: Int): IntRange {
        require(startUtf16 >= 0 && endUtf16 > startUtf16 && endUtf16 <= text.length)
        require(isUtf16CodePointBoundary(startUtf16) && isUtf16CodePointBoundary(endUtf16)) {
            "Zakres wyjściowy nie może dzielić pary surogatów UTF-16."
        }
        val touched = mappings.filter {
            it.outputStartUtf16 < endUtf16 && it.outputEndUtf16 > startUtf16
        }
        require(touched.isNotEmpty())
        val sourceRanges = touched.map { mapping ->
            val overlapStart = maxOf(startUtf16, mapping.outputStartUtf16)
            val overlapEnd = minOf(endUtf16, mapping.outputEndUtf16)
            if (mapping.preservesOffsets) {
                (mapping.sourceStartUtf16 + overlapStart - mapping.outputStartUtf16) to
                    (mapping.sourceStartUtf16 + overlapEnd - mapping.outputStartUtf16)
            } else {
                mapping.sourceStartUtf16 to mapping.sourceEndUtf16
            }
        }
        return sourceRanges.minOf { it.first } until sourceRanges.maxOf { it.second }
    }

    private fun isUtf16CodePointBoundary(offset: Int): Boolean {
        if (offset == 0 || offset == text.length) return true
        return !(Character.isHighSurrogate(text[offset - 1]) &&
            Character.isLowSurrogate(text[offset]))
    }
}
