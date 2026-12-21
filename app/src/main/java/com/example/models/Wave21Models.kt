package com.example.models

import org.json.JSONArray
import org.json.JSONObject

/**
 * Color label presets for Console chat threads (mapped to Material 3 theme tokens in UI).
 */
enum class ThreadColorTag(val labelEn: String, val labelFa: String) {
    DEFAULT("Default", "پیش‌فرض"),
    PRIMARY("Indigo", "نیلی"),
    TERTIARY("Cyan", "فیروزه‌ای"),
    SECONDARY("Emerald", "زمردی"),
    ERROR("Coral", "مرجانی");

    companion object {
        fun fromNameOrDefault(raw: String): ThreadColorTag =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * Structured AI Daily Briefing across active project tasks, Vault notes, and Focus telemetry.
 */
data class DailyBriefingResult(
    val headline: String,
    val topPriorities: List<String>,
    val riskWatch: String,
    val suggestedFirstStep: String,
    val noteConnections: List<String>,
    val generatedAtLabel: String,
    val modelUsed: String = "",
    val latencyMs: Long = 0L
) {
    fun toMarkdown(isPersian: Boolean): String = buildString {
        appendLine("# ${if (isPersian) "گزارش روزانه هوشمند DEVEN" else "DEVEN AI Daily Briefing"}")
        appendLine("> $generatedAtLabel${if (modelUsed.isNotBlank()) " • $modelUsed" else ""}")
        appendLine()
        appendLine("## $headline")
        appendLine()
        if (topPriorities.isNotEmpty()) {
            appendLine("### ${if (isPersian) "اولویت‌های اصلی امروز" else "Top Priorities"}")
            topPriorities.forEach { appendLine("- $it") }
            appendLine()
        }
        if (suggestedFirstStep.isNotBlank()) {
            appendLine("### ${if (isPersian) "بهترین قدم شروع" else "Recommended First Step"}")
            appendLine(suggestedFirstStep)
            appendLine()
        }
        if (riskWatch.isNotBlank()) {
            appendLine("### ${if (isPersian) "نکته یا ریسک مهم" else "Risk Watch"}")
            appendLine(riskWatch)
            appendLine()
        }
        if (noteConnections.isNotEmpty()) {
            appendLine("### ${if (isPersian) "یادداشت‌های مرتبط خزانه" else "Connected Vault Notes"}")
            noteConnections.forEach { appendLine("- $it") }
        }
    }.trim()
}

data class DailyBriefingUiState(
    val isGenerating: Boolean = false,
    val result: DailyBriefingResult? = null,
    val errorMessage: String? = null
)

object DailyBriefingCodec {
    fun toJson(item: DailyBriefingResult): JSONObject = JSONObject().apply {
        put("headline", item.headline)
        put("topPriorities", JSONArray(item.topPriorities))
        put("riskWatch", item.riskWatch)
        put("suggestedFirstStep", item.suggestedFirstStep)
        put("noteConnections", JSONArray(item.noteConnections))
        put("generatedAtLabel", item.generatedAtLabel)
        put("modelUsed", item.modelUsed)
        put("latencyMs", item.latencyMs)
    }

    fun fromJson(obj: JSONObject): DailyBriefingResult? {
        val headline = obj.optString("headline").trim()
        if (headline.isBlank()) return null
        fun readList(key: String): List<String> = buildList {
            val arr = obj.optJSONArray(key) ?: return@buildList
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
        return DailyBriefingResult(
            headline = headline,
            topPriorities = readList("topPriorities"),
            riskWatch = obj.optString("riskWatch").trim(),
            suggestedFirstStep = obj.optString("suggestedFirstStep").trim(),
            noteConnections = readList("noteConnections"),
            generatedAtLabel = obj.optString("generatedAtLabel").trim(),
            modelUsed = obj.optString("modelUsed").trim(),
            latencyMs = obj.optLong("latencyMs", 0L)
        )
    }
}

/**
 * Pure helper computing daily focus goal progress & per-task logged minutes from history.
 */
object FocusTelemetryCalculator {
    val DAILY_GOAL_PRESETS = listOf(60, 100, 150, 200)

    fun totalFocusMinutes(records: List<CompletedFocusRecord>): Int =
        records.filter { it.mode == FocusSessionMode.FOCUS }.sumOf { it.durationMinutes }

    fun focusMinutesForTask(records: List<CompletedFocusRecord>, taskId: String): Int =
        records.filter { it.mode == FocusSessionMode.FOCUS && it.taskId == taskId }
            .sumOf { it.durationMinutes }

    fun focusMinutesByTaskMap(records: List<CompletedFocusRecord>): Map<String, Int> =
        records
            .filter { it.mode == FocusSessionMode.FOCUS && it.taskId.isNotBlank() }
            .groupBy { it.taskId }
            .mapValues { (_, items) -> items.sumOf { it.durationMinutes } }

    fun goalProgressFraction(minutesLogged: Int, goalMinutes: Int): Float {
        val safeGoal = goalMinutes.coerceAtLeast(1).toFloat()
        return (minutesLogged.coerceAtLeast(0).toFloat() / safeGoal).coerceIn(0f, 1f)
    }

    fun nextAutoCycleTarget(completedMode: FocusSessionMode): Pair<FocusSessionMode, Int> =
        if (completedMode == FocusSessionMode.FOCUS) {
            FocusSessionMode.BREAK to 5
        } else {
            FocusSessionMode.FOCUS to 25
        }
}
