package com.example.cloud

import com.example.models.AiSprintPlannedTask
import com.example.models.AiSprintPlannerResult
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.google.firebase.ai.type.Schema
import org.json.JSONObject

/**
 * Gateway for live Gemini 4 AI Sprint Planning onto the active project's Kanban board.
 */
interface GeminiSprintPlannerGateway {
    suspend fun generateKanbanSprintPlan(
        sprintGoal: String,
        projectName: String,
        existingTaskTitles: List<String>,
        isPersian: Boolean
    ): Result<AiSprintPlannerResult>
}

/**
 * Live Firebase AI Logic service powering Wave 17's AI Sprint Planner.
 * Uses Gemini 4 (`gemini-4-hydrogen` ThinkingLevel.LOW) with automatic split-timeout failover
 * to `gemini-3.5-flash-lite` (ThinkingLevel.MINIMAL) and `Schema.obj` structured JSON output.
 * Never returns fabricated mock tasks on failure.
 */
class GeminiWave17SprintPlannerService : GeminiSprintPlannerGateway {

    private val sprintPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "sprintSummary" to Schema.string(
                    description = "Concise 1-2 sentence sprint overview in the user's language."
                ),
                "tasks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Concrete, actionable task title (under 80 chars)"),
                            "category" to Schema.string(description = "Short uppercase category tag such as ARCH, UI, QA, API, DOCS, SEC"),
                            "priority" to Schema.enumeration(
                                values = listOf("HIGH", "MEDIUM", "LOW"),
                                description = "Task priority level"
                            ),
                            "kanbanStage" to Schema.enumeration(
                                values = listOf("TODO", "IN_PROGRESS"),
                                description = "Recommended starting Kanban column (pick 1-2 immediate kickoff items as IN_PROGRESS, rest TODO)"
                            )
                        )
                    ),
                    description = "4 to 7 well-scoped, prioritized sprint tasks avoiding duplicates with existing tasks."
                )
            )
        )
    }

    override suspend fun generateKanbanSprintPlan(
        sprintGoal: String,
        projectName: String,
        existingTaskTitles: List<String>,
        isPersian: Boolean
    ): Result<AiSprintPlannerResult> {
        val cleanGoal = sprintGoal.trim()
        if (cleanGoal.length < 4) {
            return Result.failure(
                IllegalArgumentException(
                    if (isPersian) "لطفاً هدف اسپرینت را حداقل با چند کلمه مشخص کنید."
                    else "Please describe your sprint goal in a few words."
                )
            )
        }

        val languageInstruction = if (isPersian) {
            "تمام عنوان‌های تسک‌ها و sprintSummary را به فارسی حرفه‌ای، روشن و اجرایی بنویس. مقدار category کوتاه و انگلیسی باشد (مثل UI، API، QA، ARCH)."
        } else {
            "Write sprintSummary and all task titles in clear, actionable English. Keep category as a short uppercase tag (e.g., UI, API, QA, ARCH)."
        }

        val existingDigest = if (existingTaskTitles.isEmpty()) {
            "(None yet)"
        } else {
            existingTaskTitles.take(12).joinToString("; ")
        }

        val prompt = """
            You are an expert Agile Technical Program Manager building a focused Kanban sprint plan.
            Active Project: $projectName
            Existing Tasks (avoid duplicating these): $existingDigest
            $languageInstruction

            Sprint Goal:
            $cleanGoal

            Return strictly valid JSON matching the schema with 4 to 6 high-impact tasks.
            Place the 1 or 2 most critical first tasks in IN_PROGRESS and the rest in TODO.
        """.trimIndent()

        val execResult = Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
            schema = sprintPlanSchema,
            prompt = prompt,
            maxOutputTokens = 4096
        )

        return execResult.mapCatching { res ->
            val json = JSONObject(res.text)
            val summary = json.optString("sprintSummary").trim().ifBlank {
                if (isPersian) "برنامه اسپرینت برای هدف «$cleanGoal» آماده شد."
                else "Sprint plan ready for: $cleanGoal"
            }
            val parsedTasks = buildList {
                val arr = json.optJSONArray("tasks")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val title = obj.optString("title").trim()
                        if (title.isBlank()) continue
                        val category = obj.optString("category", "SPRINT")
                            .trim()
                            .uppercase()
                            .take(12)
                            .ifBlank { "SPRINT" }
                        val priority = TaskPriority.entries.firstOrNull {
                            it.name.equals(obj.optString("priority").trim(), ignoreCase = true)
                        } ?: TaskPriority.MEDIUM
                        val stage = when (obj.optString("kanbanStage").trim().uppercase()) {
                            "IN_PROGRESS" -> TaskKanbanStage.IN_PROGRESS
                            "DONE" -> TaskKanbanStage.DONE
                            else -> TaskKanbanStage.TODO
                        }
                        add(
                            AiSprintPlannedTask(
                                title = title,
                                category = category,
                                priority = priority,
                                kanbanStage = stage
                            )
                        )
                    }
                }
            }
            if (parsedTasks.isEmpty()) {
                throw IllegalStateException(
                    if (isPersian) "مدل هیچ وظیفه‌ای برای این اسپرینت برنگرداند. لطفاً با توضیح دقیق‌تر دوباره تلاش کنید."
                    else "Gemini returned an empty sprint task list. Please retry with a clearer goal."
                )
            }
            AiSprintPlannerResult(
                sprintSummary = summary,
                tasks = parsedTasks,
                modelUsed = res.modelUsed,
                latencyMs = res.latencyMs,
                usedFallback = res.usedFallback
            )
        }
    }
}
