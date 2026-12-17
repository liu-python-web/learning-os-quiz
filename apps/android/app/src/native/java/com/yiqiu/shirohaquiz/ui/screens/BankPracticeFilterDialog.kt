package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.practiceTypeKey
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing

private fun filterTypeLabel(key: String): String = when (key) {
    "CALCULATION" -> "计算题"
    QuestionType.SHORT.name -> "简答／未细分"
    else -> bankQuestionTypeLabel(QuestionType.valueOf(key))
}

internal fun chapterLabel(key: String): String = when (key) {
    "" -> "未分类"
    "全部", "未分类" -> "章节「$key」"
    else -> key
}

@Composable
internal fun BankPracticeFilterDialog(
    bank: QuizBank,
    chapter: String?,
    type: String?,
    onChapter: (String?) -> Unit,
    onType: (String?) -> Unit,
    onDismiss: () -> Unit,
    onOpenPracticeSession: () -> Unit
) {
    val pool = QuizRepository.activePracticePoolSources(bank)
    val chapters = remember(pool) {
        pool.groupBy { it.question.category.trim() }
            .entries.sortedBy { it.key.isEmpty() } // Keep the imported order, with uncategorized last.
    }
    val chapterPool = if (chapter == null) pool else pool.filter { it.question.category.trim() == chapter }
    val types = chapterPool.map { it.question.practiceTypeKey() }.distinct()
    val matching = if (type == null) chapterPool else chapterPool.filter { it.question.practiceTypeKey() == type }
    val recorded = QuizRepository.practiceRecordedQuestionIds(bank.id)
    val filtered = chapter != null || type != null
    val startLabel = if (chapter != null) "新开章节练习" else "新开题型练习"
    val checkpoint = if (filtered) QuizRepository.practiceResumeInfo(bank.id, chapter, type) else null
    var confirmReplacement by rememberSaveable(bank.id) { mutableStateOf(false) }
    var resumeFailed by rememberSaveable(bank.id) { mutableStateOf(false) }
    val hasOtherPractice = QuizRepository.practiceQuestions.isNotEmpty() && !QuizRepository.hasActivePracticeCheckpoint

    fun start() {
        if (matching.isEmpty() || !filtered) return
        val label = listOfNotNull(
            bank.name, if (chapter != null) "章节练习" else "分类练习",
            chapter?.let(::chapterLabel), type?.let(::filterTypeLabel)
        ).joinToString(" · ")
        val started = QuizRepository.startPracticeSession(
            questionCount = matching.size,
            allowedTypes = matching.map { it.question.type }.toSet(),
            sourceItems = matching,
            sourceLabel = label,
            sessionScopeType = QuizRepository.PRACTICE_SCOPE_BANK,
            sessionScopeName = label,
            randomize = false,
            practiceMode = if (QuizRepository.practiceReciteModeEnabled) QuizRepository.PRACTICE_MODE_INSTANT
                else QuizRepository.preferredPracticeMode,
            checkpointChapter = chapter,
            checkpointType = type
        )
        if (started) {
            confirmReplacement = false
            onOpenPracticeSession()
        }
    }

    if (confirmReplacement) {
        AlertDialog(
            onDismissRequest = { confirmReplacement = false },
            title = { Text("新开练习？") },
            text = { Text(if (hasOtherPractice) "当前会话中已提交的作答会保存。"
                else "只替换这个筛选范围的草稿。已提交的作答会记入学习记录，其他章节和全库进度不受影响。") },
            confirmButton = {
                Button(enabled = matching.isNotEmpty(), onClick = ::start) { Text("确认新开练习") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmReplacement = false
                    if (hasOtherPractice) onOpenPracticeSession()
                }) { Text(if (hasOtherPractice) "继续当前练习" else "取消") }
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("按章节练习") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
                ) {
                    if (chapter == null) {
                        Text("选择一个章节。也可以只按题型练习。")
                        for ((key, items) in chapters) {
                            val done = items.count { it.question.id in recorded }
                            OutlinedButton(
                                onClick = {
                                    onChapter(key)
                                    if (type != null && items.none { it.question.practiceTypeKey() == type }) onType(null)
                                    resumeFailed = false
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(vertical = ShirohaSpacing.Xs)) {
                                    Text(chapterLabel(key), style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${items.size} 题 · 已作答 $done/${items.size}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        Text("章节：${chapterLabel(chapter)}", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onChapter(null); onType(null); resumeFailed = false }) {
                            Text("更换章节")
                        }
                    }
                    PracticeFilterChoice("题型", type, types, ::filterTypeLabel, {
                        onType(it)
                        resumeFailed = false
                    })
                    Text("符合条件：${matching.size} 题")
                    if (filtered) Text("本范围已作答 ${matching.count { it.question.id in recorded }}/${matching.size}")
                    if (checkpoint?.canResume == true) {
                        Button(
                            onClick = {
                                if (QuizRepository.resumeBankPractice(bank.id, chapter, type)) {
                                    onOpenPracticeSession()
                                } else {
                                    resumeFailed = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("继续上次 · ${checkpoint.done}/${checkpoint.total}") }
                    }
                    if (resumeFailed || checkpoint?.canResume == false) {
                        Text("部分题目已修改或删除，无法继续这次练习。新开时会保留已提交的作答。")
                    }
                }
            },
            confirmButton = {
                val newPractice: () -> Unit = {
                    if (checkpoint != null || hasOtherPractice) confirmReplacement = true else start()
                }
                if (checkpoint?.canResume == true) {
                    TextButton(enabled = matching.isNotEmpty(), onClick = newPractice) { Text(startLabel) }
                } else {
                    Button(enabled = filtered && matching.isNotEmpty(), onClick = newPractice) { Text(startLabel) }
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
        )
    }
}

@Composable
internal fun PracticeFilterChoice(
    name: String,
    selected: String?,
    values: List<String>,
    label: (String) -> String,
    onSelect: (String?) -> Unit,
    allLabel: String = "全部",
    showAll: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text("$name：${selected?.let(label) ?: allLabel}") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val choices = if (showAll) listOf(null) + values else values
            for (value in choices) {
                DropdownMenuItem(
                    text = { Text(value?.let(label) ?: allLabel) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}
