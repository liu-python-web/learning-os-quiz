package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository

private fun Question.practiceTypeKey(): String = when {
    type == QuestionType.SHORT && tags.any {
        it.trim() in setOf("源题型:计算题", "源题型：计算题")
    } -> "CALCULATION"
    else -> type.name
}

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
    val chapters = pool.map { it.question.category.trim() }.distinct()
    val types = pool.map { it.question.practiceTypeKey() }.distinct()
    val matching = pool.filter {
        (chapter == null || it.question.category.trim() == chapter) &&
            (type == null || it.question.practiceTypeKey() == type)
    }
    var confirmReplacement by rememberSaveable(bank.id) { mutableStateOf(false) }
    val hasOtherPractice = QuizRepository.practiceQuestions.isNotEmpty() && !QuizRepository.hasActivePracticeCheckpoint

    fun start() {
        if (matching.isEmpty()) return
        val label = listOfNotNull(
            bank.name, "分类练习", chapter?.let(::chapterLabel), type?.let(::filterTypeLabel)
        )
            .joinToString(" · ")
        val started = QuizRepository.startPracticeSession(
            questionCount = matching.size,
            allowedTypes = matching.map { it.question.type }.toSet(),
            sourceItems = matching,
            sourceLabel = label,
            sessionScopeType = QuizRepository.PRACTICE_SCOPE_BANK,
            sessionScopeName = label,
            randomize = false,
            practiceMode = if (QuizRepository.practiceReciteModeEnabled) QuizRepository.PRACTICE_MODE_INSTANT
                else QuizRepository.preferredPracticeMode
        )
        if (started) {
            confirmReplacement = false
            onOpenPracticeSession()
        }
    }

    if (confirmReplacement) {
        AlertDialog(
            onDismissRequest = { confirmReplacement = false },
            title = { Text("开始新的分类练习？") },
            text = { Text(if (hasOtherPractice) "开始新练习会结束当前会话，保留已提交的作答。"
                else "同一题库已提交的作答会保存为学习记录，未提交的草稿将被替换。") },
            confirmButton = {
                Button(enabled = matching.isNotEmpty(), onClick = ::start) { Text("确认开始新练习") }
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
            title = { Text("分类刷题") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PracticeFilterChoice("章节", chapter, chapters, ::chapterLabel, onChapter)
                    PracticeFilterChoice("题型", type, types, ::filterTypeLabel, onType)
                    Text("符合条件：${matching.size} 题")
                    TextButton(
                        enabled = chapter != null || type != null,
                        onClick = { onChapter(null); onType(null) }
                    ) { Text("清空筛选") }
                }
            },
            confirmButton = {
                Button(enabled = matching.isNotEmpty(), onClick = {
                    if (QuizRepository.practiceResumeInfo(bank.id) != null || hasOtherPractice) {
                        confirmReplacement = true
                    } else start()
                }) { Text("开始分类练习") }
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
