package com.yiqiu.shirohaquiz.state

import android.content.Context
import android.graphics.Bitmap
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.knowledge.KnowledgeFormat
import com.yiqiu.shirohaquiz.knowledge.KnowledgeNotebook
import com.yiqiu.shirohaquiz.security.TestKeystoreRule
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LocalFullBackupTest {
    @get:Rule val keystore = TestKeystoreRule()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val repo = QuizRepository
    private val notebook get() = KnowledgeNotebook(context)

    @Before fun setup() {
        repo.resetForTesting()
        repo.init(context)
        repo.clearAllLocalData(context)
        assertTrue(notebook.replaceBackupStorageValue(null))
        repo.setPracticeReciteModeEnabled(context, false)
    }
    @After fun teardown() = repo.resetForTesting()

    @Test fun fullLocalZipCarriesNotesImagesSessionAndHistoryAndCanReopenOnCleanTarget() {
        val local = File(context.filesDir, "source-figure.png")
        Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xff4c658f.toInt())
            local.outputStream().use { assertTrue(compress(Bitmap.CompressFormat.PNG, 100, it)) }
            recycle()
        }
        val imageBytes = local.readBytes()
        val questions = List(3) { i -> Question(
            id = "portable-$i", question = "合成题 $i", type = QuestionType.SINGLE, category = "第一章",
            options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("A"),
            images = if (i == 0) listOf(QuestionImage(id = "figure", localPath = local.absolutePath, sourceName = "题图.png"))
                else emptyList()
        ) }
        repo.importBank(context, "便携题库", questions)
        val bank = repo.banks.single()
        val note = notebook.save(null, KnowledgeFormat.draft(bank, bank.questions[0], "Markdown 笔记", ai = true))
        val types = setOf(QuestionType.SINGLE)
        assertTrue(repo.startPracticeSession(1, types, randomize = false))
        repo.toggleAnswer("B", multiple = false)
        assertEquals(false, repo.submitPracticeQuestion()?.correct)
        repo.toggleCurrentPracticeFavorite(context)
        repo.completePracticeSession()
        assertTrue(repo.startPracticeSession(
            questionCount = 3, allowedTypes = types, randomize = false,
            checkpointChapter = "第一章", sessionScopeType = QuizRepository.PRACTICE_SCOPE_BANK
        ))
        repo.toggleAnswer("A", multiple = false)
        assertEquals(true, repo.submitPracticeQuestion()?.correct)
        repo.nextQuestion()
        repo.toggleAnswer("B", multiple = false)
        assertTrue(repo.pauseCurrentBankPractice())
        val oldCount = repo.studyRecords.size
        val archive = repo.prepareLocalFullBackupZip()()
        val preview = repo.previewBackupBytes(archive)
        assertEquals(3, preview.questionCount)
        assertEquals(1, preview.assetCount)
        assertEquals(1, preview.noteCount)
        assertEquals(1, preview.checkpointCount)
        assertEquals(oldCount, preview.recordCount)
        assertFalse(repo.exportFullBackupJson().contains("\"localLearning\""))
        assertTrue(repo.importBackupBytes(context, "full.zip", archive).contains("从本地完整备份恢复"))
        assertEquals(1, repo.banks.size)

        repo.clearAllLocalData(context)
        assertTrue(notebook.replaceBackupStorageValue(null))
        assertTrue(!local.exists() || local.delete())
        val restore = repo.replaceContentFromBackupBytes(archive)
        assertTrue(restore, restore.startsWith("已覆盖恢复"))
        repo.resetForTesting()
        repo.init(context)

        assertEquals(note, notebook.read().single())
        assertEquals(bank.questions[0].id, notebook.read().single().source?.resolve(repo.banks)?.id)
        assertTrue(imageBytes.contentEquals(File(repo.banks.single().questions[0].images.single().localPath).readBytes()))
        assertEquals(1, repo.wrongBook.single().wrongCount)
        assertEquals(1, repo.favoriteQuestions.size)
        assertEquals(oldCount, repo.studyRecords.size)
        assertTrue(repo.resumeBankPractice(bank.id, "第一章"))
        assertEquals(1, repo.practiceIndex)
        assertEquals(listOf("B"), repo.selectedAnswer)
        val snapshotImage = repo.practiceAnswerResults.values.single().question.images.single()
        assertTrue(imageBytes.contentEquals(File(snapshotImage.localPath).readBytes()))
    }

    @Test fun unknownLearningExtensionIsRejectedWithoutDeletingLocalNotes() {
        val note = notebook.save(null, requireNotNull(KnowledgeFormat.point("通识", "第一章", "原有笔记", "备份不能覆盖这条记录")))
        val invalid = JSONObject().put("kind", "shiroha_quiz_full_backup")
            .put("banks", org.json.JSONArray()).put("localLearning", JSONObject().put("version", 999))
            .toString().toByteArray()
        assertTrue(repo.replaceContentFromBackupBytes(invalid).startsWith("恢复失败"))
        assertEquals(note, notebook.read().single())
    }
}
