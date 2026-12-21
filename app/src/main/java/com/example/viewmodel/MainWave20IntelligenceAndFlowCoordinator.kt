package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.DevenPersistenceManager
import com.example.models.ChatThreadFolderHelper
import com.example.models.CombinedReportBuilder
import com.example.models.CombinedReportConfig
import com.example.models.CompletedFocusRecord
import com.example.models.DualDiffResult
import com.example.models.FocusSessionMode
import com.example.models.FocusSessionState
import com.example.models.HistoryArchiveCategory
import com.example.models.ObsidianVaultNote
import com.example.models.TaskPriority
import com.example.models.TaskReminderRepeat
import com.example.models.TextDualDiffEngine
import com.example.models.VaultNoteVersionSnapshot
import com.example.models.VaultVersionCodec
import com.example.models.WeeklyProductivityCalculator
import com.example.models.WorkflowNodeExecutionStatus
import com.example.models.WorkflowPriorityRule
import com.example.models.WorkflowRuleAction
import com.example.models.WorkflowRuleTrigger
import com.example.nativeops.DevenDocumentExporter
import com.example.nativeops.DocumentExportFormat
import com.example.nativeops.TaskReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import com.example.models.DevenDateFormats
import java.io.File

private const val FOCUS_TIMER_WORK_KEY = "focus_timer_complete"

/**
 * Wave 20 Coordinator managing:
 * - Focus Mode & Pomodoro Timer (WorkManager completion alert, persisted state & history)
 * - Combined Project + Vault + AI History Report Exporter (native PDF/Markdown + Vault + Share)
 * - Vault Note Version Snapshots & Dual Side-by-Side Diff Viewer State
 * - Priority-Based Workflow Automation Rules
 * - Console Chat Thread Folders, Pinning & Filtering
 */
internal class MainWave20IntelligenceAndFlowCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    // ─── Focus / Pomodoro State ───────────────────────────────────────────────

    private val _focusSession = MutableStateFlow(DevenPersistenceManager.loadFocusSessionState())
    val focusSession: StateFlow<FocusSessionState> = _focusSession.asStateFlow()

    private val _completedFocusHistory = MutableStateFlow(DevenPersistenceManager.loadCompletedFocusHistory())
    val completedFocusHistory: StateFlow<List<CompletedFocusRecord>> = _completedFocusHistory.asStateFlow()

    // ─── Combined Report Dialog ───────────────────────────────────────────────

    private val _isCombinedReportDialogOpen = MutableStateFlow(false)
    val isCombinedReportDialogOpen: StateFlow<Boolean> = _isCombinedReportDialogOpen.asStateFlow()

    // ─── Vault Version Snapshots & Dual Diff Viewer ───────────────────────────

    private val _vaultNoteVersions = MutableStateFlow(DevenPersistenceManager.loadVaultNoteVersions())
    val vaultNoteVersions: StateFlow<List<VaultNoteVersionSnapshot>> = _vaultNoteVersions.asStateFlow()

    private val _activeDualDiff = MutableStateFlow<DualDiffResult?>(null)
    val activeDualDiff: StateFlow<DualDiffResult?> = _activeDualDiff.asStateFlow()

    // ─── Priority-Based Workflow Rules ────────────────────────────────────────

    private val _workflowPriorityRules = MutableStateFlow(DevenPersistenceManager.loadWorkflowPriorityRules())
    val workflowPriorityRules: StateFlow<List<WorkflowPriorityRule>> = _workflowPriorityRules.asStateFlow()

    // ─── Console Chat Thread Folders & Filter State ───────────────────────────

    private val _chatThreadFolders = MutableStateFlow(DevenPersistenceManager.loadChatThreadFolders())
    val chatThreadFolders: StateFlow<List<String>> = _chatThreadFolders.asStateFlow()

    private val _selectedChatFolderFilter = MutableStateFlow("ALL")
    val selectedChatFolderFilter: StateFlow<String> = _selectedChatFolderFilter.asStateFlow()

    private val _chatPinnedOnlyFilter = MutableStateFlow(false)
    val chatPinnedOnlyFilter: StateFlow<Boolean> = _chatPinnedOnlyFilter.asStateFlow()

    private val _chatThreadSearchQuery = MutableStateFlow("")
    val chatThreadSearchQuery: StateFlow<String> = _chatThreadSearchQuery.asStateFlow()

    private val _isChatFoldersDialogOpen = MutableStateFlow(false)
    val isChatFoldersDialogOpen: StateFlow<Boolean> = _isChatFoldersDialogOpen.asStateFlow()

    fun cancelAll() {
        // No long-running background coroutine jobs owned directly here.
    }

    // ─── 1. Focus Mode & Pomodoro Timer ───────────────────────────────────────

    fun openFocusTimer(projectId: String?, taskId: String?, taskTitle: String) {
        _focusSession.update { cur ->
            val next = if (!cur.isRunning && !cur.isPaused) {
                cur.copy(
                    isDialogOpen = true,
                    projectId = projectId,
                    taskId = taskId,
                    taskTitle = taskTitle.ifBlank { cur.taskTitle }
                )
            } else {
                cur.copy(
                    isDialogOpen = true,
                    projectId = projectId ?: cur.projectId,
                    taskId = taskId ?: cur.taskId,
                    taskTitle = taskTitle.ifBlank { cur.taskTitle }
                )
            }
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
    }

    fun closeFocusTimer() {
        _focusSession.update { it.copy(isDialogOpen = false) }
    }

    fun setFocusDuration(minutes: Int, mode: FocusSessionMode) {
        val safeMinutes = minutes.coerceIn(1, 180)
        _focusSession.update { cur ->
            val next = cur.copy(
                mode = mode,
                durationMinutes = safeMinutes,
                isRunning = false,
                isPaused = false,
                targetEndTimeMillis = 0L,
                remainingMillisWhenPaused = safeMinutes * 60_000L
            )
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
    }

    fun setFocusCompletionAlertEnabled(enabled: Boolean) {
        _focusSession.update { cur ->
            val next = cur.copy(scheduleCompletionAlert = enabled)
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
    }

    fun startOrResumeFocus(context: Context?, nowMillis: Long = System.currentTimeMillis()) {
        _focusSession.update { cur ->
            val baseRemaining = cur.computeRemainingMillis(nowMillis)
                .takeIf { it > 0L } ?: (cur.durationMinutes * 60_000L)
            val endMillis = nowMillis + baseRemaining
            val next = cur.copy(
                isRunning = true,
                isPaused = false,
                targetEndTimeMillis = endMillis,
                remainingMillisWhenPaused = baseRemaining
            )
            if (context != null && next.scheduleCompletionAlert) {
                val delayMinutes = ((baseRemaining + 59_999L) / 60_000L).coerceAtLeast(1L)
                val title = next.taskTitle.ifBlank {
                    if (_uiState.value.isPersian) "پایان جلسه تمرکز پومودورو" else "Pomodoro focus session complete"
                }
                TaskReminderScheduler.scheduleReminder(
                    context = context,
                    taskId = FOCUS_TIMER_WORK_KEY,
                    taskTitle = title,
                    delayMinutes = delayMinutes,
                    repeat = TaskReminderRepeat.NONE,
                    isPersian = _uiState.value.isPersian
                )
            }
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
    }

    fun pauseFocus(context: Context?, nowMillis: Long = System.currentTimeMillis()) {
        if (context != null) {
            TaskReminderScheduler.cancelReminder(context, FOCUS_TIMER_WORK_KEY)
        }
        _focusSession.update { cur ->
            val remaining = cur.computeRemainingMillis(nowMillis)
            val next = cur.copy(
                isRunning = false,
                isPaused = true,
                targetEndTimeMillis = 0L,
                remainingMillisWhenPaused = remaining
            )
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
    }

    fun resetFocus(context: Context?) {
        if (context != null) {
            TaskReminderScheduler.cancelReminder(context, FOCUS_TIMER_WORK_KEY)
        }
        _focusSession.update { cur ->
            val next = cur.copy(
                isRunning = false,
                isPaused = false,
                targetEndTimeMillis = 0L,
                remainingMillisWhenPaused = cur.durationMinutes * 60_000L
            )
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
    }

    fun completeFocusSessionNow(context: Context?): CompletedFocusRecord {
        if (context != null) {
            TaskReminderScheduler.cancelReminder(context, FOCUS_TIMER_WORK_KEY)
        }
        val current = _focusSession.value
        val record = CompletedFocusRecord(
            id = "focus_${System.nanoTime()}",
            taskId = current.taskId.orEmpty(),
            taskTitle = current.taskTitle.ifBlank { "DEVEN Focus" },
            durationMinutes = current.durationMinutes,
            mode = current.mode,
            completedAtLabel = WeeklyProductivityCalculator.formatNowLabel(),
            projectId = current.projectId ?: _uiState.value.activeProjectId,
            dayKey = com.example.models.FocusAnalyticsCalculator.todayDayKey()
        )
        _completedFocusHistory.update { list ->
            val updated = (listOf(record) + list).take(40)
            vm.persistOnIo { DevenPersistenceManager.saveCompletedFocusHistory(updated) }
            updated
        }
        _focusSession.update { cur ->
            val nextPair = if (cur.autoCycleEnabled) {
                com.example.models.FocusTelemetryCalculator.nextAutoCycleTarget(current.mode)
            } else null
            val next = cur.copy(
                isRunning = false,
                isPaused = false,
                targetEndTimeMillis = 0L,
                remainingMillisWhenPaused = cur.durationMinutes * 60_000L,
                pendingNextMode = nextPair?.first,
                pendingNextDurationMinutes = nextPair?.second ?: cur.pendingNextDurationMinutes
            )
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
        val isFa = _uiState.value.isPersian
        vm.wave19Coordinator.recordHistoryEntry(
            category = HistoryArchiveCategory.DEBUG_TRACE,
            title = if (isFa) "تکمیل ${current.mode.labelFa}: ${record.taskTitle}" else "${current.mode.labelEn} Done: ${record.taskTitle}",
            summary = if (isFa) "مدت ${record.durationMinutes} دقیقه ثبت شد." else "Logged ${record.durationMinutes} min session.",
            fullContent = "Task: ${record.taskTitle}\nMode: ${record.mode.name}\nDuration: ${record.durationMinutes} min\nAt: ${record.completedAtLabel}",
            modelUsed = "FOCUS_TIMER"
        )
        _uiState.update { cur ->
            cur.copy(
                lastStatusBanner = if (cur.isPersian) {
                    "جلسه ${current.mode.labelFa} (${current.durationMinutes} دقیقه) ثبت شد."
                } else {
                    "Logged ${current.mode.labelEn} session (${current.durationMinutes} min)."
                }
            )
        }
        return record
    }

    internal fun updateFocusStateDirect(transform: (FocusSessionState) -> FocusSessionState) {
        _focusSession.update { cur ->
            val next = transform(cur)
            vm.persistOnIo { DevenPersistenceManager.saveFocusSessionState(next) }
            next
        }
    }

    // ─── 2. Combined Report Exporter ──────────────────────────────────────────

    fun openCombinedReportDialog() {
        _isCombinedReportDialogOpen.value = true
    }

    fun closeCombinedReportDialog() {
        _isCombinedReportDialogOpen.value = false
    }

    fun buildCombinedReportMarkdown(config: CombinedReportConfig): String {
        val state = _uiState.value
        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        return CombinedReportBuilder.buildMarkdown(
            project = activeProject,
            vaultNotes = state.obsidianNotes,
            historyEntries = vm.wave19Coordinator.historyArchive.value,
            focusRecords = _completedFocusHistory.value,
            config = config,
            isPersian = state.isPersian
        )
    }

    suspend fun exportCombinedReport(
        context: Context,
        config: CombinedReportConfig,
        asPdf: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val state = _uiState.value
            val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
                ?: state.projects.firstOrNull()
            val title = if (state.isPersian) {
                "گزارش ترکیبی ${activeProject?.name ?: "DEVEN"}"
            } else {
                "Combined Report ${activeProject?.name ?: "DEVEN"}"
            }
            val stamp = DevenDateFormats.nowDateTimeMinute()
            val subtitle = "DEVEN Command OS • $stamp"
            val markdown = buildCombinedReportMarkdown(config)
            val format = if (asPdf) DocumentExportFormat.PDF else DocumentExportFormat.MARKDOWN
            val outDir = File(context.cacheDir, "deven_exports").apply { mkdirs() }
            val outFile = File(outDir, DevenDocumentExporter.buildSafeFileName(title, format))
            if (asPdf) {
                DevenDocumentExporter.exportPdfToFile(outFile, title, subtitle, markdown)
            } else {
                DevenDocumentExporter.exportMarkdownToFile(outFile, title, subtitle, markdown)
            }
            _uiState.update { cur ->
                cur.copy(
                    lastStatusBanner = if (cur.isPersian) {
                        "گزارش ${if (asPdf) "PDF" else "Markdown"} ذخیره شد: ${outFile.name}"
                    } else {
                        "Saved ${if (asPdf) "PDF" else "Markdown"} report: ${outFile.name}"
                    }
                )
            }
            outFile
        }
    }

    fun shareExportedFile(context: Context, file: File, isPdf: Boolean): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (isPdf) "application/pdf" else "text/markdown"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(
                    intent,
                    if (_uiState.value.isPersian) "اشتراک‌گذاری گزارش DEVEN" else "Share DEVEN Report"
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    fun saveCombinedReportToVault(config: CombinedReportConfig): ObsidianVaultNote {
        val state = _uiState.value
        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val markdown = buildCombinedReportMarkdown(config)
        val note = ObsidianVaultNote(
            id = "obs_combined_${System.currentTimeMillis()}",
            title = if (state.isPersian) {
                "گزارش ترکیبی • ${activeProject?.name ?: "DEVEN"}"
            } else {
                "Combined Report • ${activeProject?.name ?: "DEVEN"}"
            },
            folder = "05-Reports",
            tags = listOf("#combined-report", "#deven"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
            yamlFrontmatter = "---\ntype: combined-report\ncreated: $stamp\n---",
            markdownBody = markdown,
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
                    "گزارش ترکیبی در خزانه دانش ذخیره شد."
                } else {
                    "Combined report saved to Vault."
                }
            )
        }
        return note
    }

    // ─── 3. Vault Note Version Snapshots & Dual Diff Viewer ───────────────────

    fun recordNoteVersionSnapshot(note: ObsidianVaultNote) {
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val snapshot = VaultNoteVersionSnapshot(
            id = "ver_${note.id}_${System.nanoTime()}",
            noteId = note.id,
            title = note.title,
            markdownBody = note.markdownBody,
            savedAtLabel = stamp
        )
        _vaultNoteVersions.update { existing ->
            val sameNote = (listOf(snapshot) + existing.filter { it.noteId == note.id })
                .take(VaultVersionCodec.MAX_VERSIONS_PER_NOTE)
            val others = existing.filterNot { it.noteId == note.id }
            val updated = sameNote + others
            vm.persistOnIo { DevenPersistenceManager.saveVaultNoteVersions(updated) }
            updated
        }
    }

    fun versionsForNote(noteId: String): List<VaultNoteVersionSnapshot> =
        _vaultNoteVersions.value.filter { it.noteId == noteId }

    fun openDualDiff(
        leftTitle: String,
        leftText: String,
        rightTitle: String,
        rightText: String
    ): DualDiffResult {
        val diff = TextDualDiffEngine.compare(leftTitle, leftText, rightTitle, rightText)
        _activeDualDiff.value = diff
        return diff
    }

    fun closeDualDiff() {
        _activeDualDiff.value = null
    }

    // ─── 4. Priority-Based Workflow Automation Rules ──────────────────────────

    fun addWorkflowPriorityRule(
        name: String,
        trigger: WorkflowRuleTrigger,
        requiredPriority: TaskPriority,
        action: WorkflowRuleAction,
        targetNodeId: String = ""
    ): WorkflowPriorityRule {
        val cleanName = name.trim().ifBlank {
            "${requiredPriority.name} • ${trigger.labelEn}"
        }
        val rule = WorkflowPriorityRule(
            id = "wrule_${System.nanoTime()}",
            name = cleanName,
            trigger = trigger,
            requiredPriority = requiredPriority,
            action = action,
            targetNodeId = targetNodeId,
            isEnabled = true
        )
        _workflowPriorityRules.update { list ->
            val updated = listOf(rule) + list
            vm.persistOnIo { DevenPersistenceManager.saveWorkflowPriorityRules(updated) }
            updated
        }
        return rule
    }

    fun toggleWorkflowPriorityRule(ruleId: String) {
        _workflowPriorityRules.update { list ->
            val updated = list.map { if (it.id == ruleId) it.copy(isEnabled = !it.isEnabled) else it }
            vm.persistOnIo { DevenPersistenceManager.saveWorkflowPriorityRules(updated) }
            updated
        }
    }

    fun updateWorkflowPriorityRule(
        ruleId: String,
        name: String,
        trigger: WorkflowRuleTrigger,
        requiredPriority: TaskPriority,
        action: WorkflowRuleAction,
        targetNodeId: String
    ): Boolean {
        var found = false
        val cleanName = name.trim().ifBlank { "${requiredPriority.name} • ${trigger.labelEn}" }
        _workflowPriorityRules.update { list ->
            val updated = list.map { r ->
                if (r.id == ruleId) {
                    found = true
                    r.copy(
                        name = cleanName,
                        trigger = trigger,
                        requiredPriority = requiredPriority,
                        action = action,
                        targetNodeId = targetNodeId
                    )
                } else r
            }
            if (found) {
                vm.persistOnIo { DevenPersistenceManager.saveWorkflowPriorityRules(updated) }
            }
            updated
        }
        return found
    }

    fun deleteWorkflowPriorityRule(ruleId: String) {
        _workflowPriorityRules.update { list ->
            val updated = list.filterNot { it.id == ruleId }
            vm.persistOnIo { DevenPersistenceManager.saveWorkflowPriorityRules(updated) }
            updated
        }
    }

    fun testWorkflowPriorityRule(ruleId: String): Boolean {
        val rule = _workflowPriorityRules.value.firstOrNull { it.id == ruleId } ?: return false
        applyRuleEffect(rule, taskTitle = "Rule Test • ${rule.name}")
        updateRuleFiredTelemetry(setOf(rule.id))
        return true
    }

    fun evaluatePriorityRules(
        trigger: WorkflowRuleTrigger,
        taskPriority: TaskPriority,
        taskTitle: String
    ): Int {
        val matched = _workflowPriorityRules.value.filter { rule ->
            rule.isEnabled && rule.trigger == trigger && rule.requiredPriority == taskPriority
        }
        if (matched.isEmpty()) return 0
        matched.forEach { rule ->
            applyRuleEffect(rule, taskTitle)
        }
        updateRuleFiredTelemetry(matched.map { it.id }.toSet())
        return matched.size
    }

    private fun updateRuleFiredTelemetry(ids: Set<String>) {
        val label = WeeklyProductivityCalculator.formatNowLabel()
        _workflowPriorityRules.update { list ->
            val updated = list.map { r ->
                if (r.id in ids) r.copy(fireCount = r.fireCount + 1, lastTriggeredLabel = label) else r
            }
            vm.persistOnIo { DevenPersistenceManager.saveWorkflowPriorityRules(updated) }
            updated
        }
    }

    private fun applyRuleEffect(rule: WorkflowPriorityRule, taskTitle: String) {
        val isFa = _uiState.value.isPersian
        when (rule.action) {
            WorkflowRuleAction.FLAG_HUMAN_GATE -> {
                _uiState.update { cur ->
                    val targetId = rule.targetNodeId.ifBlank {
                        cur.executableWorkflowNodes.firstOrNull()?.id.orEmpty()
                    }
                    val updatedNodes = cur.executableWorkflowNodes.map { node ->
                        if (node.id == targetId) {
                            node.copy(
                                requiresHumanApproval = true,
                                status = WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL
                            )
                        } else node
                    }
                    vm.persistOnIo { DevenPersistenceManager.saveWorkflowGraphNodes(updatedNodes) }
                    cur.copy(
                        executableWorkflowNodes = updatedNodes,
                        lastStatusBanner = if (isFa) {
                            "قانون خودکار «${rule.name}» ایستگاه تایید انسانی را فعال کرد."
                        } else {
                            "Auto-rule '${rule.name}' flagged human gate."
                        }
                    )
                }
            }
            WorkflowRuleAction.SET_NODE_RUNNING -> {
                _uiState.update { cur ->
                    val targetId = rule.targetNodeId.ifBlank {
                        cur.executableWorkflowNodes.firstOrNull()?.id.orEmpty()
                    }
                    val updatedNodes = cur.executableWorkflowNodes.map { node ->
                        if (node.id == targetId) node.copy(status = WorkflowNodeExecutionStatus.RUNNING) else node
                    }
                    vm.persistOnIo { DevenPersistenceManager.saveWorkflowGraphNodes(updatedNodes) }
                    cur.copy(
                        executableWorkflowNodes = updatedNodes,
                        lastStatusBanner = if (isFa) {
                            "قانون خودکار «${rule.name}» گره گردش‌کار را آماده اجرا کرد."
                        } else {
                            "Auto-rule '${rule.name}' queued workflow node."
                        }
                    )
                }
            }
            WorkflowRuleAction.ARCHIVE_AUDIT_LOG -> {
                // Always logged below into unified history archive.
            }
        }
        vm.wave19Coordinator.recordHistoryEntry(
            category = HistoryArchiveCategory.DEBUG_TRACE,
            title = "Rule: ${rule.name}",
            summary = "${rule.trigger.name} • ${rule.requiredPriority.name} -> ${rule.action.name}",
            fullContent = "Rule: ${rule.name}\nTask: $taskTitle\nTrigger: ${rule.trigger.name}\nPriority: ${rule.requiredPriority.name}\nAction: ${rule.action.name}",
            modelUsed = "AUTO_RULE"
        )
    }

    // ─── 5. Chat Thread Folders, Pinning & Filtering ──────────────────────────

    fun openChatFoldersDialog() {
        _isChatFoldersDialogOpen.value = true
    }

    fun closeChatFoldersDialog() {
        _isChatFoldersDialogOpen.value = false
    }

    fun createChatThreadFolder(rawName: String): Boolean {
        val clean = rawName.trim().take(28)
        if (clean.isEmpty()) return false
        var added = false
        _chatThreadFolders.update { existing ->
            if (existing.any { it.equals(clean, ignoreCase = true) }) {
                existing
            } else {
                added = true
                val updated = existing + clean
                vm.persistOnIo { DevenPersistenceManager.saveChatThreadFolders(updated) }
                updated
            }
        }
        return added
    }

    fun assignThreadToFolder(threadId: String, folder: String) {
        val cleanFolder = folder.trim().ifBlank { "General" }
        if (_chatThreadFolders.value.none { it.equals(cleanFolder, ignoreCase = true) }) {
            createChatThreadFolder(cleanFolder)
        }
        _uiState.update { cur ->
            val updated = cur.chatThreads.map { t ->
                if (t.id == threadId) t.copy(folder = cleanFolder) else t
            }
            vm.persistOnIo { DevenPersistenceManager.saveChatThreads(updated) }
            cur.copy(chatThreads = updated)
        }
    }

    fun togglePinChatThread(threadId: String) {
        _uiState.update { cur ->
            val updated = cur.chatThreads
                .map { t -> if (t.id == threadId) t.copy(isPinned = !t.isPinned) else t }
                .sortedByDescending { it.isPinned }
            vm.persistOnIo { DevenPersistenceManager.saveChatThreads(updated) }
            cur.copy(chatThreads = updated)
        }
    }

    fun setChatFolderFilter(folder: String) {
        _selectedChatFolderFilter.value = folder.ifBlank { "ALL" }
    }

    fun setChatPinnedFilter(pinnedOnly: Boolean) {
        _chatPinnedOnlyFilter.value = pinnedOnly
    }

    fun setChatThreadSearchQuery(query: String) {
        _chatThreadSearchQuery.value = query
    }

    fun filteredChatThreads() = ChatThreadFolderHelper.filterThreads(
        threads = _uiState.value.chatThreads,
        selectedFolder = _selectedChatFolderFilter.value,
        query = _chatThreadSearchQuery.value,
        pinnedOnly = _chatPinnedOnlyFilter.value
    )
}
