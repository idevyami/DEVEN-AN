package com.example.viewmodel

import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import com.example.models.DeviceVerificationStepItem
import com.example.models.MainUiState
import com.example.models.PromptRevisionSnapshot
import com.example.models.SavedWorkflowGraphSnapshot
import com.example.models.ScopedProductivityOperation
import com.example.models.WorkflowExecutionRunRecord

/**
 * Post-hydration enrichment and default productivity operation builders
 * extracted from [MainInitialStateFactory] to keep state construction modular.
 */
internal object MainInitialStateHydrationSupport {

    fun defaultScopedProductivityOps(): List<ScopedProductivityOperation> = listOf(
        ScopedProductivityOperation(
            id = "op_gh_inspect_tree",
            serviceBadge = "GITHUB • READ_ONLY",
            operationNameFa = "بازرسی ساختار مخزن و تطابق پیاده‌سازی با نیازمندی‌ها",
            operationNameEn = "Inspect Repository Tree & Compare Implementation vs Specs",
            accessLevelBadge = "READ_ONLY (SAFE)",
            requiresWriteApproval = false,
            isWriteApproved = true,
            lastExecutionSummaryFa = "ساختار مخزن، لیست PRها و وضعیت تست‌های واحد بدون تغییر در کد بررسی شد.",
            lastExecutionSummaryEn = "Inspected repository tree, PR list & unit test status without mutating code.",
            lastExecutedAt = "20:16:00"
        ),
        ScopedProductivityOperation(
            id = "op_gh_create_pr_report",
            serviceBadge = "GITHUB • WRITE_GATED",
            operationNameFa = "ایجاد گزارش پیشرفت و ثبت کامنت ممیزی روی Pull Request",
            operationNameEn = "Publish Progress Report & Audit Comment on Pull Request",
            accessLevelBadge = "WRITE_REQUIRES_APPROVAL",
            requiresWriteApproval = true,
            isWriteApproved = false,
            lastExecutionSummaryFa = "منتظر تایید صریح فرمانده پیش از ارسال هرگونه تغییر به مخزن GitHub.",
            lastExecutionSummaryEn = "Awaiting explicit operator approval before writing to GitHub repository.",
            lastExecutedAt = "20:16:05"
        ),
        ScopedProductivityOperation(
            id = "op_gws_read_docs",
            serviceBadge = "WORKSPACE • READ_ONLY",
            operationNameFa = "خلاصه‌سازی اسناد مجاز Google Docs و استخراج لیست تسک‌ها",
            operationNameEn = "Summarize Authorized Google Docs & Extract Actionable Tasks",
            accessLevelBadge = "READ_ONLY (SAFE)",
            requiresWriteApproval = false,
            isWriteApproved = true,
            lastExecutionSummaryFa = "خلاصه اسناد پروژه با حداقل سطح دسترسی (Least-Privilege Read) استخراج شد.",
            lastExecutionSummaryEn = "Summarized authorized project docs using least-privilege read scope.",
            lastExecutedAt = "20:16:10"
        ),
        ScopedProductivityOperation(
            id = "op_gws_write_calendar_report",
            serviceBadge = "WORKSPACE • WRITE_GATED",
            operationNameFa = "ثبت برنامه زمانی انتشار و ایجاد سند گزارش نهایی در Workspace",
            operationNameEn = "Create Release Schedule Event & Publish Executive Report Doc",
            accessLevelBadge = "WRITE_REQUIRES_APPROVAL",
            requiresWriteApproval = true,
            isWriteApproved = false,
            lastExecutionSummaryFa = "تفکیک خواندن از نوشتن فعال است؛ عملیات نوشتن منتظر تایید صریح کاربر است.",
            lastExecutionSummaryEn = "Read/Write separation active; consequential write awaits explicit approval.",
            lastExecutedAt = "20:16:15"
        )
    )

    fun enrichHydratedState(hydratedState: MainUiState): MainUiState {
        val matrix = DevenPersistenceManager.evaluateEvn15PointAcceptanceMatrix(hydratedState)
        val withMatrix = hydratedState.copy(acceptanceCriteriaMatrix = matrix)
        val firstPrompt = withMatrix.compiledPrompts.firstOrNull()
        val initialRevisions = if (firstPrompt != null) {
            listOf(
                PromptRevisionSnapshot(
                    id = "rev_init_v1_0",
                    promptArtifactId = firstPrompt.id,
                    versionTag = firstPrompt.versionTag,
                    targetAgent = firstPrompt.targetAgent,
                    refinementFocusNote = "Initial Baseline Synthesis (Tier 1+2+3 Memory + MCP)",
                    compiledElevenSectionSpec = firstPrompt.compiledContent,
                    includedFactsCount = firstPrompt.includedMemoryIds.size,
                    includedCouncilSynthesis = true,
                    qualityScore = firstPrompt.qualityScore,
                    timestamp = "20:10:00"
                )
            )
        } else emptyList()

        val initialWorkflowSnapshots = listOf(
            SavedWorkflowGraphSnapshot(
                id = "wfsnap_default_council_pipeline",
                projectId = withMatrix.activeProjectId,
                titleFa = "خط لوله استاندارد ۶ مرحله‌ای شورا، درگاه تایید و کامپایل پرامپت",
                titleEn = "Standard 6-Stage Council, Human Approval Gate & Prompt Forge Pipeline",
                policyBadge = withMatrix.activeWorkflowPolicy.badge,
                nodesCount = withMatrix.executableWorkflowNodes.size,
                serializedNodesJson = DevenPersistenceManager.serializeWorkflowNodesToJson(withMatrix.executableWorkflowNodes),
                savedAt = "20:12:00"
            )
        )

        val initialWorkflowRuns = listOf(
            WorkflowExecutionRunRecord(
                id = "wfrun_init_01",
                workflowTitle = "Standard 6-Stage Council & Prompt Forge Pipeline",
                projectId = withMatrix.activeProjectId,
                policyUsedBadge = withMatrix.activeWorkflowPolicy.badge,
                resultStateBadge = "COMPLETED (0 RETRIES)",
                executedNodesCount = withMatrix.executableWorkflowNodes.size,
                retriesPerformed = 0,
                durationMs = 840L,
                summaryFa = "اجرای کامل زنجیره ۶ گره با رعایت درگاه تایید انسانی و ثبت خروجی در حافظه پروژه.",
                summaryEn = "Completed 6-node chain with human approval gate enforcement and memory persistence.",
                timestamp = "20:14:30"
            )
        )

        val initialDeviceRunbook = listOf(
            DeviceVerificationStepItem(
                id = "dev_step_1_a11y_service",
                stepIndex = 1,
                titleFa = "۱. اتصال سرویس دسترسی‌پذیری اندروید (WorkflowAccessibilityService)",
                titleEn = "1. Android Accessibility Service Binding (WorkflowAccessibilityService)",
                targetSubsystemBadge = "A11Y SERVICE",
                verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                isVerified = true,
                manualInstructionFa = "در تنظیمات اندروید > Accessibility، سرویس DEVEN را فعال کنید تا رویدادهای TYPE_WINDOW_STATE_CHANGED دریافت شوند.",
                manualInstructionEn = "Enable DEVEN in Android Settings > Accessibility to receive live window state & node trees.",
                lastCheckedAt = "20:15:00"
            ),
            DeviceVerificationStepItem(
                id = "dev_step_2_pkg_launch",
                stepIndex = 2,
                titleFa = "۲. پرتاب اپ مقصد و تایید تغییر پنجره فعال (Package Launch & Transition)",
                titleEn = "2. Target AI App Launch & Window Transition Verification",
                targetSubsystemBadge = "PACKAGE LAUNCHER",
                verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                isVerified = true,
                manualInstructionFa = "از پنل شورا دکمه Launch اپ (مانند ChatGPT/Claude) را بزنید یا در غیاب اپ، fallback وب ایمن را بررسی کنید.",
                manualInstructionEn = "Trigger app launch via PackageManager or verify disclosed Web Fallback transition.",
                lastCheckedAt = "20:15:10"
            ),
            DeviceVerificationStepItem(
                id = "dev_step_3_input_send",
                stepIndex = 3,
                titleFa = "۳. تطبیق امضای فیلد ورودی و دکمه ارسال (Teach Mode Input & Send)",
                titleEn = "3. Input Field & Send Button Signature Match (Teach Mode)",
                targetSubsystemBadge = "TEACH REGISTRY",
                verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                isVerified = true,
                manualInstructionFa = "در صورت تغییر نسخه اپ و کاهش اطمینان زیر ۸۰٪، بازرس زنده اتوماسیون را متوقف کرده و درخواست بازکالیبراسیون می‌دهد.",
                manualInstructionEn = "If app update causes selector drift (<80% confidence), automation pauses safely for recalibration.",
                lastCheckedAt = "20:15:20"
            ),
            DeviceVerificationStepItem(
                id = "dev_step_4_stability_extract",
                stepIndex = 4,
                titleFa = "۴. تشخیص تکمیل تولید پاسخ و استخراج متن (Stability Window & Extraction)",
                titleEn = "4. Generation Completion Stability Window & Response Extraction",
                targetSubsystemBadge = "STABILITY ENGINE",
                verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                isVerified = true,
                manualInstructionFa = "عدم تغییر صفحه به‌تنهایی معیار اتمام نیست؛ سیستم نشانگرهای در حال تایپ و پنجره پایداری ۱۰۰٪ را بررسی می‌کند.",
                manualInstructionEn = "UI inactivity alone is never treated as completion; verifies indicator absence + 100% stability window.",
                lastCheckedAt = "20:15:30"
            )
        )

        DevenAdvancedSystemsEngine.rebuildFtsIndex(
            notes = withMatrix.obsidianNotes,
            memories = withMatrix.memories,
            prompts = withMatrix.compiledPrompts,
            projects = withMatrix.projects
        )
        val initialFtsResults = DevenAdvancedSystemsEngine.searchFtsIndex(
            rawQuery = "",
            categoryFilter = "ALL",
            stateFallback = withMatrix
        )
        val initialHwTelemetry = DevenAdvancedSystemsEngine.collectDeviceHardwareTelemetry()
        val initialTerminal = listOf(
            DevenAdvancedSystemsEngine.executeTerminalCommand("sysinfo", withMatrix),
            DevenAdvancedSystemsEngine.executeTerminalCommand("ls vault", withMatrix)
        )
        val initialGitHubInspection = DevenAdvancedSystemsEngine.inspectGitHubRepoOrLocalCodebase(
            repoSlug = "google/gson",
            branch = "main",
            state = withMatrix
        )
        val initialChainSteps = DevenAdvancedSystemsEngine.executeChainedPromptWithCodeVerification(
            directive = withMatrix.forgeDirectiveInput,
            state = withMatrix
        )
        val initialBenchmarks = DevenAdvancedSystemsEngine.runLiveMultiModelBenchmark(
            directive = withMatrix.forgeDirectiveInput,
            state = withMatrix
        )
        val initialBackup = DevenAdvancedSystemsEngine.createEncryptedWorkspaceBackup(
            passphrase = "deven-vault-master-key",
            label = "Initial AES-256-GCM Boot Snapshot",
            state = withMatrix
        )
        val initialScheduledJobs = DevenAdvancedSystemsEngine.defaultScheduledAutomationJobs()
        DevenAdvancedSystemsEngine.createSafeRestorePoint(withMatrix)
        val initialPerfTelemetry = DevenAdvancedSystemsEngine.collectPerformanceTelemetry()
        val (initialSelfHealing, repairedNodes) = DevenAdvancedSystemsEngine.runSelfHealingDiagnosticAndRepair(
            state = withMatrix
        )
        val initialDiff = DevenAdvancedSystemsEngine.computeLiveDiffComparison(
            leftTitle = "Prompt Baseline v1 (Raw Directive)",
            leftContent = withMatrix.forgeDirectiveInput + "\n# Constraint: Standard Execution",
            rightTitle = "Prompt Refined v2 (Council + AST Hardened)",
            rightContent = (initialChainSteps.lastOrNull()?.synthesizedOutput ?: withMatrix.forgeDirectiveInput) +
                "\n# Constraint: SQLite WAL + LRU Cache + Zero-Seam Pipeline"
        )
        val initialSandbox = DevenAdvancedSystemsEngine.executeHybridScriptAndUnitTestSandbox(
            scriptSource = withMatrix.sandboxScriptInput,
            state = withMatrix
        )
        val (initialSemanticHits, initialClusters) = DevenAdvancedSystemsEngine.executeHybridSemanticSearchAndClustering(
            query = withMatrix.semanticSearchQuery,
            state = withMatrix
        )
        val initialStressReport = DevenAdvancedSystemsEngine.runNetworkStressAndChaosSimulation(
            concurrencyLevel = 36,
            totalRequests = 180,
            state = withMatrix
        )
        val initialSecurityAudit = DevenAdvancedSystemsEngine.runLiveSecurityAuditAndPrivacyScan(
            state = withMatrix,
            autoSanitize = true
        )
        val initialBottleneck = DevenAdvancedSystemsEngine.analyzeSystemBottlenecks(withMatrix)
        val initialSqliteStudio = DevenAdvancedSystemsEngine.inspectSqliteDatabaseAndExportCsvJson(
            state = withMatrix,
            exportFiles = true
        )
        val initialRefactorPatches = DevenAdvancedSystemsEngine.generateAutomatedCodeRefactorPatches()
        val (initialCpmReport, _) = DevenAdvancedSystemsEngine.analyzeProjectCriticalPathAndBalance(
            projects = withMatrix.projects
        )
        val (initialCompaction, _) = DevenAdvancedSystemsEngine.runSmartStorageCompactionAndSqliteVacuum(
            state = withMatrix
        )
        val initialSyncPulse = DevenAdvancedSystemsEngine.emitGlobalSyncPulse(
            sourceSubsystem = "BOOT_HARMONIZER",
            state = withMatrix
        )
        val initialCoherence = DevenAdvancedSystemsEngine.computeMasterSystemCoherenceReport(
            state = withMatrix,
            compaction = initialCompaction,
            latestPulse = initialSyncPulse
        )
        val (initialShaManifest, _) = DevenAdvancedSystemsEngine.computeWorkspaceIntegrityManifestAndResolveOrphans(
            state = withMatrix,
            autoResolveOrphans = false
        )
        val initialMonteCarlo = DevenAdvancedSystemsEngine.runMonteCarloProjectRiskSimulation(
            projects = withMatrix.projects,
            trials = 1000
        )
        val initialSchemaVal = DevenAdvancedSystemsEngine.validateMcpPayloadAgainstJsonSchema(
            serverId = "mcp_obsidian",
            toolName = "upsert_obsidian_note",
            rawJsonPayload = """{"title": "DEVEN Core Spec", "folder": "01_Graph", "tags": ["#deven", "#verified"]}"""
        )
        val (initialPromptComp, _) = DevenAdvancedSystemsEngine.compressPromptWithSemanticLockPreservation(
            prompt = withMatrix.compiledPrompts.first(),
            memories = withMatrix.memories
        )
        val initialTimeTravelSnap = DevenAdvancedSystemsEngine.captureTimeTravelDecisionSnapshot(
            state = withMatrix,
            eventLabelFa = "نقطه آغازین راه‌اندازی هسته DEVEN",
            eventLabelEn = "Initial DEVEN Boot Baseline Snapshot",
            triggerSubsystem = "BOOT_NEXUS"
        )
        val initialMacros = DevenAdvancedSystemsEngine.defaultMobileAppControlMacros(
            installedApps = withMatrix.installedAiApps
        )
        val initialSteroidsFolders = DevenAdvancedSystemsEngine.defaultSteroidsFolderGrants()
        val initialSteroidsWorkers = DevenAdvancedSystemsEngine.defaultSteroidsSubAgentWorkers(
            installedApps = withMatrix.installedAiApps
        )
        val (initialSteroidsTools, initialSteroidsDiffs) =
            DevenAdvancedSystemsEngine.defaultSteroidsToolCallsAndDiffProposals()
        val initialSteroidsCommandQueue =
            DevenAdvancedSystemsEngine.createDefaultSteroidsMobileCommandQueue()
        val initialSteroidsScenarios =
            DevenAdvancedSystemsEngine.createDefaultSteroidsControlScenarios()

        return withMatrix.copy(
            executableWorkflowNodes = repairedNodes,
            promptRevisionHistory = initialRevisions,
            savedWorkflowGraphSnapshots = initialWorkflowSnapshots,
            workflowExecutionHistory = initialWorkflowRuns,
            deviceVerificationRunbook = initialDeviceRunbook,
            terminalHistory = initialTerminal,
            ftsSearchResults = initialFtsResults,
            deviceHardwareTelemetry = initialHwTelemetry,
            githubRepoInspection = initialGitHubInspection,
            promptChainSteps = initialChainSteps,
            modelBenchmarks = initialBenchmarks,
            encryptedBackups = listOf(initialBackup),
            scheduledAutomationJobs = initialScheduledJobs,
            performanceTelemetry = initialPerfTelemetry,
            selfHealingReport = initialSelfHealing,
            liveDiffComparison = initialDiff,
            latestSandboxResult = initialSandbox,
            hybridSemanticHits = initialSemanticHits,
            semanticKnowledgeClusters = initialClusters,
            latestStressSimulationReport = initialStressReport,
            latestSecurityAuditReport = initialSecurityAudit,
            bottleneckDiagnostic = initialBottleneck,
            sqliteStudioSnapshot = initialSqliteStudio,
            codeRefactorPatches = initialRefactorPatches,
            criticalPathReport = initialCpmReport,
            storageCompactionReport = initialCompaction,
            globalSyncPulses = listOf(initialSyncPulse),
            masterCoherenceReport = initialCoherence,
            workspaceIntegrityManifest = initialShaManifest,
            monteCarloRiskReport = initialMonteCarlo,
            mcpSchemaValidationResult = initialSchemaVal,
            promptCompressionReport = initialPromptComp,
            timeTravelTimeline = listOf(initialTimeTravelSnap),
            activeTimeTravelSnapshotId = initialTimeTravelSnap.id,
            appControlMacros = initialMacros,
            steroidsFolderGrants = initialSteroidsFolders,
            steroidsSubAgentWorkers = initialSteroidsWorkers,
            steroidsMcpToolCallHistory = initialSteroidsTools,
            steroidsDiffProposals = initialSteroidsDiffs,
            steroidsMobileCommandQueue = initialSteroidsCommandQueue,
            steroidsControlScenarios = initialSteroidsScenarios,
            checkpointSnapshots = listOf(
                DevenPersistenceManager.buildExecutionCheckpointSnapshot(withMatrix)
            )
        )
    }
}
