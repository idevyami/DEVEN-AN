package com.example.cloud

import android.graphics.Bitmap
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.WeeklyProductivityAiDigest
import com.example.models.WeeklyProductivitySnapshot
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import org.json.JSONObject

/**
 * Gateway interface for live Wave 18 Gemini 4 AI operations (testable via overrides).
 */
interface GeminiWave18Gateway {
    suspend fun analyzeWeeklyProductivity(
        snapshot: WeeklyProductivitySnapshot,
        projectSummaries: List<String>,
        isPersian: Boolean
    ): Result<WeeklyProductivityAiDigest>

    suspend fun askAboutPrFileDiff(
        repoSlug: String,
        prNumber: Int,
        file: GitHubPullRequestDiffFile,
        question: String,
        isPersian: Boolean
    ): Result<GeminiTextExecutionResult>

    suspend fun analyzeLiveCameraFrame(
        bitmap: Bitmap,
        prompt: String,
        isPersian: Boolean
    ): Result<GeminiTextExecutionResult>
}

/**
 * Live Firebase AI Logic service powering Wave 18:
 * - Weekly Productivity & Bottleneck Analyzer (`Schema.obj` structured JSON)
 * - Per-File GitHub PR Diff Q&A (streaming Gemini 4 with split-timeout failover)
 * - Live Camera Multimodal Vision Analysis (`gemini-4-hydrogen` LOW -> `gemini-3.5-flash-lite` MINIMAL)
 *
 * Uses zero hardcoded API keys and never returns fabricated mock insights on failure.
 */
class GeminiWave18DevAndAnalyticsService : GeminiWave18Gateway {

    private val weeklyDigestSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "weeklySummary" to Schema.string(
                    description = "Concise 2-sentence executive summary of project progress and health."
                ),
                "completionForecast" to Schema.string(
                    description = "Short realistic delivery/velocity forecast based on current completion % and open high-priority tasks."
                ),
                "bottlenecks" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 4 concrete bottlenecks or risks derived from the real project metrics."
                ),
                "priorityActions" to Schema.array(
                    items = Schema.string(),
                    description = "Exactly 3 high-impact next actions for the coming week."
                )
            )
        )
    }

    override suspend fun analyzeWeeklyProductivity(
        snapshot: WeeklyProductivitySnapshot,
        projectSummaries: List<String>,
        isPersian: Boolean
    ): Result<WeeklyProductivityAiDigest> {
        val langInstruction = if (isPersian) {
            "تمام فیلدهای JSON را به فارسی حرفه‌ای، دقیق و کوتاه بنویس."
        } else {
            "Write all JSON fields in crisp, actionable, staff-engineer English."
        }

        val projectsText = projectSummaries.take(8).joinToString("\n").ifBlank { "(No projects yet)" }
        val atRiskText = snapshot.atRiskProjectNames.joinToString(", ").ifBlank { "None" }

        val prompt = """
            You are a Staff Engineering Manager analyzing live workspace productivity telemetry.
            $langInstruction

            Real Workspace Metrics:
            - Total Projects: ${snapshot.totalProjects}
            - Total Tasks: ${snapshot.totalTasks}
            - Completed: ${snapshot.completedTasks} (${snapshot.completionPercent}%)
            - In Progress: ${snapshot.inProgressTasks}
            - TODO: ${snapshot.todoTasks}
            - Open High-Priority Tasks: ${snapshot.highPriorityOpenTasks}
            - At-Risk Projects: $atRiskText

            Project Breakdown:
            $projectsText

            Generate strictly valid JSON matching the schema. Keep bottlenecks honest to the numbers above.
        """.trimIndent()

        val result = Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
            schema = weeklyDigestSchema,
            prompt = prompt,
            maxOutputTokens = 4096
        )

        return result.mapCatching { res ->
            val json = JSONObject(res.text)
            val summary = json.optString("weeklySummary").trim()
            val forecast = json.optString("completionForecast").trim()
            val bottlenecks = buildList {
                val arr = json.optJSONArray("bottlenecks")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            val actions = buildList {
                val arr = json.optJSONArray("priorityActions")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            if (summary.isBlank() && actions.isEmpty()) {
                throw IllegalStateException(
                    if (isPersian) "خروجی تحلیل هفتگی خالی بود. دوباره تلاش کنید."
                    else "Weekly productivity analysis returned empty output."
                )
            }
            WeeklyProductivityAiDigest(
                weeklySummary = summary,
                completionForecast = forecast,
                bottlenecks = bottlenecks,
                priorityActions = actions.take(3),
                modelUsed = res.modelUsed,
                latencyMs = res.latencyMs,
                usedFallback = res.usedFallback
            )
        }
    }

    override suspend fun askAboutPrFileDiff(
        repoSlug: String,
        prNumber: Int,
        file: GitHubPullRequestDiffFile,
        question: String,
        isPersian: Boolean
    ): Result<GeminiTextExecutionResult> {
        val cleanQuestion = question.trim().ifBlank {
            if (isPersian) {
                "ریسک‌ها، باگ‌های احتمالی و پیشنهاد بهبود این تغییر را بررسی کن."
            } else {
                "Identify any bugs, edge cases, security risks, and concrete improvements in this diff."
            }
        }
        val langInstruction = if (isPersian) {
            "پاسخ را به فارسی روشن، مهندسی و ساختاریافته (با بولت و بلوک کد کوتاه در صورت نیاز) بنویس."
        } else {
            "Reply concisely in clear staff-engineer English with bullet points and short code suggestions where helpful."
        }
        val clippedPatch = file.patch.take(6000).ifBlank { "(Binary or empty patch metadata)" }

        val prompt = """
            You are performing a focused Pull Request diff review.
            Repository: $repoSlug
            PR: #$prNumber
            File: ${file.filename} (status=${file.status}, +${file.additions}/-${file.deletions})
            $langInstruction

            Unified Diff Patch:
            ```diff
            $clippedPatch
            ```

            Developer Question:
            $cleanQuestion
        """.trimIndent()

        return Gemini4FailoverExecutor.generateTextWithFailover(
            prompt = prompt,
            maxOutputTokens = 3072
        )
    }

    override suspend fun analyzeLiveCameraFrame(
        bitmap: Bitmap,
        prompt: String,
        isPersian: Boolean
    ): Result<GeminiTextExecutionResult> {
        val cleanPrompt = prompt.trim().ifBlank {
            if (isPersian) {
                "این تصویر را با دقت مهندسی تحلیل کن و هر خطا، نمودار، کد یا نکته کلیدی را توضیح بده."
            } else {
                "Analyze this live camera frame with engineering precision. Highlight errors, code, diagrams, or actionable next steps."
            }
        }
        val langInstruction = if (isPersian) {
            "به فارسی دقیق، خلاصه و کاربردی پاسخ بده."
        } else {
            "Respond concisely and accurately in English."
        }
        val payload = content {
            image(bitmap)
            text("$langInstruction\n\n$cleanPrompt")
        }
        return Gemini4FailoverExecutor.generateMultimodalTextWithFailover(
            content = payload,
            maxOutputTokens = 2048
        )
    }
}
