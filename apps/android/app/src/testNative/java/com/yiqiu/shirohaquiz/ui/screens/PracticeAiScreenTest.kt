package com.yiqiu.shirohaquiz.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.yiqiu.shirohaquiz.ai.LocalAiServer
import com.yiqiu.shirohaquiz.importer.parser.NativeImportPreview
import com.yiqiu.shirohaquiz.state.QuizRepository
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class PracticeAiScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test fun explicitHintAndDirectReviewStayWithTheirQuestion() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        val preview = NativeImportPreview.read(
            """[{"id":"ai-1","type":"judge","question":"同样的单位能直接比较。","answer":["A"],"analysis":"本地解析样本。"},
               {"id":"ai-2","type":"judge","question":"第二道题。","answer":["B"]}]""", "ai.json"
        ).result
        ReviewedImport("AI 测试样例", "", null, preview).confirm(context)
        assertTrue(QuizRepository.startPracticeSession(2, emptySet(), randomize = false))
        val markdownSource = "计算出 \\(x=\\frac{1}{2}\\)。\n\n再核对单位。"
        LocalAiServer(requestLimit = 2, reply = { index ->
            if (index == 0) """{"reply":"先核对单位。"}"""
            else org.json.JSONObject()
                .put("reply", "相同单位可以直接比。")
                .put("revisedAnalysis", markdownSource).toString()
        }).use { server ->
            ui.setContent { PracticeScreen() }
            ui.onNodeWithText("问 AI").assertDoesNotExist()
            assertNull(server.nextRequest(100))
            ui.runOnIdle { QuizRepository.setAiSingleQuestionAnalysisEnabled(context, true) }

            click("问 AI")
            ask("取消这次请求")
            click("取消")
            assertNull(server.nextRequest(100))
            assertEquals("ai-1", QuizRepository.currentPracticeQuestion()?.id)
            click("问 AI")
            ask("从哪里开始？")
            assertNull(server.nextRequest(100))
            click("确定发送")
            ui.onNodeWithText("请先在「我的 → AI 设置」填写接口地址、模型和所需的 API Key。").assertExists()
            assertNull(server.nextRequest(100))

            val manager = context.getSystemService(ConnectivityManager::class.java)!!
            ui.runOnIdle {
                assertTrue(QuizRepository.setAiInterfaceConfig(context, "测试", server.baseUrl, "", "fake-local"))
                shadowOf(manager).setDefaultNetworkActive(false)
            }
            click("确定发送")
            ui.onNodeWithText("当前离线，可继续答题。联网后再问 AI。").assertExists()
            assertNull(server.nextRequest(100))

            ui.runOnIdle { shadowOf(manager).setDefaultNetworkActive(true) }
            click("确定发送")
            val hint = requireNotNull(server.nextRequest()).payload
            assertEquals("single_question_hint", hint.getString("task"))
            assertFalse(hint.getJSONObject("question").has("answer"))
            assertFalse(hint.toString().contains("本地解析样本"))
            waitForText("先核对单位。")
            ui.runOnIdle { QuizRepository.goToPracticeQuestion(1) }
            ui.onNodeWithText("先核对单位。").assertDoesNotExist()
            ui.onNodeWithText("你的问题").assertDoesNotExist()
            ui.runOnIdle {
                QuizRepository.goToPracticeQuestion(0)
                QuizRepository.toggleAnswer("A", multiple = false)
                assertTrue(requireNotNull(QuizRepository.submitPracticeQuestion()).correct)
            }
            ui.onNodeWithText("先核对单位。").assertDoesNotExist()
            click("问 AI")
            ask("为什么可以比较？")
            assertNull(server.nextRequest(100))
            click("确定发送")
            val review = requireNotNull(server.nextRequest()).payload
            assertEquals("follow_up_single_question", review.getString("task"))
            assertFalse(review.has("initialAnalysis"))
            assertEquals(0, review.getJSONArray("conversation").length())
            assertEquals("本地解析样本。", review.getJSONObject("question").getString("analysis"))
            waitForText("相同单位可以直接比。")
            click("复制 AI 回复")
            ui.runOnIdle {
                val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
                assertEquals("相同单位可以直接比。", clip?.getItemAt(0)?.text?.toString())
                assertTrue(clip?.description?.hasMimeType("text/plain") == true)
            }
            click("选取原文")
            ui.onNodeWithText(markdownSource).assertExists()
            click("复制 AI 解析")
            ui.runOnIdle {
                val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
                assertEquals(markdownSource, clip?.getItemAt(0)?.text?.toString())
                assertTrue(clip?.description?.hasMimeType("text/plain") == true)
            }
            click("返回公式预览")
            assertEquals("ai-1", QuizRepository.currentPracticeQuestion()?.id)
            assertEquals(0, QuizRepository.practiceIndex)
            assertEquals("本地解析样本。", QuizRepository.banks.last().questions.first().analysis)
            assertEquals(listOf("A"), QuizRepository.banks.last().questions.first().answer)
            assertNull(server.nextRequest(100))
        }
    }

    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)

    private fun ask(text: String) =
        ui.onNode(hasText("你的问题") and hasSetTextAction())
            .performSemanticsAction(SemanticsActions.SetText) { setText -> setText(AnnotatedString(text)) }

    private fun waitForText(text: String) =
        ui.waitUntil(10000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}
