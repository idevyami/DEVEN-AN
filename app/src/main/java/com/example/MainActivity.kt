package com.example

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cloud.configureAppCheck
import com.example.models.AppConnectionProtocol
import com.example.models.AppScreen
import com.example.models.RoundtableRunState
import com.example.models.SteroidsExecutionControlState
import com.example.models.SteroidsNativeGestureType
import com.example.nativeops.DevenCommandWidgetProvider
import com.example.nativeops.SkillNotificationAndDigestManager
import com.example.skills.SkillAppEventType
import com.example.data.DevenPersistenceManager
import com.example.ui.components.BottomDockTabItem
import com.example.ui.components.CloudSyncAndAuthHubCard
import com.example.ui.components.DevenAdaptiveNavigationRail
import com.example.ui.components.DevenMinimalBottomDockFooter
import com.example.ui.components.DevenNavigationDrawerSheet
import com.example.ui.components.DevenOnboardingGuideDialog
import com.example.ui.components.DevenSpotlightCommandDialog
import com.example.ui.components.DevenUnifiedSettingsDialog
import com.example.ui.components.DrawerSectionGroup
import com.example.ui.components.DrawerWorkspaceItem
import com.example.ui.components.GeminiLiveReasoningCard
import com.example.ui.components.LiveTelemetryAnalyticsChartsCard
import com.example.ui.components.MobileAppControlDockDialog
import com.example.ui.components.SubsystemLauncherItem
import com.example.ui.components.SystemHubDialog
import com.example.ui.components.UnifiedSyncAndStatusCenterModal
import com.example.ui.components.VoiceCopilotSheetDialog
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemStatCard
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.heightIn
import com.example.artemis.ArtemisNotificationBridge
import com.example.artemis.ArtemisSessionPhase
import com.example.ui.screens.ArchiveKnowledgeVaultScreen
import com.example.ui.screens.ArtemisAgentScreen
import com.example.ui.screens.ForgeAndConduitScreen
import com.example.ui.screens.HelpGuideCenterScreen
import com.example.ui.screens.LivingWorldAndWorkflowsScreen
import com.example.ui.screens.MobileAiOnSteroidsScreen
import com.example.ui.screens.MultiAppCouncilAndAutomationScreen
import com.example.ui.screens.NexusConsoleScreen
import com.example.ui.screens.OrchestrationProcessScreen
import com.example.ui.screens.ProjectsWorkspaceScreen
import com.example.ui.screens.RecordSkillStudioScreen
import com.example.ui.screens.RoundtableDeliberationDashboardScreen
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.DevoidNexusTheme
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingWidgetAction = mutableStateOf<String?>(null)
    private var activeViewModel: MainViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check BEFORE setContent / ViewModels / any Gemini call
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        captureIncomingQuickAction(intent)
        val incomingSharedText = sanitizeIncomingSharedText(intent)

        setContent {
            val mainViewModel: MainViewModel = viewModel()
            activeViewModel = mainViewModel
            val themeConfigFlow = remember(mainViewModel) {
                mainViewModel.uiState
                    .map { it.isPersian to it.isDarkTheme }
                    .distinctUntilChanged()
            }
            val initialThemeConfig = remember(mainViewModel) {
                val cur = mainViewModel.uiState.value
                cur.isPersian to cur.isDarkTheme
            }
            val themeConfig by themeConfigFlow.collectAsStateWithLifecycle(
                initialValue = initialThemeConfig
            )
            val (isPersian, isDarkTheme) = themeConfig
            val quickAction by pendingWidgetAction

            LaunchedEffect(incomingSharedText) {
                if (incomingSharedText.isNotBlank()) {
                    mainViewModel.ingestBiDirectionalReturnPayload(
                        sourceChannel = "ANDROID_SHARE_INTENT",
                        rawText = incomingSharedText
                    )
                    mainViewModel.dispatchSkillAppEvent(
                        context = this@MainActivity,
                        eventType = SkillAppEventType.ON_SHARE_INTENT_RECEIVED,
                        payload = incomingSharedText.take(240)
                    )
                }
            }

            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme
            }

            DevoidNexusTheme(
                isPersian = isPersian,
                isDarkTheme = isDarkTheme
            ) {
                DevenCommandCenterApp(
                    viewModel = mainViewModel,
                    pendingQuickAction = quickAction,
                    onConsumeQuickAction = { pendingWidgetAction.value = null }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            activeViewModel?.onAppBackgrounded()
        }
        com.example.core.UnifiedAgentRuntime.flushSnapshot()
        DevenPersistenceManager.flushPendingWritesNow()
    }

    override fun onDestroy() {
        activeViewModel = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureIncomingQuickAction(intent)
    }

    private fun captureIncomingQuickAction(intent: Intent?) {
        val act = intent?.action ?: return
        if (act == DevenCommandWidgetProvider.ACTION_QUICK_OMNI_SYNC ||
            act == DevenCommandWidgetProvider.ACTION_VOICE_COPILOT ||
            act == DevenCommandWidgetProvider.ACTION_EMERGENCY_KILL ||
            act == DevenCommandWidgetProvider.ACTION_RECORD_SKILL ||
            act == DevenCommandWidgetProvider.ACTION_RUN_PINNED_SKILL ||
            act == DevenCommandWidgetProvider.ACTION_QUICK_CAPTURE_NOTE ||
            act == DevenCommandWidgetProvider.ACTION_QUICK_CAPTURE_TASK ||
            act == SkillNotificationAndDigestManager.ACTION_OPEN_SKILL_STUDIO ||
            act == ArtemisNotificationBridge.ACTION_OPEN_ARTEMIS
        ) {
            pendingWidgetAction.value = act
        }
    }

    internal companion object {
        const val MAX_SHARED_INTENT_CHARS = 16_000
        private const val ACTIVITY_TAG = "DevenMainActivity"

        fun sanitizeIncomingSharedText(intent: Intent?): String {
            if (intent?.action != Intent.ACTION_SEND) return ""
            val mimeType = intent.type.orEmpty()
            if (!mimeType.startsWith("text/plain", ignoreCase = true)) return ""
            val raw = runCatching { intent.getStringExtra(Intent.EXTRA_TEXT) }
                .onFailure { Log.w(ACTIVITY_TAG, "Failed reading incoming EXTRA_TEXT", it) }
                .getOrNull()
                .orEmpty()
            if (raw.length > MAX_SHARED_INTENT_CHARS) {
                Log.w(
                    ACTIVITY_TAG,
                    "Truncated oversized ACTION_SEND text payload (${raw.length} chars > $MAX_SHARED_INTENT_CHARS)"
                )
                return raw.take(MAX_SHARED_INTENT_CHARS)
            }
            return raw
        }
    }
}

@Composable
fun DevenCommandCenterApp(
    viewModel: MainViewModel,
    pendingQuickAction: String? = null,
    onConsumeQuickAction: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val geminiState by viewModel.geminiState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val voiceCopilotState by viewModel.voiceCopilotState.collectAsStateWithLifecycle()
    val telemetryHistory by viewModel.telemetryHistory.collectAsStateWithLifecycle()
    val isSkillRecordingActive by viewModel.isSkillRecordingActive.collectAsStateWithLifecycle()
    val recordedSkills by viewModel.recordedSkills.collectAsStateWithLifecycle()
    val healthSummary by viewModel.unifiedHealthSummary.collectAsStateWithLifecycle()
    val zipBackupReport by viewModel.zipBackupReport.collectAsStateWithLifecycle()
    val nightlyState by viewModel.nightlyMaintenanceState.collectAsStateWithLifecycle()
    val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
    val roundtableState by viewModel.roundtableState.collectAsStateWithLifecycle()
    val artemisState by viewModel.artemisState.collectAsStateWithLifecycle()
    val quickCaptureMode by viewModel.quickCaptureMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareWorkspaceSummary: () -> Unit = {
        val markdown = viewModel.buildShareableWorkspaceMarkdown()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, if (state.isPersian) "گزارش فضای کار DEVEN" else "DEVEN Workspace Summary")
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(
                    sendIntent,
                    if (state.isPersian) "اشتراک‌گذاری گزارش فضای کار" else "Share Workspace Summary"
                )
            )
        }
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    var isHubOpen by remember { mutableStateOf(false) }
    var isSpotlightOpen by remember { mutableStateOf(false) }
    var isTelemetrySheetOpen by remember { mutableStateOf(false) }
    var isAppControlDockOpen by remember { mutableStateOf(false) }
    var isVoiceCopilotOpen by remember { mutableStateOf(false) }
    var isUnifiedSettingsOpen by remember { mutableStateOf(false) }
    var dismissedBanner by remember { mutableStateOf<String?>(null) }
    val isPro = L.isAdvancedProMode

    LaunchedEffect(Unit) {
        viewModel.loadNightlyWorkManagerState(context)
        viewModel.loadSkillBackgroundSchedules(context, dispatchLaunchEvent = true)
    }

    LaunchedEffect(pendingQuickAction) {
        when (pendingQuickAction) {
            DevenCommandWidgetProvider.ACTION_QUICK_OMNI_SYNC -> {
                viewModel.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_VOICE_COPILOT -> {
                isVoiceCopilotOpen = true
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_EMERGENCY_KILL -> {
                viewModel.triggerSteroidsEmergencyKillSwitch()
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_RECORD_SKILL -> {
                viewModel.toggleSkillRecordingMode(forceActive = true, openStudio = true)
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_RUN_PINNED_SKILL -> {
                val pinned = recordedSkills.firstOrNull { it.pinnedToWidget } ?: recordedSkills.firstOrNull()
                if (pinned != null) {
                    viewModel.executeRecordedSkill(
                        skillId = pinned.id,
                        paramValues = pinned.parameters.associate { it.key to it.defaultValue },
                        context = context
                    )
                }
                viewModel.selectScreen(AppScreen.SKILL_RECORDER)
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_QUICK_CAPTURE_NOTE -> {
                viewModel.openQuickCapture(com.example.models.QuickCaptureMode.NOTE)
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_QUICK_CAPTURE_TASK -> {
                viewModel.openQuickCapture(com.example.models.QuickCaptureMode.TASK)
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_QUICK_CAPTURE_NOTE -> {
                viewModel.openQuickCapture(com.example.models.QuickCaptureMode.NOTE)
                onConsumeQuickAction()
            }
            DevenCommandWidgetProvider.ACTION_QUICK_CAPTURE_TASK -> {
                viewModel.openQuickCapture(com.example.models.QuickCaptureMode.TASK)
                onConsumeQuickAction()
            }
            SkillNotificationAndDigestManager.ACTION_OPEN_SKILL_STUDIO -> {
                viewModel.selectScreen(AppScreen.SKILL_RECORDER)
                onConsumeQuickAction()
            }
            ArtemisNotificationBridge.ACTION_OPEN_ARTEMIS -> {
                viewModel.selectScreen(AppScreen.ARTEMIS_AGENT)
                onConsumeQuickAction()
            }
        }
    }

    if (isUnifiedSettingsOpen) {
        BackHandler { isUnifiedSettingsOpen = false }
    } else if (isVoiceCopilotOpen) {
        BackHandler { isVoiceCopilotOpen = false }
    } else if (isSpotlightOpen) {
        BackHandler { isSpotlightOpen = false }
    } else if (isAppControlDockOpen) {
        BackHandler { isAppControlDockOpen = false }
    } else if (isTelemetrySheetOpen) {
        BackHandler { isTelemetrySheetOpen = false }
    } else if (isHubOpen) {
        BackHandler { isHubOpen = false }
    } else if (drawerState.isOpen) {
        BackHandler {
            coroutineScope.launch { drawerState.close() }
        }
    } else if (state.currentScreen != AppScreen.NEXUS_CONSOLE) {
        BackHandler {
            viewModel.selectScreen(AppScreen.NEXUS_CONSOLE)
        }
    }

    val dockTabs = remember(
        state.isPersian,
        isSkillRecordingActive,
        state.steroidsFloatingRemoteVisible
    ) {
        listOf(
            BottomDockTabItem(
                screen = AppScreen.NEXUS_CONSOLE,
                label = L.nexusConsole,
                selectedIcon = Icons.Default.Home,
                unselectedIcon = Icons.Outlined.Home
            ),
            BottomDockTabItem(
                screen = AppScreen.OBSIDIAN_NOTEBOOK_VAULT,
                label = L.archiveVaultNav,
                selectedIcon = Icons.AutoMirrored.Filled.LibraryBooks,
                unselectedIcon = Icons.AutoMirrored.Outlined.LibraryBooks
            ),
            BottomDockTabItem(
                screen = AppScreen.PROJECTS,
                label = L.projects,
                selectedIcon = Icons.Default.Layers,
                unselectedIcon = Icons.Default.Layers
            ),
            BottomDockTabItem(
                screen = AppScreen.PROMPT_MCP_STUDIO,
                label = if (state.isPersian) "ابزارها" else "Studio",
                selectedIcon = Icons.Default.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                hasLiveDot = isSkillRecordingActive || state.steroidsFloatingRemoteVisible,
                liveDotColor = if (isSkillRecordingActive) VoidemDanger else VoidemSuccess
            )
        )
    }

    val allSubsystems = remember(state.isDarkTheme) {
        listOf(
            SubsystemLauncherItem(
                AppScreen.NEXUS_CONSOLE,
                "خانه و دستیار گفتگو",
                "Home & AI Assistant",
                "گفتگو، اقدامات یک‌لمسی و فرمان‌های سریع",
                "Assistant, 1-tap actions & quick commands",
                Icons.Default.Terminal,
                VoidemPrimaryAccent
            ),
            SubsystemLauncherItem(
                AppScreen.ARTEMIS_AGENT,
                "ایجنت آرتمیس (کنترل گوشی)",
                "Artemis OS Agent",
                "کنترل خودمختار کل گوشی و اپ‌های هوش مصنوعی با درک زنده صفحه",
                "Autonomous phone & AI-app control via hybrid Vision + UI Tree",
                Icons.Default.SmartToy,
                VoidemNeonCyan
            ),
            SubsystemLauncherItem(
                AppScreen.SKILL_RECORDER,
                "استودیو مهارت‌ها",
                "Skill Studio",
                "ضبط، ویرایش و اجرای خودکار مهارت‌ها",
                "Record, edit & automate reusable skills",
                Icons.Default.FiberManualRecord,
                VoidemDanger
            ),
            SubsystemLauncherItem(
                AppScreen.MOBILE_AI_ON_STEROIDS,
                "استروئید هوشمند",
                "Steroids AI",
                "اتصال خودکار اپلیکیشن‌های هوش مصنوعی گوشی",
                "Connect & automate mobile AI apps",
                Icons.Default.Bolt,
                VoidemPrimaryAccent
            ),
            SubsystemLauncherItem(
                AppScreen.AI_COUNCIL,
                "شورای هوش مصنوعی",
                "AI Council",
                "هم‌اندیشی همزمان ۹ مدل و جمع‌بندی واحد",
                "Multi-model debate & unified consensus",
                Icons.Default.Group,
                VoidemSuccess
            ),
            SubsystemLauncherItem(
                AppScreen.ROUNDTABLE_DASHBOARD,
                "میزگرد ۴ مرحله‌ای AI",
                "AI Roundtable",
                "نمایش زنده ۴ مرحله هم‌اندیشی و اجماع عامل‌ها",
                "Live 4-phase agent roundtable & progress tracker",
                Icons.Default.Groups,
                VoidemPrimaryAccent
            ),
            SubsystemLauncherItem(
                AppScreen.OBSIDIAN_NOTEBOOK_VAULT,
                "خزانه دانش و یادداشت",
                "Knowledge Vault",
                "یادداشت‌های متصل، گراف دانش و خلاصه‌ساز",
                "Connected notes, graph & study bundles",
                Icons.AutoMirrored.Filled.LibraryBooks,
                VoidemNeonCyan
            ),
            SubsystemLauncherItem(
                AppScreen.PROJECTS,
                "پروژه‌ها و وظایف",
                "Projects & Tasks",
                "مدیریت کارها، زمان‌بندی و تحلیل ریسک",
                "Tasks, critical path & risk forecast",
                Icons.Default.Layers,
                VoidemWarning
            ),
            SubsystemLauncherItem(
                AppScreen.PROMPT_MCP_STUDIO,
                "استودیو پرامپت",
                "Prompt Studio",
                "ساخت، بهینه‌سازی و فشرده‌سازی پرامپت‌ها",
                "Craft, optimize & compress prompts",
                Icons.Default.AutoAwesome,
                VoidemSecondaryAccent
            ),
            SubsystemLauncherItem(
                AppScreen.ORCHESTRATION,
                "پردازش موازی زنده",
                "Live Orchestration",
                "اجرای همزمان ۶ دستیار تخصصی روی یک هدف",
                "Run 6 specialist agents in parallel",
                Icons.Default.Hub,
                VoidemPrimaryAccent
            ),
            SubsystemLauncherItem(
                AppScreen.WORKFLOWS,
                "گردش‌کار خودکار",
                "Workflows",
                "طراحی مراحل خودکار و درگاه تایید",
                "Automated flows & approval checkpoints",
                Icons.Default.Folder,
                VoidemWarning
            ),
            SubsystemLauncherItem(
                AppScreen.CHANNELS,
                "کانال‌های هم‌اندیشی",
                "Team Channels",
                "اتاق‌های موضوعی گفتگو با دسترسی محدود",
                "Topic channels with scoped access",
                Icons.Default.SmartToy,
                VoidemSuccess
            ),
            SubsystemLauncherItem(
                AppScreen.MEMORY,
                "حافظه معنایی",
                "Semantic Memory",
                "ذخیره تصمیم‌های مهم و قوانین پروژه",
                "Key facts & locked project decisions",
                Icons.Default.Memory,
                VoidemNeonCyan
            ),
            SubsystemLauncherItem(
                AppScreen.SUBSYSTEMS,
                "امنیت و سلامت سیستم",
                "Security & Health",
                "بررسی امنیت، پایداری و خودترمیمی هسته",
                "Security checks, stress test & health",
                Icons.Default.Security,
                VoidemSecondaryAccent
            ),
            SubsystemLauncherItem(
                AppScreen.HELP_GUIDE_CENTER,
                "مرکز راهنما و آموزش",
                "Help & Documentation",
                "راهنمای کامل همه بخش‌ها، مسیرهای سریع و سوالات",
                "Complete section guides, workflows & FAQs",
                Icons.AutoMirrored.Filled.MenuBook,
                VoidemPrimaryAccent
            )
        )
    }

    val activeProject = remember(state.projects, state.activeProjectId) {
        state.projects.firstOrNull { it.id == state.activeProjectId } ?: state.projects.firstOrNull()
    }
    val openTasksCount = remember(activeProject) {
        activeProject?.tasks?.count { !it.isCompleted } ?: 0
    }
    val drawerItems = remember(
        allSubsystems,
        healthSummary.recordedSkillsCount,
        healthSummary.obsidianNotesCount,
        openTasksCount,
        isSkillRecordingActive,
        state.steroidsFloatingRemoteVisible,
        roundtableState.runState,
        roundtableState.currentPhaseIndex,
        artemisState.phase,
        artemisState.currentStep,
        state.isPersian
    ) {
        allSubsystems.map { sub ->
            val group = when (sub.screen) {
                AppScreen.NEXUS_CONSOLE,
                AppScreen.ARTEMIS_AGENT,
                AppScreen.SKILL_RECORDER,
                AppScreen.MOBILE_AI_ON_STEROIDS,
                AppScreen.AI_COUNCIL,
                AppScreen.ROUNDTABLE_DASHBOARD,
                AppScreen.OBSIDIAN_NOTEBOOK_VAULT -> DrawerSectionGroup.CORE

                AppScreen.PROJECTS,
                AppScreen.PROMPT_MCP_STUDIO,
                AppScreen.ORCHESTRATION,
                AppScreen.WORKFLOWS -> DrawerSectionGroup.TOOLS

                AppScreen.CHANNELS,
                AppScreen.MEMORY,
                AppScreen.SUBSYSTEMS,
                AppScreen.HELP_GUIDE_CENTER -> DrawerSectionGroup.OPERATIONS
            }
            val badge = when (sub.screen) {
                AppScreen.ARTEMIS_AGENT -> when {
                    artemisState.phase == ArtemisSessionPhase.AWAITING_APPROVAL -> if (state.isPersian) "تأیید" else "ASK"
                    artemisState.phase.isActive -> "S${artemisState.currentStep}"
                    else -> "OS"
                }
                AppScreen.SKILL_RECORDER -> if (healthSummary.recordedSkillsCount > 0) "${healthSummary.recordedSkillsCount}" else null
                AppScreen.OBSIDIAN_NOTEBOOK_VAULT -> if (healthSummary.obsidianNotesCount > 0) "${healthSummary.obsidianNotesCount}" else null
                AppScreen.PROJECTS -> if (openTasksCount > 0) "$openTasksCount" else null
                AppScreen.ROUNDTABLE_DASHBOARD -> when (roundtableState.runState) {
                    RoundtableRunState.RUNNING, RoundtableRunState.PAUSED -> "P${roundtableState.currentPhaseIndex + 1}/4"
                    RoundtableRunState.COMPLETED -> "4/4"
                    else -> "4P"
                }
                AppScreen.HELP_GUIDE_CENTER -> if (state.isPersian) "راهنما" else "Docs"
                else -> null
            }
            val liveDot = when (sub.screen) {
                AppScreen.ARTEMIS_AGENT -> artemisState.phase.isActive
                AppScreen.SKILL_RECORDER -> isSkillRecordingActive
                AppScreen.MOBILE_AI_ON_STEROIDS -> state.steroidsFloatingRemoteVisible
                AppScreen.ROUNDTABLE_DASHBOARD -> roundtableState.runState == RoundtableRunState.RUNNING
                else -> false
            }
            val liveColor = when (sub.screen) {
                AppScreen.ARTEMIS_AGENT -> if (artemisState.phase == ArtemisSessionPhase.AWAITING_APPROVAL) VoidemWarning else VoidemNeonCyan
                AppScreen.MOBILE_AI_ON_STEROIDS -> VoidemSuccess
                AppScreen.ROUNDTABLE_DASHBOARD -> VoidemPrimaryAccent
                else -> VoidemDanger
            }
            val resolvedIcon = if (sub.screen == AppScreen.NEXUS_CONSOLE) Icons.Default.Home else sub.icon
            DrawerWorkspaceItem(
                screen = sub.screen,
                group = group,
                titleFa = sub.titleFa,
                titleEn = sub.titleEn,
                subtitleFa = sub.subtitleFa,
                subtitleEn = sub.subtitleEn,
                icon = resolvedIcon,
                accent = sub.accent,
                badgeText = badge,
                hasLiveDot = liveDot,
                liveDotColor = liveColor
            )
        }
    }

    val topBarPersistenceHealth = remember(
        state.lastStatusBanner,
        state.obsidianNotes.size,
        state.notebookBundles.size,
        isUnifiedSettingsOpen
    ) {
        viewModel.getPersistenceHealthSnapshot()
    }
    val hasPersistenceError = topBarPersistenceHealth.failedKeys.isNotEmpty() ||
        !topBarPersistenceHealth.lastSnapshotError.isNullOrBlank() ||
        !topBarPersistenceHealth.vaultWriteWarning.isNullOrBlank() ||
        !topBarPersistenceHealth.notebookLmWriteWarning.isNullOrBlank()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DevenNavigationDrawerSheet(
                currentScreen = state.currentScreen,
                items = drawerItems,
                isPersian = state.isPersian,
                isDarkTheme = state.isDarkTheme,
                isProMode = isPro,
                activeProjectName = activeProject?.name.orEmpty(),
                coherencePercent = state.masterCoherenceReport.overallCoherencePercent,
                totalTrackedEntities = state.workspaceIntegrityManifest.totalTrackedEntities,
                isCloudSignedIn = healthSummary.isCloudSignedIn,
                onSelectScreen = { screen -> viewModel.selectScreen(screen) },
                onToggleTheme = { viewModel.toggleThemeMode() },
                onToggleLanguage = { viewModel.toggleLanguage() },
                onToggleProMode = { viewModel.toggleAdvancedProMode() },
                onOpenVoiceCopilot = { isVoiceCopilotOpen = true },
                onHarmonizeSystem = { viewModel.runMasterSystemHarmonizeAndVacuum() },
                onOpenStatusCenter = { isTelemetrySheetOpen = true },
                onCloseDrawer = { coroutineScope.launch { drawerState.close() } },
                onOpenOnboardingGuide = { viewModel.selectScreen(AppScreen.HELP_GUIDE_CENTER) },
                onShareWorkspaceSummary = shareWorkspaceSummary,
                onOpenUnifiedSettings = { isUnifiedSettingsOpen = true },
                hasPersistenceWarning = topBarPersistenceHealth.hasAnyIssue,
                isPersistenceError = hasPersistenceError
            )
        }
    ) {
        val topBarHaptic = LocalHapticFeedback.current
        val isDrawerOnlyScreenActive = remember(state.currentScreen) {
            state.currentScreen !in setOf(
                AppScreen.NEXUS_CONSOLE,
                AppScreen.SKILL_RECORDER,
                AppScreen.MOBILE_AI_ON_STEROIDS,
                AppScreen.AI_COUNCIL,
                AppScreen.OBSIDIAN_NOTEBOOK_VAULT
            )
        }
        val currentScreenTitle = remember(state.currentScreen, state.isPersian) {
            when (state.currentScreen) {
                AppScreen.NEXUS_CONSOLE -> if (state.isPersian) "خانه" else "Home"
                AppScreen.ARTEMIS_AGENT -> if (state.isPersian) "ایجنت آرتمیس" else "Artemis Agent"
                AppScreen.SKILL_RECORDER -> if (state.isPersian) "مهارت‌ها" else "Skills"
                AppScreen.MOBILE_AI_ON_STEROIDS -> if (state.isPersian) "استروئید AI" else "Steroids AI"
                AppScreen.AI_COUNCIL -> if (state.isPersian) "شورای هوش" else "AI Council"
                AppScreen.ROUNDTABLE_DASHBOARD -> if (state.isPersian) "میزگرد ۴ مرحله‌ای" else "AI Roundtable"
                AppScreen.CHANNELS -> if (state.isPersian) "کانال‌ها" else "Channels"
                AppScreen.OBSIDIAN_NOTEBOOK_VAULT -> if (state.isPersian) "خزانه دانش" else "Vault"
                AppScreen.PROJECTS -> if (state.isPersian) "پروژه‌ها" else "Projects"
                AppScreen.PROMPT_MCP_STUDIO -> if (state.isPersian) "پرامپت و MCP" else "Prompt Studio"
                AppScreen.ORCHESTRATION -> if (state.isPersian) "پردازش موازی" else "Orchestration"
                AppScreen.WORKFLOWS -> if (state.isPersian) "گردش‌کار" else "Workflows"
                AppScreen.MEMORY -> if (state.isPersian) "حافظه معنایی" else "Memory"
                AppScreen.SUBSYSTEMS -> if (state.isPersian) "امنیت و هسته" else "Security & Ops"
                AppScreen.HELP_GUIDE_CENTER -> if (state.isPersian) "مرکز راهنما" else "Help Center"
            }
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = VoidemBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    color = VoidemBackground,
                    shadowElevation = 0.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Ultra-Clean iOS / ChatGPT Single-Row Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = {
                                        topBarHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        coroutineScope.launch {
                                            if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("open_nav_drawer_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isDrawerOnlyScreenActive) VoidemPrimaryAccent.copy(alpha = 0.14f)
                                                else VoidemSurface
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Menu,
                                            contentDescription = if (state.isPersian) "منوی بخش‌ها" else "Open Navigation Drawer",
                                            tint = if (isDrawerOnlyScreenActive) VoidemPrimaryAccent else VoidemPrimaryText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (topBarPersistenceHealth.hasAnyIssue) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(if (hasPersistenceError) VoidemDanger else VoidemWarning)
                                                    .testTag("nav_drawer_persistence_dot")
                                            )
                                        } else if (isDrawerOnlyScreenActive) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(VoidemPrimaryAccent)
                                            )
                                        }
                                    }
                                }

                                // Borderless Clean Title + Subtle Tappable Status Dot (opens Unified Status Center)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { isTelemetrySheetOpen = true }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                        .testTag("unified_live_telemetry_pill"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = currentScreenTitle,
                                        color = VoidemPrimaryText,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = VoidemSurface
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (healthSummary.isCloudSignedIn) VoidemSuccess else VoidemPrimaryAccent
                                                    )
                                            )
                                            Text(
                                                text = if (state.isPersian) {
                                                    "${healthSummary.coherencePercent}٪"
                                                } else {
                                                    "${healthSummary.coherencePercent}%"
                                                },
                                                color = VoidemSecondaryText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = AppFontFamily,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            // Clean 2-Icon Minimal Action Cluster (+ Live Recording Indicator only when recording)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (isSkillRecordingActive) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (state.currentScreen == AppScreen.SKILL_RECORDER) {
                                                    viewModel.toggleSkillRecordingMode()
                                                } else {
                                                    viewModel.selectScreen(AppScreen.SKILL_RECORDER)
                                                }
                                            }
                                            .testTag("quick_record_skill_top_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = VoidemDanger
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FiberManualRecord,
                                                contentDescription = if (state.isPersian) "در حال ضبط" else "Recording Live",
                                                tint = VoidemOnAccent,
                                                modifier = Modifier.size(10.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (state.isPersian) "در حال ضبط" else "LIVE",
                                                color = VoidemOnAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = AppFontFamily
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        topBarHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isVoiceCopilotOpen = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("header_voice_copilot_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(VoidemSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = if (state.isPersian) "دستیار صوتی" else "Voice Copilot",
                                            tint = VoidemSecondaryAccent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        topBarHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isSpotlightOpen = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("spotlight_omnibar_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(VoidemSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = if (state.isPersian) "جستجوی سراسری" else "Spotlight Search",
                                            tint = VoidemPrimaryText,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        topBarHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.toggleThemeMode()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("theme_mode_toggle_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(VoidemSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (state.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                            contentDescription = if (state.isPersian) "تغییر تم روشن و تیره" else "Toggle Light/Dark Theme",
                                            tint = VoidemPrimaryText,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth < 720.dp) {
                        DevenMinimalBottomDockFooter(
                            tabs = dockTabs,
                            currentScreen = state.currentScreen,
                            isDarkTheme = state.isDarkTheme,
                            onSelectScreen = { screen -> viewModel.selectScreen(screen) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isTabletExpanded = maxWidth >= 720.dp
                val isMediumScreen = maxWidth >= 600.dp && !isTabletExpanded

                Row(modifier = Modifier.fillMaxSize()) {
                    // Adaptive Tablet / Foldable NavigationRail
                    if (isTabletExpanded) {
                        DevenAdaptiveNavigationRail(
                            tabs = dockTabs,
                            currentScreen = state.currentScreen,
                            onSelectScreen = { screen -> viewModel.selectScreen(screen) }
                        )
                    }

                    // Primary Active Screen Pane (Centered max-width on Medium screens for ergonomic landscape/foldable reading)
                    Box(
                        modifier = Modifier
                            .weight(if (isTabletExpanded) 0.62f else 1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .then(
                                    if (isMediumScreen) Modifier.widthIn(max = 680.dp).fillMaxWidth()
                                    else Modifier.fillMaxWidth()
                                )
                        ) {
                        // Smooth AnimatedContent Screen Transitions (Linear / Raycast Fluid Motion)
                        AnimatedContent(
                            targetState = state.currentScreen,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(220)) +
                                    slideInHorizontally(animationSpec = tween(220)) { it / 14 })
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(160)) +
                                            slideOutHorizontally(animationSpec = tween(160)) { -it / 14 }
                                    )
                            },
                            label = "screen_transition"
                        ) { screen ->
                            when (screen) {
                                AppScreen.NEXUS_CONSOLE -> NexusConsoleScreen(viewModel)
                                AppScreen.ARTEMIS_AGENT -> ArtemisAgentScreen(viewModel)
                                AppScreen.ORCHESTRATION -> OrchestrationProcessScreen(viewModel)
                                AppScreen.PROMPT_MCP_STUDIO -> ForgeAndConduitScreen(viewModel)
                                AppScreen.OBSIDIAN_NOTEBOOK_VAULT -> ArchiveKnowledgeVaultScreen(viewModel)
                                AppScreen.PROJECTS -> ProjectsWorkspaceScreen(viewModel)
                                AppScreen.AI_COUNCIL -> MultiAppCouncilAndAutomationScreen(viewModel)
                                AppScreen.ROUNDTABLE_DASHBOARD -> RoundtableDeliberationDashboardScreen(viewModel)
                                AppScreen.WORKFLOWS,
                                AppScreen.CHANNELS,
                                AppScreen.MEMORY,
                                AppScreen.SUBSYSTEMS -> LivingWorldAndWorkflowsScreen(
                                    viewModel = viewModel,
                                    initialTab = resolveLivingWorldTabForScreen(screen) ?: 0
                                )
                                AppScreen.MOBILE_AI_ON_STEROIDS -> MobileAiOnSteroidsScreen(viewModel)
                                AppScreen.SKILL_RECORDER -> RecordSkillStudioScreen(viewModel)
                                AppScreen.HELP_GUIDE_CENTER -> HelpGuideCenterScreen(viewModel)
                            }
                        }
                        }
                    }

                    // Adaptive Tablet / Landscape Master-Detail Companion Cockpit Pane
                    if (isTabletExpanded) {
                        Column(
                            modifier = Modifier
                                .weight(0.38f)
                                .fillMaxHeight()
                                .background(VoidemBackground.copy(alpha = 0.72f))
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                                .testTag("tablet_companion_pane"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GeminiLiveReasoningCard(
                                state = state,
                                geminiState = geminiState,
                                onRunStream = { mode, prompt -> viewModel.runLiveGeminiStream(mode, prompt) },
                                onRunStructuredPlan = { mode, prompt -> viewModel.runLiveGeminiStructuredPlan(mode, prompt) },
                                onSaveOutputToObsidian = { title, body -> viewModel.saveGeminiOutputToObsidian(title, body) },
                                onPromoteOutputToTask = { taskTitle -> viewModel.promoteGeminiTaskToActiveProject(taskTitle) },
                                onSpeakText = { spoken ->
                                    viewModel.updateVoiceCopilotState(voiceCopilotState.copy(lastSpokenReply = spoken))
                                    isVoiceCopilotOpen = true
                                },
                                onSaveOutputToSkill = { title, body ->
                                    viewModel.relayOutputToRecordedSkill(title, body, "GEMINI_LIVE")
                                }
                            )
                            CloudSyncAndAuthHubCard(
                                state = state,
                                cloudState = cloudSyncState,
                                onAuthUserChanged = { uid, email, name ->
                                    viewModel.onGoogleAuthUserChanged(context, uid, email, name)
                                },
                                onPushWorkspaceToCloud = { viewModel.pushWorkspaceToFirestoreCloud(context) },
                                onAuthError = { msg -> viewModel.onCloudAuthError(msg) },
                                onStopCloudListeners = { viewModel.stopCloudSyncListeners() }
                            )
                            LiveTelemetryAnalyticsChartsCard(
                                state = state,
                                history = telemetryHistory
                            )
                        }
                    }
                }

                // Clean Floating Status Toast Banner
                val showBanner = state.lastStatusBanner.isNotBlank() && state.lastStatusBanner != dismissedBanner
                AnimatedVisibility(
                    visible = showBanner,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VoidemSurface,
                        border = BorderStroke(1.dp, VoidemBorderSubtle),
                        shadowElevation = if (state.isDarkTheme) 4.dp else 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = state.lastStatusBanner,
                                    color = VoidemPrimaryText,
                                    fontSize = 13.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 2
                                )
                            }
                            IconButton(
                                onClick = { dismissedBanner = state.lastStatusBanner }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (state.isPersian) "بستن" else "Dismiss",
                                    tint = VoidemMutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Global Floating Artemis Live Control Pill (visible on other screens while Artemis is active)
                AnimatedVisibility(
                    visible = artemisState.phase.isActive && state.currentScreen != AppScreen.ARTEMIS_AGENT,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    val waitingApproval = artemisState.phase == ArtemisSessionPhase.AWAITING_APPROVAL
                    val pillAccent = if (waitingApproval) VoidemWarning else VoidemNeonCyan
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = VoidemSurface,
                        border = BorderStroke(1.dp, pillAccent.copy(alpha = 0.6f)),
                        shadowElevation = if (state.isDarkTheme) 6.dp else 10.dp,
                        modifier = Modifier.testTag("artemis_global_floating_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = null,
                                tint = pillAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (waitingApproval) {
                                    if (state.isPersian) "آرتمیس منتظر تأیید!" else "Artemis Needs Approval"
                                } else {
                                    if (state.isPersian) "آرتمیس گام ${artemisState.currentStep}/${artemisState.maxSteps}"
                                    else "Artemis ${artemisState.currentStep}/${artemisState.maxSteps}"
                                },
                                color = pillAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier
                                    .clickable { viewModel.selectScreen(AppScreen.ARTEMIS_AGENT) }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemDanger.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.stopArtemisMission() }
                                    .testTag("artemis_global_stop_pill_btn")
                            ) {
                                Text(
                                    text = if (state.isPersian) "توقف" else "Stop",
                                    color = VoidemDanger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Floating Steroids Control Pill (ONLY visible while an automation run is active or pinned)
                AnimatedVisibility(
                    visible = state.steroidsFloatingRemoteVisible,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = VoidemSurface,
                        border = BorderStroke(0.5.dp, VoidemBorderSubtle),
                        shadowElevation = if (state.isDarkTheme) 6.dp else 10.dp,
                        modifier = Modifier.testTag("steroids_floating_mini_remote")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (state.isPersian) {
                                    "گام ${state.steroidsCurrentStepStageIndex}/۶"
                                } else {
                                    "${state.steroidsCurrentStepStageIndex}/6"
                                },
                                color = VoidemPrimaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier
                                    .clickable { viewModel.selectScreen(AppScreen.MOBILE_AI_ON_STEROIDS) }
                                    .padding(horizontal = 4.dp)
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (state.steroidsControlState == SteroidsExecutionControlState.PAUSED) {
                                    VoidemWarning.copy(alpha = 0.18f)
                                } else {
                                    VoidemSuccess.copy(alpha = 0.18f)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val nextState = if (state.steroidsControlState == SteroidsExecutionControlState.PLAYING) {
                                            SteroidsExecutionControlState.PAUSED
                                        } else {
                                            SteroidsExecutionControlState.PLAYING
                                        }
                                        viewModel.setSteroidsExecutionControlState(nextState)
                                    }
                                    .testTag("mini_remote_play_pause_btn")
                            ) {
                                Text(
                                    text = if (state.steroidsControlState == SteroidsExecutionControlState.PLAYING) {
                                        if (state.isPersian) "مکث" else "Pause"
                                    } else {
                                        if (state.isPersian) "ادامه" else "Play"
                                    },
                                    color = if (state.steroidsControlState == SteroidsExecutionControlState.PLAYING) VoidemWarning else VoidemSuccess,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemPrimaryAccent.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.stepForwardSteroidsTacticalStage(context = context)
                                    }
                                    .testTag("mini_remote_step_btn")
                            ) {
                                Text(
                                    text = if (state.isPersian) "بعدی" else "Step",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemDanger.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.triggerSteroidsEmergencyKillSwitch()
                                    }
                                    .testTag("mini_remote_kill_btn")
                            ) {
                                Text(
                                    text = if (state.isPersian) "توقف" else "Stop",
                                    color = VoidemDanger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }

                            IconButton(
                                onClick = { viewModel.toggleSteroidsFloatingRemoteVisibility() },
                                modifier = Modifier.testTag("mini_remote_dismiss_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (state.isPersian) "بستن" else "Close",
                                    tint = VoidemMutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // 1. Centralized Unified Status & Sync Center Modal
                if (isTelemetrySheetOpen) {
                    UnifiedSyncAndStatusCenterModal(
                        state = state,
                        health = healthSummary,
                        cloudState = cloudSyncState,
                        zipReport = zipBackupReport,
                        nightlyState = nightlyState,
                        onDismiss = { isTelemetrySheetOpen = false },
                        onRunMasterHarmonizeVacuum = {
                            viewModel.runMasterSystemHarmonizeAndVacuum()
                            isTelemetrySheetOpen = false
                        },
                        onRunTenSubsystemOmniSync = {
                            viewModel.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
                        },
                        onAuthUserChanged = { uid, email, name ->
                            viewModel.onGoogleAuthUserChanged(context, uid, email, name)
                        },
                        onPushWorkspaceToCloud = { viewModel.pushWorkspaceToFirestoreCloud(context) },
                        onAuthError = { msg -> viewModel.onCloudAuthError(msg) },
                        onStopCloudListeners = { viewModel.stopCloudSyncListeners() },
                        onExportZipToUri = { uri -> viewModel.exportVaultToZipUri(context, uri) },
                        onImportZipFromUri = { uri -> viewModel.importVaultFromZipUri(context, uri) },
                        onToggleNightlySchedule = { enabled -> viewModel.toggleNightlyWorkManager(context, enabled) },
                        onRunNightlyNow = { viewModel.runNightlyWorkManagerNow(context) },
                        onRefreshAndroidWidget = { viewModel.refreshAndroidHomeWidget(context) },
                        onOpenSkillSchedules = {
                            isTelemetrySheetOpen = false
                            viewModel.selectScreen(AppScreen.SKILL_RECORDER)
                        },
                        onOpenTodayDigest = {
                            isTelemetrySheetOpen = false
                            viewModel.syncDailyDigestIntoObsidianVault(context)
                            viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                        },
                        onToggleTheme = { viewModel.toggleThemeMode() },
                        onToggleLanguage = { viewModel.toggleLanguage() },
                        onToggleProMode = { viewModel.toggleAdvancedProMode() },
                        onShareQuickSummary = shareWorkspaceSummary
                    )
                }

                // 1b. Two-Way Hands-Free Voice Copilot Sheet Dialog
                if (isVoiceCopilotOpen) {
                    VoiceCopilotSheetDialog(
                        isPersian = state.isPersian,
                        voiceState = voiceCopilotState,
                        onDismiss = { isVoiceCopilotOpen = false },
                        onVoiceStateUpdate = { updated -> viewModel.updateVoiceCopilotState(updated) },
                        onTranscriptReady = { transcript ->
                            viewModel.handleVoiceTranscriptCommand(transcript, context)
                        }
                    )
                }

                // 2. Unified Live Global Search & Command Palette (All Categories + Wave 22 Focus & Quick Convert)
                if (isSpotlightOpen) {
                    val spotlightHistory by viewModel.historyArchive.collectAsStateWithLifecycle()
                    val spotlightFocusRecords by viewModel.completedFocusHistory.collectAsStateWithLifecycle()
                    DevenSpotlightCommandDialog(
                        state = state,
                        workspaces = drawerItems,
                        recordedSkills = recordedSkills,
                        onDismiss = { isSpotlightOpen = false },
                        onSelectScreen = { target ->
                            viewModel.selectScreen(target)
                            isSpotlightOpen = false
                        },
                        onSelectSkill = { _ ->
                            viewModel.selectScreen(AppScreen.SKILL_RECORDER)
                            isSpotlightOpen = false
                        },
                        onSelectVaultNote = { noteId ->
                            viewModel.selectObsidianNote(noteId)
                            viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                            isSpotlightOpen = false
                        },
                        onSelectProject = { projId ->
                            viewModel.selectProject(projId)
                            viewModel.selectScreen(AppScreen.PROJECTS)
                            isSpotlightOpen = false
                        },
                        historyEntries = spotlightHistory,
                        onSelectHistoryEntry = { entry ->
                            viewModel.selectScreen(AppScreen.WORKFLOWS)
                            viewModel.openNodeDebugger()
                            viewModel.notifyBanner(entry.title)
                            isSpotlightOpen = false
                        },
                        focusRecords = spotlightFocusRecords,
                        onSelectFocusRecord = { rec ->
                            if (rec.projectId.isNotBlank()) viewModel.selectProject(rec.projectId)
                            viewModel.selectScreen(AppScreen.PROJECTS)
                            viewModel.openFocusTimer(
                                projectId = rec.projectId.ifBlank { state.activeProjectId },
                                taskId = rec.taskId.ifBlank { null },
                                taskTitle = rec.taskTitle
                            )
                            isSpotlightOpen = false
                        },
                        onConvertToTask = { source, title, excerpt ->
                            isSpotlightOpen = false
                            viewModel.openQuickTaskConverter(source, title, excerpt)
                        },
                        onRunQuickAction = { actionId ->
                            when (actionId) {
                                "act_harmonize" -> viewModel.runMasterSystemHarmonizeAndVacuum()
                                "act_pipeline" -> viewModel.runSeamlessEndToEndPipelineWithLiveGemini(state.commandInput)
                                "act_share_summary" -> shareWorkspaceSummary()
                                "act_montecarlo" -> viewModel.runMonteCarloProjectRiskSimulator(1000)
                                "act_compress" -> viewModel.compressActivePromptWithSemanticPreservation()
                                "act_sha256" -> viewModel.runWorkspaceSha256IntegrityAndOrphanResolver(true)
                                "act_timetravel" -> viewModel.captureTimeTravelCheckpoint()
                                "act_open_help_guide" -> viewModel.selectScreen(AppScreen.HELP_GUIDE_CENTER)
                            }
                            isSpotlightOpen = false
                        },
                        onSelectMessage = { threadId, _ ->
                            viewModel.selectChatThread(threadId)
                            viewModel.selectScreen(AppScreen.NEXUS_CONSOLE)
                            isSpotlightOpen = false
                        },
                        onSelectTask = { projId, _ ->
                            viewModel.selectProject(projId)
                            viewModel.selectScreen(AppScreen.PROJECTS)
                            isSpotlightOpen = false
                        }
                    )
                }

                // Wave 22 Shared Quick Convert → Task + Reminder Dialog
                val quickConvertRequest by viewModel.quickConvertRequest.collectAsStateWithLifecycle()
                quickConvertRequest?.let { req ->
                    com.example.ui.components.Wave22QuickTaskConvertDialog(
                        request = req,
                        projects = state.projects,
                        activeProjectId = state.activeProjectId,
                        isPersian = state.isPersian,
                        onDismiss = { viewModel.dismissQuickTaskConverter() },
                        onConfirm = { title, projId, priority, stage, reminderMins ->
                            viewModel.submitQuickTaskConversion(
                                context = context,
                                title = title,
                                projectId = projId,
                                priority = priority,
                                stage = stage,
                                reminderDelayMinutes = reminderMins
                            )
                        }
                    )
                }

                // Wave 18 Quick Capture Dialog (Widget & App Shortcuts)
                if (quickCaptureMode != com.example.models.QuickCaptureMode.NONE) {
                    com.example.ui.components.Wave18QuickCaptureDialog(
                        initialMode = quickCaptureMode,
                        projects = state.projects,
                        activeProjectId = state.activeProjectId,
                        isPersian = state.isPersian,
                        isDarkTheme = state.isDarkTheme,
                        onDismiss = { viewModel.closeQuickCapture() },
                        onSaveNote = { title, body -> viewModel.submitQuickNote(title, body) },
                        onSaveTask = { projId, title, prio -> viewModel.submitQuickTask(projId, title, prio) }
                    )
                }

                // 3. First-Run Interactive 3-Step Onboarding Guide
                if (!hasCompletedOnboarding) {
                    DevenOnboardingGuideDialog(
                        isPersian = state.isPersian,
                        isDarkTheme = state.isDarkTheme,
                        onToggleTheme = { viewModel.toggleThemeMode() },
                        onToggleLanguage = { viewModel.toggleLanguage() },
                        onComplete = { viewModel.completeOnboarding() }
                    )
                }

                // 4. Unified Navigation Hub Dialog
                if (isHubOpen) {
                    SystemHubDialog(
                        state = state,
                        subsystems = allSubsystems,
                        onDismiss = { isHubOpen = false },
                        onSelectScreen = { screen ->
                            viewModel.selectScreen(screen)
                            isHubOpen = false
                        },
                        onToggleProMode = { viewModel.toggleAdvancedProMode() }
                    )
                }

                // 5. Global Glassmorphic Mobile App Control Dock Modal
                if (isAppControlDockOpen) {
                    MobileAppControlDockDialog(
                        state = state,
                        onDismiss = { isAppControlDockOpen = false },
                        onSelectProtocol = { proto -> viewModel.selectActiveAppConnectionProtocol(proto) },
                        onDispatchApp = { appId, prompt ->
                            viewModel.dispatchDirectToMobileApp(appId, prompt, state.activeAppConnectionProtocol, context)
                        },
                        onRunDaisyChain = { prompt ->
                            viewModel.runMultiAppDaisyChainRelayWithLiveGemini(prompt, state.selectedDaisyChainAppIds, context)
                        },
                        onIngestReturnBridge = {
                            viewModel.ingestBiDirectionalReturnPayload("AUTO_CLIPBOARD_BRIDGE")
                        },
                        onOpenFullControlStudio = {
                            isAppControlDockOpen = false
                            viewModel.selectScreen(AppScreen.AI_COUNCIL)
                        }
                    )
                }

                // 6. Wave 17 Unified Settings & Personalization Dialog
                if (isUnifiedSettingsOpen) {
                    var storageStatsRefreshTick by remember { mutableStateOf(0) }
                    val storageStats = remember(
                        storageStatsRefreshTick,
                        state.chatThreads.size,
                        state.consoleMessages.size,
                        state.obsidianNotes.size,
                        state.projects.size,
                        recordedSkills.size
                    ) {
                        viewModel.getLocalStorageStats()
                    }
                    val persistenceHealth = remember(
                        storageStatsRefreshTick,
                        state.lastStatusBanner,
                        state.obsidianNotes.size,
                        state.notebookBundles.size
                    ) {
                        viewModel.getPersistenceHealthSnapshot()
                    }
                    DevenUnifiedSettingsDialog(
                        isPersian = state.isPersian,
                        isDarkTheme = state.isDarkTheme,
                        isProMode = isPro,
                        isDeveloperDiagnosticsEnabled = state.isDeveloperDiagnosticsEnabled,
                        aiResponseStyle = state.aiResponseStyle,
                        cloudSyncState = cloudSyncState,
                        storageStats = storageStats,
                        persistenceHealth = persistenceHealth,
                        onToggleTheme = { viewModel.toggleThemeMode() },
                        onToggleLanguage = { viewModel.toggleLanguage() },
                        onToggleProMode = { viewModel.toggleAdvancedProMode() },
                        onToggleDeveloperDiagnostics = { viewModel.toggleDeveloperDiagnostics() },
                        onSelectAiResponseStyle = { style -> viewModel.setAiResponseStyle(style) },
                        onTriggerCloudSync = { viewModel.pushWorkspaceToFirestoreCloud(context) },
                        onOpenCloudStatusCenter = {
                            isUnifiedSettingsOpen = false
                            isTelemetrySheetOpen = true
                        },
                        onFlushWrites = {
                            viewModel.flushPendingPersistenceNow()
                            storageStatsRefreshTick++
                        },
                        onRetryFailedWrites = {
                            viewModel.retryFailedPersistenceWrites()
                            storageStatsRefreshTick++
                        },
                        onClearTempCache = {
                            viewModel.clearTransientCacheAndNotify()
                            storageStatsRefreshTick++
                        },
                        onDismiss = { isUnifiedSettingsOpen = false }
                    )
                }
            }
        }
    }
}

internal fun resolveLivingWorldTabForScreen(screen: AppScreen): Int? = when (screen) {
    AppScreen.WORKFLOWS -> 0
    AppScreen.CHANNELS -> 1
    AppScreen.MEMORY, AppScreen.SUBSYSTEMS -> 2
    else -> null
}


