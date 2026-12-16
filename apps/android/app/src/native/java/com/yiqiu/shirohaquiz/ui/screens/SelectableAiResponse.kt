package com.yiqiu.shirohaquiz.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.text.LatexSegmenter

/** Keep math rendered by default; the offline math view intentionally can't select text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectableAiResponse(
    source: String,
    display: String = source,
    copyLabel: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    if (source.isBlank()) return
    val hasMath = remember(display) { LatexSegmenter.containsMath(display) }
    var showSource by rememberSaveable(source) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (hasMath && !showSource) {
            MathText(
                text = display,
                modifier = Modifier.fillMaxWidth().pointerInput(source) {
                    detectTapGestures(onLongPress = { showSource = true })
                },
                style = style,
                color = color
            )
        } else {
            SelectionContainer {
                Text(
                    text = if (showSource) source else display,
                    modifier = Modifier.fillMaxWidth(),
                    style = style,
                    color = color
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(source))
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Toast.makeText(context, "已复制纯文本", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(copyLabel) }
            if (hasMath) {
                TextButton(
                    onClick = { showSource = !showSource },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(if (showSource) "返回公式预览" else "选取原文") }
            }
        }
    }
}
