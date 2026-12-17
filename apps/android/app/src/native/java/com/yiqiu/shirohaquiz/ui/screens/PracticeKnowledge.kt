package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.yiqiu.shirohaquiz.ui.theme.FlowTokens
import com.yiqiu.shirohaquiz.ui.components.rootEntryMotion
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.imagesAt
import com.yiqiu.shirohaquiz.knowledge.KnowledgePoint
import com.yiqiu.shirohaquiz.knowledge.KnowledgeNotebook
import com.yiqiu.shirohaquiz.knowledge.PracticeSource
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.components.QuestionImagesBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

/** The same question ID may occur in two banks; duplicate references count only once per note. */
internal fun practiceNoteCounts(points: List<KnowledgePoint>): Map<Pair<String, String>, Int> {
    val counts = mutableMapOf<Pair<String, String>, Int>()
    points.forEach { point ->
        point.sources.asSequence().filter { it.bankId.isNotBlank() && it.questionId.isNotBlank() }
            .map { it.bankId to it.questionId }.distinct().forEach { ref ->
                counts[ref] = (counts[ref] ?: 0) + 1
            }
    }
    return counts
}

/** Parse on IO, only once on entry and after a successful notebook write, never per question. */
@Composable
internal fun rememberPracticeNoteCounts(): Map<Pair<String, String>, Int>? {
    val context = LocalContext.current
    val notebook = remember(context) { KnowledgeNotebook(context) }
    val revision by KnowledgeNotebook.revision.collectAsState()
    var counts by remember(notebook) { mutableStateOf<Map<Pair<String, String>, Int>?>(null) }
    LaunchedEffect(notebook, revision) {
        counts = try {
            withContext(Dispatchers.IO) { practiceNoteCounts(notebook.read()) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A failed read must not mislabel the question as having no notes.
            null
        }
    }
    return counts
}

@Composable
internal fun PracticeNoteEntry(
    counts: Map<Pair<String, String>, Int>?, bank: QuizBank?, question: Question, onOpen: () -> Unit
) {
    val linkable = !bank?.id.isNullOrBlank() && question.id.isNotBlank()
    val count = counts?.get(bank?.id.orEmpty() to question.id) ?: 0
    OutlinedButton(
        onClick = onOpen,
        modifier = Modifier.heightIn(min = FlowTokens.TouchMin),
        shape = RoundedCornerShape(FlowTokens.NestedControl),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(when {
            !linkable || counts == null -> "知识点"
            count > 0 -> "已记录知识点 · $count"
            else -> "记录知识点"
        })
    }
}

@Composable
internal fun PracticeNotesOverlay(bank: QuizBank?, question: Question, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val linkable = !bank?.id.isNullOrBlank() && question.id.isNotBlank()
    Surface(
        modifier = Modifier.fillMaxSize().semantics { paneTitle = "本题知识点" },
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxSize().then(rootEntryMotion("practiceNotes", true))) {
                if (!linkable) Text("未能唯一确定原题，仍可保存独立笔记。",
                    modifier = Modifier.padding(horizontal = FlowTokens.Inset, vertical = FlowTokens.Guide))
                KnowledgePanel(onClose = onClose, bank = bank.takeIf { linkable },
                    question = question.takeIf { linkable }, questionOnly = true)
            }
        }
    }
}

/** A read-only lookup: never start a new session, move the user's checkpoint, or grade a question. */
@Composable
internal fun PracticeKnowledgeReview(source: PracticeSource, note: String) {
    var open by rememberSaveable(source, note) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(source.label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (note.isNotBlank()) MathText(text = note, style = MaterialTheme.typography.bodyLarge)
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
