package com.yiqiu.shirohaquiz.state

import android.content.Context
import androidx.compose.ui.graphics.luminance
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.learningColorScheme
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShortSelfAssessmentTest {
    private val repository = QuizRepository
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)

    @Before fun initialize() {
        prefs.edit().clear().commit()
        reload()
    }

    @Test fun repeatedRatingsAndCorrectionsOnlyAffectTheirCurrentAttempt() {
        val bank = addBank("合成历史库")
        start(bank)
        assertFalse(repository.assessCurrentShortAnswer(false))
        val response = "第一行\n    第二行\n"
        submit(response)
        assertEquals(0, repository.practiceScoredAnsweredCount())
        assertTrue(repository.wrongBook.isEmpty())
        assertTrue(repository.assessCurrentShortAnswer(false))
        assertTrue(repository.assessCurrentShortAnswer(false))
        assertEquals(1, repository.wrongBook.single().wrongCount)
        assertTrue(repository.assessCurrentShortAnswer(true))
        assertTrue(repository.wrongBook.isEmpty())
        assertEquals(1, repository.practiceCorrectCount())
        assertTrue(repository.assessCurrentShortAnswer(null))
        assertEquals(0, repository.practiceScoredAnsweredCount())
        assertTrue(repository.assessCurrentShortAnswer(false))
        repository.endPracticeSession()

        val historical = repository.studyRecords.single()
        val earlierWrong = repository.wrongBook.single()
        assertEquals(listOf(response), historical.questionResults.single().userAnswer)
        assertEquals(false, historical.questionResults.single().selfAssessment)
        assertEquals(bank.id, historical.questionResults.single().sourceBankId)
        start(bank)
        submit("第二次尝试")
        assertTrue(repository.assessCurrentShortAnswer(false))
        assertEquals(2, repository.wrongBook.single().wrongCount)
        assertTrue(repository.assessCurrentShortAnswer(true))
        assertEquals(earlierWrong, repository.wrongBook.single())
        assertEquals(historical, repository.studyRecords.single())
        repository.endPracticeSession()

        reload()
        assertEquals(1, repository.wrongBook.single().wrongCount)
        assertEquals(listOf(true, false), repository.studyRecords.map { it.questionResults.single().selfAssessment })
        assertEquals(listOf(response), repository.studyRecords.last().questionResults.single().userAnswer)
        assertEquals("short-sample", repository.studyRecords.last().questionResults.single().question.id)

        val complete = repository.exportFullBackupZip()
        assertTrue(repository.replaceContentFromBackupBytes(complete).contains("恢复"))
        assertEquals(true, repository.studyRecords.first().questionResults.single().selfAssessment)
        val legacy = JSONObject(repository.exportFullBackupJson())
        val attempts = legacy.getJSONArray("studyRecords")
        for (i in 0 until attempts.length()) {
            attempts.getJSONObject(i).getJSONArray("questionResults").getJSONObject(0).remove("selfAssessment")
        }
        assertTrue(repository.replaceContentFromBackupBytes(legacy.toString().toByteArray()).contains("恢复"))
        assertTrue(repository.studyRecords.all { it.questionResults.single().selfAssessment == null })
        assertEquals(1, repository.wrongBook.single().wrongCount)
    }

    @Test fun recitePreferenceAppliesToNextSessionAndThemeMigrates() {
        val bank = addBank("合成设置库")
        start(bank)
        repository.updatePracticeTextAnswer("行一\n")
        repository.setPracticeReciteModeEnabled(context, true)
        assertFalse(repository.isPracticeReciteMode)
        assertEquals(listOf("行一\n"), repository.selectedAnswer)
        repository.endPracticeSession()
        start(bank)
        assertTrue(repository.isPracticeReciteMode)
        repository.updatePracticeTextAnswer("背题不评分")
        assertNull(repository.submitPracticeQuestion())
        assertFalse(repository.assessCurrentShortAnswer(false))
        repository.completePracticeSession()
        assertTrue(repository.studyRecords.isEmpty())
        assertTrue(repository.wrongBook.isEmpty())

        prefs.edit().putBoolean("shiroha_mode_enabled", true)
            .putBoolean("tablet_side_navigation_enabled", true).commit()
        repository.setThemeAccent(context, ThemeAccent.PLUM)
        reload()
        assertTrue(repository.practiceReciteModeEnabled)
        assertEquals(ThemeAccent.PLUM, repository.themeAccent)
        assertFalse(repository.shirohaModeEnabled)
        assertFalse(prefs.contains("shiroha_mode_enabled"))
        assertFalse(prefs.contains("tablet_side_navigation_enabled"))
    }

    @Test fun themePrimaryAndAnswerStatesHaveReadableContrast() {
        fun contrast(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
            val luminances = listOf(a.luminance(), b.luminance()).sorted()
            return (luminances.last() + .05) / (luminances.first() + .05)
        }
        for (dark in listOf(false, true)) {
            ShirohaColors.isDarkMode = dark
            for (accent in ThemeAccent.entries) {
                val colors = learningColorScheme(dark, accent)
                assertTrue(contrast(colors.primary, colors.onPrimary) >= 4.5)
                assertTrue(contrast(colors.primary, colors.surface) >= 4.5)
                assertTrue(contrast(colors.secondaryContainer, colors.onSecondaryContainer) >= 4.5)
            }
            assertTrue(contrast(ShirohaColors.StateSuccess, ShirohaColors.StateSuccessSoft) >= 4.5)
            assertTrue(contrast(ShirohaColors.StateDanger, ShirohaColors.StateDangerSoft) >= 4.5)
        }
    }

    private fun addBank(name: String): QuizBank {
        repository.saveReviewedBank(context, name, "合成测试", null, listOf(
            Question(id = "short-sample", type = QuestionType.SHORT, question = "合成简答",
                answer = listOf("参考值"), analysis = "合成解析", tags = listOf("源题型:计算题"))
        ))
        return repository.banks.last()
    }

    private fun start(bank: QuizBank) {
        assertTrue(repository.startPracticeSession(
            questionCount = 1, allowedTypes = setOf(QuestionType.SHORT),
            sourceItems = repository.activePracticePoolSources(bank)
        ))
    }

    private fun submit(response: String) {
        repository.updatePracticeTextAnswer(response)
        assertEquals(listOf(response), repository.selectedAnswer)
        val result = requireNotNull(repository.submitPracticeQuestion())
        assertEquals(listOf(response), result.userAnswer)
        assertFalse(result.autoScored)
    }

    private fun reload() {
        repository.resetForTesting()
        repository.init(context)
    }
}
