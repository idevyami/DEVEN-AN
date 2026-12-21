package com.example.cloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.models.RoundtableAgentSeat
import com.example.models.RoundtableAgreementDelta
import com.example.models.RoundtableContribution
import com.example.models.RoundtablePhaseInferencePayload
import com.example.models.RoundtablePhaseState
import com.example.models.RoundtablePhaseType
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillCategory
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONObject
import com.example.models.DevenDateFormats
import java.util.Locale

private const val TAG = "GeminiLiveAiService"
private const val GEMINI_MODEL_NAME = GEMINI_4_PRIMARY_MODEL

enum class GeminiReasoningMode(
    val titleFa: String,
    val titleEn: String,
    val badge: String
) {
    STEROIDS_PLANNER("برنامه‌ریز استروئید AI", "Steroids Master Planner", "PLANNER"),
    COUNCIL_SYNTHESIS("سنتز شورای ۹ اپ", "9-App Council Synthesis", "COUNCIL"),
    FORGE_PROMPT_REFINE("ارتقای پرامپت ۱۱بخشی", "Prompt Forge Refiner", "FORGE"),
    VAULT_RESEARCH_QA("پژوهش در خزانه Obsidian", "Obsidian Vault Q&A", "VAULT")
}

data class GeminiStructuredActionPlan(
    val executiveSummary: String = "",
    val recommendedTasks: List<String> = emptyList(),
    val suggestedObsidianTitle: String = "",
    val suggestedWikiLinks: List<String> = emptyList(),
    val confidencePercent: Int = 92
)

sealed interface GeminiInferenceUiState {
    data object Idle : GeminiInferenceUiState
    data class Loading(val mode: GeminiReasoningMode) : GeminiInferenceUiState
    data class Streaming(
        val mode: GeminiReasoningMode,
        val partialText: String
    ) : GeminiInferenceUiState
    data class Success(
        val mode: GeminiReasoningMode,
        val fullText: String,
        val structuredPlan: GeminiStructuredActionPlan? = null,
        val modelUsed: String = GEMINI_MODEL_NAME,
        val latencyMs: Long = 0L,
        val usedFallback: Boolean = false
    ) : GeminiInferenceUiState
    data class Error(
        val mode: GeminiReasoningMode,
        val message: String
    ) : GeminiInferenceUiState
}

sealed interface ConsoleChatStreamEvent {
    data class Chunk(val accumulatedText: String) : ConsoleChatStreamEvent
    data class Completed(
        val fullText: String,
        val modelUsed: String = GEMINI_MODEL_NAME,
        val latencyMs: Long = 0L,
        val usedFallback: Boolean = false,
        val webCitations: List<com.example.models.WebCitationSource> = emptyList(),
        val webSearchQueries: List<String> = emptyList(),
        val extractedActionItems: List<String> = emptyList()
    ) : ConsoleChatStreamEvent
    data class Failed(val message: String) : ConsoleChatStreamEvent
}

/**
 * Real Firebase AI Logic client calling Gemini 4 (`gemini-4-hydrogen` with ThinkingLevel.LOW)
 * and automatically failing over to `gemini-3.5-flash-lite` (ThinkingLevel.MINIMAL) on transient errors or timeouts.
 * Uses `generateContentStream()` across text, multimodal vision, and schema-enforced structured JSON.
 */
class GeminiLiveAiService {

    private val structuredActionSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "executiveSummary" to Schema.string(
                    description = "Concise strategic synthesis in the user's language (Persian or English)"
                ),
                "recommendedTasks" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 5 concrete actionable engineering or workflow tasks"
                ),
                "suggestedObsidianTitle" to Schema.string(
                    description = "Concise title for saving this result to Obsidian Vault"
                ),
                "suggestedWikiLinks" to Schema.array(
                    items = Schema.string(),
                    description = "Relevant [[WikiLink]] tags connecting this output to the knowledge graph"
                ),
                "confidencePercent" to Schema.integer(
                    description = "Confidence score between 0 and 100"
                )
            )
        )
    }

    private val skillBlueprintSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "titleFa" to Schema.string(description = "Concise Persian skill title"),
                "titleEn" to Schema.string(description = "Concise English skill title"),
                "descriptionFa" to Schema.string(description = "Persian description of what this skill automates"),
                "descriptionEn" to Schema.string(description = "English description of what this skill automates"),
                "category" to Schema.enumeration(
                    values = listOf("APP_CONNECT", "PHONE_CONTROL", "AI_WORKFLOW", "HYBRID_OMNI"),
                    description = "Primary skill category"
                ),
                "voiceTriggerPhrase" to Schema.string(description = "Short phrase to invoke this skill by voice"),
                "parameters" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "key" to Schema.string(description = "snake_case parameter key without braces"),
                            "labelFa" to Schema.string(description = "Persian label"),
                            "labelEn" to Schema.string(description = "English label"),
                            "defaultValue" to Schema.string(description = "Sensible default value")
                        )
                    ),
                    description = "0 to 4 runtime template parameters referenced via {{key}}"
                ),
                "steps" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "actionType" to Schema.enumeration(
                                values = listOf(
                                    "LAUNCH_APP_OR_DEEPLINK",
                                    "SPLIT_SCREEN_CONNECT",
                                    "PHONE_SYSTEM_CONTROL",
                                    "CLIPBOARD_SHARE_BRIDGE",
                                    "STEROIDS_GESTURE",
                                    "MCP_TOOL_CALL",
                                    "GEMINI_AI_REASON",
                                    "GEMINI_VISION_ANALYZE",
                                    "COUNCIL_OR_FORGE_SYNC",
                                    "OBSIDIAN_SAVE_NOTE",
                                    "WAIT_OR_APPROVAL_GATE",
                                    "ARTEMIS_PHONE_AGENT"
                                ),
                                description = "Executable Android/DEVEN step action type"
                            ),
                            "titleFa" to Schema.string(description = "Step title in Persian"),
                            "titleEn" to Schema.string(description = "Step title in English"),
                            "targetAppOrControl" to Schema.string(
                                description = "Target package/app (e.g. com.anthropic.claude), phone setting (WIFI_SETTINGS, SOUND_SETTINGS, BATTERY_SETTINGS, DISPLAY_SETTINGS, BLUETOOTH_SETTINGS, ALARMS_CLOCK), MCP tool, or Obsidian folder"
                            ),
                            "payloadTemplate" to Schema.string(
                                description = "Action payload or prompt template optionally containing {{param}} placeholders"
                            ),
                            "requiresApproval" to Schema.boolean(
                                description = "True only if human confirmation is recommended before running this step"
                            )
                        )
                    ),
                    description = "3 to 6 sequential executable steps"
                )
            )
        )
    }

    fun streamConsoleChat(
        userMessage: String,
        recentHistory: List<Pair<Boolean, String>>,
        workspaceContext: String,
        isPersian: Boolean
    ): Flow<ConsoleChatStreamEvent> = flow {
        val langRule = if (isPersian) {
            "Respond in clear, natural, modern Persian (فارسی) unless the user asks in English. Keep formatting crisp with Markdown."
        } else {
            "Respond in clear, concise technical English unless the user asks in Persian. Keep formatting crisp with Markdown."
        }
        val historyBlock = recentHistory
            .takeLast(8)
            .joinToString("\n") { (isUser, content) ->
                val role = if (isUser) "User" else "Assistant"
                "$role: ${content.trim().take(600)}"
            }
            .ifBlank { "(New conversation thread)" }

        val composedPrompt = buildString {
            appendLine("You are DEVEN, an intelligent workspace assistant running live on Gemini 4.")
            appendLine(langRule)
            appendLine("Be direct, helpful, accurate, and grounded in the active workspace context below when relevant.")
            appendLine()
            appendLine("=== ACTIVE WORKSPACE CONTEXT ===")
            appendLine(workspaceContext.take(2800))
            appendLine()
            appendLine("=== RECENT CONVERSATION HISTORY ===")
            appendLine(historyBlock)
            appendLine()
            appendLine("=== NEW USER MESSAGE ===")
            appendLine(userMessage.trim())
        }

        try {
            val result = Gemini4FailoverExecutor.generateTextWithFailover(
                prompt = composedPrompt,
                maxOutputTokens = 4096,
                onPrimaryChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) },
                onFallbackChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) }
            )
            result.fold(
                onSuccess = { exec ->
                    emit(
                        ConsoleChatStreamEvent.Completed(
                            fullText = exec.text,
                            modelUsed = exec.modelUsed,
                            latencyMs = exec.latencyMs,
                            usedFallback = exec.usedFallback
                        )
                    )
                },
                onFailure = { err ->
                    emit(ConsoleChatStreamEvent.Failed(formatUserError(err, isPersian, "Console Gemini chat")))
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Console Gemini chat stream failed", e)
            emit(ConsoleChatStreamEvent.Failed(formatUserError(e, isPersian, "Console Gemini chat")))
        }
    }

    fun streamConsoleMultimodalChat(
        userMessage: String,
        bitmap: Bitmap,
        recentHistory: List<Pair<Boolean, String>>,
        workspaceContext: String,
        isPersian: Boolean
    ): Flow<ConsoleChatStreamEvent> = flow {
        val langRule = if (isPersian) {
            "Respond in clear, natural, modern Persian (فارسی) unless the user asks in English. Use clean Markdown."
        } else {
            "Respond in clear, concise technical English unless the user asks in Persian. Use clean Markdown."
        }
        val historyBlock = recentHistory
            .takeLast(6)
            .joinToString("\n") { (isUser, content) ->
                val role = if (isUser) "User" else "Assistant"
                "$role: ${content.trim().take(400)}"
            }
            .ifBlank { "(New conversation thread)" }

        val effectivePrompt = userMessage.trim().ifBlank {
            if (isPersian) {
                "این تصویر یا اسکرین‌شات را با دقت تحلیل کن و نکات کلیدی، متن‌ها یا خطاهای آن و اقدام پیشنهادی بعدی را بگو."
            } else {
                "Analyze this attached image or screenshot thoroughly, extract key text/errors, and suggest next steps."
            }
        }

        val composedPrompt = buildString {
            appendLine("You are DEVEN, an intelligent multimodal assistant running live on Gemini 4.")
            appendLine(langRule)
            appendLine("Inspect the attached image carefully and answer the user's request directly.")
            appendLine()
            appendLine("=== ACTIVE WORKSPACE CONTEXT ===")
            appendLine(workspaceContext.take(1800))
            appendLine()
            appendLine("=== RECENT CONVERSATION HISTORY ===")
            appendLine(historyBlock)
            appendLine()
            appendLine("=== USER REQUEST ABOUT ATTACHED IMAGE ===")
            appendLine(effectivePrompt)
        }

        try {
            val payload = content {
                image(bitmap)
                text(composedPrompt)
            }
            val result = Gemini4FailoverExecutor.generateMultimodalTextWithFailover(
                content = payload,
                maxOutputTokens = 4096,
                onPrimaryChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) },
                onFallbackChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) }
            )
            result.fold(
                onSuccess = { exec ->
                    emit(
                        ConsoleChatStreamEvent.Completed(
                            fullText = exec.text,
                            modelUsed = exec.modelUsed,
                            latencyMs = exec.latencyMs,
                            usedFallback = exec.usedFallback
                        )
                    )
                },
                onFailure = { err ->
                    emit(ConsoleChatStreamEvent.Failed(formatUserError(err, isPersian, "Console multimodal Gemini chat")))
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Console multimodal Gemini chat stream failed", e)
            emit(ConsoleChatStreamEvent.Failed(formatUserError(e, isPersian, "Console multimodal Gemini chat")))
        }
    }

    fun streamReasoning(
        mode: GeminiReasoningMode,
        userPrompt: String,
        workspaceContext: String,
        isPersian: Boolean
    ): Flow<GeminiInferenceUiState> = flow {
        emit(GeminiInferenceUiState.Loading(mode))
        val langInstruction = if (isPersian) {
            "Respond clearly in natural, technical Persian (فارسی) with clean Markdown bullet points."
        } else {
            "Respond clearly in concise technical English with clean Markdown bullet points."
        }
        val roleDirective = when (mode) {
            GeminiReasoningMode.STEROIDS_PLANNER ->
                "You are the Mobile AI-on-Steroids Autonomous Execution Planner. Break the goal into concrete mobile app orchestration steps, local MCP tool checks, and safety diff gates."
            GeminiReasoningMode.COUNCIL_SYNTHESIS ->
                "You are the 9-App AI Council Final Synthesizer. Resolve conflicting viewpoints, surface architectural risks (Red-Team), and issue a crisp unified decision."
            GeminiReasoningMode.FORGE_PROMPT_REFINE ->
                "You are The Forge 11-Section Prompt Architect. Upgrade the user's prompt with strict context, constraints, edge cases, and verification criteria."
            GeminiReasoningMode.VAULT_RESEARCH_QA ->
                "You are the Obsidian & NotebookLM Grounded Vault Analyst. Answer strictly grounded in the provided vault context and cite relevant [[WikiLinks]]."
        }

        val composedPrompt = buildString {
            appendLine(roleDirective)
            appendLine(langInstruction)
            appendLine()
            appendLine("=== WORKSPACE CONTEXT ===")
            appendLine(workspaceContext.take(4500))
            appendLine()
            appendLine("=== USER DIRECTIVE ===")
            appendLine(userPrompt.trim())
        }

        try {
            val result = Gemini4FailoverExecutor.generateTextWithFailover(
                prompt = composedPrompt,
                maxOutputTokens = 4096,
                onPrimaryChunk = { acc -> emit(GeminiInferenceUiState.Streaming(mode, acc)) },
                onFallbackChunk = { acc -> emit(GeminiInferenceUiState.Streaming(mode, acc)) }
            )
            result.fold(
                onSuccess = { exec ->
                    emit(
                        GeminiInferenceUiState.Success(
                            mode = mode,
                            fullText = exec.text,
                            modelUsed = exec.modelUsed,
                            latencyMs = exec.latencyMs,
                            usedFallback = exec.usedFallback
                        )
                    )
                },
                onFailure = { err ->
                    emit(
                        GeminiInferenceUiState.Error(
                            mode = mode,
                            message = formatUserError(err, isPersian, "Gemini streaming")
                        )
                    )
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            emit(
                GeminiInferenceUiState.Error(
                    mode = mode,
                    message = formatUserError(e, isPersian, "Gemini streaming")
                )
            )
        }
    }

    suspend fun generateStructuredPlan(
        mode: GeminiReasoningMode,
        userPrompt: String,
        workspaceContext: String,
        isPersian: Boolean
    ): Result<GeminiStructuredActionPlan> {
        val langHint = if (isPersian) "Write values in Persian (فارسی)." else "Write values in English."
        val composed = """
            Mode: ${mode.titleEn}
            $langHint
            Context:
            ${workspaceContext.take(3500)}
            
            Directive:
            ${userPrompt.trim()}
        """.trimIndent()

        return try {
            val exec = Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
                schema = structuredActionSchema,
                prompt = composed,
                maxOutputTokens = 4096
            ).getOrElse { return Result.failure(it) }

            val json = JSONObject(exec.text)
            val tasksArr = json.optJSONArray("recommendedTasks")
            val tasks = buildList {
                if (tasksArr != null) {
                    for (i in 0 until tasksArr.length()) {
                        val item = tasksArr.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }
            val linksArr = json.optJSONArray("suggestedWikiLinks")
            val links = buildList {
                if (linksArr != null) {
                    for (i in 0 until linksArr.length()) {
                        val item = linksArr.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }
            Result.success(
                GeminiStructuredActionPlan(
                    executiveSummary = json.optString("executiveSummary").trim(),
                    recommendedTasks = tasks,
                    suggestedObsidianTitle = json.optString("suggestedObsidianTitle")
                        .ifBlank { "Gemini ${mode.badge} Brief" },
                    suggestedWikiLinks = links,
                    confidencePercent = json.optInt("confidencePercent", 90).coerceIn(0, 100)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini structured generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun synthesizeSkillBlueprint(
        userDescription: String,
        installedAppsSummary: String,
        isPersian: Boolean
    ): Result<RecordedSkill> {
        val composedPrompt = """
            You are the DEVEN Android Record Skill Architect (similar to Claude Skills / SKILL.md).
            Convert the user's natural-language or voice instruction into a reusable, safe, Play-compliant Android Skill blueprint.
            Available installed AI apps: $installedAppsSummary
            Available native phone controls: WIFI_SETTINGS, BLUETOOTH_SETTINGS, DISPLAY_SETTINGS, SOUND_SETTINGS, BATTERY_SETTINGS, ALARMS_CLOCK, APPS_MANAGER, SHARE_SHEET.
            Primary UI language: ${if (isPersian) "Persian (provide natural Persian + English fields)" else "English (provide both English and Persian fields)"}.
            Use {{parameter_key}} placeholders inside payloadTemplate whenever user input should be customizable per run.
            
            User Skill Request:
            ${userDescription.trim()}
        """.trimIndent()

        return try {
            val exec = Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
                schema = skillBlueprintSchema,
                prompt = composedPrompt,
                maxOutputTokens = 4096
            ).getOrElse { return Result.failure(it) }

            parseSynthesizedSkillResponse(
                rawJson = exec.text,
                fallbackDescription = userDescription,
                sourceOrigin = if (exec.usedFallback) "GEMINI_4_FALLBACK" else "GEMINI_4_AI"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini skill synthesis failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeImageWithVision(
        bitmap: Bitmap,
        prompt: String,
        isPersian: Boolean
    ): Result<String> {
        val directive = buildString {
            appendLine(
                if (isPersian) {
                    "شما تحلیل‌گر بینایی ماشین DEVEN با Gemini 4 هستید. تصویر یا اسکرین‌شات را با دقت تحلیل کن، عناصر مهم، متن‌ها، خطاها و اقدام پیشنهادی بعدی را به فارسی دقیق و خلاصه گزارش بده."
                } else {
                    "You are the DEVEN Gemini 4 Multimodal Vision Analyst. Inspect the screenshot or photo and return key UI elements, extracted text/errors, and concise next actions."
                }
            )
            appendLine("User instruction: ${prompt.ifBlank { "Inspect this image thoroughly." }}")
        }

        return try {
            val payload = content {
                image(bitmap)
                text(directive)
            }
            val exec = Gemini4FailoverExecutor.generateMultimodalTextWithFailover(
                content = payload,
                maxOutputTokens = 4096
            ).getOrElse { return Result.failure(it) }
            Result.success(exec.text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini Vision analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun synthesizeSkillFromImage(
        bitmap: Bitmap,
        userHint: String,
        installedAppsSummary: String,
        isPersian: Boolean
    ): Result<RecordedSkill> {
        val visionPrompt = """
            You are the DEVEN Visual Skill Architect.
            Inspect the attached screenshot/photo carefully and synthesize a structured, reusable Play-compliant SKILL.md workflow based on what is shown on screen plus the user's goal.
            Include GEMINI_VISION_ANALYZE if the skill itself should inspect images or screenshots at runtime.
            Available installed AI apps: $installedAppsSummary
            Primary UI language: ${if (isPersian) "Persian (with clean English fields)" else "English (with Persian equivalents)"}.
            User hint: ${userHint.ifBlank { "Convert this screen workflow into a reusable automation skill." }}
        """.trimIndent()

        return try {
            val payload = content {
                image(bitmap)
                text(visionPrompt)
            }
            val exec = Gemini4FailoverExecutor.generateStructuredContentWithFailover(
                schema = skillBlueprintSchema,
                content = payload,
                maxOutputTokens = 4096
            ).getOrElse { return Result.failure(it) }

            parseSynthesizedSkillResponse(
                rawJson = exec.text,
                fallbackDescription = userHint.ifBlank { "Screenshot-synthesized Gemini Vision skill" },
                sourceOrigin = if (exec.usedFallback) "GEMINI_4_VISION_FALLBACK" else "GEMINI_4_VISION"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini Vision skill synthesis failed", e)
            Result.failure(e)
        }
    }

    private fun parseSynthesizedSkillResponse(
        rawJson: String?,
        fallbackDescription: String,
        sourceOrigin: String
    ): Result<RecordedSkill> {
        val text = rawJson ?: return Result.failure(IllegalStateException("Gemini returned empty Skill JSON."))
        val json = JSONObject(text)
        val skillId = "skill_gem_${System.currentTimeMillis()}"
        val titleFa = json.optString("titleFa").trim().ifBlank { "مهارت هوشمند ساخته‌شده با Gemini 4" }
        val titleEn = json.optString("titleEn").trim().ifBlank { "Gemini 4 Synthesized Skill" }
        val descFa = json.optString("descriptionFa").trim().ifBlank { fallbackDescription.take(240) }
        val descEn = json.optString("descriptionEn").trim().ifBlank { fallbackDescription.take(240) }
        val category = enumValues<SkillCategory>().firstOrNull {
            it.name.equals(json.optString("category"), ignoreCase = true)
        } ?: SkillCategory.HYBRID_OMNI
        val voiceTrigger = json.optString("voiceTriggerPhrase").trim().ifBlank { titleFa.take(30) }

        val paramsArr = json.optJSONArray("parameters")
        val params = buildList {
            if (paramsArr != null) {
                for (i in 0 until paramsArr.length()) {
                    val obj = paramsArr.optJSONObject(i) ?: continue
                    val rawKey = obj.optString("key").replace(Regex("[^a-zA-Z0-9_]"), "").trim()
                    if (rawKey.isNotBlank()) {
                        add(
                            SkillParameterSpec(
                                key = rawKey,
                                labelFa = obj.optString("labelFa").ifBlank { rawKey },
                                labelEn = obj.optString("labelEn").ifBlank { rawKey },
                                defaultValue = obj.optString("defaultValue"),
                                required = true
                            )
                        )
                    }
                }
            }
        }

        val stepsArr = json.optJSONArray("steps")
        val steps = buildList {
            if (stepsArr != null) {
                for (i in 0 until stepsArr.length()) {
                    val obj = stepsArr.optJSONObject(i) ?: continue
                    val actionType = enumValues<SkillStepActionType>().firstOrNull {
                        it.name.equals(obj.optString("actionType"), ignoreCase = true)
                    } ?: SkillStepActionType.GEMINI_AI_REASON
                    add(
                        RecordedSkillStep(
                            id = "${skillId}_st_${i + 1}",
                            orderIndex = i + 1,
                            actionType = actionType,
                            titleFa = obj.optString("titleFa").ifBlank { actionType.titleFa },
                            titleEn = obj.optString("titleEn").ifBlank { actionType.titleEn },
                            targetAppOrControl = obj.optString("targetAppOrControl").ifBlank { "DEVEN_CORE" },
                            payloadTemplate = obj.optString("payloadTemplate").ifBlank { fallbackDescription.take(180) },
                            requiresApproval = obj.optBoolean("requiresApproval", false)
                        )
                    )
                }
            }
        }

        if (steps.isEmpty()) {
            return Result.failure(IllegalStateException("Gemini generated a skill with no executable steps."))
        }

        val compiledSkill = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = skillId,
                slug = SkillRecorderEngine.slugify(titleEn),
                titleFa = titleFa,
                titleEn = titleEn,
                descriptionFa = descFa,
                descriptionEn = descEn,
                category = category,
                voiceTriggerPhrase = voiceTrigger,
                sourceOrigin = sourceOrigin,
                parameters = params,
                steps = steps,
                compiledSkillMarkdown = "",
                runsCount = 0,
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )
        return Result.success(compiledSkill)
    }

    private val roundtablePhaseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "phaseSummary" to Schema.string(
                    description = "Concise 2-3 sentence summary of what the roundtable achieved in this phase"
                ),
                "consensusScore" to Schema.integer(
                    description = "Estimated team alignment percentage from 0 to 100 after this phase"
                ),
                "contributions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "agentId" to Schema.string(description = "Exact agentId from the seated agents list"),
                            "headline" to Schema.string(description = "Short punchy title for this agent's turn"),
                            "argumentBody" to Schema.string(description = "Focused 2-4 sentence technical/strategic argument"),
                            "targetAgentId" to Schema.string(
                                description = "Optional peer agentId being critiqued or reconciled with",
                                nullable = true
                            ),
                            "agreementDelta" to Schema.enumeration(
                                values = listOf("ALIGN", "CHALLENGE", "SYNTHESIZE", "NEUTRAL"),
                                description = "Relationship of this contribution to peers"
                            ),
                            "confidencePercent" to Schema.integer(description = "Agent confidence score 0-100")
                        ),
                        optionalProperties = listOf("targetAgentId")
                    ),
                    description = "One structured contribution per seated AI agent participating in this phase"
                ),
                "finalVerdict" to Schema.string(
                    description = "Only for FINAL_CONSENSUS phase: unified executive verdict",
                    nullable = true
                ),
                "dissentNotes" to Schema.array(
                    items = Schema.string(),
                    description = "Remaining trade-offs or minority caveats to watch",
                    nullable = true
                ),
                "actionableNextSteps" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 5 concrete implementation steps from consensus",
                    nullable = true
                )
            ),
            optionalProperties = listOf("finalVerdict", "dissentNotes", "actionableNextSteps")
        )
    }

    suspend fun deliberateRoundtablePhase(
        topic: String,
        phase: RoundtablePhaseType,
        seatedAgents: List<RoundtableAgentSeat>,
        priorPhases: List<RoundtablePhaseState>,
        isPersian: Boolean
    ): Result<RoundtablePhaseInferencePayload> {
        val langDirective = if (isPersian) {
            "Respond entirely in clear, natural, modern Persian (Farsi) for all human-readable fields while keeping exact agentId values unchanged."
        } else {
            "Respond in clear, crisp English for all human-readable fields while keeping exact agentId values unchanged."
        }
        val agentsRoster = seatedAgents.joinToString("\n") { seat ->
            "- agentId=${seat.id} | name=${if (isPersian) seat.nameFa else seat.nameEn} (${seat.roleBadge}) | specialty=${if (isPersian) seat.specialtyFa else seat.specialtyEn}"
        }
        val priorContext = priorPhases
            .filter { it.contributions.isNotEmpty() }
            .joinToString("\n\n") { prev ->
                val bullets = prev.contributions.joinToString("\n") { c ->
                    "  * ${c.agentId}: ${c.headline} — ${c.argumentBody.take(180)}"
                }
                "Phase ${prev.phase.phaseNumber} (${prev.phase.titleEn}): ${prev.phaseSummary}\n$bullets"
            }
            .ifBlank { "None yet (this is the opening phase)." }

        val phaseInstruction = when (phase) {
            RoundtablePhaseType.PROPOSAL ->
                "PHASE 1 (PROPOSAL): Each seated agent presents a distinct, concrete initial proposal from their specialty lens. Set agreementDelta to NEUTRAL or ALIGN."
            RoundtablePhaseType.CROSS_CRITIQUE ->
                "PHASE 2 (CROSS-CRITIQUE): Each seated agent MUST critically evaluate a specific peer's Phase 1 proposal by setting targetAgentId to another seated agentId and agreementDelta to CHALLENGE or ALIGN."
            RoundtablePhaseType.RESOLUTION ->
                "PHASE 3 (RESOLUTION): Each seated agent resolves the critiques raised in Phase 2, proposing concrete trade-off reconciliations. Reference a peer via targetAgentId where reconciling, with agreementDelta SYNTHESIZE or ALIGN."
            RoundtablePhaseType.FINAL_CONSENSUS ->
                "PHASE 4 (FINAL CONSENSUS): Each seated agent delivers their sign-off or final caveat, AND you MUST populate finalVerdict, dissentNotes (1-3 items), and actionableNextSteps (3-5 concrete tasks)."
        }

        val prompt = buildString {
            appendLine("You are orchestrating a 4-phase multi-agent AI roundtable deliberation.")
            appendLine(langDirective)
            appendLine("Topic: ${topic.trim()}")
            appendLine()
            appendLine("Seated AI Agents (produce exactly one contribution per agentId):")
            appendLine(agentsRoster)
            appendLine()
            appendLine("Prior Completed Phases:")
            appendLine(priorContext)
            appendLine()
            appendLine(phaseInstruction)
            appendLine("Return strict JSON matching the schema.")
        }

        return try {
            val exec = Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
                schema = roundtablePhaseSchema,
                prompt = prompt,
                maxOutputTokens = 8192
            ).getOrElse { err ->
                return Result.failure(
                    IllegalStateException(formatUserError(err, isPersian, phase.titleEn))
                )
            }

            val json = JSONObject(exec.text)
            val stamp = DevenDateFormats.nowTime()
            val seatById = seatedAgents.associateBy { it.id }

            val contribArr = json.optJSONArray("contributions")
            val parsedContributions = buildList {
                if (contribArr != null) {
                    for (i in 0 until contribArr.length()) {
                        val obj = contribArr.optJSONObject(i) ?: continue
                        val rawAgentId = obj.optString("agentId").trim()
                        val seat = seatById[rawAgentId] ?: seatedAgents.getOrNull(i) ?: continue
                        val rawTargetId = obj.optString("targetAgentId").trim().takeIf {
                            it.isNotBlank() && it != "null" && it != seat.id && seatById.containsKey(it)
                        }
                        val targetSeat = rawTargetId?.let { seatById[it] }
                        val delta = enumValues<RoundtableAgreementDelta>().firstOrNull {
                            it.name.equals(obj.optString("agreementDelta"), ignoreCase = true)
                        } ?: when (phase) {
                            RoundtablePhaseType.CROSS_CRITIQUE -> RoundtableAgreementDelta.CHALLENGE
                            RoundtablePhaseType.RESOLUTION, RoundtablePhaseType.FINAL_CONSENSUS -> RoundtableAgreementDelta.SYNTHESIZE
                            RoundtablePhaseType.PROPOSAL -> RoundtableAgreementDelta.NEUTRAL
                        }
                        val headline = obj.optString("headline").trim().ifBlank {
                            if (isPersian) "${seat.nameFa} — ${phase.titleFa}" else "${seat.nameEn} — ${phase.titleEn}"
                        }
                        val body = obj.optString("argumentBody").trim()
                        if (body.isNotBlank()) {
                            add(
                                RoundtableContribution(
                                    id = "rt_${phase.code.lowercase(Locale.US)}_${seat.id}_${System.currentTimeMillis()}_$i",
                                    agentId = seat.id,
                                    agentName = if (isPersian) seat.nameFa else seat.nameEn,
                                    roleBadge = seat.roleBadge,
                                    phase = phase,
                                    headline = headline,
                                    argumentBody = body,
                                    targetAgentId = targetSeat?.id,
                                    targetAgentName = targetSeat?.let { if (isPersian) it.nameFa else it.nameEn },
                                    agreementDelta = delta,
                                    confidencePercent = obj.optInt("confidencePercent", 84).coerceIn(10, 100),
                                    timestamp = stamp
                                )
                            )
                        }
                    }
                }
            }

            if (parsedContributions.isEmpty()) {
                return Result.failure(
                    IllegalStateException(
                        if (isPersian) "پاسخ ساختاری برای این مرحله دریافت نشد."
                        else "No structured agent contributions were returned for this phase."
                    )
                )
            }

            val dissentNotes = buildList {
                val arr = json.optJSONArray("dissentNotes")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank() && item != "null") add(item)
                    }
                }
            }
            val nextSteps = buildList {
                val arr = json.optJSONArray("actionableNextSteps")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank() && item != "null") add(item)
                    }
                }
            }

            val phaseSummary = json.optString("phaseSummary").trim().ifBlank {
                parsedContributions.firstOrNull()?.headline.orEmpty()
            }
            val consensusScore = json.optInt("consensusScore", phase.phaseNumber * 22).coerceIn(0, 100)
            val finalVerdict = json.optString("finalVerdict").trim().takeIf { it != "null" }.orEmpty()

            Result.success(
                RoundtablePhaseInferencePayload(
                    phaseSummary = phaseSummary,
                    consensusScorePercent = consensusScore,
                    contributions = parsedContributions,
                    finalVerdict = finalVerdict,
                    dissentNotes = dissentNotes,
                    actionableNextSteps = nextSteps,
                    durationMs = exec.latencyMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Roundtable phase ${phase.name} inference failed", e)
            Result.failure(
                IllegalStateException(formatUserError(e, isPersian, phase.titleEn))
            )
        }
    }

    private fun formatUserError(err: Throwable, isPersian: Boolean, operationLabel: String): String {
        if (err is TimeoutCancellationException) {
            return if (isPersian) {
                "زمان انتظار Gemini 4 و مدل پشتیبان به پایان رسید (۶۰ ثانیه). اتصال اینترنت را بررسی و دوباره تلاش کنید."
            } else {
                "$operationLabel timed out across Gemini 4 primary & fallback (60s). Check connectivity and retry."
            }
        }
        return err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isPersian) {
            "خطا در ارتباط زنده با Gemini 4 (Firebase AI Logic). لطفاً دوباره تلاش کنید."
        } else {
            "Failed to reach Gemini 4 live service (Firebase AI Logic). Please retry."
        }
    }

    companion object {
        /**
         * Decodes and downscales a picked Photo Picker image cleanly below 1280px max dimension
         * so inline multimodal Bitmap uploads stay well under Firebase AI Logic limits.
         */
        fun decodeAndDownscaleBitmap(
            context: Context,
            uri: Uri,
            maxDimPx: Int = 1280
        ): Bitmap? {
            return runCatching {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sampleSize = 1
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxSide > 0 && maxSide / sampleSize > maxDimPx) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }.getOrNull()
        }
    }
}
