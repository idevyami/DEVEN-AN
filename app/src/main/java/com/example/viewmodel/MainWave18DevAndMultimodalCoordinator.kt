package com.example.viewmodel

import android.graphics.Bitmap
import com.example.cloud.GeminiWave18DevAndAnalyticsService
import com.example.cloud.GeminiWave18Gateway
import com.example.data.DevenPersistenceManager
import com.example.models.BitmapMemoryOptimizer
import com.example.models.ConsoleMessage
import com.example.models.DevenDateFormats
import com.example.models.GeminiSpecialty
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.HistoryArchiveCategory
import com.example.models.ObsidianVaultNote
import com.example.models.PrDiffParser
import com.example.models.PrFileAiQaState
import com.example.models.ProjectTask
import com.example.models.QuickCaptureMode
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.WeeklyProductivityCalculator
import com.example.models.WeeklyProductivityUiState
import com.example.models.WorkflowDebuggerUiState
import com.example.models.WorkflowNodeDebugTrace
import com.example.models.WorkflowNodeExecutionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wave 18 Coordinator covering:
 * - Live Camera multimodal frame capture + optional Gemini 4 vision Q&A
 * - Per-file GitHub PR Diff Q&A (powered by Gemini 4 failover)
 * - Live Workflow Node Debugger (breakpoints, dry-run single-node execution, JSON traces)
 * - Weekly Productivity Analyzer (derived live metrics + structured Gemini 4 digest)
 * - Quick Capture Note/Task dialog triggered by Android Widget & App Shortcuts
 */
internal class MainWave18DevAndMultimodalCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    private val defaultGateway: GeminiWave18Gateway by lazy {
        GeminiWave18DevAndAnalyticsService()
    }
    internal var gatewayOverrideForTest: GeminiWave18Gateway? = null

    private fun activeGateway(): GeminiWave18Gateway = gatewayOverrideForTest ?: defaultGateway

    private val _prFileAiQaState = MutableStateFlow(PrFileAiQaState())
    val prFileAiQaState: StateFlow<PrFileAiQaState> = _prFileAiQaState.asStateFlow()

    private val _workflowDebuggerState = MutableStateFlow(WorkflowDebuggerUiState())
    val workflowDebuggerState: StateFlow<WorkflowDebuggerUiState> = _workflowDebuggerState.asStateFlow()

    private val _weeklyProductivityState = MutableStateFlow(WeeklyProductivityUiState())
    val weeklyProductivityState: StateFlow<WeeklyProductivityUiState> = _weeklyProductivityState.asStateFlow()

    private val _quickCaptureMode = MutableStateFlow(QuickCaptureMode.NONE)
    val quickCaptureMode: StateFlow<QuickCaptureMode> = _quickCaptureMode.asStateFlow()

    private val _liveCameraAnalyzing = MutableStateFlow(false)
    val liveCameraAnalyzing: StateFlow<Boolean> = _liveCameraAnalyzing.asStateFlow()

    private var prFileQaJob: Job? = null
    private var weeklyDigestJob: Job? = null
    private var cameraAnalysisJob: Job? = null

    fun cancelAll() {
        prFileQaJob?.cancel()
        weeklyDigestJob?.cancel()
        cameraAnalysisJob?.cancel()
    }

    // ─── Per-File GitHub PR Diff Q&A ──────────────────────────────────────────

    fun selectPrFileForAiQa(filename: String?) {
        _prFileAiQaState.update { current ->
            if (current.activeFilename == filename) current
            else PrFileAiQaState(activeFilename = filename)
        }
    }

    fun updatePrFileQuestion(text: String) {
        _prFileAiQaState.update { it.copy(questionInput = text, errorMessage = null) }
    }

    fun askGeminiAboutPrFile(file: GitHubPullRequestDiffFile, questionOverride: String? = null) {
        val inbox = vm.wave15Coordinator.githubInboxState.value
        val prNumber = inbox.selectedItem?.number ?: return
        val slug = inbox.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val isFa = _uiState.value.isPersian
        val q = (questionOverride ?: _prFileAiQaState.value.questionInput).trim()

        prFileQaJob?.cancel()
        _prFileAiQaState.update {
            it.copy(
                activeFilename = file.filename,
                questionInput = q,
                isAsking = true,
                errorMessage = null
            )
        }

        prFileQaJob = vm.vmScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    activeGateway().askAboutPrFileDiff(
                        repoSlug = slug,
                        prNumber = prNumber,
                        file = file,
                        question = q,
                        isPersian = isFa
                    )
                }
                res.onSuccess { exec ->
                    vm.livePipelineCoordinator.recordModelTelemetry(exec.modelUsed, exec.usedFallback)
                    _prFileAiQaState.update {
                        it.copy(
                            isAsking = false,
                            answerMarkdown = exec.text,
                            modelUsed = exec.modelUsed,
                            latencyMs = exec.latencyMs,
                            errorMessage = null
                        )
                    }
                    vm.wave19Coordinator.recordHistoryEntry(
                        category = HistoryArchiveCategory.PR_REVIEW,
                        title = "PR #$prNumber Q&A • ${file.filename.substringAfterLast('/')}",
                        summary = q.ifBlank { file.filename }.take(140),
                        fullContent = exec.text,
                        modelUsed = exec.modelUsed,
                        latencyMs = exec.latencyMs
                    )
                }.onFailure { err ->
                    _prFileAiQaState.update {
                        it.copy(
                            isAsking = false,
                            errorMessage = err.localizedMessage
                                ?: if (isFa) "خطا در تحلیل این فایل با Gemini 4." else "Failed to analyze file diff."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    // ─── Live Workflow Node Debugger ──────────────────────────────────────────

    fun openNodeDebugger(nodeId: String? = null) {
        val targetId = nodeId ?: _uiState.value.executableWorkflowNodes.firstOrNull()?.id
        _workflowDebuggerState.update { current ->
            current.copy(
                isOpen = true,
                activeNodeId = targetId
            )
        }
    }

    fun closeNodeDebugger() {
        _workflowDebuggerState.update { it.copy(isOpen = false) }
    }

    fun selectDebugNode(nodeId: String) {
        _workflowDebuggerState.update { it.copy(activeNodeId = nodeId) }
    }

    fun toggleDebuggerDryRun(enabled: Boolean) {
        _workflowDebuggerState.update { it.copy(dryRunMode = enabled) }
    }

    fun toggleNodeBreakpoint(nodeId: String) {
        _workflowDebuggerState.update { current ->
            val next = if (nodeId in current.breakpointNodeIds) {
                current.breakpointNodeIds - nodeId
            } else {
                current.breakpointNodeIds + nodeId
            }
            current.copy(breakpointNodeIds = next)
        }
        val isFa = _uiState.value.isPersian
        val added = nodeId in _workflowDebuggerState.value.breakpointNodeIds
        _uiState.update {
            it.copy(
                lastStatusBanner = if (isFa) {
                    if (added) "نقطه شکست (Breakpoint) روی گره فعال شد." else "نقطه شکست گره برداشته شد."
                } else {
                    if (added) "Breakpoint enabled on workflow node." else "Breakpoint cleared from workflow node."
                }
            )
        }
    }

    fun runSingleNodeDebug(nodeId: String, dryRunOverride: Boolean? = null): WorkflowNodeDebugTrace? {
        val state = _uiState.value
        val node = state.executableWorkflowNodes.firstOrNull { it.id == nodeId } ?: return null
        val dryRun = dryRunOverride ?: _workflowDebuggerState.value.dryRunMode
        val started = System.currentTimeMillis()
        val isFa = state.isPersian
        val hasBreakpoint = nodeId in _workflowDebuggerState.value.breakpointNodeIds
        val activeProj = state.projects.firstOrNull { it.id == state.activeProjectId }
        val inputJson = buildString {
            append("{\n")
            append("  \"nodeId\": \"${node.id}\",\n")
            append("  \"category\": \"${node.category.name}\",\n")
            append("  \"target\": \"${node.assignedTarget.replace("\"", "\\\"")}\",\n")
            append("  \"project\": \"${(activeProj?.name ?: "DEVEN").replace("\"", "\\\"")}\",\n")
            append("  \"condition\": \"${node.conditionExpression.replace("\"", "\\\"")}\",\n")
            append("  \"dryRun\": $dryRun\n")
            append("}")
        }

        val conditionLooksValid = node.conditionExpression.isNotBlank() &&
            !node.conditionExpression.contains("false", ignoreCase = true)
        val estimatedTokens = (node.titleEn.length + node.assignedTarget.length + node.conditionExpression.length) * 3 + 64
        val resultStatus = when {
            !conditionLooksValid -> WorkflowNodeExecutionStatus.REJECTED_RETRYING
            hasBreakpoint || node.requiresHumanApproval -> WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL
            else -> WorkflowNodeExecutionStatus.COMPLETED
        }
        val elapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        val nowLabel = WeeklyProductivityCalculator.formatNowLabel()

        val logs = buildList {
            add("[$nowLabel] INSPECT node=${node.id} order=${node.orderIndex} mode=${if (dryRun) "DRY_RUN" else "LIVE_COMMIT"}")
            add("[$nowLabel] EVAL condition=\"${node.conditionExpression}\" -> ${if (conditionLooksValid) "PASS" else "HOLD"}")
            if (hasBreakpoint) {
                add("[$nowLabel] BREAKPOINT HIT — execution paused for inspection.")
            } else if (node.requiresHumanApproval) {
                add("[$nowLabel] HUMAN_GATE active — awaiting commander approval.")
            } else {
                add("[$nowLabel] STEP OK — simulated payload validated (~$estimatedTokens est tokens).")
            }
        }

        val outputJson = buildString {
            append("{\n")
            append("  \"status\": \"${resultStatus.name}\",\n")
            append("  \"conditionPassed\": $conditionLooksValid,\n")
            append("  \"breakpointHit\": $hasBreakpoint,\n")
            append("  \"committedToGraph\": ${!dryRun},\n")
            append("  \"estimatedTokens\": $estimatedTokens\n")
            append("}")
        }

        val trace = WorkflowNodeDebugTrace(
            nodeId = node.id,
            lastStatus = resultStatus,
            lastDurationMs = elapsedMs,
            estimatedTokens = estimatedTokens,
            inputPayloadJson = inputJson,
            outputPayloadJson = outputJson,
            logs = logs,
            isDryRun = dryRun,
            errorMessage = if (!conditionLooksValid) {
                if (isFa) "شرط اجرا ارزیابی نشد (HOLD). عبارت شرط را بررسی کنید."
                else "Condition evaluated to HOLD. Review condition expression."
            } else null,
            updatedAtLabel = nowLabel
        )

        _workflowDebuggerState.update { current ->
            current.copy(
                activeNodeId = node.id,
                isStepping = false,
                tracesByNodeId = current.tracesByNodeId + (node.id to trace)
            )
        }

        if (!dryRun) {
            _uiState.update { cur ->
                val updatedNodes = cur.executableWorkflowNodes.map { n ->
                    if (n.id == node.id) {
                        n.copy(
                            status = resultStatus,
                            lastEvaluationPassed = conditionLooksValid,
                            outputSummaryFa = "دیباگ زنده: ${resultStatus.name} ($nowLabel)",
                            outputSummaryEn = "Live debug: ${resultStatus.name} ($nowLabel)"
                        )
                    } else n
                }
                vm.persistOnIo { DevenPersistenceManager.saveWorkflowGraphNodes(updatedNodes) }
                cur.copy(
                    executableWorkflowNodes = updatedNodes,
                    awaitingApprovalNodeId = if (resultStatus == WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL) node.id else cur.awaitingApprovalNodeId,
                    lastStatusBanner = if (cur.isPersian) {
                        "اجرای تکی گره «${node.titleFa}» انجام شد (${resultStatus.name})."
                    } else {
                        "Single-node debug completed for '${node.titleEn}' (${resultStatus.name})."
                    }
                )
            }
        }
        vm.wave19Coordinator.recordHistoryEntry(
            category = HistoryArchiveCategory.DEBUG_TRACE,
            title = "${if (isFa) node.titleFa else node.titleEn} (${resultStatus.name})",
            summary = if (dryRun) "Dry-Run • ${elapsedMs}ms • ~$estimatedTokens tok" else "Live Commit • ${elapsedMs}ms",
            fullContent = "${logs.joinToString("\n")}\n\nINPUT:\n$inputJson\n\nOUTPUT:\n$outputJson",
            modelUsed = "local-debugger",
            latencyMs = elapsedMs
        )
        return trace
    }

    // ─── Weekly Productivity Analyzer ─────────────────────────────────────────

    fun setWeeklyProductivityExpanded(expanded: Boolean) {
        _weeklyProductivityState.update { it.copy(isExpanded = expanded) }
    }

    fun generateWeeklyProductivityDigest() {
        val state = _uiState.value
        val isFa = state.isPersian
        val snapshot = WeeklyProductivityCalculator.buildSnapshot(state.projects, isFa)
        val projectSummaries = state.projects.map { proj ->
            val done = proj.tasks.count { it.isCompleted || it.kanbanStage == TaskKanbanStage.DONE }
            val highOpen = proj.tasks.count { !it.isCompleted && it.priority == TaskPriority.HIGH }
            "- ${proj.name}: $done/${proj.tasks.size} done, $highOpen high-priority open"
        }

        weeklyDigestJob?.cancel()
        _weeklyProductivityState.update {
            it.copy(isExpanded = true, isAnalyzing = true, errorMessage = null)
        }

        weeklyDigestJob = vm.vmScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    activeGateway().analyzeWeeklyProductivity(
                        snapshot = snapshot,
                        projectSummaries = projectSummaries,
                        isPersian = isFa
                    )
                }
                res.onSuccess { digest ->
                    vm.livePipelineCoordinator.recordModelTelemetry(digest.modelUsed, digest.usedFallback)
                    _weeklyProductivityState.update {
                        it.copy(isAnalyzing = false, digest = digest, errorMessage = null)
                    }
                    vm.wave19Coordinator.recordHistoryEntry(
                        category = HistoryArchiveCategory.WEEKLY_DIGEST,
                        title = if (isFa) "خلاصه هفتگی پروژه‌ها" else "Weekly Productivity Digest",
                        summary = digest.weeklySummary.take(180),
                        fullContent = buildString {
                            appendLine(digest.weeklySummary)
                            if (digest.completionForecast.isNotBlank()) {
                                appendLine()
                                appendLine(digest.completionForecast)
                            }
                            if (digest.priorityActions.isNotEmpty()) {
                                appendLine()
                                digest.priorityActions.forEach { appendLine("- $it") }
                            }
                        }.trim(),
                        modelUsed = digest.modelUsed,
                        latencyMs = digest.latencyMs
                    )
                    _uiState.update { cur ->
                        cur.copy(
                            lastStatusBanner = if (cur.isPersian) {
                                "خلاصه هوشمند هفتگی پروژه‌ها آماده شد (${digest.latencyMs}ms)."
                            } else {
                                "AI weekly productivity digest ready (${digest.latencyMs}ms)."
                            }
                        )
                    }
                }.onFailure { err ->
                    _weeklyProductivityState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = err.localizedMessage
                                ?: if (isFa) "تولید خلاصه هفتگی ناموفق بود." else "Weekly productivity analysis failed."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    // ─── Live Camera Frame Capture & Multimodal Gemini 4 Analysis ─────────────

    fun handleLiveCameraCapture(
        bitmap: Bitmap,
        prompt: String,
        analyzeImmediatelyWithGemini: Boolean
    ) {
        val optimized = BitmapMemoryOptimizer.downsampleIfNeeded(bitmap)
        val label = "camera_${DevenDateFormats.nowCompactTime()}.jpg"
        vm.attachConsolePhotoBitmap(optimized, label = label)

        if (!analyzeImmediatelyWithGemini) return

        val isFa = _uiState.value.isPersian
        val cleanPrompt = prompt.trim().ifBlank {
            if (isFa) "این تصویر زنده دوربین را از نظر فنی و مهندسی تحلیل کن."
            else "Analyze this live camera frame from an engineering perspective."
        }
        val ts = DevenDateFormats.nowTimeMinute()
        val userMsg = ConsoleMessage(
            id = "cam_u_${System.currentTimeMillis()}",
            sender = if (isFa) "فرمانده" else "Commander",
            content = "📷 $cleanPrompt",
            timestamp = ts,
            isUser = true,
            actionBadge = "LIVE CAM"
        )
        _uiState.update { cur ->
            val next = cur.consoleMessages + userMsg
            vm.persistOnIo { DevenPersistenceManager.saveConsoleMessages(next) }
            cur.copy(
                consoleMessages = next,
                lastStatusBanner = if (cur.isPersian) "در حال تحلیل زنده تصویر دوربین با Gemini 4..." else "Analyzing live camera frame with Gemini 4..."
            )
        }

        _liveCameraAnalyzing.value = true
        cameraAnalysisJob?.cancel()
        cameraAnalysisJob = vm.vmScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    activeGateway().analyzeLiveCameraFrame(optimized, cleanPrompt, isFa)
                }
                res.onSuccess { exec ->
                    vm.livePipelineCoordinator.recordModelTelemetry(exec.modelUsed, exec.usedFallback)
                    val aiMsg = ConsoleMessage(
                        id = "cam_ai_${System.currentTimeMillis()}",
                        sender = "Gemini 4 Vision (${exec.modelUsed})",
                        content = exec.text,
                        timestamp = DevenDateFormats.nowTimeMinute(),
                        isUser = false,
                        actionTitle = if (isFa) "تحلیل زنده تصویر دوربین" else "Live Camera Analysis",
                        actionBadge = "${exec.latencyMs}ms"
                    )
                    _uiState.update { cur ->
                        val next = cur.consoleMessages + aiMsg
                        vm.persistOnIo { DevenPersistenceManager.saveConsoleMessages(next) }
                        cur.copy(
                            consoleMessages = next,
                            lastStatusBanner = if (cur.isPersian) {
                                "تحلیل زنده تصویر آماده شد (${exec.latencyMs}ms)."
                            } else {
                                "Live vision analysis ready (${exec.latencyMs}ms)."
                            }
                        )
                    }
                    vm.wave13Coordinator.clearPendingConsoleImage()
                    vm.wave19Coordinator.recordHistoryEntry(
                        category = HistoryArchiveCategory.VISION,
                        title = if (isFa) "تحلیل تصویر زنده دوربین" else "Live Camera Vision Analysis",
                        summary = cleanPrompt.take(140),
                        fullContent = exec.text,
                        modelUsed = exec.modelUsed,
                        latencyMs = exec.latencyMs
                    )
                }.onFailure { err ->
                    val errText = err.localizedMessage
                        ?: if (isFa) "تحلیل تصویر دوربین ناموفق بود." else "Live camera analysis failed."
                    _uiState.update { it.copy(lastStatusBanner = errText) }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _liveCameraAnalyzing.value = false
            }
        }
    }

    // ─── Quick Capture (Widget / Launcher App Shortcuts) ──────────────────────

    fun openQuickCapture(mode: QuickCaptureMode) {
        _quickCaptureMode.value = mode
    }

    fun closeQuickCapture() {
        _quickCaptureMode.value = QuickCaptureMode.NONE
    }

    fun submitQuickNote(title: String, body: String, folder: String = "01-QuickCapture"): ObsidianVaultNote? {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isBlank() && cleanBody.isBlank()) return null

        val ts = System.currentTimeMillis()
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val finalTitle = cleanTitle.ifBlank {
            if (_uiState.value.isPersian) "یادداشت سریع • $stamp" else "Quick Note • $stamp"
        }
        val note = ObsidianVaultNote(
            id = "obs_quick_$ts",
            title = finalTitle,
            folder = folder.ifBlank { "01-QuickCapture" },
            tags = listOf("#quick-capture", "#deven"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
            yamlFrontmatter = "---\ntype: quick-note\ncreated: $stamp\n---",
            markdownBody = cleanBody.ifBlank { "# $finalTitle\n\n" },
            syncTier = "Tier 1 • Local-First Vault",
            updatedAt = stamp
        )
        _uiState.update { cur ->
            val updated = listOf(note) + cur.obsidianNotes
            vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updated) }
            cur.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = note.id,
                lastStatusBanner = if (cur.isPersian) {
                    "یادداشت سریع «$finalTitle» در خزانه ذخیره شد."
                } else {
                    "Saved quick note '$finalTitle' to Vault."
                }
            )
        }
        _quickCaptureMode.value = QuickCaptureMode.NONE
        return note
    }

    fun submitQuickTask(
        projectId: String?,
        title: String,
        priority: TaskPriority = TaskPriority.MEDIUM
    ): ProjectTask? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null

        val state = _uiState.value
        val targetProjectId = projectId?.takeIf { id -> state.projects.any { it.id == id } }
            ?: state.activeProjectId
            ?: state.projects.firstOrNull()?.id
            ?: return null

        val newTask = ProjectTask(
            id = "task_quick_${System.currentTimeMillis()}",
            title = cleanTitle,
            category = "QUICK",
            priority = priority,
            isCompleted = false,
            assignedSpecialty = GeminiSpecialty.ORCHESTRATOR,
            kanbanStage = TaskKanbanStage.TODO
        )

        _uiState.update { cur ->
            val updatedProjects = cur.projects.map { proj ->
                if (proj.id == targetProjectId) {
                    proj.copy(tasks = listOf(newTask) + proj.tasks)
                } else proj
            }
            vm.persistOnIo { DevenPersistenceManager.saveProjects(updatedProjects) }
            val projName = updatedProjects.firstOrNull { it.id == targetProjectId }?.name ?: "Project"
            cur.copy(
                projects = updatedProjects,
                activeProjectId = targetProjectId,
                lastStatusBanner = if (cur.isPersian) {
                    "تسک «$cleanTitle» به پروژه «$projName» اضافه شد."
                } else {
                    "Added task '$cleanTitle' to '$projName'."
                }
            )
        }
        _quickCaptureMode.value = QuickCaptureMode.NONE
        return newTask
    }

    fun clearDiffCache(): Int = PrDiffParser.clearCache()
}
