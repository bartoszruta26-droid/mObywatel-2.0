// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import kotlin.math.abs
import kotlin.math.max

data class OcrTableCandidate(
    val rows: List<List<TableCell>>,
    val sourceLines: List<OcrLine>
)

/**
 * Conservative geometry-based table candidate detector.
 *
 * It only promotes OCR lines to a table when at least two rows contain
 * multiple cells whose left edges align across rows. Ambiguous layouts remain
 * ordinary text for manual correction instead of being destructively guessed.
 */
object OcrTableReconstructor {
    fun detect(lines: List<OcrLine>): OcrTableCandidate? {
        val positioned = lines.filter { it.text.isNotBlank() && it.bounds != null }
        if (positioned.size < 4) return null

        val heights = positioned.map { (it.bounds!!.bottom - it.bounds.top).coerceAtLeast(1f) }.sorted()
        val medianHeight = heights[heights.size / 2]
        val rowTolerance = max(2f, medianHeight * 0.65f)
        val columnTolerance = max(4f, medianHeight * 1.8f)

        data class Row(var centerY: Float, val lines: MutableList<OcrLine>)
        val rows = mutableListOf<Row>()
        positioned.sortedBy { (it.bounds!!.top + it.bounds!!.bottom) / 2f }.forEach { line ->
            val bounds = line.bounds!!
            val centerY = (bounds.top + bounds.bottom) / 2f
            val row = rows.minByOrNull { abs(it.centerY - centerY) }
                ?.takeIf { abs(it.centerY - centerY) <= rowTolerance }
            if (row == null) rows += Row(centerY, mutableListOf(line))
            else {
                row.lines += line
                row.centerY = row.lines.map { (it.bounds!!.top + it.bounds!!.bottom) / 2f }.average().toFloat()
            }
        }

        val multiCellRows = rows.filter { it.lines.size >= 2 }
        if (multiCellRows.size < 2) return null
        val anchorRow = multiCellRows.maxByOrNull { it.lines.size } ?: return null
        val anchors = anchorRow.lines.map { it.bounds!!.left }.sorted()
            .fold(mutableListOf<Float>()) { acc, x ->
                if (acc.none { abs(it - x) <= columnTolerance }) acc += x
                acc
            }
        if (anchors.size < 2) return null

        val acceptedRows = multiCellRows.mapNotNull { row ->
            val cells = anchors.associateWith { mutableListOf<String>() }
            row.lines.sortedBy { it.bounds!!.left }.forEach { line ->
                val x = line.bounds!!.left
                val anchor = anchors.minByOrNull { abs(it - x) } ?: return@forEach
                if (abs(anchor - x) <= columnTolerance) cells.getValue(anchor) += line.text.trim()
            }
            val populated = cells.filterValues { it.isNotEmpty() }
            if (populated.size < 2) null else anchors.map { anchor ->
                TableCell(populated[anchor]?.joinToString(" ").orEmpty())
            }
        }
        if (acceptedRows.size < 2) return null

        val acceptedSource = multiCellRows.flatMap { row ->
            row.lines.filter { line ->
                val x = line.bounds!!.left
                anchors.any { abs(it - x) <= columnTolerance }
            }
        }
        return OcrTableCandidate(
            rows = acceptedRows.mapIndexed { index, row ->
                if (index == 0) row.map { it.copy(isHeader = true) } else row
            },
            sourceLines = acceptedSource
        )
    }
}
