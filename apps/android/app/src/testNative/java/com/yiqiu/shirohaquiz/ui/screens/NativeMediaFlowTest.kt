package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.net.Uri
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.DecodeResult
import com.yiqiu.shirohaquiz.importer.parser.NativeImportPreview
import com.yiqiu.shirohaquiz.state.QuizRepository
import java.io.File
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
