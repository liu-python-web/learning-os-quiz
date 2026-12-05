package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.QUESTION_REVISION_MAX_BYTES
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.RevisionPreview
import com.yiqiu.shirohaquiz.util.SafeZipReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry

@Composable
internal fun QuestionRevisionImport(onStatus: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<RevisionPreview?>(null) }
    var reading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            reading = true
            val changes = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use {
                        SafeZipReader.readEntryBytes(it, ZipEntry("revision.json"), QUESTION_REVISION_MAX_BYTES.toLong())
                    } ?: error("无法读取修订文件。")
                    QuizRepository.decodeQuestionRevisions(bytes)
                }
            }
            reading = false
            changes.onSuccess { preview = QuizRepository.previewQuestionRevisions(it) }
                .onFailure { error ->
                    val detail = if (error is IllegalArgumentException && error.message?.startsWith("ZIP ") != true) {
                        error.message
                    } else null
                    onStatus("修订读取失败：${detail ?: "请检查文件是否可读且不超过 2 MiB。"}")
                }
        }
    }
    TextButton(enabled = !reading, onClick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
        Text(if (reading) "正在读取修订…" else "导入修订")
    }
    preview?.let { reviewed ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("核对题目修订") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Text("待更新 ${reviewed.pending} 题 · 已是目标 ${reviewed.skipped} 题 · 冲突 ${reviewed.conflicts} 题")
                        if (reviewed.conflicts > 0) Text("请先解决冲突。当前修订无法保存。")
                    }
                    items(reviewed.rows) { row ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                listOf(row.bankName.ifBlank { row.change.bankId }, row.number, row.change.questionId)
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.titleSmall
                            )
                            row.conflict?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            row.change.fields.forEach { (field, desired) ->
                                val current = row.current[field]
                                if (current == desired) Text("${field.label}已是目标值")
                                else {
                                    Text("${field.label}基线\n${row.change.expected.getValue(field)}")
                                    if (current != null && current != row.change.expected[field]) {
                                        Text("本机${field.label}\n$current")
                                    }
                                    Text("修订${field.label}\n$desired")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = reviewed.conflicts == 0 && reviewed.pending > 0, onClick = {
                    preview = null
                    runCatching { QuizRepository.applyQuestionRevisions(context, reviewed) }
                        .onSuccess { onStatus("已更新 ${it.pending} 题 · 已是目标 ${it.skipped} 题") }
                        .onFailure { error ->
                            onStatus("修订保存失败：${error.message ?: "请重新打开修订检查。"}")
                        }
                }) { Text("确认应用修订") }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("取消") } }
        )
    }
}
