package com.yiqiu.shirohaquiz.knowledge

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class KnowledgeNotebookTest {
    @Test fun previewDistinguishesDuplicatesAndInvalidWithoutWriting() {
        val existing = KnowledgeFormat.point("EDA", "电路", "分压", "原笔记")!!
        val source = """{"schema":1,"points":[{"subject":"ｅｄａ","chapter":"电路","title":"分压","note":"新笔记"},{"subject":"EDA","chapter":"电路","title":"电阻","note":"串联"},{"subject":"EDA","chapter":"电路","title":"电阻","note":"重复"},{"subject":37}]}"""
        val p = KnowledgeFormat.preview(source, listOf(existing))
        assertEquals(2, p.duplicates)
        assertEquals(1, p.invalid)
        assertEquals("电阻", p.additions.single().title)
        assertEquals("原笔记", existing.note)
    }

    @Test fun savesAcrossInstancesAndDoesNotOverwrite() {
        val context = RuntimeEnvironment.getApplication()
        val n = KnowledgeNotebook(context)
        val p = KnowledgeFormat.point("化学", "平衡", "弱酸", "列平衡式")!!
        assertEquals(1, n.add(listOf(p)))
        assertEquals(0, n.add(listOf(p.copy(note = "不要覆盖"))))
        assertEquals(listOf(p), KnowledgeNotebook(context).read())
    }

    @Test fun rejectsUnsupportedVersionOversizedTextAndTooManyRows() {
        assertNotNull(KnowledgeFormat.preview("""{"schema":2,"points":[]}""", emptyList()).error)
        assertNotNull(KnowledgeFormat.preview("a".repeat(KnowledgeFormat.MaxInput + 1), emptyList()).error)
        val rows = List(101) { "{}" }.joinToString(",")
        assertNotNull(KnowledgeFormat.preview("""{"schema":1,"points":[$rows]}""", emptyList()).error)
    }

    @Test fun fencedAiPreviewDoesNotWriteUntilConfirmed() {
        val notebook = KnowledgeNotebook(RuntimeEnvironment.getApplication())
        val source = "```json\n" +
            """{"schema":1,"points":[{"subject":"制图","chapter":"投影","title":"三视图","note":""}]}""" +
            "\n```"
        val preview = KnowledgeFormat.preview(source, notebook.read())
        assertNull(preview.error)
        assertTrue(notebook.read().isEmpty())
        assertEquals(1, notebook.add(preview.additions))
        assertEquals(0, notebook.add(preview.additions))
        assertEquals("三视图", notebook.read().single().title)
    }
}
