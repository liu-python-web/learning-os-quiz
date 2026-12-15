package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.R

internal enum class HomeWallpaper(val label: String, @DrawableRes val resource: Int?) {
    OFF("不使用", null),
    BLUEPRINT("深蓝蓝图", R.drawable.wall_blueprint),
    CONTOUR("暖白等高线", R.drawable.wall_contour),
    HILLS("青绿层峦", R.drawable.wall_hills)
}

internal enum class IconStyle(val label: String) {
    ORIGINAL("原版"), BLUEPRINT("线框蓝图"), ROUNDED("圆角填充"), WARM("暖色双色");

    @DrawableRes
    fun icon(tab: String): Int? = when (this) {
        ORIGINAL -> null
        BLUEPRINT -> when (tab) {
            "Home" -> R.drawable.nav_blueprint_study
            "BankList" -> R.drawable.nav_blueprint_bank
            "Records" -> R.drawable.nav_blueprint_stats
            "Me" -> R.drawable.nav_blueprint_me
            else -> null
        }
        ROUNDED -> when (tab) {
            "Home" -> R.drawable.nav_rounded_study
            "BankList" -> R.drawable.nav_rounded_bank
            "Records" -> R.drawable.nav_rounded_stats
            "Me" -> R.drawable.nav_rounded_me
            else -> null
        }
        WARM -> when (tab) {
            "Home" -> R.drawable.nav_warm_study
            "BankList" -> R.drawable.nav_warm_bank
            "Records" -> R.drawable.nav_warm_stats
            "Me" -> R.drawable.nav_warm_me
            else -> null
        }
    }
}

private const val APPEARANCE_PREFS = "learning_os_appearance"
private const val WALLPAPER = "home_wallpaper"
private const val ICON_STYLE = "navigation_icon_style"

@Composable
private fun rememberAppearanceChoice(key: String, default: String): Pair<MutableState<String>, (String) -> Unit> {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE) }
    fun read() = prefs.getString(key, default) ?: default
    val state = remember(prefs, key, default) { mutableStateOf(read()) }
    DisposableEffect(prefs, key, default) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == key || changedKey == null) state.value = read()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        state.value = read()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state to { value ->
        state.value = value
        prefs.edit().putString(key, value).apply()
    }
}

@Composable
internal fun AppearanceExtraSettings() {
    val (wallpaper, setWallpaper) = rememberAppearanceChoice(WALLPAPER, HomeWallpaper.OFF.name)
    val (icons, setIcons) = rememberAppearanceChoice(ICON_STYLE, IconStyle.ORIGINAL.name)
    val selectedWallpaper = HomeWallpaper.entries.firstOrNull { it.name == wallpaper.value } ?: HomeWallpaper.OFF
    val selectedIcons = IconStyle.entries.firstOrNull { it.name == icons.value } ?: IconStyle.ORIGINAL
    PracticeFilterChoice(
        name = "学习首页壁纸",
        selected = selectedWallpaper.name,
        values = HomeWallpaper.entries.map { it.name },
        label = { HomeWallpaper.valueOf(it).label },
        onSelect = { if (it != null) setWallpaper(it) },
        showAll = false
    )
    PracticeFilterChoice(
        name = "底部图标风格",
        selected = selectedIcons.name,
        values = IconStyle.entries.map { it.name },
        label = { IconStyle.valueOf(it).label },
        onSelect = { if (it != null) setIcons(it) },
        showAll = false
    )
}

@Composable
internal fun HomeWallpaperBanner() {
    val (wallpaper, _) = rememberAppearanceChoice(WALLPAPER, HomeWallpaper.OFF.name)
    val resource = HomeWallpaper.entries.firstOrNull { it.name == wallpaper.value }?.resource ?: return
    Image(
        painter = painterResource(resource),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(18.dp))
    )
}

@Composable
internal fun rememberNavigationIconStyle(): IconStyle {
    val (icons, _) = rememberAppearanceChoice(ICON_STYLE, IconStyle.ORIGINAL.name)
    return IconStyle.entries.firstOrNull { it.name == icons.value } ?: IconStyle.ORIGINAL
}

@Composable
internal fun StyledNavigationIcon(style: IconStyle, tab: String, original: ImageVector) {
    val resource = style.icon(tab)
    if (resource == null) {
        Icon(original, contentDescription = null)
    } else {
        val tint = if (style == IconStyle.WARM) {
            if (MaterialTheme.colorScheme.surface.luminance() > 0.4f) Color(0xFF873710) else Color(0xFFFFBC82)
        } else LocalContentColor.current
        Icon(painterResource(resource), contentDescription = null, tint = tint)
    }
}
