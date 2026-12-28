// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.commonmark.node.*
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.parser.Parser

internal fun markdownPrompt(raw: String, limit: Int): String {
    val prefix = "Odpowiedz w Markdown. Stosuj nagłówki, listy i pogrubienia tam, gdzie pomagają. Nie otaczaj całej odpowiedzi blokiem kodu. Zachowaj format wskazany w pytaniu.\n\n"
    return if (raw.length + prefix.length <= limit) prefix + raw else raw
}

internal val replyParser: Parser = Parser.builder()
    .extensions(listOf(TablesExtension.create(), StrikethroughExtension.create())).build()

private fun Node.childrenList() = generateSequence(firstChild) { it.next }.toList()

// No HTML execution, remote images or implicit network requests.
internal fun inlineReply(node: Node): AnnotatedString = buildAnnotatedString {
    fun render(n: Node, depth: Int) {
        if (depth > 64) return
        fun children() { n.childrenList().forEach { render(it, depth + 1) } }
        when (n) {
            is org.commonmark.node.Text -> append(n.literal)
            is SoftLineBreak, is HardLineBreak -> append('\n')
            is Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(n.literal) }
            is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { children() }
            is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { children() }
            is Strikethrough -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { children() }
            is Link -> {
                val url = n.destination
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    withLink(LinkAnnotation.Url(url, TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.Underline)))) { children() }
                } else children()
            }
            is HtmlInline -> append(n.literal)
            is HtmlBlock -> append(n.literal)
            else -> children()
        }
    }
    render(node, 0)
}

@Composable
internal fun AssistantMarkdown(source: String) {
    val doc = remember(source) { replyParser.parse(source) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MarkdownBlocks(doc, 0)
    }
}

@Composable
private fun MarkdownBlocks(parent: Node, depth: Int) {
    if (depth > 24) {
        Text(inlineReply(parent))
        return
    }
    parent.childrenList().forEach { part ->
        when (part) {
            is Heading -> Text(inlineReply(part), fontWeight = FontWeight.Bold, style = when (part.level) {
                1 -> MaterialTheme.typography.headlineSmall
                2 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            })
            is ThematicBreak -> androidx.compose.material3.HorizontalDivider()
            is BlockQuote -> Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(10.dp)) {
                MarkdownBlocks(part, depth + 1)
            }
            is BulletList, is OrderedList -> {
                val start = (part as? OrderedList)?.markerStartNumber ?: 1
                part.childrenList().forEachIndexed { index, item ->
                    Row {
                        Text(if (part is OrderedList) "${start + index}. " else "•  ")
                        Column(Modifier.weight(1f)) { MarkdownBlocks(item, depth + 1) }
                    }
                }
            }
            is FencedCodeBlock, is IndentedCodeBlock -> {
                val code = if (part is FencedCodeBlock) part.literal else (part as IndentedCodeBlock).literal
                Text(code.trimEnd('\n'), fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState()).padding(10.dp))
            }
            is TableBlock -> Column(Modifier.horizontalScroll(rememberScrollState())) {
                part.childrenList().flatMap { it.childrenList() }.forEachIndexed { i, row ->
                    Row(Modifier.background(if (i == 0) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surface)) {
                        row.childrenList().forEach { cell ->
                            Text(inlineReply(cell), Modifier.width(148.dp).padding(6.dp),
                                fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            else -> Text(inlineReply(part), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
