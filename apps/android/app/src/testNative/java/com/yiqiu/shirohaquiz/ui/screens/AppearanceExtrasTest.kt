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
                    HomeWallpaperBanner()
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
        ui.runOnIdle {
            assertEquals("CONTOUR", prefs.getString("home_wallpaper", null))
            assertEquals("BLUEPRINT", prefs.getString("navigation_icon_style", null))
            assertEquals(2, prefs.all.size)
        }
        ui.onNodeWithText("底部图标风格：线框蓝图").performClick()
        ui.onNodeWithText("原版").performClick()
        ui.runOnIdle { assertEquals(IconStyle.ORIGINAL, active) }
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
