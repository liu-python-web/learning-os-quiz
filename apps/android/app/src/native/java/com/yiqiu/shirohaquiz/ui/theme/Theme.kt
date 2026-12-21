package com.yiqiu.shirohaquiz.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.yiqiu.shirohaquiz.ui.screens.rememberInkDisplayEnabled
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.ThemeAccent
import com.yiqiu.shirohaquiz.state.normalizeThemeAccentHex

/** Paper is a display override, never a replacement for the user's color preferences. */
internal val LocalInkDisplay = staticCompositionLocalOf { false }

internal val InkColors = lightColorScheme(
    primary = Color.Black, onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E2E2), onPrimaryContainer = Color.Black,
    inversePrimary = Color.White,
    secondary = Color(0xFF202020), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4D4D4), onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF363636), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEAEAEA), onTertiaryContainer = Color.Black,
    background = Color.White, onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black,
    surfaceVariant = Color(0xFFF4F4F4), onSurfaceVariant = Color(0xFF292929),
    surfaceTint = Color.Transparent, inverseSurface = Color(0xFF202020), inverseOnSurface = Color.White,
    surfaceDim = Color(0xFFEBEBEB), surfaceBright = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF7F7F7),
    surfaceContainerHighest = Color(0xFFF0F0F0),
    error = Color.Black, onError = Color.White,
    errorContainer = Color(0xFFDADADA), onErrorContainer = Color.Black,
    outline = Color(0xFF505050), outlineVariant = Color(0xFF757575), scrim = Color.Black
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1264D8),
    onPrimary = Color.White,
    secondary = ShirohaColors.BrandSecondary,
    background = ShirohaColors.BgApp,
    onBackground = ShirohaColors.TextPrimary,
    surface = ShirohaColors.BgElevated,
    surfaceVariant = Color(0xFFE8EEF8),
    primaryContainer = Color(0xFFD9EAFF),
    onSurface = ShirohaColors.TextPrimary,
    onSurfaceVariant = ShirohaColors.TextSecondary,
    outline = ShirohaColors.LineSoft
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF68AFFF),
    onPrimary = Color(0xFF0F172A),
    secondary = Color(0xFFB7C8FF),
    background = ShirohaColors.BgDeepFocus,
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF252628),
    surfaceVariant = Color(0xFF303134),
    surfaceContainer = Color(0xFF252628),
    surfaceContainerHigh = Color(0xFF303134),
    primaryContainer = Color(0xFF103461),
    onPrimaryContainer = Color(0xFFB8DAFF),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFFB8C2D6),
    outline = Color(0x33D7DEEA)
)

internal fun learningColorScheme(dark: Boolean, accent: ThemeAccent, customHex: String? = null): ColorScheme {
    val base = if (dark) DarkColors else LightColors
    return when (accent) {
        ThemeAccent.BRAND -> base
        ThemeAccent.CUSTOM -> {
            val hex = customHex?.let(::normalizeThemeAccentHex)
            if (hex == null) base else customAccentScheme(base, dark, Color(0xFF000000 or hex.drop(1).toLong(16)))
        }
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

private fun customAccentScheme(base: ColorScheme, dark: Boolean, seed: Color): ColorScheme {
    val selectedSurface = mixRgb(base.surface, seed, .08f)
    val backgrounds = listOf(
        base.surface, base.background, base.surfaceVariant, base.surfaceContainerHighest,
        selectedSurface, base.onPrimary
    )
    val endpoint = if (dark) Color.White else Color.Black

    // Move toward the contrast-safe endpoint only as far as needed, keeping the seed hue.
    var low = 0f
    var high = 1f
    val primary = if (backgrounds.all { accentContrast(seed, it) >= 4.6 }) seed else {
        repeat(20) {
            val mid = (low + high) / 2f
            val tone = mixRgb(seed, endpoint, mid)
            if (backgrounds.all { accentContrast(tone, it) >= 4.6 }) high = mid else low = mid
        }
        mixRgb(seed, endpoint, high)
    }
    return base.copy(
        primary = primary, onPrimary = base.onPrimary,
        primaryContainer = selectedSurface, onPrimaryContainer = primary,
        secondary = primary, onSecondary = base.onPrimary,
        secondaryContainer = primary, onSecondaryContainer = base.onPrimary
    )
}

private fun mixRgb(from: Color, to: Color, fraction: Float): Color =
    Color(
        red = from.red + (to.red - from.red) * fraction,
        green = from.green + (to.green - from.green) * fraction,
        blue = from.blue + (to.blue - from.blue) * fraction
    )

private fun accentContrast(first: Color, second: Color): Double {
    val a = first.luminance()
    val b = second.luminance()
    return (maxOf(a, b) + .05) / (minOf(a, b) + .05)
}

@Composable
fun ShirohaQuizTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val ink = rememberInkDisplayEnabled()
    val accent = QuizRepository.themeAccent
    val customHex = QuizRepository.customThemeAccentHex
    val black = com.yiqiu.shirohaquiz.ui.screens.rememberAppearanceChoice("black", "off").first.value == "on"
    val colors = remember(ink, darkTheme, accent, customHex, black) {
        if (ink) InkColors else learningColorScheme(darkTheme, accent, customHex).let {
            if (darkTheme && black) it.copy(background = Color.Black, surface = Color(0xFF171719)) else it
        }
    }
    // Legacy non-composable color accessors are still used by the exam and review UI.
    ShirohaColors.isDarkMode = darkTheme && !ink
    ShirohaColors.isInkDisplay = ink
    ShirohaColors.customSelectionBackground = if (!ink && accent == ThemeAccent.CUSTOM) colors.primaryContainer else null
    ShirohaColors.customSelectionBorder = if (!ink && accent == ThemeAccent.CUSTOM) colors.primary else null

    CompositionLocalProvider(LocalInkDisplay provides ink) {
        MaterialTheme(
            colorScheme = colors,
            typography = ShirohaTypography,
            content = content
        )
    }
}
