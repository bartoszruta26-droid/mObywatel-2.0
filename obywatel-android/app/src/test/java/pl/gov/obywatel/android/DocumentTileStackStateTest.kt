// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTileStackStateTest {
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

    @Test
    fun dragTargetsCannotWrapAcrossRowEdges() {
        assertNull(DocumentTileStackState.targetIndex(2, 0, 1, 3, 9))
        assertNull(DocumentTileStackState.targetIndex(3, 0, -1, 3, 9))
        assertNull(DocumentTileStackState.targetIndex(0, -1, 0, 3, 9))
        assertNull(DocumentTileStackState.targetIndex(4, 1, 1, 3, 8))
        assertNull(DocumentTileStackState.targetIndex(0, Int.MAX_VALUE, 0, 3, 9))
        assertEquals(7, DocumentTileStackState.targetIndex(3, 1, 1, 3, 9))
    }

    @Test
    fun stackExtractionRequiresRealMovementBeyondThreshold() {
        assertTrue(!DocumentTileStackState.shouldExtractMember(0f, 0f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(12f, 12f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(24f, 0f, 25f))
        assertTrue(DocumentTileStackState.shouldExtractMember(24f, 0f, 24f))
        assertTrue(DocumentTileStackState.shouldExtractMember(-18f, -18f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(Float.NaN, 30f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(Float.POSITIVE_INFINITY, 30f, 24f))
        assertTrue(!DocumentTileStackState.shouldExtractMember(30f, 0f, 0f))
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

    @Test
    fun variableHeightGridTargetsActualRowRatherThanDraggedTileHeight() {
        val heights = listOf(100f, 232f, 100f, 100f, 144f)
        // Row 1 begins at 240, not 108. A centre at y=290 hits card 2.
        assertEquals(2, DocumentTileStackState.hitVariableGrid(0, 0f, 240f, 2, 100f, heights, 8f)?.index)
        // The tall stack in the first row is reachable near its lower edge.
        assertEquals(1, DocumentTileStackState.hitVariableGrid(0, 108f, 160f, 2, 100f, heights, 8f)?.index)
        // Space below the short card, a gutter and an empty final slot are not targets.
        assertNull(DocumentTileStackState.hitVariableGrid(0, 0f, 110f, 2, 100f, heights, 8f))
        assertNull(DocumentTileStackState.hitVariableGrid(0, 54f, 0f, 2, 100f, heights, 8f))
        assertNull(DocumentTileStackState.hitVariableGrid(0, 108f, 340f, 2, 100f, heights, 8f))
        assertNull(DocumentTileStackState.hitVariableGrid(0, 0f, Float.NaN, 2, 100f, heights, 8f))
    }

    @Test
    fun variableGridHitReportsTargetCentreAndSupportsStackMemberOrigin() {
        val heights = listOf(188f, 100f, 100f, 100f)
        val hit = DocumentTileStackState.hitVariableGrid(0, 108f, 6f, 2, 100f, heights, 8f,
            sourceCenterX = 50f, sourceCenterY = 44f)!!
        assertEquals(1, hit.index)
        assertEquals(0f, hit.centerFractionX, 0.000001f)
        assertEquals(0f, hit.centerFractionY, 0.000001f)
    }
}
