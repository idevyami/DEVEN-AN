package com.example.core

import androidx.compose.runtime.Immutable

enum class CapabilityVerificationStatus(
    val badgeFa: String,
    val badgeEn: String
) {
    LIVE("واقعی و فعال", "LIVE"),
    PARTIAL("نیمه‌عملیاتی", "PARTIAL"),
    NEEDS_DEVICE_QA("نیازمند تست گوشی", "NEEDS DEVICE QA"),
    SIMULATED("شبیه‌ساز تشخیصی", "SIMULATED"),
    BROKEN("دارای خطا", "BROKEN"),
    NOT_IMPLEMENTED("پیاده‌سازی نشده", "NOT IMPLEMENTED")
}

@Immutable
data class CapabilityAuditEntry(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val categoryFa: String,
    val categoryEn: String,
    val status: CapabilityVerificationStatus,
    val truthSourceFa: String,
    val truthSourceEn: String,
    val physicalTestChecklistFa: String,
    val physicalTestChecklistEn: String
)

@Immutable
data class CapabilityTruthSummary(
    val total: Int,
    val liveCount: Int,
    val partialCount: Int,
    val needsDeviceQaCount: Int,
    val simulatedCount: Int,
    val brokenCount: Int,
    val notImplementedCount: Int
)

/**
 * Single honest inventory separating live, partial, device-dependent, and diagnostic-only
 * capabilities in DEVEN so product status never relies on guesswork or outdated docs.
 */
object CapabilityTruthMatrix {

    val entries: List<CapabilityAuditEntry> = listOf(
        CapabilityAuditEntry(
            id = "cap_gemini_console",
            titleFa = "گفتگو و استریم Gemini (Firebase AI Logic)",
            titleEn = "Gemini Chat & Streaming (Firebase AI Logic)",
            categoryFa = "هوش مصنوعی",
            categoryEn = "Intelligence",
            status = CapabilityVerificationStatus.LIVE,
            truthSourceFa = "متصل به Firebase AI Logic و App Check بدون کلید سخت‌کد شده",
            truthSourceEn = "Wired to Firebase AI Logic & App Check with no hardcoded API key",
            physicalTestChecklistFa = "تأیید فعال بودن App Check و پاسخ واقعی در نسخه Release روی گوشی",
            physicalTestChecklistEn = "Verify enforced App Check and live streaming response in Release APK"
        ),
        CapabilityAuditEntry(
            id = "cap_council_9apps",
            titleFa = "شورای چنداپلیکیشنی (۹ اپ هوش مصنوعی)",
            titleEn = "Multi-App AI Council (9 AI Apps)",
            categoryFa = "شورا و ایجنت‌ها",
            categoryEn = "Council & Agents",
            status = CapabilityVerificationStatus.NEEDS_DEVICE_QA,
            truthSourceFa = "بریج Accessibility + Intent/Clipboard با مرز منع جعل پاسخ",
            truthSourceEn = "Accessibility + Intent/Clipboard bridge with strict non-spoofing guard",
            physicalTestChecklistFa = "آزمایش ارسال و دریافت واقعی روی هر اپ نصب‌شده در دستگاه فیزیکی",
            physicalTestChecklistEn = "Verify send & capture against each installed AI app on a physical device"
        ),
        CapabilityAuditEntry(
            id = "cap_accessibility_bridge",
            titleFa = "سرویس Accessibility و دیالوگ رضایت",
            titleEn = "Accessibility Service & Consent Disclosure",
            categoryFa = "سیستم‌عامل",
            categoryEn = "Android OS",
            status = CapabilityVerificationStatus.NEEDS_DEVICE_QA,
            truthSourceFa = "اعلان سرویس با Permission سیستمی و دیالوگ صریح رضایت کاربر",
            truthSourceEn = "System-permission service gated behind explicit bilingual disclosure",
            physicalTestChecklistFa = "تأیید جریان فعال‌سازی در تنظیمات اندروید و عدم تغییر Selector پس از آپدیت اپ‌ها",
            physicalTestChecklistEn = "Confirm Android Settings toggle flow and selector stability across app updates"
        ),
        CapabilityAuditEntry(
            id = "cap_forge_compiler",
            titleFa = "استودیوی مهندسی پرامپت (The Forge)",
            titleEn = "Prompt Preparation Studio (The Forge)",
            categoryFa = "مهندسی",
            categoryEn = "Engineering",
            status = CapabilityVerificationStatus.LIVE,
            truthSourceFa = "کامپایلر محلی پرامپت ساختاریافته همراه با ذخیره دائمی خروجی‌ها",
            truthSourceEn = "Local structured prompt compiler with persisted compiled artifacts",
            physicalTestChecklistFa = "بررسی صحت انتقال پرامپت به ابزارهای خارجی مثل Cursor / Claude Code",
            physicalTestChecklistEn = "Confirm copy/share handoff formatting in Cursor / Claude Code"
        ),
        CapabilityAuditEntry(
            id = "cap_mcp_http_client",
            titleFa = "درگاه HTTP / JSON-RPC 2.0 برای MCP",
            titleEn = "MCP HTTP / JSON-RPC 2.0 Gateway",
            categoryFa = "اتصال ابزارها",
            categoryEn = "Integrations",
            status = CapabilityVerificationStatus.PARTIAL,
            truthSourceFa = "کلاینت واقعی HTTP JSON-RPC 2.0 با درگاه واحد؛ سرورهای نمونه محلی بدون اتصال شبکه زنده",
            truthSourceEn = "Real HTTP JSON-RPC 2.0 client behind UnifiedMcpGateway; local sample nodes require real URLs",
            physicalTestChecklistFa = "اتصال به یک سرور MCP واقعی HTTPS، کشف ابزار و اجرای tool.call با تایم‌اوت کنترل‌شده",
            physicalTestChecklistEn = "Connect to a live HTTPS MCP server, discover tools, and execute a real tool call"
        ),
        CapabilityAuditEntry(
            id = "cap_archive_obsidian",
            titleFa = "آرشیو محلی و یادداشت‌های Obsidian",
            titleEn = "Local Archive & Obsidian Vault",
            categoryFa = "حافظه و دانش",
            categoryEn = "Knowledge",
            status = CapabilityVerificationStatus.LIVE,
            truthSourceFa = "ذخیره‌سازی محلی فایل‌های Markdown و مدیریت نسخه‌ها با هشدار خطای I/O",
            truthSourceEn = "Local Markdown file storage & version snapshots with logged I/O warnings",
            physicalTestChecklistFa = "آزمایش باز کردن فایل‌های صادرشده در اپلیکیشن Obsidian روی گوشی",
            physicalTestChecklistEn = "Verify exported Markdown notes open cleanly in Obsidian on device"
        ),
        CapabilityAuditEntry(
            id = "cap_project_context_engine",
            titleFa = "موتور زمینه ایزوله پروژه (Context Engine)",
            titleEn = "Isolated Project Context Engine",
            categoryFa = "حافظه و دانش",
            categoryEn = "Knowledge",
            status = CapabilityVerificationStatus.LIVE,
            truthSourceFa = "پالایش سخت‌گیرانه وظایف، حافظه و یادداشت‌ها بر اساس projectId با تست عدم نشت",
            truthSourceEn = "Strict projectId scoping for tasks, memories, and notes verified by unit tests",
            physicalTestChecklistFa = "تعویض بین دو پروژه مختلف و تأیید نبود نشت زمینه در خلاصه تشخیصی",
            physicalTestChecklistEn = "Switch between two projects and verify zero cross-project context leakage"
        ),
        CapabilityAuditEntry(
            id = "cap_cloud_sync_firestore",
            titleFa = "همگام‌سازی ابری Firebase Auth & Firestore",
            titleEn = "Firebase Auth & Firestore Cloud Sync",
            categoryFa = "ابر و امنیت",
            categoryEn = "Cloud & Security",
            status = CapabilityVerificationStatus.NEEDS_DEVICE_QA,
            truthSourceFa = "ورود Google Sign-In با Credential Manager و قوانین Zero-Trust Firestore",
            truthSourceEn = "Credential Manager Google Sign-In with zero-trust owner-scoped Firestore rules",
            physicalTestChecklistFa = "تأیید ورود واقعی، همگام‌سازی بین دو دستگاه و رد دسترسی غیرمجاز",
            physicalTestChecklistEn = "Verify real Google Sign-In, two-device sync, and denied cross-user reads"
        ),
        CapabilityAuditEntry(
            id = "cap_backup_zip",
            titleFa = "پشتیبان‌گیری و بازیابی کامل ZIP",
            titleEn = "Portable ZIP Backup & Restore",
            categoryFa = "ابر و امنیت",
            categoryEn = "Cloud & Security",
            status = CapabilityVerificationStatus.LIVE,
            truthSourceFa = "پشتیبان‌گیری و بازیابی محلی ساختاریافته به همراه قوانین سخت‌گیرانه Backup اندروید",
            truthSourceEn = "Local portable ZIP export/import paired with strict allowlist Android backup rules",
            physicalTestChecklistFa = "آزمایش صدور فایل ZIP، نصب مجدد و بازیابی بدون افت داده",
            physicalTestChecklistEn = "Export ZIP, reinstall app, and confirm lossless restore on device"
        ),
        CapabilityAuditEntry(
            id = "cap_workflow_graph",
            titleFa = "استودیوی گردش کار و دروازه تأیید انسانی",
            titleEn = "Workflow Graph & Human Approval Gates",
            categoryFa = "اتوماسیون",
            categoryEn = "Automation",
            status = CapabilityVerificationStatus.PARTIAL,
            truthSourceFa = "موتور اجرای گراف و دروازه‌های تأیید محلی واقعی؛ پنل Stress/Monte Carlo شبیه‌ساز است",
            truthSourceEn = "Real local node execution and approval gates; stress/Monte Carlo panels are simulators",
            physicalTestChecklistFa = "اجرای یک گردش کار چندمرحله‌ای متصل به MCP واقعی و توقف در دروازه تأیید",
            physicalTestChecklistEn = "Run a multi-step workflow calling a live MCP endpoint with approval pause"
        ),
        CapabilityAuditEntry(
            id = "cap_voice_tts_stt",
            titleFa = "فرمان صوتی (STT) و خوانش متن (TTS)",
            titleEn = "Voice Input (STT) & Text-to-Speech (TTS)",
            categoryFa = "چندرسانه‌ای",
            categoryEn = "Multimodal",
            status = CapabilityVerificationStatus.NEEDS_DEVICE_QA,
            truthSourceFa = "متصل به RecognizerIntent و Android TextToSpeech با هندلینگ خطای نبود سرویس",
            truthSourceEn = "Wired to Android RecognizerIntent and TextToSpeech with missing-service fallback",
            physicalTestChecklistFa = "آزمایش مجوز میکروفن و کیفیت تشخیص گفتار فارسی/انگلیسی روی گوشی",
            physicalTestChecklistEn = "Verify microphone permission flow and Persian/English recognition accuracy"
        ),
        CapabilityAuditEntry(
            id = "cap_os_widgets_qs",
            titleFa = "ویجت صفحه خانه، میانبرها و Quick Settings Tile",
            titleEn = "Home Widget, Shortcuts & Quick Settings Tile",
            categoryFa = "سیستم‌عامل",
            categoryEn = "Android OS",
            status = CapabilityVerificationStatus.NEEDS_DEVICE_QA,
            truthSourceFa = "پیاده‌سازی بومی Android با برچسب‌های دوزبانه values و values-fa",
            truthSourceEn = "Native Android providers with bilingual values & values-fa labels",
            physicalTestChecklistFa = "افزودن ویجت و کاشی اعلان روی لانچر واقعی و تست باز کردن اکشن‌ها",
            physicalTestChecklistEn = "Pin widget and Quick Settings tile on a real launcher and verify deep actions"
        ),
        CapabilityAuditEntry(
            id = "cap_diagnostic_simulators",
            titleFa = "پنل‌های شبیه‌ساز و Fixture تست دستی",
            titleEn = "Diagnostic Simulators & Manual Test Fixtures",
            categoryFa = "تشخیصی",
            categoryEn = "Diagnostics",
            status = CapabilityVerificationStatus.SIMULATED,
            truthSourceFa = "مخفی به‌صورت پیش‌فرض پشت کلید Developer Diagnostics برای جلوگیری از ابهام",
            truthSourceEn = "Hidden by default behind Developer Diagnostics toggle to avoid confusion",
            physicalTestChecklistFa = "تأیید اینکه در نصب تازه هیچ برچسب یا پنل شبیه‌ساز نمایش داده نمی‌شود",
            physicalTestChecklistEn = "Confirm clean install displays zero simulator badges or mock fixture controls"
        ),
        CapabilityAuditEntry(
            id = "cap_release_signing_play",
            titleFa = "امضای خصوصی Release و محدودسازی کلید در کنسول",
            titleEn = "Private Release Signing & Console Key Lockdown",
            categoryFa = "انتشار",
            categoryEn = "Release",
            status = CapabilityVerificationStatus.PARTIAL,
            truthSourceFa = "R8، Shrink Resources و ProGuard فعال هستند؛ امضای خصوصی باید خارج از این محیط انجام شود",
            truthSourceEn = "R8, shrinking, and ProGuard rules enabled; private keystore signing is external to AI Studio",
            physicalTestChecklistFa = "جایگزینی Keystore انتشار و قفل کردن API Key و App Check پیش از آپلود در فروشگاه",
            physicalTestChecklistEn = "Replace debug keystore and lock API key/App Check before store publication"
        )
    )

    fun summarize(list: List<CapabilityAuditEntry> = entries): CapabilityTruthSummary {
        return CapabilityTruthSummary(
            total = list.size,
            liveCount = list.count { it.status == CapabilityVerificationStatus.LIVE },
            partialCount = list.count { it.status == CapabilityVerificationStatus.PARTIAL },
            needsDeviceQaCount = list.count { it.status == CapabilityVerificationStatus.NEEDS_DEVICE_QA },
            simulatedCount = list.count { it.status == CapabilityVerificationStatus.SIMULATED },
            brokenCount = list.count { it.status == CapabilityVerificationStatus.BROKEN },
            notImplementedCount = list.count { it.status == CapabilityVerificationStatus.NOT_IMPLEMENTED }
        )
    }

    fun filter(
        statusFilter: CapabilityVerificationStatus? = null,
        query: String = "",
        list: List<CapabilityAuditEntry> = entries
    ): List<CapabilityAuditEntry> {
        val clean = query.trim().lowercase()
        return list.filter { entry ->
            val statusOk = statusFilter == null || entry.status == statusFilter
            val queryOk = clean.isEmpty() ||
                entry.titleEn.lowercase().contains(clean) ||
                entry.titleFa.lowercase().contains(clean) ||
                entry.categoryEn.lowercase().contains(clean) ||
                entry.categoryFa.lowercase().contains(clean) ||
                entry.truthSourceEn.lowercase().contains(clean) ||
                entry.truthSourceFa.lowercase().contains(clean)
            statusOk && queryOk
        }
    }
}
