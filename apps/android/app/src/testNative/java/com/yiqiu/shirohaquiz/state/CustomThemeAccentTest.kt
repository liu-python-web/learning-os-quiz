package com.yiqiu.shirohaquiz.state

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.learningColorScheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomThemeAccentTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)

    @Before fun clear() {
        prefs.edit().clear().commit()
        reload()
    }

    @Test fun oldAccentStillLoadsAndInvalidCustomPreferenceFallsBack() {
        prefs.edit().putString("theme_accent", "TEAL").commit()
        reload()
        assertEquals(ThemeAccent.TEAL, QuizRepository.themeAccent)
        assertNull(QuizRepository.customThemeAccentHex)
        prefs.edit().putString("theme_accent", "CUSTOM").putString("custom_theme_accent", "#00000000").commit()
        reload()
        assertEquals(ThemeAccent.BRAND, QuizRepository.themeAccent)
        assertNull(QuizRepository.customThemeAccentHex)
    }

    @Test fun onlySixHexDigitsPersistAndPresetsRetainSavedCustomSeed() = runBlocking {
        val old = prefs.all
        for (invalid in listOf("#abc", "#0F12XZ", "#12345678", "##123456", "99999", "１２３４５６")) {
            assertFalse(QuizRepository.setCustomThemeAccent(context, invalid))
            assertEquals(old, prefs.all)
        }
        assertTrue(QuizRepository.setCustomThemeAccent(context, " 00ffA7 "))
        assertEquals(setOf("theme_accent", "custom_theme_accent"), prefs.all.keys - old.keys)
        assertEquals(old, prefs.all.filterKeys { it in old.keys })
        reload()
        assertEquals(ThemeAccent.CUSTOM, QuizRepository.themeAccent)
        assertEquals("#00FFA7", QuizRepository.customThemeAccentHex)
        QuizRepository.setThemeAccent(context, ThemeAccent.PLUM)
        reload()
        assertEquals(ThemeAccent.PLUM, QuizRepository.themeAccent)
        assertEquals("#00FFA7", QuizRepository.customThemeAccentHex)
    }

    @Test fun extremeSeedsHaveReadableEmphasisAndKeepResultColors() {
        for (dark in listOf(false, true)) {
            ShirohaColors.isDarkMode = dark
            val brand = learningColorScheme(dark, ThemeAccent.BRAND)
            val correct = ShirohaColors.StateSuccess
            val wrong = ShirohaColors.StateDanger
            val primaries = mutableSetOf<Color>()
            for (seed in listOf("#FFFFFF", "#FEFFEE", "#000000", "#09051A", "#00FF00", "#0000FF", "#FF0000", "#FF00FE")) {
                val colors = learningColorScheme(dark, ThemeAccent.CUSTOM, seed)
                val contrasts = listOf(
                    colors.primary to colors.onPrimary,
                    colors.primary to colors.surface,
                    colors.primary to colors.background,
                    colors.primary to colors.surfaceVariant,
                    colors.primary to colors.surfaceContainerHighest,
                    colors.primary to if (dark) Color(0xFF1B2945) else Color(0xFFF7F9FD),
                    colors.primaryContainer to colors.onPrimaryContainer,
                    colors.secondaryContainer to colors.onSecondaryContainer,
                    colors.secondaryContainer to colors.surface
                )
                for ((fg, bg) in contrasts) {
                    assertTrue("$seed in dark=$dark: ${contrast(fg, bg)}", contrast(fg, bg) >= 4.5)
                }
                assertEquals(brand.error, colors.error)
                assertEquals(brand.onError, colors.onError)
                assertEquals(brand.surface, colors.surface)
                primaries += colors.primary
            }
            assertTrue(primaries.size > 3)
            assertEquals(correct, ShirohaColors.StateSuccess)
            assertEquals(wrong, ShirohaColors.StateDanger)
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val x = Color(a.toArgb()).luminance()
        val y = Color(b.toArgb()).luminance()
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }

    private fun reload() {
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
    }
}
