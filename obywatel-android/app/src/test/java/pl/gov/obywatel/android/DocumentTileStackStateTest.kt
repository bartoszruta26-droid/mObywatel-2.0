// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTileStackStateTest {
    @Test
    fun staggeredCardsShareSizeAndFitWithinColumn() {
        val geometry = requireNotNull(DocumentTileStackState.staggeredGeometry(200f, 248f, 44f, 8f, 4))
        assertEquals(176f, geometry.cardWidth, 0.001f)
        assertEquals(116f, geometry.cardHeight, 0.001f)
        assertEquals(8f, geometry.left(1), 0.001f)
        assertEquals(24f, geometry.left(3), 0.001f)
        assertEquals(132f, geometry.top(3), 0.001f)
        assertEquals(200f, geometry.left(3) + geometry.cardWidth, 0.001f)
        assertEquals(248f, geometry.top(3) + geometry.cardHeight, 0.001f)
    }

    @Test
    fun staggeredHitUsesTopmostCardAndAllowsExposedLeftEdge() {
        val geometry = requireNotNull(DocumentTileStackState.staggeredGeometry(200f, 248f, 44f, 8f, 4))
        assertEquals(0, geometry.memberAt(1f, 60f))
        assertEquals(1, geometry.memberAt(9f, 90f))
        assertEquals(2, geometry.memberAt(17f, 135f))
        assertEquals(3, geometry.memberAt(50f, 140f))
        assertEquals(1, geometry.memberAt(100f, 50f))
        assertEquals(0, geometry.memberAt(50f, 20f))
        assertNull(geometry.memberAt(199f, 0f))
        assertNull(geometry.memberAt(0f, 200f))
        assertNull(geometry.memberAt(200f, 140f))
        assertNull(geometry.memberAt(Float.NaN, 0f))
    }

    @Test
    fun longStacksAdaptToSmallLargeAndListWidths() {
        listOf(96f, 180f, 340f).forEach { width ->
            val count = 40
            val height = 116f + 44f * (count - 1)
            val geometry = requireNotNull(DocumentTileStackState.staggeredGeometry(width, height, 44f, 10f, count))
            assertTrue(geometry.cardWidth >= width * 0.78f - 0.5f)
            assertEquals(width, geometry.left(count - 1) + geometry.cardWidth, 0.001f)
            assertEquals(height, geometry.top(count - 1) + geometry.cardHeight, 0.001f)
            assertEquals(count - 1, geometry.memberAt(width - 1f, height - 1f))
        }
        assertNull(DocumentTileStackState.staggeredGeometry(0f, 200f, 44f, 8f, 4))
        assertNull(DocumentTileStackState.staggeredGeometry(200f, 100f, 44f, 8f, 4))
        assertNull(DocumentTileStackState.staggeredGeometry(200f, 248f, 44f, Float.NaN, 4))
    }

    @Test
    fun exposedStripIdentifiesDeepestMiddleAndForemostMember() {
        assertEquals(0, DocumentTileStackState.memberIndexAt(0f, 248f, 44f, 4))
        assertEquals(0, DocumentTileStackState.memberIndexAt(43.99f, 248f, 44f, 4))
        assertEquals(1, DocumentTileStackState.memberIndexAt(44f, 248f, 44f, 4))
        assertEquals(2, DocumentTileStackState.memberIndexAt(90f, 248f, 44f, 4))
        assertEquals(3, DocumentTileStackState.memberIndexAt(247f, 248f, 44f, 4))
        assertNull(DocumentTileStackState.memberIndexAt(248f, 248f, 44f, 4))
        assertNull(DocumentTileStackState.memberIndexAt(-1f, 248f, 44f, 4))
        assertNull(DocumentTileStackState.memberIndexAt(Float.NaN, 248f, 44f, 4))
        assertNull(DocumentTileStackState.memberIndexAt(0f, 44f, 44f, 4))
    }

    @Test
    fun splitAtMiddlePreservesTwoOrderedStacksAndUnrelatedStack() {
        val original = mapOf("a" to listOf("a", "b", "c", "d"), "x" to listOf("x", "y"))
        val result = DocumentTileStackState.splitAt(original, "a", 2)
        assertEquals(mapOf("a" to listOf("a", "b"), "c" to listOf("c", "d"), "x" to listOf("x", "y")), result)
        assertEquals(setOf("b", "d", "y"), DocumentTileStackState.childIds(result))
        assertEquals(result, DocumentTileStackState.decode(DocumentTileStackState.encode(result), setOf("a", "b", "c", "d", "x", "y")))
        assertEquals(original, DocumentTileStackState.splitAt(original, "a", 0))
        assertEquals(original, DocumentTileStackState.splitAt(original, "a", 4))
    }

    @Test
    fun splitAtForemostOrSecondMemberRetainsSingletonsAsStandaloneTiles() {
        val original = mapOf("a" to listOf("a", "b", "c"))
        assertEquals(mapOf("a" to listOf("a", "b")), DocumentTileStackState.splitAt(original, "a", 2))
        assertEquals(mapOf("b" to listOf("b", "c")), DocumentTileStackState.splitAt(original, "a", 1))
        assertTrue(DocumentTileStackState.splitAt(mapOf("a" to listOf("a", "b")), "a", 1).isEmpty())
    }

    @Test
    fun newForegroundRootIsPlacedWithoutRecombiningStacksOrLosingTiles() {
        val visible = listOf("a", "x", "z")
        assertEquals(listOf("a", "b", "x", "z"), DocumentTileStackState.orderAfterSplit(visible, "a", "b", null, true))
        assertEquals(listOf("a", "x", "b", "z"), DocumentTileStackState.orderAfterSplit(visible, "a", "b", "x", true))
        assertEquals(listOf("a", "b", "x", "z"), DocumentTileStackState.orderAfterSplit(visible, "a", "b", "x", false))
        assertEquals(listOf("a", "b", "x", "z"), DocumentTileStackState.orderAfterSplit(visible, "a", "b", "missing", false))
        assertEquals(visible, DocumentTileStackState.orderAfterSplit(visible, "a", "x", null, true))
    }

    @Test
    fun stackRepresentativeRemainsVisibleAndOnlyChildrenAreHidden() {
        val stacks = mapOf("passport" to listOf("passport", "identity", "training"))
        assertEquals(setOf("identity", "training"), DocumentTileStackState.childIds(stacks))
        assertEquals("passport,identity,training", DocumentTileStackState.encode(stacks))
    }

    @Test
    fun persistedStacksDiscardUnknownActionTilesAndDuplicateMembers() {
        val available = setOf("passport", "identity", "training")
        val decoded = DocumentTileStackState.decode(
            "passport,identity,add_document,identity|training,passport",
            available
        )
        assertEquals(mapOf("passport" to listOf("passport", "identity")), decoded)
        assertTrue("add_document" !in DocumentTileStackState.childIds(decoded))
    }

    @Test
    fun draggingBelowGridDoesNotResolveToLastDocumentOrActionTile() {
        assertNull(DocumentTileStackState.targetIndex(
            startIndex = 4, rowDelta = 1, columnDelta = 0, columns = 2, itemCount = 5
        ))
    }

    @Test
    fun validDropResolvesOnlyAnExistingDocumentCell() {
        assertEquals(3, DocumentTileStackState.targetIndex(
            startIndex = 2, rowDelta = 0, columnDelta = 1, columns = 2, itemCount = 5
        ))
        assertNull(DocumentTileStackState.targetIndex(
            startIndex = 2, rowDelta = 2, columnDelta = 0, columns = 2, itemCount = 5
        ))
    }

    @Test
    fun previewMoveCalculatesTemporaryReorderWithoutMutatingSource() {
        val original = listOf("identity", "passport", "training", "medical")
        assertEquals(listOf("identity", "training", "passport", "medical"),
            DocumentTileStackState.previewMove(original, "passport", 2))
        assertEquals(listOf("passport", "identity", "training", "medical"),
            DocumentTileStackState.previewMove(original, "identity", 1))
        assertEquals(original, DocumentTileStackState.previewMove(original, "missing", 2))
        assertEquals(listOf("identity", "passport", "training", "medical"), original)
    }

    @Test
    fun mergedStackCanBeSeparatedWithoutLosingMembers() {
        val original = mapOf("passport" to listOf("passport", "identity"))
        val merged = DocumentTileStackState.merge(original, "passport", "training")
        assertEquals(listOf("training", "passport", "identity"), merged["training"])
        val separated = DocumentTileStackState.separate(merged, "training")
        assertTrue(separated.isEmpty())
        assertTrue(DocumentTileStackState.childIds(separated).isEmpty())
    }

    @org.junit.Test
    fun extractingRootPromotesNextMemberAndPreservesOtherStacks() {
        val stacks = mapOf("a" to listOf("a", "b", "c"), "x" to listOf("x", "y"))
        val result = DocumentTileStackState.removeMember(stacks, "a", "a")
        org.junit.Assert.assertEquals(mapOf("b" to listOf("b", "c"), "x" to listOf("x", "y")), result)
        org.junit.Assert.assertEquals(result, DocumentTileStackState.decode(DocumentTileStackState.encode(result), setOf("a", "b", "c", "x", "y")))
    }

    @org.junit.Test
    fun extractingFromTwoMemberStackRestoresBothStandaloneCards() {
        val result = DocumentTileStackState.removeMember(mapOf("a" to listOf("a", "b")), "a", "b")
        org.junit.Assert.assertTrue(result.isEmpty())
        org.junit.Assert.assertTrue(DocumentTileStackState.childIds(result).isEmpty())
    }

    @org.junit.Test
    fun extractingUnknownMemberLeavesStackUnchanged() {
        val stacks = mapOf("a" to listOf("a", "b", "c"))
        org.junit.Assert.assertEquals(stacks, DocumentTileStackState.removeMember(stacks, "a", "z"))
    }

    @Test
    fun savingOneSectionPreservesUnrelatedStacks() {
        val result = DocumentTileStackState.mergeSection("a,b|x,y", setOf("a", "b", "c"), mapOf("a" to listOf("a", "c")))
        assertEquals(mapOf("x" to listOf("x", "y"), "a" to listOf("a", "c")),
            DocumentTileStackState.decode(result, setOf("a", "b", "c", "x", "y")))
    }

    @Test
    fun separatingSectionStackDoesNotEraseOtherSections() {
        assertEquals("x,y", DocumentTileStackState.mergeSection("a,b|x,y", setOf("a", "b"), emptyMap()))
    }

    @Test
    fun dragCannotCrossRowBoundaryOrWrapOnIntegerOverflow() {
        assertNull(DocumentTileStackState.targetIndex(2, 0, 1, 3, 9))
        assertNull(DocumentTileStackState.targetIndex(3, 0, -1, 3, 9))
        assertNull(DocumentTileStackState.targetIndex(0, Int.MIN_VALUE, 0, 2, 9))
        assertEquals(7, DocumentTileStackState.targetIndex(3, 1, 1, 3, 9))
        assertNull(DocumentTileStackState.targetIndex(4, 1, 1, 3, 8))
    }

    @Test
    fun sectionSavePreservesRemainingForeignStackMembers() {
        assertEquals("c,d|x,y", DocumentTileStackState.mergeSection(
            "a,b,c,d|x,y", setOf("a", "b"), emptyMap()
        ))
    }

    @Test
    fun sectionSaveCannotReassignForeignRootOrMember() {
        assertEquals("x,y", DocumentTileStackState.mergeSection(
            "x,y", setOf("a", "b"), mapOf("x" to listOf("x", "a"))
        ))
        assertEquals("x,y|a,b", DocumentTileStackState.mergeSection(
            "x,y", setOf("a", "b"), mapOf("a" to listOf("a", "b", "x"))
        ))
    }

    @Test
    fun staleHiddenChildOrSelfDropLeavesStacksIntact() {
        val original = mapOf("a" to listOf("a", "b", "c"), "x" to listOf("x", "y"))
        assertEquals(original, DocumentTileStackState.merge(original, "b", "x"))
        assertEquals(original, DocumentTileStackState.merge(original, "x", "b"))
        assertEquals(original, DocumentTileStackState.merge(original, "a", "a"))
        assertEquals(mapOf("x" to listOf("x", "y", "a", "b", "c")),
            DocumentTileStackState.merge(original, "a", "x"))
    }

    @Test
    fun variableGridUsesActualRowHeightAndRejectsEmptySpace() {
        val heights = listOf(100f, 232f, 100f, 100f, 144f)
        fun hit(dx: Float, dy: Float) = DocumentTileStackState.hitVariableGrid(
            0, dx, dy, 2, 100f, heights, 8f
        )
        assertEquals(2, hit(0f, 240f)?.index)
        assertEquals(1, hit(108f, 160f)?.index)
        assertNull(hit(0f, 110f))
        assertNull(hit(54f, 0f))
        assertNull(hit(0f, 186f))
        assertNull(hit(108f, 340f))
        assertNull(hit(0f, Float.NaN))
    }

    @Test
    fun variableGridCenterAndBoundaryAreUnambiguous() {
        val heights = listOf(188f, 100f, 100f, 100f)
        val hit = requireNotNull(DocumentTileStackState.hitVariableGrid(
            0, 108f, 6f, 2, 100f, heights, 8f, 50f, 44f
        ))
        assertEquals(1, hit.index)
        assertEquals(0f, hit.centerFractionX, 0.000001f)
        assertEquals(0f, hit.centerFractionY, 0.000001f)
        assertNull(DocumentTileStackState.hitVariableGrid(0, 0f, 0f, 2, 100f, heights, 8f, 100f, 44f))
        assertNull(DocumentTileStackState.hitVariableGrid(0, 0f, 0f, 2, 100f, heights, 8f, 50f, -1f))
    }

    @Test
    fun variableGridLargeFiniteCoordinatesDoNotOverflowOrWrap() {
        val width = Float.MAX_VALUE
        val heights = listOf(width, width)
        val hit = requireNotNull(DocumentTileStackState.hitVariableGrid(
            1, 0f, 0f, 2, width, heights, width
        ))
        assertEquals(1, hit.index)
        assertEquals(0f, hit.centerFractionX, 0.000001f)
        assertEquals(0f, hit.centerFractionY, 0.000001f)
        assertNull(DocumentTileStackState.hitVariableGrid(0, 0f, 0f, 0, width, heights, 0f))
        assertNull(DocumentTileStackState.hitVariableGrid(0, 0f, 0f, 2, 100f, listOf(100f, Float.NaN), 0f))
    }

    @Test
    fun extractionRequiresFiniteMovementAtOrBeyondThreshold() {
        assertTrue(!DocumentTileStackState.shouldExtractMember(0f, 0f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(12f, 12f, 24f))
        assertTrue(DocumentTileStackState.shouldExtractMember(24f, 0f, 24f))
        assertTrue(DocumentTileStackState.shouldExtractMember(-18f, -18f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(Float.NaN, 30f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(30f, 0f, 0f))
        assertTrue(DocumentTileStackState.shouldExtractMember(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE))
    }

    @Test
    fun longPressExtractionKeepsRemainingCardsTogetherAndRestoresDraggedTile() {
        val original = mapOf(
            "identity" to listOf("identity", "passport", "medical", "training"),
            "other" to listOf("other", "family")
        )
        val extracted = DocumentTileStackState.removeMember(original, "identity", "medical")
        assertEquals(listOf("identity", "passport", "training"), extracted["identity"])
        assertEquals(listOf("other", "family"), extracted["other"])
        assertTrue("medical" !in DocumentTileStackState.childIds(extracted))
        assertEquals(extracted, DocumentTileStackState.decode(
            DocumentTileStackState.encode(extracted),
            setOf("identity", "passport", "medical", "training", "other", "family")
        ))
    }

    @Test
    fun mergingTwoExistingStacksPreservesBothOrdersAndUnrelatedStack() {
        val original = linkedMapOf(
            "a" to listOf("a", "b", "c"),
            "d" to listOf("d", "e"),
            "x" to listOf("x", "y")
        )
        val merged = DocumentTileStackState.merge(original, "a", "d")
        assertEquals(listOf("d", "e", "a", "b", "c"), merged["d"])
        assertEquals(listOf("x", "y"), merged["x"])
        assertEquals(setOf("e", "a", "b", "c", "y"), DocumentTileStackState.childIds(merged))
        assertEquals(merged, DocumentTileStackState.decode(
            DocumentTileStackState.encode(merged), setOf("a", "b", "c", "d", "e", "x", "y")
        ))
    }

    @Test
    fun malformedPersistedStacksDoNotHideAValidRepresentativeTwice() {
        val decoded = DocumentTileStackState.decode(
            "||a,b,b,missing|b,c|missing,d|d,e|f|", setOf("a", "b", "c", "d", "e", "f")
        )
        assertEquals(mapOf("a" to listOf("a", "b"), "d" to listOf("d", "e")), decoded)
        assertEquals(setOf("b", "e"), DocumentTileStackState.childIds(decoded))
    }

    @Test
    fun singleColumnLayoutCannotWrapHorizontalDrag() {
        assertNull(DocumentTileStackState.targetIndex(1, 0, 1, 1, 4))
        assertNull(DocumentTileStackState.targetIndex(1, 0, -1, 1, 4))
        assertEquals(2, DocumentTileStackState.targetIndex(1, 1, 0, 1, 4))
        assertNull(DocumentTileStackState.targetIndex(3, 1, 0, 1, 4))
    }

    @Test
    fun invalidPreviewDropLeavesCurrentOrderUnchanged() {
        val documents = listOf("a", "b", "c")
        assertEquals(documents, DocumentTileStackState.previewMove(documents, "b", -1))
        assertEquals(documents, DocumentTileStackState.previewMove(documents, "b", 3))
        assertEquals(documents, DocumentTileStackState.previewMove(documents, "b", 1))
        assertEquals(documents, DocumentTileStackState.previewMove(documents, "missing", 0))
    }

    @Test
    fun savingSectionPreservesRemainingStackMembersOutsideIt() {
        assertEquals("c,d|x,y", DocumentTileStackState.mergeSection(
            "a,b,c,d|x,y", setOf("a", "b"), emptyMap()
        ))
        assertEquals("c,d|x,y|a,b", DocumentTileStackState.mergeSection(
            "a,b,c,d|x,y", setOf("a", "b"), mapOf("a" to listOf("a", "b"))
        ))
        assertEquals("x,y", DocumentTileStackState.mergeSection(
            "a,b,c|x,y", setOf("a", "b"), emptyMap()
        ))
    }
}
