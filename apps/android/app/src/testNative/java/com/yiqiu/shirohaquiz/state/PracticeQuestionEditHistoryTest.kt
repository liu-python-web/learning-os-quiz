package com.yiqiu.shirohaquiz.state

import android.content.Context
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PracticeQuestionEditHistoryTest {
    private val repo = QuizRepository
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun setup() {
        repo.resetForTesting()
        repo.init(context)
        repo.setPracticeReciteModeEnabled(context, false)
    }

    @After fun tearDown() = repo.resetForTesting()

    @Test fun editingKeepsCurrentSubmittedGradeAndHistoricalDataWhileNewAttemptUsesNewKey() {
        val type = setOf(QuestionType.SINGLE)
        repo.importBank(context, "编辑测试", listOf(Question(id = "id-edit", type = QuestionType.SINGLE,
            question = "旧题", options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("A"))))
        val bankId = repo.banks.single { it.name == "编辑测试" }.id
        assertTrue(repo.startPracticeSession(1, type, randomize = false))
        repo.toggleAnswer("B", multiple = false)
        assertEquals(false, repo.submitPracticeQuestion()?.correct)
        repo.toggleCurrentPracticeFavorite(context)
        val snapshot = repo.practiceAnswerResults.values.single()
        assertTrue(repo.updateCurrentPracticeQuestion(snapshot.question.copy(
            question = "新题 f(B) 保留括号", answer = listOf("B"), analysis = "新解析"
        )))
        assertEquals(snapshot, repo.practiceAnswerResults.values.single())
        assertEquals(1, repo.wrongBook.single().wrongCount)
        assertEquals(snapshot.question.id, repo.favoriteQuestions.single().question.id)
        assertEquals("新题 f(B) 保留括号", repo.currentPracticeQuestion()?.question)
        assertTrue(repo.pauseCurrentBankPractice())
        repo.resetForTesting()
        repo.init(context)
        assertTrue(repo.resumeBankPractice(bankId))
        assertEquals(false, repo.practiceAnswerResults.values.single().correct)
        assertEquals(listOf("A"), repo.practiceAnswerResults.values.single().question.answer)
        assertEquals("新题 f(B) 保留括号", repo.currentPracticeQuestion()?.question)
        repo.completePracticeSession()
        assertEquals(0, repo.studyRecords.single().correct)
        assertTrue(repo.startPracticeSession(1, type, randomize = false))
        repo.toggleAnswer("B", multiple = false)
        assertEquals(true, repo.submitPracticeQuestion()?.correct)
    }
}
