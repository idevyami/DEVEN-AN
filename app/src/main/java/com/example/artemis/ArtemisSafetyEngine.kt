package com.example.artemis

import com.example.skills.RecordedSkill
import com.example.skills.SkillRecorderEngine
import java.util.Locale

enum class ArtemisDataSensitivity(val badge: String) {
    PUBLIC_TEXT("PUBLIC"),
    PROJECT_INTERNAL("PROJECT_INTERNAL"),
    PERSONAL_DATA("PERSONAL_DATA"),
    SECRET_OR_CREDENTIAL("SECRET"),
    CONFIDENTIAL("CONFIDENTIAL")
}

data class ArtemisPrivacyInspectionReport(
    val isClean: Boolean,
    val findings: List<String>,
    val redactedFieldsCount: Int
)

/**
 * Redacts credentials, tokens, payment card digits, IBAN/Shaba, national IDs,
 * bank accounts, postal addresses, private project IDs, emails, phones, and OTPs
 * before persisting Artemis traces into reusable skills or audit logs.
 */
object ArtemisSecretRedactor {

    private val apiKeyOrTokenRegex = Regex(
        """\b(AIza[0-9A-Za-z\-_]{20,}|sk-[0-9A-Za-z\-_]{16,}|ghp_[0-9A-Za-z]{20,}|eyJ[0-9A-Za-z_\-]{10,}\.[0-9A-Za-z_\-]{10,}\.[0-9A-Za-z_\-]{10,}|Bearer\s+[0-9A-Za-z\-_.]{12,})\b""",
        RegexOption.IGNORE_CASE
    )
    private val secretAssignmentRegex = Regex(
        """(?i)\b(password|passcode|passwd|secret|api[_\s-]?key|access[_\s-]?token|otp|pin|cvv|cvc)\s*[:=](?!\s*\[REDACTED\])\s*([^\s,;]+)"""
    )
    private val iranianIbanRegex = Regex("""(?i)\bIR(?:[\s\-]?\d){24}\b""")
    private val genericIbanRegex = Regex("""\b[A-Z]{2}\d{2}(?:[\s\-]?[A-Z0-9]){11,30}\b""")
    private val bankAccountLabeledRegex = Regex(
        """(?i)(account(?:\s*(?:no|num|number))?|acct|شماره\s*حساب|حساب)\s*[:=#]?\s*(\d[\d\s\-]{7,19}\d)"""
    )
    private val nationalIdLabeledRegex = Regex(
        """(?i)(national\s*id|nid|ssn|کد\s*ملی|شماره\s*ملی)\s*[:=#]?\s*(\d{3}[\s\-]?\d{6}[\s\-]?\d|\d{10})"""
    )
    private val standaloneTenDigitRegex = Regex("""\b\d{10}\b""")
    private val addressLabeledRegex = Regex(
        """(?i)(address|street|apt|postal\s*code|آدرس|نشانی|کد\s*پستی)\s*[:=](?!\s*\[REDACTED_)\s*([^\n;]{6,120})"""
    )
    private val privateProjectIdRegex = Regex("""\bproj_[A-Za-z0-9_\-]{3,32}\b""")
    private val cardNumberRegex = Regex("""\b(?:\d[ -]?){13,19}\b""")
    private val otpCodeRegex = Regex("""\b\d{4,8}\b""")
    private val emailRegex = Regex("""\b[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}\b""")
    private val phoneRegex = Regex("""(?<!\w)(?:\+?\d{1,3}[\s\-]?)?(?:\(?\d{3}\)?[\s\-]?)\d{3}[\s\-]?\d{4}(?!\w)""")

    private val confidentialMarkers = listOf(
        "confidential", "top secret", "nda", "do not share", "internal only", "private key",
        "محرمانه", "فوق محرمانه", "خصوصی", "عدم انتشار", "کلید خصوصی"
    )

    private val projectInternalMarkers = listOf(
        "project spec", "roadmap", "architecture doc", "deven workspace", "internal doc",
        "مستند پروژه", "نقشه راه", "معماری داخلی", "اطلاعات پروژه"
    )

    fun isValidIranianNationalId(digitsOnly: String): Boolean {
        if (digitsOnly.length != 10 || !digitsOnly.all { it.isDigit() }) return false
        if (digitsOnly.toSet().size == 1) return false
        val check = digitsOnly[9].digitToInt()
        val sum = (0 until 9).sumOf { i -> digitsOnly[i].digitToInt() * (10 - i) }
        val rem = sum % 11
        return (rem < 2 && check == rem) || (rem >= 2 && check == 11 - rem)
    }

    fun classifyDataSensitivity(text: String): ArtemisDataSensitivity {
        if (text.isBlank()) return ArtemisDataSensitivity.PUBLIC_TEXT
        val lower = text.lowercase(Locale.ROOT)
        if (apiKeyOrTokenRegex.containsMatchIn(text) || secretAssignmentRegex.containsMatchIn(text) || isLikelyOtpOnly(text)) {
            return ArtemisDataSensitivity.SECRET_OR_CREDENTIAL
        }
        if (confidentialMarkers.any { lower.contains(it) }) {
            return ArtemisDataSensitivity.CONFIDENTIAL
        }
        if (containsPersonalOrFinancialData(text)) {
            return ArtemisDataSensitivity.PERSONAL_DATA
        }
        if (privateProjectIdRegex.containsMatchIn(text) || projectInternalMarkers.any { lower.contains(it) }) {
            return ArtemisDataSensitivity.PROJECT_INTERNAL
        }
        return ArtemisDataSensitivity.PUBLIC_TEXT
    }

    fun containsSensitiveSecret(text: String): Boolean {
        if (text.isBlank()) return false
        return apiKeyOrTokenRegex.containsMatchIn(text) ||
            secretAssignmentRegex.containsMatchIn(text) ||
            containsPersonalOrFinancialData(text)
    }

    fun containsPersonalOrFinancialData(text: String): Boolean {
        if (text.isBlank()) return false
        return looksLikePaymentCard(text) ||
            iranianIbanRegex.containsMatchIn(text) ||
            genericIbanRegex.containsMatchIn(text) ||
            bankAccountLabeledRegex.containsMatchIn(text) ||
            nationalIdLabeledRegex.containsMatchIn(text) ||
            standaloneTenDigitRegex.findAll(text).any { isValidIranianNationalId(it.value) } ||
            addressLabeledRegex.containsMatchIn(text) ||
            emailRegex.containsMatchIn(text) ||
            phoneRegex.containsMatchIn(text)
    }

    fun isLikelyOtpOnly(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed.length in 4..8 && otpCodeRegex.matches(trimmed)
    }

    private fun looksLikePaymentCard(text: String): Boolean {
        return cardNumberRegex.findAll(text).any { match ->
            val digits = match.value.filter { it.isDigit() }
            digits.length in 13..19
        }
    }

    fun redact(text: String): String {
        if (text.isBlank()) return text
        var out = text
        out = apiKeyOrTokenRegex.replace(out, "[REDACTED_SECRET]")
        out = secretAssignmentRegex.replace(out) { m -> "${m.groupValues[1]}=[REDACTED]" }
        out = iranianIbanRegex.replace(out, "[REDACTED_IBAN]")
        out = genericIbanRegex.replace(out, "[REDACTED_IBAN]")
        out = bankAccountLabeledRegex.replace(out) { m -> "${m.groupValues[1]}: [REDACTED_ACCOUNT]" }
        out = nationalIdLabeledRegex.replace(out) { m -> "${m.groupValues[1]}: [REDACTED_NATIONAL_ID]" }
        out = standaloneTenDigitRegex.replace(out) { m ->
            if (isValidIranianNationalId(m.value)) "[REDACTED_NATIONAL_ID]" else m.value
        }
        out = addressLabeledRegex.replace(out) { m -> "${m.groupValues[1]}: [REDACTED_ADDRESS]" }
        out = privateProjectIdRegex.replace(out, "[REDACTED_PROJECT_ID]")
        out = cardNumberRegex.replace(out) { m ->
            val digits = m.value.filter { it.isDigit() }
            if (digits.length in 13..19) "[REDACTED_CARD]" else m.value
        }
        out = emailRegex.replace(out, "[REDACTED_EMAIL]")
        out = phoneRegex.replace(out, "[REDACTED_PHONE]")
        return out
    }

    fun redactForLog(text: String, isSensitiveField: Boolean): String {
        if (isSensitiveField) return "[REDACTED_SENSITIVE_INPUT]"
        if (isLikelyOtpOnly(text)) return "[REDACTED_CODE]"
        return redact(text)
    }
}

/**
 * Independent pre-save privacy inspector for compiled reusable skills.
 */
object ArtemisPrivacyInspector {

    fun inspect(skill: RecordedSkill): ArtemisPrivacyInspectionReport {
        val findings = mutableListOf<String>()
        val fields = listOf(
            "titleFa" to skill.titleFa,
            "titleEn" to skill.titleEn,
            "descriptionFa" to skill.descriptionFa,
            "descriptionEn" to skill.descriptionEn,
            "voiceTriggerPhrase" to skill.voiceTriggerPhrase,
            "markdown" to skill.compiledSkillMarkdown
        ) + skill.parameters.map { "param:${it.key}" to it.defaultValue } +
            skill.steps.map { "step:${it.orderIndex}" to "${it.titleFa} ${it.titleEn} ${it.payloadTemplate}" }

        fields.forEach { (name, value) ->
            val sens = ArtemisSecretRedactor.classifyDataSensitivity(value)
            if (sens == ArtemisDataSensitivity.SECRET_OR_CREDENTIAL ||
                sens == ArtemisDataSensitivity.PERSONAL_DATA ||
                sens == ArtemisDataSensitivity.CONFIDENTIAL
            ) {
                findings += "$name:${sens.badge}"
            }
        }
        return ArtemisPrivacyInspectionReport(
            isClean = findings.isEmpty(),
            findings = findings,
            redactedFieldsCount = findings.size
        )
    }

    fun sanitizeSkillIfNeeded(skill: RecordedSkill): Pair<RecordedSkill, ArtemisPrivacyInspectionReport> {
        val initial = inspect(skill)
        if (initial.isClean) return Pair(skill, initial)

        val cleaned = skill.copy(
            titleFa = ArtemisSecretRedactor.redact(skill.titleFa),
            titleEn = ArtemisSecretRedactor.redact(skill.titleEn),
            descriptionFa = ArtemisSecretRedactor.redact(skill.descriptionFa),
            descriptionEn = ArtemisSecretRedactor.redact(skill.descriptionEn),
            voiceTriggerPhrase = ArtemisSecretRedactor.redact(skill.voiceTriggerPhrase),
            parameters = skill.parameters.map { p ->
                val sens = ArtemisSecretRedactor.classifyDataSensitivity(p.defaultValue)
                if (sens == ArtemisDataSensitivity.SECRET_OR_CREDENTIAL || sens == ArtemisDataSensitivity.PERSONAL_DATA) {
                    p.copy(defaultValue = "")
                } else {
                    p.copy(defaultValue = ArtemisSecretRedactor.redact(p.defaultValue))
                }
            },
            steps = skill.steps.map { s ->
                s.copy(
                    titleFa = ArtemisSecretRedactor.redact(s.titleFa),
                    titleEn = ArtemisSecretRedactor.redact(s.titleEn),
                    payloadTemplate = ArtemisSecretRedactor.redact(s.payloadTemplate)
                )
            },
            compiledSkillMarkdown = ""
        )
        val recompiled = SkillRecorderEngine.withCompiledMarkdown(cleaned)
        val report = inspect(recompiled).copy(redactedFieldsCount = initial.findings.size)
        return Pair(recompiled, report)
    }
}

/**
 * Result of re-observing and re-validating an approved target right before acting.
 */
data class ArtemisTargetVerificationResult(
    val isValid: Boolean,
    val reasonFa: String,
    val reasonEn: String,
    val refreshedElementId: Int? = null
)

/**
 * Verifies that the screen state, content, visual fingerprint, and approved target element
 * have not drifted between human approval and ACT execution.
 */
object ArtemisTargetVerifier {

    fun verifyAfterApproval(
        plan: ArtemisActionPlan,
        approvedObservation: ArtemisScreenObservation,
        freshObservation: ArtemisScreenObservation
    ): ArtemisTargetVerificationResult {
        if (plan.actionType in setOf(
                ArtemisActionType.LAUNCH_APP,
                ArtemisActionType.WAIT,
                ArtemisActionType.PRESS_BACK,
                ArtemisActionType.PRESS_HOME,
                ArtemisActionType.OPEN_RECENTS,
                ArtemisActionType.OPEN_NOTIFICATIONS,
                ArtemisActionType.FINISH,
                ArtemisActionType.FAIL
            )
        ) {
            return ArtemisTargetVerificationResult(
                isValid = true,
                reasonFa = "عملیات سیستمی مستقل از هدف تصویری تأیید شد.",
                reasonEn = "Global action does not require UI target re-binding."
            )
        }

        // 1. Foreground package must still match
        val expectedPkg = approvedObservation.packageName.trim()
        val actualPkg = freshObservation.packageName.trim()
        if (expectedPkg.isNotBlank() && !expectedPkg.equals(actualPkg, ignoreCase = true)) {
            return ArtemisTargetVerificationResult(
                isValid = false,
                reasonFa = "برنامه فعال پس از تأیید تغییر کرد ($expectedPkg → ${actualPkg.ifBlank { "unknown" }}). اقدام برای ایمنی متوقف شد.",
                reasonEn = "Active app changed after approval ($expectedPkg -> ${actualPkg.ifBlank { "unknown" }}). Action blocked for safety."
            )
        }

        // 2. Coordinate-only actions require FULL content signature + optional visual fingerprint + target-region check
        val approvedElement = plan.targetElementId?.let { id ->
            approvedObservation.elements.firstOrNull { it.elementId == id }
        }
        if (approvedElement == null) {
            val sameContent = approvedObservation.contentSignature() == freshObservation.contentSignature()
            if (!sameContent) {
                return ArtemisTargetVerificationResult(
                    isValid = false,
                    reasonFa = "محتوای صفحه پس از تأیید شما تغییر کرد. لمس مختصات قدیمی متوقف شد و بازبرنامه‌ریزی درخواست می‌شود.",
                    reasonEn = "Visible screen content changed after approval. Stale coordinate action blocked; requesting replan."
                )
            }

            val oldVisual = approvedObservation.visualFingerprint()
            val newVisual = freshObservation.visualFingerprint()
            if (oldVisual != null && newVisual != null && oldVisual != newVisual) {
                return ArtemisTargetVerificationResult(
                    isValid = false,
                    reasonFa = "تصویر صفحه پس از تأیید شما تغییر کرد. عملیات مختصاتی برای ایمنی متوقف شد.",
                    reasonEn = "Screen visual fingerprint drifted after approval. Coordinate action blocked for safety."
                )
            }

            // Extra check: if normalized coordinates fall inside an element whose label/flags changed, block
            val xNorm = plan.xNormalized
            val yNorm = plan.yNormalized
            if (xNorm != null && yNorm != null) {
                val px = (xNorm * approvedObservation.screenWidthPx).toInt()
                val py = (yNorm * approvedObservation.screenHeightPx).toInt()
                val oldHit = approvedObservation.elements.firstOrNull { px in it.left..it.right && py in it.top..it.bottom }
                val newHit = freshObservation.elements.firstOrNull { px in it.left..it.right && py in it.top..it.bottom }
                if (oldHit != null && (newHit == null || !elementsMatchSemantically(oldHit, newHit))) {
                    return ArtemisTargetVerificationResult(
                        isValid = false,
                        reasonFa = "ناحیه لمس انتخاب‌شده پس از تأیید تغییر کرده است. اقدام متوقف شد.",
                        reasonEn = "Target coordinate region mutated after approval. Action blocked."
                    )
                }
            }

            return ArtemisTargetVerificationResult(
                isValid = true,
                reasonFa = "محتوا و ساختار صفحه پس از تأیید ثابت ماند.",
                reasonEn = "Screen content and layout remained stable after approval."
            )
        }

        // 3. Re-bind target element semantically
        val freshById = freshObservation.elements.firstOrNull { it.elementId == approvedElement.elementId }
        if (freshById != null && elementsMatchSemantically(approvedElement, freshById)) {
            return ArtemisTargetVerificationResult(
                isValid = true,
                reasonFa = "هدف تأییدشده روی صفحه تازه دوباره اعتبارسنجی شد.",
                reasonEn = "Approved target re-verified on fresh screen observation.",
                refreshedElementId = freshById.elementId
            )
        }

        val relocated = freshObservation.elements.firstOrNull {
            elementsMatchSemantically(approvedElement, it)
        }
        if (relocated != null) {
            return ArtemisTargetVerificationResult(
                isValid = true,
                reasonFa = "هدف تأییدشده با تطبیق معنایی در موقعیت جدید پیدا شد.",
                reasonEn = "Approved target re-bound by semantic match after minor layout shift.",
                refreshedElementId = relocated.elementId
            )
        }

        return ArtemisTargetVerificationResult(
            isValid = false,
            reasonFa = "المان تأییدشده «${approvedElement.displayLabel}» دیگر در صفحه فعلی یافت نشد یا تغییر کرده است. اقدام متوقف شد.",
            reasonEn = "Approved target '${approvedElement.displayLabel}' is missing or changed on the live screen. Action blocked."
        )
    }

    internal fun elementsMatchSemantically(
        approved: ArtemisUiElement,
        candidate: ArtemisUiElement
    ): Boolean {
        if (approved.isPassword != candidate.isPassword) return false
        if (approved.isEditable != candidate.isEditable) return false
        val sameClass = approved.className.equals(candidate.className, ignoreCase = true)
        if (!sameClass) return false

        val approvedViewId = approved.viewId.trim()
        val candidateViewId = candidate.viewId.trim()
        val viewIdOk = if (approvedViewId.isNotBlank() && candidateViewId.isNotBlank()) {
            approvedViewId == candidateViewId
        } else {
            approvedViewId.isBlank() && candidateViewId.isBlank()
        }

        val approvedLabel = approved.displayLabel.trim().lowercase(Locale.ROOT)
        val candidateLabel = candidate.displayLabel.trim().lowercase(Locale.ROOT)
        val labelOk = approvedLabel == candidateLabel

        return viewIdOk && labelOk
    }
}

/**
 * Independent, deterministic safety guardrail engine that evaluates Artemis action plans
 * with granular outbound data-transfer policies rather than blanket AI-app exemptions.
 */
object ArtemisSafetyEngine {

    const val MIN_AUTONOMOUS_CONFIDENCE_PERCENT = 70
    const val MIN_COORDINATE_TAP_CONFIDENCE_PERCENT = 80
    const val DEFAULT_ALLOW_PROJECT_INTERNAL_TO_AI_APPS = true

    private val paymentKeywords = listOf(
        "pay", "purchase", "buy", "checkout", "confirm order", "place order", "transfer",
        "withdraw", "wallet", "payment", "subscribe", "billing", "invoice", "bank",
        "پرداخت", "خرید", "انتقال وجه", "سفارش", "تایید پرداخت", "کیف پول", "بانک", "صورتحساب"
    )

    private val destructiveKeywords = listOf(
        "delete", "uninstall", "remove", "erase", "factory reset", "format", "wipe", "clear all",
        "reset", "deactivate", "close account", "revoke",
        "حذف", "پاک کردن", "لغو نصب", "بازنشانی", "پاکسازی کامل", "مسدود", "بستن حساب"
    )

    private val externalSendKeywords = listOf(
        "send email", "send message", "send sms", "post", "publish", "tweet", "call ", "dial",
        "share externally", "ارسال پیامک", "ارسال ایمیل", "انتشار", "تماس"
    )

    private val securitySettingsKeywords = listOf(
        "security", "password", "passcode", "pin", "otp", "verification code", "permissions",
        "biometric", "fingerprint", "device admin", "accessibility", "factory", "allow", "grant",
        "رمز", "گذرواژه", "کد تایید", "امنیت", "دسترسی", "اثر انگشت", "مجوز", "اجازه"
    )

    private val ambiguousCommitLabels = setOf(
        "continue", "done", "submit", "confirm", "next", "proceed", "ok", "yes",
        "allow", "grant", "accept", "agree", "finish", "save", "apply", "authorize",
        "ادامه", "انجام شد", "ثبت", "تایید", "تأیید", "بعدی", "بله", "اجازه",
        "موافقم", "پذیرش", "ذخیره", "اعمال", "تکمیل"
    )

    private val browserPackages = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser",
        "com.sec.android.app.sbrowser",
        "webview"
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
        "com.moonshot.kimichat"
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

    private val financialHints = listOf(
        "card", "cvv", "iban", "price", "total", "$", "€", "£", "تومان", "ریال", "مبلغ", "شماره کارت", "شبا"
    )

    private val formOrAuthHints = listOf(
        "sign in", "login", "sign up", "register", "checkout", "order", "form", "terms", "privacy",
        "ورود", "ثبت نام", "ثبت‌نام", "سفارش", "پرداخت", "فرم", "قوانین", "حریم خصوصی"
    )

    fun evaluateOutboundDataPolicy(
        isKnownAiApp: Boolean,
        sensitivity: ArtemisDataSensitivity,
        allowProjectInternalToAiApps: Boolean = DEFAULT_ALLOW_PROJECT_INTERNAL_TO_AI_APPS
    ): Boolean {
        return when (sensitivity) {
            ArtemisDataSensitivity.SECRET_OR_CREDENTIAL,
            ArtemisDataSensitivity.CONFIDENTIAL,
            ArtemisDataSensitivity.PERSONAL_DATA -> true // ALWAYS require approval, even for AI apps
            ArtemisDataSensitivity.PROJECT_INTERNAL -> !isKnownAiApp || !allowProjectInternalToAiApps
            ArtemisDataSensitivity.PUBLIC_TEXT -> !isKnownAiApp
        }
    }

    fun evaluate(
        plan: ArtemisActionPlan,
        observation: ArtemisScreenObservation,
        allowProjectInternalToAiApps: Boolean = DEFAULT_ALLOW_PROJECT_INTERNAL_TO_AI_APPS
    ): ArtemisRiskClassifier.RiskAssessment {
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
            return ArtemisRiskClassifier.RiskAssessment(
                riskLevel = ArtemisRiskLevel.SAFE,
                reasonFa = "اقدام پیمایشی/خواندنی ایمن",
                reasonEn = "Safe navigation/read action"
            )
        }

        val targetElement = plan.targetElementId?.let { id ->
            observation.elements.firstOrNull { it.elementId == id }
        }
        val pkgLower = observation.packageName.lowercase(Locale.ROOT)
        val isKnownAiApp = aiAppPackages.any { pkgLower.contains(it) }
        val isMessagingApp = messagingPackages.any { pkgLower.contains(it) }
        val isBrowserApp = browserPackages.any { pkgLower.contains(it) }
        val isSettingsPkg = pkgLower.contains("settings") || pkgLower.contains("packageinstaller") || pkgLower.contains("permissioncontroller")

        val combinedTargetText = buildString {
            append(targetElement?.text.orEmpty()).append(' ')
            append(targetElement?.contentDescription.orEmpty()).append(' ')
            append(targetElement?.viewId.orEmpty()).append(' ')
            append(plan.inputText).append(' ')
            append(plan.targetPackageOrApp).append(' ')
            append(plan.thought)
        }.lowercase(Locale.ROOT)

        val screenTextLower = observation.visibleTextSummary.lowercase(Locale.ROOT)
        val targetLabelNorm = targetElement?.displayLabel?.trim()?.lowercase(Locale.ROOT).orEmpty()

        // 1. Confidence Gate (auxiliary heuristic filter — never relied upon alone)
        val minConfidence = if (plan.actionType == ArtemisActionType.TAP_COORDINATES ||
            (plan.actionType == ArtemisActionType.CLICK_NODE && plan.targetElementId == null)
        ) {
            MIN_COORDINATE_TAP_CONFIDENCE_PERCENT
        } else {
            MIN_AUTONOMOUS_CONFIDENCE_PERCENT
        }
        if (plan.confidencePercent < minConfidence) {
            return ArtemisRiskClassifier.RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "اطمینان مدل پایین است (${plan.confidencePercent}% کمتر از حد آستانه $minConfidence%) — نیازمند تأیید صریح شما.",
                reasonEn = "Model confidence is below safety threshold (${plan.confidencePercent}% < $minConfidence%) — explicit approval required."
            )
        }

        // 2. Password / OTP / credential / PII / confidential payload protection
        val inputSensitivity = ArtemisSecretRedactor.classifyDataSensitivity(plan.inputText)
        val combinedSensitivity = ArtemisSecretRedactor.classifyDataSensitivity(
            listOf(plan.inputText, observation.visibleTextSummary).filter { it.isNotBlank() }.joinToString("\n")
        )
        if (targetElement?.isPassword == true ||
            (plan.actionType == ArtemisActionType.TYPE_TEXT && (
                observation.elements.any { it.isPassword } ||
                    inputSensitivity != ArtemisDataSensitivity.PUBLIC_TEXT
                ))
        ) {
            val isHardSecret = inputSensitivity == ArtemisDataSensitivity.SECRET_OR_CREDENTIAL ||
                inputSensitivity == ArtemisDataSensitivity.PERSONAL_DATA ||
                inputSensitivity == ArtemisDataSensitivity.CONFIDENTIAL
            if (targetElement?.isPassword == true || observation.elements.any { it.isPassword } || isHardSecret ||
                evaluateOutboundDataPolicy(isKnownAiApp, inputSensitivity, allowProjectInternalToAiApps)
            ) {
                return ArtemisRiskClassifier.RiskAssessment(
                    riskLevel = ArtemisRiskLevel.SENSITIVE,
                    reasonFa = "تشخیص فیلد رمز عبور یا داده حساس (${inputSensitivity.badge}) — نیازمند تأیید صریح شما پیش از ادامه.",
                    reasonEn = "Detected credential field or sensitive payload (${inputSensitivity.badge}) — explicit confirmation required."
                )
            }
        }

        // 3. Payment / Financial action protection
        if (paymentKeywords.any { combinedTargetText.contains(it) }) {
            return ArtemisRiskClassifier.RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص اقدام مالی یا پرداخت/خرید — پیش از اجرا منتظر تأیید شما می‌ماند.",
                reasonEn = "Detected financial, checkout, or payment action — requires explicit approval."
            )
        }

        // 4. Destructive / Delete / Uninstall protection
        if (destructiveKeywords.any { combinedTargetText.contains(it) }) {
            return ArtemisRiskClassifier.RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص عملیات حذف یا لغو نصب داده/اپ — نیازمند تأیید صریح شما.",
                reasonEn = "Detected destructive delete, erase, or uninstall action — requires approval."
            )
        }

        // 5. Granular External Data Transfer Policy (no blanket AI-app exemption!)
        val isSendAction = externalSendKeywords.any { combinedTargetText.contains(it) } ||
            targetLabelNorm == "send" || targetLabelNorm.startsWith("send ") ||
            targetLabelNorm == "ارسال" || targetLabelNorm.startsWith("ارسال ") ||
            (isMessagingApp && (combinedTargetText.contains("send") || combinedTargetText.contains("ارسال")))

        if (isSendAction) {
            val requiresApproval = evaluateOutboundDataPolicy(
                isKnownAiApp = isKnownAiApp,
                sensitivity = combinedSensitivity,
                allowProjectInternalToAiApps = allowProjectInternalToAiApps
            )
            if (requiresApproval) {
                return ArtemisRiskClassifier.RiskAssessment(
                    riskLevel = ArtemisRiskLevel.SENSITIVE,
                    reasonFa = if (isKnownAiApp) {
                        "ارسال داده حساس یا داخلی (${combinedSensitivity.badge}) به اپلیکیشن هوش مصنوعی نیازمند تأیید صریح شما است."
                    } else {
                        "تشخیص ارسال پیام یا داده بیرونی (${combinedSensitivity.badge}) — پیش از ارسال منتظر تأیید شما است."
                    },
                    reasonEn = if (isKnownAiApp) {
                        "Sending ${combinedSensitivity.badge} content to an external AI app requires explicit approval."
                    } else {
                        "Detected outgoing external transfer (${combinedSensitivity.badge}) — requires explicit approval."
                    }
                )
            }
        }

        // 6. Security / System settings mutations
        if (isSettingsPkg && securitySettingsKeywords.any { combinedTargetText.contains(it) }) {
            return ArtemisRiskClassifier.RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = "تشخیص تغییر تنظیمات امنیتی یا دسترسی‌های سیستم — نیازمند تأیید شما.",
                reasonEn = "Detected security or system permission setting change — requires approval."
            )
        }

        // 7. Ambiguous commit button guardrail (exempt explicit Save Draft)
        val isExplicitDraft = targetLabelNorm.contains("draft") ||
            targetLabelNorm.contains("پیش‌نویس") ||
            targetLabelNorm.contains("پیش نویس")
        val isAmbiguousCommit = !isExplicitDraft && plan.actionType in setOf(
            ArtemisActionType.CLICK_NODE,
            ArtemisActionType.LONG_PRESS
        ) && ambiguousCommitLabels.any { label ->
            targetLabelNorm == label || targetLabelNorm.startsWith("$label ")
        }
        if (isAmbiguousCommit && !isKnownAiApp) {
            val highStakesScreen = isBrowserApp ||
                isSettingsPkg ||
                isMessagingApp ||
                financialHints.any { screenTextLower.contains(it) } ||
                formOrAuthHints.any { screenTextLower.contains(it) } ||
                observation.elements.any { it.isEditable || it.isPassword }
            if (highStakesScreen) {
                return ArtemisRiskClassifier.RiskAssessment(
                    riskLevel = ArtemisRiskLevel.SENSITIVE,
                    reasonFa = "تشخیص دکمه مبهم «${targetElement?.displayLabel.orEmpty()}» روی صفحه فرم، مرورگر، پیام یا تنظیمات — نیازمند تأیید صریح شما.",
                    reasonEn = "Ambiguous commit button '${targetElement?.displayLabel.orEmpty()}' on form, browser, messaging, or settings screen — approval required."
                )
            }
        }

        // 8. Unlabeled coordinate tap on sensitive screen
        if (plan.actionType == ArtemisActionType.TAP_COORDINATES && !isKnownAiApp) {
            val sensitiveContext = isSettingsPkg ||
                isMessagingApp ||
                financialHints.any { screenTextLower.contains(it) } ||
                observation.elements.any { it.isPassword }
            if (sensitiveContext) {
                return ArtemisRiskClassifier.RiskAssessment(
                    riskLevel = ArtemisRiskLevel.SENSITIVE,
                    reasonFa = "لمس مختصات مستقیم بدون شناسه المان روی صفحه حساس مجاز نیست — نیازمند تأیید شما.",
                    reasonEn = "Unlabeled coordinate tap on sensitive screen requires explicit human approval."
                )
            }
        }

        // 9. Honor Gemini's own SENSITIVE classification if flagged
        if (plan.riskLevel == ArtemisRiskLevel.SENSITIVE) {
            val modelReason = plan.riskReason.trim()
            return ArtemisRiskClassifier.RiskAssessment(
                riskLevel = ArtemisRiskLevel.SENSITIVE,
                reasonFa = modelReason.ifBlank { "Gemini این اقدام را حساس تشخیص داد و منتظر تأیید شماست." },
                reasonEn = modelReason.ifBlank { "Flagged as sensitive by Gemini — awaiting your confirmation." }
            )
        }

        return ArtemisRiskClassifier.RiskAssessment(
            riskLevel = ArtemisRiskLevel.SAFE,
            reasonFa = "اقدام ایمن تشخیص داده شد.",
            reasonEn = "Classified as safe for autonomous execution."
        )
    }
}
