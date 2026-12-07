package com.yiqiu.shirohaquiz.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.ThemeAccent

private val LightColors = lightColorScheme(
    primary = Color(0xFF3457BE),
    onPrimary = Color.White,
    secondary = ShirohaColors.BrandSecondary,
    background = ShirohaColors.BgApp,
    onBackground = ShirohaColors.TextPrimary,
    surface = ShirohaColors.BgElevated,
    onSurface = ShirohaColors.TextPrimary,
    onSurfaceVariant = ShirohaColors.TextSecondary,
    outline = ShirohaColors.LineSoft
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF89A7FF),
    onPrimary = Color(0xFF0F172A),
    secondary = Color(0xFFB7C8FF),
    background = ShirohaColors.BgDeepFocus,
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF13203A),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFFB8C2D6),
    outline = Color(0x33D7DEEA)
)

internal fun learningColorScheme(dark: Boolean, accent: ThemeAccent): ColorScheme {
    val base = if (dark) DarkColors else LightColors
    return when (accent) {
        ThemeAccent.BRAND -> base
        ThemeAccent.TEAL -> if (dark) base.copy(
            primary = Color(0xFF80D9CB), secondary = Color(0xFFA6D5CF),
            secondaryContainer = Color(0xFF24483F), onSecondaryContainer = Color(0xFFDCF8EF)
        ) else base.copy(
            primary = Color(0xFF0D6559), secondary = Color(0xFF38655B),
            secondaryContainer = Color(0xFFD9F1E9), onSecondaryContainer = Color(0xFF153F37)
        )
        ThemeAccent.PLUM -> if (dark) base.copy(
            primary = Color(0xFFE9ADCE), secondary = Color(0xFFDDB7CC),
            secondaryContainer = Color(0xFF532E45), onSecondaryContainer = Color(0xFFFDE6F3)
        ) else base.copy(
            primary = Color(0xFF80406A), secondary = Color(0xFF784F68),
            secondaryContainer = Color(0xFFF4DFEE), onSecondaryContainer = Color(0xFF4E2441)
        )
    }
}

@Composable
fun ShirohaQuizTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    ShirohaColors.isDarkMode = darkTheme

    MaterialTheme(
        colorScheme = learningColorScheme(darkTheme, QuizRepository.themeAccent),
        typography = ShirohaTypography,
        content = content
    )
}
