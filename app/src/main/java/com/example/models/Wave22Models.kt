package com.example.models

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Date

// ─── 1. Focus & Pomodoro Analytics Across Projects ────────────────────────────

data class ProjectFocusStat(
    val projectId: String,
    val projectName: String,
    val minutes: Int,
    val sessionCount: Int
)

data class DailyFocusBucket(
    val dayKey: String,
    val shortLabel: String,
    val minutes: Int
)

object FocusAnalyticsCalculator {
    private val DAY_KEY_FORMAT = DevenDateFormats.dayKey
    private val SHORT_EN_FORMAT = DevenDateFormats.shortWeekdayEn

    fun todayDayKey(nowMillis: Long = System.currentTimeMillis()): String =
        DAY_KEY_FORMAT.format(Date(nowMillis))

    private fun extractDayKey(record: CompletedFocusRecord, fallbackDayKey: String): String {
        if (record.dayKey.length == 10) return record.dayKey
        val label = record.completedAtLabel.trim()
        if (label.length >= 10 && label[4] == '-' && label[7] == '-') {
            return label.take(10)
        }
        return fallbackDayKey
    }

    private fun shortDayLabel(dayKey: String, isPersian: Boolean): String {
        val parsed = runCatching { DAY_KEY_FORMAT.parse(dayKey) }.getOrNull() ?: return dayKey.takeLast(2)
        if (!isPersian) return SHORT_EN_FORMAT.format(parsed)
        val cal = Calendar.getInstance().apply { time = parsed }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> "ش"
            Calendar.SUNDAY -> "ی"
            Calendar.MONDAY -> "د"
            Calendar.TUESDAY -> "س"
            Calendar.WEDNESDAY -> "چ"
            Calendar.THURSDAY -> "پ"
            Calendar.FRIDAY -> "ج"
            else -> dayKey.takeLast(2)
        }
    }

    fun computeProjectBreakdown(
        records: List<CompletedFocusRecord>,
        projects: List<WorkspaceProject>,
        unassignedLabel: String
    ): List<ProjectFocusStat> {
        val focusOnly = records.filter { it.mode == FocusSessionMode.FOCUS }
        if (focusOnly.isEmpty()) return emptyList()

        val taskToProjectId = buildMap {
            projects.forEach { proj ->
                proj.tasks.forEach { task -> put(task.id, proj.id) }
            }
        }
        val projectNames = projects.associate { it.id to it.name }

        val grouped = focusOnly.groupBy { rec ->
            when {
                rec.projectId.isNotBlank() && projectNames.containsKey(rec.projectId) -> rec.projectId
                rec.taskId.isNotBlank() && taskToProjectId.containsKey(rec.taskId) -> taskToProjectId.getValue(rec.taskId)
                else -> "unassigned"
            }
        }

        return grouped.map { (projId, items) ->
            ProjectFocusStat(
                projectId = projId,
                projectName = projectNames[projId] ?: unassignedLabel,
                minutes = items.sumOf { it.durationMinutes },
                sessionCount = items.size
            )
        }.sortedByDescending { it.minutes }
    }

    fun computeLast7DaysTrend(
        records: List<CompletedFocusRecord>,
        nowMillis: Long = System.currentTimeMillis(),
        isPersian: Boolean
    ): List<DailyFocusBucket> {
        val fallbackKey = todayDayKey(nowMillis)
        val minutesByDay = records
            .filter { it.mode == FocusSessionMode.FOCUS }
            .groupBy { extractDayKey(it, fallbackKey) }
            .mapValues { (_, items) -> items.sumOf { it.durationMinutes } }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val keys = ArrayList<String>(7)
        repeat(7) { offset ->
            val dayCal = cal.clone() as Calendar
            dayCal.add(Calendar.DAY_OF_YEAR, -(6 - offset))
            keys.add(DAY_KEY_FORMAT.format(dayCal.time))
        }
        return keys.map { key ->
            DailyFocusBucket(
                dayKey = key,
                shortLabel = shortDayLabel(key, isPersian),
                minutes = minutesByDay[key] ?: 0
            )
        }
    }

    fun todayFocusMinutes(
        records: List<CompletedFocusRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val today = todayDayKey(nowMillis)
        return records
            .filter { it.mode == FocusSessionMode.FOCUS && extractDayKey(it, today) == today }
            .sumOf { it.durationMinutes }
    }
}

// ─── 2. Quick Convert Chat / Note / Search Hit → Task + Reminder ──────────────

enum class QuickTaskConversionSource(val labelFa: String, val labelEn: String) {
    CHAT_MESSAGE("پیام چت", "Chat Message"),
    VAULT_NOTE("یادداشت خزانه", "Vault Note"),
    GLOBAL_SEARCH("جستجوی سراسری", "Global Search")
}

data class QuickTaskConversionRequest(
    val sourceType: QuickTaskConversionSource,
    val initialTitle: String,
    val sourceExcerpt: String = ""
)

// ─── 3. Automatic Safe Restore Points (Bounded Ring Buffer) ───────────────────

data class SafetyCheckpointRecord(
    val id: String,
    val actionCode: String,
    val labelFa: String,
    val labelEn: String,
    val createdAtLabel: String,
    val projectsCount: Int,
    val tasksCount: Int,
    val notesCount: Int,
    val threadsCount: Int,
    val projectsJson: String,
    val notesJson: String,
    val threadsJson: String
)

object SafetyCheckpointCodec {
    const val MAX_CHECKPOINTS = 8

    fun toJsonArray(items: List<SafetyCheckpointRecord>): JSONArray = JSONArray().apply {
        items.take(MAX_CHECKPOINTS).forEach { cp ->
            put(
                JSONObject().apply {
                    put("id", cp.id)
                    put("actionCode", cp.actionCode)
                    put("labelFa", cp.labelFa)
                    put("labelEn", cp.labelEn)
                    put("createdAtLabel", cp.createdAtLabel)
                    put("projectsCount", cp.projectsCount)
                    put("tasksCount", cp.tasksCount)
                    put("notesCount", cp.notesCount)
                    put("threadsCount", cp.threadsCount)
                    put("projectsJson", cp.projectsJson)
                    put("notesJson", cp.notesJson)
                    put("threadsJson", cp.threadsJson)
                }
            )
        }
    }

    fun fromJsonArray(arr: JSONArray): List<SafetyCheckpointRecord> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            add(
                SafetyCheckpointRecord(
                    id = id,
                    actionCode = obj.optString("actionCode", "MANUAL"),
                    labelFa = obj.optString("labelFa"),
                    labelEn = obj.optString("labelEn"),
                    createdAtLabel = obj.optString("createdAtLabel"),
                    projectsCount = obj.optInt("projectsCount", 0),
                    tasksCount = obj.optInt("tasksCount", 0),
                    notesCount = obj.optInt("notesCount", 0),
                    threadsCount = obj.optInt("threadsCount", 0),
                    projectsJson = obj.optString("projectsJson"),
                    notesJson = obj.optString("notesJson"),
                    threadsJson = obj.optString("threadsJson")
                )
            )
        }
    }.take(MAX_CHECKPOINTS)
}

// ─── 4. Steroids Editable Scenario Codec ──────────────────────────────────────

object SteroidsScenarioCodec {
    private const val MAX_SCENARIOS = 20

    fun toJsonArray(items: List<SteroidsAppControlScenario>): JSONArray = JSONArray().apply {
        items.take(MAX_SCENARIOS).forEach { s ->
            put(
                JSONObject().apply {
                    put("id", s.id)
                    put("titleFa", s.titleFa)
                    put("titleEn", s.titleEn)
                    put("targetAppId", s.targetAppId)
                    put("targetAppName", s.targetAppName)
                    put("useSplitScreenLaunch", s.useSplitScreenLaunch)
                    put("actionSequenceBadges", JSONArray(s.actionSequenceBadges))
                    put("lastExecutionSummaryFa", s.lastExecutionSummaryFa)
                    put("lastExecutionSummaryEn", s.lastExecutionSummaryEn)
                    put("runsCompleted", s.runsCompleted)
                    put("statusBadge", s.statusBadge)
                    put("updatedAt", s.updatedAt)
                }
            )
        }
    }

    fun fromJsonArray(arr: JSONArray): List<SteroidsAppControlScenario> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val stepsArr = obj.optJSONArray("actionSequenceBadges")
            val steps = buildList {
                if (stepsArr != null) {
                    for (j in 0 until stepsArr.length()) {
                        val badge = stepsArr.optString(j).trim()
                        if (badge.isNotBlank()) add(badge)
                    }
                }
            }
            add(
                SteroidsAppControlScenario(
                    id = id,
                    titleFa = obj.optString("titleFa"),
                    titleEn = obj.optString("titleEn"),
                    targetAppId = obj.optString("targetAppId"),
                    targetAppName = obj.optString("targetAppName"),
                    useSplitScreenLaunch = obj.optBoolean("useSplitScreenLaunch", true),
                    actionSequenceBadges = steps.ifEmpty { listOf("INJECT_MCP_PROMPT", "CLICK_SEND") },
                    lastExecutionSummaryFa = obj.optString("lastExecutionSummaryFa"),
                    lastExecutionSummaryEn = obj.optString("lastExecutionSummaryEn"),
                    runsCompleted = obj.optInt("runsCompleted", 0),
                    statusBadge = obj.optString("statusBadge", "SCENARIO_VERIFIED"),
                    updatedAt = obj.optString("updatedAt")
                )
            )
        }
    }
}
