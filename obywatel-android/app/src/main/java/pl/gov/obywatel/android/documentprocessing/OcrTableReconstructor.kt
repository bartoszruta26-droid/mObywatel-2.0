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
 * A table needs at least two independently detected multi-cell rows with
 * stable column anchors. Short single-cell rows between those rows are kept
 * when they fit a single column; wide paragraph-like lines are not absorbed.
 * Header semantics are deliberately not guessed from reading order.
 */
object OcrTableReconstructor {
    fun detect(lines: List<OcrLine>): OcrTableCandidate? {
        val positioned = lines.filter { it.text.isNotBlank() && it.bounds != null }
        if (positioned.size < 4) return null

        val heights = positioned.map { (it.bounds!!.bottom - it.bounds.top).coerceAtLeast(1f) }.sorted()
        val medianHeight = heights[heights.size / 2]
        val rowTolerance = max(2f, medianHeight * 0.65f)
        val columnTolerance = max(4f, medianHeight * 1.8f)

        data class Row(val centerY: Float, val lines: MutableList<OcrLine>)
        val rows = mutableListOf<Row>()
        positioned.sortedBy { (it.bounds!!.top + it.bounds!!.bottom) / 2f }.forEach { line ->
            val bounds = line.bounds!!
            val centerY = (bounds.top + bounds.bottom) / 2f
            val row = rows.minByOrNull { abs(it.centerY - centerY) }
                ?.takeIf { abs(it.centerY - centerY) <= rowTolerance }
            if (row == null) rows += Row(centerY, mutableListOf(line))
            else row.lines += line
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

        val firstTableY = multiCellRows.minOf { it.centerY } - rowTolerance
        val lastTableY = multiCellRows.maxOf { it.centerY } + rowTolerance
        val accepted = rows.mapNotNull { row ->
            if (row.centerY !in firstTableY..lastTableY) return@mapNotNull null

            val cells = anchors.associateWith { mutableListOf<String>() }
            val assigned = mutableListOf<Pair<OcrLine, Float>>()
            row.lines.sortedBy { it.bounds!!.left }.forEach { line ->
                val bounds = line.bounds!!
                val anchor = anchors.minByOrNull { abs(it - bounds.left) } ?: return@forEach
                if (abs(anchor - bounds.left) <= columnTolerance) {
                    cells.getValue(anchor) += line.text.trim()
                    assigned += line to anchor
                }
            }
            val populated = cells.filterValues { it.isNotEmpty() }
            if (populated.size >= 2) {
                row to anchors.map { anchor ->
                    TableCell(populated[anchor]?.joinToString(" ").orEmpty())
                }
            } else if (populated.size == 1 && assigned.size == 1 &&
                isCompactSingleCell(assigned.single().first, assigned.single().second, anchors, medianHeight, columnTolerance)
            ) {
                // Preserve a genuine short one-cell row; blank cells retain the
                // table's rectangular structure in the editable DOCX model.
                row to anchors.map { anchor ->
                    TableCell(populated[anchor]?.joinToString(" ").orEmpty())
                }
            } else null
        }

        if (accepted.count { it.first.lines.size >= 2 } < 2) return null
        val acceptedSource = accepted.flatMap { (row, _) -> row.lines }
        return OcrTableCandidate(
            rows = accepted.map { it.second },
            sourceLines = acceptedSource
        )
    }

    private fun isCompactSingleCell(
        line: OcrLine,
        anchor: Float,
        anchors: List<Float>,
        medianHeight: Float,
        tolerance: Float
    ): Boolean {
        val bounds = line.bounds ?: return false
        val nextAnchor = anchors.firstOrNull { it > anchor + tolerance }
        val availableWidth = nextAnchor?.let { it - anchor - tolerance }
            ?: medianHeight * 10f
        val lineWidth = (bounds.right - bounds.left).coerceAtLeast(0f)
        return lineWidth <= availableWidth.coerceAtLeast(medianHeight * 2f)
    }
}
