package com.example.models

// ═══════════════════════════════════════════════════════════════════════════
// MULTI-APP AI COUNCIL, ACCESSIBILITY AUTOMATION, PROVIDER REGISTRY & MACROS
// ═══════════════════════════════════════════════════════════════════════════

enum class CouncilSpecialistRole(
    val titleFa: String,
    val titleEn: String,
    val badge: String
) {
    ARCHITECT("معمار ارشد سیستم", "System Architect", "ARCH"),
    DEEP_RESEARCHER("پژوهشگر عمیق و مستندساز", "Deep Researcher", "RESEARCH"),
    SECURITY_AUDITOR("ممیز امنیتی و Zero-Trust", "Security Reviewer", "SEC"),
    SOFTWARE_ENGINEER("مهندس ارشد نرم‌افزار و کد", "Software Engineer", "CODE"),
    DEBUGGING_SPECIALIST("متخصص دیباگ و ریشه‌یابی خطا", "Debugging Specialist", "DEBUG"),
    PRODUCT_STRATEGIST("استراتژیست محصول", "Product Strategist", "STRAT"),
    UX_DESIGNER("طراح تجربه کاربری و تعامل", "UX & Ritual Designer", "UX"),
    CRITICAL_REVIEWER("منتقد بی‌رحم و Red-Team", "Critical Red-Team Reviewer", "CRITIC"),
    TECHNICAL_WRITER("مهندس پرامپت و مستندات", "Prompt & Tech Writer", "PROMPT"),
    SYNTHESIZER("سنتزکننده نهایی شورا", "Council Synthesizer", "SYNTH")
}

enum class CouncilExecutionMethod(
    val titleFa: String,
    val titleEn: String,
    val shortBadge: String
) {
    HYBRID_AUTO_AND_BRIDGE(
        titleFa = "ترکیبی هوشمند (Accessibility + Intent + API)",
        titleEn = "Unified Hybrid (Accessibility + Intent + API)",
        shortBadge = "HYBRID 1+2+3"
    ),
    ACCESSIBILITY_UI_AUTOMATION(
        titleFa = "کنترل خودکار اپ با AccessibilityService",
        titleEn = "Full Accessibility UI Automation",
        shortBadge = "A11Y AUTO"
    ),
    ASSISTED_SEQUENTIAL_INTENT(
        titleFa = "اجرای نوبتی اپ با کپی خودکار و بازگشت",
        titleEn = "Assisted Sequential App Launch & Clipboard",
        shortBadge = "INTENT + CLIP"
    )
}

enum class CouncilDeliberationMode(
    val titleFa: String,
    val titleEn: String,
    val phasesCount: Int,
    val descriptionFa: String,
    val descriptionEn: String
) {
    DEEP_7_PHASE(
        titleFa = "چرخه عمیق ۷ مرحله‌ای شورا",
        titleEn = "7-Phase Deep Council",
        phasesCount = 7,
        descriptionFa = "درک مسئله ← تحلیل مستقل ← مقایسه ← نقد بی‌رحمانه ← حل اختلاف ← سنتز ← خروجی اجرایی",
        descriptionEn = "Understand -> Independent Analysis -> Compare -> Critique -> Resolve -> Synthesize -> Deliverables"
    ),
    RAPID_3_STAGE(
        titleFa = "مناظره سریع ۳ مرحله‌ای",
        titleEn = "3-Stage Rapid Deliberation",
        phasesCount = 3,
        descriptionFa = "تحلیل چنداپلیکیشنی ← نقد متقابل (Cross-Critique) ← سنتز و جمع‌بندی نهایی",
        descriptionEn = "Multi-App Analysis -> Cross-Critique -> Final Synthesis"
    ),
    DIRECT_MULTI_APP(
        titleFa = "اعزام مستقیم و مقایسه روبه‌روی اپ‌ها",
        titleEn = "Direct Multi-App Dispatch & Matrix",
        phasesCount = 4,
        descriptionFa = "ارسال مستقیم پرامپت به اپ‌های انتخاب‌شده و مقایسه جدول‌به‌جدول پاسخ‌های هر اپ",
        descriptionEn = "Dispatch prompt across selected AI apps and compare extracted responses side-by-side"
    )
}

enum class AutomationStageState(
    val labelFa: String,
    val labelEn: String
) {
    IDLE("آماده به کار (Idle)", "Idle & Ready"),
    LAUNCHING_APP("۱. اجرای اپلیکیشن هدف با PackageManager", "1. Launching Target AI App"),
    LOCATING_INPUT_NODE("۲. یافتن فیلد ورودی پرامپت در درخت UI", "2. Locating Input Field Node"),
    INJECTING_PROMPT("۳. تزریق متن پرامپت تخصصی مرحله شورا", "3. Injecting Stage Prompt Text"),
    TRIGGERING_SEND("۴. کلیک خودکار روی دکمه ارسال (Send)", "4. Clicking Send Button Node"),
    AWAITING_GENERATION_STABILITY("۵. پایش پایداری و پایان تولید پاسخ اپ", "5. Monitoring Generation Stability Window"),
    EXTRACTING_RESPONSE_AND_RETURN("۶. استخراج متن پاسخ و بازگشت به شورا", "6. Extracting Response & Returning to Council"),
    COMPLETED("پاسخ استخراج و در شورا ثبت شد", "Response Extracted & Committed")
}

data class InstalledAiAppProfile(
    val id: String,
    val name: String,
    val providerCompany: String,
    val packageName: String,
    val webFallbackUrl: String,
    val defaultRole: CouncilSpecialistRole,
    val executionMethod: CouncilExecutionMethod,
    val isEnabledInCouncil: Boolean = true,
    val isInstalledOnDevice: Boolean = false,
    val inputFieldSelector: String,
    val sendButtonSelector: String,
    val responseContainerSelector: String,
    val generatingIndicatorText: String,
    val selectorConfidence: Int = 96,
    val teachModeVerified: Boolean = true,
    val specialtySummaryFa: String,
    val specialtySummaryEn: String,
    val lastExtractedResponse: String = ""
)

data class CouncilPhaseStep(
    val phaseNumber: Int,
    val code: String,
    val titleFa: String,
    val titleEn: String,
    val assignedAppId: String,
    val assignedAppName: String,
    val assignedPackageName: String,
    val assignedRole: CouncilSpecialistRole,
    val executionSourceBadge: String,
    val status: TaskStreamStatus,
    val promptDispatched: String,
    val extractedResponse: String,
    val confidenceScore: Int,
    val durationMs: Long
)

data class LiveAccessibilityTelemetry(
    val isServiceEnabled: Boolean = false,
    val currentStage: AutomationStageState = AutomationStageState.IDLE,
    val activeTargetAppId: String = "app_chatgpt",
    val activePackageObserved: String = "com.aistudio.orchestrator.kxmpzq",
    val activeWindowNodesCount: Int = 42,
    val detectedEditableNodes: Int = 2,
    val detectedClickableSendNodes: Int = 3,
    val stabilityWindowProgress: Float = 1.0f,
    val lastInspectorDump: String = "",
    val automationLogs: List<String> = emptyList()
)

enum class ProviderExecutionContractMode(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    HYBRID_API_AND_A11Y(
        badge = "HYBRID 1+2+3",
        titleFa = "ترکیبی (API مستقیم + Accessibility + Intent)",
        titleEn = "Hybrid (Direct API + A11Y + Intent Bridge)"
    ),
    DIRECT_HTTP_API(
        badge = "DIRECT API",
        titleFa = "فراخوانی مستقیم API (HTTP/Streaming)",
        titleEn = "Direct HTTP API Streaming"
    ),
    DEVICE_APP_A11Y(
        badge = "DEVICE A11Y",
        titleFa = "اتوماسیون اپ گوشی با TeachModeRegistry",
        titleEn = "Device App A11Y Automation"
    )
}

data class AiProviderRegistryEntry(
    val id: String,
    val providerName: String,
    val company: String,
    val supportedModels: List<String>,
    val executionContract: ProviderExecutionContractMode,
    val statusBadge: String,
    val isHealthy: Boolean = true,
    val avgLatencyMs: Int = 260,
    val successRatePercent: Int = 99,
    val linkedAppId: String = "app_gemini",
    val lastProbeMessageFa: String = "",
    val lastProbeMessageEn: String = ""
)

data class SequentialAutopilotState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val currentPhaseIndex: Int = 0,
    val totalPhases: Int = 7,
    val activeAppName: String = "ChatGPT",
    val activePackageName: String = "com.openai.chatgpt",
    val streamedCharCount: Int = 0,
    val stabilityWindowProgress: Float = 0f,
    val stabilityTargetMs: Long = 1800L,
    val busyIndicatorDetected: String = "",
    val completionIndicatorDetected: String = "Copy / Regenerate",
    val correlationId: String = "corr_init_001",
    val statusMessageFa: String = "آماده اجرای نوبتی خودکار اپ‌های شورا با پایش پنجره پایداری پاسخ",
    val statusMessageEn: String = "Ready for sequential multi-app autopilot with smart response stability detection"
)

data class ScopedAgentGrant(
    val id: String,
    val projectId: String,
    val channelId: String,
    val agentName: String,
    val scopedTokenPreview: String,
    val allowedOperations: List<String>,
    val transportMode: String,
    val isRevoked: Boolean = false,
    val issuedAt: String
)

data class AiSpecialistProfile(
    val id: String,
    val role: CouncilSpecialistRole,
    val assignedProviderId: String,
    val assignedProviderName: String,
    val assignedModelName: String,
    val executionMethod: CouncilExecutionMethod,
    val permissionsScope: String,
    val isAvailable: Boolean = true
)

data class BoundedCouncilConfig(
    val maxDiscussionRounds: Int = 3,
    val currentRound: Int = 1,
    val activeProviderCount: Int = 7,
    val singleProviderDisclosureActive: Boolean = false,
    val disclosureMessageFa: String = "",
    val disclosureMessageEn: String = ""
)

enum class SelectorHealthState(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    VALIDATED("VALIDATED", "معتبر و همگام با نسخه اپ", "Validated & Version-Matched"),
    STALE_VERSION_DRIFT("STALE SELECTOR", "قدیمی (تغییر نسخه اپ هدف)", "Stale Selector (App Version Drift)"),
    LOW_CONFIDENCE_PAUSED("PAUSED FOR USER", "متوقف برای مداخله کاربر (عدم حدس کورکورانه)", "Paused for User Intervention (No Guessing)")
}

data class TeachSelectorValidationEntry(
    val appId: String,
    val appName: String,
    val packageName: String,
    val expectedAppVersion: String,
    val detectedAppVersion: String,
    val inputSelector: String,
    val sendSelector: String,
    val responseSelector: String,
    val confidencePercent: Int,
    val healthState: SelectorHealthState,
    val statusDetailFa: String,
    val statusDetailEn: String
)

enum class AppConnectionProtocol(
    val badge: String,
    val titleFa: String,
    val titleEn: String,
    val descriptionFa: String,
    val descriptionEn: String
) {
    AUTO_HYBRID(
        badge = "AUTO 4-TIER",
        titleFa = "پروتکل خودکار ۴ لایه‌ای (هوشمند)",
        titleEn = "4-Tier Adaptive Auto Protocol",
        descriptionFa = "انتخاب خودکار بهترین مسیر: تزریق درخت UI ⬅ اینتنت ACTION_SEND ⬅ دیپ‌لینک ⬅ پل کلیپ‌بورد",
        descriptionEn = "Automatically selects optimal path: A11y UI Inject -> ACTION_SEND -> DeepLink -> Clipboard Bridge"
    ),
    A11Y_NODE_INJECTION(
        badge = "A11Y INJECT",
        titleFa = "تزریق مستقیم در درخت UI و کلیک ارسال",
        titleEn = "Direct UI Tree Node Injection & Auto-Send",
        descriptionFa = "فوکوس روی فیلد ورودی اپ، تزریق متن با ACTION_SET_TEXT/PASTE و کلیک خودکار دکمه ارسال",
        descriptionEn = "Focuses target app input node, injects prompt via ACTION_SET_TEXT/PASTE & clicks Send"
    ),
    EXPLICIT_ACTION_SEND(
        badge = "ACTION_SEND",
        titleFa = "ارسال مستقیم با Intent اشتراک‌گذاری متن",
        titleEn = "Explicit Android ACTION_SEND Text Intent",
        descriptionFa = "ارسال مستقیم متن پرامپت به پکیج اپ مقصد از طریق پروتکل بومی اشتراک‌گذاری اندروید",
        descriptionEn = "Dispatches prompt payload directly into target package via explicit Android ACTION_SEND"
    ),
    DEEPLINK_URI_SCHEME(
        badge = "DEEPLINK URI",
        titleFa = "فراخوانی دیپ‌لینک اختصاصی اپلیکیشن",
        titleEn = "Custom App DeepLink URI Scheme",
        descriptionFa = "اجرای URI اختصاصی اپ همراه با پارامتر کوئری و آماده‌سازی هم‌زمان کلیپ‌بورد",
        descriptionEn = "Launches target app custom URI / universal link with encoded query parameters"
    ),
    CLIPBOARD_LAUNCH_BRIDGE(
        badge = "CLIP + LAUNCH",
        titleFa = "آماده‌سازی کلیپ‌بورد و پرتاب مستقیم پکیج",
        titleEn = "Clipboard Stage + Explicit Package Launch",
        descriptionFa = "کپی ساختاریافته پرامپت در کلیپ‌بورد سیستم و باز کردن فوری اکتیویتی اصلی اپلیکیشن",
        descriptionEn = "Stages structured prompt in system clipboard and launches target package main activity"
    )
}

data class MacroActionStep(
    val stepOrder: Int,
    val actionType: String,
    val targetSelectorOrUri: String,
    val descriptionFa: String,
    val descriptionEn: String,
    val waitMs: Long = 180L
)

data class MobileAppControlMacro(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val targetAppId: String,
    val targetAppName: String,
    val targetPackageName: String,
    val preferredProtocol: AppConnectionProtocol = AppConnectionProtocol.AUTO_HYBRID,
    val steps: List<MacroActionStep>,
    val runsCount: Int = 1,
    val lastExecutionStatusBadge: String = "VERIFIED_READY",
    val lastRunLatencyMs: Long = 240L,
    val lastUpdatedAt: String = "21:00:00"
)

data class MultiAppChainHop(
    val hopOrder: Int,
    val appId: String,
    val appName: String,
    val packageName: String,
    val roleBadge: String,
    val protocolUsed: String,
    val matchedSelector: String,
    val inputPromptExcerpt: String,
    val capturedOutputExcerpt: String,
    val latencyMs: Long,
    val statusBadge: String = "VERIFIED_HOP"
)

data class MultiAppChainRelayRun(
    val id: String = "chain_init",
    val initialDirective: String = "طراحی معماری و ممیزی امنیتی چندلایه",
    val hops: List<MultiAppChainHop> = emptyList(),
    val unifiedChainSynthesisFa: String = "زنجیره کنترل خودکار بین اپ‌های موبایل آماده اجراست.",
    val unifiedChainSynthesisEn: String = "Multi-App Daisy-Chain Relay ready for execution across installed mobile AI apps.",
    val totalDurationMs: Long = 680L,
    val statusBadge: String = "CHAIN_READY",
    val completedAt: String = "21:00:00"
)

data class DirectAppInjectionLogEntry(
    val id: String,
    val appId: String,
    val appName: String,
    val packageName: String,
    val protocolUsed: String,
    val matchedInputSelector: String,
    val matchedSendSelector: String,
    val statusBadge: String,
    val latencyMs: Long,
    val detailFa: String,
    val detailEn: String,
    val timestamp: String
)

data class BiDirectionalReturnPayload(
    val id: String,
    val sourceChannel: String,
    val detectedAppId: String,
    val detectedAppName: String,
    val capturedText: String,
    val wordCount: Int,
    val routedToSubsystem: String,
    val timestamp: String
)
