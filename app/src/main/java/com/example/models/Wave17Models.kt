package com.example.models

import androidx.compose.runtime.Immutable

/**
 * User-configurable AI response tone & depth persisted in [com.example.data.UserAppPreferences]
 * and injected directly into live Gemini 4 Console prompts.
 */
enum class AiResponseStyle(
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val subtitleEn: String,
    val promptDirective: String
) {
    BALANCED(
        titleFa = "متعادل و شفاف",
        titleEn = "Balanced",
        subtitleFa = "توضیح روشن به همراه ساختار منظم و مثال کاربردی",
        subtitleEn = "Clear structure with balanced detail and practical examples",
        promptDirective = "Tone: Balanced, clear, well-structured, and practical."
    ),
    CONCISE(
        titleFa = "خلاصه و سریع",
        titleEn = "Concise",
        subtitleFa = "پاسخ کوتاه، مستقیم و بولت‌محور بدون حاشیه",
        subtitleEn = "Short, direct bullet points with zero fluff",
        promptDirective = "Tone: Ultra-concise and direct. Prefer crisp bullet points and short actionable answers without filler."
    ),
    TECHNICAL_DEEP(
        titleFa = "تخصصی و عمیق",
        titleEn = "Deep Technical",
        subtitleFa = "تحلیل مهندسی دقیق، معماری، توازن‌ها و بلوک کد کامل",
        subtitleEn = "Staff-engineer depth, architecture trade-offs, and production code",
        promptDirective = "Tone: Senior Staff Engineer deep technical analysis. Include architectural trade-offs, edge cases, and clean fenced code examples when helpful."
    ),
    CREATIVE_COACH(
        titleFa = "مربی خلاق و راهبردی",
        titleEn = "Creative Coach",
        subtitleFa = "ایده‌پردازی، گام‌های انگیزشی و پیشنهاد مسیرهای جایگزین",
        subtitleEn = "Strategic brainstorming, encouraging coaching, and fresh angles",
        promptDirective = "Tone: Strategic creative coach. Offer motivating next steps, fresh ideas, and thoughtful follow-up angles."
    );

    companion object {
        fun fromStoredName(raw: String?): AiResponseStyle =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BALANCED
    }
}

/**
 * Rich slash-command metadata powering the Console interactive autocomplete popup.
 */
@Immutable
data class ConsoleSlashCommand(
    val command: String,
    val insertText: String,
    val titleFa: String,
    val titleEn: String,
    val descriptionFa: String,
    val descriptionEn: String,
    val categoryBadge: String,
    val executesImmediately: Boolean = false
)

/**
 * Seed task inside a ready-made Project Starter Template.
 */
@Immutable
data class ProjectStarterTemplateTask(
    val titleFa: String,
    val titleEn: String,
    val category: String,
    val priority: TaskPriority,
    val stage: TaskKanbanStage = TaskKanbanStage.TODO
)

/**
 * Ready-made Workspace Project starter template for 1-tap creation.
 */
@Immutable
data class ProjectStarterTemplate(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val descriptionFa: String,
    val descriptionEn: String,
    val badge: String,
    val tasks: List<ProjectStarterTemplateTask>
)

/**
 * Single AI-planned sprint task ready to apply onto the active project's Kanban board.
 */
@Immutable
data class AiSprintPlannedTask(
    val title: String,
    val category: String,
    val priority: TaskPriority,
    val kanbanStage: TaskKanbanStage
)

/**
 * Structured response from live Gemini 4 AI Sprint Planner.
 */
data class AiSprintPlannerResult(
    val sprintSummary: String,
    val tasks: List<AiSprintPlannedTask>,
    val modelUsed: String,
    val latencyMs: Long,
    val usedFallback: Boolean
)

/**
 * UI state for the live Gemini 4 AI Sprint Planner in Projects Workspace.
 */
data class AiSprintPlannerUiState(
    val goalInput: String = "",
    val isGenerating: Boolean = false,
    val sprintSummary: String = "",
    val plannedTasks: List<AiSprintPlannedTask> = emptyList(),
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
    val usedFallback: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Snapshot of local persisted items and cache telemetry for the Unified Settings Panel.
 */
@Immutable
data class LocalStorageStats(
    val chatThreadsCount: Int,
    val consoleMessagesCount: Int,
    val vaultNotesCount: Int,
    val projectsCount: Int,
    val totalTasksCount: Int,
    val recordedSkillsCount: Int,
    val pendingWritesCount: Int,
    val cacheSizeKb: Int
)

enum class FlushTimestampStatus(val diagnosticToken: String) {
    NONE("not_flushed"),
    CONFIRMED("confirmed"),
    ABORTED_CONCURRENT_WRITE("aborted_pre_commit"),
    ROLLED_BACK_CONCURRENT_WRITE("rolled_back_concurrent_write"),
    ROLLBACK_FAILED("rollback_failed"),
    COMMIT_FAILED("commit_failed");

    val isAbortedOrFailed: Boolean
        get() = this == ABORTED_CONCURRENT_WRITE ||
            this == ROLLED_BACK_CONCURRENT_WRITE ||
            this == ROLLBACK_FAILED ||
            this == COMMIT_FAILED
}

/**
 * Live local durability health summary surfaced inside Settings so users see
 * pending snapshots, failed preference commits, or partial Vault/NotebookLM writes.
 */
@Immutable
data class PersistenceHealthSnapshot(
    val failedKeys: List<String> = emptyList(),
    val failedKeyDetails: List<String> = emptyList(),
    val hasPendingSnapshot: Boolean = false,
    val lastSnapshotError: String? = null,
    val vaultWriteWarning: String? = null,
    val notebookLmWriteWarning: String? = null,
    val lastSuccessfulFlushAtMs: Long = 0L,
    val lastSuccessfulSnapshotPersistAtMs: Long = 0L,
    val pendingDebouncedWritesCount: Int = 0,
    val lastFlushTimestampStatus: FlushTimestampStatus = FlushTimestampStatus.NONE,
    val lastFlushAttemptAtMs: Long = 0L
) {
    val hasTimestampPersistenceFailure: Boolean
        get() = lastFlushTimestampStatus == FlushTimestampStatus.ROLLBACK_FAILED ||
            lastFlushTimestampStatus == FlushTimestampStatus.COMMIT_FAILED

    val hasAnyIssue: Boolean
        get() = failedKeys.isNotEmpty() ||
            hasPendingSnapshot ||
            !lastSnapshotError.isNullOrBlank() ||
            !vaultWriteWarning.isNullOrBlank() ||
            !notebookLmWriteWarning.isNullOrBlank() ||
            hasTimestampPersistenceFailure

    val canRetryDiskWrites: Boolean
        get() = failedKeys.isNotEmpty() ||
            hasPendingSnapshot ||
            !lastSnapshotError.isNullOrBlank() ||
            !vaultWriteWarning.isNullOrBlank() ||
            !notebookLmWriteWarning.isNullOrBlank()
}

object Wave17Catalog {

    val consoleSlashCommands: List<ConsoleSlashCommand> = listOf(
        ConsoleSlashCommand(
            command = "/web",
            insertText = "/web ",
            titleFa = "جستجوی زنده وب",
            titleEn = "Live Web Search",
            descriptionFa = "جستجوی آنی Google با Gemini 4 و منابع قابل کلیک",
            descriptionEn = "Real-time Google Search grounded answer with sources",
            categoryBadge = "WEB",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/daily",
            insertText = "/daily",
            titleFa = "یادداشت روزانه امروز",
            titleEn = "Today's Daily Note",
            descriptionFa = "باز کردن یا ساخت خودکار یادداشت امروز در خزانه دانش",
            descriptionEn = "Open or auto-create today's ISO daily journal note in Vault",
            categoryBadge = "VAULT",
            executesImmediately = true
        ),
        ConsoleSlashCommand(
            command = "/task",
            insertText = "/task ",
            titleFa = "افزودن وظیفه فوری",
            titleEn = "Add Urgent Task",
            descriptionFa = "ثبت سریع کار با اولویت بالا در پروژه فعال کانبان",
            descriptionEn = "Add a HIGH-priority task to the active Kanban project",
            categoryBadge = "KANBAN",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/vault",
            insertText = "/vault ",
            titleFa = "ذخیره در خزانه دانش",
            titleEn = "Save Vault Note",
            descriptionFa = "ساخت یادداشت جدید با فرمت عنوان | متن در خزانه",
            descriptionEn = "Save a new Markdown note (Title | Body) into Vault",
            categoryBadge = "VAULT",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/debate",
            insertText = "/debate ",
            titleFa = "میزگرد ۴ مرحله‌ای",
            titleEn = "4-Phase Roundtable",
            descriptionFa = "شروع هم‌اندیشی و داوری چندعاملی درباره موضوع شما",
            descriptionEn = "Launch 4-phase multi-agent debate on your topic",
            categoryBadge = "COUNCIL",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/code",
            insertText = "/code ",
            titleFa = "تحلیل و نگارش کد",
            titleEn = "Deep Code Assistant",
            descriptionFa = "تولید یا بازبینی تخصصی کد با استاندارد مهندسی",
            descriptionEn = "Ask Gemini 4 for deep engineering code review or implementation",
            categoryBadge = "DEV",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/imagine",
            insertText = "/imagine ",
            titleFa = "تولید تصویر هوشمند",
            titleEn = "Generate AI Image",
            descriptionFa = "خلق تصویر زنده با مدل gemini-nano-banana-2.1",
            descriptionEn = "Generate a live AI image using gemini-nano-banana-2.1",
            categoryBadge = "IMAGE",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/skill",
            insertText = "/skill ",
            titleFa = "ساخت مهارت خودکار",
            titleEn = "AI Skill Builder",
            descriptionFa = "تبدیل توضیح فارسی/انگلیسی به مهارت اجرایی خودکار",
            descriptionEn = "Compile natural language into an executable automation skill",
            categoryBadge = "SKILL",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/artemis",
            insertText = "/artemis ",
            titleFa = "ایجنت کنترل گوشی آرتمیس",
            titleEn = "Artemis Phone Agent",
            descriptionFa = "اجرای هدف روی اپ‌های گوشی با تایید امنیتی گام‌به‌گام",
            descriptionEn = "Run autonomous phone & AI-app control with safety gates",
            categoryBadge = "AGENT",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/note",
            insertText = "/note ",
            titleFa = "یادداشت سریع",
            titleEn = "Quick Note",
            descriptionFa = "معادل کوتاه ذخیره یادداشت در خزانه (عنوان | متن)",
            descriptionEn = "Shortcut to save a note into Knowledge Vault (Title | Body)",
            categoryBadge = "VAULT",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/project",
            insertText = "/project ",
            titleFa = "پروژه جدید",
            titleEn = "New Project",
            descriptionFa = "ساخت و فعال‌سازی یک فضای کاری پروژه تازه",
            descriptionEn = "Create and activate a new workspace project",
            categoryBadge = "PROJECT",
            executesImmediately = false
        ),
        ConsoleSlashCommand(
            command = "/clear",
            insertText = "/clear",
            titleFa = "پاک‌سازی رشته چت",
            titleEn = "Clear Thread",
            descriptionFa = "شروع تمیز پیام‌های رشته گفتگوی فعلی",
            descriptionEn = "Clear messages in the active conversation thread",
            categoryBadge = "CHAT",
            executesImmediately = true
        ),
        ConsoleSlashCommand(
            command = "/help",
            insertText = "/help",
            titleFa = "راهنمای کامل اسلش",
            titleEn = "Slash Command Help",
            descriptionFa = "نمایش فهرست کامل فرمان‌های سریع در چت",
            descriptionEn = "Show all available slash commands inside chat",
            categoryBadge = "HELP",
            executesImmediately = true
        )
    )

    val projectStarterTemplates: List<ProjectStarterTemplate> = listOf(
        ProjectStarterTemplate(
            id = "tpl_android_launch",
            nameFa = "انتشار اپلیکیشن اندروید",
            nameEn = "Android App Launch",
            descriptionFa = "برنامه کامل آماده‌سازی، تست پایداری، بهینه‌سازی و انتشار نسخه تولید در گوگل‌پلی",
            descriptionEn = "End-to-end checklist for stabilizing, optimizing, and launching an Android app release",
            badge = "ANDROID",
            tasks = listOf(
                ProjectStarterTemplateTask("بازبینی نهایی معماری و مدیریت حافظه", "Final architecture & memory audit", "ARCH", TaskPriority.HIGH, TaskKanbanStage.IN_PROGRESS),
                ProjectStarterTemplateTask("تکمیل تست‌های خودکار واحد و Robolectric", "Complete unit & Robolectric test coverage", "QA", TaskPriority.HIGH, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("بررسی سیاست‌های حریم خصوصی و مجوزهای Play", "Verify Play policy & least-privilege permissions", "POLICY", TaskPriority.HIGH, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("بهینه‌سازی سرعت رندر و انیمیشن صفحات اصلی", "Optimize primary screen rendering & motion", "UI", TaskPriority.MEDIUM, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("آماده‌سازی اسکرین‌شات‌ها و متن انتشار نسخه", "Prepare store screenshots & release notes", "LAUNCH", TaskPriority.LOW, TaskKanbanStage.TODO)
            )
        ),
        ProjectStarterTemplate(
            id = "tpl_ai_research",
            nameFa = "پژوهش و ارزیابی مدل هوش مصنوعی",
            nameEn = "AI Research & Eval Sprint",
            descriptionFa = "طراحی بنچمارک، مهندسی پرامپت ساختاریافته و تحلیل کیفیت پاسخ مدل‌ها",
            descriptionEn = "Benchmark design, structured prompt engineering, and model quality evaluation",
            badge = "AI LAB",
            tasks = listOf(
                ProjectStarterTemplateTask("تدوین مجموعه داده‌های آزمون و معیار ارزیابی", "Define evaluation dataset & scoring rubric", "EVAL", TaskPriority.HIGH, TaskKanbanStage.IN_PROGRESS),
                ProjectStarterTemplateTask("مقایسه تاخیر و دقت Gemini 4 با خروجی JSON", "Benchmark Gemini 4 latency & JSON schema accuracy", "MODEL", TaskPriority.HIGH, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("آزمایش سناریوهای خطا و بازیابی Failover", "Test timeout and failover resilience paths", "RELIABILITY", TaskPriority.MEDIUM, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("جمع‌بندی یافته‌ها و ذخیره گزارش در خزانه دانش", "Synthesize findings into Knowledge Vault ADR", "DOCS", TaskPriority.MEDIUM, TaskKanbanStage.TODO)
            )
        ),
        ProjectStarterTemplate(
            id = "tpl_content_sprint",
            nameFa = "کمپین محتوا و رشد محصول",
            nameEn = "Content & Growth Sprint",
            descriptionFa = "تقویم محتوایی، تولید دارایی‌های بصری و تحلیل نرخ تعامل کاربران",
            descriptionEn = "Editorial calendar, visual assets production, and user engagement tracking",
            badge = "GROWTH",
            tasks = listOf(
                ProjectStarterTemplateTask("تعیین پیام کلیدی محصول و مخاطب هدف", "Define core value proposition & audience", "STRATEGY", TaskPriority.HIGH, TaskKanbanStage.IN_PROGRESS),
                ProjectStarterTemplateTask("تولید ۳ محتوای آموزشی و ویدیوی کوتاه دمو", "Produce 3 educational posts & short demo clip", "CONTENT", TaskPriority.HIGH, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("طراحی بنرهای معرفی با استودیو تصویر هوشمند", "Generate launch visuals in AI Image Studio", "DESIGN", TaskPriority.MEDIUM, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("جمع‌آوری بازخورد کاربران اولیه و اولویت‌بندی", "Collect early-user feedback & prioritize fixes", "FEEDBACK", TaskPriority.LOW, TaskKanbanStage.TODO)
            )
        ),
        ProjectStarterTemplate(
            id = "tpl_security_audit",
            nameFa = "ممیزی امنیت و سخت‌سازی سیستم",
            nameEn = "Security & Hardening Audit",
            descriptionFa = "بازبینی کلیدهای محرمانه، قوانین Firestore، کنترل دسترسی و پشتیبان‌گیری امن",
            descriptionEn = "Review secrets hygiene, Firestore zero-trust rules, access control, and encrypted backups",
            badge = "SECURITY",
            tasks = listOf(
                ProjectStarterTemplateTask("بررسی نبود هیچ کلید یا توکن سخت‌کدشده در کد", "Audit codebase for zero hardcoded secrets", "SEC", TaskPriority.HIGH, TaskKanbanStage.IN_PROGRESS),
                ProjectStarterTemplateTask("آزمون قوانین دسترسی Firestore و احراز هویت گوگل", "Verify Firestore rules & Google Sign-In gating", "CLOUD", TaskPriority.HIGH, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("تست بازیابی پشتیبان رمزنگاری‌شده AES-GCM", "Verify AES-GCM encrypted backup restore flow", "BACKUP", TaskPriority.MEDIUM, TaskKanbanStage.TODO),
                ProjectStarterTemplateTask("مستندسازی چک‌لیست پاسخ به رخداد امنیتی", "Document incident response verification checklist", "OPS", TaskPriority.LOW, TaskKanbanStage.TODO)
            )
        )
    )
}
