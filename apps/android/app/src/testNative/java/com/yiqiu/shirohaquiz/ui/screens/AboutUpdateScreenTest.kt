package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AboutUpdateScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test fun updateEntryDoesNotOfferInstallationBeforeSelectingAnApk() {
        ui.setContent { ShirohaQuizTheme(darkTheme = false) { AboutScreen({}) } }
        ui.onNodeWithText("检查更新").assertIsDisplayed()
        ui.onNodeWithText("前往安装").assertDoesNotExist()
    }
}
