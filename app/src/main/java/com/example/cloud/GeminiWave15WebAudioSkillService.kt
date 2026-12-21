package com.example.cloud

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.models.AudioMeetingAnalysisResult
import com.example.models.GitHubLiveInboxItem
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.PendingConsoleAudio
import com.example.models.WebCitationSource
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillCategory
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.net.URI
import com.example.models.DevenDateFormats
import java.util.Locale

private const val W15_TAG = "GeminiWave15Service"
const val MAX_INLINE_AUDIO_BYTES = 12 * 1024 * 1024 // 12 MB client guard (below 20 MB SDK limit)

/**
 * Gateway for live Gemini 4 audio meeting summarization & structured action-item extraction.
 */
interface GeminiAudioAnalysisGateway {
    suspend fun analyzeAudioMeeting(
        audio: PendingConsoleAudio,
        userPrompt: String,
        projectContext: String,
        isPersian: Boolean
    ): Result<AudioMeetingAnalysisResult>
}

/**
 * Gateway for live Gemini 4 Pull Request Diff Code Review.
 */
interface GeminiPrDiffReviewerGateway {
    suspend fun reviewPullRequestDiff(
        repoSlug: String,
        item: GitHubLiveInboxItem,
        diffFiles: List<GitHubPullRequestDiffFile>,
        isPersian: Boolean
    ): Result<GeminiTextExecutionResult>
}

/**
 * Gateway for compiling Persian or English natural-language instructions into an executable RecordedSkill.
 */
interface GeminiTextToSkillGateway {
    suspend fun generateSkillFromDescription(
        description: String,
        activeProjectName: String,
        isPersian: Boolean
    ): Result<Pair<RecordedSkill, GeminiTextExecutionResult>>
}

/**
 * Wave 15 Firebase AI Logic service powering:
 * 1) Google Search Grounded Chat Streaming (`Tool.googleSearch()`)
 * 2) Multimodal Audio Meeting Analysis & Action-Item Extraction (`inlineData` + `Schema.obj`)
 * 3) Live GitHub PR Diff Code Review
 * 4) Persian / English Natural-Language Text-to-Skill Compiler (`Schema.obj`)
 */
class GeminiWave15WebAudioSkillService :
    GeminiAudioAnalysisGateway,
    GeminiPrDiffReviewerGateway,
    GeminiTextToSkillGateway {

    private val audioMeetingSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summaryMarkdown" to Schema.string(
                    description = "Well-structured Markdown summary of the audio recording (headings + bullet points) in the user's language."
                ),
                "keyDecisions" to Schema.array(
                    items = Schema.string(),
                    description = "0 to 6 concise key decisions or conclusions identified in the audio."
                ),
                "actionItems" to Schema.array(
                    items = Schema.string(),
                    description = "1 to 8 concrete, concise, actionable tasks extracted from the recording."
                )
            )
        )
    }

    private val textToSkillSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "titleFa" to Schema.string(description = "Concise Persian skill title"),
                "titleEn" to Schema.string(description = "Concise English skill title"),
                "descriptionFa" to Schema.string(description = "Clear Persian description of what this skill automates"),
                "descriptionEn" to Schema.string(description = "Clear English description of what this skill automates"),
                "category" to Schema.enumeration(
                    values = listOf("APP_CONNECT", "PHONE_CONTROL", "AI_WORKFLOW", "HYBRID_OMNI"),
                    description = "Primary skill category"
                ),
                "voiceTriggerPhrase" to Schema.string(description = "Short natural voice phrase to trigger this skill"),
                "parameters" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "key" to Schema.string(description = "Lowercase snake_case parameter key"),
                            "labelFa" to Schema.string(description = "Persian parameter label"),
                            "labelEn" to Schema.string(description = "English parameter label"),
                            "defaultValue" to Schema.string(description = "Helpful default value")
                        )
                    ),
                    description = "0 to 4 reusable input parameters"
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
                                    "COUNCIL_OR_FORGE_SYNC",
                                    "OBSIDIAN_SAVE_NOTE",
                                    "WAIT_OR_APPROVAL_GATE"
                                ),
                                description = "Step action type"
                            ),
                            "titleFa" to Schema.string(description = "Persian step title"),
                            "titleEn" to Schema.string(description = "English step title"),
                            "targetAppOrControl" to Schema.string(description = "Target app, URL, MCP tool, or control"),
                            "payloadTemplate" to Schema.string(description = "Payload or instruction using {{param_key}} placeholders"),
                            "requiresApproval" to Schema.boolean(description = "True only if human confirmation is needed")
                        )
                    ),
                    description = "2 to 6 ordered executable steps"
                )
            )
        )
    }

    private fun buildWebGroundedModel(
        modelName: String,
        thinkingLevel: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        tools = listOf(Tool.googleSearch()),
        generationConfig = generationConfig {
            maxOutputTokens = 4096
            temperature = 0.5f
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        }
    )

    /**
     * Streams a live Gemini 4 answer grounded with real Google Search results, returning both
     * real-time Markdown chunks and deduplicated clickable web citations + search queries.
     */
    fun streamConsoleWebGroundedChat(
        userMessage: String,
        recentHistoryContext: String,
        activeProjectName: String,
        isPersian: Boolean
    ): Flow<ConsoleChatStreamEvent> = flow {
        val startedMs = System.currentTimeMillis()
        val languageDirective = if (isPersian) {
            "پاسخ را به زبان فارسی روان، دقیق و با فرمت Markdown حرفه‌ای (تیترها، بولت‌ها و در صورت نیاز بلوک کد) بنویس."
        } else {
            "Respond in clear, accurate English using rich Markdown formatting (headings, bullets, and fenced code blocks where helpful)."
        }

        val fullPrompt = """
            You are DEVEN AI Command OS connected to live Google Search.
            Use real-time web search to answer the user's question accurately with up-to-date facts, dates, releases, and references.
            $languageDirective
            Active workspace project: $activeProjectName
            Recent conversation context:
            ${recentHistoryContext.take(1800)}

            User query:
            $userMessage
        """.trimIndent()

        suspend fun runGroundedModel(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            timeoutMs: Long
        ): Triple<String, List<WebCitationSource>, List<String>> {
            val model = buildWebGroundedModel(modelName, thinkingLevel)
            val buffer = StringBuilder()
            val citationsMap = LinkedHashMap<String, WebCitationSource>()
            val queriesSet = LinkedHashSet<String>()

            withTimeout(timeoutMs) {
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        buffer.append(piece)
                        emit(ConsoleChatStreamEvent.Chunk(buffer.toString()))
                    }
                    val grounding = chunk.candidates.firstOrNull()?.groundingMetadata
                    grounding?.webSearchQueries?.forEach { q ->
                        val cleaned = q.trim()
                        if (cleaned.isNotBlank()) queriesSet.add(cleaned)
                    }
                    grounding?.groundingChunks?.forEach { gc ->
                        val web = gc.web
                        val uri = web?.uri?.trim().orEmpty()
                        if (uri.startsWith("http://") || uri.startsWith("https://")) {
                            val title = web?.title?.trim().orEmpty().ifBlank { extractDomain(uri) }
                            citationsMap.putIfAbsent(
                                uri,
                                WebCitationSource(
                                    title = title.take(72),
                                    uri = uri,
                                    domain = extractDomain(uri)
                                )
                            )
                        }
                    }
                }
            }
            return Triple(buffer.toString().trim(), citationsMap.values.toList(), queriesSet.toList())
        }

        try {
            val (text, citations, queries) = runGroundedModel(
                modelName = GEMINI_4_PRIMARY_MODEL,
                thinkingLevel = ThinkingLevel.LOW,
                timeoutMs = GEMINI_4_PRIMARY_TIMEOUT_MS
            )
            if (text.isNotBlank()) {
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = text,
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L),
                        usedFallback = false,
                        webCitations = citations,
                        webSearchQueries = queries
                    )
                )
                return@flow
            }
            Log.w(W15_TAG, "Web grounded primary returned empty text; failing over to $GEMINI_4_FALLBACK_MODEL")
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            currentCoroutineContext().ensureActive()
            Log.w(W15_TAG, "Web grounded primary timed out; failing over to $GEMINI_4_FALLBACK_MODEL", ce)
        } catch (e: Exception) {
            if (!Gemini4FailoverExecutor.isTransientAiFailure(e)) {
                Log.e(W15_TAG, "Non-transient error in web grounded chat", e)
                emit(
                    ConsoleChatStreamEvent.Failed(
                        if (isPersian) "خطا در جستجوی وب زنده Gemini 4: ${e.localizedMessage ?: "خطای سرویس"}"
                        else "Gemini 4 live web search failed: ${e.localizedMessage ?: "Service error"}"
                    )
                )
                return@flow
            }
            currentCoroutineContext().ensureActive()
            Log.w(W15_TAG, "Transient error in web grounded primary; failing over to $GEMINI_4_FALLBACK_MODEL", e)
        }

        try {
            val (fallbackText, citations, queries) = runGroundedModel(
                modelName = GEMINI_4_FALLBACK_MODEL,
                thinkingLevel = ThinkingLevel.MINIMAL,
                timeoutMs = GEMINI_4_FALLBACK_TIMEOUT_MS
            )
            if (fallbackText.isBlank()) {
                emit(
                    ConsoleChatStreamEvent.Failed(
                        if (isPersian) "پاسخ جستجوی وب از سرور خالی برگشت. لطفاً دوباره تلاش کنید."
                        else "Web-grounded search returned an empty response. Please retry."
                    )
                )
            } else {
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = fallbackText,
                        modelUsed = GEMINI_4_FALLBACK_MODEL,
                        latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L),
                        usedFallback = true,
                        webCitations = citations,
                        webSearchQueries = queries
                    )
                )
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                emit(
                    ConsoleChatStreamEvent.Failed(
                        if (isPersian) "زمان جستجوی زنده وب به پایان رسید. اتصال شبکه را بررسی کنید."
                        else "Live web search timed out. Check your connection and try again."
                    )
                )
            } else {
                throw ce
            }
        } catch (e: Exception) {
            Log.e(W15_TAG, "Fallback web grounded chat failed", e)
            emit(
                ConsoleChatStreamEvent.Failed(
                    if (isPersian) "خطا در جستجوی وب زنده: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Live web search failed: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun analyzeAudioMeeting(
        audio: PendingConsoleAudio,
        userPrompt: String,
        projectContext: String,
        isPersian: Boolean
    ): Result<AudioMeetingAnalysisResult> {
        if (audio.audioBytes.isEmpty()) {
            return Result.failure(
                IllegalArgumentException(
                    if (isPersian) "فایل صوتی خالی است." else "Audio file is empty."
                )
            )
        }
        if (audio.audioBytes.size > MAX_INLINE_AUDIO_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    if (isPersian) "حجم فایل صوتی نباید بیشتر از ۱۲ مگابایت باشد."
                    else "Audio file must be 12 MB or smaller."
                )
            )
        }

        val languageInstruction = if (isPersian) {
            "تمام خروجی JSON شامل summaryMarkdown، keyDecisions و actionItems را به زبان فارسی دقیق و حرفه‌ای بنویس."
        } else {
            "Write all JSON fields (summaryMarkdown, keyDecisions, actionItems) in concise, professional English."
        }

        val prompt = """
            Analyze the attached audio recording / voice memo (${audio.displayName}).
            $languageInstruction
            Active project context: $projectContext
            User instruction: ${userPrompt.ifBlank { if (isPersian) "خلاصه جلسه، تصمیم‌ها و لیست کارهای قابل اجرا را استخراج کن." else "Summarize the recording, key decisions, and actionable tasks." }}
            Return strictly valid JSON matching the requested schema.
        """.trimIndent()

        val multimodalContent = content {
            inlineData(audio.audioBytes, audio.mimeType.ifBlank { "audio/mp4" })
            text(prompt)
        }

        val execResult = Gemini4FailoverExecutor.generateStructuredContentWithFailover(
            schema = audioMeetingSchema,
            content = multimodalContent,
            maxOutputTokens = 4096
        )

        return execResult.mapCatching { res ->
            val json = JSONObject(res.text)
            val summary = json.optString("summaryMarkdown").trim()
                .ifBlank { res.text.trim() }
            val decisions = buildList {
                val arr = json.optJSONArray("keyDecisions")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }
            val actionItems = buildList {
                val arr = json.optJSONArray("actionItems")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }
            AudioMeetingAnalysisResult(
                summaryMarkdown = summary,
                keyDecisions = decisions,
                actionItems = actionItems,
                modelUsed = res.modelUsed,
                latencyMs = res.latencyMs,
                usedFallback = res.usedFallback
            )
        }
    }

    override suspend fun reviewPullRequestDiff(
        repoSlug: String,
        item: GitHubLiveInboxItem,
        diffFiles: List<GitHubPullRequestDiffFile>,
        isPersian: Boolean
    ): Result<GeminiTextExecutionResult> {
        val diffDigest = buildString {
            if (diffFiles.isEmpty()) {
                appendLine("Body / Description:")
                appendLine(item.body.take(4000).ifBlank { "(empty description)" })
            } else {
                diffFiles.take(10).forEach { file ->
                    appendLine("### File: ${file.filename} (${file.status}, +${file.additions}/-${file.deletions})")
                    appendLine("```diff")
                    appendLine(file.patch.take(2400).ifBlank { "(binary or patch omitted by GitHub)" })
                    appendLine("```")
                }
            }
        }

        val languageInstruction = if (isPersian) {
            "پاسخ نقد کد را به فارسی مهندسی با فرمت Markdown تمیز بنویس (خلاصه، باگ‌ها و ریسک‌های امنیتی، پیشنهادهای بهبود با بلوک کد، و جمع‌بندی تایید/اصلاح)."
        } else {
            "Write a clean Markdown engineering code review (Summary, Bugs & Security Risks, Suggested Improvements with fenced code blocks, and Verdict)."
        }

        val prompt = """
            You are a Senior Staff Engineer reviewing GitHub ${if (item.isPullRequest) "Pull Request" else "Issue"} #${item.number} in repository `$repoSlug`.
            Title: ${item.title}
            Author: @${item.authorLogin}
            $languageInstruction

            $diffDigest
        """.trimIndent()

        return Gemini4FailoverExecutor.generateTextWithFailover(
            prompt = prompt,
            maxOutputTokens = 4096
        )
    }

    override suspend fun generateSkillFromDescription(
        description: String,
        activeProjectName: String,
        isPersian: Boolean
    ): Result<Pair<RecordedSkill, GeminiTextExecutionResult>> {
        val cleanDesc = description.trim()
        if (cleanDesc.length < 4) {
            return Result.failure(
                IllegalArgumentException(
                    if (isPersian) "توضیح مهارت خیلی کوتاه است. لطفاً بگویید مهارت چه کاری انجام دهد."
                    else "Please describe what the automation skill should do."
                )
            )
        }

        val prompt = """
            Compile the following user request into a complete, reusable, executable DEVEN Automation Skill in JSON matching the exact schema.
            Active workspace project: $activeProjectName
            User preferred UI language: ${if (isPersian) "Persian (provide rich natural Persian in *Fa fields and clean English in *En fields)" else "English (provide clean English in *En fields and Persian in *Fa fields)"}
            User request:
            $cleanDesc

            Requirements:
            - Include 2 to 5 realistic ordered steps using valid actionType values.
            - Use {{param_key}} syntax in payloadTemplate when parameters are defined.
            - Set requiresApproval = true ONLY for destructive or external publishing steps.
        """.trimIndent()

        val execResult = Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
            schema = textToSkillSchema,
            prompt = prompt,
            maxOutputTokens = 4096
        )

        return execResult.mapCatching { res ->
            val json = JSONObject(res.text)
            val titleFa = json.optString("titleFa").trim().ifBlank { "مهارت هوشمند DEVEN" }
            val titleEn = json.optString("titleEn").trim().ifBlank { "DEVEN AI Skill" }
            val descFa = json.optString("descriptionFa").trim().ifBlank { cleanDesc }
            val descEn = json.optString("descriptionEn").trim().ifBlank { cleanDesc }
            val categoryRaw = json.optString("category", "AI_WORKFLOW")
            val category = SkillCategory.entries.firstOrNull { it.name == categoryRaw } ?: SkillCategory.AI_WORKFLOW
            val voiceTrigger = json.optString("voiceTriggerPhrase").trim()
                .ifBlank { if (isPersian) titleFa else titleEn }

            val params = buildList {
                val arr = json.optJSONArray("parameters")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val key = obj.optString("key").trim()
                            .lowercase()
                            .replace(Regex("[^a-z0-9_]+"), "_")
                            .trim('_')
                            .ifBlank { "param_${i + 1}" }
                        add(
                            SkillParameterSpec(
                                key = key,
                                labelFa = obj.optString("labelFa").trim().ifBlank { key },
                                labelEn = obj.optString("labelEn").trim().ifBlank { key },
                                defaultValue = obj.optString("defaultValue").trim(),
                                required = true
                            )
                        )
                    }
                }
            }

            val steps = buildList {
                val arr = json.optJSONArray("steps")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val actionRaw = obj.optString("actionType", "GEMINI_AI_REASON")
                        val actionType = SkillStepActionType.entries.firstOrNull { it.name == actionRaw }
                            ?: SkillStepActionType.GEMINI_AI_REASON
                        add(
                            RecordedSkillStep(
                                id = "ai_step_${System.currentTimeMillis()}_$i",
                                orderIndex = i + 1,
                                actionType = actionType,
                                titleFa = obj.optString("titleFa").trim().ifBlank { actionType.titleFa },
                                titleEn = obj.optString("titleEn").trim().ifBlank { actionType.titleEn },
                                targetAppOrControl = obj.optString("targetAppOrControl").trim().ifBlank { "DEVEN_AI" },
                                payloadTemplate = obj.optString("payloadTemplate").trim().ifBlank { cleanDesc },
                                requiresApproval = obj.optBoolean("requiresApproval", false)
                            )
                        )
                    }
                }
            }.ifEmpty {
                listOf(
                    RecordedSkillStep(
                        id = "ai_step_${System.currentTimeMillis()}_0",
                        orderIndex = 1,
                        actionType = SkillStepActionType.GEMINI_AI_REASON,
                        titleFa = "تحلیل و اجرای دستور با Gemini 4",
                        titleEn = "Analyze & Execute with Gemini 4",
                        targetAppOrControl = "GEMINI_4",
                        payloadTemplate = cleanDesc
                    ),
                    RecordedSkillStep(
                        id = "ai_step_${System.currentTimeMillis()}_1",
                        orderIndex = 2,
                        actionType = SkillStepActionType.OBSIDIAN_SAVE_NOTE,
                        titleFa = "ذخیره خروجی در خزانه Obsidian",
                        titleEn = "Save Output to Obsidian Vault",
                        targetAppOrControl = "OBSIDIAN_VAULT",
                        payloadTemplate = titleFa
                    )
                )
            }

            val slug = titleEn.lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { "deven-ai-skill" } + "-" + (System.currentTimeMillis() % 1000)

            val now = DevenDateFormats.nowTime()
            val draftSkill = RecordedSkill(
                id = "skill_ai_${System.currentTimeMillis()}",
                slug = slug,
                titleFa = titleFa,
                titleEn = titleEn,
                descriptionFa = descFa,
                descriptionEn = descEn,
                category = category,
                voiceTriggerPhrase = voiceTrigger,
                sourceOrigin = "GEMINI_AI",
                parameters = params,
                steps = steps,
                compiledSkillMarkdown = "",
                runsCount = 0,
                updatedAt = now
            )
            SkillRecorderEngine.withCompiledMarkdown(draftSkill) to res
        }
    }

    companion object {
        fun extractDomain(uri: String): String = runCatching {
            URI(uri).host?.removePrefix("www.").orEmpty().ifBlank { uri.take(36) }
        }.getOrDefault(uri.take(36))

        /**
         * Reads a zero-permission SAF audio URI (M4A/MP3/WAV/OGG/AAC) into PendingConsoleAudio
         * enforcing the 12 MB client cap.
         */
        suspend fun readAudioFromUri(
            context: Context,
            uri: Uri,
            isPersian: Boolean
        ): Result<PendingConsoleAudio> = withContext(Dispatchers.IO) {
            try {
                var displayName = "audio_memo.m4a"
                var reportedSize = -1L
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        if (sizeIdx >= 0) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
                if (reportedSize > MAX_INLINE_AUDIO_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            if (isPersian) "حجم فایل صوتی بیش از ۱۲ مگابایت است. فایل کوتاه‌تری انتخاب کنید."
                            else "Audio file exceeds the 12 MB limit. Choose a shorter clip."
                        )
                    )
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(
                        IllegalStateException(
                            if (isPersian) "امکان خواندن فایل صوتی انتخاب‌شده وجود ندارد."
                            else "Unable to read the selected audio file."
                        )
                    )
                if (bytes.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            if (isPersian) "فایل صوتی انتخاب‌شده خالی است." else "Selected audio file is empty."
                        )
                    )
                }
                if (bytes.size > MAX_INLINE_AUDIO_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            if (isPersian) "حجم فایل صوتی بیش از ۱۲ مگابایت است."
                            else "Audio file exceeds the 12 MB limit."
                        )
                    )
                }
                val mime = context.contentResolver.getType(uri)?.takeIf { it.startsWith("audio/") }
                    ?: inferAudioMimeType(displayName)
                Result.success(
                    PendingConsoleAudio(
                        uri = uri,
                        displayName = displayName,
                        mimeType = mime,
                        sizeBytes = bytes.size.toLong(),
                        durationSec = 0,
                        audioBytes = bytes
                    )
                )
            } catch (e: Exception) {
                Log.w(W15_TAG, "Failed reading SAF audio URI: ${e.message}")
                Result.failure(
                    IllegalStateException(
                        if (isPersian) "خطا در باز کردن فایل صوتی: ${e.localizedMessage ?: "خطای سیستم"}"
                        else "Failed to open audio file: ${e.localizedMessage ?: "System error"}"
                    )
                )
            }
        }

        fun inferAudioMimeType(fileName: String): String {
            val lower = fileName.lowercase()
            return when {
                lower.endsWith(".mp3") -> "audio/mpeg"
                lower.endsWith(".wav") -> "audio/wav"
                lower.endsWith(".ogg") || lower.endsWith(".opus") -> "audio/ogg"
                lower.endsWith(".flac") -> "audio/flac"
                lower.endsWith(".aac") -> "audio/aac"
                else -> "audio/mp4"
            }
        }
    }
}
