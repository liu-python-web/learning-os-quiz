package com.yiqiu.shirohaquiz.ui.text

import androidx.compose.runtime.staticCompositionLocalOf

// Opt in only inside a note. Never interpret Markdown punctuation in ordinary questions.
internal val LocalNoteMarkup = staticCompositionLocalOf { false }

internal enum class NoteFace { NORMAL, STRONG, ITALIC, CODE }
internal data class NoteRun(val text: String, val face: NoteFace = NoteFace.NORMAL)

// This is deliberately not an HTML or URL parser: unknown syntax remains literal.
// Delimiters cannot span a line, and underscores inside identifiers are not emphasis.
private val noteInlinePattern = Regex(
    """`[^`\n]+`|\*\*[^*\n]+\*\*|(?<![\p{L}\p{N}_])__[^_\n]+__(?![\p{L}\p{N}_])|(?<!\*)\*[^*\n]+\*(?!\*)|(?<![\p{L}\p{N}_])_[^_\n]+_(?![\p{L}\p{N}_])"""
)

internal fun noteRuns(text: String): List<NoteRun> = buildList {
    var cursor = 0
    for (match in noteInlinePattern.findAll(text)) {
        if (match.range.first > cursor) add(NoteRun(text.substring(cursor, match.range.first)))
        val token = match.value
        val face = when {
            token.startsWith('`') -> NoteFace.CODE
            token.startsWith("**") || token.startsWith("__") -> NoteFace.STRONG
            else -> NoteFace.ITALIC
        }
        val skip = if (face == NoteFace.STRONG) 2 else 1
        add(NoteRun(token.substring(skip, token.length - skip), face))
        cursor = match.range.last + 1
    }
    if (cursor < text.length || isEmpty()) add(NoteRun(text.substring(cursor)))
}
