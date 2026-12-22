package com.example.models

// ═══════════════════════════════════════════════════════════════════════════
// CORE WORKSPACE, NAVIGATION, CONSOLE CHAT, ORCHESTRATION & MAIN UI STATE
// Domain models are modularized in the same package:
// - CouncilAndAutomationModels.kt
// - VaultPromptMcpModels.kt
// - GovernanceAndAnalyticsModels.kt
// - SteroidsAutomationModels.kt
// ═══════════════════════════════════════════════════════════════════════════

enum class OrchestrationPhase {
    IDLE,
    GATEWAY_CHECK,
    DECOMPOSITION,
    ASYNC_DISPATCH,
    STREAMING,
    COUNCIL_SYNTHESIS,
    COMPLETED,
    ERROR
}

enum class TaskStreamStatus {
    IDLE,
    QUEUED,
    RUNNING,
    STREAMING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class GeminiSpecialty {
    THINKING,
    SEARCH,
    IMAGING,
    CHAT,
    CODING,
    ORCHESTRATOR
}

enum class TaskPriority {
    HIGH,
    MEDIUM,
    LOW
}

enum class AppScreen {
    NEXUS_CONSOLE,
    ARTEMIS_AGENT,
    ORCHESTRATION,
    PROMPT_MCP_STUDIO,
    OBSIDIAN_NOTEBOOK_VAULT,
    PROJECTS,
    AI_COUNCIL,
    ROUNDTABLE_DASHBOARD,
    CHANNELS,
    WORKFLOWS,
    MEMORY,
    SUBSYSTEMS,
    MOBILE_AI_ON_STEROIDS,
    SKILL_RECORDER,
    HELP_GUIDE_CENTER
}

enum class SpatialPlaceMode(
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val subtitleEn: String,
    val frequencyHz: String
) {
    SANCTUM_IDLE(
        titleFa = "THE SANCTUM • حریم فرماندهی نکسوس",
        titleEn = "THE SANCTUM • Command Nexus",
        subtitleFa = "میدان آرام ذرات کوانتومی و پایش کلان سیستم‌عامل",
        subtitleEn = "Calm quantum particle field & macro OS telemetry",
        frequencyHz = "432 Hz • Coherent"
    ),
    OBSERVATORY_MATRIX(
        titleFa = "THE OBSERVATORY • رصدخانه شورا و ارکستراسیون",
        titleEn = "THE OBSERVATORY • Multi-App Council & Matrix",
        subtitleFa = "فرماندهی ۹+ اپ هوش مصنوعی، دسترسی‌پذیری و تله‌متری زنده",
        subtitleEn = "9+ AI app orchestration, accessibility automation & live telemetry",
        frequencyHz = "528 Hz • Synchronized"
    ),
    FORGE_SYNTHESIS(
        titleFa = "THE FORGE • کارگاه مهندسی پرامپت",
        titleEn = "THE FORGE • Prompt Engineering Studio",
        subtitleFa = "همگرایی شبکه عصبی برای کامپایل پرامپت ایجنت‌های کدنویسی",
        subtitleEn = "Neural convergence for multi-agent prompt compilation",
        frequencyHz = "639 Hz • Synthesizing"
    ),
    CONDUIT_MCP_PULSE(
        titleFa = "THE CONDUIT • پل ارتباطی پروتکل MCP",
        titleEn = "THE CONDUIT • Model Context Protocol Bridge",
        subtitleFa = "پالس‌های مداری JSON-RPC و تبادل ابزارهای خارجی",
        subtitleEn = "Orbital JSON-RPC pulses & external tool handoffs",
        frequencyHz = "741 Hz • Low-Latency"
    ),
    ARCHIVE_CONSTELLATION(
        titleFa = "THE ARCHIVE • خزانه گراف Obsidian و NotebookLM",
        titleEn = "THE ARCHIVE • Obsidian & NotebookLM Vault",
        subtitleFa = "صورت فلکی حافظه ۳ لایه، پیوندهای دوطرفه و منابع پژوهشی",
        subtitleEn = "3-Tier memory constellation, WikiLinks & grounded sources",
        frequencyHz = "852 Hz • Deep Memory"
    )
}

data class ConcurrentTaskStream(
    val id: String,
    val title: String,
    val modelName: String,
    val specialty: GeminiSpecialty,
    val status: TaskStreamStatus,
    val progress: Float,
    val liveOutput: String,
    val tokensGenerated: Int,
    val latencyMs: Long,
    val enabled: Boolean = true
)

data class OrchestrationLog(
    val id: String,
    val timestamp: Long,
    val tag: String,
    val message: String,
    val isError: Boolean = false
)

data class OrchestrationState(
    val currentPhase: OrchestrationPhase = OrchestrationPhase.IDLE,
    val isExecutingBatch: Boolean = false,
    val taskStreams: List<ConcurrentTaskStream> = emptyList(),
    val totalTokensDispatched: Int = 14820,
    val averageLatencyMs: Long = 342L,
    val activeDirective: String = "Synthesize zero-trust multi-agent event mesh & persistence schema",
    val unifiedSynthesis: String = "",
    val eventLogs: List<OrchestrationLog> = emptyList()
)

data class ProjectTask(
    val id: String,
    val title: String,
    val category: String,
    val priority: TaskPriority,
    val isCompleted: Boolean = false,
    val assignedSpecialty: GeminiSpecialty = GeminiSpecialty.CODING,
    val kanbanStage: TaskKanbanStage = if (isCompleted) TaskKanbanStage.DONE else TaskKanbanStage.TODO
)

data class WorkspaceProject(
    val id: String,
    val name: String,
    val description: String,
    val isActive: Boolean = false,
    val memoryCount: Int = 4,
    val tasks: List<ProjectTask> = emptyList()
)

data class AIAdapter(
    val id: String,
    val name: String,
    val roleTitle: String,
    val modelId: String,
    val specialty: GeminiSpecialty,
    val isOnline: Boolean = true,
    val avgLatencyMs: Int = 290,
    val systemPrompt: String = ""
)

data class ChannelMessage(
    val id: String,
    val senderName: String,
    val senderRole: String,
    val content: String,
    val timestamp: String,
    val isAgent: Boolean = true,
    val specialty: GeminiSpecialty = GeminiSpecialty.ORCHESTRATOR,
    val idempotencyKey: String = "",
    val scopedTokenUsed: String = "INTERNAL_KERNEL",
    val deliveryTransport: String = "INTERNAL_BUS"
)

data class SharedChannel(
    val id: String,
    val name: String,
    val description: String,
    val turnPolicy: String,
    val participants: List<String>,
    val messages: List<ChannelMessage>,
    val projectId: String = "proj_deven_core",
    val isolationScope: String = "PROJECT_ISOLATED • NO_ADMIN_TOKEN"
)

data class WorkflowStageItem(
    val id: String,
    val title: String,
    val agentName: String,
    val specialty: GeminiSpecialty,
    val instruction: String,
    val isCompleted: Boolean = false
)

data class WorkflowPreset(
    val id: String,
    val name: String,
    val description: String,
    val stages: List<WorkflowStageItem>
)

enum class EpistemicCertaintyLevel(
    val badge: String,
    val titleFa: String,
    val titleEn: String,
    val priorityWeight: Float
) {
    OBSERVED_FACT("OBSERVED FACT", "حقیقت مشاهده‌شده (کد/مخزن)", "Observed Fact (Verified Source)", 1.0f),
    RECOMMENDATION("RECOMMENDATION", "توصیه مهندسی/شورا", "Actionable Recommendation", 0.85f),
    INFERRED_CONCLUSION("INFERRED", "استنتاج تحلیلی", "Inferred Conclusion", 0.72f),
    ASSUMPTION("ASSUMPTION", "فرضیه (نیازمند بررسی)", "Unverified Assumption", 0.55f)
}

enum class ContextScope {
    PROJECT,
    GLOBAL,
    PRIVATE
}

data class KnowledgePack(
    val id: String,
    val title: String,
    val summary: String,
    val category: String,
    val tokenSize: String,
    val importanceScore: Float,
    val provenanceBadge: String = "ESTABLISHED_DECISION",
    val sourceOrigin: String = "DEVEN Core Spec",
    val isLockedDecision: Boolean = true,
    val epistemicLevel: EpistemicCertaintyLevel = EpistemicCertaintyLevel.OBSERVED_FACT,
    val projectId: String? = null,
    val scope: ContextScope = ContextScope.PROJECT
)

data class OsSubsystem(
    val id: String,
    val name: String,
    val code: String,
    val status: String,
    val latencyMs: Int,
    val healthPercent: Int,
    val description: String,
    val lastDiagnostic: String
)

data class ConsoleMessage(
    val id: String,
    val sender: String,
    val content: String,
    val timestamp: String,
    val isUser: Boolean,
    val actionTitle: String? = null,
    val actionBadge: String? = null,
    val codeSnippet: String? = null,
    val isPinned: Boolean = false,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val webCitations: List<WebCitationSource> = emptyList(),
    val webSearchQueries: List<String> = emptyList(),
    val extractedActionItems: List<String> = emptyList()
)

data class ConsoleChatThread(
    val id: String,
    val title: String,
    val updatedAt: String,
    val messages: List<ConsoleMessage>,
    val isActive: Boolean = false,
    val folder: String = "General",
    val isPinned: Boolean = false,
    val colorTag: String = "DEFAULT",
    val isArchived: Boolean = false
)

data class MainUiState(
    val currentScreen: AppScreen = AppScreen.NEXUS_CONSOLE,
    val isPersian: Boolean = true,
    val isDarkTheme: Boolean = true,
    val isDeveloperDiagnosticsEnabled: Boolean = false,
    val accessibilityDisclosureAccepted: Boolean = false,
    val aiResponseStyle: AiResponseStyle = AiResponseStyle.BALANCED,
    val spatialMode: SpatialPlaceMode = SpatialPlaceMode.SANCTUM_IDLE,
    val atmosphereParticlesEnabled: Boolean = false,
    val orchestrationState: OrchestrationState = OrchestrationState(),
    val projects: List<WorkspaceProject> = emptyList(),
    val activeProjectId: String = "proj_deven_core",
    val adapters: List<AIAdapter> = emptyList(),
    val channels: List<SharedChannel> = emptyList(),
    val activeChannelId: String = "chan_architecture",
    val workflows: List<WorkflowPreset> = emptyList(),
    val activeWorkflowId: String = "wf_autonomous_spec",
    val memories: List<KnowledgePack> = emptyList(),
    val subsystems: List<OsSubsystem> = emptyList(),
    val consoleMessages: List<ConsoleMessage> = emptyList(),
    val chatThreads: List<ConsoleChatThread> = emptyList(),
    val activeChatThreadId: String = "thread_main",
    val isConsoleStreaming: Boolean = false,
    val consoleStreamError: String? = null,
    val lastConsoleUserPrompt: String = "",
    val isExecutingWorkflow: Boolean = false,
    val selectedTargetAgent: ExternalAgentTarget = ExternalAgentTarget.CLAUDE_CODE,
    val selectedContextMemoryIds: List<String> = listOf("mem_1", "mem_2", "mem_3"),
    val compiledPrompts: List<CompiledPromptArtifact> = emptyList(),
    val activePromptArtifactId: String = "prompt_arch_v1",
    val mcpServers: List<McpServerNode> = emptyList(),
    val activeMcpServerId: String = "mcp_obsidian",
    val mcpRpcHistory: List<String> = emptyList(),
    val obsidianNotes: List<ObsidianVaultNote> = emptyList(),
    val activeObsidianNoteId: String = "obs_deven_core",
    val notebookBundles: List<NotebookLmSourceBundle> = emptyList(),
    val activeNotebookBundleId: String = "nlm_bundle_1",
    val storageTiers: List<StorageTierStatus> = emptyList(),
    val lastStatusBanner: String = "",
    // Multi-App AI Council & Accessibility Automation State
    val installedAiApps: List<InstalledAiAppProfile> = emptyList(),
    val selectedTeachAppId: String = "app_chatgpt",
    val councilDeliberationMode: CouncilDeliberationMode = CouncilDeliberationMode.DEEP_7_PHASE,
    val councilExecutionMethod: CouncilExecutionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
    val councilTopic: String = "طراحی معماری بدون نقطه شکست برای هماهنگی ۹ اپ هوش مصنوعی و حافظه ۳ لایه",
    val isCouncilRunning: Boolean = false,
    val councilPhases: List<CouncilPhaseStep> = emptyList(),
    val councilUnifiedVerdict: String = "",
    val accessibilityTelemetry: LiveAccessibilityTelemetry = LiveAccessibilityTelemetry(),
    // Executable Node-Graph Workflow & Human Approval Gate State
    val executableWorkflowNodes: List<ExecutableWorkflowNode> = emptyList(),
    val isNodeGraphRunning: Boolean = false,
    val awaitingApprovalNodeId: String? = null,
    // AI Provider Registry, Sequential App Autopilot & Structured Observability
    val aiProviderRegistry: List<AiProviderRegistryEntry> = emptyList(),
    val sequentialAutopilotState: SequentialAutopilotState = SequentialAutopilotState(),
    val observabilityEvents: List<StructuredObservabilityEvent> = emptyList(),
    val activeObservabilityFilter: ObservabilityEventCategory = ObservabilityEventCategory.ALL,
    // Integration Registry & Background Thinking Subsystem
    val integrationRegistry: List<IntegrationConnectorEntry> = emptyList(),
    val backgroundThinkingJobs: List<BackgroundThinkingJob> = emptyList(),
    // Shared Agent Channels Grants, Relevance Context Selector, Configurable Specialists & Live Teach Validator
    val scopedAgentGrants: List<ScopedAgentGrant> = emptyList(),
    val contextSelectionState: ContextSelectionState = ContextSelectionState(),
    val specialistProfiles: List<AiSpecialistProfile> = emptyList(),
    val boundedCouncilConfig: BoundedCouncilConfig = BoundedCouncilConfig(),
    val teachSelectorValidations: List<TeachSelectorValidationEntry> = emptyList(),
    // Human Execution Policy Governor, Obsidian/NotebookLM Knowledge Bridge, AI Request Lifecycle & 15-Point Acceptance Matrix
    val activeWorkflowPolicy: WorkflowExecutionPolicyMode = WorkflowExecutionPolicyMode.REQUIRE_APPROVAL_BEFORE_EXTERNAL_OP,
    val obsidianVaultNotes: List<ObsidianVaultNoteEntry> = emptyList(),
    val notebookLmBundles: List<HonestNotebookLmBundle> = emptyList(),
    val aiRequestTelemetry: AiRequestLifecycleTelemetry = AiRequestLifecycleTelemetry(),
    val acceptanceCriteriaMatrix: List<EvnAcceptanceCriterionItem> = emptyList(),
    // 6-Route Central Command Dispatch Router, Scoped GitHub/Workspace Ops & Execution Checkpoint Snapshot
    val activeCommandRoute: CommandDispatchRoute = CommandDispatchRoute.COUNCIL_DELIBERATION,
    val scopedProductivityOps: List<ScopedProductivityOperation> = emptyList(),
    val checkpointSnapshots: List<ExecutionCheckpointSnapshot> = emptyList(),
    // Iterative 11-Section Prompt Revision Studio, Saved Workflow Graph Snapshots & Real-Device Verification Runbook
    val promptRevisionHistory: List<PromptRevisionSnapshot> = emptyList(),
    val savedWorkflowGraphSnapshots: List<SavedWorkflowGraphSnapshot> = emptyList(),
    val workflowExecutionHistory: List<WorkflowExecutionRunRecord> = emptyList(),
    val deviceVerificationRunbook: List<DeviceVerificationStepItem> = emptyList(),
    // Advanced Real Systems (Workspace Terminal, SQLite FTS4 Search, Hardware Telemetry, Live GitHub API & ZIP Exporter)
    val terminalHistory: List<TerminalHistoryEntry> = emptyList(),
    val ftsSearchQuery: String = "",
    val ftsSearchCategory: String = "ALL",
    val ftsSearchResults: List<FtsSearchResultItem> = emptyList(),
    val deviceHardwareTelemetry: DeviceHardwareTelemetry = DeviceHardwareTelemetry(),
    val githubRepoInspection: GitHubRepoInspectionResult = GitHubRepoInspectionResult(),
    val latestZipExport: ZipExportPackageResult? = null,
    // Multimodal/Voice Command, PDF/HTML Executive Reports, Chained Prompt Verifier, Model Benchmarks, AES-GCM Backup & Scheduled Watchers
    val commandInput: String = "",
    val forgeDirectiveInput: String = "Audit DEVEN multi-agent SQLite FTS4 & AES-256-GCM backup pipeline",
    val backupPassphraseInput: String = "deven-vault-master-key",
    val multimodalAttachments: List<MultimodalCommandAttachment> = emptyList(),
    val isTtsSpeaking: Boolean = false,
    val ttsActiveLocaleTag: String = "fa-IR",
    val ttsSpokenPreview: String = "",
    val latestExecutiveReport: ExecutiveReportPackage? = null,
    val promptChainSteps: List<PromptChainStepResult> = emptyList(),
    val modelBenchmarks: List<ModelBenchmarkEntry> = emptyList(),
    val encryptedBackups: List<EncryptedBackupSnapshot> = emptyList(),
    val scheduledAutomationJobs: List<ScheduledAutomationJob> = emptyList(),
    // Turbo SQLite WAL & LRU Cache Profiler, 5-Stage Seamless Pipeline, Self-Healing Atomic Rollback & Live Diff Viewer
    val performanceTelemetry: PerformanceProfilerTelemetry = PerformanceProfilerTelemetry(),
    val latestSeamlessPipelineRun: SeamlessPipelineRunResult? = null,
    val selfHealingReport: SelfHealingDiagnosticReport = SelfHealingDiagnosticReport(),
    val liveDiffComparison: LiveDiffComparisonResult = LiveDiffComparisonResult(),
    val isExecutiveReportPreviewVisible: Boolean = false,
    // In-App Script/JSONQuery/Unit-Test Sandbox, Hybrid Semantic Clustering, MCP Stress Simulator, Live Security Auditor & Floating HUD
    val sandboxScriptInput: String = "val items = $.projects[*].tasks\nval total = (14 + 6) * 5\nassertEquals(100, total)\nassertTrue(items.count >= 2)",
    val latestSandboxResult: SandboxExecutionResult = SandboxExecutionResult(),
    val semanticSearchQuery: String = "Multi-agent security & SQLite WAL architecture",
    val hybridSemanticHits: List<HybridSemanticSearchHit> = emptyList(),
    val semanticKnowledgeClusters: List<SemanticKnowledgeCluster> = emptyList(),
    val latestStressSimulationReport: NetworkStressSimulationReport = NetworkStressSimulationReport(),
    val latestSecurityAuditReport: SecurityAuditReport = SecurityAuditReport(),
    val bottleneckDiagnostic: SystemBottleneckDiagnostic = SystemBottleneckDiagnostic(),
    val isFloatingHudExpanded: Boolean = true,
    // Live SQLite Database Studio (CSV/JSON Export), Automated Code Refactoring Patch Generator & Critical Path (CPM) Task Balancer
    val sqliteStudioSnapshot: SqliteDatabaseStudioSnapshot = SqliteDatabaseStudioSnapshot(),
    val codeRefactorPatches: List<AutomatedCodeRefactorPatch> = emptyList(),
    val criticalPathReport: ProjectCriticalPathReport = ProjectCriticalPathReport(),
    // Modular Section Organizer & Category Filter, Global Reactive Sync Bus, Smart Deduplicator & SQLite VACUUM Optimizer
    val workspaceCategoryFilter: String = "ALL",
    val collapsedModuleIds: Set<String> = emptySet(),
    val storageCompactionReport: StorageCompactionReport = StorageCompactionReport(),
    val globalSyncPulses: List<GlobalSyncPulseEntry> = emptyList(),
    val masterCoherenceReport: MasterSystemCoherenceReport = MasterSystemCoherenceReport(),
    val workspaceIntegrityManifest: WorkspaceIntegrityManifestReport = WorkspaceIntegrityManifestReport(),
    val monteCarloRiskReport: MonteCarloRiskSimulationReport = MonteCarloRiskSimulationReport(),
    val mcpSchemaValidationResult: McpSchemaValidationResult = McpSchemaValidationResult(),
    val promptCompressionReport: PromptTokenCompressionReport = PromptTokenCompressionReport(),
    val timeTravelTimeline: List<TimeTravelDecisionSnapshot> = emptyList(),
    val activeTimeTravelSnapshotId: String = "",
    // Direct Mobile App Connection, Multi-Layer Control, Macro Studio, Daisy-Chain Relay & Bi-Directional Return Bridge
    val activeAppConnectionProtocol: AppConnectionProtocol = AppConnectionProtocol.AUTO_HYBRID,
    val selectedDaisyChainAppIds: List<String> = listOf("app_chatgpt", "app_claude", "app_deepseek", "app_gemini"),
    val latestMultiAppChainRun: MultiAppChainRelayRun = MultiAppChainRelayRun(),
    val appControlMacros: List<MobileAppControlMacro> = emptyList(),
    val directAppInjectionLogs: List<DirectAppInjectionLogEntry> = emptyList(),
    val biDirectionalReturnHistory: List<BiDirectionalReturnPayload> = emptyList(),
    // Mobile AI-on-Steroids (Local MCP Bridge, Goal/Compact/Resume Loop, Multi-Worker Sub-Agents & Folder Grants)
    val steroidsGoalSession: SteroidsGoalSession = SteroidsGoalSession(),
    val steroidsFolderGrants: List<SteroidsFolderGrant> = emptyList(),
    val steroidsSubAgentWorkers: List<SteroidsSubAgentWorker> = emptyList(),
    val steroidsMcpToolCallHistory: List<SteroidsMcpToolCall> = emptyList(),
    val steroidsDiffProposals: List<SteroidsDiffProposal> = emptyList(),
    val steroidsCompactedCapsules: List<SteroidsCompactedCapsule> = emptyList(),
    val steroidsLiveAutomationReport: SteroidsLiveAutomationCycleReport = SteroidsLiveAutomationCycleReport(),
    val steroidsSwarmRelayReport: SteroidsSwarmRelayReport = SteroidsSwarmRelayReport(),
    val steroidsControlState: SteroidsExecutionControlState = SteroidsExecutionControlState.PLAYING,
    val steroidsPowerProfile: SteroidsMobilePowerProfile = SteroidsMobilePowerProfile.BALANCED_SMART,
    val steroidsCurrentStepStageIndex: Int = 6,
    val steroidsSplitScreenModeEnabled: Boolean = true,
    val steroidsFloatingRemoteVisible: Boolean = false,
    val steroidsMobileCommandQueue: List<SteroidsMobileCommandQueueItem> = emptyList(),
    val steroidsSelfHealingReport: SteroidsSelfHealingReport = SteroidsSelfHealingReport(),
    val steroidsControlScenarios: List<SteroidsAppControlScenario> = emptyList(),
    val unifiedOmniSyncReport: UnifiedOmniSyncReport = UnifiedOmniSyncReport()
)
