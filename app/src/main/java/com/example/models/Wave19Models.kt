package com.example.models

import org.json.JSONArray
import org.json.JSONObject

/**
 * Wave 19 unified categories for the persistent Debug & AI Output History Archive.
 */
enum class HistoryArchiveCategory(val labelFa: String, val labelEn: String, val badge: String) {
    ALL("همه", "All", "ALL"),
    DEBUG_TRACE("دیباگ گره", "Debug Trace", "DBG"),
    PR_REVIEW("نقد PR", "PR Review", "REV"),
    PR_TESTS("تست PR", "PR Tests", "TST"),
    PR_SECURITY("امنیت PR", "Security", "SEC"),
    VAULT_SUMMARY("خلاصه خزانه", "Vault AI", "VLT"),
    VISION("تصویر زنده", "Vision", "VIS"),
    WEEKLY_DIGEST("خلاصه هفتگی", "Digest", "WKL")
}

data class HistoryArchiveEntry(
    val id: String,
    val category: HistoryArchiveCategory,
    val title: String,
    val summary: String,
    val fullContent: String,
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
    val timestampLabel: String,
    val isPinned: Boolean = false
)

/**
 * Pure FIFO archive manager capping entries at [MAX_ENTRIES] while preserving pinned records.
 */
object HistoryArchiveManager {
    const val MAX_ENTRIES = 60

    fun appendWithCap(
        existing: List<HistoryArchiveEntry>,
        newEntry: HistoryArchiveEntry,
        maxEntries: Int = MAX_ENTRIES
    ): List<HistoryArchiveEntry> {
        val deduped = existing.filterNot { it.id == newEntry.id }
        val combined = listOf(newEntry) + deduped
        if (combined.size <= maxEntries) return combined

        val pinned = combined.filter { it.isPinned }
        val unpinned = combined.filterNot { it.isPinned }
        val allowedUnpinned = (maxEntries - pinned.size).coerceAtLeast(0)
        val keptIds = (pinned + unpinned.take(allowedUnpinned)).map { it.id }.toSet()
        return combined.filter { it.id in keptIds }.take(maxEntries.coerceAtLeast(pinned.size))
    }

    fun filterEntries(
        entries: List<HistoryArchiveEntry>,
        category: HistoryArchiveCategory,
        query: String,
        pinnedOnly: Boolean = false
    ): List<HistoryArchiveEntry> {
        val cleanQuery = query.trim().lowercase()
        return entries
            .asSequence()
            .filter { !pinnedOnly || it.isPinned }
            .filter { category == HistoryArchiveCategory.ALL || it.category == category }
            .filter { entry ->
                cleanQuery.isEmpty() ||
                    entry.title.lowercase().contains(cleanQuery) ||
                    entry.summary.lowercase().contains(cleanQuery) ||
                    entry.fullContent.lowercase().contains(cleanQuery) ||
                    entry.modelUsed.lowercase().contains(cleanQuery)
            }
            .sortedByDescending { it.isPinned }
            .toList()
    }

    fun toJsonArray(entries: List<HistoryArchiveEntry>): JSONArray = JSONArray().apply {
        entries.take(MAX_ENTRIES).forEach { e ->
            put(
                JSONObject().apply {
                    put("id", e.id)
                    put("category", e.category.name)
                    put("title", e.title)
                    put("summary", e.summary)
                    put("fullContent", e.fullContent.take(16_000))
                    put("modelUsed", e.modelUsed)
                    put("latencyMs", e.latencyMs)
                    put("timestampLabel", e.timestampLabel)
                    put("isPinned", e.isPinned)
                }
            )
        }
    }

    fun fromJsonArray(arr: JSONArray): List<HistoryArchiveEntry> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val catName = obj.optString("category", HistoryArchiveCategory.DEBUG_TRACE.name)
            val category = HistoryArchiveCategory.entries.firstOrNull {
                it.name == catName && it != HistoryArchiveCategory.ALL
            } ?: HistoryArchiveCategory.DEBUG_TRACE
            add(
                HistoryArchiveEntry(
                    id = obj.optString("id"),
                    category = category,
                    title = obj.optString("title"),
                    summary = obj.optString("summary"),
                    fullContent = obj.optString("fullContent"),
                    modelUsed = obj.optString("modelUsed"),
                    latencyMs = obj.optLong("latencyMs", 0L),
                    timestampLabel = obj.optString("timestampLabel"),
                    isPinned = obj.optBoolean("isPinned", false)
                )
            )
        }
    }.filter { it.id.isNotBlank() }
}

// ─── PR Automated Unit Tests & Security Audit ────────────────────────────────

enum class SecurityFindingSeverity(val labelFa: String, val labelEn: String) {
    HIGH("بالا", "HIGH"),
    MEDIUM("متوسط", "MEDIUM"),
    LOW("کم", "LOW")
}

data class PrSecurityFinding(
    val title: String,
    val severity: SecurityFindingSeverity,
    val reason: String,
    val fix: String
)

data class PrSecurityAuditReport(
    val filename: String,
    val summary: String,
    val findings: List<PrSecurityFinding>,
    val modelUsed: String,
    val latencyMs: Long
) {
    fun toMarkdownReport(isPersian: Boolean): String = buildString {
        appendLine(if (isPersian) "### گزارش بازبینی امنیتی: `$filename`" else "### Security Audit: `$filename`")
        appendLine(summary)
        appendLine()
        if (findings.isEmpty()) {
            appendLine(if (isPersian) "- آسیب‌پذیری خاصی در این تغییر شناسایی نشد." else "- No significant security issues identified in this diff.")
        } else {
            findings.forEach { f ->
                appendLine("- **[${f.severity.name}] ${f.title}**")
                appendLine("  - ${if (isPersian) "دلیل" else "Reason"}: ${f.reason}")
                appendLine("  - ${if (isPersian) "راهکار" else "Fix"}: ${f.fix}")
            }
        }
    }.trim()
}

data class PrGeneratedTestsResult(
    val filename: String,
    val testCode: String,
    val modelUsed: String,
    val latencyMs: Long
)

data class PrEngineeringSuiteUiState(
    val activeFilename: String? = null,
    val isGeneratingTests: Boolean = false,
    val isAuditingSecurity: Boolean = false,
    val generatedTests: PrGeneratedTestsResult? = null,
    val securityReport: PrSecurityAuditReport? = null,
    val errorMessage: String? = null
)

// ─── Automated Vault Summarization & Smart Wiki-Linking ──────────────────────

data class VaultNoteAiEnrichment(
    val noteId: String,
    val summary: String,
    val keyTakeaways: List<String>,
    val suggestedTags: List<String>,
    val suggestedWikiLinks: List<String>,
    val modelUsed: String,
    val latencyMs: Long
)

data class VaultEnrichmentUiState(
    val activeNoteId: String? = null,
    val isGenerating: Boolean = false,
    val enrichment: VaultNoteAiEnrichment? = null,
    val selectedWikiLinks: Set<String> = emptySet(),
    val selectedTags: Set<String> = emptySet(),
    val errorMessage: String? = null
)

/**
 * Pure helper ensuring suggested [[WikiLinks]] only match real existing Vault note titles
 * (excluding the current note itself).
 */
object VaultSmartLinkValidator {
    fun filterRealNoteWikiLinks(
        rawLinks: List<String>,
        currentNoteTitle: String,
        existingTitles: List<String>
    ): List<String> {
        val currentNormalized = currentNoteTitle.trim().lowercase()
        val realByNormalized = existingTitles
            .map { it.trim() }
            .filter { it.isNotBlank() && it.lowercase() != currentNormalized }
            .associateBy { it.lowercase() }

        return rawLinks
            .map { raw ->
                raw.trim()
                    .removePrefix("[[")
                    .removeSuffix("]]")
                    .trim()
            }
            .mapNotNull { candidate ->
                val exact = realByNormalized[candidate.lowercase()]
                    ?: realByNormalized.entries.firstOrNull { (norm, _) ->
                        candidate.length >= 4 && (norm.contains(candidate.lowercase()) || candidate.lowercase().contains(norm))
                    }?.value
                exact?.let { "[[$it]]" }
            }
            .distinct()
    }

    fun normalizeTags(rawTags: List<String>): List<String> = rawTags
        .map { tag ->
            val cleaned = tag.trim().replace(" ", "-").trimStart('#').lowercase()
            if (cleaned.isBlank()) "" else "#$cleaned"
        }
        .filter { it.length > 1 }
        .distinct()
        .take(6)
}

// ─── Smart Task Reminders (WorkManager) & Compact Density ────────────────────

enum class TaskReminderRepeat(val labelFa: String, val labelEn: String) {
    NONE("یک‌بار", "Once"),
    DAILY("روزانه", "Daily")
}

data class TaskReminderEntry(
    val id: String,
    val projectId: String,
    val taskId: String,
    val taskTitle: String,
    val triggerAtMillis: Long,
    val repeat: TaskReminderRepeat = TaskReminderRepeat.NONE,
    val workRequestId: String = "",
    val isActive: Boolean = true
)

object TaskReminderCodec {
    fun toJsonArray(entries: List<TaskReminderEntry>): JSONArray = JSONArray().apply {
        entries.forEach { r ->
            put(
                JSONObject().apply {
                    put("id", r.id)
                    put("projectId", r.projectId)
                    put("taskId", r.taskId)
                    put("taskTitle", r.taskTitle)
                    put("triggerAtMillis", r.triggerAtMillis)
                    put("repeat", r.repeat.name)
                    put("workRequestId", r.workRequestId)
                    put("isActive", r.isActive)
                }
            )
        }
    }

    fun fromJsonArray(arr: JSONArray): List<TaskReminderEntry> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val repeatName = obj.optString("repeat", TaskReminderRepeat.NONE.name)
            val repeat = TaskReminderRepeat.entries.firstOrNull { it.name == repeatName }
                ?: TaskReminderRepeat.NONE
            val taskId = obj.optString("taskId")
            if (taskId.isBlank()) continue
            add(
                TaskReminderEntry(
                    id = obj.optString("id").ifBlank { "rem_$taskId" },
                    projectId = obj.optString("projectId"),
                    taskId = taskId,
                    taskTitle = obj.optString("taskTitle"),
                    triggerAtMillis = obj.optLong("triggerAtMillis", 0L),
                    repeat = repeat,
                    workRequestId = obj.optString("workRequestId"),
                    isActive = obj.optBoolean("isActive", true)
                )
            )
        }
    }
}

enum class DisplayDensityMode {
    STANDARD,
    COMPACT
}
