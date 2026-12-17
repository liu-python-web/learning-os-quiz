package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AboutUpdateScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test fun updateButtonOpensLocalPickerSetupWithoutStartingAnInstall() {
        ui.setContent { AboutScreen({}) }
        ui.onNodeWithText("检查更新").assertIsDisplayed().performClick()
        ui.onNodeWithText("当前版本：", substring = true).assertIsDisplayed()
        ui.onNodeWithText("尚未配置在线更新源。", substring = true).assertIsDisplayed()
        ui.onNodeWithText("选择 APK").assertIsDisplayed()
        ui.onNodeWithText("前往安装").assertDoesNotExist()
        ui.onNodeWithText("关闭").performClick()
        ui.onNodeWithText("选择 APK").assertDoesNotExist()
    }
}
