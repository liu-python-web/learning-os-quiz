package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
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

    @Test fun choosingAppearanceUpdatesTheObserverAndPersistsOnlyAppearanceChoices() {
        val prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("learning_os_appearance", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        var active = IconStyle.ORIGINAL
        ui.setContent {
            ShirohaQuizTheme {
                val style = rememberNavigationIconStyle()
                SideEffect { active = style }
                Column {
                    AppearanceExtraSettings()
                    Box(Modifier.fillMaxSize()) {
                        PageWallpaper(WallpaperSlot.HOME, Modifier.matchParentSize())
                    }
                }
            }
        }
        ui.onNodeWithText("学习首页壁纸：不使用").assertExists()
        ui.onNodeWithText("底部图标风格：原版").performClick()
        ui.onNodeWithText("线框蓝图").performClick()
        ui.runOnIdle { assertEquals(IconStyle.BLUEPRINT, active) }
        ui.onNodeWithText("学习首页壁纸：不使用").performClick()
        ui.onNodeWithText("暖白等高线").performClick()
        ui.onNodeWithText("学习首页壁纸：暖白等高线").assertExists()
        ui.onNodeWithText("普通练习壁纸：不使用").performClick()
        ui.onNodeWithText("深蓝蓝图").performClick()
        ui.onNodeWithText("学习首页壁纸：暖白等高线").assertExists()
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
