package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.text.LatexSegmenter
import com.yiqiu.shirohaquiz.ui.text.LocalNoteMarkup
import com.yiqiu.shirohaquiz.ui.text.NoteFace
import com.yiqiu.shirohaquiz.ui.text.noteRuns
import com.yiqiu.shirohaquiz.ui.theme.FlowTokens

/** Long notes share the app's local block parser. Only visible blocks mount math renderers.
 * Never run a note as HTML, follow a link, or request a resource from its Markdown. */
internal fun LazyListScope.noteMarkdown(text: String) {
    noteBlocks(text).forEach { block -> item { NoteBlock(block) } }
}

// Reuse typography, local formulas and safe table rendering in the editor's small preview.
@Composable
internal fun InlineMarkdownPreview(text: String) {
    val blocks = remember(text) { noteBlocks(text) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { NoteBlock(it) }
    }
}

internal fun noteBlocks(text: String): List<MarkdownBlock> = buildList {
    for (block in parseMarkdown(text).blocks) {
        when (block) {
            is MarkdownBlock.Table -> {
                // Bound the work of measuring a pathological table. Preserve all cells as text
                // rather than allocating thousands of composables for a single row.
                if (block.headers.size > 16 || block.rows.any { it.size > 16 }) {
                    (listOf(block.headers) + block.rows).forEach { add(MarkdownBlock.Code(it.joinToString(" | "))) }
                } else if (block.rows.size > 12) {
                    block.rows.chunked(12).forEach { add(block.copy(rows = it)) }
                } else add(block)
            }
            is MarkdownBlock.Code -> {
                if (block.text.length < 4096) add(block)
                else block.text.lines().chunked(32).forEach { add(MarkdownBlock.Code(it.joinToString("\n"))) }
            }
            is MarkdownBlock.Paragraph -> {
                if (block.text.length <= 8192) add(block)
                else {
                    // Prefer paragraph/line boundaries. Never split a Unicode surrogate pair.
                    var start = 0
                    while (start < block.text.length) {
                        var end = minOf(start + 8192, block.text.length)
                        if (end < block.text.length) {
                            val line = block.text.lastIndexOf('\n', end - 1)
                            if (line > start + 4096) end = line + 1
                            if (block.text[end - 1].isHighSurrogate()) end--
                        }
                        add(MarkdownBlock.Paragraph(block.text.substring(start, end)))
                        start = end
                    }
                }
            }
            else -> add(block)
        }
    }
}

@Composable
private fun NoteBlock(block: MarkdownBlock) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val shape = RoundedCornerShape(FlowTokens.NestedControl)
    val prose = typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp)
    when (block) {
        is MarkdownBlock.Heading -> NoteProse(block.text, when (block.level) {
            1 -> typography.headlineSmall
            2 -> typography.titleLarge
            else -> typography.titleMedium
        }.copy(fontWeight = FontWeight.SemiBold))
        is MarkdownBlock.Paragraph -> NoteProse(block.text, prose)
        is MarkdownBlock.ListItem -> NoteProse(block.text, prose)
        is MarkdownBlock.Quote -> Surface(
            Modifier.fillMaxWidth(), shape = shape, color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Box(Modifier.padding(12.dp)) { NoteProse(block.text, prose.copy(fontStyle = FontStyle.Italic)) }
        }
        is MarkdownBlock.Code -> Surface(
            Modifier.fillMaxWidth(), shape = shape, color = colors.surface,
            border = BorderStroke(1.dp, colors.outline)
        ) {
            SelectionContainer {
                Text(block.text, Modifier.padding(12.dp).horizontalScroll(rememberScrollState())
                    .widthIn(max = 2048.dp), fontFamily = FontFamily.Monospace,
                    style = typography.bodyMedium.copy(lineHeight = 22.sp), color = colors.onSurface)
            }
        }
        is MarkdownBlock.Table -> Surface(
            Modifier.fillMaxWidth(), shape = shape, color = colors.surface,
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                val columns = maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 0)
                (listOf(block.headers) + block.rows).forEachIndexed { index, cells ->
                    if (index > 0) HorizontalDivider()
                    Row {
                        repeat(columns) { col ->
                            Box(Modifier.width(148.dp).padding(FlowTokens.Guide)) {
                                NoteProse(cells.getOrNull(col).orEmpty(), if (index == 0)
                                    typography.titleSmall.copy(fontWeight = FontWeight.Bold) else typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
        MarkdownBlock.Divider -> HorizontalDivider(color = colors.outline)
    }
}

@Composable
private fun NoteProse(body: String, style: TextStyle) {
    val colors = MaterialTheme.colorScheme
    if (remember(body) { LatexSegmenter.containsMath(body) }) {
        CompositionLocalProvider(LocalNoteMarkup provides true) {
            // The existing bounded offline engine handles overflow gestures, including inside a cell.
            MathText(body, Modifier.fillMaxWidth(), style = style, color = colors.onSurface)
        }
    } else {
        val annotated = remember(body, colors.surfaceVariant) {
            buildAnnotatedString {
                for ((text, face) in noteRuns(body)) {
                    val span = when (face) {
                        NoteFace.NORMAL -> SpanStyle()
                        NoteFace.STRONG -> SpanStyle(fontWeight = FontWeight.Bold)
                        NoteFace.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                        NoteFace.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, background = colors.surfaceVariant)
                    }
                    withStyle(span) { append(text) }
                }
            }
        }
        Text(annotated, style = style, color = colors.onSurface, modifier = Modifier.fillMaxWidth())
    }
}
