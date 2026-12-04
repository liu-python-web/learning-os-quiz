package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor
import com.yiqiu.shirohaquiz.importer.model.ImportResult
import com.yiqiu.shirohaquiz.importer.parser.NativeImportPreview
import com.yiqiu.shirohaquiz.state.QuizRepository
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.nio.charset.Charset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class NativeImportFlowTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val json = """{"name":"自写样本","questions":[{"number":"1","id":"q","type":"short","question":"甲，乙：如何？","answer":["原文；答案"],"analysis":"解析（甲）"}]}"""
    private val prefs get() = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)

    @Before fun reset() {
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
    }

    private fun decode(bytes: ByteArray, file: String): QuestionImportAssetExtractor.ImportedContent {
        val picked = java.io.File(context.cacheDir, file).apply { writeBytes(bytes) }
        return (readImportedContent(context, android.net.Uri.fromFile(picked), file)
            as QuestionImportAssetExtractor.DecodeResult.Success).content
    }

    private fun preview(source: String, ext: String = "json"): ImportResult {
        val file = "sample.$ext"
        return NativeImportPreview.read(decode(source.toByteArray(), file).text, file).result
    }

    private fun save(result: ImportResult, target: String? = null) =
        ReviewedImport("自写样本", "验收", target, result).confirm(context)

    @Test fun utf8BomRoundTripPreservesChineseAndAnalysis() {
        val bytes = ("\uFEFF" + json).toByteArray()
        val original = bytes.copyOf()
        val content = decode(bytes, "sample.json")
        val preview = NativeImportPreview.read(content.text, "sample.json")
        assertEquals("自写样本", preview.name)
        save(preview.result)
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val q = QuizRepository.banks.last().questions.single()
        assertEquals("甲，乙：如何？", q.question)
        assertEquals("解析（甲）", q.analysis)
        assertEquals(listOf("原文；答案"), q.answer)
        assertArrayEquals(original, bytes)
    }

    @Test fun gbkRequiresPreviewAndKeepsOriginalBytes() {
        val bytes = json.toByteArray(Charset.forName("GBK"))
        val original = bytes.copyOf()
        val option = decode(bytes, "sample.json").choices.first { it.label.contains("GB18030") }
        assertEquals(json, option.text)
        save(NativeImportPreview.read(option.text, "sample.json").result)
        assertArrayEquals(original, bytes)
    }

    @Test fun fourByteGb18030SurvivesPreview() {
        val source = json.replace("如何", "𠀀")
        val bytes = source.toByteArray(Charset.forName("GB18030"))
        val candidate = decode(bytes, "sample.json").choices.first()
        assertEquals(source, candidate.text)
        assertTrue(NativeImportPreview.read(candidate.text, "sample.json").result.questions.single().question.contains("𠀀"))
    }

    @Test fun reversibleMojibakeHasSeparateOriginalAndRepair() {
        val mojibake = json.toByteArray().toString(Charsets.ISO_8859_1)
        val content = decode(mojibake.toByteArray(), "sample.json")
        assertEquals(mojibake, content.text)
        assertEquals(mojibake, content.choices.first().text)
        val repaired = content.choices.single { it.text == json }
        assertEquals("甲，乙：如何？", NativeImportPreview.read(repaired.text, "sample.json").result.questions.single().question)
    }

    @Test fun damagedTextAndScansCannotBecomeQuestions() {
        for ((bytes, name) in listOf("�".toByteArray() to "a.txt", byteArrayOf(0x81.toByte()) to "a.csv",
                "%PDF-1.7".toByteArray() to "a.pdf")) {
            assertTrue(QuestionImportAssetExtractor.decodeDetailed(context, bytes, name) is QuestionImportAssetExtractor.DecodeResult.Failure)
        }
    }

    @Test fun csvReportsPhysicalLinesDuplicatesGapsRestartsAndSubquestions() {
        val raw = "章节,题号,题干,答案,解析\r\n甲,1,\"原文，逗号,与\"\"引号\"\"\r\n第二行\",一,解析；甲\r\n甲,3,另题,二,\r\n" +
            "乙,1,新章,三,\r\n乙,1-1,子题,四,\r\n乙,,无编号,五,\r\n乙,1-1,子题,四,"
        val result = preview(raw, "csv")
        val audit = result.diagnostics.audit!!
        assertEquals(6, audit.recognized)
        assertEquals(1, audit.duplicates)
        assertEquals(0, audit.failed)
        assertEquals(1, audit.gaps.size)
        assertTrue(audit.gaps.single().contains("2–2"))
        assertTrue(audit.rows[1].location.contains("第 4 行"))
        assertEquals("原文，逗号,与\"引号\"\r\n第二行", result.questions.first().question)
        assertEquals("", result.questions[4].number)
        save(result)
        assertEquals(6, QuizRepository.banks.last().questions.size)
    }

    private fun assertHeaderRejected(csv: String, line: Int, vararg columns: Pair<Int, String>) {
        val before = prefs.all.toMap()
        val error = assertThrows(IllegalArgumentException::class.java) { preview(csv, "csv") }
        val message = error.message.orEmpty()
        assertTrue(message, message.contains("第 ${line} 行"))
        for ((column, label) in columns) {
            assertTrue(message, message.contains("第 ${column} 列「$label」"))
        }
        assertEquals(before, prefs.all)
    }

    @Test fun csvHeaderRejectsRepeatedAnswers() {
        assertHeaderRejected("题干,答案,答案\n选一项,甲,乙", 1, 2 to "答案", 3 to "答案")
    }

    @Test fun csvHeaderRejectsAnswerAliasesAfterMultilineRecord() {
        val csv = "题干,A,B,答案,备注\r\n\"第一行\r\n第二行\",甲,乙,A,\r\n问题,A,B,答案,Answer\r\n选择,甲,乙,A,B"
        assertHeaderRejected(csv, 4, 4 to "答案", 5 to "Answer")
    }

    @Test fun csvHeaderReportsStemAndAnswerConflictsTogether() {
        assertHeaderRejected("文件说明\n题干,Stem,答案,正确答案,题干\n甲题,乙题,A,B,丙题",
            2, 1 to "题干", 2 to "Stem", 5 to "题干", 3 to "答案", 4 to "正确答案")
    }

    @Test fun csvHeaderRejectsOtherRepeatedRolesAndOptionAliases() {
        for ((first, second) in listOf("编号" to "number", "类型" to "type", "分值" to "score",
                "章节" to "category", "解析" to "analysis", "选项" to "choices", "选项A" to "optionA")) {
            assertHeaderRejected("题干,答案,$first,$second\n甲题,甲,一,二", 1, 3 to first, 4 to second)
        }
    }

    @Test fun csvHeaderRejectsReorderedConflictingSection() {
        assertHeaderRejected("题干,答案,解析\n第一题,甲,说明文字\n答案,Answer,题干\n甲,乙,第二题",
            3, 1 to "答案", 2 to "Answer")
    }

    @Test fun csvHeaderAcceptsDistinctOptionsAndEquivalentSectionHeaders() {
        val result = preview("题干,选项A,optionB,C,answer,备注,备注\n选择甲乙,甲,乙,丙,AB,,\n" +
            "Stem,A,B,optionC,答案,备注,备注\n再选一次,一,二,三,C,,", "csv")
        save(result)
        // Header vocabulary in otherwise ordinary data cells is valid question content.
        assertEquals("术语辨析", preview("题干,A,B,C,答案\n术语辨析,题干,答案,答案,A", "csv").questions.single().question)
        val questions = QuizRepository.banks.last().questions
        assertEquals(listOf("选择甲乙", "再选一次"), questions.map { it.question })
        assertEquals(listOf("A", "B", "C"), questions.first().options.map { it.key })
        assertEquals(listOf(listOf("A", "B"), listOf("C")), questions.map { it.answer })
    }

    @Test fun issueReportUsesUtf8AndOnlyIncludesRepairRecordsFromCurrentPreview() {
        val before = prefs.all.toMap()
        val result = preview("题号,题干,答案\n1,保密正常题,甲\n3,,丙\n4,待修题,", "csv")
        val bytes = java.io.ByteArrayOutputStream()
        writeImportReport(bytes, result, null)
        val text = bytes.toByteArray().toString(Charsets.UTF_8)
        val report = org.json.JSONObject(text)
        assertFalse(text.contains("保密正常题"))
        val records = report.getJSONArray("records")
        assertEquals(2, records.length())
        assertEquals("3", records.getJSONObject(0).getString("number"))
        assertTrue(records.getJSONObject(0).getString("original").contains("丙"))
        assertEquals("待修题", records.getJSONObject(1).getJSONObject("questionFields").getString("question"))
        assertTrue(report.getJSONArray("gaps").getString(0).contains("2–2"))
        assertEquals(before, prefs.all)
    }

    @Test fun fileLevelFailureCanBeSavedWithoutCopyingTheInput() {
        val bytes = java.io.ByteArrayOutputStream()
        writeImportReport(bytes, null, "表头损坏")
        val report = org.json.JSONObject(bytes.toString("UTF-8"))
        assertEquals(0, report.getJSONArray("records").length())
        assertEquals("表头损坏", report.getString("structureError"))
        assertTrue(report.has("recovery"))
    }

    @Test fun invalidUtf8FollowingBomCannotFallBackToAnotherEncoding() {
        val bytes = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte(), 0xb0.toByte())
        assertTrue(QuestionImportAssetExtractor.decodeDetailed(context, bytes, "bad.txt")
            is QuestionImportAssetExtractor.DecodeResult.Failure)
    }

    @Test fun invalidRecordAndMalformedCsvNeverSavePartialBank() {
        val old = prefs.all.toMap()
        val result = preview("""[{"type":"short","question":"合法"},null,{"question":""}]""")
        assertEquals(2, result.diagnostics.audit!!.failed)
        assertTrue(runCatching { save(result) }.isFailure)
        val csv = preview("题干,答案\n第一题,甲\n,乙\n第三题,丙,多列", "csv")
        assertEquals(2, csv.diagnostics.audit!!.failed)
        assertTrue(runCatching { save(csv) }.isFailure)
        assertTrue(runCatching { preview("题干,答案\n\"未闭合,甲", "csv") }.exceptionOrNull()?.message.orEmpty().contains("2 行"))
        assertEquals(old, prefs.all)
    }

    @Test fun invalidOptionKeysAndAnswerAreActionableBeforeWrite() {
        val result = preview("""[{"number":"8","type":"single","question":"选择","options":[{"key":"A","text":"甲"},{"key":"A","text":"乙"}],"answer":["D"]}]""")
        assertTrue(result.warnings.any { it.message.contains("重复键") })
        assertTrue(result.warnings.any { it.message.contains("范围") })
        assertTrue(runCatching { save(result) }.isFailure)
    }

    @Test fun previewAndDismissLeaveOldLibraryUnchanged() {
        save(preview(json))
        val banks = QuizRepository.banks.toList()
        val snapshot = prefs.all.toMap()
        ReviewedImport("取消", "测试", null, preview(json))
        assertEquals(banks, QuizRepository.banks.toList())
        assertEquals(snapshot, prefs.all)
    }

    @Test fun failedDiskCommitRestoresAppAndPreferences() {
        save(preview(json))
        val snapshot = prefs.all.toMap()
        val old = QuizRepository.banks.toList()
        val failing = object : ContextWrapper(context) {
            var failNext = true
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val real = super.getSharedPreferences(name, mode)
                return object : SharedPreferences by real {
                    override fun edit(): SharedPreferences.Editor {
                        val e = real.edit()
                        return object : SharedPreferences.Editor by e {
                            override fun commit(): Boolean {
                                val ok = e.commit()
                                return if (failNext) { failNext = false; false } else ok
                            }
                        }
                    }
                }
            }
        }
        val pending = ReviewedImport("失败", "", old.last().id, preview(json))
        assertTrue(runCatching { pending.confirm(failing) }.isFailure)
        assertEquals(old, QuizRepository.banks.toList())
        assertEquals(snapshot, prefs.all)
    }

    @Test fun appendPreservesOldIdentityAndLearningKeys() {
        val imageBytes = android.util.Base64.decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jaxkAAAAASUVORK5CYII=", android.util.Base64.DEFAULT)
        val inline = android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP)
        val objective = """[{"id":"q","question":"选择甲","type":"single","options":["甲","乙"],"answer":["A"],"images":[{"id":"old","localPath":"data:image/png;base64,$inline"}]}]"""
        save(preview(objective))
        val bank = QuizRepository.banks.last()
        val saved = bank.questions.single()
        assertTrue(QuizRepository.startPracticeSession(1, setOf(saved.type), randomize = false))
        QuizRepository.toggleAnswer("B", false)
        assertFalse(QuizRepository.submitPracticeQuestion()!!.correct)
        QuizRepository.toggleCurrentPracticeFavorite(context)
        QuizRepository.completePracticeSession()
        val history = listOf("study_records", "wrong_book", "favorite_questions").associateWith { key ->
            prefs.getString(key, null).also { assertTrue(key, !it.isNullOrBlank() && it != "[]") }
        }
        assertTrue(QuizRepository.startPracticeSession(1, setOf(saved.type), randomize = false))
        QuizRepository.toggleAnswer("A", false)
        val sessionBefore = QuizRepository.currentPracticeSessionKey()
        val before = prefs.all.toMap()
        val staged = preview(objective)
        ReviewedImport("取消", "", bank.id, staged)
        assertEquals(before, prefs.all)
        assertArrayEquals(imageBytes, java.io.File(saved.images.single().localPath).readBytes())
        save(staged, bank.id)
        assertEquals(sessionBefore, QuizRepository.currentPracticeSessionKey())
        assertArrayEquals(imageBytes, java.io.File(saved.images.single().localPath).readBytes())
        val questions = QuizRepository.banks.last().questions
        assertEquals(saved, questions.first())
        assertNotEquals(saved.id, questions.last().id)
        history.forEach { (k, v) -> assertEquals(v, prefs.getString(k, null)) }
    }

    @Test fun inlineImagesWithCollidingIdsKeepDistinctBytes() {
        fun png(color: Int): ByteArray {
            val bmp = android.graphics.Bitmap.createBitmap(3, 3, android.graphics.Bitmap.Config.ARGB_8888)
            bmp.eraseColor(color)
            return java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        }
        val originals = listOf(png(android.graphics.Color.RED), png(android.graphics.Color.BLUE))
        val images = org.json.JSONArray()
        originals.forEach {
            images.put(org.json.JSONObject().put("id", "same").put("localPath",
                "data:image/png;base64," + android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP)))
        }
        val q = org.json.JSONObject().put("question", "图一与图二").put("type", "short").put("images", images)
        save(preview(org.json.JSONArray().put(q).toString()))
        val saved = QuizRepository.banks.last().questions.single().images
        assertNotEquals(saved[0].localPath, saved[1].localPath)
        saved.forEachIndexed { i, img -> assertArrayEquals(originals[i], java.io.File(img.localPath).readBytes()) }
    }

    @Test fun dualFileDisjointNumbersAreNotAssignedByPosition() {
        val question = "1. 选择一个颜色？\nA. 红色\nB. 蓝色"
        val result = NativeImportPreview.read(question, "q.txt", "9. B").result
        assertTrue(result.questions.single().answer.isEmpty())
        assertTrue(result.diagnostics.audit?.exact == false)
    }

    @Test fun textChildrenAndOutOfOrderNumbersStayDistinct() {
        val source = "1-1. 【简答题】简述甲？\n答案：甲\n1-2. 【简答题】简述乙？\n答案：乙"
        val result = preview(source, "txt")
        assertEquals(listOf("1-1", "1-2"), result.questions.map { it.number })
        assertEquals(0, result.diagnostics.audit!!.failed)
        save(result)
        val unordered = preview("题号,题干,答案\n1,甲题,甲\n3,丙题,丙\n2,乙题,乙", "csv")
        assertTrue(unordered.diagnostics.audit!!.gaps.isEmpty())
    }

    @Test fun csvWithInvalidMixedAnswerCannotSilentlySaveSubset() {
        val r = preview("题号,题干,A,B,答案\n1,选出正确项,甲,乙,\"A,Z\"", "csv")
        assertEquals(listOf("A,Z"), r.questions.single().answer)
        assertTrue(runCatching { save(r) }.isFailure)
    }

    @Test fun dualCsvAmbiguousRepeatedNumbersStayUnanswered() {
        val source = "章节,题号,题干,A,B\n甲,1,选甲,甲,乙\n乙,1,选乙,甲,乙"
        val r = NativeImportPreview.read(source, "questions.csv", "1. B").result
        assertEquals(2, r.questions.size)
        assertTrue(r.questions.all { it.answer.isEmpty() })
        assertTrue(r.warnings.any { it.message.contains("匹配") })
    }

    @Test fun officeDocumentsReachPreviewAndDisk() {
        fun office(part: String, xml: String, ext: String): ImportResult {
            val bytes = java.io.ByteArrayOutputStream()
            java.util.zip.ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry(part))
                zip.write(xml.toByteArray())
                zip.closeEntry()
            }
            val content = decode(bytes.toByteArray(), "sample.$ext")
            return NativeImportPreview.read(content.text, "sample.$ext", images = content.images).result
        }
        val doc = office("word/document.xml", "<w:document><w:body><w:p><w:r><w:t>1. 【简答题】简述甲？</w:t></w:r></w:p><w:p><w:r><w:t>答案：乙</w:t></w:r></w:p></w:body></w:document>", "docx")
        val cells = listOf(listOf("题干", "答案"), listOf("表格题", "乙")).mapIndexed { i, row ->
            "<row r=\"${i + 1}\">" + row.mapIndexed { j, cell ->
                "<c r=\"${'A' + j}${i + 1}\" t=\"inlineStr\"><is><t>$cell</t></is></c>"
            }.joinToString("") + "</row>"
        }.joinToString("")
        val sheet = office("xl/worksheets/sheet1.xml", "<worksheet><sheetData>$cells</sheetData></worksheet>", "xlsx")
        for (r in listOf(doc, sheet)) {
            assertEquals(listOf("乙"), r.questions.single().answer)
            save(r)
        }
    }

    @Test fun missingImageReferenceIsVisibleInPreview() {
        val result = preview("""[{"question":"题图题","type":"short","images":[{"localPath":"assets/absent.png"}]}]""")
        assertTrue(result.warnings.any { it.message.contains("图片引用") })
        assertEquals("assets/absent.png", result.questions.single().images.single().localPath)
    }
}
