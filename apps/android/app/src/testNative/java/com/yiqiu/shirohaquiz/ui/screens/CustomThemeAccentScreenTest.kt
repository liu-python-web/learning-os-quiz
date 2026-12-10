package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.ThemeAccent
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import com.yiqiu.shirohaquiz.ui.theme.learningColorScheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class CustomThemeAccentScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test fun appearancePreviewsAndSynchronizesThePaletteBeforeApplyingTheSavedChoice() {
        val context: Context = RuntimeEnvironment.getApplication()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        QuizRepository.setThemeAccent(context, ThemeAccent.BRAND)
        val basePrimary = learningColorScheme(false, ThemeAccent.BRAND).primary
        var activePrimary = Color.Unspecified
        ui.setContent {
            ShirohaQuizTheme {
                val primary = MaterialTheme.colorScheme.primary
                SideEffect { activePrimary = primary }
                ShirohaAppShell()
            }
        }
        click("我的")
        click("外观偏好")
        click("主题色：品牌蓝")
        click("自定义")
        ui.onNodeWithText("按钮预览").assertExists()
        ui.onNodeWithText("选中预览").assertExists()
        val input = ui.onNode(hasSetTextAction() and hasText("色号"))
        input.performTextReplacement("#0F1")
        ui.onNodeWithText("保存主题色").assertIsNotEnabled()
        input.performTextReplacement("00FF00")
        ui.onNodeWithText("保存主题色").assertIsEnabled()
        val hue = ui.onNodeWithContentDescription("色相").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(120f, hue.current, .01f)
        ui.onNodeWithContentDescription("色板：横向调饱和度，纵向调明度").performTouchInput { click(center) }
        input.assertTextContains("#408040")
        assertEquals(ThemeAccent.BRAND, QuizRepository.themeAccent)
        assertEquals(basePrimary, activePrimary)
        click("取消")

        click("主题色：品牌蓝")
        click("自定义")
        input.assertTextContains("#4F7CFF")
        input.performTextReplacement("#010203")
        ui.onNodeWithContentDescription("返回").performClick()
        assertEquals(ThemeAccent.BRAND, QuizRepository.themeAccent)
        click("主题色：品牌蓝")
        click("自定义")
        input.assertTextContains("#4F7CFF")
        input.performTextReplacement("#E000A0")
        click("保存主题色")
        ui.waitUntil(10000) { QuizRepository.themeAccent == ThemeAccent.CUSTOM }
        ui.onNodeWithText("主题色：自定义").assertExists()
        assertEquals("#E000A0", QuizRepository.customThemeAccentHex)
        assertEquals(learningColorScheme(false, ThemeAccent.CUSTOM, "#E000A0").primary, activePrimary)

        click("主题色：自定义")
        click("墨青")
        ui.onNodeWithText("主题色：墨青").assertExists()
        click("主题色：墨青")
        click("自定义")
        input.assertTextContains("#E000A0")
    }

    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
}
