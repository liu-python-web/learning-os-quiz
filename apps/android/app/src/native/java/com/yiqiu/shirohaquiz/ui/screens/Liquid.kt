package com.yiqiu.shirohaquiz.ui.screens

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.yiqiu.shirohaquiz.ui.components.LocalFlowMotion
import com.yiqiu.shirohaquiz.ui.theme.LocalInkDisplay
import kotlin.math.*

internal data class LensStyle(val depth: Int = 1, val floating: Boolean = true, val slide: Boolean = false)
internal val LocalLens = staticCompositionLocalOf { LensStyle() }

@Composable
internal fun lensStyle(): LensStyle {
    val depth = rememberAppearanceChoice("lens", "1").first.value
    val floating = rememberAppearanceChoice("dock", "float").first.value
    val slide = rememberAppearanceChoice("transition", "fade").first.value
    return if (LocalInkDisplay.current) LensStyle(0, false)
    else LensStyle(depth.toIntOrNull()?.coerceIn(0, 2) ?: 1, floating == "float", slide == "slide")
}

@Composable
internal fun panelColor(): Color {
    val depth = LocalLens.current.depth
    val alpha = if (depth == 0 || LocalWallpaperSlot.current == null) 1f else if (depth == 1) .9f else .77f
    return MaterialTheme.colorScheme.surface.copy(alpha = alpha)
}

@Composable
internal fun Modifier.glaze(shape: Shape, strong: Boolean = false): Modifier {
    val depth = LocalLens.current.depth
    if (depth == 0) return if (strong) clip(shape) else this
    val strength = (if (strong) .17f else .065f) * depth
    val accent = MaterialTheme.colorScheme.primary
    val edge = Brush.linearGradient(listOf(Color.White.copy(strength * 1.6f),
        accent.copy(.04f), Color.White.copy(strength * .75f)))
    if (!strong) return clip(shape).border(1.dp, edge, shape)
    return clip(shape).border(1.dp, edge, shape).drawWithCache {
        val light = Brush.radialGradient(listOf(accent.copy(strength), Color.Transparent),
            center = Offset(size.width * .84f, 0f), radius = size.width * .62f)
        val reflection = Brush.verticalGradient(listOf(Color.White.copy(strength * .5f), Color.Transparent))
        onDrawWithContent {
            drawContent()
            drawRect(light)
            drawRect(reflection)
        }
    }
}

@Composable
internal fun GlassDock(labels: List<String>, selected: Int, choose: (Int) -> Unit,
                       icon: @Composable (Int) -> Unit) {
    val lens = LocalLens.current
    val colors = MaterialTheme.colorScheme
    val optics = LocalOptics.current
    val dark = colors.background.luminance() < .35f
    val speed = LocalFlowMotion.current.entryMs
    val animate = speed > 0 && ValueAnimator.areAnimatorsEnabled()
    val fast = animateFloatAsState(selected.toFloat(), if (animate) tween(speed) else snap(), label = "lensFront")
    val slow = animateFloatAsState(selected.toFloat(),
        if (animate && lens.depth > 0) tween(speed + 95) else if (animate) tween(speed) else snap(), label = "lensTail")
    val glow = remember(colors.primary, lens.depth) {
        Brush.verticalGradient(listOf(Color.Transparent, colors.primary.copy(.16f * lens.depth)))
    }
    val highlight = remember(colors.primary) {
        Brush.verticalGradient(listOf(Color.White.copy(.24f), Color.Transparent, colors.primary.copy(.3f)))
    }
    val shape = if (lens.floating) CircleShape else RoundedCornerShape(0.dp)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(
        horizontal = if (lens.floating) 22.dp else 0.dp, vertical = if (lens.floating) 9.dp else 0.dp),
        contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = if (lens.floating) 440.dp else Dp.Infinity).fillMaxWidth()
            .shadow(if (lens.floating) 9.dp else 0.dp, shape)
            .glaze(shape, true)
            .then(optics?.sample(lens.floating, lens.depth) ?: Modifier)
            .background(if (lens.depth == 0) colors.surface else colors.surface.copy(
                alpha = if (lens.depth == 2) .59f else .78f))
            .padding(5.dp)
            .selectableGroup().drawBehind {
                val step = size.width / labels.size
                val a = fast.value
                val b = slow.value
                val stretch = min(abs(a - b) * .5f, .33f)
                val center = if (layoutDirection == LayoutDirection.Rtl) labels.size - 1 - (a+b)/2 else (a+b)/2
                val left = (center - stretch) * step
                val h = size.height
                val w = step * (1 + 2 * stretch)
                val p = Offset(left, h * stretch * .12f)
                val s = Size(w, h - 2*p.y)
                val r = CornerRadius(h/2)
                val base = if (dark) Color(0xFF071627).copy(.78f) else colors.primary.copy(.19f)
                drawRoundRect(if (lens.depth == 0) colors.primaryContainer else base, p, s, r)
                if (lens.depth > 0) {
                    drawRoundRect(glow, p, s, r)
                    drawRoundRect(highlight, p, s, r, style = Stroke(1.dp.toPx()))
                }
            }, verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { i, title ->
                val active = selected == i
                val scale = animateFloatAsState(if (active && animate) 1.09f else 1f,
                    if (animate) spring(.65f, 500f) else snap(), label = "tabIcon")
                val tint = if (!active) colors.onSurfaceVariant else if (lens.depth == 0) colors.onPrimaryContainer else colors.primary
                CompositionLocalProvider(LocalContentColor provides tint) {
                    Column(Modifier.weight(1f).heightIn(min = 52.dp).clip(CircleShape)
                        .selectable(active, role = Role.Tab, onClick = { choose(i) }).padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Box(Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }) { icon(i) }
                        Text(title, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LensSettings() {
    val colors = MaterialTheme.colorScheme
    var tab by remember { mutableIntStateOf(0) }
    val icons = listOf(Icons.Rounded.School, Icons.Rounded.AutoStories, Icons.Rounded.Assessment, Icons.Rounded.Person)
    val preview = rememberOptics(LocalLens.current.depth > 0)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
        Box(Modifier.matchParentSize().then(preview?.record() ?: Modifier)
            .background(colors.background)
            .background(Brush.linearGradient(listOf(colors.primary.copy(.28f),colors.background, colors.secondary.copy(.3f))))
            .drawBehind {
                val step = size.width / 18f
                for (i in -3..18) {
                    drawLine(colors.primary.copy(.47f), Offset(step*i, size.height),
                        Offset(step*(i+3), size.height*.32f), step*.35f)
                }
            })
        CompositionLocalProvider(LocalOptics provides preview) {
        Column(Modifier.padding(vertical = 14.dp)) {
        Text("底栏预览", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.labelLarge)
        GlassDock(listOf("学习","题库","统计","我的"), tab, { tab = it }) {
            Icon(icons[it], null)
        }
        }
        }
    }
    LensGroup("液态玻璃", "lens", "1", listOf("0" to "无","1" to "标准","2" to "极致"))
    Text(if (preview != null) "实时折射 · 切换强度观察条纹边缘" else if (LocalLens.current.depth == 0) "已关闭玻璃效果" else "透明玻璃 · 实时折射需要 Android 13 及硬件加速",
        Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant)
    LensGroup("底栏", "dock", "float", listOf("float" to "悬浮","fixed" to "固定"))
    LensGroup("选项卡动画", "transition", "fade", listOf("slide" to "滑动","fade" to "淡入"))
}

@Composable
internal fun LensGroup(title: String, key: String, default: String, items: List<Pair<String,String>>) {
    val (state, change) = rememberAppearanceChoice(key, default)
    Text(title, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleSmall)
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().background(panelColor(), shape).glaze(shape).selectableGroup()) {
        items.forEachIndexed { i, (value, label) ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 54.dp), color = MaterialTheme.colorScheme.onSurface.copy(.07f))
            val active = state.value == value
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(active, role = Role.RadioButton,
                onClick = { change(value) }).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                val glyph = when (key) {
                    "lens" -> Icons.Rounded.WaterDrop
                    "dock" -> Icons.Rounded.ViewAgenda
                    "black" -> Icons.Rounded.DarkMode
                    else -> Icons.Rounded.SwapHoriz
                }
                Icon(glyph, null, Modifier.size(20.dp), tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(label, Modifier.weight(1f).padding(start = 16.dp))
                if (active) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
internal fun StudyMetric(title: String, value: String, period: String, modifier: Modifier, action: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(20.dp)
    val click = if (action == null) Modifier else Modifier.clickable(onClick = action)
    Column(modifier.clip(shape).background(panelColor()).glaze(shape).then(click).padding(14.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(period, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun effectiveNight(): Boolean {
    val auto = rememberAppearanceChoice("nightMode", "manual").first.value == "system"
    return if (auto) isSystemInDarkTheme() else com.yiqiu.shirohaquiz.state.QuizRepository.darkThemeEnabled
}

@Composable
internal fun ThemeModes() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val (mode, setMode) = rememberAppearanceChoice("nightMode", "manual")
    val night = effectiveNight()
    val items = listOf("自动","浅色","深色")
    val selected = if (mode.value == "system") 0 else if (night) 2 else 1
    val icons = listOf(Icons.Rounded.BrightnessAuto, Icons.Rounded.LightMode, Icons.Rounded.DarkMode)
    Column(Modifier.selectableGroup()) {
        items.forEachIndexed { i, title ->
            Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).selectable(i == selected, role = Role.RadioButton,
                onClick = {
                    if (i > 0) com.yiqiu.shirohaquiz.state.QuizRepository.setDarkThemeEnabled(context, i == 2)
                    setMode(if (i == 0) "system" else "manual")
                }), verticalAlignment = Alignment.CenterVertically) {
                Icon(icons[i], null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(title, Modifier.weight(1f).padding(start = 14.dp))
                if (selected == i) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
internal fun AccentDots(openCustom: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = com.yiqiu.shirohaquiz.state.QuizRepository
    val options = com.yiqiu.shirohaquiz.state.ThemeAccent.entries
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { tone ->
            val chosen = repo.themeAccent == tone
            val scheme = com.yiqiu.shirohaquiz.ui.theme.learningColorScheme(effectiveNight(), tone, repo.customThemeAccentHex)
            val custom = tone == com.yiqiu.shirohaquiz.state.ThemeAccent.CUSTOM
            Box(Modifier.size(48.dp).clip(CircleShape)
                .selectable(chosen, role = Role.RadioButton, onClick = {
                    if (custom) openCustom() else repo.setThemeAccent(context, tone)
                }), contentAlignment = Alignment.Center) {
                Box(Modifier.size(39.dp).border(2.dp, if (chosen) scheme.primary else Color.Transparent, CircleShape)
                    .padding(5.dp).background(if (custom && !chosen) scheme.surfaceVariant else scheme.primary, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(if (custom) Icons.Rounded.Add else Icons.Rounded.Check, "色样 · ${tone.label}",
                        Modifier.size(18.dp), tint = if (chosen) scheme.onPrimary else if (custom) scheme.onSurface else Color.Transparent)
                }
            }
        }
    }
}
