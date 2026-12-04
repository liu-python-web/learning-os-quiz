package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.ExtractedImportImage
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.imageFields
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.QuestionImagesBlock

internal data class ReviewImage(val questionId: String?, val index: Int, val image: QuestionImage)

internal fun reviewImages(questions: List<Question>, assets: List<ExtractedImportImage>): List<ReviewImage> {
    val bound = questions.flatMap { q -> q.images.mapIndexed { i, image -> ReviewImage(q.id, i, image) } }
    val ids = bound.map { it.image.id }.toSet()
    val paths = bound.map { it.image.localPath }.toSet()
    return bound + assets.filter { it.image.id !in ids && !(it.marker.startsWith("assets/") && it.image.localPath in paths) }
        .map { ReviewImage(null, -1, it.image) }
}

internal fun moveReviewImage(questions: List<Question>, source: ReviewImage, target: Question, field: String): List<Question> {
    require(field in target.imageFields())
    return questions.map { q ->
        var images = q.images
        if (q.id == source.questionId) images = images.filterIndexed { i, _ -> i != source.index }
        if (q.id == target.id) images = (images + source.image.copy(field = field)).sortedBy { it.order }
        q.copy(images = images)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ImportImageReview(questions: List<Question>, entries: List<ReviewImage>, onChange: (List<Question>) -> Unit) {
    if (entries.isEmpty()) return
    var index by remember { mutableIntStateOf(0) }
    val i = index.coerceIn(entries.indices)
    val entry = entries[i]
    val current = questions.indexOfFirst { it.id == entry.questionId }
    var ordinal by remember(entry) { mutableStateOf(if (current < 0) "" else (current + 1).toString()) }
    val target = ordinal.toIntOrNull()?.let { questions.getOrNull(it - 1) }
    GlassCard {
        Text("核对题图 · ${i + 1} / ${entries.size}", style = MaterialTheme.typography.titleMedium)
        val location = entry.image.sourceLocation.ifBlank { entry.image.sourceName }
        Text(if (current < 0) "$location · 待指定归属" else "$location · 第 ${current + 1} 题 · ${entry.image.fieldLabel}")
        QuestionImagesBlock(listOf(entry.image), maxPreviewHeight = 180.dp, showMeta = false)
        Row {
            TextButton(enabled = i > 0, onClick = { index = i - 1 }) { Text("上一图") }
            TextButton(enabled = i < entries.lastIndex, onClick = { index = i + 1 }) { Text("下一图") }
            if (current >= 0) TextButton(onClick = {
                onChange(questions.map { q ->
                    if (q.id != entry.questionId) q else q.copy(images = q.images.filterIndexed { n, _ -> n != entry.index })
                })
            }) { Text("解除关联") }
        }
        OutlinedTextField(value = ordinal, onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) ordinal = it },
            label = { Text("目标题的位置（从 1 开始）") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        if (target != null) {
            Text(target.question.take(120))
            FlowRow {
                target.imageFields().forEach { field ->
                    TextButton(onClick = { onChange(moveReviewImage(questions, entry, target, field)) }) {
                        Text("移至" + entry.image.copy(field = field).fieldLabel)
                    }
                }
            }
        }
    }
}
