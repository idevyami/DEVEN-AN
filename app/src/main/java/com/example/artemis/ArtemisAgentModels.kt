package com.example.artemis

import android.graphics.Bitmap
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillCategory
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
import java.security.MessageDigest
import java.util.Locale

enum class ArtemisActionType(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    LAUNCH_APP("LAUNCH", "باز کردن اپلیکیشن", "Launch App"),
    CLICK_NODE("CLICK", "کلیک روی المان", "Click Element"),
    TAP_COORDINATES("TAP XY", "لمس مختصات", "Tap Coordinates"),
    LONG_PRESS("HOLD", "لمس طولانی", "Long Press"),
    TYPE_TEXT("TYPE", "تایپ متن", "Type Text"),
    SCROLL("SCROLL", "اسکرول صفحه", "Scroll"),
    SWIPE("SWIPE", "سوایپ لمسی", "Swipe Gesture"),
    PRESS_BACK("BACK", "دکمه بازگشت", "Press Back"),
    PRESS_HOME("HOME", "صفحه اصلی گوشی", "Press Home"),
    OPEN_RECENTS("RECENTS", "اپ‌های اخیر", "Open Recents"),
    OPEN_NOTIFICATIONS("NOTIF", "نوار اعلان‌ها", "Open Notifications"),
    WAIT("WAIT", "صبر کوتاه", "Wait"),
    READ_EXTRACT("EXTRACT", "استخراج متن صفحه", "Extract Screen Text"),
    FINISH("FINISH", "پایان موفق", "Mission Complete"),
    FAIL("FAIL", "توقف با خطا", "Mission Failed")
}

enum class ArtemisRiskLevel(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    SAFE("SAFE", "ایمن (اجرای خودکار)", "Safe (Auto)"),
    SENSITIVE("SENSITIVE", "حساس (نیازمند تأیید)", "Sensitive (Approval Required)")
}

enum class ArtemisSessionPhase(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    IDLE("IDLE", "آماده فرمان", "Ready"),
    PERCEIVING("PERCEIVING", "در حال درک صفحه", "Perceiving Screen"),
    REASONING("REASONING", "استدلال Gemini 4", "Reasoning with Gemini 4"),
    AWAITING_APPROVAL("APPROVAL", "در انتظار تأیید شما", "Awaiting Your Approval"),
    ACTING("ACTING", "در حال اجرای عمل", "Executing Action"),
    PAUSED("PAUSED", "متوقف موقت", "Paused"),
    COMPLETED("DONE", "مأموریت تکمیل شد", "Completed"),
    STOPPED("STOPPED", "توقف توسط کاربر", "Stopped by User"),
    ERROR("ERROR", "خطای اجرا", "Execution Error");

    val isActive: Boolean
        get() = this == PERCEIVING ||
            this == REASONING ||
            this == AWAITING_APPROVAL ||
            this == ACTING ||
            this == PAUSED
}

enum class ArtemisOriginSource(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    ARTEMIS_SCREEN("ARTEMIS", "صفحه آرتمیس", "Artemis Screen"),
    CONSOLE_SLASH("/ARTEMIS", "کنسول گفتگو", "Console /artemis"),
    AI_COUNCIL("COUNCIL", "شورای ۹ اپ", "9-App AI Council"),
    STEROIDS("STEROIDS", "استروئید AI", "Steroids AI"),
    SKILL_PLAYBACK("SKILL", "پخش مهارت", "Skill Playback"),
    PROMPT_MCP("PROMPT/MCP", "پرامپت و MCP", "Prompt & MCP")
}

enum class ArtemisApprovalDecision {
    APPROVE_ONCE,
    REJECT_AND_REPLAN,
    ABORT_MISSION
}

data class ArtemisUiElement(
    val elementId: Int,
    val text: String = "",
    val contentDescription: String = "",
    val viewId: String = "",
    val className: String = "",
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val isClickable: Boolean = false,
    val isEditable: Boolean = false,
    val isScrollable: Boolean = false,
    val isPassword: Boolean = false,
    val isChecked: Boolean = false
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2

    val displayLabel: String
        get() = text.ifBlank { contentDescription }.ifBlank {
            viewId.substringAfterLast('/').ifBlank { className.substringAfterLast('.') }
        }.take(72)

    fun toCompactPromptLine(): String {
        val flags = buildList {
            if (isClickable) add("click")
            if (isEditable) add("edit")
            if (isScrollable) add("scroll")
            if (isPassword) add("password")
            if (isChecked) add("checked")
        }.joinToString(",")
        val idPart = viewId.substringAfterLast('/').takeIf { it.isNotBlank() }?.let { " id=$it" }.orEmpty()
        val label = text.ifBlank { contentDescription }.replace('\n', ' ').take(80)
        return "[$elementId] ${className.substringAfterLast('.')} \"$label\"$idPart ($flags) @($left,$top,$right,$bottom)"
    }
}

data class ArtemisScreenObservation(
    val packageName: String = "",
    val screenWidthPx: Int = 1080,
    val screenHeightPx: Int = 2400,
    val elements: List<ArtemisUiElement> = emptyList(),
    val visibleTextSummary: String = "",
    val screenshotBitmap: Bitmap? = null,
    val hasVisualScreenshot: Boolean = screenshotBitmap != null,
    val capturedAtMs: Long = System.currentTimeMillis()
) {
    fun structuralSignature(): String {
        val topElements = elements.take(18).joinToString("|") {
            "${it.elementId}:${it.displayLabel.take(24)}:${it.left},${it.top}"
        }
        return "$packageName#${elements.size}#$topElements"
    }

    /**
     * Full content + layout SHA-256 signature used for post-approval coordinate verification.
     * Catches text mutations even when element count, IDs, and bounds appear unchanged.
     */
    fun contentSignature(): String {
        val raw = buildString(128 + elements.size * 48 + visibleTextSummary.length) {
            append(packageName.trim().lowercase(Locale.ROOT)).append('#')
            append(screenWidthPx).append('x').append(screenHeightPx).append('#')
            append(elements.size).append('#')
            elements.forEach { el ->
                append(el.elementId).append(':')
                append(el.className).append(':')
                append(el.viewId).append(':')
                append(el.text).append(':')
                append(el.contentDescription).append(':')
                append(el.isPassword).append(':')
                append(el.isEditable).append(':')
                append(el.left).append(',').append(el.top).append(',').append(el.right).append(',').append(el.bottom)
                append('|')
            }
            append("#TXT#")
            append(visibleTextSummary.trim().replace(WHITESPACE_REGEX, " "))
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = HEX_CHARS[v ushr 4]
            hex[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(hex)
    }

    private companion object {
        val WHITESPACE_REGEX = Regex("\\s+")
        val HEX_CHARS = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f')
    }

    /**
     * Lightweight 8x8 sampled pixel luminance fingerprint for visual drift detection
     * when screenshots are available on both pre- and post-approval observations.
     */
    fun visualFingerprint(): String? {
        val bmp = screenshotBitmap ?: return null
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
        return runCatching {
            val grid = StringBuilder(64)
            for (gy in 0 until 8) {
                val py = ((gy + 0.5) * bmp.height / 8.0).toInt().coerceIn(0, bmp.height - 1)
                for (gx in 0 until 8) {
                    val px = ((gx + 0.5) * bmp.width / 8.0).toInt().coerceIn(0, bmp.width - 1)
                    val color = bmp.getPixel(px, py)
                    val r = (color shr 16) and 0xFF
                    val g = (color shr 8) and 0xFF
                    val b = color and 0xFF
                    val luma = (r * 3 + g * 6 + b) / 10
                    grid.append((luma / 16).toString(16))
                }
            }
            grid.toString()
        }.getOrNull()
    }

    fun toCompactTreeText(maxElements: Int = 65): String = buildString {
        appendLine("Active Package: ${packageName.ifBlank { "unknown" }}")
        appendLine("Screen: ${screenWidthPx}x${screenHeightPx} | Elements: ${elements.size} | ScreenshotAttached: $hasVisualScreenshot")
        elements.take(maxElements).forEach { el ->
            appendLine(el.toCompactPromptLine())
        }
        if (visibleTextSummary.isNotBlank()) {
            appendLine("Visible Text Excerpt: ${visibleTextSummary.take(600)}")
        }
    }.trim()
}

data class ArtemisActionPlan(
    val thought: String,
    val actionType: ArtemisActionType,
    val targetElementId: Int? = null,
    val targetPackageOrApp: String = "",
    val inputText: String = "",
    val xNormalized: Float? = null,
    val yNormalized: Float? = null,
    val scrollDirection: String = "DOWN",
    val extractedResult: String = "",
    val riskLevel: ArtemisRiskLevel = ArtemisRiskLevel.SAFE,
    val riskReason: String = "",
    val confidencePercent: Int = 90
)

data class ArtemisStepRecord(
    val stepNumber: Int,
    val timestamp: String,
    val activePackage: String,
    val observedElementsCount: Int,
    val hadScreenshot: Boolean,
    val thought: String,
    val actionType: ArtemisActionType,
    val actionTargetLabel: String,
    val inputText: String = "",
    val riskLevel: ArtemisRiskLevel = ArtemisRiskLevel.SAFE,
    val riskReason: String = "",
    val approvalOutcome: String = "",
    val executionSuccess: Boolean = true,
    val executionDetail: String = "",
    val latencyMs: Long = 0L
)

data class ArtemisPendingApproval(
    val sessionId: String,
    val stepNumber: Int,
    val actionPlan: ArtemisActionPlan,
    val targetSummary: String,
    val riskReasonFa: String,
    val riskReasonEn: String,
    val activePackage: String
)

data class ArtemisMissionPreset(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val goalFa: String,
    val goalEn: String,
    val badge: String
)

data class ArtemisSessionState(
    val sessionId: String = "",
    val goal: String = "",
    val origin: ArtemisOriginSource = ArtemisOriginSource.ARTEMIS_SCREEN,
    val phase: ArtemisSessionPhase = ArtemisSessionPhase.IDLE,
    val currentStep: Int = 0,
    val maxSteps: Int = DEFAULT_MAX_STEPS,
    val accessibilityConnected: Boolean = false,
    val hybridVisionAvailable: Boolean = true,
    val autoSaveAsSkill: Boolean = false,
    val lastObservedPackage: String = "",
    val lastObservedElementCount: Int = 0,
    val lastHadScreenshot: Boolean = false,
    val pendingApproval: ArtemisPendingApproval? = null,
    val steps: List<ArtemisStepRecord> = emptyList(),
    val finalOutput: String = "",
    val errorMessage: String? = null,
    val savedSkillId: String? = null,
    val savedSkillTitle: String? = null,
    val unifiedDispatchCount: Int = 0,
    val startedAt: String = "",
    val completedAt: String = ""
) {
    companion object {
        const val DEFAULT_MAX_STEPS = 15
    }
}

/**
 * Dual-layer deterministic safety guardrail: combines Gemini's own risk assessment with
 * strict local rules so sensitive OS actions (payments, deletions, external sends,
 * password/OTP entry, security/system changes) ALWAYS pause for explicit human approval.
 */
object ArtemisRiskClassifier {

    data class RiskAssessment(
        val riskLevel: ArtemisRiskLevel,
        val reasonFa: String,
        val reasonEn: String
    )

    fun evaluate(
        plan: ArtemisActionPlan,
        observation: ArtemisScreenObservation
    ): RiskAssessment = ArtemisSafetyEngine.evaluate(plan, observation)
}

/**
 * Compiles a completed Artemis mission trace into a reusable, parameterized RecordedSkill (SKILL.md)
 * so successful phone automations can be replayed with 1 tap or scheduled anytime.
 */
object ArtemisTraceToSkillCompiler {

    fun compileFromSession(session: ArtemisSessionState): RecordedSkill {
        val cleanGoal = ArtemisSecretRedactor.redact(session.goal.trim()).ifBlank { "Artemis Phone Mission" }
        val shortTitle = cleanGoal.take(42)
        val skillId = "skill_artemis_${System.currentTimeMillis()}"
        val params = mutableListOf(
            SkillParameterSpec(
                key = "mission_goal",
                labelFa = "هدف مأموریت آرتمیس",
                labelEn = "Artemis Mission Goal",
                defaultValue = cleanGoal,
                required = true
            )
        )

        var typedParamAdded = false
        val executableSteps = mutableListOf<RecordedSkillStep>()

        val meaningfulTrace = session.steps.filter {
            it.executionSuccess &&
                it.actionType != ArtemisActionType.WAIT &&
                it.actionType != ArtemisActionType.FINISH &&
                it.actionType != ArtemisActionType.FAIL
        }

        meaningfulTrace.take(8).forEachIndexed { idx, step ->
            val targetLabel = ArtemisSecretRedactor.redact(
                step.actionTargetLabel.ifBlank { step.activePackage.ifBlank { "ANDROID_OS" } }
            )
            val isSensitiveInput = step.riskLevel == ArtemisRiskLevel.SENSITIVE ||
                ArtemisSecretRedactor.containsSensitiveSecret(step.inputText) ||
                ArtemisSecretRedactor.isLikelyOtpOnly(step.inputText)
            val sanitizedInput = if (isSensitiveInput) "" else ArtemisSecretRedactor.redact(step.inputText)
            val sanitizedThought = ArtemisSecretRedactor.redact(step.thought)

            val payload = if (step.actionType == ArtemisActionType.TYPE_TEXT && step.inputText.isNotBlank() && !typedParamAdded) {
                typedParamAdded = true
                params += SkillParameterSpec(
                    key = "input_text",
                    labelFa = if (isSensitiveInput) "مقدار ورودی (برای امنیت ذخیره نشد)" else "متن ورودی برای تایپ",
                    labelEn = if (isSensitiveInput) "Input Value (redacted for privacy)" else "Input Text Payload",
                    defaultValue = sanitizedInput.take(180),
                    required = true
                )
                "{{input_text}}"
            } else {
                buildString {
                    append(step.actionType.name)
                    if (sanitizedInput.isNotBlank()) append(": ${sanitizedInput.take(120)}")
                    else if (sanitizedThought.isNotBlank()) append(" — ${sanitizedThought.take(120)}")
                }
            }

            val mappedType = when (step.actionType) {
                ArtemisActionType.LAUNCH_APP -> SkillStepActionType.LAUNCH_APP_OR_DEEPLINK
                else -> SkillStepActionType.ARTEMIS_PHONE_AGENT
            }

            executableSteps += RecordedSkillStep(
                id = "${skillId}_st_${idx + 1}",
                orderIndex = idx + 1,
                actionType = mappedType,
                titleFa = "${step.actionType.titleFa}: ${targetLabel.take(36)}",
                titleEn = "${step.actionType.titleEn}: ${targetLabel.take(36)}",
                targetAppOrControl = if (step.actionType == ArtemisActionType.LAUNCH_APP) {
                    targetLabel
                } else {
                    step.activePackage.ifBlank { "ARTEMIS_OS_AGENT" }
                },
                payloadTemplate = payload,
                requiresApproval = step.riskLevel == ArtemisRiskLevel.SENSITIVE
            )
        }

        // Always ensure at least one high-level Artemis goal step exists
        if (executableSteps.isEmpty()) {
            executableSteps += RecordedSkillStep(
                id = "${skillId}_st_1",
                orderIndex = 1,
                actionType = SkillStepActionType.ARTEMIS_PHONE_AGENT,
                titleFa = "اجرای خودکار مأموریت آرتمیس",
                titleEn = "Run Autonomous Artemis Mission",
                targetAppOrControl = session.lastObservedPackage.ifBlank { "ARTEMIS_OS_AGENT" },
                payloadTemplate = "{{mission_goal}}",
                requiresApproval = false
            )
        }

        val category = if (session.origin == ArtemisOriginSource.AI_COUNCIL || session.origin == ArtemisOriginSource.STEROIDS) {
            SkillCategory.AI_WORKFLOW
        } else {
            SkillCategory.PHONE_CONTROL
        }

        val compiled = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = skillId,
                slug = SkillRecorderEngine.slugify("artemis-$shortTitle"),
                titleFa = "آرتمیس: $shortTitle",
                titleEn = "Artemis: $shortTitle",
                descriptionFa = "مهارت ساخته‌شده خودکار از اجرای موفق ایجنت آرتمیس در ${session.steps.size} گام.",
                descriptionEn = "Auto-promoted reusable skill compiled from a ${session.steps.size}-step Artemis phone mission.",
                category = category,
                voiceTriggerPhrase = shortTitle.take(26),
                sourceOrigin = "ARTEMIS_AUTO_TRACE",
                parameters = params,
                steps = executableSteps,
                compiledSkillMarkdown = "",
                runsCount = 1,
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )
        return ArtemisPrivacyInspector.sanitizeSkillIfNeeded(compiled).first
    }

    fun defaultMissionPresets(): List<ArtemisMissionPreset> = listOf(
        ArtemisMissionPreset(
            id = "preset_ai_compare",
            titleFa = "پرسش از ChatGPT و استخراج پاسخ",
            titleEn = "Query ChatGPT & Extract Answer",
            goalFa = "اپلیکیشن ChatGPT را باز کن، یک گفتگوی جدید بساز، درباره بهترین معماری Jetpack Compose بپرس و پاسخ نهایی را استخراج کن.",
            goalEn = "Open ChatGPT, start a new chat, ask for best Jetpack Compose architecture practices, and extract the final response.",
            badge = "AI APP"
        ),
        ArtemisMissionPreset(
            id = "preset_claude_review",
            titleFa = "باز کردن Claude و ارسال پرامپت",
            titleEn = "Open Claude & Dispatch Prompt",
            goalFa = "اپلیکیشن Claude را باز کن و خلاصه وضعیت پروژه فعال DEVEN را برای تحلیل ارسال کن و پاسخ را بخوان.",
            goalEn = "Open Claude, submit the active DEVEN project brief for review, and read the response.",
            badge = "CLAUDE"
        ),
        ArtemisMissionPreset(
            id = "preset_phone_settings",
            titleFa = "بررسی تنظیمات باتری و وای‌فای",
            titleEn = "Inspect Battery & Wi-Fi Settings",
            goalFa = "تنظیمات گوشی را باز کن، وارد بخش باتری شو و درصد مصرف و وضعیت بهینه‌سازی را بخوان و گزارش بده.",
            goalEn = "Open Android Settings, navigate to Battery, read the current battery status and report back.",
            badge = "OS CTRL"
        ),
        ArtemisMissionPreset(
            id = "preset_perplexity_research",
            titleFa = "جستجوی زنده در Perplexity",
            titleEn = "Live Search in Perplexity",
            goalFa = "اپلیکیشن Perplexity را باز کن، آخرین اخبار Android Jetpack Compose را جستجو کن و نکات کلیدی را استخراج کن.",
            goalEn = "Open Perplexity, search for the latest Android Jetpack Compose updates, and extract key findings.",
            badge = "RESEARCH"
        )
    )
}
