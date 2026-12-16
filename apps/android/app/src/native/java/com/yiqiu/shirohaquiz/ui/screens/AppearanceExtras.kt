package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.yiqiu.shirohaquiz.R
import com.yiqiu.shirohaquiz.ui.theme.FlowMotionMode
import com.yiqiu.shirohaquiz.ui.theme.LocalInkDisplay
import com.yiqiu.shirohaquiz.ui.theme.FlowTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal enum class HomeWallpaper(val label: String, @DrawableRes val resource: Int?) {
    OFF("不使用", null),
    BLUEPRINT("深蓝蓝图", R.drawable.wall_blueprint),
    CONTOUR("暖白等高线", R.drawable.wall_contour),
    HILLS("青绿层峦", R.drawable.wall_hills),
    CUSTOM("自定义图片", null)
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
internal enum class WallpaperSlot(val token: String, val label: String, val defaultOpacity: Int, val maxOpacity: Int) {
    HOME("home", "全局壁纸", 20, 50),
    PRACTICE("practice", "普通练习壁纸", 12, 30);
    val choiceKey get() = "${token}_wallpaper"
    val opacityKey get() = "${token}_wallpaper_opacity"
    val revisionKey get() = "${token}_wallpaper_revision"

    fun opacity(stored: String): Int = (stored.toIntOrNull() ?: defaultOpacity).coerceIn(0, maxOpacity)
}

private fun wallpaperChoice(stored: String): HomeWallpaper =
    HomeWallpaper.entries.firstOrNull { it.name == stored } ?: HomeWallpaper.OFF
private const val ICON_STYLE = "navigation_icon_style"
private const val FLOW_MOTION = "flow_motion_mode"

@Composable
internal fun rememberInkDisplayChoice() = rememberAppearanceChoice("ink_display", "off")

@Composable
internal fun rememberInkDisplayEnabled(): Boolean = rememberInkDisplayChoice().first.value == "on"

@Composable
internal fun rememberFlowMotion(): FlowMotionMode {
    val (mode, _) = rememberAppearanceChoice(FLOW_MOTION, FlowMotionMode.STANDARD.name)
    return if (LocalInkDisplay.current) FlowMotionMode.SIMPLE else FlowMotionMode.stored(mode.value)
}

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
    Text("全局壁纸覆盖所有页面。普通练习单独设置，关闭后使用纯色背景。",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    WallpaperSlot.entries.forEach { WallpaperOptions(it) }
    val (motion, setMotion) = rememberAppearanceChoice(FLOW_MOTION, FlowMotionMode.STANDARD.name)
    PracticeFilterChoice(
        name = "界面动效",
        selected = FlowMotionMode.stored(motion.value).name,
        values = FlowMotionMode.entries.map { it.name },
        label = { FlowMotionMode.valueOf(it).label },
        onSelect = { if (it != null) setMotion(it) },
        showAll = false
    )
    val (icons, setIcons) = rememberAppearanceChoice(ICON_STYLE, IconStyle.ORIGINAL.name)
    val selectedIcons = IconStyle.entries.firstOrNull { it.name == icons.value } ?: IconStyle.ORIGINAL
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
private fun WallpaperOptions(slot: WallpaperSlot) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val (choice, setChoice) = rememberAppearanceChoice(slot.choiceKey, HomeWallpaper.OFF.name)
    val (opacity, setOpacity) = rememberAppearanceChoice(slot.opacityKey, slot.defaultOpacity.toString())
    val (revision, setRevision) = rememberAppearanceChoice(slot.revisionKey, "0")
    val selected = wallpaperChoice(choice.value)
    val draft = remember(slot, opacity.value) { mutableStateOf(slot.opacity(opacity.value).toFloat()) }
    val loading = remember(slot) { mutableStateOf(false) }
    val error = remember(slot) { mutableStateOf(false) }
    fun pick(uri: Uri) {
        loading.value = true
        error.value = false
        scope.launch {
            try {
                if (WallpaperImageStore.importImage(context, uri, slot.token)) {
                    setRevision(java.util.UUID.randomUUID().toString())
                    setChoice(HomeWallpaper.CUSTOM.name)
                } else error.value = true
            } finally {
                loading.value = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !loading.value) pick(uri)
    }
    Column {
        PracticeFilterChoice(
            name = slot.label,
            selected = selected.name,
            values = HomeWallpaper.entries.map { it.name },
            label = { HomeWallpaper.valueOf(it).label },
            onSelect = { value ->
                if (!loading.value && value != null) {
                    error.value = false
                    if (value != HomeWallpaper.CUSTOM.name) setChoice(value)
                    else if (revision.value != "0" && WallpaperImageStore.file(context, slot.token).isFile) setChoice(value)
                    else picker.launch("image/*")
                }
            },
            showAll = false
        )
        if (selected == HomeWallpaper.CUSTOM) {
            TextButton(onClick = { picker.launch("image/*") }, enabled = !loading.value) { Text("更换自定义图片") }
        }
        if (loading.value) Text("正在载入图片…")
        if (error.value) Text("图片无法使用，已保留原设置。")
        if (selected != HomeWallpaper.OFF) {
            Text("${slot.label}不透明度：${draft.value.roundToInt()}%")
            Slider(
                modifier = Modifier.fillMaxWidth(),
                value = draft.value,
                onValueChange = { draft.value = it },
                onValueChangeFinished = { setOpacity(draft.value.roundToInt().toString()) },
                valueRange = 0f..slot.maxOpacity.toFloat()
            )
        }
    }
}

internal val LocalWallpaperSlot = staticCompositionLocalOf<WallpaperSlot?> { null }

@Composable
internal fun wallpaperRowColor(): Color = MaterialTheme.colorScheme.background.let {
    if (LocalWallpaperSlot.current == null) it else it.copy(alpha = FlowTokens.WallpaperRowOpacity)
}

// Keep the image and edge treatment below the entire window, never fade the content tree.
@Composable
internal fun WallpaperHost(slot: WallpaperSlot, content: @Composable (Boolean) -> Unit) {
    val (choice, _) = rememberAppearanceChoice(slot.choiceKey, HomeWallpaper.OFF.name)
    val (opacity, _) = rememberAppearanceChoice(slot.opacityKey, slot.defaultOpacity.toString())
    val selected = wallpaperChoice(choice.value)
    val alpha = slot.opacity(opacity.value) / 100f
    val enabled = !LocalInkDisplay.current && selected != HomeWallpaper.OFF && alpha > 0f
    val base = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(base)) {
        if (enabled) {
            val image = Modifier.matchParentSize().clipToBounds().testTag("wallpaper:${slot.token}")
            val resource = selected.resource
            if (resource != null) {
                Image(painterResource(resource), null, image, contentScale = ContentScale.Crop, alpha = alpha)
            } else {
                key(slot) { CustomWallpaper(slot, image, alpha) }
            }
            // Preserve the edges of the scene while protecting system icons and page headings.
            val veil = remember(base, alpha) {
                // The effective image opacity remains monotonic up to the slider maximum.
                val guard = if (base.luminance() < .4f) .85f else .65f
                val center = guard * (alpha - .18f).coerceAtLeast(0f) / (alpha + .15f)
                Brush.verticalGradient(
                    0f to base.copy(alpha = .66f),
                    .16f to base.copy(alpha = center),
                    .84f to base.copy(alpha = center),
                    1f to base.copy(alpha = .58f)
                )
            }
            Box(Modifier.matchParentSize().background(veil))
        }
        CompositionLocalProvider(LocalWallpaperSlot provides slot.takeIf { enabled }) {
            content(enabled)
        }
    }
}

private val wallpaperCache = object : LruCache<String, ImageBitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

@Composable
private fun CustomWallpaper(slot: WallpaperSlot, modifier: Modifier, alpha: Float) {
    val context = LocalContext.current.applicationContext
    val (revision, _) = rememberAppearanceChoice(slot.revisionKey, "0")
    val cacheKey = "${slot.token}:${revision.value}"
    val bitmap = produceState<ImageBitmap?>(wallpaperCache.get(cacheKey), cacheKey) {
        val result = wallpaperCache.get(cacheKey) ?: withContext(Dispatchers.IO) {
            val path = WallpaperImageStore.file(context, slot.token)
            BitmapFactory.decodeFile(path.absolutePath)?.asImageBitmap()
        }?.also { wallpaperCache.put(cacheKey, it) }
        value = result
    }.value
    if (bitmap != null) Image(bitmap, null, modifier, contentScale = ContentScale.Crop, alpha = alpha)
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
        val tint = if (style == IconStyle.WARM && !LocalInkDisplay.current) {
            if (MaterialTheme.colorScheme.surface.luminance() > 0.4f) Color(0xFF873710) else Color(0xFFFFBC82)
        } else LocalContentColor.current
        Icon(painterResource(resource), contentDescription = null, tint = tint)
    }
}
