package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.knowledge.*
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.theme.FlowTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private enum class NotePage { LIST, DETAIL, EDIT, SUGGESTIONS, ARCHIVE }

@Composable
internal fun KnowledgePointsScreen(onBack: () -> Unit) = KnowledgePanel(onClose = onBack)

/** No practice navigation or grading here. Callers can overlay this panel over a live question. */
@Composable
internal fun KnowledgePanel(
    onClose: () -> Unit, bank: QuizBank? = null, question: Question? = null,
    sharedText: String? = null, startEditor: Boolean = false, questionOnly: Boolean = question != null
) {
    val context = LocalContext.current
    val store = remember(context) { KnowledgeNotebook(context) }
    val scope = rememberCoroutineScope()
    val revision by KnowledgeNotebook.revision.collectAsState()
    val current = remember(bank?.id, question?.id) { question?.let { KnowledgeFormat.source(bank, it) } }
    val direct = sharedText != null || startEditor
    var page by remember { mutableStateOf(if (direct) NotePage.EDIT else NotePage.LIST) }
    var selected by remember { mutableStateOf<KnowledgePoint?>(null) }
    var ai by remember { mutableStateOf(sharedText != null) }
    var points by remember { mutableStateOf<List<KnowledgePoint>?>(null) }
    var loadedRevision by remember { mutableStateOf(-1L) }
    var pending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var term by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    val banks = QuizRepository.banks.toList()

    fun publish(snapshot: Pair<Long, List<KnowledgePoint>>) {
        if (snapshot.first >= loadedRevision) {
            loadedRevision = snapshot.first
            points = snapshot.second.asReversed()
        }
    }
    LaunchedEffect(store, revision) {
        if (points != null && loadedRevision >= revision) return@LaunchedEffect
        val requestedRevision = revision
        try {
            publish(withContext(Dispatchers.IO) { store.readSnapshot() })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (loadedRevision < requestedRevision) {
                points = null
                message = "本机笔记读取失败，已停止修改，原数据仍保留。"
            }
        }
    }
    fun list(feedback: String = "") {
        selected = null
        page = NotePage.LIST
        term = ""
        confirming = false
        favorites = false
        message = feedback
    }
    fun back() {
        if (pending) return
        when {
            confirming -> confirming = false
            page == NotePage.LIST || direct -> onClose()
            page == NotePage.EDIT && selected != null -> { page = NotePage.DETAIL; message = "" }
            else -> list()
        }
    }
    BackHandler { back() }

    fun <T> write(action: () -> T, done: (T) -> Unit) {
        if (pending || points == null) return
        pending = true
        message = ""
        scope.launch {
            try {
                val (result, snapshot) = withContext(Dispatchers.IO) { action() to store.readSnapshot() }
                // Publish committed rows before an action returns to the list. A rapid
                // reopen must not use the previous note held by a pending reload.
                publish(snapshot)
                done(result)
            } catch (e: CancellationException) {
                throw e
            } catch (_: KnowledgeDuplicate) {
                message = "已有相同笔记，未重复保存。"
            } catch (_: KnowledgeConflict) {
                message = "笔记刚刚发生变化，未覆盖。请返回列表重新打开。"
            } catch (_: Exception) {
                message = "未能保存。请检查存储空间、笔记内容或本机上限（2000 条、16 MiB）。"
            } finally {
                pending = false
            }
        }
    }

    val ready = points != null && !pending
    val record = selected
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize().padding(horizontal = FlowTokens.Entry)) content@{
            if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp))
            if (page == NotePage.EDIT) {
                NoteEditor(record, bank, question, sharedText.orEmpty(), ai, ready, ::back, questionOnly = questionOnly) { updated ->
                    write({ store.save(record, updated) }) {
                        if (direct) onClose() else list("已保存知识点")
                    }
                }
                return@content
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = ::back, enabled = !pending) {
                    Text(if (page != NotePage.LIST) "返回" else if (questionOnly) "关闭" else "返回我的")
                }
                Text(when (page) {
                    NotePage.SUGGESTIONS -> "AI 建议导入"
                    NotePage.ARCHIVE -> "笔记备份"
                    NotePage.DETAIL -> if (record?.isAi == true) "AI 对话笔记" else "知识点详情"
                    else -> if (questionOnly) "本题知识点" else "知识点"
                }, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                if (record != null && page == NotePage.DETAIL) {
                    TextButton(onClick = { confirming = false; page = NotePage.EDIT; message = "" }, enabled = ready) {
                        Text("编辑")
                    }
                }
            }

            when (page) {
                NotePage.LIST -> {
                    val visible = remember(points, term, current, favorites, questionOnly, banks) {
                        points.orEmpty().filter { point ->
                            if (questionOnly) current != null && point.linkedTo(current.bankId, current.questionId)
                            else (!favorites || point.favorite) &&
                                (point.matches(term) || banks.any { it.id == point.bankId && it.name.contains(term.trim(), true) })
                        }
                    }
                    key(page) {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = FlowTokens.Guide),
                            verticalArrangement = Arrangement.spacedBy(FlowTokens.Guide)) {
                            item {
                                if (questionOnly) {
                                    Button(onClick = { ai = false; page = NotePage.EDIT; message = "" },
                                        enabled = ready, modifier = Modifier.fillMaxWidth()) {
                                        Text("添加知识点")
                                    }
                                } else {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { ai = true; page = NotePage.EDIT; message = "" },
                                            enabled = ready, modifier = Modifier.weight(1f)) { Text("导入 AI 笔记") }
                                        OutlinedButton(onClick = { ai = false; page = NotePage.EDIT; message = "" },
                                            enabled = ready, modifier = Modifier.weight(1f)) { Text("手动新增") }
                                    }
                                }
                            }
                            if (!questionOnly) {
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(term, { term = it.take(160) }, singleLine = true,
                                            label = { Text("搜索标题、正文或标签") }, modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(FlowTokens.NestedControl))
                                        TextButton(onClick = { favorites = !favorites }) {
                                            Text(if (favorites) "看全部" else "只看收藏")
                                        }
                                    }
                                }
                                item {
                                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                                        TextButton(onClick = { page = NotePage.SUGGESTIONS; message = "" },
                                            enabled = ready) { Text("AI 建议导入") }
                                        TextButton(onClick = { page = NotePage.ARCHIVE; message = "" },
                                            enabled = ready) { Text("笔记备份与恢复") }
                                    }
                                }
                            }
                            if (points == null) item { Text("暂未载入笔记") }
                            else if (visible.isEmpty()) item {
                                Text(when {
                                    favorites || term.isNotBlank() -> "没有匹配的笔记。"
                                    questionOnly -> "本题还没有笔记。"
                                    else -> "保存一段 AI 解答，或在做题时记下自己的理解。"
                                }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            items(visible, key = { it.id }) { p ->
                                val bankName = banks.firstOrNull { it.id == p.bankId }?.name
                                Surface(shape = RoundedCornerShape(FlowTokens.Container),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                    Column(Modifier.fillMaxWidth().padding(FlowTokens.Entry),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text((if (p.favorite && !questionOnly) "★ " else "") + p.title,
                                            style = MaterialTheme.typography.titleMedium, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis)
                                        if (!questionOnly) Text(listOfNotNull(if (p.isAi) "AI" else null, bankName ?: p.subject, p.chapter)
                                            .joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (p.note.isNotBlank()) Text(p.note.take(160),
                                            style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis)
                                        TextButton(onClick = {
                                            selected = p; page = NotePage.DETAIL; message = ""
                                        }, enabled = ready) { Text("查看笔记") }
                                    }
                                }
                            }
                        }
                    }
                }
                NotePage.DETAIL -> if (record != null) {
                    if (questionOnly) CompactNoteDetails(record)
                    else NoteDetails(record, banks, ready, confirming,
                        onFavorite = {
                            write({ store.save(record, record.copy(favorite = !record.favorite)) }) { selected = it }
                        },
                        onUnlink = { source ->
                            write({ store.save(record, record.withLinks(record.sources.filterNot {
                                it.identity == source.identity
                            })) }) { next ->
                                selected = next; message = "已解除关联，笔记仍保留"
                            }
                        },
                        onConfirm = { confirming = it },
                        onDelete = { write({ store.delete(record) }) { list("笔记已删除") } },
                        onMessage = { message = it })
                }
                NotePage.SUGGESTIONS, NotePage.ARCHIVE -> {
                    val restoring = page == NotePage.ARCHIVE
                    NoteTransfer(points.orEmpty(), restoring, ready, { message = it }) { added ->
                        write({ if (restoring) store.restore(added) else store.add(added) }) { list("已新增 ${it} 条知识点") }
                    }
                }
                NotePage.EDIT -> Unit
            }
        }
    }
}

/** Read the current question's note without management or export controls. */
@Composable
private fun CompactNoteDetails(point: KnowledgePoint) {
    val body = remember(point.title, point.note) { KnowledgeFormat.readingBody(point.title, point.note) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(point.title, style = MaterialTheme.typography.headlineSmall) }
        if (body.isNotBlank()) noteMarkdown(body)
    }
}

@Composable
private fun NoteDetails(
    point: KnowledgePoint, banks: List<QuizBank>, ready: Boolean,
    confirming: Boolean, onFavorite: () -> Unit, onUnlink: (PracticeSource) -> Unit,
    onConfirm: (Boolean) -> Unit, onDelete: () -> Unit, onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) scope.launch {
            val success = runCatching {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { out ->
                        out.appendLine("# ${point.title}")
                        out.appendLine()
                        out.appendLine(listOf(point.subject, point.chapter, point.origin).filter(String::isNotBlank).joinToString(" · "))
                        if (point.tags.isNotEmpty()) out.appendLine(point.tags.joinToString(" ") { "#$it" })
                        out.appendLine()
                        out.append(point.note)
                    }
                }
            }.isSuccess
            onMessage(if (success) "已导出 Markdown" else "导出失败，请检查所选位置。")
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(point.title, style = MaterialTheme.typography.headlineSmall)
            val name = banks.firstOrNull { it.id == point.bankId }?.name
            Text(listOfNotNull(name, point.subject, point.chapter, point.origin).filter(String::isNotBlank)
                .joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            if (point.tags.isNotEmpty()) Text(point.tags.joinToString(" ") { "#$it" })
            val fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            val created = if (point.createdAt > 0L) fmt.format(Date(point.createdAt)) else "旧版未记录"
            val updated = if (point.updatedAt > 0L) fmt.format(Date(point.updatedAt)) else "旧版未记录"
            Text("创建 $created · 修改 $updated", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(enabled = ready, onClick = onFavorite) { Text(if (point.favorite) "取消收藏" else "收藏") }
                TextButton(enabled = ready, onClick = { export.launch("Knowledge-${point.id.take(8)}.md") }) {
                    Text("导出 Markdown")
                }
            }
        }
        items(point.sources) { s ->
            PracticeKnowledgeReview(s, "")
            TextButton(enabled = ready, onClick = { onUnlink(s) }) {
                Text("解除与此题的关联")
            }
        }
        val visibleBody = KnowledgeFormat.readingBody(point.title, point.note)
        if (visibleBody.isNotBlank()) noteMarkdown(visibleBody)
        item {
            HorizontalDivider()
            if (confirming) {
                Text("确认永久删除这条笔记和全部题目关联？原题和答题记录会保留。")
                Row {
                    TextButton(onClick = { onConfirm(false) }) { Text("取消") }
                    TextButton(enabled = ready, onClick = onDelete) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
                }
            } else {
                TextButton(enabled = ready, onClick = { onConfirm(true) }) {
                    Text("永久删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun NoteTransfer(
    points: List<KnowledgePoint>, restoring: Boolean, ready: Boolean,
    onMessage: (String) -> Unit, onSave: (List<KnowledgePoint>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<KnowledgePreview?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val success = runCatching {
                withContext(Dispatchers.IO) {
                    val content = KnowledgeFormat.encode(KnowledgeNotebook(context).read())
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(content) }
                }
            }.isSuccess
            onMessage(if (success) "已导出知识点备份" else "未能导出，请检查所选位置。")
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            reading = true
            preview = null
            scope.launch {
                try {
                    preview = withContext(Dispatchers.IO) {
                        val text = checkNotNull(context.contentResolver.openInputStream(uri)).use { stream ->
                            val bytes = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            while (true) {
                                val n = stream.read(buf)
                                if (n < 0) break
                                require(bytes.size() + n <= KnowledgeFormat.MaxFileBytes)
                                bytes.write(buf, 0, n)
                            }
                            bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
                        }
                        KnowledgeFormat.backupPreview(text, points)
                    }
                    onMessage("")
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    onMessage("请选择本应用导出的知识点备份（16 MiB 以内）。未改动本机笔记。")
                } finally {
                    reading = false
                }
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)) {
        if (restoring) item {
            Text("知识点独立于题库备份。文件包含正文、标签和原题关联摘要，不含完整题库，请妥善保存。")
            Button(onClick = { export.launch("LearningOS-Notes.json") }, enabled = ready && !reading) {
                Text("导出全部笔记")
            }
            OutlinedButton(onClick = { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                enabled = ready && !reading) { Text(if (reading) "正在检查…" else "从备份恢复") }
            Text("仅选择可信的备份。同一 ID 的不同版本会跳过，不覆盖本机笔记。")
        } else item {
            Text("将你愿意分享的学习摘要与提示词交给 AI，再粘贴生成的知识点 JSON。应用不会自动发送学习记录。")
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(KnowledgeFormat.Prompt))
                onMessage("已复制提示词")
            }) { Text("复制 AI 提示词") }
            OutlinedTextField(input, {
                preview = null
                if (it.length <= KnowledgeFormat.MaxInput) { input = it; onMessage("") }
                else onMessage("文本超过长度上限")
            }, label = { Text("粘贴知识点 JSON") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
            Button(onClick = { preview = KnowledgeFormat.preview(input, points) }, enabled = input.isNotBlank() && ready) {
                Text("检查并预览")
            }
        }
        preview?.let { p ->
            item {
                val label = if (restoring) "冲突" else "无效"
                Text(p.error ?: "可新增 ${p.additions.size} 条 · 重复 ${p.duplicates} 条 · $label ${p.invalid} 条")
                Button(onClick = { onSave(p.additions) }, enabled = p.additions.isNotEmpty() && ready && !reading) {
                    Text("确认新增，不覆盖已有笔记")
                }
            }
            items(p.additions) { Text("${it.subject} / ${it.chapter} / ${it.title}\n${it.note.take(180)}") }
        }
    }
}
