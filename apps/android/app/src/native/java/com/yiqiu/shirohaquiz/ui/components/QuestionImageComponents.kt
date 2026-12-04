package com.yiqiu.shirohaquiz.ui.components

import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.material3.TextButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.produceState
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.yiqiu.shirohaquiz.diagnostics.DiagnosticEvent
import com.yiqiu.shirohaquiz.diagnostics.DiagnosticFileType
import com.yiqiu.shirohaquiz.diagnostics.DiagnosticReport
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.ShirohaRadius
import java.io.File
import kotlin.math.roundToInt

@Composable
fun QuestionImagesBlock(
    images: List<QuestionImage>,
    modifier: Modifier = Modifier,
    maxPreviewHeight: Dp = 320.dp,
    showMeta: Boolean = true
) {
    if (images.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        images.forEach { image ->
            QuestionImagePreview(
                image = image,
                maxPreviewHeight = maxPreviewHeight,
                showMeta = showMeta
            )
        }
    }
}

@Composable
private fun QuestionImagePreview(
    image: QuestionImage,
    maxPreviewHeight: Dp,
    showMeta: Boolean
) {
    var expanded by remember(image.localPath) { mutableStateOf(false) }
    val decoded by produceState<Result<androidx.compose.ui.graphics.ImageBitmap>?>(null, image.localPath, expanded) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val path = image.localPath
                val inline = if (path.startsWith("data:image/", true)) {
                    require(path.length <= 14 * 1024 * 1024)
                    android.util.Base64.decode(path.substringAfter(','), android.util.Base64.DEFAULT)
                } else null
                fun decode(options: BitmapFactory.Options) = if (inline != null) {
                    BitmapFactory.decodeByteArray(inline, 0, inline.size, options)
                } else BitmapFactory.decodeFile(path, options)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                decode(bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                val options = BitmapFactory.Options()
                val edge = if (expanded) 3200 else 800
                while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize.coerceAtLeast(1) > edge) {
                    options.inSampleSize = 2 * options.inSampleSize.coerceAtLeast(1)
                }
                requireNotNull(decode(options)).asImageBitmap()
            }.onFailure { DiagnosticReport.record(DiagnosticEvent.IMAGE_LOAD_FAILED,
                DiagnosticFileType.fromName(image.sourceName), it) }
        }
    }
    val bitmap = decoded?.getOrNull()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ShirohaRadius.Lg),
        color = Color.White.copy(alpha = 0.82f),
        border = androidx.compose.foundation.BorderStroke(1.dp, ShirohaColors.LineStrong)
    ) {
        Column(Modifier.padding(10.dp)) {
            if (bitmap == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (decoded == null) "正在读取题图…" else "图片文件无法读取，请在沉浸核对中检查。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                Image(
                    bitmap = bitmap,
                    contentDescription = image.sourceName.ifBlank { "题目图片" },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxPreviewHeight)
                        .shirohaNoRippleClickable { expanded = true },
                    contentScale = ContentScale.Fit
                )
            }

            if (showMeta) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = imageMetaText(image),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }

    if (expanded && bitmap != null) {
        var scale by remember { mutableStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Dialog(onDismissRequest = { expanded = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black.copy(alpha = 0.92f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.92f))
                        .transformable(rememberTransformableState { zoom, pan, _ ->
                            scale = (scale * zoom).coerceIn(1f, 8f)
                            offset = if (scale == 1f) Offset.Zero else offset + pan
                        })
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = image.sourceName.ifBlank { "题目图片大图" },
                        modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
                        contentScale = ContentScale.Fit
                    )
                    TextButton(modifier = Modifier.align(Alignment.TopEnd), onClick = { expanded = false }) {
                        Text("关闭大图", color = Color.White)
                    }
                }
            }
        }
    }
}

private fun imageMetaText(image: QuestionImage): String {
    val size = if (image.sizeBytes > 0) formatBytes(image.sizeBytes) else File(image.localPath).length().takeIf { it > 0 }?.let(::formatBytes) ?: "未知大小"
    val dimension = if (image.width != null && image.height != null) "${image.width}×${image.height}" else "尺寸未知"
    return "${image.fieldLabel} · 图片 ${image.order.takeIf { it > 0 } ?: ""} · $dimension · $size · 点击放大"
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "${bytes}B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.roundToInt()}KB"
    val mb = kb / 1024.0
    return "${String.format("%.1f", mb)}MB"
}
