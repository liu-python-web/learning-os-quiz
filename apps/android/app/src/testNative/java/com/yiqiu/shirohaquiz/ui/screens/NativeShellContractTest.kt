package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.WrongQuestionEntry
import com.yiqiu.shirohaquiz.state.WrongStatus
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class NativeShellContractTest {
    @get:Rule val ui = createComposeRule()
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun setup() {
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        QuizRepository.setPracticeAutoSubmitEnabled(context, false)
        QuizRepository.setPracticeAutoNextEnabled(context, false)
        QuizRepository.setPracticeReciteModeEnabled(context, false)
    }

    @Test fun fourRootsConnectToExistingScreensAndBankCanResumePracticeAcrossRestore() {
        val bank = installSample()
        val restore = StateRestorationTester(ui)
        restore.setContent { ShirohaQuizTheme(darkTheme = false) { ShirohaAppShell() } }
        for (tab in listOf("学习", "题库", "统计", "我的")) {
            ui.onNode(hasText(tab) and hasClickAction()).assertExists()
        }
        click("统计")
        ui.onNodeWithText("学习记录").assertExists()
        click("我的")
        ui.onNodeWithText("数据管理").assertExists()
        click("题库")
        ui.onNodeWithText("导入题库").assertExists()
        click(bank.name)
        ui.onNodeWithText("新开练习").assertExists()
        click("新开练习")
        ui.onNodeWithText("统计").assertDoesNotExist()
        ui.onNodeWithText("提交答案").assertIsDisplayed()
        ui.onNodeWithText("正确答案", substring = true).assertDoesNotExist()
        waitForImage("合成制图.png")
        waitForImage("合成电路.png")
        ui.onNodeWithContentDescription("参考图.png").assertDoesNotExist()
        click("对")
        restore.emulateSavedInstanceStateRestore()
        assertEquals(listOf("A"), QuizRepository.selectedAnswer)
        ui.onNodeWithText("提交答案").assertIsDisplayed()
        ui.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        val saved = requireNotNull(QuizRepository.practiceResumeInfo(bank.id))
        click("继续上次 · ${saved.done}/${saved.total}")
        assertEquals(listOf("A"), QuizRepository.selectedAnswer)
        click("提交答案")
        assertEquals(true, QuizRepository.practiceLastResult?.correct)
        waitForImage("参考图.png")
        click("收起解析")
        ui.onNodeWithText("展开解析").assertExists()
        ui.onNodeWithText("统计").assertDoesNotExist()
    }

    @Test fun flowHomeContinuesThePausedQuestionWithItsDraft() {
        val bank = installSample()
        ui.setContent { ShirohaQuizTheme(darkTheme = false) { ShirohaAppShell() } }
        click("题库")
        click(bank.name)
        click("新开练习")
        click("对")
        ui.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        ui.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        click("学习")
        ui.onNodeWithText("继续上次练习").assertIsDisplayed()
        click("继续上次练习")
        ui.onNodeWithText("提交答案").assertIsDisplayed()
        assertEquals(listOf("A"), QuizRepository.selectedAnswer)
    }

    @Test fun oneFullWindowWallpaperSurvivesNavigationAndPracticeIsIndependent() {
        val bank = installSample()
        val prefs = context.getSharedPreferences("learning_os_appearance", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("home_wallpaper", "CONTOUR").commit()
        ui.setContent { ShirohaQuizTheme(darkTheme = true) { ShirohaAppShell() } }
        val first = ui.onNodeWithTag("wallpaper:home").assertIsDisplayed().fetchSemanticsNode()
        val window = ui.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals(window, first.boundsInRoot)
        for (destination in listOf("统计", "我的", "题库", bank.name)) {
            click(destination)
            val wall = ui.onNodeWithTag("wallpaper:home").assertIsDisplayed().fetchSemanticsNode()
            assertEquals(first.id, wall.id)
            assertEquals(window, wall.boundsInRoot)
        }
        click("新开练习")
        ui.onNodeWithText("提交答案").assertIsDisplayed()
        ui.onNodeWithTag("wallpaper:home").assertDoesNotExist()
        ui.onNodeWithTag("wallpaper:practice").assertDoesNotExist()
        ui.runOnIdle { prefs.edit().putString("practice_wallpaper", "BLUEPRINT").commit() }
        ui.onNodeWithTag("wallpaper:practice").assertIsDisplayed()
        ui.onNodeWithTag("wallpaper:home").assertDoesNotExist()
        ui.runOnIdle { prefs.edit().putString("practice_wallpaper_opacity", "0").commit() }
        ui.onNodeWithTag("wallpaper:practice").assertDoesNotExist()
        ui.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        ui.onNodeWithTag("wallpaper:home").assertIsDisplayed()
        ui.runOnIdle { prefs.edit().clear().commit() }
    }

    @Test fun examFooterAndReturnKeepDraftAndUseExistingScore() {
        val bank = installSample()
        QuizRepository.setActiveBank(context, bank.id)
        assertTrue(QuizRepository.startExam(2, 30))
        ui.setContent { ShirohaQuizTheme(darkTheme = true) { ShirohaAppShell() } }
        click("继续模考")
        ui.onNodeWithText("交卷").assertIsDisplayed()
        ui.onNodeWithText("学习").assertDoesNotExist()
        click("错")
        ui.onNodeWithContentDescription("下一题").performSemanticsAction(SemanticsActions.OnClick)
        click("对")
        val before = QuizRepository.examAnswers.toMap()
        ui.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        click("继续模考")
        assertEquals(before, QuizRepository.examAnswers.toMap())
        assertEquals(1, QuizRepository.examIndex)
        click("交卷")
        assertTrue(QuizRepository.examFinished)
        assertEquals(1, QuizRepository.studyRecords.first().correct)
    }

    @Test fun importedPracticeFiltersIntersectAndRequireExplicitSessionReplacement() {
        val payload = """
            {"banks":[
              {"id":"filter-a","name":"合成目标库","questions":[
                {"id":"shared","type":"short","question":"合成计算题","category":"共用章节","answer":["42"],"tags":["源题型:计算题"]},
                {"id":"brief","type":"short","question":"计算这个值","category":"共用章节","answer":["1"]},
                {"id":"plain","type":"judge","question":"未分类判断","answer":["A"]},
                {"id":"other","type":"single","question":"第二章单选","category":"第二章","options":[{"key":"A","text":"甲"},{"key":"B","text":"乙"}],"answer":["A"]}
              ]},
              {"id":"filter-b","name":"合成另一库","questions":[
                {"id":"shared","type":"short","question":"另一库的同名章节计算题","category":"共用章节","answer":["99"],"tags":["源题型：计算题"]},
                {"id":"old","type":"judge","question":"旧会话判断","answer":["A"]},
                {"id":"draft","type":"judge","question":"旧会话草稿","answer":["A"]}
              ]}
            ]}
        """.trimIndent()
        assertEquals(2, QuizRepository.parseImportJsonPreview(payload)?.banks?.size)
        QuizRepository.importBackupBytes(context, "synth-filter.json", payload.toByteArray())
        val target = QuizRepository.banks.single { it.name == "合成目标库" }
        val other = QuizRepository.banks.single { it.name == "合成另一库" }
        assertEquals(listOf("源题型:计算题"), target.questions.first().tags)
        assertEquals(listOf("A", "B"), target.questions.last().options.map { it.key })
        assertTrue(QuizRepository.startPracticeSession(
            questionCount = 2,
            allowedTypes = setOf(QuestionType.JUDGE),
            sourceItems = QuizRepository.activePracticePoolSources(other),
            randomize = false
        ))
        QuizRepository.toggleAnswer("A", multiple = false)
        assertEquals(true, QuizRepository.submitPracticeQuestion()?.correct)
        QuizRepository.nextQuestion()
        QuizRepository.toggleAnswer("B", multiple = false)
        val restore = StateRestorationTester(ui)
        restore.setContent { ShirohaQuizTheme(darkTheme = false) { ShirohaAppShell() } }

        click("题库")
        click(target.name)
        click("分类刷题")
        ui.onNodeWithText("符合条件：4 题").assertExists()
        click("章节：全部")
        click("未分类")
        ui.onNodeWithText("符合条件：1 题").assertExists()
        click("题型：全部")
        click("计算题")
        ui.onNodeWithText("符合条件：0 题").assertExists()
        ui.onNodeWithText("开始分类练习").assertIsNotEnabled()
        click("清空筛选")
        click("章节：全部")
        click("共用章节")
        click("题型：全部")
        click("简答／未细分")
        ui.onNodeWithText("符合条件：1 题").assertExists()
        click("题型：简答／未细分")
        click("计算题")
        restore.emulateSavedInstanceStateRestore()
        ui.onNodeWithText("题型：计算题").assertExists()
        ui.onNodeWithText("章节：共用章节").assertExists()
        ui.onNodeWithText("符合条件：1 题").assertExists()

        click("开始分类练习")
        click("继续当前练习")
        assertEquals(other.id, QuizRepository.currentPracticeSourceBank()?.id)
        assertEquals(listOf("B"), QuizRepository.selectedAnswer)
        ui.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        click("分类刷题")
        ui.onNodeWithText("符合条件：1 题").assertExists()
        click("开始分类练习")
        click("确认开始新练习")
        assertEquals(target.id, QuizRepository.currentPracticeSourceBank()?.id)
        assertEquals(listOf("old"), QuizRepository.studyRecords.single { it.bankId == other.id }
            .questionResults.map { it.question.id })
        assertEquals(listOf("shared"), QuizRepository.practiceQuestions.map { it.id })
        assertEquals("合成计算题", QuizRepository.currentPracticeQuestion()?.question)
        assertEquals(QuestionType.SHORT, QuizRepository.currentPracticeQuestion()?.type)
        ui.runOnIdle {
            QuizRepository.updatePracticeTextAnswer("42")
            val result = QuizRepository.submitPracticeQuestion()
            assertEquals("42", result?.answerText)
            assertEquals(false, result?.autoScored)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun shortPracticeEnterKeepsNewlineUntilAnExplicitSubmitThenAllowsSelfAssessment() {
        QuizRepository.saveReviewedBank(context, "简答合成库", "测试分组", null, listOf(
            Question(id = "ui-short", type = QuestionType.SHORT, question = "请写出两个步骤", answer = listOf("合成参考"),
                analysis = "合成步骤解析", category = "合成章节")
        ))
        ui.setContent { ShirohaQuizTheme { ShirohaAppShell() } }
        click("题库")
        click("简答合成库")
        click("新开练习")
        ui.onNodeWithText("合成参考", substring = true).assertDoesNotExist()
        ui.onNodeWithText("我答对了").assertDoesNotExist()
        val editor = ui.onNode(hasSetTextAction())
        editor.performClick()
        editor.performTextInput("第一步")
        editor.performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf("第一步\n"), QuizRepository.selectedAnswer)
        editor.performTextInput("第二步")
        assertTrue(QuizRepository.practiceAnswerResults.isEmpty())
        ui.onNodeWithText("合成步骤解析").assertDoesNotExist()
        click("提交答案")
        assertEquals(listOf("第一步\n第二步"), QuizRepository.practiceAnswerResults.values.single().userAnswer)
        ui.onNodeWithText("合成参考", substring = true).assertExists()
        click("我答错了")
        assertEquals(false, QuizRepository.practiceAnswerResults.values.single().selfAssessment)
        assertEquals("ui-short", QuizRepository.wrongBook.single().question.id)
        click("我答对了")
        assertEquals(true, QuizRepository.practiceAnswerResults.values.single().selfAssessment)
        assertTrue(QuizRepository.wrongBook.isEmpty())
    }

    @Test fun wrongBookChapterFilterIsolatesIdenticalChaptersAndCanUseMissingBankSnapshots() {
        fun question(id: String, category: String) =
            Question(id = id, type = QuestionType.JUDGE, question = id, category = category, answer = listOf("A"))
        val first = question("合成甲题", "共有章节")
        QuizRepository.saveReviewedBank(context, "合成错题库", "测试分组", null, listOf(first))
        val bank = QuizRepository.banks.last()
        fun entry(bankId: String, bankName: String, q: Question, status: WrongStatus) =
            WrongQuestionEntry(bankId, bankName, q, listOf("B"), "练习", 1L, status = status.label)
        QuizRepository.setWrongBookSmartReviewEnabled(context, false)
        QuizRepository.setWrongBookAdvancedReviewSettingsEnabled(context, false)
        QuizRepository.wrongBook.addAll(listOf(
            entry(bank.id, bank.name, first, WrongStatus.NOT_MASTERED),
            entry("missing-bank", "旧库快照", question("合成乙题", "共有章节"), WrongStatus.NOT_MASTERED),
            entry(bank.id, bank.name, question("未分类历史题", ""), WrongStatus.MASTERED)
        ))
        val dueBefore = QuizRepository.wrongBookActiveCount()
        ui.setContent { ShirohaQuizTheme { WrongBookScreen(onBack = {}, onGoPractice = {}) } }
        click("章节：全部章节")
        click("未分类")
        ui.onNodeWithText("暂无可复习题目").assertExists()
        click("章节：未分类")
        click("共有章节 · 测试分组 · 合成错题库")
        click("刷错题")
        assertEquals(listOf(first.id), QuizRepository.practiceQuestions.map { it.id })
        assertEquals(bank.id, QuizRepository.currentPracticeSourceBank()?.id)
        ui.runOnIdle { QuizRepository.endPracticeSession() }
        click("章节：共有章节 · 测试分组 · 合成错题库")
        click("共有章节 · 旧库快照")
        click("刷错题")
        assertEquals(listOf("合成乙题"), QuizRepository.practiceQuestions.map { it.id })
        assertNull(QuizRepository.currentPracticeSourceBank())
        assertEquals(dueBefore, QuizRepository.wrongBookActiveCount())
        assertEquals(3, QuizRepository.wrongBook.size)
    }

    private fun waitForImage(name: String) =
        ui.waitUntil(10000) { ui.onAllNodesWithContentDescription(name).fetchSemanticsNodes().isNotEmpty() }

    private fun click(text: String) =
        ui.onNode(hasText(text) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)

    private fun installSample(): com.yiqiu.shirohaquiz.state.QuizBank {
        fun image(name: String, field: String, circuit: Boolean): QuestionImage {
            val file = File(context.filesDir, name)
            val bitmap = Bitmap.createBitmap(900, 300, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint().apply { color = if (circuit) Color.rgb(26, 100, 75) else Color.BLACK; strokeWidth = 3f }
            if (circuit) {
                canvas.drawLine(20f, 30f, 250f, 30f, paint)
                canvas.drawLine(250f, 30f, 250f, 190f, paint)
                canvas.drawCircle(250f, 190f, 20f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                canvas.drawRect(40f, 30f, 620f, 250f, paint)
                canvas.drawLine(40f, 272f, 620f, 272f, paint)
            }
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
            return QuestionImage(localPath = file.path, sourceName = name, field = field)
        }
        val fence = 96.toChar().toString().repeat(3)
        val markup = listOf("合成题一", "\$\$", "\\begin{aligned}", "x_1 = \\frac{1}{2} \\\\",
            "x_2 = x_1^2 \\\\", "x_3 = x_1 + x_2", "\\end{aligned}", "\$\$", "",
            "| 节点 | 度 |", "| --- | --- |", "| A | 2 |", "", fence + "kotlin", "val degree = edges.size", fence)
            .joinToString("\n")
        val questions = listOf(
            Question(id = "shell-1", type = QuestionType.JUDGE, question = markup, answer = listOf("A"), analysis = "合成解析",
                images = listOf(image("合成制图.png", "stem", false), image("合成电路.png", "option:A", true),
                    image("参考图.png", "answer", false))),
            Question(id = "shell-2", type = QuestionType.JUDGE, question = "合成题二", answer = listOf("A"))
        )
        QuizRepository.saveReviewedBank(context, "合成课程", "测试分组", null, questions)
        return QuizRepository.banks.last()
    }
}
