package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.BuildConfig
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.pressFeedback
import com.yiqiu.shirohaquiz.ui.theme.FlowTokens
import java.util.Calendar
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.rounded.PlayArrow

@Composable
fun HomeScreen(
    onGoImport: () -> Unit,
    onGoPractice: () -> Unit,
    onStartBank: (String) -> Unit,
    onResumeBank: (String) -> Unit,
    onGoExam: () -> Unit,
    onOpenBankList: () -> Unit,
    onOpenBankDetail: (String) -> Unit,
    onOpenWrongBook: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecords: () -> Unit
) {
    val context = LocalContext.current
    var showPracticeSettings by rememberSaveable { mutableStateOf(false) }
    val activePractice = QuizRepository.practiceQuestions.isNotEmpty()
    val activeExam = QuizRepository.examQuestions.isNotEmpty() && !QuizRepository.examFinished
    val banks = QuizRepository.banks.toList()
    val banksById = banks.associateBy { it.id }
    val commonBanks = buildList {
        QuizRepository.studyRecords.take(20).forEach { record ->
            record.bankId?.let { banksById[it]?.let { bank -> add(bank) } }
            record.questionResults.forEach { result -> result.sourceBankId?.let { banksById[it]?.let { bank -> add(bank) } } }
        }
        addAll(QuizRepository.currentPracticeScopeBanks())
        addAll(banks)
    }.distinctBy { it.id }
    val recentBank = commonBanks.firstOrNull { QuizRepository.practiceAvailableQuestionCount(it) > 0 }
    val savedPractice = if (activePractice || activeExam) null else commonBanks.asSequence()
        .mapNotNull { bank -> QuizRepository.practiceResumeInfo(bank.id)?.takeIf { it.canResume }?.let { bank to it } }
        .firstOrNull()
    // These are saved session records, not a live count of answers in incomplete sessions.
    val now = System.currentTimeMillis()
    val todayStart = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val todaySessions = QuizRepository.studyRecords.count { it.timestamp in todayStart..now }
    val dueCount = if (QuizRepository.wrongBookSmartReviewEnabled) {
        QuizRepository.todayWrongBookSmartReviewCount()
    } else {
        QuizRepository.wrongBookActiveCount()
    }

    if (showPracticeSettings) {
        AlertDialog(
            onDismissRequest = { showPracticeSettings = false },
            title = { Text("练习设置") },
            text = {
                PreferenceSwitchRow(
                    title = "背题模式",
                    desc = "下次新开练习时直接查看答案与解析，不提交、不评分。",
                    checked = QuizRepository.practiceReciteModeEnabled,
                    onCheckedChange = { QuizRepository.setPracticeReciteModeEnabled(context, it) }
                )
            },
            confirmButton = { TextButton(onClick = { showPracticeSettings = false }) { Text("完成") } },
            dismissButton = {
                if (!activePractice && recentBank != null) {
                    TextButton(onClick = {
                        showPracticeSettings = false
                        onGoPractice()
                    }) { Text("自选练习") }
                }
            }
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = LocalDockInset.current).padding(horizontal = FlowTokens.Inset, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("学习", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        // The comparison card is only compiled into explicitly opted-in diagnostic builds.
        if (BuildConfig.LATEX_COMPARISON_ENABLED) LatexComparisonCard(onGoPractice)

        Surface(
            modifier = Modifier.fillMaxWidth().glaze(RoundedCornerShape(24.dp), true),
            shape = RoundedCornerShape(24.dp),
            color = panelColor()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(FlowTokens.Guide)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("今日学习", modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { showPracticeSettings = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("练习设置")
                    }
                }
                if (activePractice) {
                    Text(QuizRepository.practiceSourceLabel, style = MaterialTheme.typography.titleLarge)
                    val count = QuizRepository.practiceQuestions.size
                    val position = (QuizRepository.practiceIndex + 1).coerceIn(1, count.coerceAtLeast(1))
                    Text("第 $position / $count 题", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(
                        progress = { position.toFloat() / count.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HomePrimary("继续练习", onGoPractice)
                } else if (activeExam) {
                    Text("模考进行中", style = MaterialTheme.typography.titleLarge)
                    HomePrimary("继续模考", onGoExam)
                } else if (savedPractice != null) {
                    val (bank, progress) = savedPractice
                    Text(bank.name, style = MaterialTheme.typography.titleLarge)
                    Text("已完成 ${progress.done} / ${progress.total} 题", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HomePrimary("继续上次练习") { onResumeBank(bank.id) }
                } else if (recentBank != null) {
                    Text(recentBank.name, style = MaterialTheme.typography.titleLarge)
                    HomePrimary("开始练习") { onStartBank(recentBank.id) }
                } else {
                    Text("从第一份题库开始", style = MaterialTheme.typography.titleLarge)
                    HomePrimary("导入题库", onGoImport)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudyMetric("学习记录", "$todaySessions 次", "今日", Modifier.weight(1f), onOpenRecords)
            StudyMetric("错题本", "$dueCount 题", if (QuizRepository.wrongBookSmartReviewEnabled) "今日到期" else "待复习", Modifier.weight(1f), onOpenWrongBook)
        }
        if (commonBanks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("常用题库", Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenBankList, modifier = Modifier.heightIn(min = 48.dp)) { Text("全部题库") }
                }
                commonBanks.take(3).forEach { bank ->
                    HomeLink(bank.name, bank.groupName, Icons.Rounded.AutoStories) { onOpenBankDetail(bank.id) }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("学习工具", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (!activeExam || activePractice) HomeLink(if (activeExam) "继续模考" else "模拟考试", null, Icons.Rounded.Timer, onGoExam)
            HomeLink("收藏夹", null, Icons.Rounded.Star, onOpenFavorites)
        }
    }
}

internal val LearningBankOptionShape = RoundedCornerShape(FlowTokens.Entry)

@Composable
private fun HomePrimary(text: String, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).then(pressFeedback(interactions)),
        interactionSource = interactions,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) {
        Icon(Icons.Rounded.PlayArrow, null)
        Spacer(Modifier.width(6.dp))
        Text(text)
    }
}

@Composable
private fun HomeLink(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit) {
    val supporting: (@Composable () -> Unit)? = if (subtitle.isNullOrBlank()) null else ({ Text(subtitle) })
    val interactions = remember { MutableInteractionSource() }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = supporting,
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = wallpaperRowColor()),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(LearningBankOptionShape).clickable(interactionSource = interactions,
                indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .then(pressFeedback(interactions))
    )
}
