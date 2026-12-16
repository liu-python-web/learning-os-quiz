package com.yiqiu.shirohaquiz.knowledge

import android.content.Context
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizBank
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FlowKnowledgeTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val book get() = KnowledgeNotebook(context)
    private val a = Question(id = "a", type = QuestionType.SHORT, question = "极限", category = "函数")
    private val b = a.copy(id = "b", question = "微分")
    private val bank = QuizBank("bank", "高数", listOf(a, b))

    @Test fun oldSingleSourceGetsStableIdOnlyPersistedOnSuccessfulWrite() {
        val prefs = context.getSharedPreferences("learning_os_knowledge_v1", 0)
        val legacy = """{"schema":1,"points":[{"subject":"高数","chapter":"函数","title":"旧版","note":"原文","source":{"bankId":"bank","questionId":"a","bankName":"高数","group":"","number":"1","stemPreview":"极限"}}]}"""
        prefs.edit().putString("points", legacy).commit()
        val before = book.read().single()
        assertEquals(before.id, book.read().single().id)
        assertEquals(legacy, prefs.getString("points", null))
        assertTrue(before.linkedTo("bank", "a"))
        assertEquals(0L, before.createdAt)
        val after = book.save(before, before.copy(title = "修订", favorite = true))
        assertEquals(before.id, after.id)
        assertEquals(before.sources, after.sources)
        assertTrue(after.updatedAt > 0L)
        assertEquals(after, book.read().single())
        assertTrue(runCatching { book.delete(before) }.exceptionOrNull() is KnowledgeConflict)
        assertEquals(after, book.read().single())
    }

    @Test fun oneToManyAndManyToOneLinksDoNotChangeOtherNotes() {
        val source = KnowledgeFormat.source(bank, b)
        val first = KnowledgeFormat.draft(bank, a, "第一条", true)
        val second = KnowledgeFormat.draft(bank, a, "第二条", false)
        val revision = KnowledgeNotebook.revision.value
        val saved = book.save(null, first.withLinks(first.sources + source + source))
        val saved2 = book.save(null, second)
        assertEquals(2, saved.sources.size)
        assertEquals(2, book.read().count { it.linkedTo(bank.id, a.id) })
        assertEquals(1, book.read().count { it.linkedTo(bank.id, b.id) })
        assertEquals(revision + 2L, KnowledgeNotebook.revision.value)
        val unlinked = book.save(saved, saved.withLinks(listOf(source)))
        assertFalse(unlinked.linkedTo(bank.id, a.id))
        assertTrue(unlinked.linkedTo(bank.id, b.id))
        assertEquals(2, book.read().size)
        book.delete(saved2)
        assertEquals(unlinked, book.read().single())
        assertTrue(runCatching { book.save(saved2, saved2.copy(title = "旧草稿")) }.exceptionOrNull() is KnowledgeConflict)
    }

    @Test fun longMarkdownTextAndMetadataSurviveEditSearchAndBackup() {
        val text = "# FlowCheck21\n\n" + ("**分析**\n\n" + """\[\frac{1}{2}\]""" +
            "\n\n|a|b|\n|---|---|\n|1|2|\n\n```c\n   int i;\n```\n\n").repeat(1100)
        val draft = KnowledgeFormat.draft(null, null, text, true)
            .copy(subject = "高数", chapter = "定积分", tags = listOf("换元"), origin = "ChatGPT")
        val saved = book.save(null, draft)
        assertEquals("FlowCheck21", saved.title)
        assertEquals(text, book.read().single().note)
        assertTrue(saved.matches("换元") && saved.matches("chatgpt") && saved.matches("int i;"))
        assertTrue(saved.isAi)
        assertTrue(runCatching { book.save(null, draft.copy(id = java.util.UUID.randomUUID().toString())) }
            .exceptionOrNull() is KnowledgeDuplicate)
        val encoded = KnowledgeFormat.encode(book.read())
        val changed = book.save(saved, saved.copy(note = text + "补记"))
        val preview = KnowledgeFormat.backupPreview(encoded, book.read())
        assertEquals(1, preview.invalid)
        assertTrue(preview.additions.isEmpty())
        assertEquals(0, book.restore(listOf(saved)))
        assertEquals(changed, book.read().single())
        book.delete(changed)
        assertEquals(1, book.restore(KnowledgeFormat.backupPreview(encoded, book.read()).additions))
        assertEquals(0, book.restore(listOf(saved)))
        assertEquals(saved, book.read().single())
    }

    @Test fun duplicateOpeningHeadingIsHiddenOnlyInReadingView() {
        val body = "# 极限笔记\r\n\r\n**正文**\n\n# 后文标题"
        val saved = book.save(null, KnowledgeFormat.draft(null, null, body, true)
            .copy(subject = "数学", chapter = "极限"))
        assertEquals("**正文**\n\n# 后文标题", KnowledgeFormat.readingBody(saved.title, saved.note))
        assertEquals(body, KnowledgeFormat.readingBody("其他标题", body))
        assertEquals(body, book.read().single().note)
        assertEquals(body, KnowledgeFormat.decode(KnowledgeFormat.encode(listOf(saved))).single().note)
        assertEquals("", KnowledgeFormat.readingBody("同名", "# 同名"))
        val code = "```\n# 同名\n```"
        assertEquals(code, KnowledgeFormat.readingBody("同名", code))
    }

    @Test fun rejectsOversizeAndUnknownSchemaWithoutDestroyingExistingNotes() {
        val first = book.save(null, KnowledgeFormat.draft(bank, a, "保留", true))
        assertTrue(runCatching { book.save(first, first.copy(note = "a".repeat(KnowledgeFormat.MaxNote + 1))) }.isFailure)
        val foreign = JSONObject(KnowledgeFormat.encode(listOf(first))).put("notebook", 3).toString()
        assertTrue(runCatching { KnowledgeFormat.backupPreview(foreign, book.read()) }.isFailure)
        assertEquals(first, book.read().single())
    }
}
