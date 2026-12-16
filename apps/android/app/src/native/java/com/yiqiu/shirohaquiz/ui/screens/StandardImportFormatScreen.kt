package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ui.components.GlassCard

internal data class ParsedMarkdown(
    val blocks: List<MarkdownBlock>,
    val anchors: Map<String, Int>
)

internal sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
    data class ListItem(val text: String) : MarkdownBlock()
    data class Quote(val text: String) : MarkdownBlock()
    data class Code(val text: String) : MarkdownBlock()
    data class Table(
        val headers: List<String>,
        val rows: List<List<String>>
    ) : MarkdownBlock()
    object Divider : MarkdownBlock()
}

private val INLINE_TOKEN = Regex(
    """(!?\[[^]]*]\([^)]+\)|\*\*[^*]+\*\*|__[^_]+__|`[^`]+`)"""
)

private val HTML_ANCHOR = Regex(
    """^<(?:span|a)\s+(?:id|name)=["']([^"']+)["'][^>]*>(?:\s*</(?:span|a)>)?\s*$""",
    RegexOption.IGNORE_CASE
)

private val HEADING = Regex("""^(#{1,6})[ \t]+(.+)$""")
private val NUMBERED_ITEM = Regex("""^\d+[.)]\s+.*""")
private val TABLE_DIVIDER = Regex("""^:?-{3,}:?$""")

internal fun parseMarkdown(source: String): ParsedMarkdown {
    val lines = source.replace("\r\n", "\n").replace('\r', '\n').lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val anchors = linkedMapOf<String, Int>()
    val paragraph = mutableListOf<String>()
    val code = mutableListOf<String>()
    var index = 0
    var inCode = false

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MarkdownBlock.Paragraph(
                paragraph.joinToString("\n") { it.trim() }.trim()
            )
            paragraph.clear()
        }
    }

    fun flushCode() {
        if (code.isNotEmpty()) {
            blocks += MarkdownBlock.Code(code.joinToString("\n").trimEnd())
            code.clear()
        }
    }

    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            flushParagraph()
            if (inCode) {
                flushCode()
                inCode = false
            } else {
                inCode = true
            }
            index += 1
            continue
        }

        if (inCode) {
            code += line
            index += 1
            continue
        }

        val anchorId = HTML_ANCHOR.matchEntire(trimmed)?.groupValues?.getOrNull(1)
        if (!anchorId.isNullOrBlank()) {
            flushParagraph()
            anchors[anchorId] = blocks.size
            index += 1
            continue
        }

        if (isMarkdownTableStart(lines, index)) {
            flushParagraph()
            val headers = splitMarkdownTableRow(lines[index])
            index += 2 // Skip the header separator row.
            val rows = mutableListOf<List<String>>()
            while (index < lines.size) {
                val tableLine = lines[index].trim()
                if ('|' !in tableLine) break
                rows += splitMarkdownTableRow(lines[index])
                index += 1
            }
            blocks += MarkdownBlock.Table(headers = headers, rows = rows)
            continue
        }

        val heading = HEADING.matchEntire(trimmed)
        when {
            trimmed.isBlank() -> flushParagraph()
            trimmed.matches(Regex("^-{3,}$")) -> {
                flushParagraph()
                blocks += MarkdownBlock.Divider
            }
            heading != null -> {
                flushParagraph()
                blocks += MarkdownBlock.Heading(heading.groupValues[1].length, heading.groupValues[2])
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushParagraph()
                blocks += MarkdownBlock.ListItem("• ${trimmed.drop(2)}")
            }
            NUMBERED_ITEM.matches(trimmed) -> {
                flushParagraph()
                blocks += MarkdownBlock.ListItem(trimmed)
            }
            trimmed.startsWith(">") -> {
                flushParagraph()
                blocks += MarkdownBlock.Quote(trimmed.removePrefix(">").trimStart())
            }
            else -> paragraph += line
        }
        index += 1
    }

    flushParagraph()
    flushCode()
    return ParsedMarkdown(blocks = blocks, anchors = anchors)
}

private fun isMarkdownTableStart(lines: List<String>, index: Int): Boolean {
    if (index + 1 >= lines.size) return false
    val header = lines[index].trim()
    val separator = lines[index + 1].trim()
    if ('|' !in header || '|' !in separator) return false
    val separatorCells = splitMarkdownTableRow(separator)
    return separatorCells.isNotEmpty() && separatorCells.all { cell ->
        TABLE_DIVIDER.matches(cell.replace(" ", ""))
    }
}

private fun splitMarkdownTableRow(line: String): List<String> {
    return line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }
}

private fun plainMarkdownText(value: String): String {
    return value
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("!\\[([^]]*)]\\([^)]+\\)"), "$1")
        .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .trim()
}

/** Shared local renderer: no browser, network or link actions in question text. */
@Composable
internal fun QuestionBlocks(text: String, modifier: Modifier, prose: @Composable (String) -> Unit) {
    val blocks = remember(text) { parseMarkdown(text).blocks }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> prose(block.text)
                is MarkdownBlock.Table -> WideMarkdownTable(block, maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 0)) {}
                else -> MarkdownBlockView(block) {}
            }
        }
    }
}

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    onLink: (String) -> Unit
) {
    when (block) {
        is MarkdownBlock.Heading -> Text(
            text = plainMarkdownText(block.text),
            style = when (block.level) {
                1 -> MaterialTheme.typography.headlineSmall
                2 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            },
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        is MarkdownBlock.Paragraph -> MarkdownInlineText(
            source = block.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onLink = onLink
        )
        is MarkdownBlock.ListItem -> MarkdownInlineText(
            source = block.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onLink = onLink
        )
        is MarkdownBlock.Quote -> GlassCard {
            MarkdownInlineText(
                source = block.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                onLink = onLink
            )
        }
        is MarkdownBlock.Code -> GlassCard {
            SelectionContainer {
                Text(
                    text = block.text,
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    softWrap = false,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        is MarkdownBlock.Table -> MarkdownTableView(block, onLink)
        MarkdownBlock.Divider -> Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
        )
    }
}

@Composable
private fun MarkdownInlineText(
    source: String,
    style: TextStyle,
    color: Color,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    val annotated = remember(source, linkColor, codeBackground) {
        buildMarkdownAnnotatedText(
            source = source,
            linkColor = linkColor,
            codeBackground = codeBackground
        )
    }
    ClickableText(
        text = annotated,
        modifier = modifier,
        style = style.copy(color = color),
        onClick = { offset ->
            annotated.getStringAnnotations(
                tag = "markdown-link",
                start = offset,
                end = offset
            ).firstOrNull()?.let { annotation ->
                onLink(annotation.item)
            }
        }
    )
}

private fun buildMarkdownAnnotatedText(
    source: String,
    linkColor: Color,
    codeBackground: Color
): AnnotatedString {
    val normalized = source
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace("&nbsp;", " ")
    return buildAnnotatedString {
        var cursor = 0
        INLINE_TOKEN.findAll(normalized).forEach { match ->
            if (match.range.first > cursor) {
                appendWithoutHtml(normalized.substring(cursor, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("![") -> {
                    val split = token.indexOf("](")
                    append(if (split > 2) token.substring(2, split) else "")
                }
                token.startsWith("[") -> {
                    val split = token.indexOf("](")
                    if (split > 1) {
                        val label = token.substring(1, split)
                        val target = token.substring(split + 2, token.length - 1)
                        pushStringAnnotation("markdown-link", target)
                        pushStyle(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                        append(label)
                        pop()
                        pop()
                    } else {
                        append(token)
                    }
                }
                token.startsWith("**") && token.endsWith("**") -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                    append(token.substring(2, token.length - 2))
                    pop()
                }
                token.startsWith("__") && token.endsWith("__") -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                    append(token.substring(2, token.length - 2))
                    pop()
                }
                token.startsWith("`") && token.endsWith("`") -> {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBackground
                        )
                    )
                    append(token.substring(1, token.length - 1))
                    pop()
                }
                else -> append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < normalized.length) {
            appendWithoutHtml(normalized.substring(cursor))
        }
    }
}

private fun AnnotatedString.Builder.appendWithoutHtml(value: String) {
    append(value.replace(Regex("<[^>]+>"), ""))
}

@Composable
private fun MarkdownTableView(
    table: MarkdownBlock.Table,
    onLink: (String) -> Unit
) {
    val columnCount = maxOf(
        table.headers.size,
        table.rows.maxOfOrNull { it.size } ?: 0
    )
    if (columnCount <= 3) {
        CompactMarkdownTable(table = table, onLink = onLink)
    } else {
        WideMarkdownTable(table = table, columnCount = columnCount, onLink = onLink)
    }
}

@Composable
private fun CompactMarkdownTable(
    table: MarkdownBlock.Table,
    onLink: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        table.rows.forEach { row ->
            GlassCard {
                table.headers.forEachIndexed { index, header ->
                    val cell = row.getOrNull(index).orEmpty()
                    if (cell.isNotBlank()) {
                        Text(
                            text = plainMarkdownText(header),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        MarkdownInlineText(
                            source = cell,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            onLink = onLink
                        )
                        if (index != table.headers.lastIndex) {
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideMarkdownTable(
    table: MarkdownBlock.Table,
    columnCount: Int,
    onLink: (String) -> Unit
) {
    val horizontalState = rememberScrollState()
    GlassCard {
        Column(
            modifier = Modifier.horizontalScroll(horizontalState),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MarkdownTableRow(
                cells = table.headers,
                columnCount = columnCount,
                header = true,
                onLink = onLink
            )
            table.rows.forEach { row ->
                MarkdownTableRow(
                    cells = row,
                    columnCount = columnCount,
                    header = false,
                    onLink = onLink
                )
            }
        }
    }
}

@Composable
private fun MarkdownTableRow(
    cells: List<String>,
    columnCount: Int,
    header: Boolean,
    onLink: (String) -> Unit
) {
    Row {
        repeat(columnCount) { index ->
            val cell = cells.getOrNull(index).orEmpty()
            if (header) {
                Text(
                    text = plainMarkdownText(cell),
                    modifier = Modifier
                        .width(142.dp)
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                MarkdownInlineText(
                    source = cell,
                    modifier = Modifier
                        .width(142.dp)
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    onLink = onLink
                )
            }
        }
    }
}
