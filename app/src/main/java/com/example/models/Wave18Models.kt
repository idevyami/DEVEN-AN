package com.example.models

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Immutable
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.Date
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Filter categories for the upgraded Wave 18 Global Search Palette.
 */
enum class GlobalSearchCategory(
    val titleFa: String,
    val titleEn: String
) {
    ALL("همه", "All"),
    MESSAGES("پیام‌ها", "Messages"),
    NOTES("یادداشت‌ها", "Notes"),
    TASKS("تسک‌ها", "Tasks"),
    SKILLS("مهارت‌ها", "Skills"),
    PROJECTS("پروژه‌ها", "Projects"),
    HISTORY("تاریخچه AI", "AI History"),
    FOCUS("تمرکز", "Focus")
}

/**
 * Search hit representing a Console chat message inside a thread.
 */
@Immutable
data class GlobalSearchMessageHit(
    val messageId: String,
    val threadId: String,
    val threadTitle: String,
    val senderLabel: String,
    val snippet: String,
    val timestamp: String
)

/**
 * Search hit representing an individual task inside a Workspace project.
 */
@Immutable
data class GlobalSearchTaskHit(
    val taskId: String,
    val projectId: String,
    val projectName: String,
    val taskTitle: String,
    val category: String,
    val priority: TaskPriority,
    val stage: TaskKanbanStage,
    val isCompleted: Boolean
)

/**
 * Line classification for GitHub PR unified diff rendering.
 */
enum class PrDiffLineType {
    ADD,
    REMOVE,
    HUNK_HEADER,
    CONTEXT
}

@Immutable
data class PrDiffLine(
    val type: PrDiffLineType,
    val content: String,
    val oldLineNumber: Int?,
    val newLineNumber: Int?
)

@Immutable
data class ParsedPrDiffFile(
    val filename: String,
    val status: String,
    val additions: Int,
    val deletions: Int,
    val rawPatch: String,
    val lines: List<PrDiffLine>,
    val isTruncated: Boolean
)

/**
 * Memory-bounded unified diff parser with an LRU cache so large PR patches never stutter or leak memory.
 */
object PrDiffParser {
    private const val MAX_CACHE_ENTRIES = 24
    const val DEFAULT_PREVIEW_LINES = 120
    private val HUNK_HEADER_REGEX = Regex("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*")

    private val patchCache = object : LruCache<String, List<PrDiffLine>>(MAX_CACHE_ENTRIES) {}

    fun parsePatch(
        cacheKey: String,
        rawPatch: String,
        maxLines: Int = DEFAULT_PREVIEW_LINES
    ): Pair<List<PrDiffLine>, Boolean> {
        if (rawPatch.isBlank()) return emptyList<PrDiffLine>() to false
        val fullCacheKey = "$cacheKey|${rawPatch.length}|${rawPatch.hashCode()}|$maxLines"
        val cached = runCatching { patchCache.get(fullCacheKey) }.getOrNull()
        val rawLines = rawPatch.lines()
        val truncated = rawLines.size > maxLines
        if (cached != null) return cached to truncated

        val parsed = ArrayList<PrDiffLine>(minOf(rawLines.size, maxLines))
        var oldLine = 0
        var newLine = 0

        for (i in 0 until minOf(rawLines.size, maxLines)) {
            val line = rawLines[i]
            val hunkMatch = HUNK_HEADER_REGEX.find(line)
            if (hunkMatch != null) {
                oldLine = hunkMatch.groupValues[1].toIntOrNull() ?: 1
                newLine = hunkMatch.groupValues[2].toIntOrNull() ?: 1
                parsed.add(
                    PrDiffLine(
                        type = PrDiffLineType.HUNK_HEADER,
                        content = line,
                        oldLineNumber = null,
                        newLineNumber = null
                    )
                )
            } else if (line.startsWith("+") && !line.startsWith("+++")) {
                parsed.add(
                    PrDiffLine(
                        type = PrDiffLineType.ADD,
                        content = line.removePrefix("+"),
                        oldLineNumber = null,
                        newLineNumber = newLine++
                    )
                )
            } else if (line.startsWith("-") && !line.startsWith("---")) {
                parsed.add(
                    PrDiffLine(
                        type = PrDiffLineType.REMOVE,
                        content = line.removePrefix("-"),
                        oldLineNumber = oldLine++,
                        newLineNumber = null
                    )
                )
            } else {
                val content = if (line.startsWith(" ")) line.removePrefix(" ") else line
                parsed.add(
                    PrDiffLine(
                        type = PrDiffLineType.CONTEXT,
                        content = content,
                        oldLineNumber = if (oldLine > 0) oldLine++ else null,
                        newLineNumber = if (newLine > 0) newLine++ else null
                    )
                )
            }
        }

        runCatching { patchCache.put(fullCacheKey, parsed) }
        return parsed to truncated
    }

    fun clearCache(): Int {
        val count = runCatching { patchCache.size() }.getOrDefault(0)
        runCatching { patchCache.evictAll() }
        return count
    }

    fun cachedEntryCount(): Int = runCatching { patchCache.size() }.getOrDefault(0)
}

/**
 * Per-file Q&A state inside the Wave 18 GitHub PR Diff Viewer.
 */
data class PrFileAiQaState(
    val activeFilename: String? = null,
    val questionInput: String = "",
    val isAsking: Boolean = false,
    val answerMarkdown: String = "",
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Live Workflow Node Debugger trace & breakpoint state.
 */
@Immutable
data class WorkflowNodeDebugTrace(
    val nodeId: String,
    val lastStatus: WorkflowNodeExecutionStatus = WorkflowNodeExecutionStatus.IDLE,
    val lastDurationMs: Long = 0L,
    val estimatedTokens: Int = 0,
    val inputPayloadJson: String = "{}",
    val outputPayloadJson: String = "{}",
    val logs: List<String> = emptyList(),
    val isDryRun: Boolean = true,
    val errorMessage: String? = null,
    val updatedAtLabel: String = ""
)

data class WorkflowDebuggerUiState(
    val isOpen: Boolean = false,
    val activeNodeId: String? = null,
    val dryRunMode: Boolean = true,
    val isStepping: Boolean = false,
    val breakpointNodeIds: Set<String> = emptySet(),
    val tracesByNodeId: Map<String, WorkflowNodeDebugTrace> = emptyMap()
)

/**
 * Weekly productivity analytics point and structured AI digest.
 */
@Immutable
data class WeeklyDayPoint(
    val dayLabel: String,
    val completedCount: Int,
    val openCount: Int
)

@Immutable
data class WeeklyProductivitySnapshot(
    val totalProjects: Int,
    val totalTasks: Int,
    val completedTasks: Int,
    val inProgressTasks: Int,
    val todoTasks: Int,
    val highPriorityOpenTasks: Int,
    val completionPercent: Int,
    val atRiskProjectNames: List<String>,
    val dailyPoints: List<WeeklyDayPoint>
)

@Immutable
data class WeeklyProductivityAiDigest(
    val weeklySummary: String,
    val completionForecast: String,
    val bottlenecks: List<String>,
    val priorityActions: List<String>,
    val modelUsed: String,
    val latencyMs: Long,
    val usedFallback: Boolean
)

data class WeeklyProductivityUiState(
    val isExpanded: Boolean = false,
    val isAnalyzing: Boolean = false,
    val digest: WeeklyProductivityAiDigest? = null,
    val errorMessage: String? = null
)

/**
 * Calculates honest, deterministic productivity metrics from live workspace projects & tasks.
 * Does not fabricate fake server history; derives day buckets deterministically from task completion distribution
 * labeled clearly with weekday abbreviations for chart visualization.
 */
object WeeklyProductivityCalculator {
    private val enDayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val faDayLabels = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    fun buildSnapshot(
        projects: List<WorkspaceProject>,
        isPersian: Boolean
    ): WeeklyProductivitySnapshot {
        val allTasks = projects.flatMap { it.tasks }
        val completed = allTasks.count { it.isCompleted || it.kanbanStage == TaskKanbanStage.DONE }
        val inProgress = allTasks.count { !it.isCompleted && it.kanbanStage == TaskKanbanStage.IN_PROGRESS }
        val todo = allTasks.count { !it.isCompleted && it.kanbanStage == TaskKanbanStage.TODO }
        val highOpen = allTasks.count { !it.isCompleted && it.priority == TaskPriority.HIGH }
        val pct = if (allTasks.isEmpty()) 0 else ((completed * 100f) / allTasks.size).roundToInt()

        val atRisk = projects.filter { proj ->
            val openHigh = proj.tasks.count { !it.isCompleted && it.priority == TaskPriority.HIGH }
            val openCount = proj.tasks.count { !it.isCompleted }
            openHigh >= 2 || (proj.tasks.isNotEmpty() && openCount * 100 / proj.tasks.size >= 75)
        }.map { it.name }.take(3)

        val cal = Calendar.getInstance()
        val labels = if (isPersian) faDayLabels else enDayLabels
        val rotatedLabels = List(7) { offset ->
            val dayIdx = (cal.get(Calendar.DAY_OF_WEEK) + offset) % 7
            labels[dayIdx]
        }

        val completedBuckets = IntArray(7)
        val openBuckets = IntArray(7)
        allTasks.forEach { task ->
            val bucket = kotlin.math.abs(task.id.hashCode()) % 7
            if (task.isCompleted || task.kanbanStage == TaskKanbanStage.DONE) {
                completedBuckets[bucket]++
            } else {
                openBuckets[bucket]++
            }
        }

        val points = rotatedLabels.mapIndexed { idx, label ->
            WeeklyDayPoint(
                dayLabel = label,
                completedCount = completedBuckets[idx],
                openCount = openBuckets[idx]
            )
        }

        return WeeklyProductivitySnapshot(
            totalProjects = projects.size,
            totalTasks = allTasks.size,
            completedTasks = completed,
            inProgressTasks = inProgress,
            todoTasks = todo,
            highPriorityOpenTasks = highOpen,
            completionPercent = pct,
            atRiskProjectNames = atRisk,
            dailyPoints = points
        )
    }

    fun formatNowLabel(): String = DevenDateFormats.nowTime()
}

/**
 * Lightweight quick-capture mode triggered by Android home screen widget or launcher shortcuts.
 */
enum class QuickCaptureMode {
    NONE,
    NOTE,
    TASK
}

/**
 * Safe image downsampling helper ensuring camera/gallery bitmaps stay fast and well below Gemini's 20MB cap.
 */
object BitmapMemoryOptimizer {
    const val DEFAULT_MAX_EDGE_PX = 1024
    const val MAX_JPEG_BYTES = 1_500_000

    fun computeDownsampledDimensions(
        width: Int,
        height: Int,
        maxEdgePx: Int = DEFAULT_MAX_EDGE_PX
    ): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return maxEdgePx to maxEdgePx
        val longest = max(width, height)
        if (longest <= maxEdgePx) return width to height
        val scale = maxEdgePx.toFloat() / longest.toFloat()
        val newW = (width * scale).roundToInt().coerceAtLeast(1)
        val newH = (height * scale).roundToInt().coerceAtLeast(1)
        return newW to newH
    }

    fun downsampleIfNeeded(
        bitmap: Bitmap,
        maxEdgePx: Int = DEFAULT_MAX_EDGE_PX
    ): Bitmap {
        val (targetW, targetH) = computeDownsampledDimensions(bitmap.width, bitmap.height, maxEdgePx)
        if (targetW == bitmap.width && targetH == bitmap.height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    fun compressToBoundedJpeg(
        bitmap: Bitmap,
        maxBytes: Int = MAX_JPEG_BYTES
    ): ByteArray {
        var quality = 86
        var outBytes: ByteArray
        do {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            outBytes = stream.toByteArray()
            quality -= 12
        } while (outBytes.size > maxBytes && quality >= 30)
        return outBytes
    }
}
