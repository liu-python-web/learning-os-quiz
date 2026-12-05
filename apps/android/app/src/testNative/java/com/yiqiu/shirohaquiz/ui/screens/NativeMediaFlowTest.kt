package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.net.Uri
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.DecodeResult
import com.yiqiu.shirohaquiz.importer.parser.NativeImportPreview
import com.yiqiu.shirohaquiz.state.QuizRepository
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import com.yiqiu.shirohaquiz.ui.text.LatexSegment
import com.yiqiu.shirohaquiz.ui.text.LatexSegmenter
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class NativeMediaFlowTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun fixture(name: String) = requireNotNull(javaClass.getResourceAsStream("/media/$name")).use { it.readBytes() }
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val fields = listOf("stem", "option:A", "option:B", "answer", "analysis")

    @Before fun init() {
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
    }

    private fun pick(name: String, bytes: ByteArray = fixture(name)): DecodeResult {
        val file = File(context.cacheDir, name).apply { writeBytes(bytes) }
        return readImportedContent(context, Uri.fromFile(file), name)
    }

    private fun roundTrip(name: String, withPending: Boolean) {
        val content = (pick(name) as DecodeResult.Success).content
        val preview = NativeImportPreview.read(content.text, name, images = content.images).result
        val questions = preview.questions
        assertEquals(name + " " + questions.map { it.question to it.images.map { img -> img.field } }, fields, questions.first().images.map { it.field })
        assertEquals(listOf("A"), questions.first().answer)
        assertTrue(questions.first().analysis.isNotBlank())
        val all = reviewImages(questions, content.images)
        val updated = if (withPending) {
            assertEquals(2, questions.size)
            val unassigned = all.single { it.questionId == null }
            val moved = moveReviewImage(questions, unassigned, questions.last(), "analysis")
            assertEquals(questions.last().images.size + 1, moved.last().images.size)
            moved
        } else questions
        ReviewedImport("媒体回归", "", null, preview.copy(questions = updated)).confirm(context)
        val bank = QuizRepository.banks.last()
        val expected = sha(fixture("diagram.png"))
        val images = bank.questions.flatMap { it.images }
        assertTrue(images.all { it.sourceLocation.isNotBlank() && sha(File(it.localPath).readBytes()) == expected })
        val exported = QuizRepository.exportBanksBackupZip(setOf(bank.id))
        val reimport = (pick("roundtrip.zip", exported) as DecodeResult.Success).content
        val reparsed = NativeImportPreview.read(reimport.text, "roundtrip.zip", images = reimport.images).result
        assertEquals(fields, reparsed.questions.first().images.map { it.field })
        val backup = QuizRepository.exportFullBackupZip()
        for (bytes in listOf(exported, backup)) {
            var count = 0
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.name.startsWith("assets/")) { assertEquals(expected, sha(zip.readBytes())); count++ }
                }
            }
            assertTrue(count > 0)
        }
        assertTrue(QuizRepository.replaceContentFromBackupBytes(backup).startsWith("已覆盖恢复"))
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val restored = QuizRepository.banks.last().questions.flatMap { it.images }
        assertEquals(images.map { Triple(it.field, it.order, it.sourceLocation) }, restored.map { Triple(it.field, it.order, it.sourceLocation) })
        assertTrue(restored.all { sha(File(it.localPath).readBytes()) == expected })
    }

    @Test fun docx() = roundTrip("fields.docx", true)
    @Test fun xlsx() = roundTrip("cells.xlsx", true)
    @Test fun json() = roundTrip("inline.json", false)
    @Test fun zip() = roundTrip("bank.zip", false)

    @Test fun damagedArchivesMissingMediaAndUnsafeReferencesDoNotWrite() {
        val original = fixture("bank.zip")
        val banks = QuizRepository.banks.toList()
        assertTrue(pick("short.zip", original.copyOf(original.size - 10)) is DecodeResult.Failure)
        for (path in listOf("assets/missing.png", "/outside.png", "assets/../picture.png", "data:image/png;base64,YQ==")) {
            val text = """[{"type":"short","question":"核对题图","images":[{"localPath":"$path"}]}]"""
            val result = NativeImportPreview.read(text, "ref.json").result
            assertTrue(path, runCatching { ReviewedImport("保持旧库", "", null, result).confirm(context) }.isFailure)
        }
        assertEquals(banks, QuizRepository.banks.toList())
    }

    @Test fun selectedJudgeBackupKeepsAnswersImagesAndLearningHistoryAcrossReload() {
        val imagePath = "assets/diagram.png"
        val json = """{"kind":"shiroha_quiz_selected_banks","banks":[{"id":"judge-bank","name":"判断题样例","questions":[
            {"id":"yes","type":"judge","question":"铜可导电。","answer":true},
            {"id":"no","type":"judge","question":"橡胶是良导体。","options":[],"answer":["false"]},
            {"id":"custom","type":"judge","question":"请选择给定的判定。","options":{"fixed":"","opposite":"反向标记"},
             "answer":["fixed"],"images":[{"id":"diagram","localPath":"$imagePath","field":"option:fixed"}]},
            {"id":"unknown","type":"judge","question":"答案未标明。","answer":["待定"]}
        ]}]}"""
        val zip = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { out ->
                for ((name, bytes) in listOf("backup.json" to json.toByteArray(), imagePath to fixture("diagram.png"))) {
                    out.putNextEntry(ZipEntry(name))
                    out.write(bytes)
                    out.closeEntry()
                }
            }
        }.toByteArray()
        val imported = (pick("judge.zip", zip) as DecodeResult.Success).content
        val preview = NativeImportPreview.read(imported.text, "judge.zip", images = imported.images).result
        assertEquals(listOf("对", "错"), preview.questions[0].options.map { it.text })
        assertEquals(listOf("对", "错"), preview.questions[1].options.map { it.text })
        assertEquals(listOf("fixed", "opposite"), preview.questions[2].options.map { it.key })
        assertEquals(listOf("待定"), preview.questions[3].answer)
        assertTrue(QuizRepository.importBackupBytes(context, "judge.zip", zip).startsWith("已"))
        val bank = QuizRepository.banks.single { it.name == "判断题样例" }
        QuizRepository.setActiveBank(context, bank.id)
        assertTrue(QuizRepository.startPracticeSession(1, emptySet(), randomize = false))
        assertTrue(QuizRepository.toggleCurrentPracticeFavorite(context))
        QuizRepository.toggleAnswer("B", multiple = false)
        assertFalse(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
        QuizRepository.completePracticeSession()
        assertTrue(QuizRepository.startExam(4, 30))
        assertEquals(listOf("yes", "no", "custom", "unknown"), QuizRepository.examQuestions.map { it.id })
        listOf("A", "B", "fixed", "A").forEachIndexed { i, choice ->
            QuizRepository.jumpToExamQuestion(i)
            QuizRepository.toggleExamAnswer(choice, multiple = false)
        }
        QuizRepository.submitExam()
        assertEquals(listOf(true, true, true, false), QuizRepository.studyRecords.first().questionResults.map { it.correct })

        // Simulate the installed V0.3 preference format that omitted the judge choices.
        val prefs = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)
        val stored = JSONArray(prefs.getString("banks", "[]"))
        val oldQuestions = (0 until stored.length()).map { stored.getJSONObject(it) }
            .single { it.getString("id") == bank.id }.getJSONArray("questions")
        oldQuestions.getJSONObject(0).remove("options")
        oldQuestions.getJSONObject(1).remove("options")
        assertTrue(prefs.edit().putString("banks", stored.toString()).commit())
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val reloaded = QuizRepository.banks.single { it.id == bank.id }
        assertEquals(bank.questions.map { it.id to it.answer }, reloaded.questions.map { it.id to it.answer })
        assertEquals(listOf("对", "错"), reloaded.questions.first().options.map { it.text })
        assertTrue(QuizRepository.favoriteQuestions.any { it.question.id == "yes" })
        assertTrue(QuizRepository.wrongBook.any { it.question.id == "yes" })
        assertTrue(QuizRepository.studyRecords.any { record -> record.questionResults.any { it.question.id == "yes" } })
        val exported = QuizRepository.exportBanksBackupZip(setOf(bank.id))
        val roundTrip = (pick("judge-export.zip", exported) as DecodeResult.Success).content
        val questions = NativeImportPreview.read(roundTrip.text, "judge-export.zip", images = roundTrip.images).result.questions
        assertEquals(reloaded.questions.map { it.id to it.answer }, questions.map { it.id to it.answer })
        val image = questions[2].images.single()
        assertEquals("option:fixed", image.field)
        assertEquals(sha(fixture("diagram.png")), sha(File(image.localPath).readBytes()))
        assertTrue(QuizRepository.replaceContentFromBackupBytes(QuizRepository.exportFullBackupZip()).startsWith("已覆盖恢复"))
        assertTrue(QuizRepository.favoriteQuestions.any { it.question.id == "yes" })
        assertTrue(QuizRepository.wrongBook.any { it.question.id == "yes" })
    }

    @Test fun richTextInJsonAndZipPreservesEachFieldAndFormulaDelimiters() {
        val formatted = listOf(
            "溶液含 \$\\mathrm{SO_4^{2-}}\$。", "另起一行。", "",
            "\$\$", "\\sum_{i=1}^n i", "\$\$", "",
            "| 样本 | 数量 |", "| --- | --- |", "| A | 2 |", "",
            "```text", "  keep indentation \$x\$", "```"
        ).joinToString("\n")
        val rows = JSONArray()
            .put(JSONObject().put("id", "rich-choice").put("type", "single").put("number", "1")
                .put("question", formatted + "（A）").put("options", JSONArray(listOf(formatted, "第二选项")))
                .put("answer", "A").put("analysis", formatted))
            .put(JSONObject().put("id", "rich-short").put("type", "short").put("number", "2")
                .put("question", "写出参考式。").put("answer", formatted.replace("\n", "\r\n")))
        val json = JSONObject().put("name", "图文样例").put("questions", rows).toString()
        val zip = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { out ->
                out.putNextEntry(ZipEntry("backup.json"))
                out.write(json.toByteArray())
                out.closeEntry()
            }
        }.toByteArray()
        for ((name, bytes) in listOf("markup.json" to json.toByteArray(), "markup.zip" to zip)) {
            val content = (pick(name, bytes) as DecodeResult.Success).content
            val preview = NativeImportPreview.read(content.text, name, images = content.images).result
            val (choice, short) = preview.questions
            for (field in listOf(choice.question, choice.options.first().text, choice.analysis, short.answer.single())) {
                assertEquals(formatted, field)
                val math = LatexSegmenter.split(field).filterIsInstance<LatexSegment.Math>()
                assertEquals(listOf(false, true), math.map { it.display })
                assertEquals(listOf("\\mathrm{SO_4^{2-}}", "\\sum_{i=1}^n i"), math.map { it.latex.trim() })
            }
            ReviewedImport("图文样例", "", null, preview).confirm(context)
            val bank = QuizRepository.banks.last()
            assertEquals(formatted, bank.questions.last().answer.single())
            val restored = (pick("markup-export.zip", QuizRepository.exportBanksBackupZip(setOf(bank.id))) as DecodeResult.Success).content
            val roundTrip = NativeImportPreview.read(restored.text, "markup-export.zip", images = restored.images).result.questions
            assertEquals(bank.questions.map { it.copy(id = "") }, roundTrip.map { it.copy(id = "") })
        }
    }

    @Test fun locallyRasterizedPdfPagesKeepExactPixelsAndBytes() {
        for (n in 1..2) {
            val name = "page-$n.png"
            val content = (pick(name) as DecodeResult.Success).content
            val preview = NativeImportPreview.read(content.text, name, images = content.images).result
            ReviewedImport(name, "", null, preview).confirm(context)
            val image = QuizRepository.banks.last().questions.single().images.single()
            assertEquals(800, image.width)
            assertEquals(400, image.height)
            assertEquals(sha(fixture(name)), sha(File(image.localPath).readBytes()))
            val bitmap = android.graphics.BitmapFactory.decodeFile(image.localPath)
            assertEquals(if (n == 1) android.graphics.Color.BLUE else android.graphics.Color.RED, bitmap.getPixel(150, 280))
        }
    }
}
