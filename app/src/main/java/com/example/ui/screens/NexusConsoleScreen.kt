package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.artemis.ArtemisSessionPhase
import com.example.models.AppScreen
import com.example.models.CommandDispatchRoute
import com.example.models.TaskPriority
import com.example.nativeops.DocumentExportFormat
import com.example.ui.components.AutoPipelineStatusStrip
import com.example.ui.components.ConsoleContinuousVoiceLoopStrip
import com.example.ui.components.ConsoleExtractedTasksBanner
import com.example.ui.components.ConsolePendingAudioAndRecorderStrip
import com.example.ui.components.ConsolePendingDocumentPreviewStrip
import com.example.ui.components.ConsolePendingPhotoPreviewStrip
import com.example.ui.components.ConsoleSlashCommandPalettePopup
import com.example.ui.components.ConsoleWebCitationsStrip
import com.example.ui.components.DevenRichMarkdownText
import com.example.ui.components.GeminiLiveReasoningCard
import com.example.ui.components.Wave14AiImageStudioCard
import com.example.ui.components.LiveGeminiBadge
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemEmptyState
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.theme.AppFontFamily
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

@Composable
fun NexusConsoleScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val healthSummary by viewModel.unifiedHealthSummary.collectAsStateWithLifecycle()
    val homeQuick by viewModel.homeQuickSummary.collectAsStateWithLifecycle()
    val geminiState by viewModel.geminiState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val zipBackupReport by viewModel.zipBackupReport.collectAsStateWithLifecycle()
    val nightlyState by viewModel.nightlyMaintenanceState.collectAsStateWithLifecycle()
    val telemetryHistory by viewModel.telemetryHistory.collectAsStateWithLifecycle()
    val voiceCopilotState by viewModel.voiceCopilotState.collectAsStateWithLifecycle()
    val artemisState by viewModel.artemisState.collectAsStateWithLifecycle()
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    val pendingConsoleImage by viewModel.pendingConsoleImage.collectAsStateWithLifecycle()
    val pendingConsoleDocument by viewModel.pendingConsoleDocument.collectAsStateWithLifecycle()
    val aiImageStudioState by viewModel.aiImageStudioState.collectAsStateWithLifecycle()
    val continuousVoiceState by viewModel.continuousVoiceLoopState.collectAsStateWithLifecycle()
    val isWebSearchEnabled by viewModel.isWebSearchEnabled.collectAsStateWithLifecycle()
    val pendingConsoleAudio by viewModel.pendingConsoleAudio.collectAsStateWithLifecycle()
    val audioRecorderState by viewModel.audioRecorderState.collectAsStateWithLifecycle()
    val displayDensityMode by viewModel.displayDensityMode.collectAsStateWithLifecycle()
    val spacing = com.example.ui.theme.rememberDevenSpacingTokens(displayDensityMode)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isPersian = state.isPersian
    val isPro = L.isAdvancedProMode
    var isQuickHubExpanded by remember { mutableStateOf(false) }
    var isAiImageStudioExpanded by remember { mutableStateOf(false) }
    var isLiveCameraOpen by remember { mutableStateOf(false) }
    var pendingMicActionForMemo by remember { mutableStateOf(false) }
    var commandInput by remember { mutableStateOf("") }
    // 3-in-1 Unified Interaction Mode: 0 = Conversational AI, 1 = Fast Command Deck, 2 = Guided 3-Step Studio
    var activeHomeMode by remember { mutableIntStateOf(0) }
    var commandSearchQuery by remember { mutableStateOf("") }
    var chatSearchQuery by remember { mutableStateOf("") }
    var isChatSearchVisible by remember { mutableStateOf(false) }
    var pinnedOnlyFilter by remember { mutableStateOf(false) }
    var editingThreadId by remember { mutableStateOf<String?>(null) }
    var editThreadTitle by remember { mutableStateOf("") }
    var editingMessageId by remember { mutableStateOf<String?>(null) }
    var editingMessageText by remember { mutableStateOf("") }
    val consoleListState = rememberLazyListState()
    val consoleScope = rememberCoroutineScope()

    val pinnedMessagesCount = remember(state.consoleMessages) {
        state.consoleMessages.count { it.isPinned }
    }

    val filteredConsoleMessages by remember(state.consoleMessages, chatSearchQuery, pinnedOnlyFilter) {
        derivedStateOf {
            val q = chatSearchQuery.trim()
            state.consoleMessages.filter { msg ->
                val matchesPin = !pinnedOnlyFilter || msg.isPinned
                val matchesQuery = q.isEmpty() ||
                    msg.content.contains(q, ignoreCase = true) ||
                    msg.sender.contains(q, ignoreCase = true) ||
                    (msg.codeSnippet?.contains(q, ignoreCase = true) == true)
                matchesPin && matchesQuery
            }
        }
    }

    NexusConsoleDialogsSection(
        editingThreadId = editingThreadId,
        editThreadTitle = editThreadTitle,
        onEditThreadTitleChange = { editThreadTitle = it },
        onDismissRenameThread = { editingThreadId = null },
        onSaveRenameThread = { targetId, newTitle ->
            viewModel.renameChatThread(targetId, newTitle)
            editingThreadId = null
        },
        editingMessageId = editingMessageId,
        editingMessageText = editingMessageText,
        onEditingMessageTextChange = { editingMessageText = it },
        onDismissEditMessage = { editingMessageId = null },
        onConfirmEditMessage = { targetId, newContent ->
            viewModel.editAndResendConsoleMessage(targetId, newContent)
            editingMessageId = null
        },
        isPersian = isPersian
    )

    // Guided 3-Step Studio state
    var guidedStep by remember { mutableIntStateOf(1) }
    var selectedGoalIndex by remember { mutableIntStateOf(0) }
    var selectedTeamIndex by remember { mutableIntStateOf(0) }

    val activeProject = remember(state.projects, state.activeProjectId) {
        state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
    }
    if (activeProject == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            VoidemEmptyState(
                icon = Icons.Default.FolderOpen,
                title = if (isPersian) "پروژه فعالی در دسترس نیست" else "No active project",
                subtitle = if (isPersian) {
                    "برای شروع گفتگو و اجرای دستورات، یک پروژه ایجاد کنید."
                } else {
                    "Create a project to start chatting and running commands."
                }
            )
        }
        return
    }

    val quickDirectives = remember(isPersian) {
        if (isPersian) {
            listOf(
                "بررسی سریع پروژه فعلی و پیشنهاد گام بعدی",
                "هم‌فکری شورای هوش مصنوعی برای بهبود معماری",
                "تولید پرامپت آماده اجرا برای کدنویسی"
            )
        } else {
            listOf(
                "Review active project & suggest next step",
                "Convene AI Council for architecture review",
                "Generate ready-to-use coding prompt"
            )
        }
    }

    val fastActions = remember(isPersian, activeProject.name) {
        listOf(
            FastCommandAction(
                id = "act_artemis",
                titleFa = "ایجنت کنترل گوشی آرتمیس",
                titleEn = "Artemis Phone-Control Agent",
                subtitleFa = "کنترل خودکار کل گوشی و تمام اپ‌های AI با درک زنده صفحه",
                subtitleEn = "Autonomously control phone & AI apps via Vision + UI Tree",
                icon = Icons.Default.SmartToy,
                accent = VoidemNeonCyan,
                onExecute = { viewModel.selectScreen(AppScreen.ARTEMIS_AGENT) }
            ),
            FastCommandAction(
                id = "act_council",
                titleFa = "تشکیل جلسه شورای هوش",
                titleEn = "Launch AI Council Debate",
                subtitleFa = "مشورت همزمان با ۹ مدل هوش مصنوعی روی موضوع شما",
                subtitleEn = "Consult 9 AI models simultaneously on your goal",
                icon = Icons.Default.Group,
                accent = VoidemSuccess,
                onExecute = { viewModel.selectScreen(AppScreen.AI_COUNCIL) }
            ),
            FastCommandAction(
                id = "act_decompose",
                titleFa = "تبدیل هدف به چک‌لیست کارها",
                titleEn = "Break Goal into Tasks",
                subtitleFa = "خرد کردن خودکار یک خواسته بزرگ به وظایف قابل پیگیری",
                subtitleEn = "Automatically decompose a big goal into project tasks",
                icon = Icons.Default.Layers,
                accent = VoidemWarning,
                onExecute = {
                    viewModel.selectCommandDispatchRoute(CommandDispatchRoute.TASK_DECOMPOSITION)
                    viewModel.dispatchRoutedCentralCommand(
                        if (isPersian) "تدوین برنامه اجرایی و وظایف کلیدی برای ${activeProject.name}"
                        else "Create actionable roadmap tasks for ${activeProject.name}"
                    )
                }
            ),
            FastCommandAction(
                id = "act_prompt",
                titleFa = "تولید پرامپت مهندسی دقیق",
                titleEn = "Compile Precision Prompt",
                subtitleFa = "ترکیب نتایج شورا و حافظه پروژه در یک پرامپت استاندارد",
                subtitleEn = "Synthesize council findings & memory into a prompt",
                icon = Icons.Default.AutoAwesome,
                accent = VoidemSecondaryAccent,
                onExecute = {
                    viewModel.compileCouncilFindingsIntoForgePrompt()
                    viewModel.selectScreen(AppScreen.PROMPT_MCP_STUDIO)
                }
            ),
            FastCommandAction(
                id = "act_orchestrate",
                titleFa = "اجرای موازی ۶ دستیار تخصصی",
                titleEn = "Run 6 Parallel Specialists",
                subtitleFa = "پردازش زنده همزمان کد، امنیت، معماری و مستندات با Gemini 4",
                subtitleEn = "Live parallel execution across architecture, code & security via Gemini 4",
                icon = Icons.Default.Hub,
                accent = VoidemNeonCyan,
                isSimulated = false,
                onExecute = {
                    viewModel.triggerOrchestrationTest(activeProject.name)
                    viewModel.selectScreen(AppScreen.ORCHESTRATION)
                }
            ),
            FastCommandAction(
                id = "act_vault",
                titleFa = "باز کردن خزانه دانش و یادداشت",
                titleEn = "Open Knowledge Vault",
                subtitleFa = "مرور یادداشت‌های متصل Obsidian و خروجی NotebookLM",
                subtitleEn = "Browse connected Obsidian notes & NotebookLM bundles",
                icon = Icons.AutoMirrored.Filled.LibraryBooks,
                accent = VoidemPrimaryAccent,
                onExecute = { viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT) }
            ),
            FastCommandAction(
                id = "act_snapshot",
                titleFa = "ذخیره نسخه پشتیبان و گزارش",
                titleEn = "Capture Status Snapshot",
                subtitleFa = "ثبت وضعیت فعلی پروژه و تولید گزارش جامع پیشرفت",
                subtitleEn = "Save current project checkpoint & markdown report",
                icon = Icons.Default.Security,
                accent = VoidemSuccess,
                onExecute = { viewModel.captureExecutionCheckpointSnapshot() }
            )
        )
    }

    var isComposerToolsExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // ─── 1. CLEAN BORDERLESS SEGMENTED CONTROL ───
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = VoidemSurface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val modes = listOf(
                    Triple(
                        0,
                        if (isPersian) "دستیار گفتگو" else "Assistant",
                        Icons.Default.AutoAwesome
                    ),
                    Triple(
                        1,
                        if (isPersian) "پالت فرمان" else "Commands",
                        Icons.Default.Bolt
                    ),
                    Triple(
                        2,
                        if (isPersian) "گام‌به‌گام" else "Guided",
                        Icons.Default.Layers
                    )
                )
                modes.forEach { (idx, label, icon) ->
                    val selected = activeHomeMode == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { activeHomeMode = idx }
                            .testTag("home_mode_tab_$idx"),
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) VoidemSurfaceElevated else Color.Transparent,
                        shadowElevation = if (selected && !state.isDarkTheme) 1.5.dp else 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) VoidemPrimaryAccent else VoidemSecondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                color = if (selected) VoidemPrimaryText else VoidemSecondaryText,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ─── 2. MAIN SCROLLABLE WORKSPACE STREAM (CHAT-FIRST DECLUTTERED) ───
        val showExpandedQuickHub = isQuickHubExpanded || activeHomeMode != 0
        val showJumpToBottom by remember(activeHomeMode, filteredConsoleMessages.size) {
            derivedStateOf {
                activeHomeMode == 0 && filteredConsoleMessages.size > 2 && consoleListState.canScrollForward
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
        LazyColumn(
            state = consoleListState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("nexus_console_list"),
            contentPadding = PaddingValues(bottom = spacing.sectionGap),
            verticalArrangement = Arrangement.spacedBy(spacing.sectionGap)
        ) {
            item(key = "console_compact_header_bar") {
                NexusConsoleCompactHeaderBar(
                    activeProjectName = homeQuick.activeProjectName,
                    recordedSkillsCount = healthSummary.recordedSkillsCount,
                    isQuickHubExpanded = isQuickHubExpanded,
                    isPersian = isPersian,
                    isDarkTheme = state.isDarkTheme,
                    onToggleQuickHub = { isQuickHubExpanded = !isQuickHubExpanded }
                )
            }

            if (showExpandedQuickHub) {
                item(key = "auto_pipeline_status_strip") {
                    AutoPipelineStatusStrip(
                        pipelineState = livePipelineState,
                        isPersian = isPersian,
                        onToggleAutoSync = { viewModel.toggleAutoPipelineSync(it) }
                    )
                }

                // Welcome Header
                item(key = "home_hero_card") {
                    NexusConsoleHeroSection(
                        activeProjectName = homeQuick.activeProjectName,
                        recordedSkillsCount = healthSummary.recordedSkillsCount,
                        activeHomeMode = activeHomeMode,
                        isPersian = isPersian
                    )
                }

            // Clean Flat 2x2 One-Tap Quick Actions
            item(key = "home_one_tap_quick_actions") {
                val topSkillTitle = remember(isPersian, homeQuick.topPinnedSkillTitleFa, homeQuick.topPinnedSkillTitleEn) {
                    val raw = if (isPersian) homeQuick.topPinnedSkillTitleFa else homeQuick.topPinnedSkillTitleEn
                    raw.ifBlank { if (isPersian) "اجرای مهارت برتر" else "Run Top Skill" }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_quick_actions_panel"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) "اقدامات سریع روزانه" else "Daily Quick Actions",
                            color = VoidemPrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        if (healthSummary.activeSchedulesCount > 0) {
                            VoidemBadge(
                                text = if (isPersian) "${healthSummary.activeSchedulesCount} زمان‌بند فعال" else "${healthSummary.activeSchedulesCount} Scheduled",
                                color = VoidemNeonCyan
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OneTapHomeActionCard(
                            title = if (isPersian) "اجرای مهارت برتر" else topSkillTitle,
                            subtitle = if (isPersian) "اجرای فوری با یک لمس" else "Instant Skill Run",
                            icon = Icons.Default.PlayArrow,
                            accent = VoidemSuccess,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_act_run_skill"),
                            onClick = {
                                if (homeQuick.topPinnedSkillId.isNotBlank()) {
                                    viewModel.executeRecordedSkill(
                                        skillId = homeQuick.topPinnedSkillId,
                                        paramValues = emptyMap(),
                                        context = context
                                    )
                                } else {
                                    viewModel.selectScreen(AppScreen.SKILL_RECORDER)
                                }
                            }
                        )
                        OneTapHomeActionCard(
                            title = if (isPersian) "ضبط مهارت جدید" else "Record Skill",
                            subtitle = if (isPersian) "ساخت خودکار مراحل" else "New Automated Skill",
                            icon = Icons.Default.FiberManualRecord,
                            accent = VoidemDanger,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_act_record_skill"),
                            onClick = {
                                viewModel.toggleSkillRecordingMode(forceActive = true, openStudio = true)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OneTapHomeActionCard(
                            title = if (isPersian) "چرخه استروئید" else "Steroids Cycle",
                            subtitle = if (isPersian) "اتصال خودکار اپ‌ها" else "Auto App Bridge",
                            icon = Icons.Default.Bolt,
                            accent = VoidemPrimaryAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_act_steroids_cycle"),
                            onClick = {
                                viewModel.runSteroidsAutonomousSixStageCycle()
                                viewModel.selectScreen(AppScreen.MOBILE_AI_ON_STEROIDS)
                            }
                        )
                        OneTapHomeActionCard(
                            title = if (isPersian) "شورای هوش مصنوعی" else "AI Council",
                            subtitle = if (isPersian) "هم‌اندیشی ۹ مدل" else "9-Model Debate",
                            icon = Icons.Default.Group,
                            accent = VoidemSecondaryAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_act_council"),
                            onClick = { viewModel.selectScreen(AppScreen.AI_COUNCIL) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OneTapHomeActionCard(
                            title = if (isPersian) "گزارش روزانه" else "Daily Digest",
                            subtitle = if (healthSummary.todayDigestExists) {
                                if (isPersian) "گزارش امروز آماده است" else "Today Ready"
                            } else {
                                if (isPersian) "${homeQuick.totalNotesCount} یادداشت در خزانه" else "${homeQuick.totalNotesCount} Vault Notes"
                            },
                            icon = Icons.AutoMirrored.Filled.LibraryBooks,
                            accent = VoidemNeonCyan,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_act_obsidian_digest"),
                            onClick = {
                                viewModel.syncDailyDigestIntoObsidianVault(context)
                                viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                            }
                        )
                        OneTapHomeActionCard(
                            title = if (isPersian) "همگام‌سازی کامل" else "Full System Sync",
                            subtitle = if (isPersian) "هماهنگی ${healthSummary.coherencePercent}٪" else "${healthSummary.coherencePercent}% Aligned",
                            icon = Icons.Default.Refresh,
                            accent = VoidemWarning,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_act_omni_sync"),
                            onClick = {
                                viewModel.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
                            }
                        )
                    }
                }
            }

            // Live Gemini 4 Reasoning Card
            item(key = "home_gemini_live_card") {
                GeminiLiveReasoningCard(
                    state = state,
                    geminiState = geminiState,
                    onRunStream = { mode, prompt -> viewModel.runLiveGeminiStream(mode, prompt) },
                    onRunStructuredPlan = { mode, prompt -> viewModel.runLiveGeminiStructuredPlan(mode, prompt) },
                    onSaveOutputToObsidian = { title, body -> viewModel.saveGeminiOutputToObsidian(title, body) },
                    onPromoteOutputToTask = { taskTitle -> viewModel.promoteGeminiTaskToActiveProject(taskTitle) },
                    onSpeakText = { spoken ->
                        viewModel.updateVoiceCopilotState(voiceCopilotState.copy(lastSpokenReply = spoken))
                        viewModel.toggleTtsReadAloud(spoken.take(240))
                    },
                    onSaveOutputToSkill = { title, body ->
                        viewModel.relayOutputToRecordedSkill(title, body, "GEMINI_LIVE")
                    }
                )
            }

            // Collapsible Pro Diagnostics, Telemetry, Cloud Sync & Backup Ops
            item(key = "home_pro_diagnostics_expandable") {
                VoidemExpandableProSection(
                    titleFa = "همگام‌سازی ابر، آمار سخت‌افزار، پشتیبان ZIP و گزارش‌گیر پیشرفته",
                    titleEn = "Cloud Sync, Telemetry Charts, ZIP Backup & Pro Operations",
                    isPersian = isPersian,
                    subtitleFa = if (isPersian) {
                        "برای مدیریت دستی Firestore، نمودار باتری/رم، گزارش PDF و تایم‌لاین Time-Travel باز کنید"
                    } else {
                        "Expand for Firestore controls, live battery/RAM charts, PDF reports & Time-Travel"
                    },
                    badgeText = "PRO OPS",
                    accentColor = VoidemSecondaryAccent
                ) {
                    NexusConsoleProOperationsContent(
                        state = state,
                        activeProject = activeProject,
                        cloudSyncState = cloudSyncState,
                        zipBackupReport = zipBackupReport,
                        nightlyState = nightlyState,
                        telemetryHistory = telemetryHistory,
                        isPersian = isPersian,
                        context = context,
                        viewModel = viewModel
                    )
                }
            }

            // Mode 1: Fast Command Deck
            if (activeHomeMode == 1) {
                nexusConsoleFastCommandDeckItems(
                    isPersian = isPersian,
                    commandSearchQuery = commandSearchQuery,
                    onCommandSearchQueryChange = { commandSearchQuery = it },
                    fastActions = fastActions,
                    isDeveloperDiagnosticsEnabled = state.isDeveloperDiagnosticsEnabled
                )
            }

            // Mode 2: Guided 3-Step Workflow Studio
            if (activeHomeMode == 2) {
                nexusConsoleGuidedStudioItems(
                    isPersian = isPersian,
                    activeProjectName = activeProject.name,
                    guidedStep = guidedStep,
                    selectedGoalIndex = selectedGoalIndex,
                    selectedTeamIndex = selectedTeamIndex,
                    onGuidedStepChange = { guidedStep = it },
                    onSelectedGoalChange = { selectedGoalIndex = it },
                    onSelectedTeamChange = { selectedTeamIndex = it },
                    onLaunchGoal = { chosenGoal ->
                        viewModel.dispatchRoutedCentralCommand(chosenGoal)
                        guidedStep = 1
                        activeHomeMode = 0
                    }
                )
            }

            // Quick Workspace Shortcut Deck
            item(key = "home_quick_workspace_shortcuts") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) "دسترسی سریع به محیط‌های کاری" else "Quick Workspace Shortcuts",
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) "ورق بزنید" else "Swipe",
                            color = VoidemPrimaryAccent,
                            fontSize = 10.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        item {
                            QuickNavTile(
                                title = if (isPersian) "شورای هوش مصنوعی" else "AI Council",
                                subtitle = if (isPersian) "هم‌فکری ۹ مدل" else "9-App Debate",
                                accent = VoidemSuccess,
                                modifier = Modifier.width(175.dp),
                                onClick = { viewModel.selectScreen(AppScreen.AI_COUNCIL) }
                            )
                        }
                        item {
                            QuickNavTile(
                                title = if (isPersian) "اتوماسیون و گردش‌کار" else "Workflows",
                                subtitle = if (isPersian) "مراحل خودکار" else "Visual Pipelines",
                                accent = VoidemPrimaryAccent,
                                modifier = Modifier.width(175.dp),
                                onClick = { viewModel.selectScreen(AppScreen.WORKFLOWS) }
                            )
                        }
                        item {
                            QuickNavTile(
                                title = if (isPersian) "پروژه‌ها و وظایف" else "Projects & Tasks",
                                subtitle = if (isPersian) "لیست کارهای فعال" else "Checklist & Context",
                                accent = VoidemWarning,
                                modifier = Modifier.width(175.dp),
                                onClick = { viewModel.selectScreen(AppScreen.PROJECTS) }
                            )
                        }
                        item {
                            QuickNavTile(
                                title = if (isPersian) "خزانه دانش" else "Knowledge Vault",
                                subtitle = if (isPersian) "یادداشت‌ها و گراف" else "Notes & Graph",
                                accent = VoidemNeonCyan,
                                modifier = Modifier.width(175.dp),
                                onClick = { viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT) }
                            )
                        }
                        item {
                            QuickNavTile(
                                title = if (isPersian) "استودیوی پرامپت" else "Prompt Studio",
                                subtitle = if (isPersian) "ساخت پرامپت و ابزار" else "Compiler & MCP",
                                accent = VoidemSecondaryAccent,
                                modifier = Modifier.width(175.dp),
                                onClick = { viewModel.selectScreen(AppScreen.PROMPT_MCP_STUDIO) }
                            )
                        }
                        item {
                            QuickNavTile(
                                title = if (isPersian) "پردازش موازی" else "Live Flow",
                                subtitle = if (isPersian) "۶ متخصص همزمان" else "6 Async Agents",
                                accent = VoidemPrimaryAccent,
                                modifier = Modifier.width(175.dp),
                                onClick = { viewModel.selectScreen(AppScreen.ORCHESTRATION) }
                            )
                        }
                    }
                }
            }
            } // end showExpandedQuickHub

            // Wave 14: Collapsible Live AI Image Studio Card (auto-shows when active/generating/result ready)
            item(key = "home_wave14_ai_image_studio") {
                val showStudio = isAiImageStudioExpanded ||
                    aiImageStudioState.isGenerating ||
                    aiImageStudioState.latestImage != null ||
                    !aiImageStudioState.errorMessage.isNullOrBlank()
                androidx.compose.animation.AnimatedVisibility(
                    visible = showStudio,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Wave14AiImageStudioCard(
                        studioState = aiImageStudioState,
                        pendingConsoleImage = pendingConsoleImage,
                        isPersian = isPersian,
                        onPromptChange = { viewModel.updateAiImagePrompt(it) },
                        onSelectAspectRatio = { viewModel.selectAiImageAspectRatio(it) },
                        onGenerate = { viewModel.generateOrEditAiImage(context = context, useAttachedPhotoForEdit = false) },
                        onEditAttachedPhoto = { viewModel.generateOrEditAiImage(context = context, useAttachedPhotoForEdit = true) },
                        onCancel = { viewModel.cancelAiImageGeneration() },
                        onShareImage = { rec -> viewModel.shareGeneratedImage(context, rec) },
                        onAttachForEdit = { rec -> viewModel.attachGeneratedImageToConsoleForEdit(rec) },
                        onSelectHistoryRecord = { },
                        onDismissError = { viewModel.clearAiImageError() }
                    )
                }
            }

            // Conversational AI Assistant Stream + Live Gemini Badge + Chat Management Bar
            item(key = "home_chat_management_toolbar") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_chat_toolbar"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "گفتگوی دستیار" else "Assistant Chat",
                                    color = VoidemPrimaryText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                VoidemBadge(
                                    text = if (isPersian) "${state.consoleMessages.size} پیام" else "${state.consoleMessages.size} msgs",
                                    color = VoidemPrimaryAccent
                                )
                            }
                            LiveGeminiBadge(
                                isPersian = isPersian,
                                isStreaming = state.isConsoleStreaming,
                                usedFallback = livePipelineState.lastAiUsedFallback,
                                testTag = "console_live_gemini_badge"
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    isChatSearchVisible = !isChatSearchVisible
                                    if (!isChatSearchVisible) chatSearchQuery = ""
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .testTag("home_chat_search_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isChatSearchVisible) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = if (isPersian) "جستجو در پیام‌های گفتگو" else "Search chat messages",
                                    tint = if (isChatSearchVisible) VoidemPrimaryAccent else VoidemSecondaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    viewModel.exportConsoleThreadDocument(
                                        context = context,
                                        format = DocumentExportFormat.PDF
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .testTag("console_export_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = if (isPersian) "خروجی PDF گفتگو" else "Export chat as PDF",
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    viewModel.exportConsoleThreadDocument(
                                        context = context,
                                        format = DocumentExportFormat.MARKDOWN
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .testTag("console_export_md_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = if (isPersian) "خروجی Markdown گفتگو" else "Export chat as Markdown",
                                    tint = VoidemNeonCyan,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.archiveConsoleConversationToVault() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .testTag("home_chat_archive_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Archive,
                                    contentDescription = if (isPersian) "آرشیو کل گفتگو در خزانه دانش" else "Archive conversation to Knowledge Vault",
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    chatSearchQuery = ""
                                    viewModel.clearConsoleConversation()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .testTag("home_chat_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = if (isPersian) "پاک‌سازی تاریخچه گفتگو" else "Clear chat history",
                                    tint = VoidemSecondaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Multi-Thread Chat Switcher & Wave 20 Folder/Pin Filter Strip (Modularized)
                    val chatFolders by viewModel.chatThreadFolders.collectAsStateWithLifecycle()
                    val selectedFolderFilter by viewModel.selectedChatFolderFilter.collectAsStateWithLifecycle()
                    val folderPinnedOnly by viewModel.chatPinnedOnlyFilter.collectAsStateWithLifecycle()
                    val folderSearchQuery by viewModel.chatThreadSearchQuery.collectAsStateWithLifecycle()
                    val isFoldersDialogOpen by viewModel.isChatFoldersDialogOpen.collectAsStateWithLifecycle()
                    val showArchivedThreads by viewModel.showArchivedThreadsFilter.collectAsStateWithLifecycle()
                    val displayedThreads = if (selectedFolderFilter == "ALL") {
                        state.chatThreads
                    } else {
                        state.chatThreads.filter { it.folder.equals(selectedFolderFilter, ignoreCase = true) }
                    }

                    NexusConsoleThreadBarSection(
                        threads = displayedThreads,
                        activeThreadId = state.activeChatThreadId,
                        pinnedMessagesCount = pinnedMessagesCount,
                        pinnedOnlyFilter = pinnedOnlyFilter,
                        selectedFolderFilter = selectedFolderFilter,
                        isPersian = isPersian,
                        isDarkTheme = state.isDarkTheme,
                        onCreateThread = {
                            pinnedOnlyFilter = false
                            chatSearchQuery = ""
                            viewModel.createChatThread()
                        },
                        onSelectThread = { threadId ->
                            pinnedOnlyFilter = false
                            viewModel.selectChatThread(threadId)
                        },
                        onTogglePinnedFilter = { pinnedOnlyFilter = !pinnedOnlyFilter },
                        onOpenFoldersDialog = { viewModel.openChatFoldersDialog() },
                        onRenameActiveThread = { thread ->
                            editingThreadId = thread.id
                            editThreadTitle = thread.title
                        },
                        onDeleteActiveThread = { thread ->
                            viewModel.deleteChatThread(thread.id)
                        }
                    )

                    if (isFoldersDialogOpen) {
                        com.example.ui.components.Wave20ChatThreadFoldersDialog(
                            threads = state.chatThreads,
                            activeThreadId = state.activeChatThreadId,
                            folders = chatFolders,
                            selectedFolder = selectedFolderFilter,
                            pinnedOnly = folderPinnedOnly,
                            searchQuery = folderSearchQuery,
                            isPersian = isPersian,
                            onSelectFolderFilter = { viewModel.setChatFolderFilter(it) },
                            onTogglePinnedOnly = { viewModel.setChatPinnedFilter(it) },
                            onSearchQueryChange = { viewModel.setChatThreadSearchQuery(it) },
                            onCreateFolder = { viewModel.createChatThreadFolder(it) },
                            onAssignThreadFolder = { id, folder -> viewModel.assignThreadToFolder(id, folder) },
                            onTogglePinThread = { id -> viewModel.togglePinChatThread(id) },
                            onSelectThread = { id -> viewModel.selectChatThread(id) },
                            onDismiss = { viewModel.closeChatFoldersDialog() },
                            showArchived = showArchivedThreads,
                            onToggleShowArchived = { viewModel.setShowArchivedThreads(it) },
                            onRenameThread = { id, title -> viewModel.renameChatThread(id, title) },
                            onSetThreadColor = { id, tag -> viewModel.setThreadColorTag(id, tag) },
                            onBulkArchiveThreads = { ids -> viewModel.archiveThreads(ids) },
                            onRestoreArchivedThread = { id -> viewModel.restoreArchivedThread(id) }
                        )
                    }

                    AnimatedVisibility(
                        visible = isChatSearchVisible,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = VoidemSurface,
                            border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = if (isPersian) "آیکون جستجو" else "Search icon",
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                BasicTextField(
                                    value = chatSearchQuery,
                                    onValueChange = { chatSearchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontFamily = AppFontFamily
                                    ),
                                    cursorBrush = SolidColor(VoidemPrimaryAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 10.dp)
                                        .testTag("home_chat_search_input"),
                                    decorationBox = { inner ->
                                        if (chatSearchQuery.isEmpty()) {
                                            Text(
                                                text = if (isPersian) "جستجو در پیام‌های گفتگو..." else "Search chat messages...",
                                                color = VoidemMutedText,
                                                fontSize = 13.sp,
                                                fontFamily = AppFontFamily
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (chatSearchQuery.isNotEmpty()) {
                                    Text(
                                        text = if (isPersian) "${filteredConsoleMessages.size} نتیجه" else "${filteredConsoleMessages.size}",
                                        color = VoidemMutedText,
                                        fontSize = 11.sp,
                                        fontFamily = AppFontFamily
                                    )
                                    IconButton(
                                        onClick = { chatSearchQuery = "" },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = if (isPersian) "پاک کردن جستجو" else "Clear search",
                                            tint = VoidemSecondaryText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live Gemini Real Error Banner (Zero Silent Fallback)
                    AnimatedVisibility(
                        visible = state.consoleStreamError != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("console_stream_error_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = if (isPersian) "خطای اتصال Gemini" else "Gemini connection error",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = state.consoleStreamError.orEmpty(),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.clearConsoleStreamError() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("console_dismiss_error_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = if (isPersian) "بستن پیام خطا" else "Dismiss error",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.retryLastConsoleDirective() },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("console_retry_stream_button"),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = if (isPersian) "تلاش مجدد" else "Retry",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isPersian) "تلاش مجدد با Gemini زنده" else "Retry Live Gemini",
                                            color = MaterialTheme.colorScheme.error,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (filteredConsoleMessages.isEmpty() && (chatSearchQuery.isNotBlank() || pinnedOnlyFilter)) {
                item(key = "home_chat_search_empty") {
                    VoidemEmptyState(
                        icon = if (pinnedOnlyFilter) Icons.Default.PushPin else Icons.Default.Search,
                        title = if (pinnedOnlyFilter) {
                            if (isPersian) "هنوز پیامی در این رشته پین نشده است" else "No pinned messages in this thread"
                        } else {
                            if (isPersian) "پیامی با این عبارت پیدا نشد" else "No matching messages"
                        },
                        subtitle = if (pinnedOnlyFilter) {
                            if (isPersian) "روی دکمه پین هر پیام بزنید تا پیام‌های کلیدی همیشه در دسترس باشند." else "Tap Pin on any message to keep key takeaways handy."
                        } else {
                            if (isPersian) "عبارت دیگری جستجو کنید یا فیلتر را پاک کنید." else "Try another keyword or clear the search filter."
                        },
                        actionButtonText = if (isPersian) "نمایش همه پیام‌ها" else "Show all messages",
                        onActionClick = {
                            chatSearchQuery = ""
                            pinnedOnlyFilter = false
                        }
                    )
                }
            }

            items(filteredConsoleMessages, key = { it.id }) { msg ->
                NexusConsoleMessageCard(
                    msg = msg,
                    isPersian = isPersian,
                    isPro = isPro,
                    context = context,
                    clipboard = clipboard,
                    viewModel = viewModel,
                    onStartEditMessage = { selectedMsg ->
                        editingMessageId = selectedMsg.id
                        editingMessageText = selectedMsg.content
                    },
                    isCompactDensity = spacing.isCompact
                )
            }
        }

            androidx.compose.animation.AnimatedVisibility(
                visible = showJumpToBottom,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Surface(
                    onClick = {
                        consoleScope.launch {
                            val lastIndex = (consoleListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                            consoleListState.animateScrollToItem(lastIndex)
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("console_jump_to_latest_button"),
                    shape = RoundedCornerShape(22.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f)),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isPersian) "پرش به آخرین پیام" else "Jump to latest message",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isPersian) "آخرین پیام" else "Latest",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Zero-Permission Voice & Photo Picker Launchers
        val speechLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val spoken = if (result.resultCode == Activity.RESULT_OK) {
                result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            } else null
            val finalTranscript = spoken?.trim().orEmpty()
            if (finalTranscript.isNotEmpty()) {
                commandInput = finalTranscript
                viewModel.attachMultimodalVoiceOrMediaDirective(
                    typeBadge = "VOICE_STT",
                    label = if (isPersian) "فرمان صوتی" else "Voice Directive",
                    contentPreview = finalTranscript
                )
            } else if (result.resultCode == Activity.RESULT_OK) {
                viewModel.notifyBanner(
                    if (isPersian) "متنی از صدای شما شناسایی نشد." else "No speech was recognized."
                )
            }
        }

        val mediaPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                viewModel.attachConsolePhotoFromUri(context, uri)
            }
        }

        val documentPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                viewModel.attachConsoleDocumentFromUri(context, uri)
            }
        }

        val audioPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                viewModel.attachConsoleAudioFromUri(context, uri)
            }
        }

        val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                if (pendingMicActionForMemo) {
                    pendingMicActionForMemo = false
                    viewModel.startVoiceMemoRecording(context)
                } else {
                    viewModel.startContinuousVoiceLoop()
                }
            } else {
                pendingMicActionForMemo = false
            }
        }

        // Modularized Expandable "+" Tools Tray
        NexusConsoleComposerToolsTray(
            visible = isComposerToolsExpanded,
            isPersian = isPersian,
            isDarkTheme = state.isDarkTheme,
            isTtsSpeaking = state.isTtsSpeaking,
            hasPendingDocument = pendingConsoleDocument != null,
            hasPendingAudio = pendingConsoleAudio != null,
            isAudioRecording = audioRecorderState.isRecording,
            isAiImageStudioExpanded = isAiImageStudioExpanded,
            activeCommandRoute = state.activeCommandRoute,
            quickDirectives = quickDirectives,
            onAttachPhoto = {
                runCatching {
                    mediaPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                isComposerToolsExpanded = false
            },
            onToggleReadAloud = {
                viewModel.toggleTtsReadAloud(
                    state.councilUnifiedVerdict.ifBlank { state.lastStatusBanner }
                )
                isComposerToolsExpanded = false
            },
            onAttachDocument = {
                runCatching {
                    documentPickerLauncher.launch(
                        arrayOf(
                            "application/pdf",
                            "text/*",
                            "application/json",
                            "application/xml"
                        )
                    )
                }
                isComposerToolsExpanded = false
            },
            onToggleImageStudio = {
                isAiImageStudioExpanded = !isAiImageStudioExpanded
                isComposerToolsExpanded = false
            },
            onToggleVoiceMemo = {
                if (audioRecorderState.isRecording) {
                    viewModel.stopVoiceMemoRecording()
                } else {
                    val hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMicPermission) {
                        viewModel.startVoiceMemoRecording(context)
                    } else {
                        pendingMicActionForMemo = true
                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
                isComposerToolsExpanded = false
            },
            onAttachAudio = {
                runCatching {
                    audioPickerLauncher.launch(arrayOf("audio/*"))
                }
                isComposerToolsExpanded = false
            },
            onSelectCommandRoute = { route ->
                viewModel.selectCommandDispatchRoute(route)
                isComposerToolsExpanded = false
            },
            onSelectQuickDirective = { preset ->
                commandInput = preset
                isComposerToolsExpanded = false
            },
            onOpenLiveCamera = {
                isLiveCameraOpen = true
                isComposerToolsExpanded = false
            }
        )

        val liveCameraAnalyzing by viewModel.liveCameraAnalyzing.collectAsStateWithLifecycle()
        if (isLiveCameraOpen) {
            com.example.ui.components.Wave18LiveCameraModal(
                isPersian = isPersian,
                isDarkTheme = state.isDarkTheme,
                isAnalyzing = liveCameraAnalyzing,
                isVoiceLoopActive = continuousVoiceState.isActive,
                onDismiss = { isLiveCameraOpen = false },
                onCaptureFrame = { bitmap, prompt, analyzeNow ->
                    viewModel.handleLiveCameraCapture(bitmap, prompt, analyzeNow)
                },
                onFallbackPickPhoto = {
                    runCatching {
                        mediaPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                },
                onToggleVoiceLoop = {
                    if (continuousVoiceState.isActive) {
                        viewModel.stopContinuousVoiceLoop()
                    } else {
                        val hasMic = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            viewModel.startContinuousVoiceLoop()
                        } else {
                            pendingMicActionForMemo = false
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = state.isTtsSpeaking,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VoidemSuccess.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("console_live_tts_strip")
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isPersian) "قرائت صوتی فعال" else "Voice playback active",
                        tint = VoidemSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) {
                                "قرائت صوتی زنده (${state.ttsActiveLocaleTag})"
                            } else {
                                "Speaking Live (${state.ttsActiveLocaleTag})"
                            },
                            color = VoidemSuccess,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        if (state.ttsSpokenPreview.isNotBlank()) {
                            Text(
                                text = state.ttsSpokenPreview,
                                color = VoidemPrimaryText,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.stopTtsReadAloud() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("stop_tts_pill_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = if (isPersian) "توقف قرائت صوتی" else "Stop voice playback",
                            tint = VoidemSuccess,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (state.multimodalAttachments.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                items(state.multimodalAttachments, key = { it.id }) { att ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.clearMultimodalAttachments() },
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated
                    ) {
                        Text(
                            text = "${att.label} ×",
                            color = VoidemPrimaryAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Live Artemis Status Bar (visible inside Console when Artemis is active or awaiting approval)
        AnimatedVisibility(
            visible = artemisState.phase.isActive,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val isWaiting = artemisState.phase == ArtemisSessionPhase.AWAITING_APPROVAL
            val stripColor = if (isWaiting) VoidemWarning else VoidemNeonCyan
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = stripColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, stripColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clickable { viewModel.selectScreen(AppScreen.ARTEMIS_AGENT) }
                    .testTag("console_live_artemis_strip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = null,
                        tint = stripColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) {
                                "آرتمیس: ${artemisState.phase.titleFa} (گام ${artemisState.currentStep}/${artemisState.maxSteps})"
                            } else {
                                "Artemis: ${artemisState.phase.titleEn} (Step ${artemisState.currentStep}/${artemisState.maxSteps})"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artemisState.goal.take(70),
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = { viewModel.stopArtemisMission() },
                        modifier = Modifier.testTag("console_artemis_stop_btn")
                    ) {
                        Text(
                            text = if (isPersian) "توقف" else "Stop",
                            color = VoidemDanger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }

        // Wave 17: Interactive Floating Slash-Command Autocomplete Menu
        ConsoleSlashCommandPalettePopup(
            commandInput = commandInput,
            isPersian = isPersian,
            isDarkTheme = state.isDarkTheme,
            onSelectCommand = { selectedCmd ->
                if (selectedCmd.executesImmediately) {
                    viewModel.dispatchRoutedCentralCommand(selectedCmd.command)
                    commandInput = ""
                } else {
                    if (selectedCmd.command == "/web") {
                        viewModel.setWebSearchMode(true)
                    }
                    commandInput = selectedCmd.insertText
                }
            }
        )

        // Wave 13, 14 & 15: Photo, PDF/Code, Voice Memo/Audio & Continuous Voice Loop Strips
        ConsolePendingPhotoPreviewStrip(
            pendingImage = pendingConsoleImage,
            isPersian = isPersian,
            onClear = { viewModel.clearPendingConsoleImage() }
        )

        ConsolePendingDocumentPreviewStrip(
            pendingDocument = pendingConsoleDocument,
            isPersian = isPersian,
            onQuickPromptSelect = { preset ->
                commandInput = preset
            },
            onClear = { viewModel.clearPendingConsoleDocument() }
        )

        ConsolePendingAudioAndRecorderStrip(
            recorderState = audioRecorderState,
            pendingAudio = pendingConsoleAudio,
            isPersian = isPersian,
            onStopRecording = { viewModel.stopVoiceMemoRecording() },
            onCancelRecording = { viewModel.cancelVoiceMemoRecording() },
            onClearPendingAudio = { viewModel.clearPendingConsoleAudio() },
            modifier = Modifier.padding(bottom = 6.dp)
        )

        ConsoleContinuousVoiceLoopStrip(
            voiceState = continuousVoiceState,
            isPersian = isPersian,
            onStop = { viewModel.stopContinuousVoiceLoop() }
        )

        // ─── 3. SINGLE-ROW PILL COMPOSER WITH LIVE WEB SEARCH, PHOTO, AUDIO & STREAMING CONTROLS ───
        NexusConsoleComposerBarSection(
            commandInput = commandInput,
            onCommandInputChange = { commandInput = it },
            isPersian = isPersian,
            isDarkTheme = state.isDarkTheme,
            isComposerToolsExpanded = isComposerToolsExpanded,
            isWebSearchEnabled = isWebSearchEnabled,
            isContinuousVoiceActive = continuousVoiceState.isActive,
            isConsoleStreaming = state.isConsoleStreaming,
            pendingConsoleImage = pendingConsoleImage,
            pendingConsoleDocument = pendingConsoleDocument,
            pendingConsoleAudio = pendingConsoleAudio,
            onToggleComposerTools = { isComposerToolsExpanded = !isComposerToolsExpanded },
            onToggleWebSearch = { viewModel.toggleWebSearchMode() },
            onToggleContinuousVoice = {
                if (continuousVoiceState.isActive) {
                    viewModel.stopContinuousVoiceLoop()
                } else {
                    val hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMicPermission) {
                        viewModel.startContinuousVoiceLoop()
                    } else {
                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onLaunchVoiceStt = {
                runCatching {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isPersian) "fa-IR" else "en-US")
                    }
                    speechLauncher.launch(intent)
                }.onFailure { err ->
                    android.util.Log.w("DevenVoiceStt", "Speech recognition unavailable", err)
                    viewModel.notifyBanner(
                        if (isPersian) {
                            "سرویس تشخیص گفتار روی این دستگاه در دسترس نیست."
                        } else {
                            "Speech recognition service is unavailable on this device."
                        }
                    )
                }
            },
            onCancelStream = { viewModel.cancelConsoleStream() },
            onSend = {
                if ((pendingConsoleImage != null || pendingConsoleDocument != null || pendingConsoleAudio != null) && commandInput.isBlank()) {
                    viewModel.sendConsoleDirective("")
                } else {
                    val toSend = commandInput.ifBlank { quickDirectives.firstOrNull().orEmpty() }
                    if (toSend.isNotBlank()) {
                        viewModel.dispatchRoutedCentralCommand(toSend)
                    }
                }
                commandInput = ""
                isComposerToolsExpanded = false
            }
        )
    }
}
