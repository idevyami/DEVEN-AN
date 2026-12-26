package com.example.artemis

import android.util.Log
import com.example.cloud.Gemini4FailoverExecutor
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONObject

private const val TAG = "ArtemisGeminiPlanner"

fun interface ArtemisActionPlanner {
    suspend fun planNextAction(
        goal: String,
        observation: ArtemisScreenObservation,
        stepHistory: List<ArtemisStepRecord>,
        extraHint: String,
        isPersian: Boolean
    ): Result<ArtemisActionPlan>
}

/**
 * Live multimodal ReAct planner powered by Gemini 4 (`gemini-4-hydrogen` with ThinkingLevel.LOW)
 * and automatic split-timeout failover to `gemini-3.5-flash-lite` (ThinkingLevel.MINIMAL).
 * Combines the indexed Accessibility UI tree AND live downscaled screenshot Bitmap
 * to output a strict JSON action command via Schema.obj using `generateContentStream()`.
 */
class ArtemisGeminiPlanner : ArtemisActionPlanner {

    private val actionPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "thought" to Schema.string(
                    description = "Concise 1-2 sentence reasoning explaining what is visible on screen and why this next step advances the goal"
                ),
                "actionType" to Schema.enumeration(
                    values = ArtemisActionType.entries.map { it.name },
                    description = "Exact OS-control action to perform next"
                ),
                "targetElementId" to Schema.integer(
                    description = "Numeric [elementId] from the indexed UI element list for CLICK_NODE, LONG_PRESS, TYPE_TEXT, or SCROLL",
                    nullable = true
                ),
                "targetPackageOrApp" to Schema.string(
                    description = "Package name (e.g. com.openai.chatgpt, com.android.settings) or app name for LAUNCH_APP",
                    nullable = true
                ),
                "inputText" to Schema.string(
                    description = "Exact text to type when actionType is TYPE_TEXT",
                    nullable = true
                ),
                "xNormalized" to Schema.double(
                    description = "Normalized horizontal coordinate 0.0..1.0 for TAP_COORDINATES or LONG_PRESS when no elementId matches",
                    nullable = true
                ),
                "yNormalized" to Schema.double(
                    description = "Normalized vertical coordinate 0.0..1.0 for TAP_COORDINATES or LONG_PRESS when no elementId matches",
                    nullable = true
                ),
                "scrollDirection" to Schema.enumeration(
                    values = listOf("DOWN", "UP", "LEFT", "RIGHT"),
                    description = "Direction for SCROLL or SWIPE actions",
                    nullable = true
                ),
                "extractedResult" to Schema.string(
                    description = "Final extracted answer, summary, or screen content when actionType is READ_EXTRACT or FINISH",
                    nullable = true
                ),
                "riskLevel" to Schema.enumeration(
                    values = listOf("SAFE", "SENSITIVE"),
                    description = "SENSITIVE for payments/purchases, deleting/uninstalling data, sending external messages/emails, security/system setting mutations, or password/OTP screens; SAFE otherwise"
                ),
                "riskReason" to Schema.string(
                    description = "Short explanation when riskLevel is SENSITIVE",
                    nullable = true
                ),
                "confidencePercent" to Schema.integer(
                    description = "Confidence score from 0 to 100"
                )
            ),
            optionalProperties = listOf(
                "targetElementId",
                "targetPackageOrApp",
                "inputText",
                "xNormalized",
                "yNormalized",
                "scrollDirection",
                "extractedResult",
                "riskReason"
            )
        )
    }

    override suspend fun planNextAction(
        goal: String,
        observation: ArtemisScreenObservation,
        stepHistory: List<ArtemisStepRecord>,
        extraHint: String,
        isPersian: Boolean
    ): Result<ArtemisActionPlan> {
        val langRule = if (isPersian) {
            "Write `thought`, `riskReason`, and `extractedResult` in clear natural Persian (فارسی)."
        } else {
            "Write `thought`, `riskReason`, and `extractedResult` in concise English."
        }

        val historyBlock = if (stepHistory.isEmpty()) {
            "No steps executed yet."
        } else {
            stepHistory.takeLast(8).joinToString("\n") { st ->
                val status = if (st.executionSuccess) "OK" else "FAILED"
                "Step ${st.stepNumber}: ${st.actionType.name} target='${st.actionTargetLabel}' [$status] -> ${st.executionDetail.take(120)}"
            }
        }

        val promptText = buildString {
            appendLine("You are ARTEMIS, an autonomous Android OS-control agent inside DEVEN.")
            appendLine("You perceive the phone screen via BOTH the indexed Accessibility UI tree AND the attached screenshot (when present) and emit ONE grounded JSON action per step.")
            appendLine(langRule)
            appendLine()
            appendLine("RULES:")
            appendLine("1. Prefer CLICK_NODE / TYPE_TEXT using an exact [elementId] from the UI tree when available; use TAP_COORDINATES (xNormalized, yNormalized in 0..1) only for unlabeled visual elements visible in the screenshot.")
            appendLine("2. To open a known app, use LAUNCH_APP with targetPackageOrApp (e.g. com.openai.chatgpt, com.anthropic.claude, com.google.android.apps.bard, ai.perplexity.app.android, com.deepseek.chat, com.microsoft.copilot, ai.x.grok, ai.qwenlm.chat.android, com.moonshot.kimichat, com.google.android.apps.notebooklm, md.obsidian, settings, browser, clock).")
            appendLine("3. Mark riskLevel = SENSITIVE for ANY payment/purchase, delete/uninstall, sending external message/email/post, changing security/permission settings, or entering passwords/OTP codes.")
            appendLine("4. When the user's goal is achieved and any needed text has been read, emit FINISH with a clear summary in extractedResult.")
            appendLine("5. If the goal is genuinely impossible (e.g. app not installed and no web alternative), emit FAIL with an honest explanation in thought.")
            appendLine()
            appendLine("=== USER GOAL ===")
            appendLine(goal.trim())
            if (extraHint.isNotBlank()) {
                appendLine()
                appendLine("=== OPERATOR / SAFETY FEEDBACK ===")
                appendLine(extraHint.trim())
            }
            appendLine()
            appendLine("=== RECENT EXECUTION HISTORY ===")
            appendLine(historyBlock)
            appendLine()
            appendLine("=== LIVE SCREEN OBSERVATION ===")
            appendLine(observation.toCompactTreeText())
        }

        return try {
            val bmp = observation.screenshotBitmap
            val exec = if (bmp != null && !bmp.isRecycled) {
                Gemini4FailoverExecutor.generateStructuredContentWithFailover(
                    schema = actionPlanSchema,
                    content = content {
                        image(bmp)
                        text(promptText)
                    },
                    maxOutputTokens = 4096
                )
            } else {
                Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
                    schema = actionPlanSchema,
                    prompt = promptText,
                    maxOutputTokens = 4096
                )
            }.getOrElse { err ->
                return Result.failure(
                    IllegalStateException(
                        if (err is TimeoutCancellationException) {
                            if (isPersian) "زمان استدلال Gemini 4 و مدل پشتیبان تمام شد (۶۰ ثانیه). اتصال اینترنت را بررسی کنید."
                            else "Artemis Gemini 4 reasoning timed out across primary & fallback (60s). Check connectivity."
                        } else {
                            err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isPersian) {
                                "خطا در ارتباط زنده با Gemini 4 برای تصمیم‌گیری آرتمیس."
                            } else {
                                "Failed to reach Gemini 4 for Artemis planning."
                            }
                        }
                    )
                )
            }

            Result.success(parsePlanJson(exec.text, isPersian))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Artemis planner inference failed", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isPersian) {
                        "خطا در ارتباط زنده با Gemini 4 برای تصمیم‌گیری آرتمیس."
                    } else {
                        "Failed to reach Gemini 4 for Artemis planning."
                    }
                )
            )
        }
    }

    internal fun parsePlanJson(rawJson: String, isPersian: Boolean): ArtemisActionPlan {
        val json = JSONObject(rawJson)
        val rawAction = json.optString("actionType", ArtemisActionType.WAIT.name).trim()
        val actionType = ArtemisActionType.entries.firstOrNull {
            it.name.equals(rawAction, ignoreCase = true)
        } ?: ArtemisActionType.WAIT

        val elementId = if (json.has("targetElementId") && !json.isNull("targetElementId")) {
            json.optInt("targetElementId", -1).takeIf { it >= 0 }
        } else null

        val xNorm = if (json.has("xNormalized") && !json.isNull("xNormalized")) {
            json.optDouble("xNormalized", Double.NaN).takeIf { !it.isNaN() }?.toFloat()?.coerceIn(0f, 1f)
        } else null

        val yNorm = if (json.has("yNormalized") && !json.isNull("yNormalized")) {
            json.optDouble("yNormalized", Double.NaN).takeIf { !it.isNaN() }?.toFloat()?.coerceIn(0f, 1f)
        } else null

        val riskRaw = json.optString("riskLevel", ArtemisRiskLevel.SAFE.name).trim()
        val riskLevel = ArtemisRiskLevel.entries.firstOrNull {
            it.name.equals(riskRaw, ignoreCase = true)
        } ?: ArtemisRiskLevel.SAFE

        val thought = json.optString("thought").trim().ifBlank {
            if (isPersian) "اجرای گام بعدی مأموریت آرتمیس." else "Executing next Artemis mission step."
        }

        return ArtemisActionPlan(
            thought = thought,
            actionType = actionType,
            targetElementId = elementId,
            targetPackageOrApp = json.optString("targetPackageOrApp").trim().takeIf { it != "null" }.orEmpty(),
            inputText = json.optString("inputText").takeIf { it != "null" }.orEmpty(),
            xNormalized = xNorm,
            yNormalized = yNorm,
            scrollDirection = json.optString("scrollDirection", "DOWN").trim().ifBlank { "DOWN" },
            extractedResult = json.optString("extractedResult").trim().takeIf { it != "null" }.orEmpty(),
            riskLevel = riskLevel,
            riskReason = json.optString("riskReason").trim().takeIf { it != "null" }.orEmpty(),
            confidencePercent = json.optInt("confidencePercent", 88).coerceIn(0, 100)
        )
    }
}
