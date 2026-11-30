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
}
