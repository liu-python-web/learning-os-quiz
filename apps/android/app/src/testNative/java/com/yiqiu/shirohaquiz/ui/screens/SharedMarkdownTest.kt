package com.yiqiu.shirohaquiz.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class SharedMarkdownTest {
    @Test fun acceptsHeadingsTablesWithoutOuterPipesAndIndentedCode() {
        val blocks = parseMarkdown(
            """#### **求导**
                |函数 | 导数
                |:--- | ---:
                |x | 1
                |
                |```c
                |    return 1;
                |```
            """.trimMargin()
        ).blocks
        assertEquals(MarkdownBlock.Heading(4, "**求导**"), blocks[0])
        assertEquals(MarkdownBlock.Table(listOf("函数", "导数"), listOf(listOf("x", "1"))), blocks[1])
        assertEquals(MarkdownBlock.Code("    return 1;"), blocks[2])
    }

    @Test fun explicitTableKeepsEmptyEdgeCells() {
        val blocks = parseMarkdown("| A | B | C |\n|---|---|---|\n||copy||").blocks
        assertEquals(listOf("", "copy", ""), (blocks.single() as MarkdownBlock.Table).rows.single())
    }
}
