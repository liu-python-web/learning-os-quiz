package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.imagesAt
import com.yiqiu.shirohaquiz.knowledge.KnowledgeFormat
import com.yiqiu.shirohaquiz.knowledge.KnowledgeNotebook
import com.yiqiu.shirohaquiz.knowledge.PracticeSource
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.components.QuestionImagesBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keep keystrokes local to this subtree; do not remount the explanation or edit a practice answer. */
@Composable
internal fun PracticeKnowledgeHeader(
    expanded: Boolean, sessionKey: String, bank: QuizBank?, question: Question, onOpen: () -> Unit
) {
    key(sessionKey, bank?.id, question.id) {
        PracticeKnowledgeEditor(expanded, bank, question, onOpen)
    }
}

@Composable
private fun PracticeKnowledgeEditor(
    expanded: Boolean,
    bank: QuizBank?,
    question: Question,
    onOpen: () -> Unit
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notebook = remember(context) { KnowledgeNotebook(context) }
    if (!expanded) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("解析", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        if (!editing) {
            TextButton(onClick = {
                onOpen()
                message = ""
                editing = true
            }) { Text("记知识点") }
        }
    }
    if (editing) {
        val chapter = question.category.trim().ifBlank { "未分类" }
        Text("关联本题 · ${bank?.name ?: "未关联题库"} · $chapter",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= 2000) { draft = it; message = "" } },
            enabled = !saving,
            label = { Text("我的理解") },
            placeholder = { Text("这道题的关键是什么？下次怎么判断？") },
            supportingText = { Text("${draft.length} / 2000") },
            minLines = 2, maxLines = 6, modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = !saving, onClick = {
                editing = false
                draft = ""
                message = ""
            }) { Text("取消") }
            Button(enabled = draft.isNotBlank() && !saving, onClick = {
                val point = KnowledgeFormat.fromPractice(bank, question, draft)
                if (!saving && point != null) {
                    saving = true
                    scope.launch {
                        try {
                            val count = withContext(Dispatchers.IO) { notebook.add(listOf(point)) }
                            message = if (count == 1) "已保存到「我的 → 知识点」" else "本题已记录这条知识点，未重复保存"
                            editing = false
                            draft = ""
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            message = "未能确认保存，请检查本机存储或笔记条数。草稿已保留。"
                        } finally {
                            saving = false
                        }
                    }
                }
            }) { Text(if (saving) "保存中…" else "保存知识点") }
        }
    }
    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodySmall)
}

/** A read-only lookup: never start a new session, move the user's checkpoint, or grade a question. */
@Composable
internal fun PracticeKnowledgeReview(source: PracticeSource, note: String) {
    var open by rememberSaveable(source, note) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(source.label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        MathText(text = note, style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = { open = !open }) { Text(if (open) "收起原题" else "查看原题与解析") }
        if (open) {
            val q = source.resolve(QuizRepository.banks)
            if (q == null) {
                Text("原题已移除或无法唯一定位，保留记录时的题干摘要。")
                if (source.stemPreview.isNotBlank()) Text(source.stemPreview)
            } else {
                Text("题库中的当前版本", style = MaterialTheme.typography.labelSmall)
                MathText(q.question)
                QuestionImagesBlock(q.imagesAt("stem"))
                q.options.forEach { option ->
                    MathText("${option.key}. ${option.text}")
                    QuestionImagesBlock(q.imagesAt("option:${option.key}"))
                }
                Text("解析", style = MaterialTheme.typography.titleSmall)
                MathText(q.analysis.ifBlank { "暂无文字解析" })
                QuestionImagesBlock(q.imagesAt("analysis"))
            }
        }
    }
}
