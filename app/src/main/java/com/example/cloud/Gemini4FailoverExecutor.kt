package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

const val GEMINI_4_PRIMARY_MODEL = "gemini-4-hydrogen"
const val GEMINI_4_FALLBACK_MODEL = "gemini-3.5-flash-lite"
const val GEMINI_4_PRIMARY_TIMEOUT_MS = 25_000L
const val GEMINI_4_FALLBACK_TIMEOUT_MS = 35_000L

private const val FAILOVER_TAG = "Gemini4Failover"

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "timed out",
    "timeout"
)

data class GeminiTextExecutionResult(
    val text: String,
    val modelUsed: String,
    val usedFallback: Boolean,
    val latencyMs: Long
)

/**
 * Shared Gemini 4 execution engine with split-budget automatic failover:
 * - Primary: `gemini-4-hydrogen` with `ThinkingLevel.LOW` (25s timeout) via `generateContentStream()`
 * - Fallback: `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL` (35s timeout) via `generateContentStream()`
 * - Total worst-case wall time <= 60s. Non-transient errors (400/401/403/App Check) fail immediately.
 */
object Gemini4FailoverExecutor {

    fun isTransientAiFailure(e: Throwable): Boolean {
        if (e is TimeoutCancellationException || e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        val message = e.message.orEmpty().lowercase()
        if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
            return false
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
            TRANSIENT_PHRASES.any { it in message }
    }

    fun buildTextModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        maxOutputTokens: Int = 4096,
        temperature: Float = 0.55f
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            this.maxOutputTokens = maxOutputTokens
            this.temperature = temperature
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        }
    )

    fun buildStructuredModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        schema: Schema,
        maxOutputTokens: Int = 4096,
        temperature: Float = 0.45f
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            this.maxOutputTokens = maxOutputTokens
            this.temperature = temperature
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        }
    )

    suspend fun streamModelText(
        model: GenerativeModel,
        prompt: String,
        onChunk: suspend (String) -> Unit = {}
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val piece = chunk.text
            if (!piece.isNullOrEmpty()) {
                buffer.append(piece)
                onChunk(buffer.toString())
            }
        }
        return buffer.toString().trim()
    }

    suspend fun streamModelContent(
        model: GenerativeModel,
        content: Content,
        onChunk: suspend (String) -> Unit = {}
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(content).collect { chunk ->
            val piece = chunk.text
            if (!piece.isNullOrEmpty()) {
                buffer.append(piece)
                onChunk(buffer.toString())
            }
        }
        return buffer.toString().trim()
    }

    /**
     * Generic split-timeout failover runner usable by both production Firebase models and unit tests.
     */
    suspend fun executeWithFailover(
        primaryTimeoutMs: Long = GEMINI_4_PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = GEMINI_4_FALLBACK_TIMEOUT_MS,
        primaryCall: suspend () -> String,
        fallbackCall: suspend () -> String
    ): Result<GeminiTextExecutionResult> {
        val startedMs = System.currentTimeMillis()
        try {
            val primaryText = withTimeout(primaryTimeoutMs) { primaryCall() }.trim()
            if (primaryText.isNotBlank()) {
                return Result.success(
                    GeminiTextExecutionResult(
                        text = primaryText,
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        usedFallback = false,
                        latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                    )
                )
            }
            // Empty text from primary -> fail over cleanly
            Log.w(FAILOVER_TAG, "$GEMINI_4_PRIMARY_MODEL returned empty text; failing over to $GEMINI_4_FALLBACK_MODEL")
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            currentCoroutineContext().ensureActive()
            Log.w(FAILOVER_TAG, "$GEMINI_4_PRIMARY_MODEL timed out after ${primaryTimeoutMs}ms; failing over to $GEMINI_4_FALLBACK_MODEL", ce)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(FAILOVER_TAG, "Non-transient failure on $GEMINI_4_PRIMARY_MODEL", e)
                return Result.failure(e)
            }
            currentCoroutineContext().ensureActive()
            Log.w(FAILOVER_TAG, "Transient failure on $GEMINI_4_PRIMARY_MODEL; failing over to $GEMINI_4_FALLBACK_MODEL", e)
        }

        return try {
            val fallbackText = withTimeout(fallbackTimeoutMs) { fallbackCall() }.trim()
            if (fallbackText.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty response on both primary and fallback models."))
            } else {
                Result.success(
                    GeminiTextExecutionResult(
                        text = fallbackText,
                        modelUsed = GEMINI_4_FALLBACK_MODEL,
                        usedFallback = true,
                        latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                    )
                )
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                Result.failure(ce)
            } else {
                throw ce
            }
        } catch (fallbackErr: Exception) {
            Log.e(FAILOVER_TAG, "Fallback model $GEMINI_4_FALLBACK_MODEL failed", fallbackErr)
            Result.failure(fallbackErr)
        }
    }

    suspend fun generateStructuredJsonWithFailover(
        schema: Schema,
        prompt: String,
        maxOutputTokens: Int = 4096
    ): Result<GeminiTextExecutionResult> {
        val primary = buildStructuredModel(GEMINI_4_PRIMARY_MODEL, ThinkingLevel.LOW, schema, maxOutputTokens)
        val fallback = buildStructuredModel(GEMINI_4_FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema, maxOutputTokens)
        return executeWithFailover(
            primaryCall = { streamModelText(primary, prompt) },
            fallbackCall = { streamModelText(fallback, prompt) }
        )
    }

    suspend fun generateStructuredContentWithFailover(
        schema: Schema,
        content: Content,
        maxOutputTokens: Int = 4096
    ): Result<GeminiTextExecutionResult> {
        val primary = buildStructuredModel(GEMINI_4_PRIMARY_MODEL, ThinkingLevel.LOW, schema, maxOutputTokens)
        val fallback = buildStructuredModel(GEMINI_4_FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema, maxOutputTokens)
        return executeWithFailover(
            primaryCall = { streamModelContent(primary, content) },
            fallbackCall = { streamModelContent(fallback, content) }
        )
    }

    suspend fun generateTextWithFailover(
        prompt: String,
        maxOutputTokens: Int = 4096,
        onPrimaryChunk: suspend (String) -> Unit = {},
        onFallbackChunk: suspend (String) -> Unit = {}
    ): Result<GeminiTextExecutionResult> {
        val primary = buildTextModel(GEMINI_4_PRIMARY_MODEL, ThinkingLevel.LOW, maxOutputTokens)
        val fallback = buildTextModel(GEMINI_4_FALLBACK_MODEL, ThinkingLevel.MINIMAL, maxOutputTokens)
        return executeWithFailover(
            primaryCall = { streamModelText(primary, prompt, onPrimaryChunk) },
            fallbackCall = { streamModelText(fallback, prompt, onFallbackChunk) }
        )
    }

    suspend fun generateMultimodalTextWithFailover(
        content: Content,
        maxOutputTokens: Int = 4096,
        onPrimaryChunk: suspend (String) -> Unit = {},
        onFallbackChunk: suspend (String) -> Unit = {}
    ): Result<GeminiTextExecutionResult> {
        val primary = buildTextModel(GEMINI_4_PRIMARY_MODEL, ThinkingLevel.LOW, maxOutputTokens)
        val fallback = buildTextModel(GEMINI_4_FALLBACK_MODEL, ThinkingLevel.MINIMAL, maxOutputTokens)
        return executeWithFailover(
            primaryCall = { streamModelContent(primary, content, onPrimaryChunk) },
            fallbackCall = { streamModelContent(fallback, content, onFallbackChunk) }
        )
    }

    /**
     * Runs a single timed live streaming call against a specific supported Gemini model
     * (used for honest live head-to-head comparison between gemini-4-hydrogen and gemini-3.5-flash-lite).
     */
    suspend fun runTimedSingleModelText(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        prompt: String,
        timeoutMs: Long = GEMINI_4_PRIMARY_TIMEOUT_MS,
        maxOutputTokens: Int = 2048
    ): Result<GeminiTextExecutionResult> {
        val startedMs = System.currentTimeMillis()
        val model = buildTextModel(modelName, thinkingLevel, maxOutputTokens)
        return try {
            val text = withTimeout(timeoutMs) { streamModelText(model, prompt) }.trim()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("$modelName returned an empty response."))
            } else {
                Result.success(
                    GeminiTextExecutionResult(
                        text = text,
                        modelUsed = modelName,
                        usedFallback = modelName == GEMINI_4_FALLBACK_MODEL,
                        latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                    )
                )
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) Result.failure(ce) else throw ce
        } catch (e: Exception) {
            Log.e(FAILOVER_TAG, "Timed single-model call failed for $modelName", e)
            Result.failure(e)
        }
    }
}
