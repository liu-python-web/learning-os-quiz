package com.yiqiu.shirohaquiz.ui.screens

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.ThemeAccent
import com.yiqiu.shirohaquiz.state.normalizeThemeAccentHex
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.StudySessionHeader
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import com.yiqiu.shirohaquiz.ui.theme.learningColorScheme
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun CustomAccentEditor(
    initialHex: String,
    dark: Boolean,
    onDismiss: () -> Unit,
    onSave: suspend (String) -> Boolean
) {
    val initial = remember(initialHex) { initialHex.toHsv() }
    var input by rememberSaveable { mutableStateOf(initialHex) }
    var lastValidHex by rememberSaveable { mutableStateOf(initialHex) }
    var hue by rememberSaveable { mutableFloatStateOf(initial[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(initial[1]) }
    var value by rememberSaveable { mutableFloatStateOf(initial[2]) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val validHex = normalizeThemeAccentHex(input)
    val preview = remember(dark, lastValidHex) { learningColorScheme(dark, ThemeAccent.CUSTOM, lastValidHex) }

    fun updatePalette(newHue: Float, newSaturation: Float, newValue: Float) {
        hue = newHue
        saturation = newSaturation
        value = newValue
        val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)) and 0xFFFFFF
        val hex = String.format(Locale.ROOT, "#%06X", rgb)
        input = hex
        lastValidHex = hex
        saveFailed = false
    }

    val cancel = { if (!saving) onDismiss() }
    BackHandler(onBack = cancel)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        StudySessionHeader(title = "自定义主题色", onBack = cancel)
        GlassCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SaturationValuePalette(hue, saturation, value, enabled = !saving) { newSaturation, newValue ->
                    updatePalette(hue, newSaturation, newValue)
                }
                HueSlider(hue, enabled = !saving) { updatePalette(it, saturation, value) }
                OutlinedTextField(
                    value = input,
                    onValueChange = { next ->
                        input = next
                        saveFailed = false
                        normalizeThemeAccentHex(next)?.let { hex ->
                            val hsv = hex.toHsv()
                            if (hsv[1] > 0f) hue = hsv[0]
                            saturation = hsv[1]
                            value = hsv[2]
                            lastValidHex = hex
                        }
                    },
                    label = { Text("色号") },
                    placeholder = { Text("#RRGGBB") },
                    singleLine = true,
                    enabled = !saving,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii
                    ),
                    isError = validHex == null,
                    supportingText = if (validHex == null) ({ Text("请输入六位 RGB 十六进制色号") }) else null,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = preview.primary,
                        contentColor = preview.onPrimary,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("按钮预览", Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
                    }
                    Surface(
                        color = preview.primaryContainer,
                        contentColor = preview.onPrimaryContainer,
                        border = BorderStroke(1.dp, preview.primary),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("选中预览", Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
                    }
                }
                if (saveFailed) Text("主题色保存失败，请重试。", color = MaterialTheme.colorScheme.error)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            TextButton(enabled = !saving, onClick = cancel) { Text("取消") }
            Button(
                enabled = !saving && validHex != null,
                onClick = {
                    val hex = validHex ?: return@Button
                    saving = true
                    scope.launch {
                        saveFailed = !onSave(hex)
                        saving = false
                        if (!saveFailed) onDismiss()
                    }
                }
            ) { Text(if (saving) "保存中" else "保存主题色") }
        }
    }
}

@Composable
private fun SaturationValuePalette(
    hue: Float,
    saturation: Float,
    value: Float,
    enabled: Boolean,
    onSelect: (Float, Float) -> Unit
) {
    val latestSelect by rememberUpdatedState(onSelect)
    val hueColor = Color.hsv(hue, 1f, 1f)
    Canvas(
        Modifier.fillMaxWidth().height(128.dp)
            .clip(RoundedCornerShape(8.dp))
            .semantics { contentDescription = "色板：横向调饱和度，纵向调明度" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                fun select(at: Offset) {
                    val saturationAt = (at.x / size.width).coerceIn(0f, 1f)
                    val valueAt = 1f - (at.y / size.height).coerceIn(0f, 1f)
                    latestSelect(saturationAt, valueAt)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    select(down.position)
                    do {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        if (change?.pressed == true) {
                            change.consume()
                            select(change.position)
                        }
                    } while (change?.pressed == true)
                }
            }
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val marker = Offset(size.width * saturation, size.height * (1f - value))
        drawCircle(Color.Black, radius = 7.dp.toPx(), center = marker, style = Stroke(3.dp.toPx()))
        drawCircle(Color.White, radius = 7.dp.toPx(), center = marker, style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
private fun HueSlider(hue: Float, enabled: Boolean, onChange: (Float) -> Unit) {
    val colors = remember { (0..6).map { Color.hsv(it * 60f, 1f, 1f) } }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(8.dp)
                .background(Brush.horizontalGradient(colors), RoundedCornerShape(4.dp))
        )
        Slider(
            value = hue,
            onValueChange = onChange,
            enabled = enabled,
            valueRange = 0f..360f,
            modifier = Modifier.semantics { contentDescription = "色相" },
            colors = SliderDefaults.colors(
                thumbColor = Color.hsv(hue, 1f, 1f),
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            )
        )
    }
}

private fun String.toHsv(): FloatArray = FloatArray(3).also {
    AndroidColor.colorToHSV(AndroidColor.parseColor(this), it)
}
