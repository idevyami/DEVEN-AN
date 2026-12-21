package com.example.cloud

import com.example.models.DailyBriefingResult
import com.example.models.ObsidianVaultNote
import com.example.models.WeeklyProductivityCalculator
import com.example.models.WorkspaceProject
import com.google.firebase.ai.type.Schema
import org.json.JSONObject

/**
 * Testable gateway for the Wave 21 AI-assisted Daily Briefing across tasks, notes, and focus logs.
 */
interface GeminiWave21BriefingGateway {
    suspend fun generateDailyBriefing(
        project: WorkspaceProject?,
        vaultNotes: List<ObsidianVaultNote>,
        totalFocusMinutes: Int,
        dailyGoalMinutes: Int,
        isPersian: Boolean
    ): Result<DailyBriefingResult>
}

/**
 * Production Wave 21 briefing service powered exclusively by [Gemini4FailoverExecutor]
 * (`gemini-4-hydrogen` LOW -> `gemini-3.5-flash-lite` MINIMAL) with strict JSON schema output.
 */
class GeminiWave21DailyBriefingService : GeminiWave21BriefingGateway {

    private val briefingSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "headline" to Schema.string(description = "One crisp executive headline for today's focus."),
                "topPriorities" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 4 actionable priorities referencing real tasks from the project."
                ),
                "riskWatch" to Schema.string(description = "Single key bottleneck, overdue risk, or blind spot."),
                "suggestedFirstStep" to Schema.string(description = "One concrete 15-minute first action to build momentum."),
                "noteConnections" to Schema.array(
                    items = Schema.string(),
                    description = "Up to 3 relevant Vault note titles connected to today's work."
                )
            )
        )
    }

    override suspend fun generateDailyBriefing(
        project: WorkspaceProject?,
        vaultNotes: List<ObsidianVaultNote>,
        totalFocusMinutes: Int,
        dailyGoalMinutes: Int,
        isPersian: Boolean
    ): Result<DailyBriefingResult> {
        val taskLines = project?.tasks
            ?.take(20)
            ?.joinToString("\n") { t ->
                val status = if (t.isCompleted) "DONE" else t.kanbanStage.name
                "- [$status | ${t.priority.name}] ${t.title}"
            }.orEmpty().ifBlank { "(No tasks yet)" }

        val noteLines = vaultNotes
            .take(10)
            .joinToString("\n") { n ->
                "- ${n.title}: ${n.markdownBody.replace('\n', ' ').take(140)}"
            }.ifBlank { "(No vault notes yet)" }

        val langRule = if (isPersian) {
            "Write headline, topPriorities, riskWatch, and suggestedFirstStep in clear, sharp Persian. Keep note titles exact."
        } else {
            "Write headline, topPriorities, riskWatch, and suggestedFirstStep in concise, direct English."
        }

        val prompt = """
            You are a crisp Engineering Chief of Staff creating a Daily Focus Briefing.
            $langRule

            Active Project: ${project?.name ?: "DEVEN Workspace"}
            Focus Progress: $totalFocusMinutes / $dailyGoalMinutes minutes logged.

            Tasks:
            $taskLines

            Recent Vault Notes:
            $noteLines

            Return strictly valid JSON matching the schema. Do not invent fake tasks or notes.
        """.trimIndent()

        return Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
            schema = briefingSchema,
            prompt = prompt,
            maxOutputTokens = 1536
        ).mapCatching { res ->
            parseBriefingJson(res.text, res.modelUsed, res.latencyMs, isPersian)
        }
    }

    companion object {
        fun parseBriefingJson(
            rawJson: String,
            modelUsed: String,
            latencyMs: Long,
            isPersian: Boolean
        ): DailyBriefingResult {
            val obj = JSONObject(rawJson)
            val headline = obj.optString("headline").trim()
            val priorities = buildList {
                val arr = obj.optJSONArray("topPriorities")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            val notes = buildList {
                val arr = obj.optJSONArray("noteConnections")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            if (headline.isBlank() && priorities.isEmpty()) {
                throw IllegalStateException(
                    if (isPersian) "خروجی گزارش روزانه خالی بود." else "Daily briefing returned empty output."
                )
            }
            return DailyBriefingResult(
                headline = headline.ifBlank { if (isPersian) "برنامه تمرکز امروز" else "Today's Focus Plan" },
                topPriorities = priorities.take(5),
                riskWatch = obj.optString("riskWatch").trim(),
                suggestedFirstStep = obj.optString("suggestedFirstStep").trim(),
                noteConnections = notes.take(4),
                generatedAtLabel = WeeklyProductivityCalculator.formatNowLabel(),
                modelUsed = modelUsed,
                latencyMs = latencyMs
            )
        }
    }
}
