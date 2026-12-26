package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.artemis.ArtemisActionPlanner
import com.example.artemis.ArtemisDeviceController
import com.example.artemis.ArtemisMissionPreset
import com.example.artemis.ArtemisOriginSource
import com.example.artemis.ArtemisSessionState
import com.example.automation.TeachModeAppSignature
import com.example.cloud.CloudSharedSkill
import com.example.cloud.CloudSyncStateSnapshot
import com.example.cloud.DevenLiveIntelligenceGateway
import com.example.cloud.GeminiInferenceUiState
import com.example.cloud.GeminiReasoningMode
import com.example.data.DevenPersistenceManager
import com.example.data.UserAppPreferences
import com.example.mcp.McpTransportClient
import com.example.models.AppConnectionProtocol
import com.example.models.AppScreen
import com.example.models.BiDirectionalReturnPayload
import com.example.models.CommandDispatchRoute
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.CouncilDeliberationMode
import com.example.models.CouncilExecutionMethod
import com.example.models.DirectAppInjectionLogEntry
import com.example.models.ExecutableWorkflowNode
import com.example.models.ExternalAgentTarget
import com.example.models.InstalledAiAppProfile
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.MobileAppControlMacro
import com.example.models.ObservabilityEventCategory
import com.example.models.ObsidianVaultNote
import com.example.models.RoundtableSessionState
import com.example.models.SharedChannel
import com.example.models.SpatialPlaceMode
import com.example.models.SteroidsAppControlScenario
import com.example.models.SteroidsCompactedCapsule
import com.example.models.SteroidsExecutionControlState
import com.example.models.SteroidsLiveAutomationCycleReport
import com.example.models.SteroidsMcpToolCall
import com.example.models.SteroidsMobilePowerProfile
import com.example.models.SteroidsNativeGestureType
import com.example.models.SteroidsSelfHealingReport
import com.example.models.SteroidsSubAgentWorker
import com.example.models.SteroidsSwarmRelayReport
import com.example.models.TaskPriority
import com.example.models.UnifiedLivePipelineState
import com.example.models.UnifiedOmniSyncReport
import com.example.models.VaultNoteTemplateType
import com.example.models.WorkflowExecutionPolicyMode
import com.example.models.WorkflowNodeCategory
import com.example.models.WorkspaceProject
import com.example.cloud.GeminiAudioAnalysisGateway
import com.example.cloud.GeminiImageGeneratorGateway
import com.example.cloud.GeminiWave18Gateway
import com.example.cloud.GeminiWave19Gateway
import com.example.models.DisplayDensityMode
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.HistoryArchiveCategory
import com.example.models.HistoryArchiveEntry
import com.example.models.PrEngineeringSuiteUiState
import com.example.models.PrFileAiQaState
import com.example.models.QuickCaptureMode
import com.example.models.TaskReminderEntry
import com.example.models.TaskReminderRepeat
import com.example.models.VaultEnrichmentUiState
import com.example.models.WeeklyProductivityUiState
import com.example.models.WorkflowDebuggerUiState
import com.example.models.WorkflowNodeDebugTrace
import com.example.models.CombinedReportConfig
import com.example.models.CompletedFocusRecord
import com.example.models.DualDiffResult
import com.example.models.FocusSessionMode
import com.example.models.FocusSessionState
import com.example.models.VaultNoteVersionSnapshot
import com.example.models.WorkflowPriorityRule
import com.example.models.WorkflowRuleAction
import com.example.models.WorkflowRuleTrigger
import com.example.cloud.GeminiWave21BriefingGateway
import com.example.models.DailyBriefingUiState
import com.example.models.ThreadColorTag
import com.example.models.QuickTaskConversionRequest
import com.example.models.QuickTaskConversionSource
import com.example.models.ProjectTask
import com.example.models.SafetyCheckpointRecord
import com.example.cloud.GeminiPrDiffReviewerGateway
import com.example.cloud.GeminiSprintPlannerGateway
import com.example.cloud.GeminiTextToSkillGateway
import com.example.cloud.KnowledgeGraphAutoLinkerGateway
import com.example.models.AiImageAspectRatioOption
import com.example.models.AiImageStudioState
import com.example.models.AiResponseStyle
import com.example.models.AiSprintPlannerUiState
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.models.ProjectStarterTemplate
import com.example.models.AudioRecorderState
import com.example.models.CompiledPromptArtifact
import com.example.models.ContinuousVoiceLoopState
import com.example.models.DocumentExportUiState
import com.example.models.GeneratedAiImageRecord
import com.example.models.GitHubCodeExplorerState
import com.example.models.GitHubFileNode
import com.example.models.GitHubInboxState
import com.example.models.GitHubLiveInboxItem
import com.example.models.GitHubWriteOpsState
import com.example.models.KnowledgeGraphAutoLinkState
import com.example.models.LiveForgeStudioState
import com.example.models.PendingConsoleAudio
import com.example.models.PendingConsoleDocument
import com.example.models.PendingConsoleImage
import com.example.models.TaskKanbanStage
import com.example.models.TextToSkillBuilderState
import com.example.nativeops.DevenTtsSpeaker
import com.example.nativeops.DocumentExportFormat
import com.example.nativeops.NightlyMaintenanceUiState
import com.example.nativeops.VaultZipOperationReport
import com.example.nativeops.VoiceCopilotUiState
import com.example.nativeops.VoiceMemoRecorderController
import com.example.network.GitHubRepoInspectorClient
import com.example.skills.LiveNodeStatus
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillAppEventType
import com.example.skills.SkillBackgroundRunLog
import com.example.skills.SkillBranchCondition
import com.example.skills.SkillCategory
import com.example.skills.SkillChainExecutionReport
import com.example.skills.SkillChainWorkflow
import com.example.skills.SkillExecutionRunReport
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillStepActionType
import com.example.skills.SkillSynthesisUiState
import com.example.skills.SkillTemplatePreset
import com.example.skills.SkillTriggerMode
import com.example.skills.SkillTriggerSchedule
import com.example.skills.VisionAnalysisUiState
import com.example.ui.components.TelemetryHistorySample
import com.example.ui.theme.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.example.models.DevenDateFormats
import java.util.Date

@Immutable
data class UnifiedHealthSummary(
    val coherencePercent: Int = 98,
    val alignedSubsystems: Int = 10,
    val totalSubsystems: Int = 10,
    val isCloudSignedIn: Boolean = false,
    val cloudStatusBadge: String = "LOCAL_ONLY",
    val cloudStatusLabelFa: String = "حالت محلی",
    val cloudStatusLabelEn: String = "Local Only",
    val recordedSkillsCount: Int = 0,
    val activeSchedulesCount: Int = 0,
    val skillChainsCount: Int = 0,
    val obsidianNotesCount: Int = 0,
    val todayDigestExists: Boolean = false,
    val sqliteLatencyMicros: Long = 140L,
    val cacheHitRatioPercent: Int = 94,
    val sha256ShortHex: String = "000000",
    val batteryPercent: Int = 100
)

@Immutable
data class HomeQuickSummary(
    val activeProjectId: String = "",
    val activeProjectName: String = "DEVEN",
    val completedTasksCount: Int = 0,
    val totalTasksCount: Int = 0,
    val topPinnedSkillId: String = "",
    val topPinnedSkillTitleFa: String = "",
    val topPinnedSkillTitleEn: String = "",
    val enabledWatchersCount: Int = 0,
    val totalNotesCount: Int = 0,
    val backupCount: Int = 0
)

/**
 * Root MVVM state holder for DEVEN Command OS.
 *
 * Domain responsibilities are cleanly modularized into focused internal coordinators:
 * - [MainInitialStateFactory]: Initial workspace bootstrap & derived summary projections.
 * - [MainCouncilAndVaultCoordinator]: Multi-app Council, Teach Mode, Prompt Forge, MCP Conduit & Vault.
 * - [MainConsoleAndProjectsCoordinator]: Chat threads, slash commands, Orchestration streams, Projects & Channels.
 * - [MainWorkflowAndGovernanceCoordinator]: Executable Node-Graph, Sequential Autopilot & EVN Governance.
 * - [MainAdvancedEnginesCoordinator]: Terminal, FTS4, GitHub, Benchmarks, Sandbox, Security & Integrity.
 * - [MainSteroidsCoordinator]: Mobile-AI-On-Steroids autonomous cycles, gestures, macros & Omni-Sync.
 * - [MainCloudAndBackupCoordinator]: Firebase AI Logic, Firestore Cloud Sync, Voice Copilot, ZIP & WorkManager.
 * - [MainSkillStudioCoordinator]: Record Skill Studio, Schedules, Chains, Vision & Cross-System Relays.
 */
class MainViewModel : ViewModel() {

    internal val timeFormat = DevenDateFormats.time
    internal val vmScope get() = viewModelScope

    internal val _uiState = MutableStateFlow(MainInitialStateFactory.createInitialState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    internal val _hasCompletedOnboarding = MutableStateFlow(false)
    val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

    internal val councilAndVaultCoordinator = MainCouncilAndVaultCoordinator(this)
    internal val consoleAndProjectsCoordinator = MainConsoleAndProjectsCoordinator(this)
    internal val workflowAndGovernanceCoordinator = MainWorkflowAndGovernanceCoordinator(this)
    internal val advancedEnginesCoordinator = MainAdvancedEnginesCoordinator(this)
    internal val steroidsCoordinator = MainSteroidsCoordinator(this)
    internal val cloudAndBackupCoordinator = MainCloudAndBackupCoordinator(this)
    internal val skillStudioCoordinator = MainSkillStudioCoordinator(this)
    internal val artemisCoordinator = MainArtemisCoordinator(this)
    internal val livePipelineCoordinator = MainLivePipelineCoordinator(this)
    internal val wave13Coordinator = MainWave13MultimodalAndLiveCoordinator(this)
    internal val wave14Coordinator = MainWave14MultimodalAndDevCoordinator(this)
    internal val wave15Coordinator = MainWave15WebAudioDevCoordinator(this)
    internal val wave17Coordinator = MainWave17ProductivityCoordinator(this)
    internal val wave18Coordinator = MainWave18DevAndMultimodalCoordinator(this)
    internal val wave19Coordinator = MainWave19StabilityAndIntegrationCoordinator(this)
    internal val wave20Coordinator = MainWave20IntelligenceAndFlowCoordinator(this)
    internal val wave21Coordinator = MainWave21PolishAndBriefingCoordinator(this)
    internal val wave22Coordinator = MainWave22OrchestrationPolishCoordinator(this)

    // Unified Artemis Autonomous OS-Control Agent StateFlow
    val artemisState: StateFlow<ArtemisSessionState> get() = artemisCoordinator.state
    val artemisMissionPresets: List<ArtemisMissionPreset> get() = artemisCoordinator.missionPresets

    // Unified Live Pipeline & Cross-Subsystem Intelligence StateFlow
    val livePipelineState: StateFlow<UnifiedLivePipelineState> get() = livePipelineCoordinator.pipelineState

    // Wave 13 Multimodal Console, Continuous Voice Loop, Live GitHub Code Explorer, Live Forge & Document Export StateFlows
    val pendingConsoleImage: StateFlow<PendingConsoleImage?> get() = wave13Coordinator.pendingConsoleImage
    val continuousVoiceLoopState: StateFlow<ContinuousVoiceLoopState> get() = wave13Coordinator.continuousVoiceLoopState
    val githubExplorerState: StateFlow<GitHubCodeExplorerState> get() = wave13Coordinator.githubExplorerState
    val liveForgeState: StateFlow<LiveForgeStudioState> get() = wave13Coordinator.liveForgeState
    val documentExportState: StateFlow<DocumentExportUiState> get() = wave13Coordinator.documentExportState

    // Wave 14 Document Multimodal, Live AI Image Studio, Live GitHub Issues/PRs & AI Knowledge Graph StateFlows
    val pendingConsoleDocument: StateFlow<PendingConsoleDocument?> get() = wave14Coordinator.pendingConsoleDocument
    val aiImageStudioState: StateFlow<AiImageStudioState> get() = wave14Coordinator.aiImageStudioState
    val githubWriteOpsState: StateFlow<GitHubWriteOpsState> get() = wave14Coordinator.githubWriteOpsState
    val knowledgeGraphAutoLinkState: StateFlow<KnowledgeGraphAutoLinkState> get() = wave14Coordinator.knowledgeGraphAutoLinkState

    // Wave 15 Live Web Search, Voice Memo Audio Analysis, GitHub PR/Issue Inbox & Text-to-Skill AI Builder StateFlows
    val isWebSearchEnabled: StateFlow<Boolean> get() = wave15Coordinator.isWebSearchEnabled
    val pendingConsoleAudio: StateFlow<PendingConsoleAudio?> get() = wave15Coordinator.pendingConsoleAudio
    val audioRecorderState: StateFlow<AudioRecorderState> get() = wave15Coordinator.audioRecorderState
    val githubInboxState: StateFlow<GitHubInboxState> get() = wave15Coordinator.githubInboxState
    val textToSkillState: StateFlow<TextToSkillBuilderState> get() = wave15Coordinator.textToSkillState

    // Wave 17 AI Sprint Planner StateFlow
    val aiSprintPlannerState: StateFlow<AiSprintPlannerUiState> get() = wave17Coordinator.aiSprintPlannerState

    // Wave 18 Live Camera, PR Diff Q&A, Node Debugger, Weekly Productivity & Quick Capture StateFlows
    val prFileAiQaState: StateFlow<PrFileAiQaState> get() = wave18Coordinator.prFileAiQaState
    val workflowDebuggerState: StateFlow<WorkflowDebuggerUiState> get() = wave18Coordinator.workflowDebuggerState
    val weeklyProductivityState: StateFlow<WeeklyProductivityUiState> get() = wave18Coordinator.weeklyProductivityState
    val quickCaptureMode: StateFlow<QuickCaptureMode> get() = wave18Coordinator.quickCaptureMode
    val liveCameraAnalyzing: StateFlow<Boolean> get() = wave18Coordinator.liveCameraAnalyzing

    // Wave 19 History Archive, PR Tests/Security, Vault AI Enrichment, Task Reminders & Compact Density StateFlows
    val historyArchive: StateFlow<List<HistoryArchiveEntry>> get() = wave19Coordinator.historyArchive
    val prEngineeringState: StateFlow<PrEngineeringSuiteUiState> get() = wave19Coordinator.prEngineeringState
    val vaultEnrichmentState: StateFlow<VaultEnrichmentUiState> get() = wave19Coordinator.vaultEnrichmentState
    val taskReminders: StateFlow<List<TaskReminderEntry>> get() = wave19Coordinator.taskReminders
    val displayDensityMode: StateFlow<DisplayDensityMode> get() = wave19Coordinator.displayDensityMode

    // Wave 20 Focus Timer, Combined Exporter, Dual Diff, Priority Rules & Thread Folders StateFlows
    val focusSession: StateFlow<FocusSessionState> get() = wave20Coordinator.focusSession
    val completedFocusHistory: StateFlow<List<CompletedFocusRecord>> get() = wave20Coordinator.completedFocusHistory
    val isCombinedReportDialogOpen: StateFlow<Boolean> get() = wave20Coordinator.isCombinedReportDialogOpen
    val vaultNoteVersions: StateFlow<List<VaultNoteVersionSnapshot>> get() = wave20Coordinator.vaultNoteVersions
    val activeDualDiff: StateFlow<DualDiffResult?> get() = wave20Coordinator.activeDualDiff
    val workflowPriorityRules: StateFlow<List<WorkflowPriorityRule>> get() = wave20Coordinator.workflowPriorityRules
    val chatThreadFolders: StateFlow<List<String>> get() = wave20Coordinator.chatThreadFolders
    val selectedChatFolderFilter: StateFlow<String> get() = wave20Coordinator.selectedChatFolderFilter
    val chatPinnedOnlyFilter: StateFlow<Boolean> get() = wave20Coordinator.chatPinnedOnlyFilter
    val chatThreadSearchQuery: StateFlow<String> get() = wave20Coordinator.chatThreadSearchQuery
    val isChatFoldersDialogOpen: StateFlow<Boolean> get() = wave20Coordinator.isChatFoldersDialogOpen

    // Wave 21 Daily Briefing & Thread Archive StateFlows
    val dailyBriefingState: StateFlow<DailyBriefingUiState> get() = wave21Coordinator.dailyBriefingState
    val showArchivedThreadsFilter: StateFlow<Boolean> get() = wave21Coordinator.showArchivedThreadsFilter

    // Wave 22 Automatic Safety Checkpoints & Quick Task Converter StateFlows
    val safetyCheckpoints: StateFlow<List<SafetyCheckpointRecord>> get() = wave22Coordinator.safetyCheckpoints
    val quickConvertRequest: StateFlow<QuickTaskConversionRequest?> get() = wave22Coordinator.quickConvertRequest

    // Delegated StateFlows (Cloud, Gemini, Voice, Backup, Maintenance, Telemetry)
    val geminiState: StateFlow<GeminiInferenceUiState> get() = cloudAndBackupCoordinator.geminiState
    val cloudSyncState: StateFlow<CloudSyncStateSnapshot> get() = cloudAndBackupCoordinator.cloudSyncState
    val voiceCopilotState: StateFlow<VoiceCopilotUiState> get() = cloudAndBackupCoordinator.voiceCopilotState
    val zipBackupReport: StateFlow<VaultZipOperationReport> get() = cloudAndBackupCoordinator.zipBackupReport
    val nightlyMaintenanceState: StateFlow<NightlyMaintenanceUiState> get() = cloudAndBackupCoordinator.nightlyMaintenanceState
    val telemetryHistory: StateFlow<List<TelemetryHistorySample>> get() = cloudAndBackupCoordinator.telemetryHistory

    // Delegated StateFlows (Skill Recorder Studio, Schedules, Chains & Vision)
    val recordedSkills: StateFlow<List<RecordedSkill>> get() = skillStudioCoordinator.recordedSkills
    val isSkillRecordingActive: StateFlow<Boolean> get() = skillStudioCoordinator.isSkillRecordingActive
    val draftSkillSteps: StateFlow<List<RecordedSkillStep>> get() = skillStudioCoordinator.draftSkillSteps
    val draftSkillParameters: StateFlow<List<SkillParameterSpec>> get() = skillStudioCoordinator.draftSkillParameters
    val skillSynthesisState: StateFlow<SkillSynthesisUiState> get() = skillStudioCoordinator.skillSynthesisState
    val latestSkillRunReport: StateFlow<SkillExecutionRunReport?> get() = skillStudioCoordinator.latestSkillRunReport
    val skillTriggerSchedules: StateFlow<List<SkillTriggerSchedule>> get() = skillStudioCoordinator.skillTriggerSchedules
    val skillBackgroundRunLogs: StateFlow<List<SkillBackgroundRunLog>> get() = skillStudioCoordinator.skillBackgroundRunLogs
    val skillChains: StateFlow<List<SkillChainWorkflow>> get() = skillStudioCoordinator.skillChains
    val latestChainRunReport: StateFlow<SkillChainExecutionReport?> get() = skillStudioCoordinator.latestChainRunReport
    val liveChainNodeStatuses: StateFlow<Map<String, LiveNodeStatus>> get() = skillStudioCoordinator.liveChainNodeStatuses
    val liveSkillStepStatuses: StateFlow<Map<String, LiveNodeStatus>> get() = skillStudioCoordinator.liveSkillStepStatuses
    val visionAnalysisState: StateFlow<VisionAnalysisUiState> get() = skillStudioCoordinator.visionAnalysisState
    val cloudSharedSkills: StateFlow<List<CloudSharedSkill>> get() = skillStudioCoordinator.cloudSharedSkills
    val templatePresets: StateFlow<List<SkillTemplatePreset>> get() = skillStudioCoordinator.templatePresets

    internal val _unifiedHealthSummary = MutableStateFlow(
        MainInitialStateFactory.buildUnifiedHealthSummary(
            state = _uiState.value,
            skills = skillStudioCoordinator._recordedSkills.value,
            schedules = skillStudioCoordinator._skillTriggerSchedules.value,
            cloud = cloudAndBackupCoordinator._cloudSyncState.value,
            chains = skillStudioCoordinator._skillChains.value
        )
    )
    val unifiedHealthSummary: StateFlow<UnifiedHealthSummary> = _unifiedHealthSummary.asStateFlow()

    internal val _homeQuickSummary = MutableStateFlow(
        MainInitialStateFactory.buildHomeQuickSummary(
            state = _uiState.value,
            skills = skillStudioCoordinator._recordedSkills.value
        )
    )
    val homeQuickSummary: StateFlow<HomeQuickSummary> = _homeQuickSummary.asStateFlow()

    internal val _persistenceHealth = MutableStateFlow(wave17Coordinator.getPersistenceHealthSnapshot())

    /**
     * Live persistence health stream reacting directly to [com.example.data.DevenPersistenceManager.healthRevision],
     * [com.example.core.UnifiedAgentRuntime.snapshotHealthRevision], and active language changes.
     */
    val persistenceHealth: StateFlow<PersistenceHealthSnapshot> = _persistenceHealth.asStateFlow()

    // 4-Phase AI Roundtable Deliberation Dashboard Coordinator
    internal val roundtableCoordinator = RoundtableDeliberationCoordinator(
        scope = viewModelScope,
        phaseExecutor = { topic, phase, seatedAgents, priorPhases, isPersian ->
            cloudAndBackupCoordinator.geminiLiveAiService.deliberateRoundtablePhase(
                topic = topic,
                phase = phase,
                seatedAgents = seatedAgents,
                priorPhases = priorPhases,
                isPersian = isPersian
            )
        },
        isPersianProvider = { _uiState.value.isPersian },
        onSaveToVault = { title, markdown ->
            saveGeminiOutputToObsidian(title, markdown)
        },
        onAddTasks = { nextSteps ->
            nextSteps.take(5).forEach { step ->
                promoteGeminiTaskToActiveProject(step)
            }
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "${nextSteps.take(5).size} گام اجرایی از اجماع میزگرد به پروژه فعال اضافه شد."
                    } else {
                        "Added ${nextSteps.take(5).size} action items from roundtable consensus to active project."
                    }
                )
            }
        },
        onStatusBanner = { message ->
            _uiState.update { it.copy(lastStatusBanner = message) }
        },
        initialHistory = DevenPersistenceManager.loadSavedRoundtableHistory(),
        onHistoryChanged = { history ->
            persistOnIo { DevenPersistenceManager.saveRoundtableHistory(history) }
        }
    )

    val roundtableState: StateFlow<RoundtableSessionState> = roundtableCoordinator.state

    init {
        bootstrapInitialStateAndObservers()
        MainUnifiedRuntimeBinder.bind(this)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // NAVIGATION, THEME, PREFERENCES & SHARED INTERNAL HELPERS
    // ═══════════════════════════════════════════════════════════════════════

    fun selectScreen(screen: AppScreen) {
        val mappedMode = when (screen) {
            AppScreen.NEXUS_CONSOLE, AppScreen.HELP_GUIDE_CENTER -> SpatialPlaceMode.SANCTUM_IDLE
            AppScreen.ARTEMIS_AGENT -> SpatialPlaceMode.OBSERVATORY_MATRIX
            AppScreen.ORCHESTRATION, AppScreen.AI_COUNCIL, AppScreen.ROUNDTABLE_DASHBOARD, AppScreen.CHANNELS -> SpatialPlaceMode.OBSERVATORY_MATRIX
            AppScreen.PROMPT_MCP_STUDIO -> SpatialPlaceMode.FORGE_SYNTHESIS
            AppScreen.OBSIDIAN_NOTEBOOK_VAULT, AppScreen.MEMORY -> SpatialPlaceMode.ARCHIVE_CONSTELLATION
            AppScreen.PROJECTS, AppScreen.WORKFLOWS, AppScreen.SUBSYSTEMS, AppScreen.MOBILE_AI_ON_STEROIDS -> SpatialPlaceMode.CONDUIT_MCP_PULSE
            AppScreen.SKILL_RECORDER -> SpatialPlaceMode.FORGE_SYNTHESIS
        }
        _uiState.update {
            it.copy(
                currentScreen = screen,
                spatialMode = mappedMode,
                lastStatusBanner = ""
            )
        }
    }

    fun setForgeOrConduitMode(isConduit: Boolean) {
        _uiState.update {
            it.copy(
                spatialMode = if (isConduit) SpatialPlaceMode.CONDUIT_MCP_PULSE else SpatialPlaceMode.FORGE_SYNTHESIS
            )
        }
    }

    fun cycleSpatialPlaceMode() {
        _uiState.update { current ->
            val modes = SpatialPlaceMode.entries
            val nextIdx = (modes.indexOf(current.spatialMode) + 1) % modes.size
            val nextMode = modes[nextIdx]
            current.copy(
                spatialMode = nextMode,
                lastStatusBanner = if (current.isPersian) {
                    "مکان فضایی به «${nextMode.titleFa}» تغییر یافت (${nextMode.frequencyHz})"
                } else {
                    "Spatial place shifted to '${nextMode.titleEn}' (${nextMode.frequencyHz})"
                }
            )
        }
    }

    fun toggleAtmosphereParticles() {
        _uiState.update { current ->
            val next = !current.atmosphereParticlesEnabled
            current.copy(
                atmosphereParticlesEnabled = next,
                lastStatusBanner = if (current.isPersian) {
                    if (next) "موتور ذرات واکنش‌گرا و میدان عصبی فعال شد." else "موتور ذرات پس‌زمینه غیرفعال شد."
                } else {
                    if (next) "Reactive particle & neural field engine enabled." else "Background particle field paused."
                }
            )
        }
    }

    fun notifyBanner(message: String) {
        _uiState.update { it.copy(lastStatusBanner = message) }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val serialPersistDispatcher = Dispatchers.IO.limitedParallelism(1)

    internal fun persistOnIo(block: () -> Unit) {
        viewModelScope.launch(serialPersistDispatcher) {
            runCatching(block)
        }
    }

    internal fun cancelAllActiveJobs() {
        councilAndVaultCoordinator.cancelJobs()
        consoleAndProjectsCoordinator.cancelJobs()
        workflowAndGovernanceCoordinator.cancelJobs()
    }

    internal fun syncMessagesIntoThreads(
        threads: List<ConsoleChatThread>,
        activeThreadId: String,
        messages: List<ConsoleMessage>,
        isPersian: Boolean
    ): Pair<List<ConsoleChatThread>, String> =
        consoleAndProjectsCoordinator.syncMessagesIntoThreads(threads, activeThreadId, messages, isPersian)

    internal fun recordTelemetrySampleSnapshot(state: MainUiState) =
        cloudAndBackupCoordinator.recordTelemetrySampleSnapshot(state)

    fun completeOnboarding() {
        _hasCompletedOnboarding.value = true
        persistCurrentUserPreferences(_uiState.value)
    }

    fun reopenOnboarding() {
        _hasCompletedOnboarding.value = false
    }

    internal fun persistCurrentUserPreferences(state: MainUiState = _uiState.value) {
        DevenPersistenceManager.saveUserPreferences(
            UserAppPreferences(
                isDarkTheme = state.isDarkTheme,
                isPersian = state.isPersian,
                isAdvancedProMode = L.isAdvancedProMode,
                activeCommandRouteName = state.activeCommandRoute.name,
                activeProjectId = state.activeProjectId,
                hasCompletedOnboarding = _hasCompletedOnboarding.value,
                aiResponseStyleName = state.aiResponseStyle.name,
                isDeveloperDiagnosticsEnabled = state.isDeveloperDiagnosticsEnabled,
                accessibilityDisclosureAccepted = state.accessibilityDisclosureAccepted
            )
        )
    }

    fun setAiResponseStyle(style: AiResponseStyle) {
        _uiState.update { current ->
            val updated = current.copy(
                aiResponseStyle = style,
                lastStatusBanner = if (current.isPersian) {
                    "لحن پاسخ هوش مصنوعی روی «${style.titleFa}» تنظیم شد."
                } else {
                    "AI response tone set to '${style.titleEn}'."
                }
            )
            persistCurrentUserPreferences(updated)
            updated
        }
    }

    fun toggleLanguage() {
        _uiState.update { current ->
            val nextPersian = !current.isPersian
            L.isPersian = nextPersian
            val updated = current.copy(isPersian = nextPersian)
            persistCurrentUserPreferences(updated)
            updated
        }
    }

    fun toggleThemeMode(forceDark: Boolean? = null) {
        _uiState.update { current ->
            val nextDark = forceDark ?: !current.isDarkTheme
            L.isDarkTheme = nextDark
            val updated = current.copy(
                isDarkTheme = nextDark,
                lastStatusBanner = if (current.isPersian) {
                    if (nextDark) "تم تیره زغالی مات فعال شد." else "تم روشن تمیز فعال شد."
                } else {
                    if (nextDark) "Matte Charcoal Dark theme enabled." else "Clean Paper Light theme enabled."
                }
            )
            persistCurrentUserPreferences(updated)
            updated
        }
    }

    fun toggleAdvancedProMode(forcePro: Boolean? = null) {
        val nextPro = forcePro ?: !L.isAdvancedProMode
        L.isAdvancedProMode = nextPro
        persistCurrentUserPreferences(_uiState.value)
        _uiState.update { current ->
            current.copy(
                lastStatusBanner = if (current.isPersian) {
                    if (nextPro) "حالت پیشرفته فعال شد." else "حالت خلوت و ساده فعال شد."
                } else {
                    if (nextPro) "Advanced Pro Mode enabled." else "Clean Simple Mode enabled."
                }
            )
        }
    }

    fun toggleDeveloperDiagnostics(forceEnabled: Boolean? = null) {
        _uiState.update { current ->
            val nextEnabled = forceEnabled ?: !current.isDeveloperDiagnosticsEnabled
            val updated = current.copy(
                isDeveloperDiagnosticsEnabled = nextEnabled,
                lastStatusBanner = if (current.isPersian) {
                    if (nextEnabled) "ابزارهای تشخیصی و تست توسعه‌دهنده نمایش داده می‌شوند." else "ابزارهای تشخیصی و تست توسعه‌دهنده پنهان شدند."
                } else {
                    if (nextEnabled) "Developer diagnostics & test tools enabled." else "Developer diagnostics & test tools hidden."
                }
            )
            persistCurrentUserPreferences(updated)
            updated
        }
    }

    fun markAccessibilityDisclosureAccepted() {
        _uiState.update { current ->
            val updated = current.copy(accessibilityDisclosureAccepted = true)
            persistCurrentUserPreferences(updated)
            updated
        }
    }

    fun shareTextToSystemApps(context: Context, title: String, content: String) {
        if (content.isBlank()) return
        DevenPersistenceManager.shareTextArtifact(context, title, content)
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "آماده اشتراک‌گذاری «${title.take(36)}» در اپ‌های گوشی."
                } else {
                    "Sharing '${title.take(36)}' via Android share sheet."
                }
            )
        }
    }

    fun refreshDerivedSummaries() {
        _unifiedHealthSummary.value = MainInitialStateFactory.buildUnifiedHealthSummary(
            state = _uiState.value,
            skills = skillStudioCoordinator._recordedSkills.value,
            schedules = skillStudioCoordinator._skillTriggerSchedules.value,
            cloud = cloudAndBackupCoordinator._cloudSyncState.value,
            chains = skillStudioCoordinator._skillChains.value
        )
        _homeQuickSummary.value = MainInitialStateFactory.buildHomeQuickSummary(
            state = _uiState.value,
            skills = skillStudioCoordinator._recordedSkills.value
        )
    }

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: COUNCIL, TEACH MODE, PROMPT FORGE, MCP CONDUIT & OBSIDIAN VAULT
    // ═══════════════════════════════════════════════════════════════════════

    fun refreshAccessibilityAndInstalledAppsStatus() = councilAndVaultCoordinator.refreshAccessibilityAndInstalledAppsStatus()
    fun selectCouncilDeliberationMode(mode: CouncilDeliberationMode) = councilAndVaultCoordinator.selectCouncilDeliberationMode(mode)
    fun selectCouncilExecutionMethod(method: CouncilExecutionMethod) = councilAndVaultCoordinator.selectCouncilExecutionMethod(method)
    fun cyclePhaseAssignedApp(phaseNumber: Int) = councilAndVaultCoordinator.cyclePhaseAssignedApp(phaseNumber)
    fun executeMultiAppCouncilDeliberation(rawTopic: String) = councilAndVaultCoordinator.executeMultiAppCouncilDeliberation(rawTopic)
    fun launchAppForCouncilPhase(context: Context, phaseNumber: Int) = councilAndVaultCoordinator.launchAppForCouncilPhase(context, phaseNumber)
    fun ingestClipboardResponseIntoCouncil() = councilAndVaultCoordinator.ingestClipboardResponseIntoCouncil()
    fun toggleAiAppInCouncil(appId: String) = councilAndVaultCoordinator.toggleAiAppInCouncil(appId)
    fun cycleAiAppSpecialistRole(appId: String) = councilAndVaultCoordinator.cycleAiAppSpecialistRole(appId)
    fun setKimiUseInternationalDomain(useInternational: Boolean) = councilAndVaultCoordinator.setKimiUseInternationalDomain(useInternational)
    fun launchSingleAiAppFromFleet(context: Context, appId: String) = councilAndVaultCoordinator.launchSingleAiAppFromFleet(context, appId)
    fun registerCustomInstalledAiApp(name: String, packageName: String, webUrl: String) = councilAndVaultCoordinator.registerCustomInstalledAiApp(name, packageName, webUrl)
    fun selectAppForTeachMode(appId: String) = councilAndVaultCoordinator.selectAppForTeachMode(appId)
    fun saveTeachModeSelectorsForApp(appId: String, inputSelector: String, sendSelector: String, responseSelector: String, busyIndicator: String) =
        councilAndVaultCoordinator.saveTeachModeSelectorsForApp(appId, inputSelector, sendSelector, responseSelector, busyIndicator)
    fun commitTeachModeRegistrySignature(signature: TeachModeAppSignature) = councilAndVaultCoordinator.commitTeachModeRegistrySignature(signature)
    fun resetTeachModeRegistrySignature(appId: String) = councilAndVaultCoordinator.resetTeachModeRegistrySignature(appId)
    fun resetAllTeachModeRegistrySignatures() = councilAndVaultCoordinator.resetAllTeachModeRegistrySignatures()
    fun runSixStageAutomationSimulationTest() = councilAndVaultCoordinator.runSixStageAutomationSimulationTest()
    fun captureLiveWindowInspectorDump() = councilAndVaultCoordinator.captureLiveWindowInspectorDump()
    fun selectExternalAgentTarget(target: ExternalAgentTarget) = councilAndVaultCoordinator.selectExternalAgentTarget(target)
    fun toggleMemoryContextInjection(memoryId: String) = councilAndVaultCoordinator.toggleMemoryContextInjection(memoryId)
    fun compileNewPromptArtifact(directive: String) = councilAndVaultCoordinator.compileNewPromptArtifact(directive)
    fun selectPromptArtifact(promptId: String) = councilAndVaultCoordinator.selectPromptArtifact(promptId)
    fun exportPromptToObsidianVault(promptId: String) = councilAndVaultCoordinator.exportPromptToObsidianVault(promptId)
    fun selectMcpServer(serverId: String) = councilAndVaultCoordinator.selectMcpServer(serverId)
    fun toggleMcpServerConnection(serverId: String) = councilAndVaultCoordinator.toggleMcpServerConnection(serverId)
    fun invokeMcpToolRpc(serverId: String, toolName: String, samplePayload: String, correlationId: String? = null) = councilAndVaultCoordinator.invokeMcpToolRpc(serverId, toolName, samplePayload, correlationId)
    fun registerCustomMcpServer(name: String, endpoint: String) = councilAndVaultCoordinator.registerCustomMcpServer(name, endpoint)
    fun selectObsidianNote(noteId: String) = councilAndVaultCoordinator.selectObsidianNote(noteId)
    fun addCustomObsidianNote(title: String, body: String, rawTags: String) = councilAndVaultCoordinator.addCustomObsidianNote(title, body, rawTags)
    fun updateObsidianNote(noteId: String, newTitle: String, newBody: String, rawTags: String) = councilAndVaultCoordinator.updateObsidianNote(noteId, newTitle, newBody, rawTags)
    fun deleteObsidianNote(noteId: String) = councilAndVaultCoordinator.deleteObsidianNote(noteId)
    fun compileFreshNotebookLmBundle() = councilAndVaultCoordinator.compileFreshNotebookLmBundle()
    fun syncAllHybridStorageTiers() = councilAndVaultCoordinator.syncAllHybridStorageTiers()

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: CONSOLE, CHAT THREADS, ORCHESTRATION, PROJECTS & CHANNELS
    // ═══════════════════════════════════════════════════════════════════════

    fun createChatThread(title: String = ""): ConsoleChatThread = consoleAndProjectsCoordinator.createChatThread(title)
    fun selectChatThread(threadId: String) = consoleAndProjectsCoordinator.selectChatThread(threadId)
    fun renameChatThread(threadId: String, newTitle: String) = consoleAndProjectsCoordinator.renameChatThread(threadId, newTitle)
    fun deleteChatThread(threadId: String): Boolean = consoleAndProjectsCoordinator.deleteChatThread(threadId)
    fun togglePinConsoleMessage(messageId: String) = consoleAndProjectsCoordinator.togglePinConsoleMessage(messageId)
    fun launchRoundtableWithTopic(rawTopic: String) = consoleAndProjectsCoordinator.launchRoundtableWithTopic(rawTopic)
    fun createTaskFromText(rawText: String, priority: TaskPriority = TaskPriority.MEDIUM) = consoleAndProjectsCoordinator.createTaskFromText(rawText, priority)
    fun createObsidianNoteFromTemplate(template: VaultNoteTemplateType, customTitle: String = ""): ObsidianVaultNote =
        consoleAndProjectsCoordinator.createObsidianNoteFromTemplate(template, customTitle)
    internal var consoleAiStreamerForTest: (
        (
            userMessage: String,
            recentHistory: List<Pair<Boolean, String>>,
            workspaceContext: String,
            isPersian: Boolean
        ) -> kotlinx.coroutines.flow.Flow<com.example.cloud.ConsoleChatStreamEvent>
    )? = null

    internal var consoleMultimodalStreamerForTest: (
        (
            userMessage: String,
            bitmap: android.graphics.Bitmap,
            recentHistory: List<Pair<Boolean, String>>,
            workspaceContext: String,
            isPersian: Boolean
        ) -> kotlinx.coroutines.flow.Flow<com.example.cloud.ConsoleChatStreamEvent>
    )? = null

    internal var consoleDocumentStreamerForTest: (
        (
            userMessage: String,
            document: PendingConsoleDocument,
            recentHistory: List<Pair<Boolean, String>>,
            workspaceContext: String,
            isPersian: Boolean
        ) -> kotlinx.coroutines.flow.Flow<com.example.cloud.ConsoleChatStreamEvent>
    )? = null

    fun tryExecuteConsoleSlashCommand(rawInput: String): Boolean = consoleAndProjectsCoordinator.tryExecuteConsoleSlashCommand(rawInput)
    fun sendConsoleDirective(promptText: String) = consoleAndProjectsCoordinator.sendConsoleDirective(promptText)
    fun cancelConsoleStream() = consoleAndProjectsCoordinator.cancelConsoleStream()
    fun retryLastConsoleDirective() = consoleAndProjectsCoordinator.retryLastConsoleDirective()
    fun clearConsoleStreamError() = consoleAndProjectsCoordinator.clearConsoleStreamError()
    fun saveConsoleMessageToObsidianVault(message: ConsoleMessage) = consoleAndProjectsCoordinator.saveConsoleMessageToObsidianVault(message)
    fun archiveConsoleConversationToVault(): ObsidianVaultNote? = consoleAndProjectsCoordinator.archiveConsoleConversationToVault()
    fun clearConsoleConversation() = consoleAndProjectsCoordinator.clearConsoleConversation()
    fun triggerOrchestrationTest(promptToRun: String) = consoleAndProjectsCoordinator.triggerOrchestrationTest(promptToRun)
    fun pauseAllStreams() = consoleAndProjectsCoordinator.pauseAllStreams()
    fun resumeAllStreams() = consoleAndProjectsCoordinator.resumeAllStreams()
    fun cancelAllStreams() = consoleAndProjectsCoordinator.cancelAllStreams()
    fun resetOrchestrationMatrix() = consoleAndProjectsCoordinator.resetOrchestrationMatrix()
    fun pauseTaskStream(streamId: String) = consoleAndProjectsCoordinator.pauseTaskStream(streamId)
    fun resumeTaskStream(streamId: String) = consoleAndProjectsCoordinator.resumeTaskStream(streamId)
    fun retryTaskStream(streamId: String) = consoleAndProjectsCoordinator.retryTaskStream(streamId)
    fun cancelTaskStream(streamId: String) = consoleAndProjectsCoordinator.cancelTaskStream(streamId)
    fun clearOrchestrationLogs() = consoleAndProjectsCoordinator.clearOrchestrationLogs()
    fun selectProject(projectId: String) = consoleAndProjectsCoordinator.selectProject(projectId)
    fun addProject(name: String, description: String) = consoleAndProjectsCoordinator.addProject(name, description)
    fun updateProject(projectId: String, newName: String, newDescription: String): Boolean = consoleAndProjectsCoordinator.updateProject(projectId, newName, newDescription)
    fun deleteProject(projectId: String): Boolean = consoleAndProjectsCoordinator.deleteProject(projectId)
    fun addTaskToActiveProject(title: String, priority: TaskPriority) = consoleAndProjectsCoordinator.addTaskToActiveProject(title, priority)
    fun toggleTaskCompletion(taskId: String) = consoleAndProjectsCoordinator.toggleTaskCompletion(taskId)
    fun updateTaskInActiveProject(taskId: String, newTitle: String, newPriority: TaskPriority, newCategory: String = "ARCH") =
        consoleAndProjectsCoordinator.updateTaskInActiveProject(taskId, newTitle, newPriority, newCategory)
    fun clearCompletedTasksInActiveProject(): Int = consoleAndProjectsCoordinator.clearCompletedTasksInActiveProject()
    fun deleteTaskFromActiveProject(taskId: String) = consoleAndProjectsCoordinator.deleteTaskFromActiveProject(taskId)
    fun sendChannelMessage(channelId: String, text: String) = consoleAndProjectsCoordinator.sendChannelMessage(channelId, text)
    fun runRoundtableDeliberation(channelId: String, topic: String = "") = consoleAndProjectsCoordinator.runRoundtableDeliberation(channelId, topic)
    fun addMemoryPack(title: String, summary: String, category: String) = consoleAndProjectsCoordinator.addMemoryPack(title, summary, category)
    fun deleteMemoryPack(memoryId: String) = consoleAndProjectsCoordinator.deleteMemoryPack(memoryId)
    fun runKernelDiagnostics() = consoleAndProjectsCoordinator.runKernelDiagnostics()
    fun selectChannel(channelId: String) = consoleAndProjectsCoordinator.selectChannel(channelId)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WORKFLOW NODE-GRAPH, AUTOPILOT & EVN GOVERNANCE
    // ═══════════════════════════════════════════════════════════════════════

    fun startExecutableNodeGraph() = workflowAndGovernanceCoordinator.startExecutableNodeGraph()
    fun approveHumanGateAndContinue(nodeId: String) = workflowAndGovernanceCoordinator.approveHumanGateAndContinue(nodeId)
    fun rejectHumanGateAndRetry(nodeId: String) = workflowAndGovernanceCoordinator.rejectHumanGateAndRetry(nodeId)
    fun addCustomWorkflowNode(title: String, target: String, category: WorkflowNodeCategory, requiresApproval: Boolean) =
        workflowAndGovernanceCoordinator.addCustomWorkflowNode(title, target, category, requiresApproval)
    fun toggleWorkflowNodeHumanGate(nodeId: String) = workflowAndGovernanceCoordinator.toggleWorkflowNodeHumanGate(nodeId)
    fun moveWorkflowNodeOrder(nodeId: String, moveUp: Boolean) = workflowAndGovernanceCoordinator.moveWorkflowNodeOrder(nodeId, moveUp)
    fun removeWorkflowNode(nodeId: String) = workflowAndGovernanceCoordinator.removeWorkflowNode(nodeId)
    fun startSequentialAppAutopilot(context: Context? = null) = workflowAndGovernanceCoordinator.startSequentialAppAutopilot(context)
    fun togglePauseSequentialAutopilot() = workflowAndGovernanceCoordinator.togglePauseSequentialAutopilot()
    fun skipCurrentAutopilotStep() = workflowAndGovernanceCoordinator.skipCurrentAutopilotStep()
    fun forceExtractCurrentAutopilotStep() = workflowAndGovernanceCoordinator.forceExtractCurrentAutopilotStep()
    fun cycleProviderExecutionContract(providerId: String) = workflowAndGovernanceCoordinator.cycleProviderExecutionContract(providerId)
    fun probeAiProviderHealth(providerId: String) = workflowAndGovernanceCoordinator.probeAiProviderHealth(providerId)
    fun probeAllAiProviders() = workflowAndGovernanceCoordinator.probeAllAiProviders()
    fun setObservabilityFilter(category: ObservabilityEventCategory) = workflowAndGovernanceCoordinator.setObservabilityFilter(category)
    fun recordObservabilityEvent(
        correlationId: String,
        category: ObservabilityEventCategory,
        workflowOrPhaseId: String,
        agentOrAppId: String,
        provider: String,
        operation: String,
        durationMs: Long,
        executionOrigin: String,
        resultState: String,
        confidencePercent: Int,
        rawDetail: String
    ) = workflowAndGovernanceCoordinator.recordObservabilityEvent(
        correlationId, category, workflowOrPhaseId, agentOrAppId, provider,
        operation, durationMs, executionOrigin, resultState, confidencePercent, rawDetail
    )
    fun compileCouncilFindingsIntoForgePrompt() = workflowAndGovernanceCoordinator.compileCouncilFindingsIntoForgePrompt()
    fun toggleMemoryDecisionLock(memoryId: String) = workflowAndGovernanceCoordinator.toggleMemoryDecisionLock(memoryId)
    fun cycleIntegrationConnectorState(connectorId: String) = workflowAndGovernanceCoordinator.cycleIntegrationConnectorState(connectorId)
    fun executeIntegrationConnectorAction(connectorId: String) = workflowAndGovernanceCoordinator.executeIntegrationConnectorAction(connectorId)
    fun startBackgroundThinkingJob(objective: String) = workflowAndGovernanceCoordinator.startBackgroundThinkingJob(objective)
    fun approveBackgroundThinkingProposal(jobId: String) = workflowAndGovernanceCoordinator.approveBackgroundThinkingProposal(jobId)
    fun cancelBackgroundThinkingJob(jobId: String) = workflowAndGovernanceCoordinator.cancelBackgroundThinkingJob(jobId)
    fun issueScopedAgentToken(agentName: String, channelId: String = _uiState.value.activeChannelId) =
        workflowAndGovernanceCoordinator.issueScopedAgentToken(agentName, channelId)
    fun revokeScopedAgentToken(grantId: String) = workflowAndGovernanceCoordinator.revokeScopedAgentToken(grantId)
    fun postScopedExternalAgentMessage(
        grantId: String,
        content: String,
        idempotencyKey: String = "idem_${System.currentTimeMillis()}"
    ): Boolean = workflowAndGovernanceCoordinator.postScopedExternalAgentMessage(grantId, content, idempotencyKey)
    fun updateContextSelectionBudget(newBudgetLimit: Int) = workflowAndGovernanceCoordinator.updateContextSelectionBudget(newBudgetLimit)
    fun updateContextSelectionQuery(query: String) = workflowAndGovernanceCoordinator.updateContextSelectionQuery(query)
    fun cycleMemoryEpistemicLevel(memoryId: String) = workflowAndGovernanceCoordinator.cycleMemoryEpistemicLevel(memoryId)
    fun cycleSpecialistAssignedProvider(specialistId: String) = workflowAndGovernanceCoordinator.cycleSpecialistAssignedProvider(specialistId)
    fun forceSingleProviderModeForDisclosureTest() = workflowAndGovernanceCoordinator.forceSingleProviderModeForDisclosureTest()
    fun updateBoundedCouncilMaxRounds(maxRounds: Int) = workflowAndGovernanceCoordinator.updateBoundedCouncilMaxRounds(maxRounds)
    fun advanceBoundedCouncilDebateRound() = workflowAndGovernanceCoordinator.advanceBoundedCouncilDebateRound()
    fun simulateVersionDriftOnTeachSelector(appId: String) = workflowAndGovernanceCoordinator.simulateVersionDriftOnTeachSelector(appId)
    fun recalibrateStaleTeachSelector(appId: String) = workflowAndGovernanceCoordinator.recalibrateStaleTeachSelector(appId)
    fun selectWorkflowExecutionPolicy(policy: WorkflowExecutionPolicyMode) = workflowAndGovernanceCoordinator.selectWorkflowExecutionPolicy(policy)
    fun toggleObsidianNoteOverwriteAuthorization(noteId: String) = workflowAndGovernanceCoordinator.toggleObsidianNoteOverwriteAuthorization(noteId)
    fun syncMemoryToObsidianVaultNote(memoryId: String, forceAuthorizedOverwrite: Boolean = false): Boolean =
        workflowAndGovernanceCoordinator.syncMemoryToObsidianVaultNote(memoryId, forceAuthorizedOverwrite)
    fun exportNotebookLmHonestBundle() = workflowAndGovernanceCoordinator.exportNotebookLmHonestBundle()
    fun simulateValidatedAiRequestLifecycle(isNonIdempotentMutation: Boolean = false) =
        workflowAndGovernanceCoordinator.simulateValidatedAiRequestLifecycle(isNonIdempotentMutation)
    fun refreshEvn15PointAcceptanceMatrix() = workflowAndGovernanceCoordinator.refreshEvn15PointAcceptanceMatrix()
    fun selectCommandDispatchRoute(route: CommandDispatchRoute) = workflowAndGovernanceCoordinator.selectCommandDispatchRoute(route)
    fun dispatchRoutedCentralCommand(commandText: String) = workflowAndGovernanceCoordinator.dispatchRoutedCentralCommand(commandText)
    fun toggleProductivityOpWriteApproval(opId: String) = workflowAndGovernanceCoordinator.toggleProductivityOpWriteApproval(opId)
    fun executeScopedProductivityOperation(opId: String): Boolean = workflowAndGovernanceCoordinator.executeScopedProductivityOperation(opId)
    fun captureExecutionCheckpointSnapshot() = workflowAndGovernanceCoordinator.captureExecutionCheckpointSnapshot()
    fun refineActivePromptWithCouncilAndFacts(refinementFocus: String = "Enforce EVN 11-Section Spec & Council Provenance") =
        workflowAndGovernanceCoordinator.refineActivePromptWithCouncilAndFacts(refinementFocus)
    fun restorePromptRevisionSnapshot(revisionId: String): Boolean = workflowAndGovernanceCoordinator.restorePromptRevisionSnapshot(revisionId)
    fun saveCurrentNodeGraphAsPreset(customTitle: String = "") = workflowAndGovernanceCoordinator.saveCurrentNodeGraphAsPreset(customTitle)
    fun loadSavedWorkflowGraphPreset(snapshotId: String): Boolean = workflowAndGovernanceCoordinator.loadSavedWorkflowGraphPreset(snapshotId)
    fun simulateWorkflowNodeTransientFailureAndBoundedRetry(nodeId: String = "") =
        workflowAndGovernanceCoordinator.simulateWorkflowNodeTransientFailureAndBoundedRetry(nodeId)
    fun verifyDeviceStepOrMarkManualCheck(stepId: String) = workflowAndGovernanceCoordinator.verifyDeviceStepOrMarkManualCheck(stepId)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: ADVANCED ENGINES (TERMINAL, FTS4, GITHUB, SANDBOX, INTEGRITY)
    // ═══════════════════════════════════════════════════════════════════════

    fun executeWorkspaceTerminalCommand(rawCommand: String) = advancedEnginesCoordinator.executeWorkspaceTerminalCommand(rawCommand)
    fun updateWorkflowNodeDetails(nodeId: String, newTitle: String, newTarget: String, newCondition: String, newCategory: WorkflowNodeCategory? = null) =
        advancedEnginesCoordinator.updateWorkflowNodeDetails(nodeId, newTitle, newTarget, newCondition, newCategory)
    fun searchVaultFts(query: String, category: String = _uiState.value.ftsSearchCategory) = advancedEnginesCoordinator.searchVaultFts(query, category)
    fun linkTwoObsidianNotesBidirectionally(sourceNoteId: String, targetNoteId: String) =
        advancedEnginesCoordinator.linkTwoObsidianNotesBidirectionally(sourceNoteId, targetNoteId)
    fun exportFullWorkspaceZipAndReport() = advancedEnginesCoordinator.exportFullWorkspaceZipAndReport()
    fun refreshDeviceHardwareTelemetry() = advancedEnginesCoordinator.refreshDeviceHardwareTelemetry()
    fun inspectGitHubRepositoryLive(repoSlug: String, branch: String = "main") = advancedEnginesCoordinator.inspectGitHubRepositoryLive(repoSlug, branch)
    fun createGitHubBranchCommitOrPr(repoSlug: String, branchName: String, prTitle: String, commitMessage: String) =
        advancedEnginesCoordinator.createGitHubBranchCommitOrPr(repoSlug, branchName, prTitle, commitMessage)
    fun convertCouncilVerdictToProjectAction(actionType: String) = advancedEnginesCoordinator.convertCouncilVerdictToProjectAction(actionType)
    fun dispatchCustomDeepLinkIntent(context: Context?, uriString: String, sharePayload: String = "") =
        advancedEnginesCoordinator.dispatchCustomDeepLinkIntent(context, uriString, sharePayload)
    fun attachMultimodalVoiceOrMediaDirective(typeBadge: String, label: String, contentPreview: String) =
        advancedEnginesCoordinator.attachMultimodalVoiceOrMediaDirective(typeBadge, label, contentPreview)
    fun clearMultimodalAttachments() = advancedEnginesCoordinator.clearMultimodalAttachments()
    fun toggleTtsReadAloud(textToSpeak: String = "") = advancedEnginesCoordinator.toggleTtsReadAloud(textToSpeak)
    fun stopTtsReadAloud() = advancedEnginesCoordinator.stopTtsReadAloud()
    fun exportExecutivePdfAndHtmlReport() = advancedEnginesCoordinator.exportExecutivePdfAndHtmlReport()
    fun runChainedPromptWithCodeVerification(directive: String = "") = advancedEnginesCoordinator.runChainedPromptWithCodeVerification(directive)
    fun runChainedPromptWithLiveGemini(directive: String = "") = advancedEnginesCoordinator.runChainedPromptWithLiveGemini(directive)
    fun runMultiModelBenchmarkComparison(directive: String = "") = advancedEnginesCoordinator.runMultiModelBenchmarkComparison(directive)
    fun createEncryptedWorkspaceBackup(passphrase: String, label: String = "Manual AES-256-GCM Vault Snapshot") =
        advancedEnginesCoordinator.createEncryptedWorkspaceBackup(passphrase, label)
    fun verifyAndRestoreEncryptedBackup(backupId: String, passphrase: String) =
        advancedEnginesCoordinator.verifyAndRestoreEncryptedBackup(backupId, passphrase)
    fun toggleScheduledAutomationJob(jobId: String) = advancedEnginesCoordinator.toggleScheduledAutomationJob(jobId)
    fun triggerScheduledAutomationJobNow(jobId: String) = advancedEnginesCoordinator.triggerScheduledAutomationJobNow(jobId)
    fun addScheduledAutomationJob(title: String, cronExpression: String, targetSubsystem: String) =
        advancedEnginesCoordinator.addScheduledAutomationJob(title, cronExpression, targetSubsystem)
    fun runSeamlessEndToEndPipeline(directive: String = "") = advancedEnginesCoordinator.runSeamlessEndToEndPipeline(directive)
    fun runSeamlessEndToEndPipelineWithLiveGemini(directive: String = "") = advancedEnginesCoordinator.runSeamlessEndToEndPipelineWithLiveGemini(directive)
    fun runSelfHealingAndOptimizeWal() = advancedEnginesCoordinator.runSelfHealingAndOptimizeWal()
    fun rollbackToSafeRestorePoint() = advancedEnginesCoordinator.rollbackToSafeRestorePoint()
    fun computePromptOrCodeLiveDiff(leftTextOverride: String = "", rightTextOverride: String = "") =
        advancedEnginesCoordinator.computePromptOrCodeLiveDiff(leftTextOverride, rightTextOverride)
    fun toggleExecutiveReportPreview() = advancedEnginesCoordinator.toggleExecutiveReportPreview()
    fun updateCommandInput(input: String) = advancedEnginesCoordinator.updateCommandInput(input)
    fun updateSandboxScriptInput(script: String) = advancedEnginesCoordinator.updateSandboxScriptInput(script)
    fun runInAppCodeAndUnitTestSandbox(scriptOverride: String = "") = advancedEnginesCoordinator.runInAppCodeAndUnitTestSandbox(scriptOverride)
    fun runHybridSemanticSearchAndClustering(queryOverride: String = "") = advancedEnginesCoordinator.runHybridSemanticSearchAndClustering(queryOverride)
    fun runMcpAndCouncilStressSimulation(concurrency: Int = 36, totalRequests: Int = 180) =
        advancedEnginesCoordinator.runMcpAndCouncilStressSimulation(concurrency, totalRequests)
    fun runLiveSecurityAndPrivacyAudit(autoSanitize: Boolean = true) = advancedEnginesCoordinator.runLiveSecurityAndPrivacyAudit(autoSanitize)
    fun refreshSystemBottleneckAnalyzer() = advancedEnginesCoordinator.refreshSystemBottleneckAnalyzer()
    fun toggleFloatingCommandHud() = advancedEnginesCoordinator.toggleFloatingCommandHud()
    fun runSqliteDatabaseStudioAndExport() = advancedEnginesCoordinator.runSqliteDatabaseStudioAndExport()
    fun applyAutomatedRefactorPatch(patchId: String) = advancedEnginesCoordinator.applyAutomatedRefactorPatch(patchId)
    fun runCriticalPathAnalysisAndBalanceTasks() = advancedEnginesCoordinator.runCriticalPathAnalysisAndBalanceTasks()
    fun runMasterSystemHarmonizeAndVacuum() {
        runUnifiedTenSubsystemOmniSyncAndOptimize()
    }
    fun runWorkspaceSha256IntegrityAndOrphanResolver(autoResolve: Boolean = true) =
        advancedEnginesCoordinator.runWorkspaceSha256IntegrityAndOrphanResolver(autoResolve)
    fun setWorkspaceModuleCategoryFilter(category: String) = advancedEnginesCoordinator.setWorkspaceModuleCategoryFilter(category)
    fun toggleModuleSectionCollapsed(sectionId: String) = advancedEnginesCoordinator.toggleModuleSectionCollapsed(sectionId)
    fun expandOrCollapseAllModules(collapseAll: Boolean) = advancedEnginesCoordinator.expandOrCollapseAllModules(collapseAll)
    fun runMonteCarloProjectRiskSimulator(trials: Int = 1000) = advancedEnginesCoordinator.runMonteCarloProjectRiskSimulator(trials)
    fun validateMcpJsonSchemaContract(
        serverId: String = "mcp_obsidian",
        toolName: String = "upsert_obsidian_note",
        rawJsonPayload: String = """{"title": "Architecture Spec", "folder": "01_Graph", "tags": ["#deven", "#verified"]}"""
    ) = advancedEnginesCoordinator.validateMcpJsonSchemaContract(serverId, toolName, rawJsonPayload)
    fun compressActivePromptWithSemanticPreservation() = advancedEnginesCoordinator.compressActivePromptWithSemanticPreservation()
    fun captureTimeTravelCheckpoint(
        eventLabelFa: String = "ثبت دستی نقطه زمانی تصمیم و وضعیت سیستم",
        eventLabelEn: String = "Manual Decision & Workspace State Time-Point"
    ) = advancedEnginesCoordinator.captureTimeTravelCheckpoint(eventLabelFa, eventLabelEn)
    fun replayAndRestoreTimeTravelSnapshot(snapshotId: String): Boolean = advancedEnginesCoordinator.replayAndRestoreTimeTravelSnapshot(snapshotId)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: MOBILE AI ON STEROIDS & OMNI-SYNC
    // ═══════════════════════════════════════════════════════════════════════

    fun selectActiveAppConnectionProtocol(protocol: AppConnectionProtocol) = steroidsCoordinator.selectActiveAppConnectionProtocol(protocol)
    fun toggleDaisyChainAppSelection(appId: String) = steroidsCoordinator.toggleDaisyChainAppSelection(appId)
    fun dispatchDirectToMobileApp(
        appId: String,
        promptText: String = "",
        protocol: AppConnectionProtocol = _uiState.value.activeAppConnectionProtocol,
        context: Context? = null
    ): DirectAppInjectionLogEntry = steroidsCoordinator.dispatchDirectToMobileApp(appId, promptText, protocol, context)
    fun runMultiAppDaisyChainRelay(promptText: String = "", customAppIds: List<String> = emptyList(), context: Context? = null) =
        steroidsCoordinator.runMultiAppDaisyChainRelay(promptText, customAppIds, context)
    fun runMultiAppDaisyChainRelayWithLiveGemini(promptText: String = "", customAppIds: List<String> = emptyList(), context: Context? = null) =
        steroidsCoordinator.runMultiAppDaisyChainRelayWithLiveGemini(promptText, customAppIds, context)
    fun recordAndCreateAppControlMacro(
        name: String,
        targetAppId: String = _uiState.value.selectedTeachAppId,
        protocol: AppConnectionProtocol = _uiState.value.activeAppConnectionProtocol,
        customSteps: List<String> = emptyList()
    ): MobileAppControlMacro = steroidsCoordinator.recordAndCreateAppControlMacro(name, targetAppId, protocol, customSteps)
    fun executeAppControlMacro(macroId: String, promptOverride: String = "", context: Context? = null) =
        steroidsCoordinator.executeAppControlMacro(macroId, promptOverride, context)
    fun ingestBiDirectionalReturnPayload(
        sourceChannel: String = "AUTO_CLIPBOARD_BRIDGE",
        rawText: String = "",
        explicitAppId: String = ""
    ): BiDirectionalReturnPayload = steroidsCoordinator.ingestBiDirectionalReturnPayload(sourceChannel, rawText, explicitAppId)
    fun scanLiveUiTreeAndRegisterCustomApp(name: String, packageName: String, webUrl: String = ""): InstalledAiAppProfile =
        steroidsCoordinator.scanLiveUiTreeAndRegisterCustomApp(name, packageName, webUrl)
    fun updateSteroidsMasterGoal(newGoalTitle: String) = steroidsCoordinator.updateSteroidsMasterGoal(newGoalTitle)
    fun toggleSteroidsAutoResumeLoop() = steroidsCoordinator.toggleSteroidsAutoResumeLoop()
    fun toggleSteroidsFolderGrantEnabled(grantId: String) = steroidsCoordinator.toggleSteroidsFolderGrantEnabled(grantId)
    fun cycleSteroidsFolderPermissionLevel(grantId: String) = steroidsCoordinator.cycleSteroidsFolderPermissionLevel(grantId)
    fun dispatchSteroidsSubAgentWorker(workerId: String, customSubGoal: String = "", context: Context? = null): SteroidsSubAgentWorker? =
        steroidsCoordinator.dispatchSteroidsSubAgentWorker(workerId, customSubGoal, context)
    fun dispatchAllSteroidsSubAgentWorkersParallel(context: Context? = null) =
        steroidsCoordinator.dispatchAllSteroidsSubAgentWorkersParallel(context)
    fun parseAndRunSteroidsMcpToolCallFromAppResponse(
        rawAppOutput: String,
        originAppId: String = "app_claude",
        context: Context? = null
    ): SteroidsMcpToolCall = steroidsCoordinator.parseAndRunSteroidsMcpToolCallFromAppResponse(rawAppOutput, originAppId, context)
    fun approveOrRejectSteroidsDiffProposal(proposalId: String, approve: Boolean) =
        steroidsCoordinator.approveOrRejectSteroidsDiffProposal(proposalId, approve)
    fun runSteroidsCompactAndAutoResumeLoop(targetAppId: String = "app_chatgpt", context: Context? = null): SteroidsCompactedCapsule =
        steroidsCoordinator.runSteroidsCompactAndAutoResumeLoop(targetAppId, context)
    fun runSteroidsAutonomousSixStageCycle(
        targetAppId: String = "app_claude",
        customPromptOverride: String = "",
        context: Context? = null
    ): SteroidsLiveAutomationCycleReport = steroidsCoordinator.runSteroidsAutonomousSixStageCycle(targetAppId, customPromptOverride, context)
    fun runSteroidsAutonomousMultiAppSwarmRelay(
        customAppIds: List<String> = emptyList(),
        context: Context? = null
    ): SteroidsSwarmRelayReport = steroidsCoordinator.runSteroidsAutonomousMultiAppSwarmRelay(customAppIds, context)
    fun setSteroidsExecutionControlState(controlState: SteroidsExecutionControlState) =
        steroidsCoordinator.setSteroidsExecutionControlState(controlState)
    fun triggerSteroidsEmergencyKillSwitch() = steroidsCoordinator.triggerSteroidsEmergencyKillSwitch()
    fun stepForwardSteroidsTacticalStage(targetAppId: String = "app_claude", context: Context? = null): SteroidsLiveAutomationCycleReport =
        steroidsCoordinator.stepForwardSteroidsTacticalStage(targetAppId, context)
    fun selectSteroidsMobilePowerProfile(profile: SteroidsMobilePowerProfile) =
        steroidsCoordinator.selectSteroidsMobilePowerProfile(profile)
    fun toggleSteroidsSplitScreenMode() = steroidsCoordinator.toggleSteroidsSplitScreenMode()
    fun toggleSteroidsFloatingRemoteVisibility() = steroidsCoordinator.toggleSteroidsFloatingRemoteVisibility()
    fun executeSteroidsNativeMobileGesture(
        targetAppId: String = "app_claude",
        gestureType: SteroidsNativeGestureType,
        customPayload: String = "",
        context: Context? = null
    ): DirectAppInjectionLogEntry = steroidsCoordinator.executeSteroidsNativeMobileGesture(targetAppId, gestureType, customPayload, context)
    fun runSteroidsSelfHealingSelectorRepair(targetAppId: String = "app_claude"): SteroidsSelfHealingReport =
        steroidsCoordinator.runSteroidsSelfHealingSelectorRepair(targetAppId)
    fun enqueueSteroidsMobileCommand(
        targetAppId: String,
        commandTypeBadge: String,
        payload: String,
        priorityBadge: String = "HIGH"
    ) = steroidsCoordinator.enqueueSteroidsMobileCommand(targetAppId, commandTypeBadge, payload, priorityBadge)
    fun executeNextQueuedSteroidsCommand(context: Context? = null) = steroidsCoordinator.executeNextQueuedSteroidsCommand(context)
    fun runSteroidsMobileControlScenario(scenarioId: String, context: Context? = null): SteroidsAppControlScenario =
        steroidsCoordinator.runSteroidsMobileControlScenario(scenarioId, context)
    fun createCustomSteroidsControlScenario(
        title: String,
        targetAppId: String,
        useSplitScreen: Boolean,
        stepsCsv: String
    ): SteroidsAppControlScenario = steroidsCoordinator.createCustomSteroidsControlScenario(title, targetAppId, useSplitScreen, stepsCsv)
    fun runUnifiedTenSubsystemOmniSyncAndOptimize(context: Context? = null): UnifiedOmniSyncReport =
        steroidsCoordinator.runUnifiedTenSubsystemOmniSyncAndOptimize(context)
    fun runSteroidsLiveGeminiMasterCycle(customGoalOverride: String = "") =
        steroidsCoordinator.runSteroidsLiveGeminiMasterCycle(customGoalOverride)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: GEMINI LIVE AI, FIRESTORE CLOUD SYNC, VOICE, ZIP & WORKMANAGER
    // ═══════════════════════════════════════════════════════════════════════

    fun runLiveGeminiStream(mode: GeminiReasoningMode, directive: String) = cloudAndBackupCoordinator.runLiveGeminiStream(mode, directive)
    fun runLiveGeminiStructuredPlan(mode: GeminiReasoningMode, directive: String) = cloudAndBackupCoordinator.runLiveGeminiStructuredPlan(mode, directive)
    fun saveGeminiOutputToObsidian(title: String, markdownContent: String) = cloudAndBackupCoordinator.saveGeminiOutputToObsidian(title, markdownContent)
    fun promoteGeminiTaskToActiveProject(taskTitle: String) = cloudAndBackupCoordinator.promoteGeminiTaskToActiveProject(taskTitle)
    fun stopCloudSyncListeners() = cloudAndBackupCoordinator.stopCloudSyncListeners()
    fun onGoogleAuthUserChanged(context: Context, uid: String?, email: String?, displayName: String?) =
        cloudAndBackupCoordinator.onGoogleAuthUserChanged(context, uid, email, displayName)
    fun onCloudAuthError(message: String) = cloudAndBackupCoordinator.onCloudAuthError(message)
    fun pushWorkspaceToFirestoreCloud(context: Context) = cloudAndBackupCoordinator.pushWorkspaceToFirestoreCloud(context)
    fun updateVoiceCopilotState(next: VoiceCopilotUiState) = cloudAndBackupCoordinator.updateVoiceCopilotState(next)
    fun handleVoiceTranscriptCommand(transcript: String, context: Context? = null): String =
        cloudAndBackupCoordinator.handleVoiceTranscriptCommand(transcript, context)
    fun buildShareableWorkspaceMarkdown(): String = cloudAndBackupCoordinator.buildShareableWorkspaceMarkdown()
    fun exportVaultToZipUri(context: Context, uri: Uri) = cloudAndBackupCoordinator.exportVaultToZipUri(context, uri)
    fun importVaultFromZipUri(context: Context, uri: Uri) = cloudAndBackupCoordinator.importVaultFromZipUri(context, uri)
    fun loadNightlyWorkManagerState(context: Context) = cloudAndBackupCoordinator.loadNightlyWorkManagerState(context)
    fun toggleNightlyWorkManager(context: Context, enabled: Boolean) = cloudAndBackupCoordinator.toggleNightlyWorkManager(context, enabled)
    fun runNightlyWorkManagerNow(context: Context) = cloudAndBackupCoordinator.runNightlyWorkManagerNow(context)
    fun refreshAndroidHomeWidget(context: Context) = cloudAndBackupCoordinator.refreshAndroidHomeWidget(context)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: RECORD SKILL STUDIO, SCHEDULES, CHAINS, VISION & RELAYS
    // ═══════════════════════════════════════════════════════════════════════

    fun toggleSkillRecordingMode(forceActive: Boolean? = null, openStudio: Boolean = false) =
        skillStudioCoordinator.toggleSkillRecordingMode(forceActive, openStudio)
    fun addDraftSkillStep(
        actionType: SkillStepActionType,
        titleFa: String,
        titleEn: String,
        targetAppOrControl: String,
        payloadTemplate: String,
        requiresApproval: Boolean = false
    ) = skillStudioCoordinator.addDraftSkillStep(actionType, titleFa, titleEn, targetAppOrControl, payloadTemplate, requiresApproval)
    fun removeDraftSkillStep(stepId: String) = skillStudioCoordinator.removeDraftSkillStep(stepId)
    fun moveDraftSkillStep(stepId: String, moveUp: Boolean) = skillStudioCoordinator.moveDraftSkillStep(stepId, moveUp)
    fun addDraftSkillParameter(key: String, labelFa: String, labelEn: String, defaultValue: String) =
        skillStudioCoordinator.addDraftSkillParameter(key, labelFa, labelEn, defaultValue)
    fun removeDraftSkillParameter(key: String) = skillStudioCoordinator.removeDraftSkillParameter(key)
    fun clearDraftSkillBuilder() = skillStudioCoordinator.clearDraftSkillBuilder()
    fun saveDraftRecordedSkill(
        titleFa: String,
        titleEn: String,
        descriptionFa: String,
        descriptionEn: String,
        category: SkillCategory,
        voiceTriggerPhrase: String
    ): RecordedSkill = skillStudioCoordinator.saveDraftRecordedSkill(titleFa, titleEn, descriptionFa, descriptionEn, category, voiceTriggerPhrase)
    fun loadSkillIntoDraftEditor(skillId: String) = skillStudioCoordinator.loadSkillIntoDraftEditor(skillId)
    fun deleteRecordedSkill(skillId: String, context: Context? = null) = skillStudioCoordinator.deleteRecordedSkill(skillId, context)
    fun synthesizeSkillWithLiveGemini(description: String) = skillStudioCoordinator.synthesizeSkillWithLiveGemini(description)
    fun captureSkillFromSteroidsAndCouncil(): RecordedSkill = skillStudioCoordinator.captureSkillFromSteroidsAndCouncil()
    fun convertObsidianNoteToSkill(noteId: String): RecordedSkill? = skillStudioCoordinator.convertObsidianNoteToSkill(noteId)
    fun convertAppControlMacroToSkill(macroId: String): RecordedSkill? = skillStudioCoordinator.convertAppControlMacroToSkill(macroId)
    fun importSkillFromRawMarkdown(rawMarkdown: String): RecordedSkill? = skillStudioCoordinator.importSkillFromRawMarkdown(rawMarkdown)
    fun executeRecordedSkill(
        skillId: String,
        paramValues: Map<String, String> = emptyMap(),
        context: Context? = null,
        imageUri: Uri? = null
    ): SkillExecutionRunReport? = skillStudioCoordinator.executeRecordedSkill(skillId, paramValues, context, imageUri)
    fun exportSkillToObsidianVault(skillId: String) = skillStudioCoordinator.exportSkillToObsidianVault(skillId)
    fun toggleSkillPinnedToWidget(skillId: String, context: Context? = null) = skillStudioCoordinator.toggleSkillPinnedToWidget(skillId, context)
    fun toggleSkillScheduledAutomation(skillId: String) = skillStudioCoordinator.toggleSkillScheduledAutomation(skillId)
    fun pushSingleSkillToFirestore(context: Context, skillId: String) = skillStudioCoordinator.pushSingleSkillToFirestore(context, skillId)
    fun loadSkillBackgroundSchedules(context: Context, dispatchLaunchEvent: Boolean = true) =
        skillStudioCoordinator.loadSkillBackgroundSchedules(context, dispatchLaunchEvent)
    fun createSkillBackgroundSchedule(
        context: Context,
        skillId: String,
        triggerMode: SkillTriggerMode,
        appEventType: SkillAppEventType? = null,
        targetHour: Int = 22,
        targetMinute: Int = 0,
        intervalMinutes: Long = 60L,
        oneTimeDelayMinutes: Long = 15L,
        requiresCharging: Boolean = false,
        requiresUnmeteredWifi: Boolean = false,
        requiresBatteryNotLow: Boolean = true,
        parameterOverrides: Map<String, String> = emptyMap()
    ): SkillTriggerSchedule? = skillStudioCoordinator.createSkillBackgroundSchedule(
        context, skillId, triggerMode, appEventType, targetHour, targetMinute,
        intervalMinutes, oneTimeDelayMinutes, requiresCharging, requiresUnmeteredWifi,
        requiresBatteryNotLow, parameterOverrides
    )
    fun toggleSkillScheduleEnabled(context: Context, scheduleId: String, enabled: Boolean) =
        skillStudioCoordinator.toggleSkillScheduleEnabled(context, scheduleId, enabled)
    fun deleteSkillBackgroundSchedule(context: Context, scheduleId: String) =
        skillStudioCoordinator.deleteSkillBackgroundSchedule(context, scheduleId)
    fun runSkillScheduleNowInBackground(context: Context, scheduleId: String): SkillBackgroundRunLog? =
        skillStudioCoordinator.runSkillScheduleNowInBackground(context, scheduleId)
    fun dispatchSkillAppEvent(
        context: Context?,
        eventType: SkillAppEventType,
        payload: String = ""
    ): List<SkillBackgroundRunLog> = skillStudioCoordinator.dispatchSkillAppEvent(context, eventType, payload)
    fun syncDailyDigestIntoObsidianVault(context: Context): ObsidianVaultNote? =
        skillStudioCoordinator.syncDailyDigestIntoObsidianVault(context)
    fun analyzeImageAndSynthesizeSkillWithGemini(context: Context, imageUri: Uri, promptHint: String) =
        skillStudioCoordinator.analyzeImageAndSynthesizeSkillWithGemini(context, imageUri, promptHint)
    fun analyzeImageForSkillStep(context: Context, imageUri: Uri, prompt: String) =
        skillStudioCoordinator.analyzeImageForSkillStep(context, imageUri, prompt)
    fun createSkillChain(
        titleFa: String,
        titleEn: String,
        firstSkillId: String,
        secondSkillId: String,
        branchCondition: SkillBranchCondition,
        conditionKeyword: String = "",
        thirdSkillId: String? = null,
        thirdCondition: SkillBranchCondition = SkillBranchCondition.FALLBACK_ON_FAIL
    ): SkillChainWorkflow = skillStudioCoordinator.createSkillChain(
        titleFa, titleEn, firstSkillId, secondSkillId, branchCondition, conditionKeyword, thirdSkillId, thirdCondition
    )
    fun reorderSkillChainNodes(chainId: String, fromIndex: Int, toIndex: Int): SkillChainWorkflow? =
        skillStudioCoordinator.reorderSkillChainNodes(chainId, fromIndex, toIndex)
    fun cycleSkillChainNodeCondition(chainId: String, nodeId: String) =
        skillStudioCoordinator.cycleSkillChainNodeCondition(chainId, nodeId)
    fun reorderRecordedSkillSteps(skillId: String, fromIndex: Int, toIndex: Int): RecordedSkill? =
        skillStudioCoordinator.reorderRecordedSkillSteps(skillId, fromIndex, toIndex)
    fun executeSkillChainWorkflow(
        chainId: String,
        initialInput: String = "",
        context: Context? = null,
        simulateFirstFailureForFallbackTest: Boolean = false
    ): SkillChainExecutionReport? = skillStudioCoordinator.executeSkillChainWorkflow(
        chainId, initialInput, context, simulateFirstFailureForFallbackTest
    )
    fun installTemplatePreset(presetId: String): RecordedSkill? = skillStudioCoordinator.installTemplatePreset(presetId)
    fun publishSkillToCloudGallery(context: Context, skillId: String) = skillStudioCoordinator.publishSkillToCloudGallery(context, skillId)
    fun installCloudSharedSkill(context: Context, shared: CloudSharedSkill): RecordedSkill =
        skillStudioCoordinator.installCloudSharedSkill(context, shared)
    fun relayOutputToRecordedSkill(title: String, rawOutput: String, sourceTag: String, openStudio: Boolean = true): RecordedSkill =
        skillStudioCoordinator.relayOutputToRecordedSkill(title, rawOutput, sourceTag, openStudio)
    fun relayOutputToObsidianAndTask(title: String, rawOutput: String, sourceTag: String) =
        skillStudioCoordinator.relayOutputToObsidianAndTask(title, rawOutput, sourceTag)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: 4-PHASE AI ROUNDTABLE DELIBERATION DASHBOARD
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setRoundtablePhaseExecutorForTest(executor: RoundtablePhaseExecutor) {
        roundtableCoordinator.setPhaseExecutorForTest(executor)
    }

    fun updateRoundtableTopic(topic: String) = roundtableCoordinator.updateTopic(topic)
    fun toggleRoundtableAgentSeat(agentId: String) = roundtableCoordinator.toggleAgentSeat(agentId)
    fun selectRoundtableInspectedPhase(phaseIndex: Int) = roundtableCoordinator.selectInspectedPhase(phaseIndex)
    fun selectRoundtableAgentFilter(agentId: String?) = roundtableCoordinator.selectAgentFilter(agentId)
    fun startOrResumeRoundtable() = roundtableCoordinator.startOrResumeAutoRun()
    fun pauseRoundtable() = roundtableCoordinator.pause()
    fun stepNextRoundtablePhase() = roundtableCoordinator.stepNextPhase()
    fun retryCurrentRoundtablePhase() = roundtableCoordinator.retryCurrentPhase()
    fun resetRoundtableSession() = roundtableCoordinator.resetSession()
    fun loadRoundtableHistorySession(sessionId: String) = roundtableCoordinator.loadHistorySession(sessionId)
    fun deleteRoundtableHistorySession(sessionId: String) = roundtableCoordinator.deleteHistorySession(sessionId)
    fun saveRoundtableConsensusToVault() = roundtableCoordinator.saveConsensusToVault()
    fun convertRoundtableNextStepsToTasks() = roundtableCoordinator.convertNextStepsToTasks()
    fun buildRoundtableConsensusMarkdown(): String = roundtableCoordinator.buildFormattedConsensusMarkdown()

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: UNIFIED ARTEMIS AUTONOMOUS OS-CONTROL AGENT
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setArtemisDependenciesForTest(
        planner: ArtemisActionPlanner?,
        deviceController: ArtemisDeviceController?,
        postActionDelayMs: Long? = 0L
    ) {
        artemisCoordinator.plannerOverrideForTest = planner
        artemisCoordinator.deviceControllerOverrideForTest = deviceController
        artemisCoordinator.postActionDelayMsForTest = postActionDelayMs
        artemisCoordinator.refreshAccessibilityStatus()
    }

    fun refreshArtemisAccessibilityStatus() = artemisCoordinator.refreshAccessibilityStatus()

    fun openAccessibilitySettingsForArtemis(context: Context) =
        artemisCoordinator.openAccessibilitySettings(context)

    fun setArtemisAutoSaveAsSkill(enabled: Boolean) = artemisCoordinator.setAutoSaveAsSkill(enabled)

    fun startArtemisMission(
        goal: String,
        origin: ArtemisOriginSource = ArtemisOriginSource.ARTEMIS_SCREEN,
        context: Context? = null,
        maxSteps: Int = ArtemisSessionState.DEFAULT_MAX_STEPS,
        initialHint: String = "",
        openArtemisScreen: Boolean = false
    ) {
        artemisCoordinator.prepareContextAndNavigation(context, openArtemisScreen)
        MainUnifiedRuntimeBinder.dispatchArtemis(
            vm = this,
            goal = goal,
            origin = origin,
            maxSteps = maxSteps,
            initialHint = initialHint
        )
    }

    fun pauseArtemisMission() = artemisCoordinator.pauseMission()
    fun resumeArtemisMission() = artemisCoordinator.resumeMission()
    fun stopArtemisMission() = artemisCoordinator.stopMission()
    fun approvePendingArtemisAction() = artemisCoordinator.approvePendingAction()
    fun rejectPendingArtemisAction(reason: String = "") = artemisCoordinator.rejectPendingAction(reason)
    fun abortPendingArtemisAction() = artemisCoordinator.abortPendingAction()
    fun saveCurrentArtemisTraceAsSkill(): RecordedSkill? = artemisCoordinator.saveCurrentSessionAsSkill()

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: UNIFIED LIVE PIPELINE, VAULT RAG, LIVE FORGE, HTTP MCP & AI PROJECTS
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setLivePipelineDependenciesForTest(
        gateway: DevenLiveIntelligenceGateway?,
        mcpClient: McpTransportClient?
    ) {
        livePipelineCoordinator.intelligenceGatewayOverrideForTest = gateway
        livePipelineCoordinator.mcpClientOverrideForTest = mcpClient
    }

    internal fun setWave12DependenciesForTest(
        ttsSpeaker: DevenTtsSpeaker? = null,
        githubClient: GitHubRepoInspectorClient? = null
    ) {
        advancedEnginesCoordinator.ttsSpeakerOverrideForTest = ttsSpeaker
        advancedEnginesCoordinator.githubClientOverrideForTest = githubClient
    }

    fun toggleAutoPipelineSync(enabled: Boolean) =
        livePipelineCoordinator.toggleAutoPipelineSync(enabled)

    fun askVaultRagQuestion(question: String) =
        livePipelineCoordinator.askVaultRagQuestion(question)

    fun saveVaultRagAnswerAsNote(): ObsidianVaultNote? =
        livePipelineCoordinator.saveVaultRagAnswerAsNote()

    fun enrichActiveObsidianNoteWithGemini() =
        livePipelineCoordinator.enrichActiveObsidianNoteWithGemini()

    fun synthesizeLiveNotebookLmStudyGuide() =
        livePipelineCoordinator.synthesizeLiveNotebookLmStudyGuide()

    fun engineerPromptWithLiveGemini(rawDirective: String) =
        livePipelineCoordinator.engineerPromptWithLiveGemini(
            rawDirective = rawDirective,
            refineExisting = false
        )

    fun refineActivePromptWithLiveGemini(refinementFocus: String = "") =
        livePipelineCoordinator.engineerPromptWithLiveGemini(
            rawDirective = "",
            refineExisting = true,
            refinementFocus = refinementFocus
        )

    fun discoverLiveMcpServerTools(serverId: String, authHeader: String? = null) =
        livePipelineCoordinator.discoverLiveMcpServerTools(serverId, authHeader)

    fun callLiveMcpTool(
        serverId: String,
        toolName: String,
        argumentsJson: String,
        authHeader: String? = null,
        onCompleted: ((Result<String>) -> Unit)? = null
    ) = livePipelineCoordinator.callLiveMcpTool(
        serverId = serverId,
        toolName = toolName,
        argumentsJson = argumentsJson,
        authHeader = authHeader,
        onCompleted = onCompleted
    )

    fun decomposeActiveProjectGoalWithGemini(goal: String) =
        livePipelineCoordinator.decomposeActiveProjectGoalWithGemini(goal)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 13 MULTIMODAL PHOTO CHAT, CONTINUOUS VOICE LOOP,
    // LIVE GITHUB CODE EXPLORER, LIVE FORGE & REAL PDF/MARKDOWN EXPORT
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setWave13SpeechBridgeForTest(bridge: ContinuousVoiceSpeechBridge?) {
        wave13Coordinator.speechBridgeOverrideForTest = bridge
    }

    fun attachConsolePhotoFromUri(context: Context, uri: Uri) =
        wave13Coordinator.attachConsolePhotoFromUri(context, uri)

    fun attachConsolePhotoBitmap(bitmap: android.graphics.Bitmap, label: String = "screenshot.png") =
        wave13Coordinator.attachConsolePhotoBitmap(bitmap, label)

    fun clearPendingConsoleImage() = wave13Coordinator.clearPendingConsoleImage()

    fun startContinuousVoiceLoop() = wave13Coordinator.startContinuousVoiceLoop()
    fun stopContinuousVoiceLoop() = wave13Coordinator.stopContinuousVoiceLoop()

    fun setGitHubSessionPat(rawToken: String) = wave13Coordinator.setGitHubSessionPat(rawToken)
    fun clearGitHubSessionPat() = wave13Coordinator.clearGitHubSessionPat()
    fun browseGitHubDirectory(repoSlug: String, branch: String, path: String) =
        wave13Coordinator.browseGitHubDirectory(repoSlug, branch, path)
    fun navigateUpGitHubDirectory() = wave13Coordinator.navigateUpGitHubDirectory()
    fun openGitHubFile(node: GitHubFileNode) = wave13Coordinator.openGitHubFile(node)
    fun reviewSelectedGitHubFileWithGemini4() = wave13Coordinator.reviewSelectedGitHubFileWithGemini4()

    fun runLiveForgeModelBenchmark(directive: String = "") =
        wave13Coordinator.runLiveForgeModelBenchmark(directive)
    fun compressActivePromptWithLiveGemini4() =
        wave13Coordinator.compressActivePromptWithLiveGemini4()
    fun runLiveForgeAutoRefactor(focusHint: String = "") =
        wave13Coordinator.runLiveForgeAutoRefactor(focusHint)

    fun exportConsoleThreadDocument(
        context: Context,
        format: DocumentExportFormat,
        launchShareSheet: Boolean = true
    ) = wave13Coordinator.exportConsoleThreadDocument(context, format, launchShareSheet)

    fun exportCouncilVerdictDocument(
        context: Context,
        format: DocumentExportFormat,
        launchShareSheet: Boolean = true
    ) = wave13Coordinator.exportCouncilVerdictDocument(context, format, launchShareSheet)

    fun exportGitHubCodeReviewDocument(
        context: Context,
        format: DocumentExportFormat,
        launchShareSheet: Boolean = true
    ) = wave13Coordinator.exportGitHubCodeReviewDocument(context, format, launchShareSheet)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 14 PDF/CODE ATTACHMENTS, LIVE AI IMAGE STUDIO,
    // REAL GITHUB ISSUES/PRS & AI KNOWLEDGE GRAPH AUTO-LINKING
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setWave14ImageGeneratorForTest(gateway: GeminiImageGeneratorGateway?) {
        wave14Coordinator.imageGeneratorOverrideForTest = gateway
    }

    internal fun setWave14GraphAutoLinkerForTest(gateway: KnowledgeGraphAutoLinkerGateway?) {
        wave14Coordinator.graphAutoLinkerOverrideForTest = gateway
    }

    fun attachConsoleDocumentFromUri(context: Context, uri: Uri) =
        wave14Coordinator.attachConsoleDocumentFromUri(context, uri)

    fun attachConsoleDocumentDirect(document: PendingConsoleDocument) =
        wave14Coordinator.attachConsoleDocumentDirect(document)

    fun clearPendingConsoleDocument() = wave14Coordinator.clearPendingConsoleDocument()

    fun updateAiImagePrompt(prompt: String) = wave14Coordinator.updateAiImagePrompt(prompt)
    fun selectAiImageAspectRatio(ratio: AiImageAspectRatioOption) =
        wave14Coordinator.selectAiImageAspectRatio(ratio)
    fun clearAiImageError() = wave14Coordinator.clearAiImageError()
    fun cancelAiImageGeneration() = wave14Coordinator.cancelAiImageGeneration()
    fun generateOrEditAiImage(
        context: Context? = null,
        promptOverride: String? = null,
        useAttachedPhotoForEdit: Boolean = false
    ) = wave14Coordinator.generateOrEditAiImage(context, promptOverride, useAttachedPhotoForEdit)
    fun attachGeneratedImageToConsoleForEdit(record: GeneratedAiImageRecord) =
        wave14Coordinator.attachGeneratedImageToConsoleForEdit(record)
    fun shareGeneratedImage(context: Context, record: GeneratedAiImageRecord): Boolean =
        wave14Coordinator.shareGeneratedImage(context, record)

    fun loadGitHubBranches(repoSlugOverride: String = "") =
        wave14Coordinator.loadGitHubBranches(repoSlugOverride)
    fun createLiveGitHubIssue(
        repoSlug: String,
        title: String,
        body: String,
        labelsCsv: String
    ) = wave14Coordinator.createLiveGitHubIssue(repoSlug, title, body, labelsCsv)
    fun createLiveGitHubPullRequest(
        repoSlug: String,
        title: String,
        body: String,
        headBranch: String,
        baseBranch: String,
        isDraft: Boolean
    ) = wave14Coordinator.createLiveGitHubPullRequest(repoSlug, title, body, headBranch, baseBranch, isDraft)

    fun runKnowledgeGraphAiAutoLink() = wave14Coordinator.runKnowledgeGraphAiAutoLink()

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 15 LIVE WEB SEARCH, VOICE MEMO & AUDIO MEETING AI,
    // PROJECT KANBAN, GITHUB PR/ISSUE INBOX & PERSIAN TEXT-TO-SKILL BUILDER
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setWave15WebGroundedStreamerForTest(
        streamer: ((String, String, String, Boolean) -> kotlinx.coroutines.flow.Flow<com.example.cloud.ConsoleChatStreamEvent>)?
    ) {
        wave15Coordinator.webGroundedStreamerForTest = streamer
    }

    internal fun setWave15AudioAnalyzerForTest(gateway: GeminiAudioAnalysisGateway?) {
        wave15Coordinator.audioAnalyzerOverrideForTest = gateway
    }

    internal fun setWave15PrDiffReviewerForTest(gateway: GeminiPrDiffReviewerGateway?) {
        wave15Coordinator.prDiffReviewerOverrideForTest = gateway
    }

    internal fun setWave15TextToSkillForTest(gateway: GeminiTextToSkillGateway?) {
        wave15Coordinator.textToSkillOverrideForTest = gateway
    }

    internal fun setWave15VoiceMemoRecorderForTest(controller: VoiceMemoRecorderController?) {
        wave15Coordinator.voiceMemoRecorderOverrideForTest = controller
    }

    fun toggleWebSearchMode() = wave15Coordinator.toggleWebSearchMode()
    fun setWebSearchMode(enabled: Boolean) = wave15Coordinator.setWebSearchMode(enabled)

    fun attachConsoleAudioFromUri(context: Context, uri: Uri) =
        wave15Coordinator.attachConsoleAudioFromUri(context, uri)
    fun attachConsoleAudioDirect(audio: PendingConsoleAudio) =
        wave15Coordinator.attachConsoleAudioDirect(audio)
    fun clearPendingConsoleAudio() = wave15Coordinator.clearPendingConsoleAudio()
    fun startVoiceMemoRecording(context: Context) = wave15Coordinator.startVoiceMemoRecording(context)
    fun stopVoiceMemoRecording() = wave15Coordinator.stopVoiceMemoRecording()
    fun cancelVoiceMemoRecording() = wave15Coordinator.cancelVoiceMemoRecording()
    fun addExtractedActionItemsToActiveProject(items: List<String>): Int =
        wave15Coordinator.addExtractedActionItemsToActiveProject(items)

    fun moveTaskToKanbanStage(taskId: String, targetStage: TaskKanbanStage) =
        consoleAndProjectsCoordinator.moveTaskToKanbanStage(taskId, targetStage)

    fun saveWorkflowNodeOutputToVault(nodeId: String): Boolean =
        workflowAndGovernanceCoordinator.saveWorkflowNodeOutputToVault(nodeId)

    fun loadGitHubOpenInbox(repoSlugOverride: String = "") =
        wave15Coordinator.loadGitHubOpenInbox(repoSlugOverride)
    fun setGitHubInboxFilter(mode: String) = wave15Coordinator.setGitHubInboxFilter(mode)
    fun selectGitHubInboxItem(item: GitHubLiveInboxItem) = wave15Coordinator.selectGitHubInboxItem(item)
    fun reviewSelectedGitHubItemWithGemini() = wave15Coordinator.reviewSelectedGitHubItemWithGemini()
    fun updateGitHubCommentDraft(text: String) = wave15Coordinator.updateGitHubCommentDraft(text)
    fun applyAiReviewAsGitHubCommentDraft() = wave15Coordinator.applyAiReviewAsGitHubCommentDraft()
    fun postLiveGitHubComment(bodyOverride: String? = null) = wave15Coordinator.postLiveGitHubComment(bodyOverride)

    fun updateTextToSkillPrompt(text: String) = wave15Coordinator.updateTextToSkillPrompt(text)
    fun clearTextToSkillDraft() = wave15Coordinator.clearTextToSkillDraft()
    fun generateSkillFromNaturalLanguage(promptOverride: String? = null) =
        wave15Coordinator.generateSkillFromNaturalLanguage(promptOverride)
    fun saveGeneratedAiSkillToLibrary(runImmediately: Boolean = false, context: Context? = null): Boolean =
        wave15Coordinator.saveGeneratedAiSkillToLibrary(runImmediately, context)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 16 PRO CHAT ACTIONS (REGENERATE & EDIT-AND-RESEND)
    // ═══════════════════════════════════════════════════════════════════════

    fun regenerateConsoleResponse(messageId: String): Boolean =
        consoleAndProjectsCoordinator.regenerateConsoleResponse(messageId)

    fun editAndResendConsoleMessage(messageId: String, newContent: String): Boolean =
        consoleAndProjectsCoordinator.editAndResendConsoleMessage(messageId, newContent)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 17 PRODUCTIVITY, DAILY JOURNAL, TEMPLATES, SPRINT PLANNER & SETTINGS
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setWave17SprintPlannerForTest(gateway: GeminiSprintPlannerGateway?) {
        wave17Coordinator.sprintPlannerOverrideForTest = gateway
    }

    fun openOrCreateTodayDailyNote(dateOverrideIso: String? = null): ObsidianVaultNote =
        wave17Coordinator.openOrCreateTodayDailyNote(dateOverrideIso)

    fun createProjectFromTemplate(template: ProjectStarterTemplate): WorkspaceProject =
        wave17Coordinator.createProjectFromTemplate(template)

    fun updateSprintGoalInput(text: String) = wave17Coordinator.updateSprintGoalInput(text)
    fun clearSprintPlanDraft() = wave17Coordinator.clearSprintPlanDraft()
    fun generateAiSprintPlan(goalOverride: String? = null) = wave17Coordinator.generateAiSprintPlan(goalOverride)
    fun applyPlannedSprintTasksToActiveProject(): Int = wave17Coordinator.applyPlannedSprintTasksToActiveProject()

    fun getLocalStorageStats(): LocalStorageStats = wave17Coordinator.getLocalStorageStats()
    fun getPersistenceHealthSnapshot(): PersistenceHealthSnapshot = wave17Coordinator.getPersistenceHealthSnapshot()
    fun refreshPersistenceHealth() {
        _persistenceHealth.value = wave17Coordinator.getPersistenceHealthSnapshot()
    }
    fun flushPendingPersistenceNow() = wave17Coordinator.flushPendingPersistenceNow()
    fun retryFailedPersistenceWrites() = wave17Coordinator.retryFailedPersistenceWrites()
    fun clearTransientCacheAndNotify(): Int = wave17Coordinator.clearTransientCacheAndNotify()

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 18 LIVE CAMERA, PR DIFF Q&A, NODE DEBUGGER, ANALYTICS & QUICK CAPTURE
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setWave18GatewayForTest(gateway: GeminiWave18Gateway?) {
        wave18Coordinator.gatewayOverrideForTest = gateway
    }

    fun selectPrFileForAiQa(filename: String?) = wave18Coordinator.selectPrFileForAiQa(filename)
    fun updatePrFileQuestion(text: String) = wave18Coordinator.updatePrFileQuestion(text)
    fun askGeminiAboutPrFile(file: GitHubPullRequestDiffFile, questionOverride: String? = null) =
        wave18Coordinator.askGeminiAboutPrFile(file, questionOverride)

    fun openNodeDebugger(nodeId: String? = null) = wave18Coordinator.openNodeDebugger(nodeId)
    fun closeNodeDebugger() = wave18Coordinator.closeNodeDebugger()
    fun selectDebugNode(nodeId: String) = wave18Coordinator.selectDebugNode(nodeId)
    fun toggleDebuggerDryRun(enabled: Boolean) = wave18Coordinator.toggleDebuggerDryRun(enabled)
    fun toggleNodeBreakpoint(nodeId: String) = wave18Coordinator.toggleNodeBreakpoint(nodeId)
    fun runSingleNodeDebug(nodeId: String, dryRunOverride: Boolean? = null): WorkflowNodeDebugTrace? =
        wave18Coordinator.runSingleNodeDebug(nodeId, dryRunOverride)

    fun setWeeklyProductivityExpanded(expanded: Boolean) =
        wave18Coordinator.setWeeklyProductivityExpanded(expanded)
    fun generateWeeklyProductivityDigest() = wave18Coordinator.generateWeeklyProductivityDigest()

    fun handleLiveCameraCapture(
        bitmap: android.graphics.Bitmap,
        prompt: String,
        analyzeImmediatelyWithGemini: Boolean = true
    ) = wave18Coordinator.handleLiveCameraCapture(bitmap, prompt, analyzeImmediatelyWithGemini)

    fun openQuickCapture(mode: QuickCaptureMode) = wave18Coordinator.openQuickCapture(mode)
    fun closeQuickCapture() = wave18Coordinator.closeQuickCapture()
    fun submitQuickNote(title: String, body: String, folder: String = "01-QuickCapture"): ObsidianVaultNote? =
        wave18Coordinator.submitQuickNote(title, body, folder)
    fun submitQuickTask(
        projectId: String?,
        title: String,
        priority: TaskPriority = TaskPriority.MEDIUM
    ) = wave18Coordinator.submitQuickTask(projectId, title, priority)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 19 ARCHIVE, PR SECURITY/TESTS, VAULT AI, REMINDERS & DENSITY
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setWave19GatewayForTest(gateway: GeminiWave19Gateway?) {
        wave19Coordinator.gatewayOverrideForTest = gateway
    }

    fun recordHistoryEntry(
        category: HistoryArchiveCategory,
        title: String,
        summary: String,
        fullContent: String,
        modelUsed: String = "",
        latencyMs: Long = 0L
    ): HistoryArchiveEntry = wave19Coordinator.recordHistoryEntry(
        category, title, summary, fullContent, modelUsed, latencyMs
    )
    fun togglePinHistoryEntry(id: String) = wave19Coordinator.togglePinHistoryEntry(id)
    fun deleteHistoryEntry(id: String) = wave19Coordinator.deleteHistoryEntry(id)
    fun clearUnpinnedHistory() = wave19Coordinator.clearUnpinnedHistory()
    fun saveHistoryEntryToVault(entryId: String): ObsidianVaultNote? =
        wave19Coordinator.saveHistoryEntryToVault(entryId)

    fun generatePrTestsForFile(file: GitHubPullRequestDiffFile) =
        wave19Coordinator.generatePrTestsForFile(file)
    fun runPrSecurityAuditForFile(file: GitHubPullRequestDiffFile) =
        wave19Coordinator.runPrSecurityAuditForFile(file)
    fun savePrArtifactToVault(title: String, markdown: String): ObsidianVaultNote =
        wave19Coordinator.saveMarkdownArtifactToVault(title, markdown)

    fun generateVaultNoteEnrichment(note: ObsidianVaultNote) =
        wave19Coordinator.generateVaultNoteEnrichment(note)
    fun toggleSuggestedWikiLink(link: String) = wave19Coordinator.toggleSuggestedWikiLink(link)
    fun toggleSuggestedTag(tag: String) = wave19Coordinator.toggleSuggestedTag(tag)
    fun applyVaultNoteEnrichment(noteId: String): Boolean =
        wave19Coordinator.applyVaultNoteEnrichment(noteId)

    fun scheduleTaskReminder(
        context: Context,
        projectId: String,
        taskId: String,
        taskTitle: String,
        delayMinutes: Long,
        repeat: TaskReminderRepeat = TaskReminderRepeat.NONE
    ): TaskReminderEntry = wave19Coordinator.scheduleTaskReminder(
        context, projectId, taskId, taskTitle, delayMinutes, repeat
    )
    fun cancelTaskReminder(context: Context, taskId: String) =
        wave19Coordinator.cancelTaskReminder(context, taskId)

    fun setDisplayDensityMode(mode: DisplayDensityMode) = wave19Coordinator.setDisplayDensityMode(mode)
    fun toggleDisplayDensityMode() = wave19Coordinator.toggleDisplayDensityMode()

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 20 FOCUS, COMBINED REPORT, DUAL DIFF, RULES & THREAD FOLDERS
    // ═══════════════════════════════════════════════════════════════════════

    fun openFocusTimer(projectId: String?, taskId: String?, taskTitle: String) =
        wave20Coordinator.openFocusTimer(projectId, taskId, taskTitle)
    fun closeFocusTimer() = wave20Coordinator.closeFocusTimer()
    fun setFocusDuration(minutes: Int, mode: FocusSessionMode) =
        wave20Coordinator.setFocusDuration(minutes, mode)
    fun setFocusCompletionAlertEnabled(enabled: Boolean) =
        wave20Coordinator.setFocusCompletionAlertEnabled(enabled)
    fun startOrResumeFocus(context: Context?) = wave20Coordinator.startOrResumeFocus(context)
    fun pauseFocus(context: Context?) = wave20Coordinator.pauseFocus(context)
    fun resetFocus(context: Context?) = wave20Coordinator.resetFocus(context)
    fun completeFocusSessionNow(context: Context?): CompletedFocusRecord =
        wave20Coordinator.completeFocusSessionNow(context)

    fun openCombinedReportDialog() = wave20Coordinator.openCombinedReportDialog()
    fun closeCombinedReportDialog() = wave20Coordinator.closeCombinedReportDialog()
    fun buildCombinedReportMarkdown(config: CombinedReportConfig): String =
        wave20Coordinator.buildCombinedReportMarkdown(config)
    suspend fun exportCombinedReport(
        context: Context,
        config: CombinedReportConfig,
        asPdf: Boolean
    ): Result<java.io.File> = wave20Coordinator.exportCombinedReport(context, config, asPdf)
    fun shareExportedFile(context: Context, file: java.io.File, isPdf: Boolean): Boolean =
        wave20Coordinator.shareExportedFile(context, file, isPdf)
    fun saveCombinedReportToVault(config: CombinedReportConfig): ObsidianVaultNote =
        wave20Coordinator.saveCombinedReportToVault(config)

    fun versionsForNote(noteId: String): List<VaultNoteVersionSnapshot> =
        wave20Coordinator.versionsForNote(noteId)
    fun openDualDiff(
        leftTitle: String,
        leftText: String,
        rightTitle: String,
        rightText: String
    ): DualDiffResult = wave20Coordinator.openDualDiff(leftTitle, leftText, rightTitle, rightText)
    fun closeDualDiff() = wave20Coordinator.closeDualDiff()

    fun addWorkflowPriorityRule(
        name: String,
        trigger: WorkflowRuleTrigger,
        requiredPriority: TaskPriority,
        action: WorkflowRuleAction,
        targetNodeId: String = ""
    ): WorkflowPriorityRule = wave20Coordinator.addWorkflowPriorityRule(
        name, trigger, requiredPriority, action, targetNodeId
    )
    fun toggleWorkflowPriorityRule(ruleId: String) =
        wave20Coordinator.toggleWorkflowPriorityRule(ruleId)
    fun deleteWorkflowPriorityRule(ruleId: String) =
        wave20Coordinator.deleteWorkflowPriorityRule(ruleId)
    fun testWorkflowPriorityRule(ruleId: String): Boolean =
        wave20Coordinator.testWorkflowPriorityRule(ruleId)

    fun openChatFoldersDialog() = wave20Coordinator.openChatFoldersDialog()
    fun closeChatFoldersDialog() = wave20Coordinator.closeChatFoldersDialog()
    fun createChatThreadFolder(name: String): Boolean =
        wave20Coordinator.createChatThreadFolder(name)
    fun assignThreadToFolder(threadId: String, folder: String) =
        wave20Coordinator.assignThreadToFolder(threadId, folder)
    fun togglePinChatThread(threadId: String) = wave20Coordinator.togglePinChatThread(threadId)
    fun setChatFolderFilter(folder: String) = wave20Coordinator.setChatFolderFilter(folder)
    fun setChatPinnedFilter(pinnedOnly: Boolean) = wave20Coordinator.setChatPinnedFilter(pinnedOnly)
    fun setChatThreadSearchQuery(query: String) = wave20Coordinator.setChatThreadSearchQuery(query)

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 21 SNAPSHOT RESTORE, FOCUS GOAL, RULE EDIT & BRIEFING
    // ═══════════════════════════════════════════════════════════════════════

    internal fun setWave21BriefingGatewayForTest(gateway: GeminiWave21BriefingGateway?) {
        wave21Coordinator.briefingGatewayOverrideForTest = gateway
    }

    fun restoreVaultNoteVersion(noteId: String, snapshotId: String): Boolean =
        wave21Coordinator.restoreVaultNoteVersion(noteId, snapshotId)
    fun restoreVaultNoteFromSnapshot(snapshot: VaultNoteVersionSnapshot): Boolean =
        wave21Coordinator.restoreVaultNoteFromSnapshot(snapshot)

    fun setFocusDailyGoal(goalMinutes: Int) = wave21Coordinator.setFocusDailyGoal(goalMinutes)
    fun setFocusAutoCycleEnabled(enabled: Boolean) = wave21Coordinator.setFocusAutoCycleEnabled(enabled)
    fun confirmPendingFocusCycle(context: Context?) = wave21Coordinator.confirmPendingFocusCycle(context)
    fun dismissPendingFocusCycle() = wave21Coordinator.dismissPendingFocusCycle()

    fun updateWorkflowPriorityRule(
        ruleId: String,
        name: String,
        trigger: WorkflowRuleTrigger,
        requiredPriority: TaskPriority,
        action: WorkflowRuleAction,
        targetNodeId: String = ""
    ): Boolean = wave21Coordinator.updateWorkflowPriorityRule(
        ruleId, name, trigger, requiredPriority, action, targetNodeId
    )

    fun setThreadColorTag(threadId: String, colorTag: ThreadColorTag) =
        wave21Coordinator.setThreadColorTag(threadId, colorTag)
    fun archiveThreads(threadIds: Set<String>): Int =
        wave21Coordinator.archiveThreads(threadIds)
    fun restoreArchivedThread(threadId: String) =
        wave21Coordinator.restoreArchivedThread(threadId)
    fun setShowArchivedThreads(show: Boolean) =
        wave21Coordinator.setShowArchivedThreads(show)

    fun generateDailyBriefing() = wave21Coordinator.generateDailyBriefing()
    fun saveDailyBriefingToVault(): ObsidianVaultNote? = wave21Coordinator.saveDailyBriefingToVault()

    // ═══════════════════════════════════════════════════════════════════════
    // FACADE: WAVE 22 SAFETY CHECKPOINTS, QUICK CONVERT & STEROIDS SCENARIOS
    // ═══════════════════════════════════════════════════════════════════════

    fun captureAutoSafetyCheckpoint(actionCode: String, labelFa: String, labelEn: String): SafetyCheckpointRecord =
        wave22Coordinator.captureAutoSafetyCheckpoint(actionCode, labelFa, labelEn)
    fun restoreSafetyCheckpoint(checkpointId: String): Boolean =
        wave22Coordinator.restoreSafetyCheckpoint(checkpointId)
    fun deleteSafetyCheckpoint(checkpointId: String) =
        wave22Coordinator.deleteSafetyCheckpoint(checkpointId)

    fun openQuickTaskConverter(
        sourceType: QuickTaskConversionSource,
        initialTitle: String,
        sourceExcerpt: String = ""
    ) = wave22Coordinator.openQuickTaskConverter(sourceType, initialTitle, sourceExcerpt)
    fun dismissQuickTaskConverter() = wave22Coordinator.dismissQuickTaskConverter()
    fun submitQuickTaskConversion(
        context: Context?,
        title: String,
        projectId: String,
        priority: TaskPriority,
        stage: TaskKanbanStage = TaskKanbanStage.TODO,
        reminderDelayMinutes: Long? = null
    ): ProjectTask? = wave22Coordinator.submitQuickTaskConversion(
        context, title, projectId, priority, stage, reminderDelayMinutes
    )

    fun updateSteroidsScenario(
        scenarioId: String,
        title: String,
        useSplitScreen: Boolean,
        actionSteps: List<String>
    ): SteroidsAppControlScenario? = wave22Coordinator.updateSteroidsScenario(
        scenarioId, title, useSplitScreen, actionSteps
    )

    fun onAppBackgrounded() {
        if (uiState.value.isTtsSpeaking) {
            advancedEnginesCoordinator.stopTtsReadAloud()
        }
        if (audioRecorderState.value.isRecording) {
            wave15Coordinator.stopVoiceMemoRecording()
        }
    }

    override fun onCleared() {
        stopCloudSyncListeners()
        cloudAndBackupCoordinator.cancelJobs()
        skillStudioCoordinator.cancelJobs()
        councilAndVaultCoordinator.cancelJobs()
        consoleAndProjectsCoordinator.cancelJobs()
        workflowAndGovernanceCoordinator.cancelJobs()
        roundtableCoordinator.cancel()
        artemisCoordinator.cancelJobs()
        steroidsCoordinator.cancelJobs()
        advancedEnginesCoordinator.cancelJobs()
        advancedEnginesCoordinator.releaseTts()
        livePipelineCoordinator.cancelJobs()
        wave13Coordinator.cancelAndRelease()
        wave14Coordinator.cancelAll()
        wave15Coordinator.cancelAll()
        wave17Coordinator.cancelAll()
        wave18Coordinator.cancelAll()
        wave19Coordinator.cancelAll()
        wave20Coordinator.cancelAll()
        wave21Coordinator.cancelAll()
        wave22Coordinator.cancelAll()
        com.example.core.UnifiedAgentRuntime.flushSnapshot()
        com.example.core.DevenSystemEventBus.flushPersistence()
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.onPersistenceError = null
        super.onCleared()
    }
}
