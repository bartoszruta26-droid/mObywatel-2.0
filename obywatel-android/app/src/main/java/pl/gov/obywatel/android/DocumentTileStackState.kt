// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

/**
 * Czysta logika stosów kafelków dokumentów. Reprezentant stosu pozostaje
 * widoczny; ukrywane są wyłącznie pozostałe elementy stosu.
 */
internal object DocumentTileStackState {
    fun decode(encoded: String, availableIds: Set<String>): Map<String, List<String>> {
        val result = linkedMapOf<String, List<String>>()
        val claimed = mutableSetOf<String>()
        encoded.split('|').filter { it.isNotBlank() }.forEach { entry ->
            val rawIds = entry.split(',').filter { it.isNotBlank() }.distinct()
            val root = rawIds.firstOrNull() ?: return@forEach
            if (root !in availableIds || root in claimed) return@forEach
            val members = listOf(root) + rawIds.drop(1).filter { it in availableIds && it !in claimed }
            if (members.size >= 2) {
                result[root] = members
                claimed += members
            }
        }
        return result
    }

    fun encode(stacks: Map<String, List<String>>): String =
        stacks.entries.mapNotNull { (root, members) ->
            val normalized = (listOf(root) + members.filter { it != root }).distinct()
            normalized.takeIf { it.size >= 2 }?.joinToString(",")
        }.joinToString("|")

    /** Preserve stacks belonging to other dashboard sections when saving this section. */
    fun mergeSection(encoded: String, sectionIds: Set<String>, current: Map<String, List<String>>): String {
        val retained = encoded.split('|').mapNotNull { entry ->
            val remaining = entry.split(',').filter { it.isNotBlank() && it !in sectionIds }.distinct()
            remaining.takeIf { it.size >= 2 }?.joinToString(",")
        }
        return (retained + encode(current).split('|').filter { it.isNotBlank() }).joinToString("|")
    }

    fun childIds(stacks: Map<String, List<String>>): Set<String> =
        stacks.flatMap { (root, members) -> members.filter { it != root } }.toSet()

    /**
     * Zapobiega przypadkowemu wyjęciu karty ze stosu po samym długim naciśnięciu.
     * Przesunięcie musi przekroczyć próg w pikselach wyliczony przez warstwę UI z dp.
     */
    fun shouldExtractMember(deltaX: Float, deltaY: Float, thresholdPx: Float): Boolean =
        deltaX.isFinite() && deltaY.isFinite() && thresholdPx.isFinite() &&
            thresholdPx > 0f &&
            (deltaX.toDouble() * deltaX.toDouble() + deltaY.toDouble() * deltaY.toDouble()) >=
            thresholdPx.toDouble() * thresholdPx.toDouble()

    /**
     * Zwraca indeks wyłącznie wtedy, gdy przeciągnięcie kończy się w komórce
     * istniejącego kafelka. Nie mapuje obszaru poza siatką na ostatni element.
     */
    fun targetIndex(
        startIndex: Int,
        rowDelta: Int,
        columnDelta: Int,
        columns: Int,
        itemCount: Int
    ): Int? {
        if (columns <= 0 || itemCount <= 0 || startIndex !in 0 until itemCount) return null
        val column = (startIndex % columns).toLong() + columnDelta
        if (column !in 0L until columns.toLong()) return null
        val row = (startIndex / columns).toLong() + rowDelta
        if (row < 0L) return null
        val target = row * columns.toLong() + column
        return target.takeIf { it in 0L until itemCount.toLong() }?.toInt()
    }

    data class GridHit(val index: Int, val centerFractionX: Float, val centerFractionY: Float)

    /** Locate the dragged card centre using the real heights of the grid rows. */
    fun hitVariableGrid(
        startIndex: Int,
        deltaX: Float,
        deltaY: Float,
        columns: Int,
        tileWidth: Float,
        tileHeights: List<Float>,
        gap: Float,
        sourceCenterX: Float = tileWidth / 2f,
        sourceCenterY: Float = tileHeights.getOrNull(startIndex)?.div(2f) ?: 0f
    ): GridHit? {
        if (columns <= 0 || startIndex !in tileHeights.indices || !tileWidth.isFinite() || tileWidth <= 0f ||
            !gap.isFinite() || gap < 0f || !deltaX.isFinite() || !deltaY.isFinite() ||
            !sourceCenterX.isFinite() || !sourceCenterY.isFinite() ||
            tileHeights.any { !it.isFinite() || it <= 0f }) return null
        val rowHeights = tileHeights.chunked(columns).map { it.maxOrNull()!! }
        val startRow = startIndex / columns
        val x = (startIndex % columns) * (tileWidth + gap) + sourceCenterX + deltaX
        val y = rowHeights.take(startRow).sum() + startRow * gap + sourceCenterY + deltaY
        if (!x.isFinite() || !y.isFinite() || x < 0f || y < 0f) return null
        val col = (x / (tileWidth + gap)).toInt()
        if (col !in 0 until columns) return null
        val localX = x - col * (tileWidth + gap)
        if (localX >= tileWidth) return null
        var top = 0f
        for ((row, rowHeight) in rowHeights.withIndex()) {
            val bottom = top + rowHeight
            if (y < bottom) {
                val index = row * columns + col
                if (index !in tileHeights.indices) return null
                val localY = y - top
                val height = tileHeights[index]
                if (localY < 0f || localY >= height) return null
                return GridHit(index, localX / tileWidth - 0.5f, localY / height - 0.5f)
            }
            top = bottom + gap
            if (y < top) return null
        }
        return null
    }

    /** Tymczasowa kolejność do animowanego podglądu przeciągania; bez zapisu. */
    fun previewMove(ids: List<String>, movingId: String, targetIndex: Int): List<String> {
        val from = ids.indexOf(movingId)
        if (from < 0 || targetIndex !in ids.indices || from == targetIndex) return ids
        return ids.toMutableList().apply {
            val moving = removeAt(from)
            add(targetIndex.coerceIn(0, size), moving)
        }
    }

    fun merge(
        stacks: Map<String, List<String>>,
        draggedId: String,
        targetId: String
    ): Map<String, List<String>> {
        require(draggedId != targetId)
        val source = stacks[draggedId].orEmpty().ifEmpty { listOf(draggedId) }
        val target = stacks[targetId].orEmpty().ifEmpty { listOf(targetId) }
        val merged = (target + source).distinct()
        val affected = merged.toSet()
        val result = linkedMapOf<String, List<String>>()
        stacks.forEach { (root, members) ->
            if (root !in affected && members.none { it in affected }) result[root] = members
        }
        result[merged.first()] = merged
        return result
    }

    fun removeMember(stacks: Map<String, List<String>>, rootId: String, memberId: String): Map<String, List<String>> {
        val members = stacks[rootId] ?: return stacks
        if (memberId !in members) return stacks
        val remaining = members.filterNot { it == memberId }
        return stacks.toMutableMap().apply {
            remove(rootId)
            if (remaining.size >= 2) put(remaining.first(), remaining)
        }
    }

    fun separate(stacks: Map<String, List<String>>, rootId: String): Map<String, List<String>> =
        stacks.filterKeys { it != rootId }
}
