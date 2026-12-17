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
class PracticeCheckpointTest {
    private val repo = QuizRepository
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        repo.resetForTesting()
        repo.init(context)
        repo.setPracticeReciteModeEnabled(context, false)
    }

    @After fun tearDown() = repo.resetForTesting()

    @Test fun reloadAtTwentyOf190KeepsOrderDraftAndOlderRecordsAcrossBanks() {
        val bank = seed("合成化学", 190)
        assertNull(repo.practiceResumeInfo(bank.id)) // Pre-feature installs have no checkpoint.
        assertTrue(repo.startPracticeSession(1, setOf(QuestionType.SINGLE), randomize = false))
        repo.toggleAnswer("B", multiple = false)
        assertNotNull(repo.submitPracticeQuestion())
        repo.toggleCurrentPracticeFavorite(context)
        repo.completePracticeSession()
        val oldRecordId = repo.studyRecords.single().id

        repo.setPracticeOptionShuffleEnabled(context, true)
        assertTrue(repo.startPracticeSession(190, setOf(QuestionType.SINGLE), randomize = true))
        val originalOrder = repo.practiceQuestions.map { it.id }
        val shuffleSeed = repo.practiceOptionShuffleSeed
        repeat(20) {
            repo.toggleAnswer(if (it == 0) "B" else "A", multiple = false)
            assertNotNull(repo.submitPracticeQuestion())
            repo.nextQuestion()
        }
        repo.toggleAnswer("B", multiple = false)
        val before = repo.wrongBook.associate { it.question.id to it.wrongCount }
        recreateRepository() // Discard all runtime state without running an exit action.
        val resume = requireNotNull(repo.practiceResumeInfo(bank.id))
        assertTrue(resume.canResume)
        assertEquals(20, resume.done)
        assertEquals(190, resume.total)
        assertTrue(repo.resumeBankPractice(bank.id))
        assertEquals(originalOrder, repo.practiceQuestions.map { it.id })
        assertEquals(shuffleSeed, repo.practiceOptionShuffleSeed)
        assertTrue(repo.activePracticeOptionShuffleEnabled)
        assertEquals(20, repo.practiceIndex)
        assertEquals(listOf("B"), repo.selectedAnswer)
        repo.previousQuestion()
        assertNull(repo.submitPracticeQuestion()) // A resumed submitted answer is not replayed.
        repo.nextQuestion()
        assertEquals(before, repo.wrongBook.associate { it.question.id to it.wrongCount })
        assertEquals(oldRecordId, repo.studyRecords.single().id)
        assertEquals(1, repo.favoriteQuestions.size)

        assertTrue(repo.pauseCurrentBankPractice())
        val other = seed("合成制图", 2)
        assertNull(repo.practiceResumeInfo(other.id))
        assertTrue(repo.startPracticeSession(2, setOf(QuestionType.SINGLE), randomize = false))
        assertEquals(other.id, repo.currentPracticeSourceBank()?.id)
        assertTrue(repo.resumeBankPractice(bank.id))
        assertEquals(20, repo.practiceIndex)
        assertTrue(repo.startPracticeSession(190, setOf(QuestionType.SINGLE), randomize = false))
        assertEquals(0, repo.practiceIndex)
        assertEquals(2, repo.studyRecords.size)
        assertTrue(repo.studyRecords.any { it.id == oldRecordId })
        assertEquals(20, repo.studyRecords.first().total)
        assertEquals(before, repo.wrongBook.associate { it.question.id to it.wrongCount })
        assertEquals(1, repo.favoriteQuestions.size)
        recreateRepository()
        assertTrue(repo.resumeBankPractice(bank.id))
        assertEquals(2, repo.studyRecords.size)
    }

    @Test fun batchDraftAndGroupAdvanceSurviveReloadWithoutRegrading() {
        val bank = seed("合成分组", 4)
        assertTrue(repo.startPracticeSession(4, setOf(QuestionType.SINGLE), randomize = false,
            practiceMode = QuizRepository.PRACTICE_MODE_BATCH, batchGroupSize = 2))
        repo.toggleAnswer("B", multiple = false)
        repo.nextQuestion()
        repo.toggleAnswer("A", multiple = false)
        recreateRepository()
        assertTrue(repo.resumeBankPractice(bank.id))
        assertFalse(repo.practiceBatchSubmitted)
        assertEquals(1, repo.practiceIndex)
        assertEquals(listOf("A"), repo.selectedAnswer)
        assertEquals(2, repo.practiceDraftAnsweredCount())
        assertTrue(repo.submitPracticeBatch())
        recreateRepository()
        assertTrue(repo.resumeBankPractice(bank.id))
        assertTrue(repo.practiceBatchSubmitted)
        assertEquals(1, repo.wrongBook.single().wrongCount)
        assertFalse(repo.submitPracticeBatch())
        assertTrue(repo.startNextPracticeBatchGroup())
        recreateRepository()
        assertTrue(repo.resumeBankPractice(bank.id))
        assertEquals(2, repo.practiceIndex)
        assertFalse(repo.practiceBatchSubmitted)
        assertEquals(1, repo.wrongBook.single().wrongCount)
    }

    @Test fun changedOrDeletedQuestionDoesNotSilentlyRebindOldAnswer() {
        val bank = seed("合成变动", 3)
        assertTrue(repo.startPracticeSession(3, setOf(QuestionType.SINGLE), randomize = false))
        repo.toggleAnswer("A", multiple = false)
        assertNotNull(repo.submitPracticeQuestion())
        assertTrue(repo.pauseCurrentBankPractice())
        assertTrue(repo.deleteQuestion(context, bank.id, bank.questions.last().id))
        recreateRepository()
        assertFalse(requireNotNull(repo.practiceResumeInfo(bank.id)).canResume)
        assertFalse(repo.resumeBankPractice(bank.id))
        assertTrue(repo.startPracticeSession(2, setOf(QuestionType.SINGLE), randomize = false))
        assertEquals(1, repo.studyRecords.single().total)
        assertEquals(bank.questions.first().id, repo.studyRecords.single().questionResults.single().question.id)
    }

    @Test fun wholeBankAndFilteredSessionsStaySeparateAcrossRestartAndReplacement() {
        val bank = seed("合成章节题库", 5, listOf(" 第一章 ", "第一章", "第二章", "第二章", ""))
        fun startChapter(chapter: String, type: String? = null): Boolean {
            val filtered = repo.activePracticePoolSources(bank).filter { it.question.category.trim() == chapter }
            return repo.startPracticeSession(
                questionCount = filtered.size,
                allowedTypes = setOf(QuestionType.SINGLE),
                sourceItems = filtered,
                sourceLabel = "章节练习",
                randomize = false,
                sessionScopeType = QuizRepository.PRACTICE_SCOPE_BANK,
                checkpointChapter = chapter,
                checkpointType = type
            )
        }
        assertTrue(repo.startPracticeSession(5, setOf(QuestionType.SINGLE), randomize = false))
        repo.toggleAnswer("A", multiple = false)
        assertNotNull(repo.submitPracticeQuestion())
        repo.nextQuestion()
        repo.toggleAnswer("B", multiple = false) // A full-bank draft must survive.
        assertTrue(startChapter("第一章"))
        assertEquals(listOf("synthetic-0", "synthetic-1"), repo.practiceQuestions.map { it.id })
        repo.toggleAnswer("B", multiple = false)
        assertNotNull(repo.submitPracticeQuestion())
        repo.nextQuestion()
        repo.toggleAnswer("A", multiple = false)
        assertTrue(startChapter("第二章"))
        assertEquals(listOf("synthetic-2", "synthetic-3"), repo.practiceQuestions.map { it.id })
        repo.toggleAnswer("B", multiple = false)
        assertTrue(startChapter("", QuestionType.SINGLE.name))
        assertEquals(listOf("synthetic-4"), repo.practiceQuestions.map { it.id })
        assertEquals(setOf("synthetic-0"), repo.practiceRecordedQuestionIds(bank.id)) // De-duplicated across sessions.
        val serialized = repo.encodePracticeCheckpoints()
        assertEquals(5, org.json.JSONObject(serialized).getJSONObject(bank.id).getJSONArray("questions").length())
        recreateRepository()

        assertTrue(repo.resumeBankPractice(bank.id, "第二章"))
        assertEquals(listOf("B"), repo.selectedAnswer)
        assertTrue(repo.resumeBankPractice(bank.id, "第一章"))
        assertEquals(1, repo.practiceIndex)
        assertEquals(listOf("A"), repo.selectedAnswer)
        assertTrue(startChapter("第一章"))
        assertEquals(0, repo.practiceIndex)
        assertEquals(1, repo.studyRecords.single().total)
        assertEquals(bank.id, repo.studyRecords.single().bankId)

        assertTrue(repo.resumeBankPractice(bank.id))
        assertEquals(1, repo.practiceIndex)
        assertEquals(listOf("B"), repo.selectedAnswer)
        assertNull(repo.practiceResumeInfo(bank.id, ""))
        assertTrue(repo.resumeBankPractice(bank.id, "", QuestionType.SINGLE.name))
        assertEquals(listOf("synthetic-4"), repo.practiceQuestions.map { it.id })

        repo.deleteBank(context, bank.id)
        assertNull(repo.practiceResumeInfo(bank.id))
        assertNull(repo.practiceResumeInfo(bank.id, "第一章"))
        assertNull(repo.practiceResumeInfo(bank.id, "第二章"))
        assertNull(repo.practiceResumeInfo(bank.id, "", QuestionType.SINGLE.name))
    }

    @Test fun filteredScopeRejectsQuestionsFromOutsideItsChapter() {
        val bank = seed("边界题库", 2, listOf("第一章", "第二章"))
        assertFalse(repo.startPracticeSession(
            questionCount = 2, allowedTypes = setOf(QuestionType.SINGLE),
            sourceItems = repo.activePracticePoolSources(bank), randomize = false,
            sessionScopeType = QuizRepository.PRACTICE_SCOPE_BANK, checkpointChapter = "第一章"
        ))
        assertTrue(repo.practiceQuestions.isEmpty())
        assertNull(repo.practiceResumeInfo(bank.id, "第一章"))
    }

    @Test fun explicitEditPreservesPausedScopesAndHistoricalAnswers() {
        val bank = seed("跨范围编辑题库", 2, listOf("章节", "第二章"))
        assertTrue(repo.startPracticeSession(2, setOf(QuestionType.SINGLE), randomize = false))
        repo.toggleAnswer("A", multiple = false)
        val old = requireNotNull(repo.submitPracticeQuestion())
        assertTrue(old.correct)

        fun openChapter(type: String?) = repo.startPracticeSession(
            questionCount = 1, allowedTypes = setOf(QuestionType.SINGLE), randomize = false,
            sourceItems = repo.activePracticePoolSources(bank).take(1),
            sessionScopeType = QuizRepository.PRACTICE_SCOPE_BANK,
            checkpointChapter = "章节", checkpointType = type
        )

        assertTrue(openChapter(null))
        repo.toggleAnswer("B", multiple = false) // This option is removed by the other scope.
        assertTrue(openChapter(QuestionType.SINGLE.name))
        val current = requireNotNull(repo.currentPracticeQuestion())
        val changed = current.copy(question = "已修订题干", options = listOf(Option("A", "甲"), Option("C", "丙")),
            answer = listOf("C"))
        assertTrue(repo.updateCurrentPracticeQuestion(changed))
        recreateRepository()

        assertTrue(repo.resumeBankPractice(bank.id))
        assertEquals("已修订题干", repo.currentPracticeQuestion()?.question)
        val previous = repo.practiceAnswerResults.values.single()
        assertTrue(previous.correct)
        assertEquals(listOf("A"), previous.question.answer)
        assertEquals(current.question, previous.question.question)

        assertTrue(repo.resumeBankPractice(bank.id, "章节"))
        assertTrue(repo.selectedAnswer.isEmpty())
        repo.toggleAnswer("C", multiple = false)
        assertEquals(true, repo.submitPracticeQuestion()?.correct)
    }

    private fun seed(name: String, count: Int, chapters: List<String> = emptyList()): QuizBank {
        repo.importBank(context, name, List(count) { i ->
            Question(id = "synthetic-$i", type = QuestionType.SINGLE, question = "合成题 $i",
                category = chapters.getOrElse(i) { "" },
                options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("A"))
        })
        return repo.banks.single { it.name == name }
    }

    private fun recreateRepository() {
        repo.resetForTesting()
        repo.init(context)
    }
}
