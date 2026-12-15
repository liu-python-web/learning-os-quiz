package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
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
        ui.onNodeWithText("记知识点").assertDoesNotExist()
        ui.runOnIdle {
            QuizRepository.toggleAnswer("B", multiple = false)
            assertTrue(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
        }
        val key = QuizRepository.currentPracticeSessionKey()
        val results = QuizRepository.practiceAnswerResults.toMap()
        val drafts = QuizRepository.practiceDraftAnswers.toMap()
        click("收起解析")
        ui.onNodeWithText("记知识点").assertDoesNotExist()
        click("展开解析")
        click("记知识点")
        enter("不保存这条")
        click("取消")
        assertTrue(KnowledgeNotebook(context).read().isEmpty())
        click("记知识点")
        enter("先写平衡式，再看能否近似。")
        click("保存知识点")
        waitFor("已保存到「我的 → 知识点」")
        assertEquals(0, QuizRepository.practiceIndex)
        assertEquals(key, QuizRepository.currentPracticeSessionKey())
        assertEquals(results, QuizRepository.practiceAnswerResults.toMap())
        assertEquals(drafts, QuizRepository.practiceDraftAnswers.toMap())
        val point = KnowledgeNotebook(context).read().single()
        assertEquals("先写平衡式，再看能否近似。", point.note)
        assertEquals("电离平衡", point.chapter)
        assertEquals("acid1", point.source?.resolve(QuizRepository.banks)?.id)
        ui.runOnIdle { review.value = true }
        waitFor("查看原题与解析")
        click("查看原题与解析")
        ui.onNodeWithText("题库中的当前版本").assertExists()
        assertEquals(key, QuizRepository.currentPracticeSessionKey())
        assertEquals(results, QuizRepository.practiceAnswerResults.toMap())
    }

    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)

    private fun enter(text: String) =
        ui.onNode(hasText("我的理解") and hasSetTextAction())
            .performSemanticsAction(SemanticsActions.SetText) { set -> set(AnnotatedString(text)) }

    private fun waitFor(text: String) =
        ui.waitUntil(10000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}
