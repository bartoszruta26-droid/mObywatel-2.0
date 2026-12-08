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
        val scoped = decode(encode(current), sectionIds)
        return (retained + encode(scoped).split('|').filter { it.isNotBlank() }).joinToString("|")
    }

    fun childIds(stacks: Map<String, List<String>>): Set<String> =
        stacks.flatMap { (root, members) -> members.filter { it != root } }.toSet()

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

    /** A long press alone must not count as extraction from a stack. */
    fun shouldExtractMember(deltaX: Float, deltaY: Float, thresholdPx: Float): Boolean =
        deltaX.isFinite() && deltaY.isFinite() && thresholdPx.isFinite() &&
            thresholdPx > 0f &&
            deltaX.toDouble() * deltaX.toDouble() + deltaY.toDouble() * deltaY.toDouble() >=
            thresholdPx.toDouble() * thresholdPx.toDouble()

    data class GridHit(val index: Int, val centerFractionX: Float, val centerFractionY: Float)

    /** Pure hit testing for generic variable-height tiles; no layout or persistent state is changed. */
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
            sourceCenterX < 0f || sourceCenterX >= tileWidth ||
            sourceCenterY < 0f || sourceCenterY >= tileHeights[startIndex] ||
            tileHeights.any { !it.isFinite() || it <= 0f }) return null

        val stride = tileWidth.toDouble() + gap.toDouble()
        val x = (startIndex % columns) * stride + sourceCenterX.toDouble() + deltaX.toDouble()
        if (x < 0.0) return null
        val column = x / stride
        if (column >= columns.toDouble()) return null
        val col = column.toInt()
        val localX = x - col * stride
        if (localX < 0.0 || localX >= tileWidth.toDouble()) return null

        // Compute row geometry in Double to prevent finite Float inputs from overflowing.
        // No per-row list allocations are required.
        fun rowEnd(start: Int): Int =
            minOf(start.toLong() + columns.toLong(), tileHeights.size.toLong()).toInt()
        fun rowHeight(start: Int, end: Int): Double {
            var height = 0.0
            for (i in start until end) height = maxOf(height, tileHeights[i].toDouble())
            return height
        }

        val sourceRowStart = startIndex - startIndex % columns
        var sourceTop = 0.0
        var rowStart = 0
        while (rowStart < sourceRowStart) {
            val end = rowEnd(rowStart)
            sourceTop += rowHeight(rowStart, end) + gap.toDouble()
            rowStart = end
        }
        val y = sourceTop + sourceCenterY.toDouble() + deltaY.toDouble()
        if (y < 0.0) return null

        var top = 0.0
        rowStart = 0
        while (rowStart < tileHeights.size) {
            val end = rowEnd(rowStart)
            val bottom = top + rowHeight(rowStart, end)
            if (y < bottom) {
                val index = rowStart.toLong() + col.toLong()
                if (index >= end.toLong()) return null
                val height = tileHeights[index.toInt()].toDouble()
                val localY = y - top
                if (localY < 0.0 || localY >= height) return null
                return GridHit(index.toInt(), (localX / tileWidth.toDouble() - 0.5).toFloat(),
                    (localY / height - 0.5).toFloat())
            }
            top = bottom + gap.toDouble()
            if (y < top) return null
            rowStart = end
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
        val hidden = childIds(stacks)
        if (draggedId == targetId || draggedId in hidden || targetId in hidden) return stacks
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

    /**
     * The exposed strips are ordered from deepest (index 0) to foremost.
     * The foremost member occupies the remaining, full-height part of the tile.
     */
    fun memberIndexAt(y: Float, tileHeight: Float, stripHeight: Float, memberCount: Int): Int? {
        if (memberCount <= 0 || !y.isFinite() || !tileHeight.isFinite() || !stripHeight.isFinite() ||
            stripHeight <= 0f || tileHeight <= 0f || y < 0f || y >= tileHeight ||
            stripHeight.toDouble() * (memberCount - 1) >= tileHeight.toDouble()) return null
        return (y.toDouble() / stripHeight.toDouble()).toInt().coerceAtMost(memberCount - 1)
    }

    /**
     * All cards share a width and height; the entire staggered stack fits its grid cell.
     * Reserve at most 22% of the cell width for the horizontal fan, even for long stacks.
     * Coordinates are pixels, and offsets are rounded consistently with the Compose layout.
     */
    data class StaggeredGeometry(
        val cardWidth: Float, val cardHeight: Float, val stepX: Float, val stepY: Float,
        val memberCount: Int
    ) {
        fun left(index: Int): Float = kotlin.math.round(stepX * index)
        fun top(index: Int): Float = kotlin.math.round(stepY * index)

        /** The foremost overlapping card wins; the empty corners do not select a card. */
        fun memberAt(x: Float, y: Float): Int? {
            if (!x.isFinite() || !y.isFinite() || x < 0f || y < 0f) return null
            for (index in memberCount - 1 downTo 0) {
                val dx = x - left(index)
                val dy = y - top(index)
                if (dx >= 0f && dx < cardWidth && dy >= 0f && dy < cardHeight) return index
            }
            return null
        }
    }

    fun staggeredGeometry(width: Float, height: Float, stripHeight: Float,
                         preferredStepX: Float, memberCount: Int): StaggeredGeometry? {
        if (memberCount <= 0 || !width.isFinite() || !height.isFinite() ||
            !stripHeight.isFinite() || !preferredStepX.isFinite() ||
            width < 1f || height < 1f || stripHeight <= 0f || preferredStepX < 0f) return null
        val layers = memberCount - 1
        val stepX = if (layers == 0) 0f else minOf(preferredStepX, width * 0.22f / layers)
        val totalX = kotlin.math.round(stepX * layers)
        val totalY = kotlin.math.round(stripHeight * layers)
        if (!totalX.isFinite() || !totalY.isFinite() || totalY >= height || totalX >= width) return null
        return StaggeredGeometry(width - totalX, height - totalY, stepX, stripHeight, memberCount)
    }

    /** Split BEFORE the selected member. Index zero moves the complete stack instead. */
    fun splitAt(stacks: Map<String, List<String>>, rootId: String, memberIndex: Int): Map<String, List<String>> {
        val members = stacks[rootId] ?: return stacks
        if (memberIndex !in 1 until members.size) return stacks
        val deeper = members.take(memberIndex)
        val foreground = members.drop(memberIndex)
        return stacks.toMutableMap().apply {
            remove(rootId)
            listOf(deeper, foreground).forEach { group ->
                if (group.size >= 2) put(group.first(), group)
            }
        }
    }

    /** The new foreground root becomes visible next to the retained stack or its drop target. */
    fun orderAfterSplit(visibleIds: List<String>, rootId: String, newRootId: String,
                        targetId: String?, afterTarget: Boolean): List<String> {
        if (rootId !in visibleIds || newRootId in visibleIds || rootId == newRootId) return visibleIds
        val anchor = targetId?.takeIf { it in visibleIds && it != rootId } ?: rootId
        val index = visibleIds.indexOf(anchor) + if (anchor == rootId || afterTarget) 1 else 0
        return visibleIds.toMutableList().apply { add(index, newRootId) }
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
