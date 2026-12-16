package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.ThemeAccent
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.theme.FlowMotionMode
import com.yiqiu.shirohaquiz.ui.theme.LocalInkDisplay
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
class InkDisplayTest {
    @get:Rule val ui = createComposeRule()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val appearance get() = context.getSharedPreferences("learning_os_appearance", Context.MODE_PRIVATE)
    private val settings get() = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)

    @Test fun legacyCompactAndOptInReaderRetireButPhoneInkAndOtherChoicesSurviveRestart() {
        settings.edit().clear()
            .putBoolean("compact_options_enabled", true)
            .putBoolean("screen_reader_assist_enabled", true)
            .putBoolean("phone_ink_annotations_enabled", true)
            .putString("option_font_size_mode", "large")
            .putString("theme_accent", "TEAL")
            .putBoolean("dark_theme_enabled", true).commit()
        repeat(2) {
            QuizRepository.resetForTesting()
            QuizRepository.init(context)
            assertFalse(settings.contains("compact_options_enabled"))
            assertFalse(settings.contains("screen_reader_assist_enabled"))
            assertTrue(QuizRepository.phoneInkAnnotationsEnabled)
            assertTrue(QuizRepository.darkThemeEnabled)
            assertEquals("large", QuizRepository.optionFontSizeMode)
            assertEquals(ThemeAccent.TEAL, QuizRepository.themeAccent)
        }
    }

    @Test fun inkOverridesThemesOnAllRootsAndRestoresDarkPaletteWallpaperAndMotion() {
        appearance.edit().clear().putString("home_wallpaper", "CONTOUR")
            .putString("practice_wallpaper", "HILLS").putString("flow_motion_mode", "IMMERSIVE").commit()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        QuizRepository.setThemeAccent(context, ThemeAccent.PLUM)
        QuizRepository.setDarkThemeEnabled(context, true)
        var paper = false
        var active = Color.Unspecified
        var motion = FlowMotionMode.STANDARD
        ui.setContent {
            ShirohaQuizTheme(QuizRepository.darkThemeEnabled) {
                val ink = LocalInkDisplay.current
                val primary = MaterialTheme.colorScheme.primary
                val effectiveMotion = rememberFlowMotion()
                SideEffect { paper = ink; active = primary; motion = effectiveMotion }
                ShirohaAppShell()
            }
        }
        click("我的")
        ui.onNodeWithText("标准导入格式").assertDoesNotExist()
        click("外观偏好")
        ui.onNodeWithText("手机批注入口").assertDoesNotExist()
        ui.onNodeWithText("紧凑选项模式").assertDoesNotExist()
        click("墨水屏模式")
        ui.onNodeWithText("主题色：梅紫").assertDoesNotExist()
        ui.runOnIdle {
            assertTrue(paper)
            assertEquals(Color.Black, active)
            assertEquals(FlowMotionMode.SIMPLE, motion)
            assertEquals("on", appearance.getString("ink_display", null))
            assertTrue(QuizRepository.darkThemeEnabled)
        }
        click("返回设置")
        click("刷题偏好")
        ui.onNodeWithText("读屏辅助优化").assertDoesNotExist()
        click("返回设置")
        listOf("学习", "题库", "统计", "我的").forEach { tab ->
            click(tab)
            ui.onNodeWithTag("wallpaper:home").assertDoesNotExist()
        }
        click("外观偏好")
        click("墨水屏模式")
        ui.onNodeWithTag("wallpaper:home").assertIsDisplayed()
        ui.runOnIdle {
            assertFalse(paper)
            assertEquals(learningColorScheme(true, ThemeAccent.PLUM).primary, active)
            assertEquals(FlowMotionMode.IMMERSIVE, motion)
            assertEquals("HILLS", appearance.getString("practice_wallpaper", null))
            assertEquals("CONTOUR", appearance.getString("home_wallpaper", null))
            assertEquals("IMMERSIVE", appearance.getString("flow_motion_mode", null))
        }
    }

    private fun click(text: String) =
        ui.onNode(hasText(text) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
}
