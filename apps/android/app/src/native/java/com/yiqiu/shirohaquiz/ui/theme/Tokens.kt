package com.yiqiu.shirohaquiz.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object ShirohaColors {
    var isDarkMode: Boolean = false
    internal var isInkDisplay: Boolean = false
    internal var customSelectionBackground: Color? = null
    internal var customSelectionBorder: Color? = null

    val BgApp: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xFF141416) else Color(0xFFF2F3F6)
    val BgElevated: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xFF252628) else Color(0xFFFFFFFF)
    val BgDeepFocus = Color(0xFF141416)

    val BgGradientTop: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xFF141416) else Color(0xFFF7F9FF)
    val BgGradientMiddle: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xFF141416) else Color(0xFFF1F4FB)
    val BgGradientBottom: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xFF141416) else Color(0xFFF6F7FB)

    val CardGlass: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xD9252628) else Color(0xC7FFFFFF)
    val CardSoft: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xE6252628) else Color(0xE6FFFFFF)
    val CardMuted: Color
        get() = if (isInkDisplay) Color(0xFFF2F2F2) else if (isDarkMode) Color(0xFF252628) else Color(0xFFF7F9FD)
    val CardWhite84: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xD6252628) else Color.White.copy(alpha = 0.84f)
    val CardWhite86: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xDB252628) else Color.White.copy(alpha = 0.86f)
    val CardWhite78: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xC7252628) else Color.White.copy(alpha = 0.78f)
    val CardWhite72: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xB8252628) else Color.White.copy(alpha = 0.72f)
    val CardWhite68: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xAD252628) else Color.White.copy(alpha = 0.68f)
    val CardWhite62: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0x9E252628) else Color.White.copy(alpha = 0.62f)
    val BottomBar: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xF0252628) else Color.White.copy(alpha = 0.82f)

    val LineSoft: Color
        get() = if (isInkDisplay) Color(0xFF757575) else if (isDarkMode) Color(0x16FFFFFF) else Color(0x38A0AEC0)
    val LineStrong: Color
        get() = if (isInkDisplay) Color(0xFF404040) else if (isDarkMode) Color(0xFF334462) else Color(0xFFD8E0EF)
    val LineSelected: Color
        get() = if (isInkDisplay) Color.Black else customSelectionBorder ?: if (isDarkMode) Color(0xFF91AFFF) else Color(0xFF85A7FF)

    val TextPrimary: Color
        get() = if (isInkDisplay) Color.Black else if (isDarkMode) Color(0xFFF8FAFC) else Color(0xFF101828)
    val TextSecondary: Color
        get() = if (isInkDisplay) Color(0xFF252525) else if (isDarkMode) Color(0xFFB8C2D6) else Color(0xFF667085)
    val TextTertiary: Color
        get() = if (isInkDisplay) Color(0xFF424242) else if (isDarkMode) Color(0xFF8794AA) else Color(0xFF94A3B8)
    val TextOnBrand: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xFF0F172A) else Color.White
    val TextWarning: Color
        get() = if (isInkDisplay) Color.Black else if (isDarkMode) Color(0xFFF9C46B) else Color(0xFF9A6700)
    val IconWarning: Color
        get() = if (isInkDisplay) Color.Black else if (isDarkMode) Color(0xFFF4B348) else Color(0xFFE29A00)

    val BrandPrimary: Color
        get() = if (isInkDisplay) Color.Black else if (isDarkMode) Color(0xFF64A9FF) else Color(0xFF176BE2)
    val BrandPrimarySoft: Color
        get() = if (isInkDisplay) Color(0xFFE4E4E4) else customSelectionBackground ?: if (isDarkMode) Color(0xFF243A63) else Color(0xFFEAF0FF)
    val BrandSecondary: Color
        get() = if (isInkDisplay) Color(0xFF2B2B2B) else if (isDarkMode) Color(0xFFB7C8FF) else Color(0xFF6C8EEA)

    val OptionLabelIdle: Color
        get() = if (isInkDisplay) Color(0xFFEFEFEF) else if (isDarkMode) Color(0xFF25324F) else Color(0xFFF3F5FA)

    val StateSuccess: Color
        get() = if (isInkDisplay) Color.Black else if (isDarkMode) Color(0xFF5FE3A2) else Color(0xFF14643F)
    val StateSuccessSoft: Color
        get() = if (isInkDisplay) Color.White else if (isDarkMode) Color(0xFF123A2A) else Color(0xFFDDF7EA)
    val StateWarning: Color
        get() = if (isInkDisplay) Color(0xFF262626) else if (isDarkMode) Color(0xFFF9B955) else Color(0xFFF79009)
    val StateWarningSoft: Color
        get() = if (isInkDisplay) Color(0xFFD8D8D8) else if (isDarkMode) Color(0xFF3B2B12) else Color(0xFFFFF7E8)
    val StateDanger: Color
        get() = if (isInkDisplay) Color.Black else if (isDarkMode) Color(0xFFFF8A80) else Color(0xFFA82C26)
    val StateDangerSoft: Color
        get() = if (isInkDisplay) Color(0xFFD0D0D0) else if (isDarkMode) Color(0xFF3B1E24) else Color(0xFFFEECEC)
}

object ShirohaRadius {
    val Sm = 14.dp
    val Md = 18.dp
    val Lg = 24.dp
    val Xl = 30.dp
    val Pill = 999.dp
}

object ShirohaSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Xxxl = 32.dp
}

object ShirohaDimens {
    val Hairline = 1.dp
    val PageHorizontalPadding = ShirohaSpacing.Xl
    val PageVerticalPadding = ShirohaSpacing.Sm

    val HeroCardHeight = 132.dp
    val HeroImageSize = 92.dp
    val HeroImageFrameSize = 100.dp
    val HeroImageFrameExtra = 8.dp
    val HeroImageAlpha = 0.92f

    val StepPillWidth = 136.dp
    val StepPillMinHeight = 28.dp
    val StepPillHorizontalPadding = 10.dp
    val StepPillVerticalPadding = 5.dp

    val StatusChipMinHeight = 32.dp
    val StatusChipHorizontalPadding = 12.dp
    val StatusChipVerticalPadding = 7.dp

    val ActionButtonMinHeight = 44.dp
    val ActionButtonIconSize = 17.dp
    val ActionButtonHorizontalPadding = 14.dp
    val ActionButtonEqualHorizontalPadding = 10.dp
    val ActionButtonIconTextGap = 7.dp
    val ActionButtonEqualIconTextGap = 6.dp
    val DisabledAlpha = 0.52f

    val OptionCardHorizontalPadding = 14.dp
    val OptionCardVerticalPadding = 14.dp
    val OptionLabelSize = 36.dp
    val OptionLabelTextGap = 12.dp

    val BottomBarHorizontalPadding = 12.dp
    val BottomBarVerticalPadding = 4.dp
    val BottomNavItemGap = 6.dp
    val BottomNavItemHeight = 56.dp
    val BottomNavItemHorizontalPadding = 4.dp
    val BottomNavIconSize = 21.dp
    val BottomNavIconSelectedScale = 1.05f

    val EmptyStateImageSize = 140.dp
    val LoadingImageSize = 112.dp
}

object ShirohaMotion {
    const val PageTransitionMillis = 180
    const val PageFadeOutMillis = 90
    const val BottomNavMillis = 140
    const val HeroFloatMillis = 1700
    const val LoadingScaleMillis = 900
    const val SplashFadeMillis = 420
    const val SplashHoldMillis = 1450

    const val PageTransitionOffsetPx = 6
    val HeroFloatDistance = 2.6.dp
    const val LoadingScaleMin = 0.98f
    const val LoadingScaleMax = 1.02f
}
