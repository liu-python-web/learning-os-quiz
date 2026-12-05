package com.yiqiu.shirohaquiz.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.replaceRevision
import com.yiqiu.shirohaquiz.state.revisionFile
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NativeImportScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test fun pickParseAndSaveIssueReportFromImportScreen() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val source = File(context.cacheDir, "demo.csv").apply { writeText("题干,答案\n完整题,甲\n缺列") }
        val output = File(context.cacheDir, "issues.json")
        val actions = mutableListOf<String>()
        val owner = picker(context, source, output, actions)
        val draft = ImportSourceDraft()
        ui.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                ImportScreen(draft, {}, {}, {})
            }
        }
        ui.onNode(hasText("选择题库文件") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        ui.waitUntil(10000) { draft.rawText.value == source.readText() }
        ui.onNodeWithText("开始解析").performSemanticsAction(SemanticsActions.OnClick)
        ui.waitUntil(10000) { ui.onAllNodesWithText("另存异常报告").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("另存异常报告").performSemanticsAction(SemanticsActions.OnClick)
        ui.waitUntil(10000) { output.isFile && runCatching { JSONObject(output.readText()) }.isSuccess }
        assertEquals(listOf(Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_CREATE_DOCUMENT), actions)
        assertEquals(1, JSONObject(output.readText()).getJSONArray("records").length())
        assertFalse(output.readText().contains("完整题"))
    }

    private fun picker(context: Context, source: File, output: File, actions: MutableList<String>): ActivityResultRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                                              input: I, options: ActivityOptionsCompat?) {
                    val action = contract.createIntent(context, input).action!!
                    actions += action
                    val file = when (action) {
                        Intent.ACTION_OPEN_DOCUMENT -> source
                        Intent.ACTION_CREATE_DOCUMENT -> output
                        else -> error(action)
                    }
                    dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
                }
            }
        }

    @Test fun importReviewPracticeAndInspectImageInRecord() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val file = File(context.cacheDir, "bank.zip").apply {
            writeBytes(requireNotNull(NativeImportScreenTest::class.java.getResourceAsStream("/media/bank.zip")).use { it.readBytes() })
        }
        val draft = ImportSourceDraft()
        val route = mutableStateOf("import")
        val owner = picker(context, file, file, mutableListOf())
        ui.setContent {
            when (route.value) {
                "import" -> CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    ImportScreen(draft, {
                        check(QuizRepository.startPracticeSession(1, emptySet(), randomize = false))
                        route.value = "practice"
                    }, {}, {})
                }
                "practice" -> PracticeScreen()
                else -> RecordDetailScreen(QuizRepository.studyRecords.first().id) {}
            }
        }
        fun click(label: String) = ui.onNode(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        click("选择题库文件")
        ui.waitUntil(10000) { draft.rawText.value.isNotEmpty() }
        click("开始解析")
        ui.waitUntil(10000) { ui.onAllNodesWithText("移至解析").fetchSemanticsNodes().isNotEmpty() }
        click("移至解析")
        click("保存新题库")
        click("确认保存")
        ui.waitUntil(10000) { route.value == "practice" }
        ui.onNodeWithText("R = 2").assertExists()
        ui.onNodeWithText("端点").assertExists()
        ui.waitUntil(10000) { ui.onAllNodesWithContentDescription("diagram.png").fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodesWithContentDescription("diagram.png")[0].performSemanticsAction(SemanticsActions.OnClick)
        click("关闭大图")
        ui.runOnIdle {
            QuizRepository.toggleAnswer("A", false)
            check(QuizRepository.submitPracticeQuestion() != null)
        }
        ui.runOnIdle {
            QuizRepository.completePracticeSession()
            route.value = "record"
        }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("R = 2"))
        ui.onNodeWithText("R = 2").assertExists()
        ui.onNodeWithText("比较两端的电压。", substring = true).assertExists()
        assertEquals(2, QuizRepository.studyRecords.first().questionResults.single().question.images.count { it.field == "analysis" })
    }

    @Test fun judgeWithoutOptionsShowsBothChoicesInPracticeAndExam() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val preview = com.yiqiu.shirohaquiz.importer.parser.NativeImportPreview.read(
            """[{"id":"judge-ui","type":"judge","question":"干冰是固态二氧化碳。","answer":["True"]}]""", "judge.json"
        ).result
        ReviewedImport("判断题样例", "", null, preview).confirm(context)
        QuizRepository.setPracticeAutoSubmitEnabled(context, false)
        assertTrue(QuizRepository.startPracticeSession(1, emptySet(), randomize = false))
        val exam = mutableStateOf(false)
        ui.setContent {
            if (exam.value) ExamScreen({}, {}, {}) else PracticeScreen()
        }
        fun choose(label: String) {
            ui.onNodeWithText("对").assertExists()
            ui.onNodeWithText("错").assertExists()
            ui.onNode(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        }
        choose("对")
        ui.runOnIdle {
            assertTrue(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
            assertTrue(QuizRepository.startExam(1, 30))
            exam.value = true
        }
        choose("错")
        ui.runOnIdle {
            assertEquals(listOf("B"), QuizRepository.examAnswers["judge-ui"])
            QuizRepository.submitExam()
            assertEquals(false, QuizRepository.studyRecords.first().questionResults.single().correct)
        }
    }

    @Test fun revisionPickerCancelKeepsQuestion() = checkRevisionPicker(apply = false)

    @Test fun revisionPickerWritesOnlyAfterConfirmation() = checkRevisionPicker(apply = true)

    private fun checkRevisionPicker(apply: Boolean) {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val input = com.yiqiu.shirohaquiz.importer.parser.NativeImportPreview.read(
            """[{"id":"q-ui","type":"judge","question":"需要确认的原文。","answer":["A"],"analysis":"旧解析。"}]""",
            "sample.json"
        ).result
        ReviewedImport("修订样例", "", null, input).confirm(context)
        val bank = QuizRepository.banks.last()
        val original = bank.questions.single()
        val source = File(context.cacheDir, "revision.json").apply {
            writeBytes(revisionFile(replaceRevision(bank.id, original.id,
                mapOf("question" to original.question, "analysis" to original.analysis),
                mapOf("question" to "经复核的题干。", "analysis" to "经复核的解析。"))))
        }
        val actions = mutableListOf<String>()
        val owner = picker(context, source, source, actions)
        ui.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) { DataManagementScreen({}, {}) }
        }
        ui.onNodeWithText("导入修订").performSemanticsAction(SemanticsActions.OnClick)
        ui.waitUntil(10000) { ui.onAllNodesWithText("确认应用修订").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("待更新 1 题 · 已是目标 0 题 · 冲突 0 题").assertExists()
        assertEquals(original, QuizRepository.banks.last().questions.single())
        assertEquals(listOf(Intent.ACTION_OPEN_DOCUMENT), actions)
        ui.onNodeWithText(if (apply) "确认应用修订" else "取消").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            if (apply) original.copy(question = "经复核的题干。", analysis = "经复核的解析。") else original,
            QuizRepository.banks.last().questions.single()
        )
    }

    @Test fun fullBackupPickerCancelPreservesCurrentBanks() = checkFullBackupPicker(restore = false)

    @Test fun fullBackupPickerRestoresStoredImageAfterConfirmation() = checkFullBackupPicker(restore = true)

    private fun checkFullBackupPicker(restore: Boolean) {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val json = requireNotNull(javaClass.getResourceAsStream("/media/inline.json")).bufferedReader().use { it.readText() }
        val preview = com.yiqiu.shirohaquiz.importer.parser.NativeImportPreview.read(json, "inline.json").result
        ReviewedImport("原库", "", null, preview).confirm(context)
        val original = QuizRepository.banks.last()
        val file = File(context.cacheDir, "full.zip").apply { writeBytes(QuizRepository.exportFullBackupZip()) }
        ReviewedImport("后来添加", "", null, preview).confirm(context)
        val before = QuizRepository.banks.toList()
        val owner = picker(context, file, file, mutableListOf())
        ui.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) { DataManagementScreen({}, {}) }
        }
        ui.onNodeWithText("从本地完整备份恢复").performSemanticsAction(SemanticsActions.OnClick)
        ui.waitUntil(10000) { ui.onAllNodesWithText("确认覆盖恢复").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(before, QuizRepository.banks.toList())
        if (!restore) {
            ui.onNodeWithText("取消").performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(before, QuizRepository.banks.toList())
            return
        }
        ui.onNodeWithText("确认覆盖恢复").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(original.id, QuizRepository.banks.last().id)
        val restored = QuizRepository.banks.last().questions.single().images
        val png = requireNotNull(javaClass.getResourceAsStream("/media/diagram.png")).use { it.readBytes() }
        assertEquals(5, restored.size)
        assertTrue(restored.all { File(it.localPath).readBytes().contentEquals(png) })
    }
}
