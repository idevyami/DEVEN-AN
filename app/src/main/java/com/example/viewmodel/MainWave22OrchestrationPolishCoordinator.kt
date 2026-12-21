package com.example.viewmodel

import android.content.Context
import com.example.data.DevenJsonSerializationCodec
import com.example.data.DevenPersistenceManager
import com.example.models.FocusAnalyticsCalculator
import com.example.models.ProjectTask
import com.example.models.QuickTaskConversionRequest
import com.example.models.QuickTaskConversionSource
import com.example.models.SafetyCheckpointCodec
import com.example.models.SafetyCheckpointRecord
import com.example.models.SteroidsAppControlScenario
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.TaskReminderRepeat
import com.example.models.WorkflowRuleTrigger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import com.example.models.DevenDateFormats
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Wave 22 Coordinator managing:
 * - Automatic Safe Restore Points (bounded ring buffer of 8 snapshots) before destructive ops
 * - One-tap Quick Task + Reminder converter from Chat messages, Vault notes & Global Search hits
 * - Editable & persisted Steroids multi-stage control scenarios
 */
internal class MainWave22OrchestrationPolishCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState
    private val timeStampFormat = DevenDateFormats.dateTimeMinute

    private val _safetyCheckpoints = MutableStateFlow(
        runCatching { DevenPersistenceManager.loadSafetyCheckpoints() }.getOrDefault(emptyList())
    )
    val safetyCheckpoints: StateFlow<List<SafetyCheckpointRecord>> = _safetyCheckpoints.asStateFlow()

    private val _quickConvertRequest = MutableStateFlow<QuickTaskConversionRequest?>(null)
    val quickConvertRequest: StateFlow<QuickTaskConversionRequest?> = _quickConvertRequest.asStateFlow()

    fun cancelAll() {
        // No long-running background coroutine jobs owned directly here.
    }

    // ─── 1. Automatic Safety Checkpoints (Ring Buffer of 8) ───────────────────

    fun captureAutoSafetyCheckpoint(
        actionCode: String,
        labelFa: String,
        labelEn: String
    ): SafetyCheckpointRecord {
        val state = _uiState.value
        val record = SafetyCheckpointRecord(
            id = "cp_${System.nanoTime()}",
            actionCode = actionCode,
            labelFa = labelFa,
            labelEn = labelEn,
            createdAtLabel = timeStampFormat.format(Date()),
            projectsCount = state.projects.size,
            tasksCount = state.projects.sumOf { it.tasks.size },
            notesCount = state.obsidianNotes.size,
            threadsCount = state.chatThreads.size,
            projectsJson = DevenJsonSerializationCodec.projectsToJsonArray(state.projects).toString(),
            notesJson = DevenJsonSerializationCodec.obsidianNotesToJsonArray(state.obsidianNotes).toString(),
            threadsJson = DevenJsonSerializationCodec.chatThreadsToJsonArray(state.chatThreads).toString()
        )
        _safetyCheckpoints.update { existing ->
            val next = (listOf(record) + existing).take(SafetyCheckpointCodec.MAX_CHECKPOINTS)
            DevenPersistenceManager.saveSafetyCheckpoints(next)
            next
        }
        return record
    }

    fun restoreSafetyCheckpoint(checkpointId: String): Boolean {
        val cp = _safetyCheckpoints.value.firstOrNull { it.id == checkpointId } ?: return false

        val restoredProjects = runCatching {
            if (cp.projectsJson.isBlank()) emptyList()
            else DevenJsonSerializationCodec.projectsFromJsonArray(JSONArray(cp.projectsJson))
        }.getOrDefault(emptyList())

        val restoredNotes = runCatching {
            if (cp.notesJson.isBlank()) emptyList()
            else DevenJsonSerializationCodec.obsidianNotesFromJsonArray(JSONArray(cp.notesJson))
        }.getOrDefault(emptyList())

        val restoredThreads = runCatching {
            if (cp.threadsJson.isBlank()) emptyList()
            else DevenJsonSerializationCodec.chatThreadsFromJsonArray(JSONArray(cp.threadsJson))
        }.getOrDefault(emptyList())

        if (restoredProjects.isEmpty() && restoredNotes.isEmpty() && restoredThreads.isEmpty()) {
            return false
        }

        // Capture a reversible checkpoint right before overwriting current state
        captureAutoSafetyCheckpoint(
            actionCode = "BEFORE_RESTORE",
            labelFa = "پیش از بازیابی «${cp.labelFa}»",
            labelEn = "Before restore: ${cp.labelEn}"
        )

        _uiState.update { state ->
            val nextProjects = if (restoredProjects.isNotEmpty()) restoredProjects else state.projects
            val nextActiveProjectId = if (nextProjects.any { it.id == state.activeProjectId }) {
                state.activeProjectId
            } else {
                nextProjects.firstOrNull()?.id ?: state.activeProjectId
            }

            val nextNotes = if (restoredNotes.isNotEmpty()) restoredNotes else state.obsidianNotes
            val nextActiveNoteId = if (nextNotes.any { it.id == state.activeObsidianNoteId }) {
                state.activeObsidianNoteId
            } else {
                nextNotes.firstOrNull()?.id.orEmpty()
            }

            val nextThreads = if (restoredThreads.isNotEmpty()) restoredThreads else state.chatThreads
            val nextActiveThread = nextThreads.firstOrNull { it.id == state.activeChatThreadId }
                ?: nextThreads.firstOrNull { it.isActive }
                ?: nextThreads.firstOrNull()
            val nextMessages = nextActiveThread?.messages?.takeIf { it.isNotEmpty() } ?: state.consoleMessages

            vm.persistOnIo {
                if (restoredProjects.isNotEmpty()) DevenPersistenceManager.saveProjects(nextProjects)
                if (restoredNotes.isNotEmpty()) DevenPersistenceManager.writeObsidianVaultFiles(nextNotes)
                if (restoredThreads.isNotEmpty()) {
                    DevenPersistenceManager.saveChatThreads(nextThreads)
                    DevenPersistenceManager.saveConsoleMessages(nextMessages)
                }
            }

            state.copy(
                projects = nextProjects.map { it.copy(isActive = it.id == nextActiveProjectId) },
                activeProjectId = nextActiveProjectId,
                obsidianNotes = nextNotes,
                activeObsidianNoteId = nextActiveNoteId,
                chatThreads = nextThreads,
                activeChatThreadId = nextActiveThread?.id ?: state.activeChatThreadId,
                consoleMessages = nextMessages,
                lastStatusBanner = if (state.isPersian) {
                    "نقطه بازگشت امن «${cp.labelFa}» با موفقیت بازیابی شد."
                } else {
                    "Restored safety checkpoint '${cp.labelEn}'."
                }
            )
        }
        vm.refreshDerivedSummaries()
        return true
    }

    fun deleteSafetyCheckpoint(checkpointId: String) {
        _safetyCheckpoints.update { list ->
            val next = list.filterNot { it.id == checkpointId }
            DevenPersistenceManager.saveSafetyCheckpoints(next)
            next
        }
    }

    // ─── 2. Quick Convert Chat / Note / Search Hit → Task + Reminder ──────────

    fun openQuickTaskConverter(
        sourceType: QuickTaskConversionSource,
        initialTitle: String,
        sourceExcerpt: String = ""
    ) {
        val cleanTitle = initialTitle.replace("\n", " ").trim().take(120)
        _quickConvertRequest.value = QuickTaskConversionRequest(
            sourceType = sourceType,
            initialTitle = cleanTitle,
            sourceExcerpt = sourceExcerpt.trim().take(280)
        )
    }

    fun dismissQuickTaskConverter() {
        _quickConvertRequest.value = null
    }

    fun submitQuickTaskConversion(
        context: Context?,
        title: String,
        projectId: String,
        priority: TaskPriority,
        stage: TaskKanbanStage = TaskKanbanStage.TODO,
        reminderDelayMinutes: Long? = null
    ): ProjectTask? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null

        val taskId = UUID.randomUUID().toString()
        val newTask = ProjectTask(
            id = taskId,
            title = cleanTitle,
            category = "QUICK",
            priority = priority,
            isCompleted = stage == TaskKanbanStage.DONE,
            kanbanStage = stage
        )

        var resolvedProjectId = projectId
        var resolvedProjectName = ""

        _uiState.update { state ->
            val targetExists = state.projects.any { it.id == projectId }
            val chosenId = if (targetExists) projectId else state.activeProjectId
            resolvedProjectId = chosenId
            val updatedProjects = state.projects.map { proj ->
                if (proj.id == chosenId) {
                    resolvedProjectName = proj.name
                    proj.copy(tasks = listOf(newTask) + proj.tasks)
                } else proj
            }
            vm.persistOnIo { DevenPersistenceManager.saveProjects(updatedProjects) }
            val reminderSuffixFa = if (reminderDelayMinutes != null && reminderDelayMinutes > 0L) " + یادآور" else ""
            val reminderSuffixEn = if (reminderDelayMinutes != null && reminderDelayMinutes > 0L) " + reminder" else ""
            state.copy(
                projects = updatedProjects,
                lastStatusBanner = if (state.isPersian) {
                    "تسک «$cleanTitle» در پروژه «$resolvedProjectName» ثبت شد$reminderSuffixFa."
                } else {
                    "Added task '$cleanTitle' to '$resolvedProjectName'$reminderSuffixEn."
                }
            )
        }

        if (context != null && reminderDelayMinutes != null && reminderDelayMinutes > 0L) {
            vm.wave19Coordinator.scheduleTaskReminder(
                context = context,
                projectId = resolvedProjectId,
                taskId = taskId,
                taskTitle = cleanTitle,
                delayMinutes = reminderDelayMinutes,
                repeat = TaskReminderRepeat.NONE
            )
        }

        vm.wave20Coordinator.evaluatePriorityRules(
            trigger = WorkflowRuleTrigger.TASK_CREATED,
            taskPriority = priority,
            taskTitle = cleanTitle
        )
        _quickConvertRequest.value = null
        return newTask
    }

    // ─── 3. Editable & Persisted Steroids Multi-Stage Scenarios ───────────────

    fun applyPersistedSteroidsScenariosIfAny() {
        val persisted = runCatching { DevenPersistenceManager.loadCustomSteroidsScenarios() }
            .getOrDefault(emptyList())
        if (persisted.isEmpty()) return
        _uiState.update { state ->
            val byId = persisted.associateBy { it.id }
            val merged = state.steroidsControlScenarios.map { s -> byId[s.id] ?: s }
            val existingIds = merged.map { it.id }.toSet()
            val extras = persisted.filterNot { it.id in existingIds }
            state.copy(steroidsControlScenarios = extras + merged)
        }
    }

    fun updateSteroidsScenario(
        scenarioId: String,
        title: String,
        useSplitScreen: Boolean,
        actionSteps: List<String>
    ): SteroidsAppControlScenario? {
        val cleanTitle = title.trim()
        val cleanSteps = actionSteps
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("INJECT_MCP_PROMPT", "CLICK_SEND") }
        val stamp = FocusAnalyticsCalculator.todayDayKey()
        var updatedTarget: SteroidsAppControlScenario? = null

        _uiState.update { state ->
            val updatedList = state.steroidsControlScenarios.map { s ->
                if (s.id == scenarioId) {
                    val edited = s.copy(
                        titleFa = cleanTitle.ifBlank { s.titleFa },
                        titleEn = cleanTitle.ifBlank { s.titleEn },
                        useSplitScreenLaunch = useSplitScreen,
                        actionSequenceBadges = cleanSteps,
                        statusBadge = "EDITED_READY",
                        updatedAt = stamp
                    )
                    updatedTarget = edited
                    edited
                } else s
            }
            if (updatedTarget != null) {
                DevenPersistenceManager.saveCustomSteroidsScenarios(updatedList)
            }
            state.copy(
                steroidsControlScenarios = updatedList,
                lastStatusBanner = if (updatedTarget != null) {
                    if (state.isPersian) {
                        "سناریوی «${updatedTarget?.titleFa}» (${cleanSteps.size} مرحله) ذخیره شد."
                    } else {
                        "Saved scenario '${updatedTarget?.titleEn}' (${cleanSteps.size} steps)."
                    }
                } else state.lastStatusBanner
            )
        }
        return updatedTarget
    }
}
