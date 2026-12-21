package com.yiqiu.shirohaquiz.ui.app

import androidx.activity.compose.BackHandler
import com.yiqiu.shirohaquiz.ui.screens.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.yiqiu.shirohaquiz.document.DocumentRecognitionManager
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.DocumentTaskCapsule
import com.yiqiu.shirohaquiz.ui.components.rootEntryMotion
import com.yiqiu.shirohaquiz.ui.components.LocalFlowMotion
import com.yiqiu.shirohaquiz.ui.screens.rememberFlowMotion
import com.yiqiu.shirohaquiz.ui.theme.FlowTokens
import com.yiqiu.shirohaquiz.ui.components.WebDavTaskCapsule
import com.yiqiu.shirohaquiz.ui.screens.AboutScreen
import com.yiqiu.shirohaquiz.ui.screens.AiSettingsScreen
import com.yiqiu.shirohaquiz.ui.screens.BankDetailScreen
import com.yiqiu.shirohaquiz.ui.screens.BankListScreen
import com.yiqiu.shirohaquiz.ui.screens.BankReviewScreen
import com.yiqiu.shirohaquiz.ui.screens.DataManagementScreen
import com.yiqiu.shirohaquiz.ui.screens.DocumentRecognitionScreen
import com.yiqiu.shirohaquiz.ui.screens.WebDavBackupScreen
import com.yiqiu.shirohaquiz.ui.screens.ExamScreen
import com.yiqiu.shirohaquiz.ui.screens.FavoriteScreen
import com.yiqiu.shirohaquiz.ui.screens.StyledNavigationIcon
import com.yiqiu.shirohaquiz.ui.screens.WallpaperHost
import com.yiqiu.shirohaquiz.ui.screens.WallpaperSlot
import com.yiqiu.shirohaquiz.ui.screens.rememberNavigationIconStyle
import com.yiqiu.shirohaquiz.ui.screens.HomeScreen
import com.yiqiu.shirohaquiz.ui.screens.ImportScreen
import com.yiqiu.shirohaquiz.ui.screens.ImportSourceDraft
import com.yiqiu.shirohaquiz.ui.screens.MeScreen
import com.yiqiu.shirohaquiz.ui.screens.AppearancePreferenceScreen
import com.yiqiu.shirohaquiz.ui.screens.PracticePreferenceScreen
import com.yiqiu.shirohaquiz.ui.screens.PracticeQuickEditScreen
import com.yiqiu.shirohaquiz.ui.screens.QuestionSearchScreen
import com.yiqiu.shirohaquiz.ui.screens.PracticeScreen
import com.yiqiu.shirohaquiz.ui.screens.RecordDetailScreen
import com.yiqiu.shirohaquiz.ui.screens.RecordsScreen
import com.yiqiu.shirohaquiz.ui.screens.WrongBookPreferenceScreen
import com.yiqiu.shirohaquiz.ui.screens.WrongBookScreen
import com.yiqiu.shirohaquiz.ui.screens.ExamSessionClock
import com.yiqiu.shirohaquiz.ui.screens.PracticeSessionUi
import com.yiqiu.shirohaquiz.ui.screens.resolvePracticeQuestionCount

internal class AppShellState : ViewModel() {
    val importDraft = ImportSourceDraft()
    val practiceUi = PracticeSessionUi()
    var sharedNoteText by mutableStateOf<String?>(null)
}

private enum class MainTab(val title: String = "", val icon: ImageVector? = null) {
    Home("学习", Icons.Rounded.School),
    BankList("题库", Icons.Rounded.AutoStories),
    Records("统计", Icons.Rounded.Assessment),
    Me("我的", Icons.Rounded.Person),
    Practice, Import, Exam, QuestionSearch, BankDetail, BankReview, WrongBook, Favorites,
    RecordDetail, AppearancePreference, PracticePreference, PracticeQuickEdit, WrongBookPreference,
    AiSettings, DocumentRecognition, DataManagement, CloudBackup, About
}

private val rootTabs = MainTab.entries.filter { it.icon != null }

private fun MainTab.fallbackBackTarget(): MainTab? = when (this) {
    MainTab.Home -> null
    MainTab.QuestionSearch, MainTab.BankDetail, MainTab.Import -> MainTab.BankList
    MainTab.BankReview -> MainTab.BankDetail
    MainTab.RecordDetail -> MainTab.Records
    MainTab.PracticeQuickEdit -> MainTab.Practice
    MainTab.CloudBackup -> MainTab.DataManagement
    MainTab.AppearancePreference, MainTab.PracticePreference, MainTab.WrongBookPreference, MainTab.AiSettings,
    MainTab.DocumentRecognition, MainTab.DataManagement, MainTab.About -> MainTab.Me
    else -> MainTab.Home
}

private data class AppRouteSnapshot(
    val tab: MainTab,
    val bankId: String? = null,
    val recordId: String? = null
)

private const val ROUTE_PART_SEPARATOR = "\u001F"

private fun AppRouteSnapshot.encode(): String = listOf(
    tab.name,
    bankId.orEmpty(),
    recordId.orEmpty()
).joinToString(ROUTE_PART_SEPARATOR)

private fun decodeRouteSnapshot(value: String): AppRouteSnapshot? {
    val parts = value.split(ROUTE_PART_SEPARATOR, limit = 3)
    val tab = parts.firstOrNull()?.let { name ->
        MainTab.entries.firstOrNull { it.name == name }
    } ?: return null
    return AppRouteSnapshot(
        tab = tab,
        bankId = parts.getOrNull(1)?.takeIf { it.isNotEmpty() },
        recordId = parts.getOrNull(2)?.takeIf { it.isNotEmpty() }
    )
}

@Composable
internal fun ShirohaAppShell(
    importSourceDraft: ImportSourceDraft = remember { ImportSourceDraft() },
    sessionUi: PracticeSessionUi = remember { PracticeSessionUi() }
) {
    val context = LocalContext.current
    val navIconStyle = rememberNavigationIconStyle()
    var currentTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var detailBankId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailRecordId by rememberSaveable { mutableStateOf<String?>(null) }
    var routeBackStack by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val stateHolder = rememberSaveableStateHolder()
    var direction by remember { mutableStateOf(1) }
    var animatedTab by remember { mutableStateOf<MainTab?>(null) }

    fun currentRoute() = AppRouteSnapshot(currentTab, detailBankId, detailRecordId)

    fun show(route: AppRouteSnapshot) {
        direction = if (rootTabs.indexOf(route.tab) < rootTabs.indexOf(currentTab)) -1 else 1
        animatedTab = route.tab.takeIf { it in rootTabs && currentTab != it }
        currentTab = route.tab
        detailBankId = route.bankId
        detailRecordId = route.recordId
    }

    fun navigateTo(target: MainTab, bankId: String? = null, recordId: String? = null) {
        val route = AppRouteSnapshot(target, bankId ?: detailBankId.takeIf { target == MainTab.BankReview }, recordId)
        if (route == currentRoute()) return
        routeBackStack = routeBackStack + currentRoute().encode()
        show(route)
    }

    fun navigateRoot(target: MainTab) {
        routeBackStack = emptyList()
        show(AppRouteSnapshot(target))
    }

    fun navigateBack() {
        if (currentTab == MainTab.Practice) QuizRepository.pauseCurrentBankPractice()
        val previous = routeBackStack.lastOrNull()?.let(::decodeRouteSnapshot)
        if (previous != null) {
            routeBackStack = routeBackStack.dropLast(1)
            show(previous)
        } else {
            currentTab.fallbackBackTarget()?.let { show(AppRouteSnapshot(it)) }
        }
    }

    fun openOrReturnTo(tab: MainTab) {
        if (routeBackStack.lastOrNull()?.let(::decodeRouteSnapshot)?.tab == tab) navigateBack()
        else navigateTo(tab)
    }

    fun startBank(bankId: String, startFresh: Boolean) {
        if (!startFresh && QuizRepository.resumeBankPractice(bankId)) {
            openOrReturnTo(MainTab.Practice)
            return
        }
        if (!startFresh) return
        if (QuizRepository.setPracticeBankScope(context, bankId)) {
            val available = QuizRepository.activePracticePoolQuestions().size
            if (available > 0) {
                val rememberSettings = QuizRepository.rememberPracticeSettingsEnabled
                val count = resolvePracticeQuestionCount(
                    mode = if (rememberSettings) QuizRepository.preferredPracticeQuestionCountMode else "custom",
                    customCount = if (rememberSettings) QuizRepository.preferredPracticeCustomQuestionCount else 20,
                    availableCount = available
                )
                QuizRepository.startSequentialPracticeSession(
                    questionCount = count,
                    allowedTypes = QuestionType.entries.toSet(),
                    startMode = QuizRepository.SEQUENTIAL_START_FIRST,
                    practiceMode = if (QuizRepository.practiceReciteModeEnabled) QuizRepository.PRACTICE_MODE_INSTANT
                    else QuizRepository.preferredPracticeMode
                )
            }
        }
        openOrReturnTo(MainTab.Practice)
    }

    BackHandler(enabled = routeBackStack.isNotEmpty() || currentTab.fallbackBackTarget() != null) {
        navigateBack()
    }
    ExamSessionClock()
    // A single crop lives outside route state, list scroll, system insets and the bottom bar.
    // An active practice session never inherits the general image, even with its own slot off.
    val wallpaperSlot = if (currentTab == MainTab.Practice && QuizRepository.practiceQuestions.isNotEmpty()) {
        WallpaperSlot.PRACTICE
    } else WallpaperSlot.HOME
    val flowMotion = rememberFlowMotion()
    val root = currentTab in rootTabs
    val style = lensStyle()
    val optics = rememberOptics(root && style.depth > 0)
    CompositionLocalProvider(LocalFlowMotion provides flowMotion, LocalLens provides style, LocalOptics provides optics) {
        Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground, bottomBar = {
            if (root) {
                Column {
                    val documentTask = DocumentRecognitionManager.task
                    if (documentTask != null && DocumentRecognitionManager.shouldShowGlobalTaskCapsule) {
                        DocumentTaskCapsule(documentTask, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            navigateTo(MainTab.DocumentRecognition)
                        }
                    }
                    WebDavTaskCapsule(visible = true, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        onOpen = { navigateTo(MainTab.CloudBackup) })
                    GlassDock(rootTabs.map { it.title }, rootTabs.indexOf(currentTab),
                        { i -> if (currentTab != rootTabs[i]) navigateRoot(rootTabs[i]) }) { i ->
                        val tab = rootTabs[i]
                        StyledNavigationIcon(navIconStyle, tab.name, requireNotNull(tab.icon))
                    }
                }
            }
        }) { innerPadding ->
            val underDock = root && style.depth > 0
            val inset = if (underDock) innerPadding.calculateBottomPadding() else 0.dp
            val layout = androidx.compose.ui.platform.LocalLayoutDirection.current
            val margins = if (underDock) PaddingValues(
                start = innerPadding.calculateStartPadding(layout),
                top = innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(layout)
            ) else innerPadding
            Box(Modifier.fillMaxSize().then(optics?.record() ?: Modifier)) {
              WallpaperHost(wallpaperSlot) {
               CompositionLocalProvider(LocalDockInset provides inset) {
                Row(Modifier.fillMaxSize().padding(margins).consumeWindowInsets(innerPadding).imePadding()) {
                Box(Modifier.weight(1f).fillMaxSize().then(rootEntryMotion(currentTab.name, animatedTab == currentTab, direction))) {
                    val route = currentRoute()
                    val stateKey = if (route.tab == MainTab.Practice || route.tab == MainTab.PracticeQuickEdit) {
                        route.encode() + ":" + QuizRepository.practiceOptionShuffleSeed
                    } else route.encode()
                    stateHolder.SaveableStateProvider(stateKey) {
                        when (currentTab) {
                            MainTab.Home -> HomeScreen(
                                onGoImport = { openOrReturnTo(MainTab.Import) },
                                onGoPractice = { openOrReturnTo(MainTab.Practice) },
                                onStartBank = { bankId ->
                                    if (QuizRepository.practiceResumeInfo(bankId) != null) {
                                        navigateTo(MainTab.BankDetail, bankId = bankId)
                                    } else {
                                        startBank(bankId, startFresh = true)
                                    }
                                },
                                onResumeBank = { bankId ->
                                    if (QuizRepository.resumeBankPractice(bankId)) openOrReturnTo(MainTab.Practice)
                                    else navigateTo(MainTab.BankDetail, bankId = bankId)
                                },
                                onGoExam = { navigateTo(MainTab.Exam) },
                                onOpenBankList = { navigateTo(MainTab.BankList) },
                                onOpenBankDetail = { bankId ->
                                    navigateTo(MainTab.BankDetail, bankId = bankId)
                                },
                                onOpenWrongBook = { navigateTo(MainTab.WrongBook) },
                                onOpenFavorites = { navigateTo(MainTab.Favorites) },
                                onOpenRecords = { navigateTo(MainTab.Records) }
                            )

                            MainTab.Practice -> PracticeScreen(
                                onGoExam = { openOrReturnTo(MainTab.Exam) },
                                onOpenRecords = { navigateTo(MainTab.Records) },
                                onOpenQuickEdit = { navigateTo(MainTab.PracticeQuickEdit) },
                                onBack = ::navigateBack,
                                sessionUi = sessionUi
                            )
                            MainTab.PracticeQuickEdit -> PracticeQuickEditScreen(
                                onBack = { navigateBack() },
                                sessionUi = sessionUi
                            )
                            MainTab.Import -> ImportScreen(
                                sourceDraft = importSourceDraft,
                                onImportSaved = {
                                    importSourceDraft.reset()
                                    navigateBack()
                                },
                                onOpenPreference = { navigateTo(MainTab.AiSettings) },
                                onOpenDocumentRecognition = { navigateTo(MainTab.DocumentRecognition) },
                                ocrImportDraft = DocumentRecognitionManager.pendingImportDraft,
                                onOcrImportDraftConsumed = DocumentRecognitionManager::consumePendingImportDraft
                            )
                            MainTab.Me -> MeScreen(
                                onOpenRecords = { navigateTo(MainTab.Records) },
                                onOpenAppearancePreference = { navigateTo(MainTab.AppearancePreference) },
                                onOpenPracticePreference = { navigateTo(MainTab.PracticePreference) },
                                onOpenWrongBookPreference = { navigateTo(MainTab.WrongBookPreference) },
                                onOpenAiSettings = { navigateTo(MainTab.AiSettings) },
                                onOpenDataManagement = { navigateTo(MainTab.DataManagement) },
                                onOpenAbout = { navigateTo(MainTab.About) }
                            )
                            MainTab.Exam -> ExamScreen(
                                onBackHome = ::navigateBack,
                                onBack = ::navigateBack,
                                manageClock = false,
                                onGoPractice = { openOrReturnTo(MainTab.Practice) },
                                onOpenRecord = { recordId ->
                                    navigateTo(MainTab.RecordDetail, recordId = recordId)
                                }
                            )
                            MainTab.BankList -> BankListScreen(
                                onOpenQuestionSearch = { navigateTo(MainTab.QuestionSearch) },
                                onImport = { openOrReturnTo(MainTab.Import) },
                                onOpenBankDetail = { bankId ->
                                    navigateTo(MainTab.BankDetail, bankId = bankId)
                                }
                            )
                            MainTab.QuestionSearch -> QuestionSearchScreen(
                                onBack = { navigateBack() },
                                onOpenBankDetail = { bankId ->
                                    navigateTo(MainTab.BankDetail, bankId = bankId)
                                }
                            )
                            MainTab.BankDetail -> BankDetailScreen(
                                bankId = detailBankId,
                                onBack = { navigateBack() },
                                onGoPractice = { detailBankId?.let { startBank(it, startFresh = true) } },
                                onResumePractice = { detailBankId?.let { startBank(it, startFresh = false) } },
                                onOpenPracticeSession = { openOrReturnTo(MainTab.Practice) },
                                onGoExam = {
                                    if (QuizRepository.examQuestions.isEmpty() || QuizRepository.examFinished) {
                                        detailBankId?.let { QuizRepository.setPracticeBankScope(context, it) }
                                    }
                                    openOrReturnTo(MainTab.Exam)
                                },
                                onOpenReview = { navigateTo(MainTab.BankReview) }
                            )
                            MainTab.BankReview -> BankReviewScreen(
                                bankId = detailBankId,
                                onBack = { navigateBack() }
                            )
                            MainTab.WrongBook -> WrongBookScreen(
                                onBack = { navigateBack() },
                                onGoPractice = { openOrReturnTo(MainTab.Practice) }
                            )
                            MainTab.Favorites -> FavoriteScreen(
                                onBack = { navigateBack() },
                                onGoPractice = { openOrReturnTo(MainTab.Practice) }
                            )
                            MainTab.Records -> RecordsScreen(
                                onBack = { navigateBack() },
                                onOpenRecord = { recordId ->
                                    navigateTo(MainTab.RecordDetail, recordId = recordId)
                                }
                            )
                            MainTab.RecordDetail -> RecordDetailScreen(
                                recordId = detailRecordId,
                                onBack = { navigateBack() }
                            )
                            MainTab.AppearancePreference -> AppearancePreferenceScreen(
                                onBack = { navigateBack() }
                            )
                            MainTab.PracticePreference -> PracticePreferenceScreen(
                                onBack = { navigateBack() }
                            )
                            MainTab.WrongBookPreference -> WrongBookPreferenceScreen(
                                onBack = { navigateBack() }
                            )
                            MainTab.AiSettings -> AiSettingsScreen(
                                onBack = { navigateBack() }
                            )
                            MainTab.DocumentRecognition -> DocumentRecognitionScreen(
                                onBack = { navigateBack() },
                                onUseResultForImport = { openOrReturnTo(MainTab.Import) }
                            )
                            MainTab.DataManagement -> DataManagementScreen(
                                onBack = { navigateBack() },
                                onOpenCloudBackup = { navigateTo(MainTab.CloudBackup) }
                            )
                            MainTab.CloudBackup -> WebDavBackupScreen(onBack = { navigateBack() })
                            MainTab.About -> AboutScreen(
                                onBack = { navigateBack() }
                            )
                        }
                    }
                }
                }
               }
              }
            }
        }
    }
}
