package com.yiqiu.shirohaquiz.ui.screens

import com.yiqiu.shirohaquiz.ui.text.LatexSegment
import com.yiqiu.shirohaquiz.ui.text.LatexSegmenter
import com.yiqiu.shirohaquiz.ui.text.NoteFace
import com.yiqiu.shirohaquiz.ui.text.noteRuns
import org.junit.Assert.*
import org.junit.Test

class NoteMarkdownTest {
    @Test fun copiedAnswerMapsBlocksAndKeepsIndentationAndMath() {
        val source = """
            # 计算方法

            **代入** 与 *化简*：\(x_i = 2\)
            \[
            \frac{a}{b}
            \]

            > 检查单位
            - 代入
            1. 验算
            ---

            | 数值 | 公式 |
            | --- | --- |
            | 3 | \(x+1\) |

            ```python
            def f(x):
                return x + 1
            ```
        """.trimIndent()
        val blocks = noteBlocks(source)
        assertEquals(MarkdownBlock.Heading(1, "计算方法"), blocks.first())
        val text = blocks.filterIsInstance<MarkdownBlock.Paragraph>().single().text
        val math = LatexSegmenter.split(text).filterIsInstance<LatexSegment.Math>()
        assertEquals(listOf(false, true), math.map { it.display })
        assertEquals("\\frac{a}{b}", math.last().latex.trim())
        assertTrue(math.last().latex.startsWith("\n") && math.last().latex.endsWith("\n"))
        assertEquals("检查单位", blocks.filterIsInstance<MarkdownBlock.Quote>().single().text)
        assertEquals(2, blocks.filterIsInstance<MarkdownBlock.ListItem>().size)
        assertTrue(blocks.contains(MarkdownBlock.Divider))
        assertEquals("\\(x+1\\)", blocks.filterIsInstance<MarkdownBlock.Table>().single().rows.single().last())
        assertEquals("def f(x):\n    return x + 1", blocks.filterIsInstance<MarkdownBlock.Code>().single().text)
    }

    @Test fun prosePreservesIdentifiersLiteralHtmlAndLongContent() {
        val text = "foo_bar_baz **粗体** *斜体* `a_b` <img src=x onerror=alert(1)>"
        val runs = noteRuns(text)
        assertEquals(listOf(NoteFace.STRONG, NoteFace.ITALIC, NoteFace.CODE),
            runs.map { it.face }.filter { it != NoteFace.NORMAL })
        assertEquals("foo_bar_baz 粗体 斜体 a_b <img src=x onerror=alert(1)>", runs.joinToString("") { it.text })
        val long = "知".repeat(8191) + "🧪" + "识".repeat(100000)
        val chunks = noteBlocks(long).filterIsInstance<MarkdownBlock.Paragraph>()
        assertTrue(chunks.all { it.text.length <= 8192 && !it.text.last().isHighSurrogate() })
        assertEquals(long, chunks.joinToString("") { it.text })
    }
}
