// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import org.commonmark.node.Heading
import org.commonmark.node.FencedCodeBlock
import org.commonmark.ext.gfm.tables.TableBlock

class AssistantMarkdownTest {
    @Test fun formattingAndUnclosedCodeWhileStreaming() {
        val doc = replyParser.parse("## Tytuł\n\n**ważne** i *wyróżnione*\n\n~~~kt\nval a = 1")
        assertTrue(doc.firstChild is Heading)
        assertEquals("ważne i wyróżnione", inlineReply(doc.firstChild.next).text)
        assertEquals(2, inlineReply(doc.firstChild.next).spanStyles.size)
        assertTrue(doc.lastChild is FencedCodeBlock)
        assertTrue(replyParser.parse("| A | B |\n|---|---|\n|1|2|").firstChild is TableBlock)
    }

    @Test fun promptNeverCutsUserText() {
        assertEquals("Łódź", markdownPrompt("Łódź", 4))
        assertTrue(markdownPrompt("Łódź", 1024).endsWith("Łódź"))
    }
}
