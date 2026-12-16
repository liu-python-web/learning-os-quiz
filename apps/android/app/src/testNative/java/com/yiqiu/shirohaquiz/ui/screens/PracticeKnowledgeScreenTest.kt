package com.yiqiu.shirohaquiz.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.knowledge.KnowledgeNotebook
import com.yiqiu.shirohaquiz.knowledge.KnowledgeFormat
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
class PracticeKnowledgeScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test fun explanationEntryCancelsWithoutWritingAndSavesWithoutChangingPractice() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val q = Question(id = "acid1", type = QuestionType.JUDGE, question = "弱酸全部电离。",
            number = "C-05", category = "电离平衡", answer = listOf("B"), analysis = "弱酸在水中部分电离。")
        QuizRepository.saveReviewedBank(context, "工程化学", "课程", null,
            listOf(q, q.copy(id = "acid2", number = "C-06", question = "第二道题。")))
        assertTrue(QuizRepository.startPracticeSession(2, emptySet(), randomize = false))
        val review = mutableStateOf(false)
        ui.setContent { if (review.value) KnowledgePointsScreen({}) else PracticeScreen() }
        waitFor("记录知识点")
        ui.onNodeWithText("弱酸在水中部分电离。").assertDoesNotExist()
        ui.runOnIdle {
            QuizRepository.toggleAnswer("B", multiple = false)
            assertTrue(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
        }
        val key = QuizRepository.currentPracticeSessionKey()
        val results = QuizRepository.practiceAnswerResults.toMap()
        val drafts = QuizRepository.practiceDraftAnswers.toMap()
        click("收起解析")
        ui.onNodeWithText("弱酸在水中部分电离。").assertDoesNotExist()
        click("展开解析")
        click("记录知识点")
        waitFor("添加知识点")
        click("添加知识点")
        enter("不保存这条")
        click("取消")
        assertTrue(KnowledgeNotebook(context).read().isEmpty())
        click("添加知识点")
        enter("先写平衡式，再看能否近似。")
        click("保存知识点")
        waitFor("查看笔记")
        click("关闭")
        waitFor("已记录知识点 · 1")
        assertEquals(0, QuizRepository.practiceIndex)
        assertEquals(key, QuizRepository.currentPracticeSessionKey())
        assertEquals(results, QuizRepository.practiceAnswerResults.toMap())
        assertEquals(drafts, QuizRepository.practiceDraftAnswers.toMap())
        val point = KnowledgeNotebook(context).read().single()
        assertEquals("先写平衡式，再看能否近似。", point.note)
        assertEquals("电离平衡", point.chapter)
        assertEquals("acid1", point.source?.resolve(QuizRepository.banks)?.id)
        ui.runOnIdle { review.value = true }
        waitFor("查看笔记")
        click("查看笔记")
        waitFor("查看原题与解析")
        click("查看原题与解析")
        ui.onNodeWithText("题库中的当前版本").assertExists()
        assertEquals(key, QuizRepository.currentPracticeSessionKey())
        assertEquals(results, QuizRepository.practiceAnswerResults.toMap())
    }

    @Test fun liveCountsSeparateBanksAndKeepDraftAfterOpeningNotes() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val first = Question(id = "shared", type = QuestionType.SHORT, question = "说明原因。", category = "原理")
        val second = first.copy(id = "second", question = "写出表达式。")
        QuizRepository.saveReviewedBank(context, "示例", "课程", null, listOf(first, second))
        assertTrue(QuizRepository.startPracticeSession(2, setOf(QuestionType.SHORT), randomize = false))
        val bank = requireNotNull(QuizRepository.currentPracticeSourceBank())
        val note = requireNotNull(KnowledgeFormat.fromPractice(bank, first, "第一个知识点"))
        val extra = KnowledgeFormat.source(bank, second)
        val sameIdOtherBank = note.copy(source = note.source!!.copy(bankId = "a-different-bank"))
        val paired = note.withLinks(note.sources + extra + extra)
        assertEquals(1, practiceNoteCounts(listOf(paired, sameIdOtherBank))[bank.id to first.id])
        assertEquals(1, practiceNoteCounts(listOf(paired))[bank.id to second.id])
        val store = KnowledgeNotebook(context)
        store.save(null, paired)
        QuizRepository.updatePracticeTextAnswer("我的草稿")
        val draft = QuizRepository.selectedAnswer.toList()
        ui.setContent { PracticeScreen() }
        waitFor("已记录知识点 · 1")
        val additional = requireNotNull(KnowledgeFormat.fromPractice(bank, first, "第二个知识点"))
        val saved = store.save(null, additional)
        waitFor("已记录知识点 · 2")
        val unrelated = requireNotNull(KnowledgeFormat.fromPractice(bank, second, "另一道题的笔记"))
        store.save(null, unrelated.copy(title = "不属于当前题"))
        click("已记录知识点 · 2")
        waitFor("添加知识点")
        ui.onAllNodesWithText("查看笔记").assertCountEquals(2)
        ui.onNodeWithText("不属于当前题").assertDoesNotExist()
        ui.onNodeWithText("关联已有笔记").assertDoesNotExist()
        ui.onNodeWithText("粘贴 AI 解答").assertDoesNotExist()
        ui.onNodeWithText("搜索标题、正文或标签").assertDoesNotExist()
        store.delete(requireNotNull(store.read().firstOrNull { it.id == unrelated.id }))
        click("关闭")
        assertEquals(draft, QuizRepository.selectedAnswer.toList())
        assertNull(QuizRepository.practiceLastResult)
        assertEquals(0, QuizRepository.practiceIndex)
        store.delete(saved)
        waitFor("已记录知识点 · 1")
        val original = store.read().single()
        store.save(original, original.withLinks(listOf(extra)))
        waitFor("记录知识点")
        assertEquals(extra, store.read().single().source)
        assertEquals(draft, QuizRepository.selectedAnswer.toList())
    }

    @Test fun copyReferenceAfterSubmissionPreservesFormulaForKnowledgeNote() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val expected = "先代入：\\(x = \\frac{1}{2}\\)\n\n再核对单位。"
        val q = Question(id = "formula", type = QuestionType.SHORT, question = "请写出计算过程。", answer = listOf(expected))
        QuizRepository.saveReviewedBank(context, "工程化学", "课程", null, listOf(q))
        assertTrue(QuizRepository.startPracticeSession(1, setOf(QuestionType.SHORT), randomize = false))
        ui.setContent { PracticeScreen() }
        waitFor("记录知识点")
        ui.onNodeWithText("复制参考答案").assertDoesNotExist()
        ui.runOnIdle {
            QuizRepository.updatePracticeTextAnswer("我的计算过程")
            assertNotNull(QuizRepository.submitPracticeQuestion())
        }

        click("复制参考答案")
        ui.runOnIdle {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            assertEquals(expected, clipboard?.primaryClip?.getItemAt(0)?.text?.toString())
        }
    }

    private fun click(label: String) {
        val button = hasText(label) and hasClickAction()
        ui.waitUntil(10000) { ui.onAllNodes(button and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(button).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun enter(text: String) =
        ui.onNode(hasText("我的理解") and hasSetTextAction())
            .performSemanticsAction(SemanticsActions.SetText) { set -> set(AnnotatedString(text)) }

    private fun waitFor(text: String) =
        ui.waitUntil(10000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}
