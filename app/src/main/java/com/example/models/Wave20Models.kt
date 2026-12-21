package com.example.models

import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.Locale

// ─── 1. Focus Mode & Pomodoro Timer ──────────────────────────────────────────

enum class FocusSessionMode(val labelFa: String, val labelEn: String) {
    FOCUS("تمرکز", "Focus"),
    BREAK("استراحت", "Break")
}

data class FocusSessionState(
    val isDialogOpen: Boolean = false,
    val taskId: String? = null,
    val projectId: String? = null,
    val taskTitle: String = "",
    val mode: FocusSessionMode = FocusSessionMode.FOCUS,
    val durationMinutes: Int = 25,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val targetEndTimeMillis: Long = 0L,
    val remainingMillisWhenPaused: Long = 25 * 60_000L,
    val scheduleCompletionAlert: Boolean = true,
    val dailyGoalMinutes: Int = 100,
    val autoCycleEnabled: Boolean = true,
    val pendingNextMode: FocusSessionMode? = null,
    val pendingNextDurationMinutes: Int = 5
) {
    fun computeRemainingMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        if (isRunning && !isPaused && targetEndTimeMillis > 0L) {
            return (targetEndTimeMillis - nowMillis).coerceAtLeast(0L)
        }
        return remainingMillisWhenPaused.coerceAtLeast(0L)
    }

    fun progressFraction(nowMillis: Long = System.currentTimeMillis()): Float {
        val total = (durationMinutes.coerceAtLeast(1) * 60_000L).toFloat()
        val remaining = computeRemainingMillis(nowMillis).toFloat()
        return (1f - (remaining / total)).coerceIn(0f, 1f)
    }
}

data class CompletedFocusRecord(
    val id: String,
    val taskId: String,
    val taskTitle: String,
    val durationMinutes: Int,
    val mode: FocusSessionMode,
    val completedAtLabel: String,
    val projectId: String = "",
    val dayKey: String = ""
)

object FocusTimerCodec {
    private const val MAX_HISTORY = 40

    fun formatMmSs(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun historyToJsonArray(records: List<CompletedFocusRecord>): JSONArray = JSONArray().apply {
        records.take(MAX_HISTORY).forEach { r ->
            put(
                JSONObject().apply {
                    put("id", r.id)
                    put("taskId", r.taskId)
                    put("taskTitle", r.taskTitle)
                    put("durationMinutes", r.durationMinutes)
                    put("mode", r.mode.name)
                    put("completedAtLabel", r.completedAtLabel)
                    put("projectId", r.projectId)
                    put("dayKey", r.dayKey)
                }
            )
        }
    }

    fun historyFromJsonArray(arr: JSONArray): List<CompletedFocusRecord> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val modeName = obj.optString("mode", FocusSessionMode.FOCUS.name)
            val mode = FocusSessionMode.entries.firstOrNull { it.name == modeName } ?: FocusSessionMode.FOCUS
            add(
                CompletedFocusRecord(
                    id = obj.optString("id"),
                    taskId = obj.optString("taskId"),
                    taskTitle = obj.optString("taskTitle"),
                    durationMinutes = obj.optInt("durationMinutes", 25),
                    mode = mode,
                    completedAtLabel = obj.optString("completedAtLabel"),
                    projectId = obj.optString("projectId"),
                    dayKey = obj.optString("dayKey")
                )
            )
        }
    }.filter { it.id.isNotBlank() }

    fun stateToJson(state: FocusSessionState): JSONObject = JSONObject().apply {
        put("taskId", state.taskId.orEmpty())
        put("projectId", state.projectId.orEmpty())
        put("taskTitle", state.taskTitle)
        put("mode", state.mode.name)
        put("durationMinutes", state.durationMinutes)
        put("isRunning", state.isRunning)
        put("isPaused", state.isPaused)
        put("targetEndTimeMillis", state.targetEndTimeMillis)
        put("remainingMillisWhenPaused", state.remainingMillisWhenPaused)
        put("scheduleCompletionAlert", state.scheduleCompletionAlert)
        put("dailyGoalMinutes", state.dailyGoalMinutes)
        put("autoCycleEnabled", state.autoCycleEnabled)
        put("pendingNextMode", state.pendingNextMode?.name.orEmpty())
        put("pendingNextDurationMinutes", state.pendingNextDurationMinutes)
    }

    fun stateFromJson(obj: JSONObject): FocusSessionState {
        val modeName = obj.optString("mode", FocusSessionMode.FOCUS.name)
        val mode = FocusSessionMode.entries.firstOrNull { it.name == modeName } ?: FocusSessionMode.FOCUS
        val taskId = obj.optString("taskId").ifBlank { null }
        val projectId = obj.optString("projectId").ifBlank { null }
        val pendingName = obj.optString("pendingNextMode").trim()
        val pendingMode = FocusSessionMode.entries.firstOrNull { it.name == pendingName }
        return FocusSessionState(
            taskId = taskId,
            projectId = projectId,
            taskTitle = obj.optString("taskTitle"),
            mode = mode,
            durationMinutes = obj.optInt("durationMinutes", 25).coerceIn(1, 180),
            isRunning = obj.optBoolean("isRunning", false),
            isPaused = obj.optBoolean("isPaused", false),
            targetEndTimeMillis = obj.optLong("targetEndTimeMillis", 0L),
            remainingMillisWhenPaused = obj.optLong("remainingMillisWhenPaused", 25 * 60_000L),
            scheduleCompletionAlert = obj.optBoolean("scheduleCompletionAlert", true),
            dailyGoalMinutes = obj.optInt("dailyGoalMinutes", 100).coerceIn(15, 480),
            autoCycleEnabled = obj.optBoolean("autoCycleEnabled", true),
            pendingNextMode = pendingMode,
            pendingNextDurationMinutes = obj.optInt("pendingNextDurationMinutes", 5).coerceIn(1, 120)
        )
    }
}

// ─── 2. Combined Project + Vault + AI History Report Builder ─────────────────

data class CombinedReportConfig(
    val includeTasksSummary: Boolean = true,
    val includeFocusMetrics: Boolean = true,
    val includeSelectedVaultNotes: Boolean = true,
    val includePinnedAiHistory: Boolean = true,
    val selectedNoteIds: Set<String> = emptySet()
)

object CombinedReportBuilder {
    fun buildMarkdown(
        project: WorkspaceProject?,
        vaultNotes: List<ObsidianVaultNote>,
        historyEntries: List<HistoryArchiveEntry>,
        focusRecords: List<CompletedFocusRecord>,
        config: CombinedReportConfig,
        isPersian: Boolean
    ): String = buildString {
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val title = if (isPersian) {
            "گزارش ترکیبی پروژه و خزانه دانش DEVEN"
        } else {
            "DEVEN Combined Project & Vault Report"
        }
        appendLine("# $title")
        appendLine("> $stamp")
        appendLine()

        if (config.includeTasksSummary && project != null) {
            val done = project.tasks.count { it.isCompleted || it.kanbanStage == TaskKanbanStage.DONE }
            val total = project.tasks.size
            val pct = if (total == 0) 0 else (done * 100) / total
            appendLine("## ${if (isPersian) "خلاصه پروژه: ${project.name}" else "Project Summary: ${project.name}"}")
            appendLine(if (isPersian) "- پیشرفت: $done از $total تسک ($pct%)" else "- Progress: $done/$total tasks ($pct%)")
            appendLine()
            project.tasks.forEach { task ->
                val mark = if (task.isCompleted) "[x]" else "[ ]"
                appendLine("- $mark **[${task.priority.name}]** ${task.title} _(${task.kanbanStage.name})_")
            }
            appendLine()
        }

        if (config.includeFocusMetrics) {
            val focusMins = focusRecords.filter { it.mode == FocusSessionMode.FOCUS }.sumOf { it.durationMinutes }
            appendLine("## ${if (isPersian) "آمار تمرکز و پومودورو" else "Focus & Pomodoro Telemetry"}")
            appendLine(
                if (isPersian) {
                    "- جلسات تکمیل‌شده: ${focusRecords.size} • مجموع زمان تمرکز: $focusMins دقیقه"
                } else {
                    "- Completed sessions: ${focusRecords.size} • Total focus time: $focusMins min"
                }
            )
            appendLine()
        }

        if (config.includeSelectedVaultNotes) {
            val chosen = if (config.selectedNoteIds.isEmpty()) vaultNotes.take(3)
            else vaultNotes.filter { it.id in config.selectedNoteIds }
            if (chosen.isNotEmpty()) {
                appendLine("## ${if (isPersian) "یادداشت‌های منتخب خزانه" else "Selected Vault Notes"}")
                chosen.forEach { note ->
                    appendLine("### ${note.title}")
                    if (note.tags.isNotEmpty()) appendLine("_${note.tags.joinToString(" ")}_")
                    appendLine()
                    appendLine(note.markdownBody.take(1800).trim())
                    appendLine()
                }
            }
        }

        if (config.includePinnedAiHistory) {
            val pinned = historyEntries.filter { it.isPinned }.ifEmpty { historyEntries.take(3) }
            if (pinned.isNotEmpty()) {
                appendLine("## ${if (isPersian) "سوابق مهم هوش مصنوعی و دیباگ" else "Key AI & Debug History"}")
                pinned.forEach { entry ->
                    appendLine("### [${entry.category.badge}] ${entry.title}")
                    appendLine(entry.summary)
                    appendLine()
                    appendLine(entry.fullContent.take(1200).trim())
                    appendLine()
                }
            }
        }
    }.trim()
}

// ─── 3. Side-by-Side Dual Diff Engine (AI Outputs & Vault Versions) ─────────

enum class DiffLineKind {
    UNCHANGED,
    ADDED,
    REMOVED
}

data class DualDiffLine(
    val kind: DiffLineKind,
    val leftLineNumber: Int?,
    val rightLineNumber: Int?,
    val content: String
)

data class DualDiffResult(
    val leftTitle: String,
    val rightTitle: String,
    val lines: List<DualDiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int
)

/**
 * Pure bounded LCS line-diff engine for comparing any two AI history outputs
 * or two Vault note versions without external dependencies or unbounded memory.
 */
object TextDualDiffEngine {
    private const val MAX_LINES_PER_SIDE = 180

    fun compare(
        leftTitle: String,
        leftText: String,
        rightTitle: String,
        rightText: String
    ): DualDiffResult {
        val left = leftText.lines().take(MAX_LINES_PER_SIDE)
        val right = rightText.lines().take(MAX_LINES_PER_SIDE)
        val m = left.size
        val n = right.size

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (left[i] == right[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = mutableListOf<DualDiffLine>()
        var i = 0
        var j = 0
        var added = 0
        var removed = 0
        var unchanged = 0

        while (i < m && j < n) {
            if (left[i] == right[j]) {
                out.add(DualDiffLine(DiffLineKind.UNCHANGED, i + 1, j + 1, left[i]))
                unchanged++
                i++
                j++
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                out.add(DualDiffLine(DiffLineKind.REMOVED, i + 1, null, left[i]))
                removed++
                i++
            } else {
                out.add(DualDiffLine(DiffLineKind.ADDED, null, j + 1, right[j]))
                added++
                j++
            }
        }
        while (i < m) {
            out.add(DualDiffLine(DiffLineKind.REMOVED, i + 1, null, left[i]))
            removed++
            i++
        }
        while (j < n) {
            out.add(DualDiffLine(DiffLineKind.ADDED, null, j + 1, right[j]))
            added++
            j++
        }

        return DualDiffResult(
            leftTitle = leftTitle,
            rightTitle = rightTitle,
            lines = out,
            addedCount = added,
            removedCount = removed,
            unchangedCount = unchanged
        )
    }
}

data class VaultNoteVersionSnapshot(
    val id: String,
    val noteId: String,
    val title: String,
    val markdownBody: String,
    val savedAtLabel: String
)

object VaultVersionCodec {
    const val MAX_VERSIONS_PER_NOTE = 6

    fun toJsonArray(items: List<VaultNoteVersionSnapshot>): JSONArray = JSONArray().apply {
        items.forEach { v ->
            put(
                JSONObject().apply {
                    put("id", v.id)
                    put("noteId", v.noteId)
                    put("title", v.title)
                    put("markdownBody", v.markdownBody.take(12_000))
                    put("savedAtLabel", v.savedAtLabel)
                }
            )
        }
    }

    fun fromJsonArray(arr: JSONArray): List<VaultNoteVersionSnapshot> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val noteId = obj.optString("noteId")
            if (noteId.isBlank()) continue
            add(
                VaultNoteVersionSnapshot(
                    id = obj.optString("id"),
                    noteId = noteId,
                    title = obj.optString("title"),
                    markdownBody = obj.optString("markdownBody"),
                    savedAtLabel = obj.optString("savedAtLabel")
                )
            )
        }
    }
}

// ─── 4. Priority-Based Workflow Automation Rules ─────────────────────────────

enum class WorkflowRuleTrigger(val labelFa: String, val labelEn: String) {
    TASK_CREATED("ایجاد تسک جدید", "Task Created"),
    TASK_MOVED_TO_IN_PROGRESS("انتقال به در حال انجام", "Moved to In Progress"),
    TASK_COMPLETED("تکمیل تسک", "Task Completed")
}

enum class WorkflowRuleAction(val labelFa: String, val labelEn: String) {
    FLAG_HUMAN_GATE("فعال‌سازی ایستگاه تایید انسانی", "Flag Human Gate"),
    ARCHIVE_AUDIT_LOG("ثبت هشدار در تاریخچه AI", "Log Audit Entry"),
    SET_NODE_RUNNING("آماده‌سازی گره اول گردش‌کار", "Queue Workflow Node")
}

data class WorkflowPriorityRule(
    val id: String,
    val name: String,
    val trigger: WorkflowRuleTrigger,
    val requiredPriority: TaskPriority,
    val action: WorkflowRuleAction,
    val targetNodeId: String = "",
    val isEnabled: Boolean = true,
    val fireCount: Int = 0,
    val lastTriggeredLabel: String = ""
)

object WorkflowRuleCodec {
    fun toJsonArray(rules: List<WorkflowPriorityRule>): JSONArray = JSONArray().apply {
        rules.forEach { r ->
            put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("trigger", r.trigger.name)
                    put("requiredPriority", r.requiredPriority.name)
                    put("action", r.action.name)
                    put("targetNodeId", r.targetNodeId)
                    put("isEnabled", r.isEnabled)
                    put("fireCount", r.fireCount)
                    put("lastTriggeredLabel", r.lastTriggeredLabel)
                }
            )
        }
    }

    fun fromJsonArray(arr: JSONArray): List<WorkflowPriorityRule> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val trigger = WorkflowRuleTrigger.entries.firstOrNull { it.name == obj.optString("trigger") }
                ?: WorkflowRuleTrigger.TASK_CREATED
            val prio = TaskPriority.entries.firstOrNull { it.name == obj.optString("requiredPriority") }
                ?: TaskPriority.HIGH
            val action = WorkflowRuleAction.entries.firstOrNull { it.name == obj.optString("action") }
                ?: WorkflowRuleAction.ARCHIVE_AUDIT_LOG
            add(
                WorkflowPriorityRule(
                    id = id,
                    name = obj.optString("name"),
                    trigger = trigger,
                    requiredPriority = prio,
                    action = action,
                    targetNodeId = obj.optString("targetNodeId"),
                    isEnabled = obj.optBoolean("isEnabled", true),
                    fireCount = obj.optInt("fireCount", 0),
                    lastTriggeredLabel = obj.optString("lastTriggeredLabel")
                )
            )
        }
    }
}

// ─── 5. Chat Thread Folders & Advanced Filter ────────────────────────────────

object ChatThreadFolderHelper {
    val DEFAULT_FOLDERS = listOf("General", "Engineering", "Research", "Planning")

    fun filterThreads(
        threads: List<ConsoleChatThread>,
        selectedFolder: String,
        query: String,
        pinnedOnly: Boolean,
        includeArchived: Boolean = false
    ): List<ConsoleChatThread> {
        val cleanQ = query.trim().lowercase()
        return threads
            .asSequence()
            .filter { if (includeArchived) it.isArchived else !it.isArchived }
            .filter { !pinnedOnly || it.isPinned }
            .filter { selectedFolder == "ALL" || it.folder.equals(selectedFolder, ignoreCase = true) }
            .filter { t ->
                cleanQ.isEmpty() ||
                    t.title.lowercase().contains(cleanQ) ||
                    t.folder.lowercase().contains(cleanQ) ||
                    t.messages.any { it.content.lowercase().contains(cleanQ) }
            }
            .sortedByDescending { it.isPinned }
            .toList()
    }
}
