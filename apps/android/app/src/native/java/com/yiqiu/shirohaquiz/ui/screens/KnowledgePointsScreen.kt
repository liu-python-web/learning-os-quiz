package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.knowledge.KnowledgeFormat
import com.yiqiu.shirohaquiz.knowledge.KnowledgeNotebook
import com.yiqiu.shirohaquiz.knowledge.KnowledgePoint
import com.yiqiu.shirohaquiz.knowledge.KnowledgePreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun KnowledgePointsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val notebook = remember(context) { KnowledgeNotebook(context) }
    val scope = rememberCoroutineScope()
    var points by remember { mutableStateOf<List<KnowledgePoint>>(emptyList()) }
    var ready by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf("list") }
    var subject by rememberSaveable { mutableStateOf("") }
    var chapter by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<KnowledgePreview?>(null) }
    LaunchedEffect(notebook) {
        runCatching { withContext(Dispatchers.IO) { notebook.read() } }.onSuccess {
            points = it
            ready = true
        }.onFailure { message = "知识点读取失败。未修改已有记录。" }
    }
    fun save(additions: List<KnowledgePoint>, imported: Boolean) {
        if (!ready || pending) return
        pending = true
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { notebook.add(additions) to notebook.read() }
            }.onSuccess { (added, updated) ->
                points = updated
                message = if (added > 0) "已新增 ${added} 条知识点" else "已有同名知识点，未覆盖"
                if (added > 0 || imported) {
                    mode = "list"
                    if (imported) { input = ""; preview = null } else { title = ""; note = "" }
                }
            }.onFailure { message = "保存失败或达到 2000 条上限。请重新打开检查。" }
            pending = false
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TextButton(onClick = onBack) { Text("返回我的") }
            Text("知识点", style = MaterialTheme.typography.headlineMedium)
            Text("刷题时点解析旁的「记知识点」，在这里按章节回看。笔记仅存本机，不随题库备份。")
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { mode = "list" }) { Text("查看") }
                TextButton(onClick = { mode = "manual" }, enabled = ready) { Text("手动新增") }
                TextButton(onClick = { mode = "import" }, enabled = ready) { Text("AI 建议导入") }
            }
        }
        when (mode) {
            "manual" -> item {
                val candidate = KnowledgeFormat.point(subject, chapter, title, note)
                OutlinedTextField(subject, { if (it.length <= 80) subject = it }, label = { Text("学科（可填新名称）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(chapter, { if (it.length <= 80) chapter = it }, label = { Text("章节（可填新名称）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(title, { if (it.length <= 80) title = it }, label = { Text("知识点名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { if (it.length <= 2000) note = it }, label = { Text("笔记（选填）") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Button(onClick = { candidate?.let { save(listOf(it), false) } }, enabled = candidate != null && !pending) { Text("保存知识点") }
            }
            "import" -> {
                item {
                    Text("从学习记录中选出指定日期和题库的作答情况，只提供你愿意分享的摘要。在外部 AI 中使用下方提示词，再把结果粘贴回来。本应用不会自动发送学习记录。")
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(KnowledgeFormat.Prompt))
                        message = "已复制提示词"
                    }) { Text("复制 AI 提示词") }
                    OutlinedTextField(input, {
                        if (it.length <= KnowledgeFormat.MaxInput) { input = it; preview = null }
                        else message = "文本超过长度上限"
                    }, label = { Text("粘贴知识点 JSON") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { preview = KnowledgeFormat.preview(input, points) }, enabled = input.isNotBlank() && !pending) { Text("检查并预览") }
                    preview?.let {
                        Text(it.error ?: "可新增 ${it.additions.size} 条 · 重复 ${it.duplicates} 条 · 无效 ${it.invalid} 条")
                    }
                }
                items(preview?.additions.orEmpty()) { Text("${it.subject} / ${it.chapter} / ${it.title}\n${it.note}") }
                item {
                    val additions = preview?.additions.orEmpty()
                    Button(onClick = { save(additions, true) }, enabled = additions.isNotEmpty() && !pending) { Text("确认新增，不覆盖已有笔记") }
                }
            }
            else -> {
                if (ready && points.isEmpty()) item { Text("还没有知识点。答题后，在解析旁记下你的第一条心得。") }
                points.groupBy { it.subject }.forEach { (subjectName, subjectPoints) ->
                    item { Text(subjectName, style = MaterialTheme.typography.titleLarge) }
                    subjectPoints.groupBy { it.chapter }.forEach { (chapterName, chapterPoints) ->
                        item { Text(chapterName, style = MaterialTheme.typography.titleMedium) }
                        items(chapterPoints) {
                            val source = it.source
                            if (source == null) {
                                ListItem(headlineContent = { Text(it.title) },
                                    supportingContent = if (it.note.isBlank()) null else ({ Text(it.note) }))
                            } else {
                                PracticeKnowledgeReview(source, it.note)
                            }
                        }
                    }
                }
            }
        }
    }
}
