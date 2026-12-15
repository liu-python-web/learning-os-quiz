package com.yiqiu.shirohaquiz.knowledge

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizBank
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

    @Test fun legacyRowsAndSameIdsInDifferentBanksSurviveWithoutOverwriting() {
        val context = RuntimeEnvironment.getApplication()
        val old = """{"schema":1,"points":[{"subject":"化学","chapter":"浓度","title":"单位","note":"旧记录"}]}"""
        context.getSharedPreferences("learning_os_knowledge_v1", 0).edit().putString("points", old).commit()
        val q = Question(id = "p1", type = QuestionType.SHORT, question = "写出浓度单位",
            subject = "化学", category = "浓度", number = "17")
        val a = QuizBank("a", "甲", listOf(q))
        val b = QuizBank("b", "乙", listOf(q.copy(question = "另一道题")))
        val note = requireNotNull(KnowledgeFormat.fromPractice(a, q, "单位"))
        val other = requireNotNull(KnowledgeFormat.fromPractice(b, b.questions.single(), "单位"))
        val notebook = KnowledgeNotebook(context)
        assertEquals(2, notebook.add(listOf(note, note, other)))
        assertEquals(0, notebook.add(listOf(other)))
        val saved = KnowledgeNotebook(context).read()
        assertEquals(KnowledgePoint("化学", "浓度", "单位", "旧记录"), saved.first())
        assertEquals(note, saved[1])
        assertEquals(other, saved[2])
        assertEquals(q, saved[1].source?.resolve(listOf(b, a)))
        assertNull(saved[1].source?.resolve(listOf(b)))
        assertNull(saved[1].source?.resolve(listOf(a.copy(questions = listOf(q, q)))))
        assertNull(KnowledgeFormat.fromPractice(a, q, "  "))
        assertNull(KnowledgeFormat.fromPractice(a, q, "x".repeat(2001)))
        assertNull(KnowledgeFormat.preview(KnowledgeFormat.encode(listOf(note)), emptyList()).additions.single().source)
    }
}
