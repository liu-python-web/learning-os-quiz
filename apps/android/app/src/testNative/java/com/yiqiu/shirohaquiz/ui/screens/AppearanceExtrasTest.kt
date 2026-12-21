package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class AppearanceExtrasTest {
    @get:Rule val ui = createComposeRule()

    @Test fun dockPreviewAndLensControlsAreInteractive() {
        val prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("learning_os_appearance", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        ui.setContent {
            ShirohaQuizTheme {
                androidx.compose.runtime.CompositionLocalProvider(LocalLens provides lensStyle()) {
                    Column { LensSettings() }
                }
            }
        }
        ui.onNodeWithText("题库").performClick().assertIsSelected()
        ui.onNodeWithText("极致").performClick().assertIsSelected()
        ui.onNodeWithText("固定").performClick().assertIsSelected()
        ui.onNodeWithText("滑动").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        ui.runOnIdle {
            assertEquals("2", prefs.getString("lens", null))
            assertEquals("fixed", prefs.getString("dock", null))
            assertEquals("slide", prefs.getString("transition", null))
        }
    }

    @Test fun choosingAppearanceUpdatesTheObserverAndPersistsOnlyAppearanceChoices() {
        val prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("learning_os_appearance", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        var active = IconStyle.ORIGINAL
        ui.setContent {
            ShirohaQuizTheme {
                val style = rememberNavigationIconStyle()
                SideEffect { active = style }
                WallpaperHost(WallpaperSlot.HOME) {
                    Column { AppearanceExtraSettings() }
                }
            }
        }
        ui.onNodeWithText("全局壁纸：不使用").assertExists()
        ui.onNodeWithTag("wallpaper:home").assertDoesNotExist()
        ui.onNodeWithText("底部图标风格：原版").performClick()
        ui.onNodeWithText("线框蓝图").performClick()
        ui.runOnIdle { assertEquals(IconStyle.BLUEPRINT, active) }
        ui.onNodeWithText("全局壁纸：不使用").performClick()
        ui.onNodeWithText("暖白等高线").performClick()
        ui.onNodeWithText("全局壁纸：暖白等高线").assertExists()
        ui.onNodeWithTag("wallpaper:home").assertIsDisplayed()
        ui.onNodeWithText("普通练习壁纸：不使用").performClick()
        ui.onNodeWithText("深蓝蓝图").performClick()
        ui.onNodeWithText("全局壁纸：暖白等高线").assertExists()
        ui.onNodeWithText("普通练习壁纸：深蓝蓝图").assertExists()
        ui.onNodeWithText("普通练习壁纸不透明度：12%").assertExists()
        ui.runOnIdle {
            assertEquals("BLUEPRINT", prefs.getString("practice_wallpaper", null))
            assertEquals("CONTOUR", prefs.getString("home_wallpaper", null))
            assertEquals("BLUEPRINT", prefs.getString("navigation_icon_style", null))
            assertEquals(3, prefs.all.size)
        }
        ui.onNodeWithText("底部图标风格：线框蓝图").performClick()
        ui.onNodeWithText("原版").performClick()
        ui.runOnIdle { assertEquals(IconStyle.ORIGINAL, active) }
    }

    @Test fun selectingFlowMotionPersistsWithoutRewritingWallpaperChoice() {
        val prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("learning_os_appearance", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("home_wallpaper", "CONTOUR").commit()
        try {
            ui.setContent { ShirohaQuizTheme { Column { AppearanceExtraSettings() } } }
            ui.onNodeWithText("界面动效：标准").performClick()
            ui.onNodeWithText("简洁").performClick()
            ui.onNodeWithText("界面动效：简洁").assertExists()
            ui.runOnIdle {
                assertEquals("SIMPLE", prefs.getString("flow_motion_mode", null))
                assertEquals("CONTOUR", prefs.getString("home_wallpaper", null))
                assertEquals(2, prefs.all.size)
            }
        } finally {
            prefs.edit().clear().commit()
        }
    }

    @Test fun opacityDefaultsAndPracticeMaximumAreBounded() {
        assertEquals(20, WallpaperSlot.HOME.opacity("not a number"))
        assertEquals(12, WallpaperSlot.PRACTICE.opacity(""))
        assertEquals(30, WallpaperSlot.PRACTICE.opacity("100"))
        assertEquals(0, WallpaperSlot.PRACTICE.opacity("-1"))
    }

    @Test fun allFourDestinationsHaveDistinctVectorsInEveryNewStyle() {
        val tabs = listOf("Home", "BankList", "Records", "Me")
        assertTrue(tabs.all { IconStyle.ORIGINAL.icon(it) == null })
        val ids = IconStyle.entries.filterNot { it == IconStyle.ORIGINAL }
            .flatMap { style -> tabs.map { style.icon(it) } }
        assertFalse(ids.contains(null))
        assertEquals(12, ids.toSet().size)
    }
}
