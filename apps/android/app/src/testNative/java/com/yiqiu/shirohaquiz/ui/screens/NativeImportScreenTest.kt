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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import com.yiqiu.shirohaquiz.state.QuizRepository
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
        val owner = object : ActivityResultRegistryOwner {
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
}
