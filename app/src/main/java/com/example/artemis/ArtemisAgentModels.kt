package com.example.artemis

import android.graphics.Bitmap
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillCategory
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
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
    val autoSaveAsSkill: Boolean = true,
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

    private val paymentKeywords = listOf(
        "pay", "purchase", "buy", "checkout", "confirm order", "place order", "transfer",
        "withdraw", "wallet", "payment", "subscribe", "پرداخت", "خرید", "انتقال وجه", "سفارش", "تایید پرداخت"
    )

    private val destructiveKeywords = listOf(
        "delete", "uninstall", "remove", "erase", "factory reset", "format", "wipe", "clear all",
        "حذف", "پاک کردن", "لغو نصب", "بازنشانی", "پاکسازی کامل"
    )

    private val externalSendKeywords = listOf(
        "send email", "send message", "send sms", "post", "publish", "tweet", "call ", "dial",
        "ارسال پیامک", "ارسال ایمیل", "انتشار", "تماس"
    )

    private val securitySettingsKeywords = listOf(
        "security", "password", "passcode", "pin", "otp", "verification code", "permissions",
        "biometric", "fingerprint", "device admin", "accessibility", "factory",
        "رمز", "گذرواژه", "کد تایید", "امنیت", "دسترسی", "اثر انگشت"
    )

    private val aiAppPackages = setOf(
        "com.openai.chatgpt",
        "com.anthropic.claude",
        "com.google.android.apps.bard",
        "com.google.android.apps.notebooklm",
        "ai.perplexity.app.android",
        "com.deepseek.chat",
        "com.microsoft.copilot",
        "ai.x.grok",
        "ai.qwenlm.chat.android",
        "md.obsidian"
    )

    private val messagingPackages = setOf(
        "com.whatsapp",
        "org.telegram.messenger",
        "com.google.android.apps.messaging",
        "com.google.android.gm",
        "com.instagram.android",
        "com.twitter.android",
        "com.linkedin.android"
    )

    data class RiskAssessment(
        val riskLevel: ArtemisRiskLevel,
        val reasonFa: String,
        val reasonEn: String
    )

    fun evaluate(
        plan: ArtemisActionPlan,
        observation: ArtemisScreenObservation
    ): RiskAssessment {
        // Non-mutating terminal/read/navigation actions are always safe
        if (plan.actionType in setOf(
                ArtemisActionType.FINISH,
                ArtemisActionType.FAIL,
                ArtemisActionType.WAIT,
                ArtemisActionType.READ_EXTRACT,
                ArtemisActionType.SCROLL,
                ArtemisActionType.PRESS_BACK,
                ArtemisActionType.PRESS_HOME,
                ArtemisActionType.OPEN_RECENTS,
                ArtemisActionType.OPEN_NOTIFICATIONS
            )
        ) {
            return RiskAssessment(
                riskLevel = ArtemisRiskLevel.SAFE,
                reasonFa = "اقدام پیمایشی/خواندنی ایمن",
                reasonEn = "Safe navigation/read action"
            )
        }

        val targetElement = plan.targetElementId?.let { id ->
            observation.elements.firstOrNull { it.elementId == id }
        }
        val pkgLower = observation.packageName.lowercase(Locale.ROOT)
        val combinedTargetText = buildString {
            append(targetElement?.text.orEmpty()).append(' ')
            append(targetElement?.contentDescription.orEmpty()).append(' ')
            append(targetElement?.viewId.orEmpty()).append(' ')
            append(plan.inputText).append(' ')
            append(plan.targetPackageOrApp).append(' ')
            append(plan.thought)
        }.lowercase(Locale.ROOT)

        // 1. Password / OTP field protection
        if (targetElement?.isPassword == true ||
            (plan.actionType == ArtemisActionType.TYPE_TEXT && observation.elements.any { it.isPassword })
        ) {
            return RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص فیلد رمز عبور یا کد امنیتی — نیازمند تأیید صریح شما پیش از ادامه.",
                reasonEn = "Detected password or security credential field — explicit confirmation required."
            )
        }

        // 2. Payment / Financial action protection
        if (paymentKeywords.any { combinedTargetText.contains(it) }) {
            return RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص اقدام مالی یا پرداخت/خرید — پیش از اجرا منتظر تأیید شما می‌ماند.",
                reasonEn = "Detected financial, checkout, or payment action — requires explicit approval."
            )
        }

        // 3. Destructive / Delete / Uninstall protection
        if (destructiveKeywords.any { combinedTargetText.contains(it) }) {
            return RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص عملیات حذف یا لغو نصب داده/اپ — نیازمند تأیید صریح شما.",
                reasonEn = "Detected destructive delete, erase, or uninstall action — requires approval."
            )
        }

        // 4. External messaging / publishing send buttons (exempt known AI chat apps where sending a prompt is normal)
        val isKnownAiApp = aiAppPackages.any { pkgLower.contains(it) }
        val isMessagingApp = messagingPackages.any { pkgLower.contains(it) }
        if (!isKnownAiApp && (
                externalSendKeywords.any { combinedTargetText.contains(it) } ||
                (isMessagingApp && (combinedTargetText.contains("send") || combinedTargetText.contains("ارسال")))
            )
        ) {
            return RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص ارسال پیام یا ایمیل بیرونی — پیش از ارسال منتظر تأیید شما است.",
                reasonEn = "Detected outgoing external message/email/post — requires explicit approval."
            )
        }

        // 5. Security / System settings mutations
        val isSettingsPkg = pkgLower.contains("settings") || pkgLower.contains("packageinstaller")
        if (isSettingsPkg && securitySettingsKeywords.any { combinedTargetText.contains(it) }) {
            return RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص تغییر تنظیمات امنیتی یا دسترسی‌های سیستم — نیازمند تأیید شما.",
                reasonEn = "Detected security or system permission setting change — requires approval."
            )
        }

        // 6. Honor Gemini's own SENSITIVE classification if flagged
        if (plan.riskLevel == ArtemisRiskLevel.SENSITIVE) {
            val modelReason = plan.riskReason.trim()
            return RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = modelReason.ifBlank { "Gemini این اقدام را حساس تشخیص داد و منتظر تأیید شماست." },
                reasonEn = modelReason.ifBlank { "Flagged as sensitive by Gemini — awaiting your confirmation." }
            )
        }

        return RiskAssessment(
            riskLevel = ArtemisRiskLevel.SAFE,
            reasonFa = "اقدام ایمن تشخیص داده شد.",
            reasonEn = "Classified as safe for autonomous execution."
        )
    }
}

/**
 * Compiles a completed Artemis mission trace into a reusable, parameterized RecordedSkill (SKILL.md)
 * so successful phone automations can be replayed with 1 tap or scheduled anytime.
 */
object ArtemisTraceToSkillCompiler {

    fun compileFromSession(session: ArtemisSessionState): RecordedSkill {
        val cleanGoal = session.goal.trim().ifBlank { "Artemis Phone Mission" }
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
            val targetLabel = step.actionTargetLabel.ifBlank { step.activePackage.ifBlank { "ANDROID_OS" } }
            val payload = if (step.actionType == ArtemisActionType.TYPE_TEXT && step.inputText.isNotBlank() && !typedParamAdded) {
                typedParamAdded = true
                params += SkillParameterSpec(
                    key = "input_text",
                    labelFa = "متن ورودی برای تایپ",
                    labelEn = "Input Text Payload",
                    defaultValue = step.inputText.take(180),
                    required = true
                )
                "{{input_text}}"
            } else {
                buildString {
                    append(step.actionType.name)
                    if (step.inputText.isNotBlank()) append(": ${step.inputText.take(120)}")
                    else if (step.thought.isNotBlank()) append(" — ${step.thought.take(120)}")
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

        return SkillRecorderEngine.withCompiledMarkdown(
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
