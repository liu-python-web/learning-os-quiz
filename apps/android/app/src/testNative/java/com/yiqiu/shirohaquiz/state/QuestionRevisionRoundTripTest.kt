package com.yiqiu.shirohaquiz.state

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.ui.text.LatexSegment
import com.yiqiu.shirohaquiz.ui.text.LatexSegmenter
import java.io.File
import java.util.zip.ZipInputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

internal fun revisionFile(vararg changes: JSONObject): ByteArray = JSONObject()
    .put("format", "learning-os-quiz-changes").put("version", 1)
    .put("changes", JSONArray(changes.toList())).toString().toByteArray()

internal fun replaceRevision(bankId: String, questionId: String, expected: Map<String, String>, fields: Map<String, String>): JSONObject =
    JSONObject().put("op", "replace_fields").put("bankId", bankId).put("questionId", questionId)
        .put("expected", JSONObject(expected)).put("fields", JSONObject(fields))

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class QuestionRevisionRoundTripTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)

    @Before fun init() {
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
    }

    private fun addBank(name: String = "合成判断题库", question: Question = Question(
        id = "same-id", number = "1", type = QuestionType.JUDGE, question = "这是一道合成判断题。", answer = listOf("A"), analysis = "原解析。"
    )): QuizBank {
        QuizRepository.saveReviewedBank(context, name, "", null, listOf(question))
        return QuizRepository.banks.last()
    }

    private fun preview(bytes: ByteArray): RevisionPreview =
        QuizRepository.previewQuestionRevisions(QuizRepository.decodeQuestionRevisions(bytes))

    private fun members(bytes: ByteArray): Map<String, ByteArray> = buildMap {
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val member = zip.nextEntry ?: break
                put(member.name, zip.readBytes())
            }
        }
    }

    private fun sourceQuestion(archive: Map<String, ByteArray>): Pair<String, JSONObject> {
        val bank = JSONObject(archive.getValue("backup.json").toString(Charsets.UTF_8)).getJSONArray("banks").getJSONObject(0)
        return bank.getString("id") to bank.getJSONArray("questions").getJSONObject(0)
    }

    @Test fun exportedFieldsRoundTripWithoutChangingAssetsHistoryOrLiveSessions() {
        val imageBytes = requireNotNull(javaClass.getResourceAsStream("/media/diagram.png")).use { it.readBytes() }
        val file = File(context.filesDir, "synthetic-original.png").apply { writeBytes(imageBytes) }
        val bank = addBank(question = Question(id = "same-id", number = "1", type = QuestionType.JUDGE,
            question = "样例中的描述成立。", answer = listOf("true"), analysis = "旧解析。", images = listOf(
                QuestionImage(id = "stable-image", localPath = file.absolutePath, sourceName = "diagram.png")
            )))
        val other = addBank("同题 ID 的另一题库")
        QuizRepository.setActiveBank(context, bank.id)
        assertTrue(QuizRepository.startPracticeSession(1, emptySet(), randomize = false))
        assertTrue(QuizRepository.toggleCurrentPracticeFavorite(context))
        QuizRepository.toggleAnswer("B", false)
        assertFalse(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
        QuizRepository.completePracticeSession()
        assertTrue(QuizRepository.startPracticeSession(1, emptySet(), randomize = false))
        QuizRepository.toggleAnswer("A", false)
        assertTrue(QuizRepository.startExam(1, 30))
        QuizRepository.toggleExamAnswer("B", false)
        val practiceBefore = QuizRepository.practiceQuestions
        val practiceKey = QuizRepository.currentPracticeSessionKey()
        val practiceDrafts = QuizRepository.practiceDraftAnswers.toMap()
        val examBefore = QuizRepository.examQuestions
        val examAnswers = QuizRepository.examAnswers.toMap()
        val history = listOf("wrong_book", "favorite_questions", "study_records").associateWith { key ->
            requireNotNull(prefs.getString(key, null)).also { assertNotEquals("[]", it) }
        }

        val before = members(QuizRepository.exportBanksBackupZip(setOf(bank.id)))
        val (bankId, old) = sourceQuestion(before)
        assertEquals(bank.id, bankId)
        val path = old.getJSONArray("images").getJSONObject(0).getString("localPath")
        assertTrue(path.startsWith("assets/"))
        assertArrayEquals(imageBytes, before.getValue(path))
        val newStem = "核对分式 \$\\frac{a_1}{b^2}\$。"
        val fence = 96.toChar().toString().repeat(3)
        val newAnalysis = listOf(
            "\$\$", "\\begin{aligned}", "x_1 &= \\frac{1}{2} \\\\", "x_2 &= x_1^2", "\\end{aligned}", "\$\$", "",
            "| 测量项 | 数值 |", "| --- | --- |", "| A | 2 |", "",
            fence + "text", "  val sample = 1", fence
        ).joinToString("\n")
        val patch = revisionFile(replaceRevision(bankId, old.getString("id"),
            mapOf("question" to old.getString("question"), "analysis" to old.getString("analysis")),
            mapOf("question" to newStem, "analysis" to newAnalysis)))
        val storedBeforePreview = prefs.all.toMap()
        val reviewed = preview(patch)
        assertEquals(1, reviewed.pending)
        assertEquals(storedBeforePreview, prefs.all)
        assertEquals(1, QuizRepository.applyQuestionRevisions(context, reviewed).pending)
        val same = preview(patch)
        val storedAfter = prefs.all.toMap()
        assertEquals(1, same.skipped)
        assertEquals(0, QuizRepository.applyQuestionRevisions(context, same).pending)
        assertEquals(storedAfter, prefs.all)
        assertEquals(practiceBefore, QuizRepository.practiceQuestions)
        assertEquals(practiceKey, QuizRepository.currentPracticeSessionKey())
        assertEquals(practiceDrafts, QuizRepository.practiceDraftAnswers.toMap())
        assertEquals(examBefore, QuizRepository.examQuestions)
        assertEquals(examAnswers, QuizRepository.examAnswers.toMap())
        assertEquals(other, QuizRepository.banks.single { it.id == other.id })
        history.forEach { (key, value) -> assertEquals(value, prefs.getString(key, null)) }

        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val updated = QuizRepository.banks.single { it.id == bank.id }.questions.single()
        assertEquals(bank.questions.single().copy(question = newStem, analysis = newAnalysis), updated)
        val exported = members(QuizRepository.exportBanksBackupZip(setOf(bankId)))
        assertEquals(newStem, sourceQuestion(exported).second.getString("question"))
        assertEquals(newAnalysis, sourceQuestion(exported).second.getString("analysis"))
        assertArrayEquals(imageBytes, exported.getValue(path))
        assertArrayEquals(imageBytes, File(updated.images.single().localPath).readBytes())
        assertEquals(listOf(false, true), LatexSegmenter.split(newStem + "\n" + newAnalysis)
            .filterIsInstance<LatexSegment.Math>().map { it.display })
        assertTrue(QuizRepository.startWrongBookPractice(QuizRepository.wrongBook))
        assertEquals(bank.questions.single(), QuizRepository.currentPracticeQuestion())
        QuizRepository.toggleAnswer("A", false)
        assertTrue(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
        val full = QuizRepository.exportFullBackupZip()
        assertEquals(1, QuizRepository.previewBackupBytes(full).favoriteCount)
        assertTrue(QuizRepository.replaceContentFromBackupBytes(full).startsWith("已覆盖恢复"))
        assertArrayEquals(imageBytes, File(QuizRepository.banks.single { it.id == bank.id }.questions.single().images.single().localPath).readBytes())
    }

    @Test fun ordinarySelectedBankImportCreatesAnotherBankAndFullRestoreResetsSession() {
        val original = addBank()
        val selected = QuizRepository.exportBanksBackupZip(setOf(original.id))
        val full = QuizRepository.exportFullBackupZip()
        assertTrue(QuizRepository.importBackupBytes(context, "selected.zip", selected).startsWith("已导入"))
        assertEquals(original, QuizRepository.banks.single { it.id == original.id })
        assertNotEquals(original.id, QuizRepository.banks.last().id)
        assertTrue(QuizRepository.startPracticeSession(1, emptySet(), randomize = false))
        QuizRepository.toggleAnswer("B", false)
        assertFalse(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
        QuizRepository.completePracticeSession()
        assertTrue(QuizRepository.studyRecords.isNotEmpty())
        assertTrue(QuizRepository.startPracticeSession(1, emptySet(), randomize = false))
        assertTrue(QuizRepository.replaceContentFromBackupBytes(full).startsWith("已覆盖恢复"))
        assertTrue(QuizRepository.practiceQuestions.isEmpty())
        assertTrue(QuizRepository.studyRecords.isEmpty())
        assertEquals(original, QuizRepository.banks.single { it.id == original.id })
    }

    @Test fun mixedFieldsAdvanceOnlyFromBaselineAndAnyConflictBlocksTheBundle() {
        val a = addBank()
        val b = addBank("第二合成库")
        val first = a.questions.single()
        val second = b.questions.single()
        val bytes = revisionFile(
            replaceRevision(a.id, first.id, mapOf("question" to "不同的旧版本", "analysis" to first.analysis),
                mapOf("question" to first.question, "analysis" to "第一修订。")),
            replaceRevision(b.id, second.id, mapOf("analysis" to second.analysis), mapOf("analysis" to "第二修订。"))
        )
        val reviewed = preview(bytes)
        assertEquals(2, reviewed.pending)
        assertEquals(setOf(RevisionField.ANALYSIS), reviewed.rows.first().pendingFields)
        assertTrue(QuizRepository.updateQuestion(context, b.id, second.copy(analysis = "在预览后人工编辑。")))
        val before = prefs.all.toMap()
        assertThrows(IllegalArgumentException::class.java) { QuizRepository.applyQuestionRevisions(context, reviewed) }
        assertEquals(1, preview(bytes).conflicts)
        assertEquals(before, prefs.all)
        assertEquals(first, QuizRepository.banks.single { it.id == a.id }.questions.single())
        assertTrue(QuizRepository.updateQuestion(context, b.id, second))
        val reviewedAgain = preview(bytes)
        assertEquals(2, QuizRepository.applyQuestionRevisions(context, reviewedAgain).pending)
        val alreadyApplied = preview(bytes)
        assertEquals(2, alreadyApplied.skipped)
        assertTrue(QuizRepository.updateQuestion(context, b.id, second))
        assertThrows(IllegalArgumentException::class.java) { QuizRepository.applyQuestionRevisions(context, alreadyApplied) }
    }

    @Test fun invalidFieldsDuplicateTargetsAndLossyTextAreRejected() {
        val bank = addBank()
        val question = bank.questions.single()
        fun change(key: String, new: String) = replaceRevision(bank.id, question.id,
            mapOf(key to question.analysis), mapOf(key to new))
        val invalid = listOf(revisionFile(change("answer", "B")),
            revisionFile(change("analysis", "x"), change("analysis", "y")),
            revisionFile(change("analysis", "x").put("extra", "bad")),
            """{"format":"learning-os-quiz-changes","version":1,"version":1,"changes":[]}""".toByteArray(),
            revisionFile(change("analysis", "x").put("op", "add_question")))
        invalid.forEach { assertThrows(IllegalArgumentException::class.java) { preview(it) } }
        assertEquals(1, preview(revisionFile(change("analysis", "行一\r\n行二"))).conflicts)
        val missing = change("analysis", "x").put("questionId", "missing")
        assertEquals(1, preview(revisionFile(missing)).conflicts)
    }

    @Test fun failedCommitRestoresPreferencesAndLeavesEveryQuestionUntouched() {
        val first = addBank()
        val second = addBank("第二合成库")
        val reviewed = preview(revisionFile(*listOf(first, second).map { bank ->
            val question = bank.questions.single()
            replaceRevision(bank.id, question.id, mapOf("analysis" to question.analysis), mapOf("analysis" to "修订。"))
        }.toTypedArray()))
        val before = prefs.all.toMap()
        val original = QuizRepository.banks.toList()
        val failing = object : ContextWrapper(context) {
            var rejectOnce = true
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val actual = super.getSharedPreferences(name, mode)
                return object : SharedPreferences by actual {
                    override fun edit(): SharedPreferences.Editor {
                        val editor = actual.edit()
                        return object : SharedPreferences.Editor by editor {
                            override fun commit(): Boolean {
                                val success = editor.commit()
                                if (!rejectOnce) return success
                                rejectOnce = false
                                return false
                            }
                        }
                    }
                }
            }
        }
        assertThrows(IllegalStateException::class.java) { QuizRepository.applyQuestionRevisions(failing, reviewed) }
        assertEquals(original, QuizRepository.banks.toList())
        assertEquals(before, prefs.all)
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        assertEquals(original, QuizRepository.banks.toList())
    }
}
