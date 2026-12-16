package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.knowledge.KnowledgeFormat
import com.yiqiu.shirohaquiz.knowledge.KnowledgeNotebook
import com.yiqiu.shirohaquiz.state.QuizRepository
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class PracticeKnowledgeEditTest {
    @get:Rule val ui = createComposeRule()

    @Test fun editPreviouslyLinkedNoteFromPracticeKeepsNoteIdentityAndSession() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val q = Question(id = "limit", type = QuestionType.SHORT, question = "计算极限。", category = "高数")
        QuizRepository.saveReviewedBank(context, "期末自测", "课程", null, listOf(q))
        assertTrue(QuizRepository.startPracticeSession(1, setOf(QuestionType.SHORT), randomize = false))
        val bank = requireNotNull(QuizRepository.currentPracticeSourceBank())
        val store = KnowledgeNotebook(context)
        val old = store.save(null, requireNotNull(KnowledgeFormat.fromPractice(bank, q, "先写极限定义。"))
            .copy(title = "极限笔记", origin = "课堂讲义", tags = listOf("高数")))
        QuizRepository.updatePracticeTextAnswer("未提交的草稿")
        val draft = QuizRepository.selectedAnswer.toList()
        val session = QuizRepository.currentPracticeSessionKey()

        ui.setContent { PracticeScreen() }
        click("已记录知识点 · 1")
        click("查看笔记")
        ui.onNodeWithText("永久删除").assertDoesNotExist()
        ui.onNodeWithText("导出 Markdown").assertDoesNotExist()
        click("编辑")
        ui.onNodeWithText("更多信息").assertExists()
        ui.onNodeWithText("标题（留空自动提取）").assertDoesNotExist()
        click("更多信息")
        ui.onNodeWithText("标题（留空自动提取）").assertExists()
        click("收起")
        ui.onNodeWithText("标题（留空自动提取）").assertDoesNotExist()
        ui.onNode(hasText("我的理解") and hasSetTextAction())
            .performSemanticsAction(SemanticsActions.SetText) { set ->
                set(AnnotatedString("先判断左右极限，再尝试等价无穷小。"))
            }
        click("保存知识点")
        click("查看笔记")
        ui.onNodeWithText("先判断左右极限，再尝试等价无穷小。").assertExists()
        click("返回")
        click("关闭")
        ui.onNodeWithText("已记录知识点 · 1").assertExists()

        val saved = store.read().single()
        assertEquals(old.id, saved.id)
        assertEquals(old.sources, saved.sources)
        assertEquals(old.title, saved.title)
        assertEquals(old.subject, saved.subject)
        assertEquals(old.chapter, saved.chapter)
        assertEquals(old.origin, saved.origin)
        assertEquals(old.tags, saved.tags)
        assertEquals(old.createdAt, saved.createdAt)
        assertEquals("先判断左右极限，再尝试等价无穷小。", saved.note)
        assertEquals(draft, QuizRepository.selectedAnswer.toList())
        assertEquals(session, QuizRepository.currentPracticeSessionKey())
        assertEquals(0, QuizRepository.practiceIndex)
        assertNull(QuizRepository.practiceLastResult)
    }

    private fun click(label: String) {
        val button = hasText(label) and hasClickAction() and isEnabled()
        ui.waitUntil(10000) { ui.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(button).performSemanticsAction(SemanticsActions.OnClick)
    }
}
