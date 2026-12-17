package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.widget.Toast
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.runtime.DisposableEffect
import com.yiqiu.shirohaquiz.ui.components.StudySessionArrow
import com.yiqiu.shirohaquiz.ui.components.StudySessionFooter
import com.yiqiu.shirohaquiz.ui.components.StudySessionHeader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaMotion
import com.yiqiu.shirohaquiz.ui.theme.ShirohaRadius
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.focusProperties
import com.yiqiu.shirohaquiz.ui.theme.LocalInkDisplay
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yiqiu.shirohaquiz.R
import com.yiqiu.shirohaquiz.ai.AiSingleQuestionConversationMessage
import com.yiqiu.shirohaquiz.ai.AiSingleQuestionAnalysis
import com.yiqiu.shirohaquiz.ai.ShirohaAiClient
import com.yiqiu.shirohaquiz.importer.model.ClozeItem
import com.yiqiu.shirohaquiz.importer.model.ClozeSupport
import com.yiqiu.shirohaquiz.importer.model.MultiBlankSupport
import com.yiqiu.shirohaquiz.importer.parser.AnswerTokenParser
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.judgeOptionKey
import com.yiqiu.shirohaquiz.importer.model.withJudgeOptions
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuestionCheckResult
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.parsePracticeEditKeys
import com.yiqiu.shirohaquiz.state.validatePracticeQuestionEdit
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.AiAnalysisFillPanel
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.QuestionInkToolbar
import com.yiqiu.shirohaquiz.ui.components.rememberQuestionInkController
import com.yiqiu.shirohaquiz.ui.components.questionInkLayer
import com.yiqiu.shirohaquiz.ui.components.questionLegacyInkLayer
import com.yiqiu.shirohaquiz.ui.components.IllustrationHeroCard
import com.yiqiu.shirohaquiz.ui.components.MultiBlankAnswerEditor
import com.yiqiu.shirohaquiz.ui.components.ClozeAnswerEditor
import com.yiqiu.shirohaquiz.ui.components.ClozeAnswerInputs
import com.yiqiu.shirohaquiz.ui.components.MultiBlankAnswerInputs
import com.yiqiu.shirohaquiz.ui.components.NoticeCard
import com.yiqiu.shirohaquiz.ui.components.QuizOptionCard
import com.yiqiu.shirohaquiz.ui.components.QuizOptionResultStyle
import com.yiqiu.shirohaquiz.importer.model.imagesAt
import com.yiqiu.shirohaquiz.ui.components.QuestionImagesBlock
import com.yiqiu.shirohaquiz.ui.components.QuizSessionExitIconButton
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader
import com.yiqiu.shirohaquiz.ui.components.StatusChip
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.text.LatexDisplayFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PracticeScreen(
    onGoExam: () -> Unit = {},
    onOpenRecords: () -> Unit = {},
    onOpenQuickEdit: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    sessionUi: PracticeSessionUi = remember { PracticeSessionUi() }
) {
    val context = LocalContext.current
    val practiceScopeKey = QuizRepository.currentPracticeScopeKey()
    val practiceScopeLabel = QuizRepository.currentPracticeScopeLabel()
    val practiceScopeSummary = QuizRepository.currentPracticeScopeSummary()
    val autoNextScope = rememberCoroutineScope()
    val questionUi = sessionUi.forSeed(QuizRepository.practiceOptionShuffleSeed)
    val singleQuestionAiSessions = questionUi.singleQuestionAiSessions
    val missingAnswerAiReferences = questionUi.missingAnswerAiReferences
    DisposableEffect(questionUi) {
        onDispose {
            // Requests belong to the screen coroutine scope. Keep drafts and completed replies.
            singleQuestionAiSessions.toMap().forEach { (key, value) ->
                if (value.loadingAction != null) singleQuestionAiSessions[key] = value.copy(loadingAction = null)
            }
            missingAnswerAiReferences.toMap().forEach { (key, value) ->
                if (value.status == MissingAnswerAiReferenceStatus.LOADING) missingAnswerAiReferences.remove(key)
            }
        }
    }
    val practiceQuestions = QuizRepository.activePracticeQuestions()
    val question = QuizRepository.currentPracticeQuestion()
    val result = QuizRepository.practiceLastResult
    val isReciteMode = QuizRepository.isPracticeReciteMode
    val slashedVersion = QuizRepository.slashedQuestions.joinToString("|") { "${it.bankId}:${it.questionKey}" }
    val practiceCandidateQuestions = remember(practiceScopeKey, QuizRepository.banks.toList(), slashedVersion) {
        QuizRepository.activePracticePoolQuestions()
    }
    val availableCounts = remember(practiceCandidateQuestions) {
        QuizRepository.questionTypeCounts(practiceCandidateQuestions)
    }
    val availableTypes = practiceTypeOrder.filter { (availableCounts[it] ?: 0) > 0 }
    val defaultPracticeTypes = remember(availableTypes) {
        availableTypes
            .filter { it in QuizRepository.objectiveQuestionTypes() }
            .toSet()
            .ifEmpty { availableTypes.toSet() }
            .ifEmpty { QuizRepository.objectiveQuestionTypes() }
    }
    val rememberedPracticeTypes = remember(
        practiceScopeKey,
        availableTypes,
        QuizRepository.rememberPracticeSettingsEnabled
    ) {
        if (QuizRepository.rememberPracticeSettingsEnabled) {
            QuizRepository.preferredPracticeTypes().filter { it in availableTypes }.toSet()
        } else {
            emptySet()
        }
    }
    val initialPracticeTypes = rememberedPracticeTypes.ifEmpty { defaultPracticeTypes }
    val initialAvailableCount = remember(practiceScopeKey, practiceCandidateQuestions, initialPracticeTypes) {
        practiceCandidateQuestions.count { it.type in initialPracticeTypes }
    }
    val initialQuestionCountMode = remember(
        practiceScopeKey,
        initialAvailableCount,
        QuizRepository.rememberPracticeSettingsEnabled,
        QuizRepository.preferredPracticeQuestionCountMode
    ) {
        if (QuizRepository.rememberPracticeSettingsEnabled) {
            normalizeVisiblePracticeCountMode(QuizRepository.preferredPracticeQuestionCountMode, initialAvailableCount)
        } else {
            "custom"
        }
    }
    var selectedQuestionCount by remember(practiceScopeKey, initialAvailableCount, initialQuestionCountMode) {
        mutableIntStateOf(
            resolvePracticeQuestionCount(
                mode = initialQuestionCountMode,
                customCount = QuizRepository.preferredPracticeCustomQuestionCount,
                availableCount = initialAvailableCount
            )
        )
    }
    var selectedQuestionCountMode by remember(practiceScopeKey, initialQuestionCountMode) { mutableStateOf(initialQuestionCountMode) }
    var selectedTypes by remember(practiceScopeKey, initialPracticeTypes) { mutableStateOf(initialPracticeTypes) }
    var practiceOrderMode by rememberSaveable(practiceScopeKey) {
        mutableStateOf(
            if (QuizRepository.rememberPracticeSettingsEnabled) {
                QuizRepository.preferredPracticeOrderMode
            } else {
                QuizRepository.PRACTICE_ORDER_RANDOM
            }
        )
    }
    var sequentialStartMode by rememberSaveable(practiceScopeKey) {
        mutableStateOf(QuizRepository.SEQUENTIAL_START_LAST)
    }
    var sequentialCustomStartNumber by rememberSaveable(practiceScopeKey) {
        mutableIntStateOf(1)
    }
    var selectedPracticeMode by rememberSaveable(practiceScopeKey, QuizRepository.preferredPracticeMode) {
        mutableStateOf(QuizRepository.preferredPracticeMode)
    }
    var selectedBatchGroupSizeMode by rememberSaveable(practiceScopeKey, QuizRepository.preferredPracticeBatchSizeMode) {
        mutableStateOf(QuizRepository.preferredPracticeBatchSizeMode)
    }
    var selectedBatchGroupSize by remember(practiceScopeKey, selectedBatchGroupSizeMode, selectedQuestionCount) {
        mutableIntStateOf(
            QuizRepository.resolvePracticeBatchGroupSize(
                mode = selectedBatchGroupSizeMode,
                customSize = QuizRepository.preferredPracticeBatchCustomSize
            ).coerceIn(1, selectedQuestionCount.coerceAtLeast(1))
        )
    }

    val effectiveSelectedTypes = selectedTypes.ifEmpty { defaultPracticeTypes }
    val selectedAvailable = remember(availableCounts, effectiveSelectedTypes) {
        availableCounts.entries.sumOf { (type, count) -> if (type in effectiveSelectedTypes) count else 0 }
    }
    val setupReciteMode = QuizRepository.practiceReciteModeEnabled
    val sequentialProgressSnapshot = QuizRepository.sequentialPracticeProgressValue(
        progressKey = practiceScopeKey,
        reciteMode = setupReciteMode
    )
    val sequentialProgressStartNumber = remember(
        practiceScopeKey,
        selectedTypes,
        selectedAvailable,
        sequentialProgressSnapshot,
        setupReciteMode
    ) {
        QuizRepository.sequentialPracticeProgressIndex(
            bank = null,
            allowedTypes = effectiveSelectedTypes,
            reciteMode = setupReciteMode
        ) + 1
    }
    val sequentialRangePreview = remember(
        practiceScopeKey,
        selectedQuestionCount,
        selectedTypes,
        sequentialStartMode,
        sequentialCustomStartNumber,
        selectedAvailable,
        sequentialProgressSnapshot,
        setupReciteMode
    ) {
        QuizRepository.sequentialPracticeRangePreview(
            questionCount = selectedQuestionCount,
            allowedTypes = effectiveSelectedTypes,
            startMode = sequentialStartMode,
            customStartNumber = sequentialCustomStartNumber,
            bank = null,
            reciteMode = setupReciteMode
        )
    }
    val sequentialRangeText = sequentialRangePreview?.let { (start, end) ->
        val range = if (start == end) "本次范围：第 ${start} 题" else "本次范围：第 ${start} - ${end} 题"
        if (setupReciteMode) "背题进度：第 ${sequentialProgressStartNumber} 题 · $range" else range
    }
    val startPracticeWithSettings = {
        val safeTypes = selectedTypes.ifEmpty { QuizRepository.objectiveQuestionTypes() }
        val available = QuizRepository.activePracticePoolQuestions().count { it.type in safeTypes }
        if (available > 0) {
            val count = selectedQuestionCount.coerceIn(1, available)
            QuizRepository.rememberPracticeSettings(
                context = context,
                questionCountMode = selectedQuestionCountMode,
                customQuestionCount = if (selectedQuestionCountMode == "custom") count else null,
                orderMode = practiceOrderMode,
                types = safeTypes,
                practiceMode = selectedPracticeMode,
                batchSizeMode = selectedBatchGroupSizeMode,
                customBatchSize = if (selectedBatchGroupSizeMode == "custom") selectedBatchGroupSize.coerceIn(1, count) else null
            )
            if (practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL) {
                QuizRepository.startSequentialPracticeSession(
                    questionCount = count,
                    allowedTypes = safeTypes,
                    startMode = sequentialStartMode,
                    customStartNumber = sequentialCustomStartNumber,
                    practiceMode = if (QuizRepository.practiceReciteModeEnabled) QuizRepository.PRACTICE_MODE_INSTANT else selectedPracticeMode,
                    batchGroupSize = selectedBatchGroupSize.coerceIn(1, count)
                )
            } else {
                QuizRepository.startPracticeSession(
                    questionCount = count,
                    allowedTypes = safeTypes,
                    sourceLabel = practiceScopeLabel,
                    randomize = true,
                    practiceMode = if (QuizRepository.practiceReciteModeEnabled) QuizRepository.PRACTICE_MODE_INSTANT else selectedPracticeMode,
                    batchGroupSize = selectedBatchGroupSize.coerceIn(1, count)
                )
            }
        }
    }

    val isPracticeRunning = QuizRepository.practiceQuestions.isNotEmpty()
    var isPracticeProgressExpanded by rememberSaveable(QuizRepository.practiceOptionShuffleSeed) { mutableStateOf(false) }
    var showPracticeAnswerSheet by rememberSaveable(QuizRepository.practiceOptionShuffleSeed) { mutableStateOf(false) }
    val practiceAnsweredCount = QuizRepository.practiceAnsweredCount()
    val practiceScoredAnsweredCount = QuizRepository.practiceScoredAnsweredCount()
    val practiceCorrectCount = QuizRepository.practiceCorrectCount()
    val screenScrollState = sessionUi.forSeed(QuizRepository.practiceOptionShuffleSeed).scrollState
    LaunchedEffect(isPracticeRunning, practiceScopeKey) {
        if (!isPracticeRunning) screenScrollState.scrollTo(0)
    }
    if (!isPracticeRunning || question == null) {
        Column(
            Modifier.fillMaxSize().verticalScroll(screenScrollState).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudySessionHeader("练习设置", onBack = onBack) {
                TextButton(onClick = onGoExam, modifier = Modifier.heightIn(min = 48.dp)) { Text("模拟考试") }
            }
            if (practiceCandidateQuestions.isEmpty() || question == null && isPracticeRunning) {
                NoticeCard("还没有可练习题目。请先在题库页导入题目。")
            } else {
                PracticeSetupPanel(
                    modifier = Modifier.fillMaxWidth(),
                    bankName = practiceScopeLabel,
                    scopeSummary = practiceScopeSummary,
                    totalQuestions = practiceCandidateQuestions.size,
                    availableCounts = availableCounts,
                    selectedTypes = effectiveSelectedTypes,
                    selectedQuestionCount = selectedQuestionCount.coerceAtMost(selectedAvailable.coerceAtLeast(1)),
                    selectedQuestionCountMode = selectedQuestionCountMode,
                    practiceOrderMode = practiceOrderMode,
                    sequentialStartMode = sequentialStartMode,
                    sequentialProgressStartNumber = sequentialProgressStartNumber,
                    sequentialCustomStartNumber = sequentialCustomStartNumber,
                    sequentialRangeText = sequentialRangeText,
                    selectedPracticeMode = selectedPracticeMode,
                    selectedBatchGroupSize = selectedBatchGroupSize.coerceIn(1, selectedQuestionCount.coerceAtLeast(1)),
                    selectedBatchGroupSizeMode = selectedBatchGroupSizeMode,
                    showInlineAnswerSettings = QuizRepository.practiceInlineAnswerSettingsEnabled,
                    onSelectPracticeMode = { mode ->
                        selectedPracticeMode = mode
                        QuizRepository.rememberPracticeSettings(context, practiceMode = mode)
                    },
                    onSelectPracticeOrderMode = { mode ->
                        practiceOrderMode = mode
                        QuizRepository.rememberPracticeSettings(context, orderMode = mode)
                    },
                    onSelectSequentialStartMode = { mode ->
                        sequentialStartMode = mode
                    },
                    onSelectSequentialCustomStart = { startNumber ->
                        sequentialCustomStartNumber = startNumber.coerceAtLeast(1)
                        sequentialStartMode = QuizRepository.SEQUENTIAL_START_CUSTOM
                    },
                    onToggleType = { type ->
                        val currentTypes = selectedTypes.ifEmpty { defaultPracticeTypes }
                        val updated = if (currentTypes.contains(type)) {
                            if (currentTypes.size <= 1) currentTypes else currentTypes - type
                        } else {
                            currentTypes + type
                        }
                        selectedTypes = updated
                        val newAvailable = availableCounts.entries.sumOf { (itemType, count) -> if (itemType in updated) count else 0 }
                        var savedCountMode = selectedQuestionCountMode
                        var savedCustomCount: Int? = null
                        if (newAvailable > 0) {
                            val boundedCount = selectedQuestionCount.coerceAtMost(newAvailable)
                            if (boundedCount != selectedQuestionCount) {
                                selectedQuestionCount = boundedCount
                                selectedQuestionCountMode = "custom"
                                savedCountMode = "custom"
                                savedCustomCount = boundedCount
                            }
                        }
                        QuizRepository.rememberPracticeSettings(
                            context = context,
                            questionCountMode = savedCountMode,
                            customQuestionCount = savedCustomCount,
                            types = updated
                        )
                    },
                    onSelectQuestionCount = { count, mode ->
                        selectedQuestionCount = count
                        selectedQuestionCountMode = mode
                        if (selectedBatchGroupSize > count) {
                            selectedBatchGroupSize = count.coerceAtLeast(1)
                            selectedBatchGroupSizeMode = "custom"
                        }
                        QuizRepository.rememberPracticeSettings(
                            context = context,
                            questionCountMode = mode,
                            customQuestionCount = if (mode == "custom") count else null,
                            batchSizeMode = selectedBatchGroupSizeMode,
                            customBatchSize = if (selectedBatchGroupSizeMode == "custom") selectedBatchGroupSize else null
                        )
                    },
                    onSelectBatchGroupSize = { count, mode ->
                        selectedBatchGroupSize = count.coerceIn(1, selectedQuestionCount.coerceAtLeast(1))
                        selectedBatchGroupSizeMode = mode
                        QuizRepository.rememberPracticeSettings(
                            context = context,
                            batchSizeMode = mode,
                            customBatchSize = if (mode == "custom") selectedBatchGroupSize else null
                        )
                    },
                    onStartPractice = startPracticeWithSettings
                )
            }
        }
        return
    }

        val currentSessionKey = QuizRepository.currentPracticeSessionKey().orEmpty()
        val savedResult = QuizRepository.practiceAnswerResults[currentSessionKey]
        val effectiveResult = result ?: savedResult?.let { saved ->
            QuestionCheckResult(
                question = saved.question,
                userAnswer = saved.userAnswer,
                userBlankAnswers = saved.userBlankAnswers,
                correct = saved.correct,
                answerText = saved.answerText,
                autoScored = saved.autoScored
            )
        }
        val isSubmitted = effectiveResult != null
        val isBatchPractice = QuizRepository.practiceMode == QuizRepository.PRACTICE_MODE_BATCH
        val isBatchSubmitted = isBatchPractice && QuizRepository.practiceBatchSubmitted
        val isBatchBeforeSubmit = isBatchPractice && !QuizRepository.practiceBatchSubmitted
        val batchGroupStart = if (isBatchPractice) QuizRepository.practiceCurrentBatchStartIndex() else 0
        val batchGroupEnd = if (isBatchPractice) QuizRepository.practiceCurrentBatchEndIndex() else practiceQuestions.lastIndex
        val batchGroupIndexes = if (isBatchPractice) QuizRepository.practiceCurrentBatchIndexes() else practiceQuestions.indices.toList()
        val batchGroupTotal = if (isBatchPractice) QuizRepository.practiceCurrentBatchTotal() else practiceQuestions.size
        val batchGroupNumber = if (isBatchPractice) QuizRepository.practiceBatchGroupNumber() else 0
        val batchGroupCount = if (isBatchPractice) QuizRepository.practiceBatchGroupCount() else 0
        val canGoNext = if (isReciteMode) {
            if (isBatchPractice) QuizRepository.practiceIndex < batchGroupEnd else QuizRepository.practiceIndex < practiceQuestions.lastIndex
        } else if (isBatchPractice) {
            QuizRepository.practiceIndex < batchGroupEnd
        } else {
            QuizRepository.practiceIndex < practiceQuestions.lastIndex &&
                (isBatchBeforeSubmit || !QuizRepository.practiceNextRequiresResult || isSubmitted)
        }
        val displayedSelection = if (isReciteMode) emptyList() else effectiveResult?.userAnswer ?: QuizRepository.selectedAnswer
        val displayOptions = remember(
            currentSessionKey,
            question.options,
            QuizRepository.activePracticeOptionShuffleEnabled,
            QuizRepository.practiceOptionShuffleSeed
        ) {
            practiceDisplayOptions(question, QuizRepository.activePracticeOptionShuffleEnabled, QuizRepository.practiceOptionShuffleSeed, currentSessionKey)
        }
        val displayAnswerMap = remember(displayOptions) {
            displayOptions.associate { option -> option.originalKey.trim().uppercase() to option.displayKey }
        }
        val isCurrentQuestionFavorited = QuizRepository.isCurrentPracticeQuestionFavorited()
        val batchDraftAnsweredCount = QuizRepository.practiceDraftAnsweredCount()
        var showBatchSubmitConfirm by rememberSaveable(practiceQuestions.size, QuizRepository.practiceBatchSubmitted, batchGroupStart) { mutableStateOf(false) }
        var batchMissingAnswerAiRunning by remember(practiceQuestions.size, QuizRepository.practiceBatchSubmitted, batchGroupStart) { mutableStateOf(false) }
        var showExitPracticeConfirm by rememberSaveable(practiceQuestions.size) { mutableStateOf(false) }
        var showUnsubmittedCompleteConfirm by rememberSaveable(practiceQuestions.size) { mutableStateOf(false) }
        var isUnsubmittedReviewMode by rememberSaveable(practiceQuestions.size) { mutableStateOf(false) }

        BackHandler(
            enabled = onBack == null && !showExitPracticeConfirm && !showBatchSubmitConfirm && !showPracticeAnswerSheet && !showUnsubmittedCompleteConfirm
        ) {
            showExitPracticeConfirm = true
        }

        var batchReviewWrongOnly by rememberSaveable(practiceQuestions.size, QuizRepository.practiceBatchSubmitted, batchGroupStart) { mutableStateOf(false) }
        val batchWrongIndexes = if (isBatchSubmitted) QuizRepository.practiceWrongQuestionIndexes() else emptyList()
        if (!isBatchSubmitted && batchReviewWrongOnly) batchReviewWrongOnly = false
        if (batchReviewWrongOnly && batchWrongIndexes.isEmpty()) batchReviewWrongOnly = false
        val batchReviewIndexes = if (isBatchSubmitted && batchReviewWrongOnly) batchWrongIndexes else if (isBatchPractice) batchGroupIndexes else practiceQuestions.indices.toList()
        val currentReviewPosition = batchReviewIndexes.indexOf(QuizRepository.practiceIndex)
        val goPreviousPractice: () -> Unit = {
            if (isBatchSubmitted && batchReviewWrongOnly) {
                if (currentReviewPosition > 0) QuizRepository.goToPracticeQuestion(batchReviewIndexes[currentReviewPosition - 1])
            } else {
                QuizRepository.previousQuestion()
            }
        }
        val goNextPractice = {
            if (isBatchSubmitted && batchReviewWrongOnly) {
                if (currentReviewPosition >= 0 && currentReviewPosition < batchReviewIndexes.lastIndex) {
                    QuizRepository.goToPracticeQuestion(batchReviewIndexes[currentReviewPosition + 1])
                }
            } else {
                QuizRepository.nextQuestion()
            }
        }
        val canGoPreviousPractice = if (isBatchSubmitted && batchReviewWrongOnly) currentReviewPosition > 0 else if (isBatchPractice) QuizRepository.practiceIndex > batchGroupStart else QuizRepository.practiceIndex > 0
        val canGoNextPractice = if (isBatchSubmitted && batchReviewWrongOnly) {
            currentReviewPosition >= 0 && currentReviewPosition < batchReviewIndexes.lastIndex
        } else {
            canGoNext
        }
        val canStartNextBatchGroup = isBatchSubmitted && QuizRepository.canStartNextPracticeBatchGroup()
        val unsubmittedIndexes = if (!isBatchPractice && !isReciteMode) QuizRepository.practiceUnsubmittedQuestionIndexes() else emptyList()
        val unsubmittedCount = unsubmittedIndexes.size
        val isAtLastInstantQuestion = !isBatchPractice && !isReciteMode && QuizRepository.practiceIndex >= practiceQuestions.lastIndex
        val shouldOfferUnsubmittedCompletion = isAtLastInstantQuestion && unsubmittedCount > 0
        val isResolvingUnsubmitted = isUnsubmittedReviewMode && unsubmittedCount > 0
        val firstUnsubmittedIndex = unsubmittedIndexes.firstOrNull { it != QuizRepository.practiceIndex }
            ?: unsubmittedIndexes.firstOrNull()
        val nextUnsubmittedIndex = unsubmittedIndexes.firstOrNull { it > QuizRepository.practiceIndex }
            ?: unsubmittedIndexes.firstOrNull { it < QuizRepository.practiceIndex }
        val startUnsubmittedReview = {
            isUnsubmittedReviewMode = true
            firstUnsubmittedIndex?.let(QuizRepository::goToPracticeQuestion)
        }
        val goToNextUnsubmittedQuestion = {
            nextUnsubmittedIndex?.let(QuizRepository::goToPracticeQuestion)
        }
        // A tap on the explanation editor takes priority over an already scheduled auto-advance.
        val notedQuestions = remember { mutableSetOf<String>() }
        // Resolve live AI state after the delay, not the state captured when the answer was submitted.
        fun aiFollowUpBlocksAutoNext(questionKey: String): Boolean =
            listOf(false, true).any { hint ->
                singleQuestionAiSessions[questionKey to hint]?.let {
                    it.followUpExpanded || it.loadingAction == SingleQuestionAiLoadingAction.FOLLOW_UP
                } == true
            }
        val scheduleInstantAutoNextAfterSubmit: (String, Int, Boolean) -> Unit = { autoNextQuestionId, autoNextIndex, correct ->
            if (correct &&
                !isBatchPractice &&
                !isReciteMode &&
                !showPracticeAnswerSheet &&
                QuizRepository.practiceAutoNextEnabled &&
                autoNextIndex < practiceQuestions.lastIndex
            ) {
                autoNextScope.launch {
                    delay(320)
                    if (!showPracticeAnswerSheet &&
                        autoNextQuestionId !in notedQuestions &&
                        !aiFollowUpBlocksAutoNext(autoNextQuestionId) &&
                        QuizRepository.practiceIndex == autoNextIndex &&
                        QuizRepository.currentPracticeSessionKey() == autoNextQuestionId
                    ) {
                        QuizRepository.nextQuestion()
                    }
                }
            }
        }
        val scheduleBatchAutoNextAfterSelect: (String, Int) -> Unit = { autoNextQuestionId, autoNextIndex ->
            if (isBatchBeforeSubmit &&
                !isReciteMode &&
                !showPracticeAnswerSheet &&
                QuizRepository.practiceBatchAutoNextEnabled &&
                autoNextIndex < batchGroupEnd
            ) {
                autoNextScope.launch {
                    delay(180)
                    if (!showPracticeAnswerSheet &&
                        autoNextQuestionId !in notedQuestions &&
                        !aiFollowUpBlocksAutoNext(autoNextQuestionId) &&
                        QuizRepository.practiceIndex == autoNextIndex &&
                        QuizRepository.currentPracticeSessionKey() == autoNextQuestionId
                    ) {
                        QuizRepository.nextQuestion()
                    }
                }
            }
        }
        val currentMissingAnswerAiState = missingAnswerAiReferences[currentSessionKey] ?: MissingAnswerAiReferenceState()
        val currentTemporaryAiDisplayAnswer = currentMissingAnswerAiState
            .takeIf { it.status == MissingAnswerAiReferenceStatus.READY && it.referenceAnswer.isNotEmpty() }
            ?.let { state ->
                when (question.type) {
                    QuestionType.SINGLE, QuestionType.MULTIPLE -> practiceAnswersForDisplay(state.referenceAnswer, displayAnswerMap).joinToString(" / ")
                    QuestionType.JUDGE -> practiceTemporaryAiReferenceDisplayAnswer(question, state.analysis ?: return@let state.displayAnswer, state.referenceAnswer)
                    else -> state.displayAnswer
                }
            }
            .orEmpty()
        val effectiveCorrectAnswersForDisplay = currentMissingAnswerAiState
            .takeIf { it.status == MissingAnswerAiReferenceStatus.READY && it.referenceAnswer.isNotEmpty() }
            ?.let { state -> optionCorrectAnswersForDisplay(question.copy(answer = state.referenceAnswer)) }
            ?: optionCorrectAnswersForDisplay(savedResult?.question ?: question)
        val hasLocalReferenceAnswer = practiceQuestionHasUsableReferenceAnswer(question)
        val shouldUseMissingAnswerAi = question.type != QuestionType.CLOZE &&
            QuizRepository.aiMissingAnswerReferenceEnabled && !hasLocalReferenceAnswer
        val finishCurrentPracticeSubmission: (List<String>?, String?) -> QuestionCheckResult? = { temporaryAnswer, temporaryAnswerText ->
            val autoNextQuestionId = currentSessionKey
            val autoNextIndex = QuizRepository.practiceIndex
            val wasResolvingUnsubmitted = isResolvingUnsubmitted
            val submitted = QuizRepository.submitPracticeQuestion(
                temporaryReferenceAnswer = temporaryAnswer,
                temporaryReferenceAnswerText = temporaryAnswerText
            )
            if (submitted != null) {
                if (wasResolvingUnsubmitted) {
                    if (QuizRepository.practiceUnsubmittedQuestionIndexes().isEmpty()) {
                        isUnsubmittedReviewMode = false
                        isPracticeProgressExpanded = true
                        autoNextScope.launch { screenScrollState.scrollTo(0) }
                    }
                } else {
                    scheduleInstantAutoNextAfterSubmit(autoNextQuestionId, autoNextIndex, submitted.correct)
                }
            }
            submitted
        }
        val submitCurrentPracticeQuestion: () -> Unit = submit@{
            if (!shouldUseMissingAnswerAi) {
                finishCurrentPracticeSubmission(null, null)
                return@submit
            }

            val cached = missingAnswerAiReferences[currentSessionKey]
            if (cached?.status == MissingAnswerAiReferenceStatus.READY && cached.referenceAnswer.isNotEmpty()) {
                finishCurrentPracticeSubmission(cached.referenceAnswer, cached.displayAnswer)
                return@submit
            }
            if (cached?.status == MissingAnswerAiReferenceStatus.LOADING) return@submit
            if (cached?.status == MissingAnswerAiReferenceStatus.REVIEW || cached?.status == MissingAnswerAiReferenceStatus.ERROR) {
                finishCurrentPracticeSubmission(null, null)
                return@submit
            }

            if (!QuizRepository.isAiConfigured()) {
                missingAnswerAiReferences[currentSessionKey] = MissingAnswerAiReferenceState(
                    status = MissingAnswerAiReferenceStatus.ERROR,
                    message = "AI 尚未配置，本题已按“无可靠标准答案”提交，不会自动判错。"
                )
                finishCurrentPracticeSubmission(null, null)
                return@submit
            }

            val requestSessionKey = currentSessionKey
            val requestQuestion = question
            val requestUserAnswer = displayedSelection
            missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                status = MissingAnswerAiReferenceStatus.LOADING,
                message = "正在获取 AI 临时参考答案…"
            )
            autoNextScope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        ShirohaAiClient.analyzeSingleQuestion(
                            apiBaseUrl = QuizRepository.aiApiBaseUrl,
                            apiKey = QuizRepository.aiApiKey,
                            modelName = QuizRepository.aiModelName,
                            question = requestQuestion,
                            userAnswer = requestUserAnswer,
                            timeoutSeconds = QuizRepository.aiTimeoutSeconds
                        )
                    }
                }
                ensureActive()
                result.onSuccess { analysis ->
                    val parsedReference = practiceTemporaryAiReferenceAnswer(requestQuestion, analysis)
                    if (parsedReference.isNotEmpty()) {
                        val displayAnswer = practiceTemporaryAiReferenceDisplayAnswer(requestQuestion, analysis, parsedReference)
                        missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                            status = MissingAnswerAiReferenceStatus.READY,
                            referenceAnswer = parsedReference,
                            displayAnswer = displayAnswer,
                            analysis = analysis,
                            message = "本题使用 AI 临时参考答案判定；结果不会写回题库或错题本。"
                        )
                        if (QuizRepository.currentPracticeSessionKey() == requestSessionKey) {
                            finishCurrentPracticeSubmission(parsedReference, displayAnswer)
                        }
                    } else {
                        val message = buildString {
                            append("AI 未给出足够可靠的参考答案，本题不会自动判错。")
                            analysis.warning.trim().takeIf { it.isNotBlank() }?.let { append(" ").append(it) }
                        }
                        missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                            status = MissingAnswerAiReferenceStatus.REVIEW,
                            analysis = analysis,
                            displayAnswer = analysis.suggestedAnswer.trim(),
                            message = message
                        )
                        if (QuizRepository.currentPracticeSessionKey() == requestSessionKey) {
                            finishCurrentPracticeSubmission(null, null)
                        }
                    }
                }.onFailure { error ->
                    missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                        status = MissingAnswerAiReferenceStatus.ERROR,
                        message = "AI 临时参考答案获取失败：${error.message ?: "请检查接口配置或网络。"} 本题不会自动判错。"
                    )
                    if (QuizRepository.currentPracticeSessionKey() == requestSessionKey) {
                        finishCurrentPracticeSubmission(null, null)
                    }
                }
            }
        }
        val submitPracticeBatchWithMissingAnswerAi: () -> Unit = batchSubmit@{
            if (batchMissingAnswerAiRunning) return@batchSubmit
            val missingTargets = batchGroupIndexes.mapNotNull { index ->
                val targetQuestion = practiceQuestions.getOrNull(index) ?: return@mapNotNull null
                val sessionKey = QuizRepository.practiceSessionKeyAt(index) ?: return@mapNotNull null
                if (practiceQuestionHasUsableReferenceAnswer(targetQuestion)) null else Triple(index, sessionKey, targetQuestion)
            }
            if (!QuizRepository.aiMissingAnswerReferenceEnabled || missingTargets.isEmpty()) {
                QuizRepository.submitPracticeBatch()
                return@batchSubmit
            }
            if (!QuizRepository.isAiConfigured()) {
                missingTargets.forEach { (_, sessionKey, _) ->
                    missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                        status = MissingAnswerAiReferenceStatus.ERROR,
                        message = "AI 尚未配置，本题将按“无可靠标准答案”提交，不会自动判错。"
                    )
                }
                QuizRepository.submitPracticeBatch()
                return@batchSubmit
            }

            val batchSessionIdentity = batchGroupIndexes.mapNotNull(QuizRepository::practiceSessionKeyAt)
            batchMissingAnswerAiRunning = true
            autoNextScope.launch {
                val referenceAnswers = mutableMapOf<String, List<String>>()
                val referenceTexts = mutableMapOf<String, String>()
                try {
                    for ((_, sessionKey, targetQuestion) in missingTargets) {
                        val cached = missingAnswerAiReferences[sessionKey]
                        if (cached?.status == MissingAnswerAiReferenceStatus.READY && cached.referenceAnswer.isNotEmpty()) {
                            referenceAnswers[sessionKey] = cached.referenceAnswer
                            cached.displayAnswer.takeIf { it.isNotBlank() }?.let { referenceTexts[sessionKey] = it }
                            continue
                        }
                        missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                            status = MissingAnswerAiReferenceStatus.LOADING,
                            message = "正在获取 AI 临时参考答案…"
                        )
                        val userAnswer = QuizRepository.practiceDraftAnswers[sessionKey].orEmpty()
                        val aiResult = runCatching {
                            withContext(Dispatchers.IO) {
                                ShirohaAiClient.analyzeSingleQuestion(
                                    apiBaseUrl = QuizRepository.aiApiBaseUrl,
                                    apiKey = QuizRepository.aiApiKey,
                                    modelName = QuizRepository.aiModelName,
                                    question = targetQuestion,
                                    userAnswer = userAnswer,
                                    timeoutSeconds = QuizRepository.aiTimeoutSeconds
                                )
                            }
                        }
                        ensureActive()
                        aiResult.onSuccess { analysis ->
                            val parsed = practiceTemporaryAiReferenceAnswer(targetQuestion, analysis)
                            if (parsed.isNotEmpty()) {
                                val display = practiceTemporaryAiReferenceDisplayAnswer(targetQuestion, analysis, parsed)
                                referenceAnswers[sessionKey] = parsed
                                referenceTexts[sessionKey] = display
                                missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                                    status = MissingAnswerAiReferenceStatus.READY,
                                    referenceAnswer = parsed,
                                    displayAnswer = display,
                                    analysis = analysis,
                                    message = "本题使用 AI 临时参考答案判定；结果不会写回题库或错题本。"
                                )
                            } else {
                                missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                                    status = MissingAnswerAiReferenceStatus.REVIEW,
                                    displayAnswer = analysis.suggestedAnswer.trim(),
                                    analysis = analysis,
                                    message = "AI 未给出足够可靠的参考答案，本题不会自动判错。${analysis.warning.trim().takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()}"
                                )
                            }
                        }.onFailure { error ->
                            missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                                status = MissingAnswerAiReferenceStatus.ERROR,
                                message = "AI 临时参考答案获取失败：${error.message ?: "请检查接口配置或网络。"} 本题不会自动判错。"
                            )
                        }
                    }
                    val activeBatchIdentity = QuizRepository.practiceCurrentBatchIndexes().mapNotNull(QuizRepository::practiceSessionKeyAt)
                    if (!QuizRepository.practiceBatchSubmitted && activeBatchIdentity == batchSessionIdentity) {
                        QuizRepository.submitPracticeBatch(
                            temporaryReferenceAnswers = referenceAnswers,
                            temporaryReferenceAnswerTexts = referenceTexts
                        )
                    }
                } finally {
                    batchMissingAnswerAiRunning = false
                }
            }
        }

        val isPracticeComplete = !isReciteMode &&
            practiceQuestions.isNotEmpty() &&
            if (isBatchPractice) QuizRepository.isAllPracticeBatchGroupsSubmitted() else QuizRepository.practiceAnsweredCount() >= practiceQuestions.size
        val canShowSingleQuestionAiAnalysis = question.type != QuestionType.CLOZE && QuizRepository.aiSingleQuestionAnalysisEnabled
        val hintOnly = !isReciteMode && effectiveResult == null
        val aiSessionKey = currentSessionKey to hintOnly
        val singleQuestionAiSession = singleQuestionAiSessions[aiSessionKey] ?: SingleQuestionAiSessionState()
        var showSingleQuestionAiReanalyzeConfirm by remember(aiSessionKey) { mutableStateOf(false) }
        var showSingleQuestionAiSaveConfirm by remember(aiSessionKey) { mutableStateOf(false) }
        val updateSingleQuestionAiSession: ((SingleQuestionAiSessionState) -> SingleQuestionAiSessionState) -> Unit = { transform ->
            val currentState = singleQuestionAiSessions[aiSessionKey] ?: SingleQuestionAiSessionState()
            singleQuestionAiSessions[aiSessionKey] = transform(currentState)
        }
        val runSingleQuestionAiAnalysis: () -> Unit = {
            val currentAiState = singleQuestionAiSessions[aiSessionKey] ?: SingleQuestionAiSessionState()
            val availabilityError = singleQuestionAiAvailabilityError(context)
            if (availabilityError != null) {
                updateSingleQuestionAiSession { state -> state.copy(error = availabilityError) }
            } else if (!hintOnly && currentAiState.loadingAction == null) {
                updateSingleQuestionAiSession { state ->
                    state.copy(
                        loadingAction = SingleQuestionAiLoadingAction.ANALYZE,
                        error = null,
                        saveNotice = null
                    )
                }
                autoNextScope.launch {
                    val requestUserAnswer = effectiveResult?.userAnswer ?: displayedSelection
                    val aiQuestion = practiceQuestionForDisplay(question, displayOptions)
                    val aiUserAnswer = practiceAnswersForDisplay(requestUserAnswer, displayAnswerMap)
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            ShirohaAiClient.analyzeSingleQuestion(
                                apiBaseUrl = QuizRepository.aiApiBaseUrl,
                                apiKey = QuizRepository.aiApiKey,
                                modelName = QuizRepository.aiModelName,
                                question = aiQuestion,
                                userAnswer = aiUserAnswer,
                                timeoutSeconds = QuizRepository.aiTimeoutSeconds
                            )
                        }
                    }
                    ensureActive()
                    result.onSuccess { analysis ->
                        updateSingleQuestionAiSession { state ->
                            state.copy(
                                initialAnalysis = analysis,
                                analysis = analysis,
                                messages = emptyList(),
                                followUpExpanded = false,
                                followUpText = "",
                                loadingAction = null,
                                error = null,
                                saveNotice = null
                            )
                        }
                    }.onFailure { error ->
                        updateSingleQuestionAiSession { state ->
                            state.copy(
                                loadingAction = null,
                                error = singleQuestionAiRequestError(error)
                            )
                        }
                    }
                }
            }
        }
        val sendSingleQuestionAiFollowUp: () -> Unit = send@{
            val currentAiState = singleQuestionAiSessions[aiSessionKey] ?: SingleQuestionAiSessionState()
            if (!currentAiState.followUpExpanded || currentAiState.loadingAction != null) return@send
            val followUp = currentAiState.followUpText.trim()
            val availabilityError = singleQuestionAiAvailabilityError(context)
            if (availabilityError != null || followUp.isBlank()) {
                updateSingleQuestionAiSession { state ->
                    state.copy(error = availabilityError ?: "请输入想问的问题。")
                }
                return@send
            }
            updateSingleQuestionAiSession { state ->
                state.copy(loadingAction = SingleQuestionAiLoadingAction.FOLLOW_UP, error = null, saveNotice = null)
            }
            val aiQuestion = practiceQuestionForDisplay(question, displayOptions)
            val aiUserAnswer = practiceAnswersForDisplay(effectiveResult?.userAnswer.orEmpty(), displayAnswerMap)
            val conversation = currentAiState.messages.map { message ->
                AiSingleQuestionConversationMessage(if (message.isUser) "user" else "assistant", message.content)
            }
            autoNextScope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        ShirohaAiClient.followUpSingleQuestion(
                            apiBaseUrl = QuizRepository.aiApiBaseUrl,
                            apiKey = QuizRepository.aiApiKey,
                            modelName = QuizRepository.aiModelName,
                            question = aiQuestion,
                            userAnswer = aiUserAnswer,
                            initialAnalysis = currentAiState.initialAnalysis,
                            currentAnalysisDraft = currentAiState.analysis?.analysis.orEmpty(),
                            conversation = conversation,
                            followUp = followUp,
                            hintOnly = hintOnly,
                            timeoutSeconds = QuizRepository.aiTimeoutSeconds
                        )
                    }
                }
                ensureActive()
                result.onSuccess { followUpResult ->
                    updateSingleQuestionAiSession { state ->
                        val activeAnalysis = state.analysis
                        val draft = if (hintOnly || followUpResult.revisedAnalysis.isBlank()) {
                            activeAnalysis
                        } else {
                            AiSingleQuestionAnalysis(
                                questionId = question.id,
                                suggestedAnswer = activeAnalysis?.suggestedAnswer.orEmpty(),
                                matchesLocalAnswer = activeAnalysis?.matchesLocalAnswer,
                                analysis = followUpResult.revisedAnalysis,
                                confidence = followUpResult.confidence,
                                needsReview = activeAnalysis?.needsReview != false || followUpResult.needsReview,
                                warning = mergeAiWarnings(activeAnalysis?.warning.orEmpty(), followUpResult.warning)
                            )
                        }
                        state.copy(
                            analysis = draft,
                            messages = (state.messages + listOf(
                                SingleQuestionAiChatMessage(isUser = true, content = followUp),
                                SingleQuestionAiChatMessage(isUser = false, content = followUpResult.reply)
                            )).takeLast(12),
                            followUpExpanded = false,
                            followUpText = "",
                            loadingAction = null,
                            error = null,
                            saveNotice = null
                        )
                    }
                }.onFailure { error ->
                    updateSingleQuestionAiSession { state ->
                        state.copy(loadingAction = null, error = singleQuestionAiRequestError(error))
                    }
                }
            }
        }
        val saveSingleQuestionAiAnalysis: () -> Unit = {
            val currentAiState = singleQuestionAiSessions[aiSessionKey] ?: SingleQuestionAiSessionState()
            val analysisDraft = currentAiState.analysis?.analysis.orEmpty().trim()
            val analysisForStorage = practiceAnalysisForStorage(analysisDraft, displayOptions).trim()
            if (analysisDraft.isBlank()) {
                updateSingleQuestionAiSession { state -> state.copy(error = "没有可保存的 AI 解析。") }
            } else if (QuizRepository.updateCurrentPracticeQuestionAnalysis(analysisForStorage)) {
                updateSingleQuestionAiSession { state ->
                    state.copy(
                        error = null,
                        saveNotice = "AI解析已保存到题库，当前答题结果保持不变。"
                    )
                }
            } else {
                updateSingleQuestionAiSession { state ->
                    state.copy(error = "保存失败：未找到这道题的源题库。", saveNotice = null)
                }
            }
        }

        val showInkOnDevice = LocalConfiguration.current.smallestScreenWidthDp >= 600 ||
            QuizRepository.phoneInkAnnotationsEnabled
        val questionInk = rememberQuestionInkController(question) { strokes ->
            QuizRepository.saveQuestionInkAnnotations(question, strokes, fromExam = false)
        }
        LaunchedEffect(showInkOnDevice, questionInk) {
            if (!showInkOnDevice) questionInk.changeEnabled(false)
        }
        if (singleQuestionAiSession.followUpExpanded) {
            SingleQuestionAiFollowUpPage(
                session = singleQuestionAiSession,
                hintOnly = hintOnly,
                hasImages = question.images.isNotEmpty(),
                onTextChange = { value ->
                    updateSingleQuestionAiSession { it.copy(followUpText = value.take(800), error = null) }
                },
                onSend = sendSingleQuestionAiFollowUp,
                onCancel = {
                    updateSingleQuestionAiSession {
                        it.copy(followUpExpanded = false, followUpText = "", error = null)
                    }
                }
            )
            return
        }
        val questionCardModifier = if (QuizRepository.swipeNavigationEnabled && !questionInk.enabled) {
            Modifier.questionSwipeNavigation(
                onSwipeLeft = {
                    when {
                        isResolvingUnsubmitted && nextUnsubmittedIndex != null -> goToNextUnsubmittedQuestion()
                        canGoNextPractice -> goNextPractice()
                        shouldOfferUnsubmittedCompletion -> startUnsubmittedReview()
                    }
                },
                onSwipeRight = { if (canGoPreviousPractice) goPreviousPractice() }
            )
        } else {
            Modifier
        }

        val sourceBank = QuizRepository.currentPracticeSourceBank()
        val noteBank = remember(sourceBank, question.id) {
            sourceBank?.takeIf { b -> b.questions.singleOrNull { it.id == question.id } != null }
        }
        val noteCounts = rememberPracticeNoteCounts()
        var showNotes by rememberSaveable(currentSessionKey, noteBank?.id, question.id) { mutableStateOf(false) }
        val focusManager = LocalFocusManager.current
        val openNotes = {
            // Never let an already scheduled advance move the question under the editor.
            notedQuestions.add(currentSessionKey)
            focusManager.clearFocus(force = true)
            showNotes = true
        }
        // Keep the exact same question subtree mounted under the same-window detail surface:
        // its scroll position, KaTeX WebView, pending answers and ink never leave composition.
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().then(
            if (showNotes) Modifier.clearAndSetSemantics {}.focusProperties { canFocus = false }
            else Modifier
        )) {
            StudySessionHeader(
                title = if (isReciteMode) "背题" else "练习",
                detail = if (isBatchPractice) "第 $batchGroupNumber 组 · ${QuizRepository.practiceIndex - batchGroupStart + 1} / $batchGroupTotal 题"
                    else "第 ${QuizRepository.practiceIndex + 1} / ${practiceQuestions.size} 题",
                onBack = onBack
            ) {
                TextButton(onClick = { isPracticeProgressExpanded = !isPracticeProgressExpanded },
                    modifier = Modifier.heightIn(min = 48.dp)) { Text("进度") }
                if (!isReciteMode) TextButton(onClick = { showPracticeAnswerSheet = true },
                    modifier = Modifier.heightIn(min = 48.dp)) { Text("答题卡") }
                QuizSessionExitIconButton(contentDescription = "结束练习", onClick = { showExitPracticeConfirm = true })
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(screenScrollState).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
            ) {
            if (isPracticeProgressExpanded) {
                PracticeProgressCard(
                    total = if (isBatchPractice) batchGroupTotal else practiceQuestions.size,
                    answered = if (isBatchBeforeSubmit) batchDraftAnsweredCount else if (isBatchSubmitted) QuizRepository.practiceCurrentBatchSubmittedCount() else practiceAnsweredCount,
                    scoredAnswered = if (isBatchSubmitted) QuizRepository.practiceCurrentBatchScoredSubmittedCount() else practiceScoredAnsweredCount,
                    correct = if (isBatchSubmitted) QuizRepository.practiceCurrentBatchCorrectCount() else practiceCorrectCount,
                    batchBeforeSubmit = isBatchBeforeSubmit,
                    batchSubmitted = isBatchSubmitted,
                    batchGroupNumber = batchGroupNumber,
                    batchGroupCount = batchGroupCount,
                    wrongCount = batchWrongIndexes.size,
                    wrongOnly = batchReviewWrongOnly,
                    expanded = true,
                    reciteMode = isReciteMode,
                    reciteIndex = QuizRepository.practiceIndex + 1,
                    onToggleWrongOnly = if (isBatchSubmitted && !isReciteMode) {
                        {
                            if (batchReviewWrongOnly) {
                                batchReviewWrongOnly = false
                            } else if (batchWrongIndexes.isNotEmpty()) {
                                batchReviewWrongOnly = true
                                if (QuizRepository.practiceIndex !in batchWrongIndexes) {
                                    QuizRepository.goToPracticeQuestion(batchWrongIndexes.first())
                                }
                            }
                        }
                    } else null,
                    onToggle = { isPracticeProgressExpanded = false }
                )
            }

            if (isPracticeComplete) {
                PracticeCompletionCard(
                    total = practiceQuestions.size,
                    answered = QuizRepository.practiceAnsweredCount(),
                    scoredAnswered = QuizRepository.practiceScoredAnsweredCount(),
                    correct = QuizRepository.practiceCorrectCount(),
                    onRestart = {
                        QuizRepository.completePracticeSession()
                        startPracticeWithSettings()
                    },
                    onOpenRecords = {
                        QuizRepository.completePracticeSession()
                        onOpenRecords()
                    },
                    onExit = { QuizRepository.completePracticeSession() }
                )
            }

            QuestionInkToolbar(questionInk, showForDevice = showInkOnDevice)
            GlassCard(modifier = questionCardModifier.questionLegacyInkLayer(questionInk)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactPracticeChip(
                        if (isBatchPractice) "第 $batchGroupNumber 组 · ${QuizRepository.practiceIndex - batchGroupStart + 1} / $batchGroupTotal 题" else "第 ${QuizRepository.practiceIndex + 1} / ${practiceQuestions.size} 题",
                        selected = true
                    )
                    CompactPracticeChip(typeLabel(question.type))
                    if (isReciteMode) CompactPracticeChip("背题模式", selected = true)
                    if (isBatchSubmitted && batchReviewWrongOnly) CompactPracticeChip("只看错题", selected = true)
                }
                FavoriteQuestionIconButton(
                    favorited = isCurrentQuestionFavorited,
                    onClick = { QuizRepository.toggleCurrentPracticeFavorite(context) }
                )
                if (noteBank != null) {
                    val edit = {
                        notedQuestions.add(currentSessionKey)
                        onOpenQuickEdit()
                    }
                    if (QuizRepository.practiceQuickEditEnabled) {
                        IconButton(onClick = edit) {
                            Icon(Icons.Rounded.EditNote, contentDescription = "快速编辑当前题目")
                        }
                    }
                    QuestionMoreMenu(onEdit = edit)
                }
                if (QuizRepository.canSlashCurrentPracticeQuestion()) {
                    SlashQuestionRoundButton(
                        onClick = { QuizRepository.slashCurrentPracticeQuestion(context) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // 无障碍朗读仍使用纯文本结果；题目本体交给 MathRichText 做真正的公式排版
            val questionText = LatexDisplayFormatter.format(question.question)
            val questionProgressText = if (isBatchPractice) {
                "第 $batchGroupNumber 组，第 ${QuizRepository.practiceIndex - batchGroupStart + 1} / $batchGroupTotal 题"
            } else {
                "第 ${QuizRepository.practiceIndex + 1} / ${practiceQuestions.size} 题"
            }
            // Keep all three saved font choices and Android font scaling; the default
            // uses a calmer reading size than the old semibold headline.
            val (stemSize, stemLeading) = when (QuizRepository.questionFontSizeMode) {
                "small" -> 16.sp to 24.sp
                "large" -> 26.sp to 38.sp
                else -> 17.sp to 27.sp
            }
            MathText(
                text = question.question,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "$questionProgressText，${typeLabel(question.type)}。$questionText"
                }.questionInkLayer(questionInk, "stem"),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = stemSize,
                    lineHeight = stemLeading
                ),
                fontWeight = FontWeight.Normal
            )
            if (question.images.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth().questionInkLayer(questionInk, "images")) {
                QuestionImagesBlock(question.imagesAt("stem"), maxPreviewHeight = 360.dp, showMeta = true)
                }
            }
            Spacer(Modifier.height(16.dp))

            when (question.type) {
                QuestionType.CLOZE -> {
                    Box(modifier = Modifier.fillMaxWidth().questionInkLayer(questionInk, "cloze")) {
                    ClozeAnswerInputs(
                        question = savedResult?.question?.clozeItems?.associateBy { it.number }?.let { historical ->
                            question.copy(clozeItems = question.clozeItems.map { item ->
                                item.copy(answer = historical[item.number]?.answer.orEmpty())
                            })
                        } ?: question,
                        values = displayedSelection,
                        enabled = !isSubmitted && !isBatchSubmitted && !isReciteMode,
                        showCorrect = isSubmitted || isBatchSubmitted || isReciteMode,
                        onAnswer = QuizRepository::updatePracticeClozeAnswer
                    )
                    }
                }
                QuestionType.SINGLE,
                QuestionType.MULTIPLE,
                QuestionType.JUDGE -> {
                    displayOptions.forEach { option ->
                        Box(modifier = Modifier.fillMaxWidth().questionInkLayer(questionInk, "option:${option.originalKey}")) {
                        QuizOptionCard(
                            label = option.displayKey,
                            text = option.text,
                            selected = displayedSelection.any { it.trim().equals(option.originalKey, ignoreCase = true) },
                            resultStyle = practiceOptionResultStyle(
                                optionKey = option.originalKey,
                                correctAnswers = effectiveCorrectAnswersForDisplay,
                                result = effectiveResult,
                                revealAnswer = isReciteMode
                            ),
                            onClick = {
                                if (!isSubmitted && !isReciteMode) {
                                    val isInstantAutoSubmitQuestion = question.type == QuestionType.SINGLE || question.type == QuestionType.JUDGE
                                    val shouldAutoSubmitInstant = !isBatchPractice &&
                                        QuizRepository.practiceAutoSubmitEnabled &&
                                        isInstantAutoSubmitQuestion
                                    val shouldBatchAutoNext = isBatchBeforeSubmit &&
                                        QuizRepository.practiceBatchAutoNextEnabled &&
                                        isInstantAutoSubmitQuestion
                                    QuizRepository.toggleAnswer(
                                        key = option.originalKey,
                                        multiple = question.type == QuestionType.MULTIPLE
                                    )
                                    if (shouldAutoSubmitInstant) {
                                        submitCurrentPracticeQuestion()
                                    } else if (shouldBatchAutoNext) {
                                        scheduleBatchAutoNextAfterSelect(currentSessionKey, QuizRepository.practiceIndex)
                                    }
                                }
                            }
                        )
                        }
                        QuestionImagesBlock(question.imagesAt("option:${option.originalKey}"))
                        Spacer(Modifier.height(10.dp))
                    }
                }

                QuestionType.BLANK -> {
                    if (isReciteMode) {
                        NoticeCard("背题模式下直接查看参考答案和解析。")
                    } else if (MultiBlankSupport.hasStructuredAnswers(question)) {
                        MultiBlankAnswerInputs(
                            blankCount = question.blankAnswers.size,
                            values = displayedSelection,
                            enabled = !isSubmitted && !isBatchSubmitted,
                            onValueChange = QuizRepository::updatePracticeBlankAnswer
                        )
                    } else {
                        SubjectiveAnswerEditor(
                            type = question.type,
                            value = displayedSelection.firstOrNull().orEmpty(),
                            enabled = !isSubmitted && !isBatchSubmitted,
                            onValueChange = { QuizRepository.updatePracticeTextAnswer(it) }
                        )
                    }
                }

                QuestionType.SHORT -> {
                    if (isReciteMode) {
                        NoticeCard("背题模式下直接查看参考答案和解析。")
                    } else {
                        SubjectiveAnswerEditor(
                            type = question.type,
                            value = displayedSelection.firstOrNull().orEmpty(),
                            enabled = !isSubmitted && !isBatchSubmitted,
                            onValueChange = { QuizRepository.updatePracticeTextAnswer(it) }
                        )
                    }
                }
            }

            if (showInkOnDevice && (questionInk.enabled || questionInk.strokes.any { it.anchor == "scratch" || it.anchor.isEmpty() })) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("手写草稿区", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = questionInk::cycleScratchHeight) { Text("高度 ${questionInk.scratchHeightDp}dp · 调整") }
                }
                Box(modifier = Modifier.fillMaxWidth().height(questionInk.scratchHeightDp.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    .questionInkLayer(questionInk, "scratch"))
            }
            if (shouldUseMissingAnswerAi || currentMissingAnswerAiState.status != MissingAnswerAiReferenceStatus.IDLE) {
                Spacer(Modifier.height(10.dp))
                MissingAnswerAiReferenceCard(
                    currentMissingAnswerAiState.copy(
                        displayAnswer = currentTemporaryAiDisplayAnswer.ifBlank { currentMissingAnswerAiState.displayAnswer }
                    )
                )
            }
            if (showUnsubmittedCompleteConfirm) {
                UnsubmittedPracticeConfirmDialog(
                    unansweredCount = unsubmittedCount,
                    onDismiss = { showUnsubmittedCompleteConfirm = false },
                    onReturnToAnswer = {
                        showUnsubmittedCompleteConfirm = false
                        startUnsubmittedReview()
                    },
                    onComplete = {
                        QuizRepository.submitUnansweredPracticeQuestionsAsBlank()
                        showUnsubmittedCompleteConfirm = false
                        isUnsubmittedReviewMode = false
                        isPracticeProgressExpanded = true
                        autoNextScope.launch { screenScrollState.scrollTo(0) }
                    }
                )
            }

            if (showExitPracticeConfirm) {
                PracticeExitConfirmDialog(
                    canSaveProgress = !isPracticeComplete && (QuizRepository.hasActivePracticeCheckpoint ||
                        QuizRepository.canSaveSequentialProgressOnPracticeExit()),
                    savesCheckpoint = QuizRepository.hasActivePracticeCheckpoint,
                    reciteMode = isReciteMode,
                    onDismiss = { showExitPracticeConfirm = false },
                    onDirectExit = {
                        showExitPracticeConfirm = false
                        if (isPracticeComplete) {
                            QuizRepository.completePracticeSession()
                        } else {
                            QuizRepository.endPracticeSession()
                        }
                    },
                    onSaveAndExit = {
                        showExitPracticeConfirm = false
                        val paused = QuizRepository.pauseCurrentBankPractice()
                        if (paused) onBack?.invoke() else QuizRepository.endPracticeSessionSavingSequentialProgress()
                    }
                )
            }

            if (!isReciteMode && effectiveResult == null) {
                // Show only the count until the learner explicitly asks to see a note.
                PracticeNoteEntry(noteCounts, noteBank, question, openNotes)
            }
            if (isReciteMode || effectiveResult != null) {
                val temporaryAiAnswerText = currentTemporaryAiDisplayAnswer.takeIf { it.isNotBlank() }
                val answerText = temporaryAiAnswerText ?: when (question.type) {
                    QuestionType.SINGLE,
                    QuestionType.MULTIPLE -> practiceAnswersForDisplay(question.answer, displayAnswerMap)
                        .joinToString(" / ")
                        .ifBlank { "未识别答案" }
                    QuestionType.CLOZE -> effectiveResult?.answerText ?: ClozeSupport.answerSummary(question)
                    QuestionType.BLANK -> effectiveResult?.answerText ?: if (MultiBlankSupport.hasStructuredAnswers(question)) {
                        MultiBlankSupport.expectedAnswerText(question.blankAnswers)
                    } else {
                        question.answer.joinToString(" / ").ifBlank { "未识别答案" }
                    }
                    QuestionType.SHORT -> effectiveResult?.answerText
                        ?: question.answer.joinToString("\n\n").ifBlank { "未识别答案" }
                    else -> effectiveResult?.answerText ?: question.answer.joinToString(" / ").ifBlank { "未识别答案" }
                }
                Spacer(Modifier.height(16.dp))
                if (!isReciteMode && effectiveResult != null) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // Match the button touch height so the badge and rounded action align.
                        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                            if (savedResult?.selfAssessment != null) {
                                AnswerResultCapsule(correct = savedResult.selfAssessment, selfAssessed = true)
                            } else if (effectiveResult.autoScored) {
                                AnswerResultCapsule(correct = effectiveResult.correct)
                            } else {
                                SubjectiveSubmittedCapsule(
                                    label = if (!hasLocalReferenceAnswer && question.type != QuestionType.SHORT) "已提交 · 无可靠标准答案" else if (question.type == QuestionType.SHORT) "已提交 · 未评" else "已提交作答"
                                )
                            }
                        }
                        PracticeNoteEntry(noteCounts, noteBank, question, openNotes)
                    }
                    if (savedResult != null && (savedResult.question.answer != question.answer ||
                            savedResult.question.clozeItems != question.clozeItems)) {
                        Text("本次结果按提交时的答案保留；下次作答使用修改后的答案。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val answerLabel = when {
                    temporaryAiAnswerText != null -> "AI 临时参考答案"
                    question.type == QuestionType.SHORT -> "参考答案"
                    else -> "正确答案"
                }
                NoticeCard("$answerLabel：\n$answerText", warning = false, renderMath = true)
                QuestionImagesBlock(question.imagesAt("answer"))
                if (hasLocalReferenceAnswer && temporaryAiAnswerText == null &&
                    answerText.isNotBlank() && answerText != "未识别答案" && answerText != "AI 临时参考答案"
                ) {
                    val clipboard = LocalClipboardManager.current
                    // The cloze result card also includes the learner's answers; copy only the reference.
                    val reference = if (question.type == QuestionType.CLOZE) {
                        ClozeSupport.answerSummary(question)
                    } else answerText
                    TextButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = {
                            clipboard.setText(AnnotatedString(reference))
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                Toast.makeText(context, "已复制参考答案", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) { Text("复制参考答案") }
                }
                if (!isReciteMode && question.type == QuestionType.SHORT &&
                    savedResult?.userAnswer?.any { it.isNotBlank() } == true
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = savedResult.selfAssessment == true,
                            onClick = { QuizRepository.assessCurrentShortAnswer(true) },
                            label = { Text("我答对了") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = savedResult.selfAssessment == false,
                            onClick = { QuizRepository.assessCurrentShortAnswer(false) },
                            label = { Text("我答错了") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    if (savedResult.selfAssessment != null) {
                        TextButton(
                            onClick = { QuizRepository.assessCurrentShortAnswer(null) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("清除自评") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                var analysisExpanded by rememberSaveable(currentSessionKey) { mutableStateOf(true) }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { analysisExpanded = !analysisExpanded }
                    ) { Text(if (analysisExpanded) "收起解析" else "展开解析") }
                    if (isReciteMode) PracticeNoteEntry(noteCounts, noteBank, question, openNotes)
                }
                if (analysisExpanded) {
                    Spacer(Modifier.height(4.dp))
                    MathText(
                        text = question.analysis.takeIf { it.isNotBlank() }
                            ?.let { practiceAnalysisForDisplay(it, displayOptions) }
                            ?.let(::formatAnalysisForDisplay)
                            ?: "暂无解析",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp, lineHeight = 25.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    QuestionImagesBlock(question.imagesAt("analysis"))
                }
            }
            if (canShowSingleQuestionAiAnalysis) {
                Spacer(Modifier.height(14.dp))
                SingleQuestionAiAnalysisPanel(
                    session = singleQuestionAiSession,
                    hintOnly = hintOnly,
                    hasImages = question.images.isNotEmpty(),
                    currentBankAnalysis = practiceAnalysisForDisplay(question.analysis, displayOptions),
                    onAnalyze = {
                        if (singleQuestionAiSession.analysis != null || singleQuestionAiSession.messages.isNotEmpty()) {
                            showSingleQuestionAiReanalyzeConfirm = true
                        } else {
                            runSingleQuestionAiAnalysis()
                        }
                    },
                    onToggleFollowUp = {
                        updateSingleQuestionAiSession {
                            it.copy(followUpExpanded = true, followUpText = "", error = null, saveNotice = null)
                        }
                    },
                    onSave = {
                        val aiAnalysis = singleQuestionAiSession.analysis
                        val requiresConfirmation = question.analysis.isNotBlank() ||
                            aiAnalysis?.matchesLocalAnswer == false ||
                            aiAnalysis?.needsReview == true
                        if (requiresConfirmation) {
                            showSingleQuestionAiSaveConfirm = true
                        } else {
                            saveSingleQuestionAiAnalysis()
                        }
                    }
                )
            }

            if (showSingleQuestionAiReanalyzeConfirm) {
                AlertDialog(
                    onDismissRequest = { showSingleQuestionAiReanalyzeConfirm = false },
                    title = { Text("重新生成AI解析？") },
                    text = {
                        Text("重新生成成功后会清空当前题目的追问记录，但不会修改已经保存到题库的解析。")
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showSingleQuestionAiReanalyzeConfirm = false
                                runSingleQuestionAiAnalysis()
                            }
                        ) {
                            Text("重新生成")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSingleQuestionAiReanalyzeConfirm = false }) {
                            Text("取消")
                        }
                    }
                )
            }

            if (showSingleQuestionAiSaveConfirm) {
                val aiAnalysis = singleQuestionAiSession.analysis
                val confirmMessage = buildString {
                    if (aiAnalysis?.matchesLocalAnswer == false || aiAnalysis?.needsReview == true) {
                        append("AI判断与题库答案可能不一致，或当前结果需要人工确认。\n\n")
                    }
                    if (question.analysis.isNotBlank()) {
                        append("当前题目已有解析，保存后将使用AI解析草稿覆盖原解析。\n\n")
                    }
                    append("本次操作只更新本题解析，不会修改题库答案，也不会清除当前答题结果。")
                }
                AlertDialog(
                    onDismissRequest = { showSingleQuestionAiSaveConfirm = false },
                    title = { Text("确认保存AI解析？") },
                    text = { Text(confirmMessage) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showSingleQuestionAiSaveConfirm = false
                                saveSingleQuestionAiAnalysis()
                            }
                        ) {
                            Text(if (question.analysis.isNotBlank()) "确认覆盖" else "确认保存")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSingleQuestionAiSaveConfirm = false }) {
                            Text("取消")
                        }
                    }
                )
            }

            if (showBatchSubmitConfirm) {
                BatchSubmitConfirmDialog(
                    unansweredCount = (batchGroupTotal - batchDraftAnsweredCount).coerceAtLeast(0),
                    onDismiss = { showBatchSubmitConfirm = false },
                    onConfirm = {
                        submitPracticeBatchWithMissingAnswerAi()
                        showBatchSubmitConfirm = false
                    }
                )
            }

            if (showPracticeAnswerSheet && !isReciteMode) {
                val answerSheetIndexes = if (isBatchPractice) batchGroupIndexes else practiceQuestions.indices.toList()
                val firstRestrictedUnsubmittedIndex = if (!isBatchPractice && QuizRepository.practiceNextRequiresResult) {
                    answerSheetIndexes.firstOrNull { index ->
                        val sessionKey = QuizRepository.practiceSessionKeyAt(index)
                        sessionKey == null || !QuizRepository.practiceAnswerResults.containsKey(sessionKey)
                    }
                } else {
                    null
                }
                val answerSheetEntries = answerSheetIndexes.map { index ->
                    val sessionKey = QuizRepository.practiceSessionKeyAt(index)
                    val submittedResult = sessionKey?.let { key -> QuizRepository.practiceAnswerResults[key] }
                    val canJump = when {
                        isBatchPractice -> true
                        !QuizRepository.practiceNextRequiresResult -> true
                        submittedResult != null -> true
                        firstRestrictedUnsubmittedIndex == null -> true
                        index <= firstRestrictedUnsubmittedIndex -> true
                        index == QuizRepository.practiceIndex -> true
                        else -> false
                    }
                    val status = when {
                        !canJump -> PracticeAnswerSheetStatus.LOCKED
                        isBatchBeforeSubmit && QuizRepository.isPracticeDraftAnswered(index) -> PracticeAnswerSheetStatus.ANSWERED
                        isBatchBeforeSubmit -> PracticeAnswerSheetStatus.UNANSWERED
                        submittedResult == null -> PracticeAnswerSheetStatus.UNANSWERED
                        !submittedResult.isScored -> PracticeAnswerSheetStatus.PENDING_REVIEW
                        submittedResult.correct -> PracticeAnswerSheetStatus.CORRECT
                        else -> PracticeAnswerSheetStatus.INCORRECT
                    }
                    PracticeAnswerSheetEntry(
                        index = index,
                        number = if (isBatchPractice) index - answerSheetIndexes.first() + 1 else index + 1,
                        current = index == QuizRepository.practiceIndex,
                        status = status,
                        enabled = canJump
                    )
                }
                PracticeAnswerSheetDialog(
                    entries = answerSheetEntries,
                    batchBeforeSubmit = isBatchBeforeSubmit,
                    batchSubmitted = isBatchSubmitted,
                    batchGroupNumber = batchGroupNumber,
                    batchGroupCount = batchGroupCount,
                    onJump = { index ->
                        if (isBatchSubmitted && batchReviewWrongOnly && index !in batchWrongIndexes) {
                            batchReviewWrongOnly = false
                        }
                        QuizRepository.goToPracticeQuestion(index)
                        showPracticeAnswerSheet = false
                        autoNextScope.launch { screenScrollState.scrollTo(0) }
                    },
                    onDismiss = { showPracticeAnswerSheet = false }
                )
            }
        }
            }

            val nextLabel = when {
                isResolvingUnsubmitted && nextUnsubmittedIndex != null -> "下一道未提交（$unsubmittedCount）"
                isResolvingUnsubmitted -> "当前题未提交"
                shouldOfferUnsubmittedCompletion -> "补答未提交（$unsubmittedCount）"
                else -> "下一题"
            }
            val nextEnabled = when {
                isResolvingUnsubmitted -> nextUnsubmittedIndex != null
                shouldOfferUnsubmittedCompletion -> firstUnsubmittedIndex != null
                else -> canGoNextPractice
            }
            val goNext: () -> Unit = {
                when {
                    isResolvingUnsubmitted -> goToNextUnsubmittedQuestion()
                    shouldOfferUnsubmittedCompletion -> startUnsubmittedReview()
                    else -> goNextPractice()
                }
            }
            StudySessionFooter {
                StudySessionArrow(previous = true, enabled = canGoPreviousPractice, label = "上一题", onClick = goPreviousPractice)
                val submitLabel = when {
                    !isReciteMode && isBatchBeforeSubmit -> if (batchMissingAnswerAiRunning) "正在获取 AI 参考" else "提交本组"
                    !isReciteMode && !isBatchPractice && !isSubmitted -> "提交答案"
                    isBatchSubmitted -> if (canStartNextBatchGroup) "进入下一组" else "完成练习"
                    shouldOfferUnsubmittedCompletion || isResolvingUnsubmitted || isPracticeComplete -> "完成练习"
                    else -> null
                }
                if (submitLabel == null) {
                    Button(enabled = nextEnabled, onClick = goNext, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(nextLabel)
                    }
                } else {
                    Button(
                        enabled = !batchMissingAnswerAiRunning && currentMissingAnswerAiState.status != MissingAnswerAiReferenceStatus.LOADING,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        onClick = {
                            when {
                                isBatchBeforeSubmit -> {
                                    if (batchDraftAnsweredCount < batchGroupTotal) showBatchSubmitConfirm = true
                                    else submitPracticeBatchWithMissingAnswerAi()
                                }
                                !isReciteMode && !isBatchPractice && !isSubmitted -> submitCurrentPracticeQuestion()
                                isBatchSubmitted && canStartNextBatchGroup -> {
                                    QuizRepository.startNextPracticeBatchGroup()
                                    batchReviewWrongOnly = false
                                    isPracticeProgressExpanded = true
                                }
                                shouldOfferUnsubmittedCompletion || isResolvingUnsubmitted -> showUnsubmittedCompleteConfirm = true
                                else -> QuizRepository.completePracticeSession()
                            }
                        }
                    ) { Text(submitLabel) }
                    StudySessionArrow(previous = false, enabled = nextEnabled, label = nextLabel, onClick = goNext)
                }
            }
        }
        if (showNotes) {
            PracticeNotesOverlay(noteBank, question) {
                focusManager.clearFocus(force = true)
                showNotes = false
            }
        }
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PracticeQuickEditScreen(
    onBack: () -> Unit,
    sessionUi: PracticeSessionUi = remember { PracticeSessionUi() }
) {
    val question = QuizRepository.currentPracticeQuestion()
    val currentSessionKey = QuizRepository.currentPracticeSessionKey().orEmpty()

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        ShirohaHeader(
            kicker = "题库",
            title = "编辑本题",
            subtitle = "修正当前练习题后，可直接返回继续刷题。"
        )

        if (question == null) {
            GlassCard { NoticeCard("当前没有可编辑的练习题。") }
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                text = "返回练习",
                primary = false,
                modifier = Modifier.height(44.dp),
                onClick = onBack
            )
            return
        }

        val editDrafts = sessionUi.forSeed(QuizRepository.practiceOptionShuffleSeed).quickEdits
        val draft = editDrafts.getOrPut(currentSessionKey) { PracticeQuickEditDraft(question) }
        var questionText by draft.questionText
        var answerText by draft.answerText
        var blankAnswerDrafts by draft.blankAnswerDrafts
        var analysisText by draft.analysisText
        var optionDrafts by draft.optionDrafts
        var clozeDrafts by draft.clozeDrafts
        var preview by rememberSaveable(currentSessionKey) { mutableStateOf(false) }
        var savedNotice by draft.savedNotice
        val isObjective = question.type == QuestionType.SINGLE ||
            question.type == QuestionType.MULTIPLE ||
            question.type == QuestionType.JUDGE
        val isStructuredBlank = question.type == QuestionType.BLANK && blankAnswerDrafts.isNotEmpty()
        val detectedBlankCount = MultiBlankSupport.countExplicitBlanks(questionText)
        val proposed = question.copy(
            question = normalizeQuickEditMultilineText(questionText),
            options = if (isObjective) optionDrafts.map { it.copy(text = normalizeQuickEditMultilineText(it.text)) } else question.options,
            answer = when {
                question.type == QuestionType.CLOZE -> clozeDrafts.map { it.answer }
                isStructuredBlank -> MultiBlankSupport.compatibilityAnswer(blankAnswerDrafts)
                isObjective -> parsePracticeEditKeys(answerText, question.copy(options = optionDrafts))
                else -> if (answerText == draft.initialAnswerText) question.answer
                    else parseQuickEditAnswer(answerText, question.type, optionDrafts)
            },
            blankAnswers = if (isStructuredBlank) blankAnswerDrafts else emptyList(),
            clozeItems = clozeDrafts,
            analysis = normalizeQuickEditMultilineText(analysisText)
        )
        BackHandler { editDrafts.remove(currentSessionKey); onBack() }

        GlassCard {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusChip("第 ${question.number.ifBlank { "-" }} 题")
                StatusChip(typeLabel(question.type))
                StatusChip("保留题型")
                TextButton(onClick = { preview = !preview }) { Text(if (preview) "返回编辑" else "预览排版") }
            }
            Spacer(Modifier.height(14.dp))
            if (preview) {
                PracticeQuestionEditPreview(proposed)
            } else {
                OutlinedTextField(
                    value = questionText,
                    onValueChange = {
                        questionText = it
                        savedNotice = ""
                    },
                    label = { Text("题干") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
                )

                if (question.images.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    NoticeCard("图片题图暂不在快速编辑中修改，保存后会继续保留原题图片。")
                }

                if (isObjective) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "选项",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    optionDrafts.forEachIndexed { index, option ->
                        OutlinedTextField(
                            value = option.text,
                            onValueChange = { value ->
                                optionDrafts = optionDrafts.toMutableList().also { drafts ->
                                    drafts[index] = option.copy(text = value)
                                }
                                savedNotice = ""
                            },
                            label = { Text("选项 ${option.key}") },
                            readOnly = question.type == QuestionType.JUDGE,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (question.type != QuestionType.JUDGE) Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActionPillButton(
                            icon = Icons.Rounded.Add,
                            text = "新增选项",
                            primary = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            fillWidthContent = true,
                            enabled = nextQuickEditOptionKey(optionDrafts) != null,
                            onClick = {
                                nextQuickEditOptionKey(optionDrafts)?.let { key ->
                                    optionDrafts = optionDrafts + Option(key = key, text = "")
                                    savedNotice = ""
                                }
                            }
                        )
                        ActionPillButton(
                            icon = Icons.Rounded.DeleteOutline,
                            text = "删除最后",
                            primary = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            fillWidthContent = true,
                            enabled = optionDrafts.size > minimumOptionCount(question.type) &&
                                question.imagesAt("option:${optionDrafts.last().key}").isEmpty(),
                            onClick = {
                                optionDrafts = optionDrafts.dropLast(1)
                                savedNotice = ""
                            }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                if (question.type == QuestionType.CLOZE) {
                    ClozeAnswerEditor(question.copy(clozeItems = clozeDrafts)) {
                        clozeDrafts = it.clozeItems
                        savedNotice = ""
                    }
                } else if (question.type == QuestionType.JUDGE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        optionDrafts.forEach { option ->
                            FilterChip(selected = option.key in proposed.answer,
                                onClick = { answerText = option.key; savedNotice = "" },
                                label = { Text(option.text) })
                        }
                    }
                } else if (isStructuredBlank) {
                    MultiBlankAnswerEditor(
                        blankAnswers = blankAnswerDrafts,
                        detectedBlankCount = detectedBlankCount,
                        onChange = {
                            blankAnswerDrafts = it
                            answerText = MultiBlankSupport.compatibilityAnswer(it).firstOrNull().orEmpty()
                            savedNotice = ""
                        },
                        onDisable = {
                            answerText = MultiBlankSupport.compatibilityAnswer(blankAnswerDrafts).firstOrNull().orEmpty()
                            blankAnswerDrafts = emptyList()
                            savedNotice = "已退出多空模式，保存后按旧版整体答案处理。"
                        }
                    )
                } else {
                    OutlinedTextField(
                        value = answerText,
                        onValueChange = {
                            answerText = it
                            savedNotice = ""
                        },
                        label = { Text(if (isObjective) "答案，例如 A 或 A/B" else "参考答案") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = when {
                            isObjective -> 1
                            question.type == QuestionType.SHORT -> 6
                            else -> 2
                        },
                        maxLines = if (question.type == QuestionType.SHORT) 16 else Int.MAX_VALUE,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = if (question.type == QuestionType.SHORT) ImeAction.Default else ImeAction.Next
                        )
                    )
                    if (question.type == QuestionType.BLANK && detectedBlankCount > 1) {
                        Spacer(Modifier.height(8.dp))
                        ActionPillButton(
                            icon = Icons.Rounded.Add,
                            text = "启用多空答案",
                            primary = false,
                            onClick = {
                                blankAnswerDrafts = MultiBlankSupport.initialGroups(questionText, parseQuickEditAnswer(answerText, question.type, emptyList()))
                                savedNotice = "请按题空顺序填写每一空答案。"
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = analysisText,
                    onValueChange = {
                        analysisText = it
                        savedNotice = ""
                    },
                    label = { Text("解析") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
                )
                Spacer(Modifier.height(10.dp))
                AiAnalysisFillPanel(
                    question = proposed,
                    currentAnalysis = analysisText,
                    onApplyAnalysis = { value ->
                        analysisText = value
                        savedNotice = "AI 建议解析已写入编辑框，保存后才会更新题库。"
                    }
                )

            }
            if (savedNotice.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                NoticeCard(savedNotice)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                text = "取消",
                primary = false,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                fillWidthContent = true,
                onClick = { editDrafts.remove(currentSessionKey); onBack() }
            )
            ActionPillButton(
                icon = Icons.Rounded.CheckCircle,
                text = "保存修改",
                primary = true,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                fillWidthContent = true,
                onClick = {
                    val error = validatePracticeQuestionEdit(question, proposed)
                    if (error != null) {
                        savedNotice = error
                        preview = false
                    } else if (QuizRepository.updateCurrentPracticeQuestion(proposed)) {
                        editDrafts.remove(currentSessionKey)
                        onBack()
                    } else {
                        savedNotice = "保存失败：未找到这道题的源题库。"
                    }
                }
            )
        }
    }
}


@Composable
private fun PracticeQuestionEditPreview(question: Question) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditPreviewField("题干", question.question)
        QuestionImagesBlock(question.imagesAt("stem"))
        question.options.forEach { option ->
            EditPreviewField("选项 ${option.key}", option.text)
            QuestionImagesBlock(question.imagesAt("option:${option.key}"))
        }
        question.clozeItems.forEach { item ->
            Text("第 ${item.number} 空", style = MaterialTheme.typography.titleSmall)
            item.options.forEach { EditPreviewField(it.key, it.text) }
        }
        val answer = question.answer.joinToString(
            if (question.type == QuestionType.SHORT) "\n\n" else " / "
        )
        EditPreviewField("参考答案", answer)
        QuestionImagesBlock(question.imagesAt("answer"))
        EditPreviewField("解析", question.analysis)
        QuestionImagesBlock(question.imagesAt("analysis"))
    }
}

@Composable
private fun EditPreviewField(label: String, value: String) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (value.isNotBlank()) InlineMarkdownPreview(value)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeSetupPanel(
    modifier: Modifier = Modifier,
    bankName: String,
    scopeSummary: String,
    totalQuestions: Int,
    availableCounts: Map<QuestionType, Int>,
    selectedTypes: Set<QuestionType>,
    selectedQuestionCount: Int,
    selectedQuestionCountMode: String,
    practiceOrderMode: String,
    sequentialStartMode: String,
    sequentialProgressStartNumber: Int,
    sequentialCustomStartNumber: Int,
    sequentialRangeText: String?,
    selectedPracticeMode: String,
    selectedBatchGroupSize: Int,
    selectedBatchGroupSizeMode: String,
    showInlineAnswerSettings: Boolean,
    onSelectPracticeMode: (String) -> Unit,
    onSelectPracticeOrderMode: (String) -> Unit,
    onSelectSequentialStartMode: (String) -> Unit,
    onSelectSequentialCustomStart: (Int) -> Unit,
    onToggleType: (QuestionType) -> Unit,
    onSelectQuestionCount: (Int, String) -> Unit,
    onSelectBatchGroupSize: (Int, String) -> Unit,
    onStartPractice: () -> Unit
) {
    val selectedAvailable = availableCounts.entries.sumOf { (type, count) -> if (type in selectedTypes) count else 0 }
    var showCustomCountDialog by remember { mutableStateOf(false) }
    var customQuestionCountText by remember(selectedAvailable) {
        mutableStateOf(selectedQuestionCount.coerceIn(1, selectedAvailable.coerceAtLeast(1)).toString())
    }
    var showCustomBatchGroupDialog by remember { mutableStateOf(false) }
    var customBatchGroupText by remember(selectedQuestionCount) {
        mutableStateOf(selectedBatchGroupSize.coerceIn(1, selectedQuestionCount.coerceAtLeast(1)).toString())
    }
    var showCustomSequentialStartDialog by remember { mutableStateOf(false) }
    var customSequentialStartText by remember(sequentialCustomStartNumber, selectedAvailable) {
        mutableStateOf(sequentialCustomStartNumber.coerceIn(1, selectedAvailable.coerceAtLeast(1)).toString())
    }

    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bankName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$scopeSummary · 选范围后开始",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ActionPillButton(
                icon = Icons.Rounded.PlayArrow,
                text = "开始练习",
                primary = selectedAvailable > 0,
                modifier = Modifier.height(46.dp),
                onClick = { if (selectedAvailable > 0) onStartPractice() }
            )
        }
        Spacer(Modifier.height(12.dp))

        Text("练习范围", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionPillButton(
                icon = Icons.Rounded.PlayArrow,
                text = "随机抽题",
                primary = practiceOrderMode == QuizRepository.PRACTICE_ORDER_RANDOM,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                fillWidthContent = true,
                onClick = { onSelectPracticeOrderMode(QuizRepository.PRACTICE_ORDER_RANDOM) }
            )
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.TextSnippet,
                text = "顺序刷题",
                primary = practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                fillWidthContent = true,
                onClick = { onSelectPracticeOrderMode(QuizRepository.PRACTICE_ORDER_SEQUENTIAL) }
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (practiceOrderMode == QuizRepository.PRACTICE_ORDER_RANDOM) "从已选题型中随机抽题。" else "按当前题库顺序从指定起点取题。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL) {
            Spacer(Modifier.height(10.dp))
            Text("顺序起点", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.PlayArrow,
                    text = "继续上次",
                    primary = sequentialStartMode == QuizRepository.SEQUENTIAL_START_LAST,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    fillWidthContent = true,
                    onClick = { onSelectSequentialStartMode(QuizRepository.SEQUENTIAL_START_LAST) }
                )
                ActionPillButton(
                    icon = Icons.AutoMirrored.Rounded.TextSnippet,
                    text = "从头开始",
                    primary = sequentialStartMode == QuizRepository.SEQUENTIAL_START_FIRST,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    fillWidthContent = true,
                    onClick = { onSelectSequentialStartMode(QuizRepository.SEQUENTIAL_START_FIRST) }
                )
                ActionPillButton(
                    icon = Icons.Rounded.EditNote,
                    text = "自选题号",
                    primary = sequentialStartMode == QuizRepository.SEQUENTIAL_START_CUSTOM,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    fillWidthContent = true,
                    onClick = {
                        customSequentialStartText = sequentialCustomStartNumber.coerceIn(1, selectedAvailable.coerceAtLeast(1)).toString()
                        showCustomSequentialStartDialog = true
                    }
                )
            }
            sequentialRangeText?.let { range ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = range,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        if (showInlineAnswerSettings) {
            Text("答题方式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.CheckCircle,
                    text = "即时反馈",
                    primary = selectedPracticeMode == QuizRepository.PRACTICE_MODE_INSTANT,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    fillWidthContent = true,
                    onClick = { onSelectPracticeMode(QuizRepository.PRACTICE_MODE_INSTANT) }
                )
                ActionPillButton(
                    icon = Icons.AutoMirrored.Rounded.TextSnippet,
                    text = "批量做题",
                    primary = selectedPracticeMode == QuizRepository.PRACTICE_MODE_BATCH,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    fillWidthContent = true,
                    onClick = { onSelectPracticeMode(QuizRepository.PRACTICE_MODE_BATCH) }
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (selectedPracticeMode == QuizRepository.PRACTICE_MODE_BATCH) "按每组题数连续做题，提交本组后统一看解析。" else "每题提交后立即查看结果和解析。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (selectedPracticeMode == QuizRepository.PRACTICE_MODE_BATCH) {
                Spacer(Modifier.height(10.dp))
                Text("每组题数", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(7.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    val safeMaxGroupSize = selectedQuestionCount.coerceAtLeast(1)
                    ActionPillButton(
                        icon = Icons.Rounded.PlayArrow,
                        text = "10题",
                        primary = selectedBatchGroupSizeMode == "10",
                        modifier = Modifier.height(44.dp),
                        enabled = safeMaxGroupSize >= 10,
                        onClick = { onSelectBatchGroupSize(10.coerceAtMost(safeMaxGroupSize), "10") }
                    )
                    ActionPillButton(
                        icon = Icons.Rounded.PlayArrow,
                        text = "20题",
                        primary = selectedBatchGroupSizeMode == "20",
                        modifier = Modifier.height(44.dp),
                        enabled = safeMaxGroupSize >= 20,
                        onClick = { onSelectBatchGroupSize(20.coerceAtMost(safeMaxGroupSize), "20") }
                    )
                    ActionPillButton(
                        icon = Icons.Rounded.PlayArrow,
                        text = "自定义",
                        primary = selectedBatchGroupSizeMode == "custom",
                        modifier = Modifier.height(44.dp),
                        onClick = {
                            customBatchGroupText = selectedBatchGroupSize.coerceIn(1, safeMaxGroupSize).toString()
                            showCustomBatchGroupDialog = true
                        }
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "当前每组 ${selectedBatchGroupSize.coerceIn(1, selectedQuestionCount.coerceAtLeast(1))} 题，提交本组后再进入下一组。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))
        }
        Text("题型", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        val visibleTypes = practiceTypeOrder.filter { (availableCounts[it] ?: 0) > 0 }
        val objectiveVisibleTypes = visibleTypes.filter { it in QuizRepository.objectiveQuestionTypes() }
        if (visibleTypes.size == objectiveVisibleTypes.size && visibleTypes.size in 2..3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visibleTypes.forEach { type ->
                    ActionPillButton(
                        icon = Icons.Rounded.CheckCircle,
                        text = "${compactTypeLabel(type)} ${availableCounts[type] ?: 0}",
                        primary = type in selectedTypes,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        fillWidthContent = true,
                        onClick = { onToggleType(type) }
                    )
                }
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                visibleTypes.forEach { type ->
                    ActionPillButton(
                        icon = Icons.Rounded.CheckCircle,
                        text = "${compactTypeLabel(type)} ${availableCounts[type] ?: 0}",
                        primary = type in selectedTypes,
                        modifier = Modifier.height(44.dp),
                        onClick = { onToggleType(type) }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("题量", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "可用 $selectedAvailable 题",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        if (selectedAvailable > 0) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                val safeAvailable = selectedAvailable
                val halfCount = (safeAvailable / 2).coerceAtLeast(1)
                ActionPillButton(
                    icon = Icons.Rounded.PlayArrow,
                    text = "自定义",
                    primary = selectedQuestionCountMode == "custom",
                    modifier = Modifier.height(44.dp),
                    onClick = {
                        customQuestionCountText = selectedQuestionCount.coerceIn(1, safeAvailable).toString()
                        showCustomCountDialog = true
                    }
                )
                buildList {
                    if (safeAvailable >= 50) add(Triple(50, "50 题", "50"))
                    if (safeAvailable >= 100) add(Triple(100, "100 题", "100"))
                    if (safeAvailable > 1) add(Triple(halfCount, "一半 $halfCount 题", "half"))
                    add(Triple(safeAvailable, "全部 $safeAvailable 题", "all"))
                }
                    .distinctBy { it.first }
                    .forEach { (count, label, mode) ->
                        ActionPillButton(
                            icon = Icons.Rounded.PlayArrow,
                            text = label,
                            primary = selectedQuestionCountMode == mode,
                            modifier = Modifier.height(44.dp),
                            onClick = { onSelectQuestionCount(count, mode) }
                        )
                    }
            }
        }
        if (selectedAvailable <= 0) {
            Spacer(Modifier.height(10.dp))
            val emptyTip = if (totalQuestions > 0) {
                "当前筛选范围内没有可练习题目。若题目已被斩题，可到题库详情的斩题本恢复后继续练习。"
            } else {
                "当前筛选没有可练习题目，请至少选择一种有题目的题型。"
            }
            NoticeCard(emptyTip, warning = true)
        }
    }

    if (showCustomSequentialStartDialog) {
        CustomQuestionCountDialog(
            title = "自选顺序起点",
            value = customSequentialStartText,
            maxCount = selectedAvailable.coerceAtLeast(1),
            onValueChange = { customSequentialStartText = it },
            onDismiss = { showCustomSequentialStartDialog = false },
            onConfirm = { startNumber ->
                onSelectSequentialCustomStart(startNumber)
                showCustomSequentialStartDialog = false
            }
        )
    }
    if (showCustomCountDialog) {
        CustomQuestionCountDialog(
            title = "自定义练习题量",
            value = customQuestionCountText,
            maxCount = selectedAvailable.coerceAtLeast(1),
            onValueChange = { customQuestionCountText = it },
            onDismiss = { showCustomCountDialog = false },
            onConfirm = { count ->
                onSelectQuestionCount(count, "custom")
                showCustomCountDialog = false
            }
        )
    }
    if (showCustomBatchGroupDialog) {
        CustomQuestionCountDialog(
            title = "自定义每组题数",
            value = customBatchGroupText,
            maxCount = selectedQuestionCount.coerceAtLeast(1),
            onValueChange = { customBatchGroupText = it },
            onDismiss = { showCustomBatchGroupDialog = false },
            onConfirm = { count ->
                onSelectBatchGroupSize(count, "custom")
                showCustomBatchGroupDialog = false
            }
        )
    }
}


@Composable
private fun PracticeSetupStepCard(
    index: String,
    text: String,
    selected: Boolean
) {
    Surface(
        modifier = Modifier
            .width(ShirohaDimens.StepPillWidth)
            .defaultMinSize(minHeight = ShirohaDimens.StepPillMinHeight),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShirohaDimens.StepPillHorizontalPadding, vertical = ShirohaDimens.StepPillVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$index  $text",
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}




@Composable
private fun FavoriteQuestionIconButton(
    favorited: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (favorited) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = if (favorited) "取消收藏当前题目" else "收藏当前题目",
            tint = if (favorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun QuestionMoreMenu(onEdit: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "更多题目操作")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("编辑本题") },
                leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
                onClick = { expanded = false; onEdit() })
        }
    }
}

@Composable
private fun SlashQuestionRoundButton(
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = ShirohaColors.BrandPrimarySoft,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSelected)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "斩",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactPracticeChip(
    text: String,
    selected: Boolean = false
) {
    Surface(
        modifier = Modifier.defaultMinSize(minHeight = 32.dp),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            color = if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.TextSecondary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Modifier.practiceNoRipplePillClick(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val shape = RoundedCornerShape(ShirohaRadius.Pill)
    return this
        .clip(shape)
        .clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
}

@Composable
private fun CompactPracticeActionChip(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .practiceNoRipplePillClick(onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = ShirohaColors.CardWhite86,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineStrong)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
private fun PracticeCompletionCard(
    total: Int,
    answered: Int,
    scoredAnswered: Int,
    correct: Int,
    onRestart: () -> Unit,
    onOpenRecords: () -> Unit,
    onExit: () -> Unit
) {
    val accuracy = if (scoredAnswered == 0) 0 else correct * 100 / scoredAnswered
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "本轮练习完成",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (scoredAnswered == answered) {
                        "共 $total 题 · 已提交 $answered 题 · 正确 $correct 题 · 正确率 $accuracy%"
                    } else {
                        "共 $total 题 · 已提交 $answered 题 · 已评 $scoredAnswered 题 · 正确率 $accuracy%"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionPillButton(
                icon = Icons.Rounded.PlayArrow,
                text = "再练一组",
                primary = true,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                fillWidthContent = true,
                onClick = onRestart
            )
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.TextSnippet,
                text = "查看记录",
                primary = false,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                fillWidthContent = true,
                onClick = onOpenRecords
            )
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                text = "返回设置",
                primary = false,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                fillWidthContent = true,
                onClick = onExit
            )
        }
    }
}


private fun practiceOptionResultStyle(
    optionKey: String,
    correctAnswers: List<String>,
    result: QuestionCheckResult?,
    revealAnswer: Boolean = false
): QuizOptionResultStyle {
    if (result == null && !revealAnswer) return QuizOptionResultStyle.Neutral
    val normalizedKey = optionKey.trim().uppercase()
    val isCorrectAnswer = correctAnswers.any { it.trim().uppercase() == normalizedKey }
    val isUserSelected = result?.userAnswer.orEmpty().any { it.trim().uppercase() == normalizedKey }
    return when {
        isCorrectAnswer -> QuizOptionResultStyle.Correct
        isUserSelected -> QuizOptionResultStyle.Wrong
        else -> QuizOptionResultStyle.Neutral
    }
}

@Composable
private fun SubjectiveAnswerEditor(
    type: QuestionType,
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    val isShortAnswer = type == QuestionType.SHORT
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (isShortAnswer) 132.dp else 58.dp),
            label = { Text(if (isShortAnswer) "你的作答" else "你的答案") },
            placeholder = { Text(if (isShortAnswer) "写下你的作答，提交后对照参考答案。" else "请输入填空内容") },
            singleLine = !isShortAnswer,
            minLines = if (isShortAnswer) 4 else 1,
            maxLines = if (isShortAnswer) 8 else 1,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = if (isShortAnswer) ImeAction.Default else ImeAction.Done
            )
        )
        Text(
            text = if (isShortAnswer) "回车可换行。点击提交后查看参考答案和解析，可自行评价。" else "填空题提交后会与参考答案自动比对。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubjectiveSubmittedCapsule(label: String = "已提交作答") {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = label
            liveRegion = LiveRegionMode.Polite
        },
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = ShirohaColors.BrandPrimarySoft.copy(alpha = if (ShirohaColors.isDarkMode) 0.82f else 0.72f),
        border = BorderStroke(ShirohaDimens.Hairline, accent.copy(alpha = 0.34f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = label,
                modifier = Modifier.size(15.dp),
                tint = accent
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

@Composable
private fun AnswerResultCapsule(correct: Boolean, selfAssessed: Boolean = false) {
    val accent = if (correct) ShirohaColors.StateSuccess else ShirohaColors.StateDanger
    val background = if (correct) ShirohaColors.StateSuccessSoft else ShirohaColors.StateDangerSoft
    val text = if (selfAssessed) {
        if (correct) "自评正确" else "自评错误"
    } else if (correct) "回答正确" else "回答错误"
    Surface(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = text
            liveRegion = LiveRegionMode.Polite
        },
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = background.copy(alpha = if (ShirohaColors.isDarkMode) 0.9f else 0.76f),
        border = BorderStroke(ShirohaDimens.Hairline, accent.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (correct) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = accent
                )
            } else {
                Text(
                    text = "×",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 18.sp),
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

@Composable
private fun PracticeProgressCard(
    total: Int,
    answered: Int,
    scoredAnswered: Int,
    correct: Int,
    batchBeforeSubmit: Boolean,
    batchSubmitted: Boolean,
    batchGroupNumber: Int,
    batchGroupCount: Int,
    wrongCount: Int,
    wrongOnly: Boolean,
    expanded: Boolean,
    reciteMode: Boolean = false,
    reciteIndex: Int = 0,
    onToggleWrongOnly: (() -> Unit)?,
    onToggle: () -> Unit
) {
    val accuracy = if (scoredAnswered == 0) 0 else correct * 100 / scoredAnswered
    if (!expanded) return

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (reciteMode) {
                    Text(
                        text = "背题模式",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "浏览 ${reciteIndex.coerceIn(1, total.coerceAtLeast(1))} / $total 题 · 不计入正确率",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (batchSubmitted) {
                    Text(
                        text = "批量复盘",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "第 $batchGroupNumber / $batchGroupCount 组",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = if (batchBeforeSubmit) "批量做题 · 第 $batchGroupNumber / $batchGroupCount 组" else "正确率",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!batchBeforeSubmit) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (scoredAnswered == answered) {
                                "已提交 $answered / $total 题 · 正确率 $accuracy%"
                            } else {
                                "已提交 $answered / $total 题 · 已评 $scoredAnswered 题 · 正确率 $accuracy%"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onToggleWrongOnly != null) {
                    PracticePanelCapsule(
                        text = if (wrongOnly) "看全部" else "只看错题",
                        enabled = wrongCount > 0,
                        onClick = onToggleWrongOnly
                    )
                }
                PracticePanelCapsule(
                    text = "收起",
                    onClick = onToggle
                )
            }
        }
    }
}

@Composable
private fun PracticePanelCapsule(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .practiceNoRipplePillClick(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (enabled) ShirohaColors.CardWhite86 else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (enabled) ShirohaColors.LineStrong else ShirohaColors.LineSoft)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else ShirohaColors.TextSecondary,
            maxLines = 1
        )
    }
}



@Composable
private fun Modifier.questionSwipeNavigation(
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
): Modifier {
    val thresholdPx = with(LocalDensity.current) { 62.dp.toPx() }
    val maxOffsetPx = if (LocalInkDisplay.current) 0f else with(LocalDensity.current) { 34.dp.toPx() }
    val swipeOffset = remember { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    var dragAmount by remember { mutableStateOf(0f) }
    val dragState = rememberDraggableState { dragDelta ->
        dragAmount += dragDelta
        if (maxOffsetPx > 0f) {
            val visualOffset = (dragAmount * 0.42f).coerceIn(-maxOffsetPx, maxOffsetPx)
            swipeScope.launch { swipeOffset.snapTo(visualOffset) }
        }
    }

    fun resetSwipeOffset() {
        if (maxOffsetPx > 0f) swipeScope.launch { swipeOffset.animateTo(0f, animationSpec = tween(durationMillis = 140)) }
    }

    val offsetFraction = if (maxOffsetPx > 0f) {
        (abs(swipeOffset.value) / maxOffsetPx).coerceIn(0f, 1f)
    } else {
        0f
    }

    return this
        .graphicsLayer {
            translationX = if (maxOffsetPx > 0f) swipeOffset.value else 0f
            alpha = 1f - offsetFraction * 0.05f
        }
        .draggable(
            state = dragState,
            orientation = Orientation.Horizontal,
            onDragStarted = {
                dragAmount = 0f
                if (maxOffsetPx > 0f) swipeScope.launch { swipeOffset.stop() }
            },
            onDragStopped = {
                when {
                    dragAmount <= -thresholdPx -> onSwipeLeft()
                    dragAmount >= thresholdPx -> onSwipeRight()
                }
                dragAmount = 0f
                resetSwipeOffset()
            }
        )
}


private enum class PracticeAnswerSheetStatus {
    UNANSWERED,
    ANSWERED,
    CORRECT,
    INCORRECT,
    PENDING_REVIEW,
    LOCKED
}

private data class PracticeAnswerSheetEntry(
    val index: Int,
    val number: Int,
    val current: Boolean,
    val status: PracticeAnswerSheetStatus,
    val enabled: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeAnswerSheetDialog(
    entries: List<PracticeAnswerSheetEntry>,
    batchBeforeSubmit: Boolean,
    batchSubmitted: Boolean,
    batchGroupNumber: Int,
    batchGroupCount: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val answeredCount = entries.count {
        it.status == PracticeAnswerSheetStatus.ANSWERED ||
            it.status == PracticeAnswerSheetStatus.CORRECT ||
            it.status == PracticeAnswerSheetStatus.INCORRECT ||
            it.status == PracticeAnswerSheetStatus.PENDING_REVIEW
    }
    val correctCount = entries.count { it.status == PracticeAnswerSheetStatus.CORRECT }
    val incorrectCount = entries.count { it.status == PracticeAnswerSheetStatus.INCORRECT }
    val pendingCount = entries.count { it.status == PracticeAnswerSheetStatus.PENDING_REVIEW }
    val lockedCount = entries.count { it.status == PracticeAnswerSheetStatus.LOCKED }
    val title = when {
        batchBeforeSubmit -> "第 $batchGroupNumber / $batchGroupCount 组答题卡"
        batchSubmitted -> "第 $batchGroupNumber / $batchGroupCount 组复盘答题卡"
        else -> "练习答题卡"
    }
    val summary = if (batchBeforeSubmit) {
        "已答 $answeredCount / ${entries.size}"
    } else {
        buildString {
            append("已提交 $answeredCount / ${entries.size} · 正确 $correctCount · 错误 $incorrectCount")
            if (pendingCount > 0) append(" · 待自评 $pendingCount")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    PracticeAnswerSheetLegendChip(text = "当前", current = true)
                    if (batchBeforeSubmit) {
                        PracticeAnswerSheetLegendChip(text = "已答", status = PracticeAnswerSheetStatus.ANSWERED)
                        PracticeAnswerSheetLegendChip(text = "未答", status = PracticeAnswerSheetStatus.UNANSWERED)
                    } else {
                        PracticeAnswerSheetLegendChip(text = "正确", status = PracticeAnswerSheetStatus.CORRECT)
                        PracticeAnswerSheetLegendChip(text = "错误", status = PracticeAnswerSheetStatus.INCORRECT)
                        if (pendingCount > 0) {
                            PracticeAnswerSheetLegendChip(text = "待自评", status = PracticeAnswerSheetStatus.PENDING_REVIEW)
                        }
                        PracticeAnswerSheetLegendChip(text = "未答", status = PracticeAnswerSheetStatus.UNANSWERED)
                    }
                    if (lockedCount > 0) {
                        PracticeAnswerSheetLegendChip(text = "锁定", status = PracticeAnswerSheetStatus.LOCKED)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.chunked(5).forEach { rowEntries ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            rowEntries.forEach { entry ->
                                PracticeAnswerSheetNumberChip(
                                    entry = entry,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onJump(entry.index) }
                                )
                            }
                            repeat(5 - rowEntries.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (lockedCount > 0) {
                    Text(
                        text = "已开启顺序练习限制，灰色题号暂不可跳转。",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShirohaColors.TextSecondary
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun PracticeAnswerSheetLegendChip(
    text: String,
    current: Boolean = false,
    status: PracticeAnswerSheetStatus = PracticeAnswerSheetStatus.UNANSWERED
) {
    val background = when {
        current -> ShirohaColors.BrandPrimarySoft
        status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccessSoft
        status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDangerSoft
        status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarningSoft
        status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.CardWhite86
        else -> ShirohaColors.CardMuted
    }
    val borderColor = when {
        current -> ShirohaColors.LineSelected
        status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarning
        status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.LineStrong
        else -> ShirohaColors.LineSoft
    }
    val textColor = when {
        current -> MaterialTheme.colorScheme.primary
        status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.TextWarning
        status == PracticeAnswerSheetStatus.LOCKED -> ShirohaColors.TextTertiary
        else -> ShirohaColors.TextSecondary
    }
    Surface(
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = background,
        border = BorderStroke(ShirohaDimens.Hairline, borderColor)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun PracticeAnswerSheetNumberChip(
    entry: PracticeAnswerSheetEntry,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val background = when {
        entry.current -> ShirohaColors.BrandPrimarySoft
        entry.status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccessSoft
        entry.status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDangerSoft
        entry.status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarningSoft
        entry.status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.CardWhite86
        else -> ShirohaColors.CardMuted
    }
    val borderColor = when {
        entry.current -> ShirohaColors.LineSelected
        entry.status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        entry.status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        entry.status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarning
        entry.status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.LineStrong
        else -> ShirohaColors.LineSoft
    }
    val textColor = when {
        entry.current -> MaterialTheme.colorScheme.primary
        entry.status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        entry.status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        entry.status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.TextWarning
        entry.status == PracticeAnswerSheetStatus.LOCKED -> ShirohaColors.TextTertiary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val stateLabel = when (entry.status) {
        PracticeAnswerSheetStatus.UNANSWERED -> "未答"
        PracticeAnswerSheetStatus.ANSWERED -> "已答"
        PracticeAnswerSheetStatus.CORRECT -> "正确"
        PracticeAnswerSheetStatus.INCORRECT -> "错误"
        PracticeAnswerSheetStatus.PENDING_REVIEW -> "待自评"
        PracticeAnswerSheetStatus.LOCKED -> "暂不可跳转"
    }
    val description = buildString {
        append("第 ${entry.number} 题，")
        if (entry.current) append("当前题，")
        append(stateLabel)
    }
    val inkMark = if (!LocalInkDisplay.current) "" else when (entry.status) {
        PracticeAnswerSheetStatus.CORRECT -> "✓"
        PracticeAnswerSheetStatus.INCORRECT -> "×"
        else -> ""
    }
    Surface(
        modifier = modifier
            .height(38.dp)
            .alpha(if (entry.enabled) 1f else 0.56f)
            .semantics { contentDescription = description }
            .practiceNoRipplePillClick(enabled = entry.enabled, onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = background,
        border = BorderStroke(ShirohaDimens.Hairline, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "${entry.number}$inkMark",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun UnsubmittedPracticeConfirmDialog(
    unansweredCount: Int,
    onDismiss: () -> Unit,
    onReturnToAnswer: () -> Unit,
    onComplete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("还有 $unansweredCount 题未提交") },
        text = { Text("可以返回补答，或将未提交题按未作答处理后完成练习。") },
        confirmButton = {
            TextButton(onClick = onComplete) {
                Text("按未作答处理并完成")
            }
        },
        dismissButton = {
            TextButton(onClick = onReturnToAnswer) {
                Text("返回补答")
            }
        }
    )
}

@Composable
private fun PracticeExitConfirmDialog(
    canSaveProgress: Boolean,
    savesCheckpoint: Boolean,
    reciteMode: Boolean,
    onDismiss: () -> Unit,
    onDirectExit: () -> Unit,
    onSaveAndExit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("退出练习？") },
        text = {
            Text(
                text = if (canSaveProgress) {
                    if (savesCheckpoint) {
                        "保存退出会保留位置和作答草稿。结束练习则将已提交的作答记入学习记录。"
                    } else if (reciteMode) {
                        "保存退出后，下次背题可从当前位置继续。直接退出不会更新背题进度。"
                    } else {
                        "保存退出后，下次可从当前位置继续。直接退出不会更新顺序进度。"
                    }
                } else {
                    "退出后将结束当前练习。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            if (canSaveProgress) {
                TextButton(onClick = onSaveAndExit) { Text("保存退出") }
            } else {
                TextButton(onClick = onDirectExit) { Text("退出") }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text("取消") }
                if (canSaveProgress) {
                    TextButton(onClick = onDirectExit) { Text(if (savesCheckpoint) "结束练习" else "直接退出") }
                }
            }
        }
    )
}

@Composable
private fun BatchSubmitConfirmDialog(
    unansweredCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("提交本组？") },
        text = {
            Text(
                text = if (unansweredCount > 0) {
                    "还有 $unansweredCount 题未作答，提交后会按错误处理。确定仍然提交吗？"
                } else {
                    "提交后将统一判分，并进入解析复盘。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("提交") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}


@Composable
private fun CustomQuestionCountDialog(
    title: String,
    value: String,
    maxCount: Int,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "请输入 1～$maxCount 之间的题数。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { onValueChange(it.filter { ch -> ch.isDigit() }.take(4)) },
                    singleLine = true,
                    label = { Text("题量") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val count = value.toIntOrNull()?.coerceIn(1, maxCount) ?: 1
                    onConfirm(count)
                }
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun normalizeVisiblePracticeCountMode(mode: String, availableCount: Int): String {
    return when {
        mode == "50" && availableCount >= 50 -> "50"
        mode == "100" && availableCount >= 100 -> "100"
        mode == "half" -> "half"
        mode == "all" -> "all"
        else -> "custom"
    }
}

internal fun resolvePracticeQuestionCount(
    mode: String,
    customCount: Int,
    availableCount: Int
): Int {
    val safeAvailable = availableCount.coerceAtLeast(1)
    return when (mode) {
        "50" -> 50.coerceAtMost(safeAvailable)
        "100" -> 100.coerceAtMost(safeAvailable)
        "half" -> (safeAvailable / 2).coerceAtLeast(1)
        "all" -> safeAvailable
        else -> customCount.coerceIn(1, safeAvailable)
    }
}

private fun practiceQuestionHasUsableReferenceAnswer(question: Question): Boolean {
    return if (question.type == QuestionType.CLOZE) {
        ClozeSupport.hasCompleteReference(question)
    } else if (question.type == QuestionType.BLANK && MultiBlankSupport.hasStructuredAnswers(question)) {
        question.blankAnswers.any { group -> group.any { it.isNotBlank() } }
    } else {
        question.answer.any { it.isNotBlank() }
    }
}

private fun practiceTemporaryAiReferenceAnswer(
    question: Question,
    analysis: AiSingleQuestionAnalysis
): List<String> {
    if (analysis.needsReview || analysis.confidence.trim().equals("LOW", ignoreCase = true)) return emptyList()
    val raw = analysis.suggestedAnswer.trim()
    if (raw.isBlank() || raw.equals("无法判断", ignoreCase = true)) return emptyList()
    return when (question.type) {
        QuestionType.SINGLE -> {
            val parsed = AnswerTokenParser.parseObjectiveAnswers(raw, question.options.map { it.key })
            parsed.takeIf { it.size == 1 } ?: emptyList()
        }
        QuestionType.MULTIPLE -> AnswerTokenParser.parseObjectiveAnswers(raw, question.options.map { it.key })
        QuestionType.JUDGE -> {
            AnswerTokenParser.parseJudgeAnswer(raw).takeIf { it.size == 1 }
                ?: AnswerTokenParser.parseObjectiveAnswers(raw, listOf("A", "B")).takeIf { it.size == 1 }
                ?: emptyList()
        }
        QuestionType.CLOZE -> emptyList()
        QuestionType.BLANK -> {
            if (MultiBlankSupport.hasStructuredAnswers(question)) emptyList() else listOf(raw)
        }
        QuestionType.SHORT -> listOf(raw)
    }
}

private fun practiceTemporaryAiReferenceDisplayAnswer(
    question: Question,
    analysis: AiSingleQuestionAnalysis,
    parsedReference: List<String>
): String {
    val raw = analysis.suggestedAnswer.trim()
    return when (question.type) {
        QuestionType.SINGLE, QuestionType.MULTIPLE -> parsedReference.joinToString(" / ")
        QuestionType.JUDGE -> parsedReference.joinToString(" / ") { value ->
            when (value.trim().uppercase()) {
                "A", "正确", "对", "是", "TRUE", "T", "√" -> "正确"
                "B", "错误", "错", "否", "FALSE", "F", "×", "X" -> "错误"
                else -> value
            }
        }
        else -> raw.ifBlank { parsedReference.joinToString(" / ") }
    }
}

@Composable
private fun MissingAnswerAiReferenceCard(state: MissingAnswerAiReferenceState) {
    val isWarning = state.status == MissingAnswerAiReferenceStatus.REVIEW || state.status == MissingAnswerAiReferenceStatus.ERROR
    val title = when (state.status) {
        MissingAnswerAiReferenceStatus.IDLE -> "AI 临时参考答案"
        MissingAnswerAiReferenceStatus.LOADING -> "正在获取 AI 临时参考答案"
        MissingAnswerAiReferenceStatus.READY -> "已采用 AI 临时参考答案"
        MissingAnswerAiReferenceStatus.REVIEW -> "AI 结果需要人工确认"
        MissingAnswerAiReferenceStatus.ERROR -> "AI 临时参考不可用"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isWarning) ShirohaColors.StateDangerSoft.copy(alpha = 0.45f) else ShirohaColors.BrandPrimarySoft.copy(alpha = 0.5f),
        border = BorderStroke(
            ShirohaDimens.Hairline,
            if (isWarning) ShirohaColors.StateDanger.copy(alpha = 0.28f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            state.displayAnswer.takeIf { it.isNotBlank() }?.let { answer ->
                SelectableAiResponse(
                    source = answer,
                    display = "参考：$answer",
                    copyLabel = "复制 AI 参考答案",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = state.message.ifBlank {
                    if (state.status == MissingAnswerAiReferenceStatus.IDLE) {
                        "题库未提供答案。提交后可临时调用 AI；结果只用于本次练习，不会写回题库。"
                    } else {
                        "AI 结果仅供参考。"
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal class PracticeQuickEditDraft(question: Question) {
    val questionText = mutableStateOf(question.question)
    val initialAnswerText = question.answer.joinToString(if (question.type == QuestionType.SHORT) "\n\n" else " / ")
    val answerText = mutableStateOf(initialAnswerText)
    val clozeDrafts = mutableStateOf<List<ClozeItem>>(question.clozeItems)
    val blankAnswerDrafts = mutableStateOf(question.blankAnswers)
    val analysisText = mutableStateOf(question.analysis)
    val optionDrafts = mutableStateOf(initialQuickEditOptions(question))
    val savedNotice = mutableStateOf("")
}

internal class PracticeSessionUi {
    private var seed: Long? = null
    private var data = QuestionUi()
    fun forSeed(next: Long): QuestionUi {
        if (seed != next) {
            seed = next
            data = QuestionUi()
        }
        return data
    }

    class QuestionUi {
        val scrollState = ScrollState(initial = 0)
        val quickEdits = mutableMapOf<String, PracticeQuickEditDraft>()
        val singleQuestionAiSessions = mutableStateMapOf<Pair<String, Boolean>, SingleQuestionAiSessionState>()
        val missingAnswerAiReferences = mutableStateMapOf<String, MissingAnswerAiReferenceState>()
    }
}

internal enum class MissingAnswerAiReferenceStatus {
    IDLE,
    LOADING,
    READY,
    REVIEW,
    ERROR
}

internal data class MissingAnswerAiReferenceState(
    val status: MissingAnswerAiReferenceStatus = MissingAnswerAiReferenceStatus.IDLE,
    val referenceAnswer: List<String> = emptyList(),
    val displayAnswer: String = "",
    val analysis: AiSingleQuestionAnalysis? = null,
    val message: String = ""
)

internal enum class SingleQuestionAiLoadingAction {
    ANALYZE,
    FOLLOW_UP
}

internal data class SingleQuestionAiChatMessage(
    val isUser: Boolean,
    val content: String
)

internal data class SingleQuestionAiSessionState(
    val initialAnalysis: AiSingleQuestionAnalysis? = null,
    val analysis: AiSingleQuestionAnalysis? = null,
    val messages: List<SingleQuestionAiChatMessage> = emptyList(),
    val followUpExpanded: Boolean = false,
    val followUpText: String = "",
    val loadingAction: SingleQuestionAiLoadingAction? = null,
    val error: String? = null,
    val saveNotice: String? = null
)

private fun singleQuestionAiAvailabilityError(context: Context): String? {
    if (!QuizRepository.aiSingleQuestionAnalysisEnabled) return "请先在「我的 → AI 设置」启用题目页 AI 分析。"
    if (!QuizRepository.isAiConfigured()) return "请先在「我的 → AI 设置」填写接口地址、模型和所需的 API Key。"
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    if (connectivity?.activeNetwork == null) return "当前离线，可继续答题。联网后再问 AI。"
    return null
}

private fun singleQuestionAiRequestError(error: Throwable): String =
    if (error.cause is java.io.InterruptedIOException || error is java.io.InterruptedIOException) {
        "AI 请求超时，可继续答题或稍后重试。"
    } else {
        "AI 请求失败，请检查网络、接口地址或模型设置。"
    }

@Composable
private fun SingleQuestionAiAnalysisPanel(
    session: SingleQuestionAiSessionState,
    hintOnly: Boolean,
    hasImages: Boolean,
    currentBankAnalysis: String,
    onAnalyze: () -> Unit,
    onToggleFollowUp: () -> Unit,
    onSave: () -> Unit
) {
    val analysis = session.analysis
    val isLoading = session.loadingAction != null
    val isSaved = analysis?.analysis
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.let { it == currentBankAnalysis.trim() }
        ?: false

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!hintOnly) {
            Text(singleQuestionAiDisclosure(hintOnly = false), style = MaterialTheme.typography.bodySmall)
            if (hasImages) Text("本题含图。AI 只收到文字，可能无法判断依赖图像的问题。", style = MaterialTheme.typography.bodySmall)
        }
        if (hintOnly) {
            TextButton(onClick = onToggleFollowUp, enabled = !isLoading) { Text("问 AI") }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.AutoAwesome,
                    text = if (session.loadingAction == SingleQuestionAiLoadingAction.ANALYZE) "生成中" else "AI补解析",
                    primary = analysis == null,
                    enabled = !isLoading,
                    modifier = Modifier
                        .weight(1.05f)
                        .height(46.dp),
                    fillWidthContent = true,
                    onClick = onAnalyze
                )
                ActionPillButton(
                    icon = Icons.Rounded.EditNote,
                    text = if (session.loadingAction == SingleQuestionAiLoadingAction.FOLLOW_UP) "回复中" else "问 AI",
                    primary = false,
                    enabled = !isLoading,
                    modifier = Modifier
                        .weight(0.85f)
                        .height(46.dp),
                    fillWidthContent = true,
                    onClick = onToggleFollowUp
                )
                ActionPillButton(
                    icon = Icons.Rounded.CheckCircle,
                    text = if (isSaved) "已保存" else "保存到题库",
                    primary = analysis != null && !isSaved,
                    enabled = analysis?.analysis?.isNotBlank() == true && !isLoading && !isSaved,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(46.dp),
                    fillWidthContent = true,
                    onClick = onSave
                )
            }
        }

        when (session.loadingAction) {
            SingleQuestionAiLoadingAction.ANALYZE -> NoticeCard("AI 正在生成本题解析，请稍候。", warning = false)
            SingleQuestionAiLoadingAction.FOLLOW_UP -> NoticeCard("AI 正在结合原题和对话继续回答，请稍候。", warning = false)
            null -> Unit
        }
        session.error?.takeIf { it.isNotBlank() }?.let { message ->
            NoticeCard(message, warning = true)
        }
        session.saveNotice?.takeIf { it.isNotBlank() }?.let { message ->
            NoticeCard(message, warning = false)
        }
        analysis?.let { result ->
            SingleQuestionAiResultCard(result)
        }
        if (session.messages.isNotEmpty()) {
            SingleQuestionAiConversationCard(session.messages)
        }
    }
}

private fun singleQuestionAiDisclosure(hintOnly: Boolean): String = if (hintOnly) {
    "发送时会把本题题干、选项和当前提问对话发给你配置的 AI 服务。答题阶段只请求提示。"
} else {
    "AI 请求会把本题题干、选项、作答、参考答案、解析及相关对话发给你配置的服务。"
}

@Composable
private fun SingleQuestionAiFollowUpPage(
    session: SingleQuestionAiSessionState,
    hintOnly: Boolean,
    hasImages: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onCancel: () -> Unit
) {
    val isSending = session.loadingAction != null
    // Replace the exercise content in the same window. The swipe handler, question
    // footer, and answer buttons are absent from this page while composing or sending.
    BackHandler { if (!isSending) onCancel() }
    Column(Modifier.fillMaxSize().imePadding()) {
        StudySessionHeader(
            title = "问 AI",
            detail = if (hintOnly) "答题提示" else "追问题目解析",
            onBack = if (isSending) null else onCancel
        )
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(singleQuestionAiDisclosure(hintOnly), style = MaterialTheme.typography.bodySmall)
            if (hasImages) Text("本题含图。AI 只收到文字。", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = session.followUpText,
                onValueChange = onTextChange,
                label = { Text("你的问题") },
                placeholder = { Text(if (hintOnly) "例如：我可以先检查哪个条件？" else "例如：这一步为什么成立？") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 8,
                enabled = !isSending,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
            )
            if (isSending) {
                NoticeCard("AI 正在结合原题和对话继续回答，请稍候。", warning = false)
            }
            session.error?.takeIf { it.isNotBlank() }?.let {
                NoticeCard(it, warning = true)
            }
        }
        StudySessionFooter {
            TextButton(
                onClick = onCancel,
                enabled = !isSending,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("取消") }
            Button(
                onClick = onSend,
                enabled = session.followUpText.isNotBlank() && !isSending,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text(if (isSending) "发送中…" else "确定发送") }
        }
    }
}

@Composable
private fun SingleQuestionAiConversationCard(messages: List<SingleQuestionAiChatMessage>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ShirohaColors.CardWhite68,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "追问记录",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            messages.forEach { message ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (message.isUser) "你" else "AI",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (message.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (message.isUser) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardWhite78
                    ) {
                        val display = formatAnalysisForDisplay(message.content)
                        val style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp)
                        val color = MaterialTheme.colorScheme.onSurface
                        val padding = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        if (message.isUser) {
                            MathText(display, modifier = padding, style = style, color = color)
                        } else {
                            SelectableAiResponse(
                                source = message.content,
                                display = display,
                                copyLabel = "复制 AI 回复",
                                style = style,
                                color = color,
                                modifier = padding
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleQuestionAiResultCard(result: AiSingleQuestionAnalysis) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ShirohaColors.CardWhite68,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI解析草稿",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusChip(text = aiConfidenceLabel(result.confidence))
            }
            if (result.suggestedAnswer.isNotBlank()) {
                SelectableAiResponse(
                    source = result.suggestedAnswer,
                    display = "参考答案：${result.suggestedAnswer}",
                    copyLabel = "复制 AI 参考答案",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            result.matchesLocalAnswer?.let { matched ->
                Text(
                    text = if (matched) "与题库答案：一致" else "与题库答案：可能不一致，建议人工确认",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            if (result.needsReview) {
                Text(
                    text = "需要人工确认",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
            SelectableAiResponse(
                source = result.analysis,
                display = formatAnalysisForDisplay(result.analysis),
                copyLabel = "复制 AI 解析",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            result.warning.takeIf { it.isNotBlank() }?.let { warning ->
                Text(
                    text = "提示：$warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = "保存时只更新本题解析，不会修改题库答案。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun mergeAiWarnings(existing: String, incoming: String): String {
    return listOf(existing.trim(), incoming.trim())
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString("；")
}

private fun aiConfidenceLabel(confidence: String): String {
    return when (confidence.trim().uppercase()) {
        "HIGH" -> "可信度 高"
        "LOW" -> "可信度 低"
        else -> "可信度 中"
    }
}

private fun formatAnalysisForDisplay(analysis: String): String {
    return analysis.trim()
        .replace(Regex("\\s*(?=([A-HＡ-Ｈ])项[，,：:])"), "\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

private data class PracticeDisplayOption(
    val displayKey: String,
    val originalKey: String,
    val text: String
)

private fun practiceDisplayOptions(
    question: Question,
    shuffleEnabled: Boolean,
    sessionSeed: Long,
    sessionKey: String
): List<PracticeDisplayOption> {
    val choices = question.withJudgeOptions().options
    val canShuffle = shuffleEnabled &&
        (question.type == QuestionType.SINGLE || question.type == QuestionType.MULTIPLE) &&
        choices.size > 1
    val orderedOptions = if (canShuffle) {
        val seedSource = "$sessionKey|${question.number}|${question.question}"
        val seed = sessionSeed xor seedSource.hashCode().toLong()
        choices.toMutableList().also { options ->
            java.util.Collections.shuffle(options, java.util.Random(seed))
        }
    } else {
        choices
    }
    return orderedOptions.mapIndexed { index, option ->
        PracticeDisplayOption(
            displayKey = if (canShuffle) practiceDisplayKey(index) else option.key,
            originalKey = option.key,
            text = option.text
        )
    }
}

private fun practiceDisplayKey(index: Int): String {
    return if (index in 0..25) ('A'.code + index).toChar().toString() else (index + 1).toString()
}

private fun practiceAnswersForDisplay(
    answers: List<String>,
    originalToDisplay: Map<String, String>
): List<String> {
    return answers.map { answer ->
        val normalized = answer.trim().uppercase()
        originalToDisplay[normalized] ?: answer
    }
}

private fun optionCorrectAnswersForDisplay(question: Question): List<String> {
    if (question.type != QuestionType.JUDGE) return question.answer
    return question.answer.mapNotNull(question::judgeOptionKey).distinct()
}

private fun practiceQuestionForDisplay(
    question: Question,
    displayOptions: List<PracticeDisplayOption>
): Question {
    if (question.type != QuestionType.SINGLE && question.type != QuestionType.MULTIPLE) return question
    val originalToDisplay = displayOptions.associate { it.originalKey.trim().uppercase() to it.displayKey }
    return question.copy(
        options = displayOptions.map { Option(key = it.displayKey, text = it.text) },
        answer = practiceAnswersForDisplay(question.answer, originalToDisplay),
        analysis = practiceAnalysisForDisplay(question.analysis, displayOptions)
    )
}

private fun practiceAnalysisForDisplay(
    analysis: String,
    displayOptions: List<PracticeDisplayOption>
): String {
    val originalToDisplay = displayOptions.associate { option ->
        normalizeAnalysisOptionKey(option.originalKey) to option.displayKey
    }
    return remapAnalysisOptionReferences(analysis, originalToDisplay)
}

private fun practiceAnalysisForStorage(
    analysis: String,
    displayOptions: List<PracticeDisplayOption>
): String {
    val displayToOriginal = displayOptions.associate { option ->
        normalizeAnalysisOptionKey(option.displayKey) to option.originalKey
    }
    return remapAnalysisOptionReferences(analysis, displayToOriginal)
}

private fun remapAnalysisOptionReferences(
    analysis: String,
    keyMap: Map<String, String>
): String {
    if (analysis.isBlank() || keyMap.isEmpty() || keyMap.all { (source, target) -> source == normalizeAnalysisOptionKey(target) }) {
        return analysis
    }

    val placeholders = linkedMapOf<String, String>()
    var placeholderIndex = 0
    fun mapped(rawKey: String): String {
        val target = keyMap[normalizeAnalysisOptionKey(rawKey)] ?: return rawKey
        val token = "\uE000${placeholderIndex++}\uE001"
        placeholders[token] = target
        return token
    }

    var text = analysis
    text = Regex("(?<![A-Za-z0-9_])([A-HＡ-Ｈ])(\\s*(?:项|选项))").replace(text) { match ->
        mapped(match.groupValues[1]) + match.groupValues[2]
    }
    text = Regex("(选项\\s*)([A-HＡ-Ｈ])(?![A-Za-z0-9_])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2])
    }
    text = Regex("([（(]\\s*)([A-HＡ-Ｈ])(\\s*[）)])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2]) + match.groupValues[3]
    }
    text = Regex("((?:正确答案|答案|应选|选择|选)\\s*(?:为|是|：|:)?\\s*)([A-HＡ-Ｈ])(?![A-Za-z0-9_])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2])
    }
    text = Regex("(?<![A-Za-z0-9_])([A-HＡ-Ｈ])(\\s*(?:项)?\\s*(?:不正确|不符合|正确|错误|符合))").replace(text) { match ->
        mapped(match.groupValues[1]) + match.groupValues[2]
    }
    text = Regex("(?m)(^\\s*)([A-HＡ-Ｈ])(\\s*[.．、:：])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2]) + match.groupValues[3]
    }
    placeholders.forEach { (token, target) -> text = text.replace(token, target) }
    return text
}

private fun normalizeAnalysisOptionKey(rawKey: String): String {
    val key = rawKey.trim()
    if (key.length != 1) return key.uppercase()
    val char = key[0]
    return when (char) {
        in 'Ａ'..'Ｈ' -> ('A'.code + (char.code - 'Ａ'.code)).toChar().toString()
        else -> char.uppercaseChar().toString()
    }
}

private val practiceTypeOrder = listOf(
    QuestionType.SINGLE,
    QuestionType.MULTIPLE,
    QuestionType.JUDGE,
    QuestionType.CLOZE,
    QuestionType.BLANK,
    QuestionType.SHORT
)


private fun initialQuickEditOptions(question: Question): List<Option> {
    if (question.type == QuestionType.JUDGE) {
        val original = question.withJudgeOptions().options
        val correct = question.judgeOptionKey("对")
        return original.map { it.copy(text = if (it.key == correct) "对" else "错") }
    }
    if (question.options.isNotEmpty()) return question.options
    return when (question.type) {
        QuestionType.SINGLE,
        QuestionType.MULTIPLE -> listOf("A", "B", "C", "D").map { key -> Option(key, "") }
        else -> emptyList()
    }
}

private fun minimumOptionCount(type: QuestionType): Int = when (type) {
    QuestionType.JUDGE -> 2
    QuestionType.SINGLE,
    QuestionType.MULTIPLE -> 2
    else -> 0
}

private fun nextQuickEditOptionKey(options: List<Option>): String? {
    val used = options.map { it.key.uppercase() }.toSet()
    return ('A'..'H').firstOrNull { it.toString() !in used }?.toString()
}

private fun parseQuickEditAnswer(raw: String, type: QuestionType, options: List<Option>): List<String> {
    val trimmed = if (type == QuestionType.SHORT) normalizeQuickEditMultilineText(raw) else raw.trim()
    if (trimmed.isBlank()) return emptyList()
    return when (type) {
        QuestionType.SINGLE,
        QuestionType.MULTIPLE,
        QuestionType.JUDGE -> {
            val upper = trimmed.uppercase()
            val normalized = when (upper) {
                "正确", "对", "是", "TRUE", "T", "√" -> "A"
                "错误", "错", "否", "FALSE", "F", "×", "X" -> "B"
                else -> upper
            }
            val optionKeys = options.map { it.key.uppercase() }.toSet()
            val tokens = normalized
                .split(Regex("""[\s,，、/|;；]+"""))
                .flatMap { token ->
                    if (token.length > 1 && token.all { it in 'A'..'Z' }) {
                        token.map { it.toString() }
                    } else {
                        listOf(token)
                    }
                }
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() && it in optionKeys }
                .distinct()
            tokens
        }
        QuestionType.BLANK,
        QuestionType.CLOZE,
        QuestionType.SHORT -> listOf(trimmed)
    }
}


private fun normalizeQuickEditMultilineText(value: String): String {
    val normalized = value.replace("\r\n", "\n").replace('\r', '\n')
    if ('\n' !in normalized && '\t' !in normalized && "```" !in normalized) return normalized.trim()
    val rows = normalized.split('\n').toMutableList()
    while (rows.isNotEmpty() && rows.first().isBlank()) rows.removeAt(0)
    while (rows.isNotEmpty() && rows.last().isBlank()) rows.removeAt(rows.lastIndex)
    return rows.joinToString("\n")
}


private fun compactTypeLabel(type: QuestionType): String = when (type) {
    QuestionType.SINGLE -> "单选"
    QuestionType.MULTIPLE -> "多选"
    QuestionType.JUDGE -> "判断"
    QuestionType.CLOZE -> "完形"
    QuestionType.BLANK -> "填空"
    QuestionType.SHORT -> "简答"
}

private fun typeLabel(type: QuestionType): String = when (type) {
    QuestionType.SINGLE -> "单选题"
    QuestionType.MULTIPLE -> "多选题"
    QuestionType.JUDGE -> "判断题"
    QuestionType.CLOZE -> "完形填空"
    QuestionType.BLANK -> "填空题"
    QuestionType.SHORT -> "简答题"
}
