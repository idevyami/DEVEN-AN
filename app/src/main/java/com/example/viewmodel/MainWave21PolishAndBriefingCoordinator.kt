package com.example.viewmodel

import android.content.Context
import com.example.cloud.GeminiWave21BriefingGateway
import com.example.cloud.GeminiWave21DailyBriefingService
import com.example.data.DevenPersistenceManager
import com.example.models.DailyBriefingUiState
import com.example.models.FocusSessionMode
import com.example.models.FocusTelemetryCalculator
import com.example.models.HistoryArchiveCategory
import com.example.models.ObsidianVaultNote
import com.example.models.TaskPriority
import com.example.models.ThreadColorTag
import com.example.models.VaultNoteVersionSnapshot
import com.example.models.WorkflowRuleAction
import com.example.models.WorkflowRuleTrigger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.models.DevenDateFormats

/**
 * Wave 21 Coordinator deepening Wave 19-20 flows:
 * - One-tap restore for saved Vault version snapshots (undoable: snapshots current note first)
 * - Editable workflow priority rules with target node picker
 * - Focus daily goal ring & auto-cycle Focus <-> Break with manual confirmation
 * - Console thread color labels, bulk archive & restore
 * - AI-assisted Daily Briefing across project tasks, Vault notes & focus telemetry
 */
internal class MainWave21PolishAndBriefingCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    private val defaultGateway: GeminiWave21BriefingGateway by lazy {
        GeminiWave21DailyBriefingService()
    }
    internal var briefingGatewayOverrideForTest: GeminiWave21BriefingGateway? = null
    private fun activeGateway(): GeminiWave21BriefingGateway = briefingGatewayOverrideForTest ?: defaultGateway

    private val _dailyBriefingState = MutableStateFlow(
        DailyBriefingUiState(result = DevenPersistenceManager.loadDailyBriefing())
    )
    val dailyBriefingState: StateFlow<DailyBriefingUiState> = _dailyBriefingState.asStateFlow()

    private val _showArchivedThreadsFilter = MutableStateFlow(false)
    val showArchivedThreadsFilter: StateFlow<Boolean> = _showArchivedThreadsFilter.asStateFlow()

    private var briefingJob: Job? = null

    fun cancelAll() {
        briefingJob?.cancel()
    }

    // ─── 1. One-Tap Vault Version Snapshot Restore ────────────────────────────

    fun restoreVaultNoteVersion(noteId: String, snapshotId: String): Boolean {
        val snapshot = vm.wave20Coordinator.vaultNoteVersions.value
            .firstOrNull { it.id == snapshotId && it.noteId == noteId } ?: return false
        return restoreVaultNoteFromSnapshot(snapshot)
    }

    fun restoreVaultNoteFromSnapshot(snapshot: VaultNoteVersionSnapshot): Boolean {
        val current = _uiState.value.obsidianNotes.firstOrNull { it.id == snapshot.noteId } ?: return false
        // Snapshot the current version first so restore is 100% reversible
        vm.wave20Coordinator.recordNoteVersionSnapshot(current)
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val links = DevenPersistenceManager.extractWikiLinksFromMarkdown(snapshot.markdownBody)
        _uiState.update { state ->
            val updated = state.obsidianNotes.map { note ->
                if (note.id == snapshot.noteId) {
                    note.copy(
                        title = snapshot.title.ifBlank { note.title },
                        markdownBody = snapshot.markdownBody,
                        wikiLinks = links,
                        updatedAt = stamp
                    )
                } else note
            }
            vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updated) }
            state.copy(
                obsidianNotes = updated,
                lastStatusBanner = if (state.isPersian) {
                    "نسخه «${snapshot.savedAtLabel}» با موفقیت بازیابی شد."
                } else {
                    "Restored snapshot from ${snapshot.savedAtLabel}."
                }
            )
        }
        vm.wave20Coordinator.closeDualDiff()
        return true
    }

    // ─── 2. Focus Daily Goal & Manual-Confirmation Auto-Cycle ─────────────────

    fun setFocusDailyGoal(goalMinutes: Int) {
        val safe = goalMinutes.coerceIn(15, 480)
        vm.wave20Coordinator.updateFocusStateDirect { cur -> cur.copy(dailyGoalMinutes = safe) }
    }

    fun setFocusAutoCycleEnabled(enabled: Boolean) {
        vm.wave20Coordinator.updateFocusStateDirect { cur ->
            cur.copy(autoCycleEnabled = enabled, pendingNextMode = if (enabled) cur.pendingNextMode else null)
        }
    }

    fun confirmPendingFocusCycle(context: Context?) {
        val cur = vm.wave20Coordinator.focusSession.value
        val nextMode = cur.pendingNextMode ?: return
        val nextMins = cur.pendingNextDurationMinutes
        vm.wave20Coordinator.updateFocusStateDirect { s ->
            s.copy(
                mode = nextMode,
                durationMinutes = nextMins,
                isRunning = false,
                isPaused = false,
                targetEndTimeMillis = 0L,
                remainingMillisWhenPaused = nextMins * 60_000L,
                pendingNextMode = null
            )
        }
        vm.wave20Coordinator.startOrResumeFocus(context)
    }

    fun dismissPendingFocusCycle() {
        vm.wave20Coordinator.updateFocusStateDirect { cur -> cur.copy(pendingNextMode = null) }
    }

    // ─── 3. Editable Priority Workflow Rules ──────────────────────────────────

    fun updateWorkflowPriorityRule(
        ruleId: String,
        name: String,
        trigger: WorkflowRuleTrigger,
        requiredPriority: TaskPriority,
        action: WorkflowRuleAction,
        targetNodeId: String
    ): Boolean {
        return vm.wave20Coordinator.updateWorkflowPriorityRule(
            ruleId, name, trigger, requiredPriority, action, targetNodeId
        )
    }

    // ─── 4. Thread Color Labels, Bulk Archive & Restore ───────────────────────

    fun setThreadColorTag(threadId: String, colorTag: ThreadColorTag) {
        _uiState.update { cur ->
            val updated = cur.chatThreads.map { t ->
                if (t.id == threadId) t.copy(colorTag = colorTag.name) else t
            }
            vm.persistOnIo { DevenPersistenceManager.saveChatThreads(updated) }
            cur.copy(chatThreads = updated)
        }
    }

    fun archiveThreads(threadIds: Set<String>): Int {
        if (threadIds.isEmpty()) return 0
        val currentThreads = _uiState.value.chatThreads
        val willArchiveAny = currentThreads.any { it.id in threadIds && !it.isArchived } &&
            currentThreads.count { !it.isArchived } > 1
        if (willArchiveAny) {
            vm.wave22Coordinator.captureAutoSafetyCheckpoint(
                actionCode = "ARCHIVE_THREADS",
                labelFa = "پیش از بایگانی ${threadIds.size} رشته گفتگو",
                labelEn = "Before archiving ${threadIds.size} thread(s)"
            )
        }
        var archivedCount = 0
        _uiState.update { cur ->
            val nonArchivedRemaining = cur.chatThreads.count { !it.isArchived && it.id !in threadIds }
            val updated = cur.chatThreads.map { t ->
                if (t.id in threadIds && !t.isArchived) {
                    // Always keep at least one active thread visible
                    if (nonArchivedRemaining == 0 && archivedCount == cur.chatThreads.count { !it.isArchived } - 1) {
                        t
                    } else {
                        archivedCount++
                        t.copy(isArchived = true, isPinned = false)
                    }
                } else t
            }
            val nextActive = if (cur.activeChatThreadId in threadIds) {
                updated.firstOrNull { !it.isArchived }?.id ?: cur.activeChatThreadId
            } else cur.activeChatThreadId
            vm.persistOnIo { DevenPersistenceManager.saveChatThreads(updated) }
            cur.copy(
                chatThreads = updated,
                activeChatThreadId = nextActive,
                lastStatusBanner = if (archivedCount > 0) {
                    if (cur.isPersian) "$archivedCount رشته گفتگو بایگانی شد." else "Archived $archivedCount thread(s)."
                } else cur.lastStatusBanner
            )
        }
        return archivedCount
    }

    fun restoreArchivedThread(threadId: String) {
        _uiState.update { cur ->
            val updated = cur.chatThreads.map { t ->
                if (t.id == threadId) t.copy(isArchived = false) else t
            }
            vm.persistOnIo { DevenPersistenceManager.saveChatThreads(updated) }
            cur.copy(
                chatThreads = updated,
                lastStatusBanner = if (cur.isPersian) "رشته گفتگو بازیابی شد." else "Thread restored."
            )
        }
    }

    fun setShowArchivedThreads(show: Boolean) {
        _showArchivedThreadsFilter.value = show
    }

    // ─── 5. AI-Assisted Daily Briefing Across Tasks & Notes ───────────────────

    fun generateDailyBriefing() {
        val state = _uiState.value
        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        val totalFocus = FocusTelemetryCalculator.totalFocusMinutes(vm.wave20Coordinator.completedFocusHistory.value)
        val goalFocus = vm.wave20Coordinator.focusSession.value.dailyGoalMinutes
        val isFa = state.isPersian

        briefingJob?.cancel()
        _dailyBriefingState.update { it.copy(isGenerating = true, errorMessage = null) }

        briefingJob = vm.vmScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    activeGateway().generateDailyBriefing(
                        project = activeProject,
                        vaultNotes = state.obsidianNotes,
                        totalFocusMinutes = totalFocus,
                        dailyGoalMinutes = goalFocus,
                        isPersian = isFa
                    )
                }
                res.onSuccess { briefing ->
                    _dailyBriefingState.value = DailyBriefingUiState(isGenerating = false, result = briefing)
                    vm.persistOnIo { DevenPersistenceManager.saveDailyBriefing(briefing) }
                    vm.wave19Coordinator.recordHistoryEntry(
                        category = HistoryArchiveCategory.WEEKLY_DIGEST,
                        title = if (isFa) "گزارش روزانه هوشمند" else "AI Daily Briefing",
                        summary = briefing.headline.take(180),
                        fullContent = briefing.toMarkdown(isFa),
                        modelUsed = briefing.modelUsed,
                        latencyMs = briefing.latencyMs
                    )
                }.onFailure { err ->
                    _dailyBriefingState.update { cur ->
                        cur.copy(
                            isGenerating = false,
                            errorMessage = err.localizedMessage
                                ?: if (isFa) "تولید گزارش روزانه ناموفق بود." else "Daily briefing generation failed."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun saveDailyBriefingToVault(): ObsidianVaultNote? {
        val briefing = _dailyBriefingState.value.result ?: return null
        val isFa = _uiState.value.isPersian
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val note = ObsidianVaultNote(
            id = "obs_brief_${System.currentTimeMillis()}",
            title = if (isFa) "گزارش روزانه • $stamp" else "Daily Briefing • $stamp",
            folder = "00-Daily",
            tags = listOf("#daily-briefing", "#deven"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
            yamlFrontmatter = "---\ntype: daily-briefing\nmodel: ${briefing.modelUsed}\ncreated: $stamp\n---",
            markdownBody = briefing.toMarkdown(isFa),
            syncTier = "Tier 1 • Local-First Vault",
            updatedAt = stamp
        )
        _uiState.update { cur ->
            val updated = listOf(note) + cur.obsidianNotes
            vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updated) }
            cur.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = note.id,
                lastStatusBanner = if (isFa) "گزارش روزانه در خزانه ذخیره شد." else "Daily briefing saved to Vault."
            )
        }
        return note
    }
}
