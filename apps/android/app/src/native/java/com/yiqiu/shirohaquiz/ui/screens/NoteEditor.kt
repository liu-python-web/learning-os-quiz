package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.knowledge.*
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.theme.FlowTokens

@Composable
internal fun NoteEditor(
    original: KnowledgePoint?, bank: QuizBank?, question: Question?, sharedText: String,
    ai: Boolean, ready: Boolean, onCancel: () -> Unit, questionOnly: Boolean = false,
    onSave: (KnowledgePoint) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val banks = QuizRepository.banks.toList()
    // Do not put a pasted conversation into the Android saved-instance-state Bundle.
    var draft by remember { mutableStateOf(original ?: KnowledgeFormat.draft(bank, question, sharedText, ai)) }
    var tagText by remember { mutableStateOf(draft.tags.joinToString("，")) }
    var preview by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var pickBank by remember { mutableStateOf(false) }
    var pickQuestion by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val chosen = banks.firstOrNull { it.id == draft.bankId }
    val filtered = remember(chosen, search, draft.sources, pickQuestion, showDetails) {
        if (!showDetails || !pickQuestion || chosen == null) emptyList() else chosen.questions.filter { q ->
            q.id.isNotBlank() && !draft.linkedTo(chosen.id, q.id) &&
                (search.isBlank() || q.number.contains(search) || q.question.contains(search, true))
        }
    }
    val name = draft.title.trim().ifBlank {
        KnowledgeFormat.suggestedTitle(draft.note).ifBlank {
            if (draft.note.isBlank()) "" else if (questionOnly) "本题笔记" else "学习笔记"
        }
    }
    fun body(text: String) {
        when {
            text.length > KnowledgeFormat.MaxNote -> error = "正文超过 12 万字符，请分段保存。"
            '\u0000' in text -> error = "请粘贴可阅读的文字。"
            else -> { draft = draft.copy(note = text); error = "" }
        }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onCancel) { Text("取消") }
        TextButton(onClick = { focus.clearFocus(); preview = !preview }) {
            Text(if (preview) "编辑" else "预览")
        }
        Button(enabled = ready && name.isNotBlank(), onClick = {
            val tags = if (tagText == draft.tags.joinToString("，")) draft.tags
                else tagText.split(',', '，', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val next = draft.copy(
                title = original?.title?.takeIf { it == draft.title } ?: name,
                tags = tags,
                origin = original?.origin?.takeIf { it == draft.origin } ?: draft.origin.trim(),
                subject = original?.subject?.takeIf { it == draft.subject } ?: draft.subject.trim().ifBlank { "未分类" },
                chapter = original?.chapter?.takeIf { it == draft.chapter } ?: draft.chapter.trim().ifBlank { "未分类" }
            )
            if (runCatching { KnowledgeFormat.validate(next) }.isSuccess) {
                focus.clearFocus()
                onSave(next)
            } else error = "请检查分类、标题和标签。最多 20 个标签，每项不超过 80 字。"
        }) { Text("保存知识点") }
    }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    if (preview) {
        val visibleBody = remember(name, draft.note) { KnowledgeFormat.readingBody(name, draft.note) }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)) {
            item { Text(name.ifBlank { "笔记预览" }, style = MaterialTheme.typography.headlineSmall) }
            if (draft.note.isBlank()) item { Text("还没有正文") } else if (visibleBody.isNotBlank()) noteMarkdown(visibleBody)
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 8.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (draft.isAi) "AI 对话笔记" else "知识点笔记",
                        Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(enabled = ready, onClick = {
                        val text = runCatching { clipboard.getText()?.text }.getOrNull()
                        when {
                            text.isNullOrBlank() -> error = "剪贴板中没有可用的文字。"
                            else -> body(if (draft.note.isBlank()) text else draft.note + "\n\n" + text)
                        }
                    }) { Text(if (draft.note.isBlank()) "从剪贴板粘贴" else "追加剪贴板文字") }
                }
            }
            item {
                OutlinedTextField(draft.note, ::body,
                    label = { Text(if (draft.isAi) "AI 解答" else "我的理解") },
                    placeholder = { Text("粘贴或输入正文，支持 Markdown 与 LaTeX") },
                    minLines = 4, maxLines = 10, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(FlowTokens.NestedControl))
            }
            item {
                TextButton(onClick = {
                    showDetails = !showDetails
                    if (!showDetails) {
                        pickBank = false
                        pickQuestion = false
                        search = ""
                    }
                }) {
                    Text(if (showDetails) "收起" else "更多信息")
                }
            }
            if (showDetails) {
                item { NoteField("标题（留空自动提取）", draft.title) { draft = draft.copy(title = it); error = "" } }
                if (questionOnly) item {
                    Text("题库 · " + (chosen?.name ?: "未指定题库"), style = MaterialTheme.typography.bodyMedium)
                }
                else item {
                    OutlinedButton(onClick = { pickBank = !pickBank; pickQuestion = false },
                        modifier = Modifier.fillMaxWidth()) {
                        Text("题库 · " + (chosen?.name ?: if (draft.bankId.isBlank()) "独立笔记" else "原题库不可用"))
                    }
                    if (pickBank) {
                        TextButton(onClick = { draft = draft.copy(bankId = ""); pickBank = false }) { Text("不指定题库") }
                    }
                }
                if (!questionOnly && pickBank) items(banks) { b ->
                    TextButton(onClick = {
                        draft = draft.copy(bankId = b.id)
                        pickBank = false
                    }) { Text(b.name + " · " + b.groupName) }
                }
                item { NoteField("学科", draft.subject) { draft = draft.copy(subject = it); error = "" } }
                item { NoteField("章节", draft.chapter) { draft = draft.copy(chapter = it); error = "" } }
                item { NoteField("标签（逗号分隔）", tagText, 1620) { tagText = it; error = "" } }
                item { NoteField("来源（选填）", draft.origin) { draft = draft.copy(origin = it); error = "" } }
                items(draft.sources) { src -> Text("关联 · " + src.label, style = MaterialTheme.typography.bodyMedium) }
                if (!questionOnly && chosen != null) {
                    item {
                        TextButton(onClick = { pickQuestion = !pickQuestion; pickBank = false }) {
                            Text(if (pickQuestion) "收起选题" else "从题库关联题目")
                        }
                    }
                    if (pickQuestion) {
                        item { NoteField("查找题号或题干", search) { search = it } }
                        items(filtered) { q ->
                            TextButton(onClick = {
                                val src = KnowledgeFormat.source(chosen, q)
                                if (src.resolve(banks) == null) error = "题目编号不唯一，无法安全关联。"
                                else {
                                    draft = draft.withLinks(draft.sources + src)
                                    error = ""
                                    pickQuestion = false
                                }
                            }) { Text(q.number + "  " + q.question.take(84)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteField(label: String, value: String, max: Int = 80, onValue: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= max) onValue(it) }, singleLine = true,
        label = { Text(label) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(FlowTokens.NestedControl))
}
