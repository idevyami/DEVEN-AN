package com.example.models

import androidx.compose.runtime.Immutable

enum class HelpGuideCategory(
    val titleFa: String,
    val titleEn: String
) {
    ALL("همه بخش‌ها", "All"),
    CORE("فضاهای اصلی", "Core"),
    AI_COUNCIL("هوش مصنوعی و شورا", "AI & Council"),
    AUTOMATION("اتوماسیون و مهارت‌ها", "Automation"),
    KNOWLEDGE_OPS("دانش، امنیت و پشتیبان", "Knowledge & Ops")
}

@Immutable
data class HelpFeatureGuideItem(
    val id: String,
    val category: HelpGuideCategory,
    val targetScreen: AppScreen,
    val titleFa: String,
    val titleEn: String,
    val taglineFa: String,
    val taglineEn: String,
    val overviewFa: String,
    val overviewEn: String,
    val highlightsFa: List<String>,
    val highlightsEn: List<String>,
    val bestForFa: String,
    val bestForEn: String,
    val proTipFa: String,
    val proTipEn: String,
    val keywords: List<String>,
    val accentIndex: Int
)

@Immutable
data class HelpQuickWorkflowItem(
    val id: String,
    val category: HelpGuideCategory,
    val titleFa: String,
    val titleEn: String,
    val summaryFa: String,
    val summaryEn: String,
    val durationFa: String,
    val durationEn: String,
    val stepsFa: List<String>,
    val stepsEn: List<String>,
    val startScreen: AppScreen,
    val ctaFa: String,
    val ctaEn: String,
    val keywords: List<String>,
    val accentIndex: Int
)

@Immutable
data class HelpFaqItem(
    val id: String,
    val category: HelpGuideCategory,
    val questionFa: String,
    val questionEn: String,
    val answerFa: String,
    val answerEn: String,
    val relatedScreen: AppScreen? = null,
    val relatedActionFa: String? = null,
    val relatedActionEn: String? = null,
    val keywords: List<String> = emptyList()
)

object HelpGuideCatalog {

    val featureGuides: List<HelpFeatureGuideItem> = listOf(
        HelpFeatureGuideItem(
            id = "guide_home_console",
            category = HelpGuideCategory.CORE,
            targetScreen = AppScreen.NEXUS_CONSOLE,
            titleFa = "خانه و دستیار گفتگو",
            titleEn = "Home & AI Assistant",
            taglineFa = "نقطه شروع روزانه برای گفتگو، فرمان‌های فوری و مدیریت سریع فضای کار",
            taglineEn = "Your daily command home for AI chat, one-tap actions, and quick steering",
            overviewFa = "صفحه خانه مرکز فرماندهی شماست. می‌توانید مستقیم با دستیار هوشمند گفتگو کنید، پیام‌ها را جستجو یا کپی کنید، گفتگوها را در خزانه دانش آرشیو کنید و با دکمه‌های سریع به هر بخش دیگر متصل شوید.",
            overviewEn = "Home is your central command console. Chat directly with the AI assistant, search or copy replies, archive conversations to your Knowledge Vault, and jump straight into any workspace.",
            highlightsFa = listOf(
                "ذخیره خودکار تاریخچه گفتگو با امکان پاک‌سازی یا آرشیو مستقیم در خزانه",
                "ابزارهای سریع روی هر پیام: کپی، اشتراک‌گذاری و ذخیره به عنوان یادداشت",
                "مسیریابی هوشمند فرمان‌ها به تحلیل، پروژه، شورا یا پرامپت",
                "دسترسی سریع به دستیار صوتی و جستجوی سراسری از نوار بالا"
            ),
            highlightsEn = listOf(
                "Automatic conversation history with one-tap clear or Knowledge Vault archive",
                "Per-message actions: copy, share, and save directly as a structured note",
                "Smart routing of commands to analysis, tasks, council, or prompt studio",
                "Instant access to Voice Copilot and Global Spotlight Search from the top bar"
            ),
            bestForFa = "شروع سریع کارهای روزانه، پرسش‌وپاسخ فوری و صدور فرمان‌های ترکیبی.",
            bestForEn = "Fast daily Q&A, rapid ideation, and dispatching multi-step commands.",
            proTipFa = "از آیکون ذره‌بین در هدر بالا برای پیدا کردن آنی مهارت‌ها، یادداشت‌ها و پروژه‌ها استفاده کنید.",
            proTipEn = "Tap the top-bar search icon anytime to jump straight to any skill, note, or project.",
            keywords = listOf("خانه", "گفتگو", "چت", "دستیار", "home", "chat", "console", "nexus"),
            accentIndex = 0
        ),
        HelpFeatureGuideItem(
            id = "guide_artemis_agent",
            category = HelpGuideCategory.AUTOMATION,
            targetScreen = AppScreen.ARTEMIS_AGENT,
            titleFa = "ایجنت کنترل گوشی آرتمیس (Artemis)",
            titleEn = "Artemis Autonomous Phone Agent",
            taglineFa = "عامل خودکار کنترل سراسری گوشی و اپ‌های AI با درک ترکیبی صفحه + گیت تأیید کارهای حساس",
            taglineEn = "Autonomous OS & AI-app control with hybrid screen perception and sensitive-action approval gates",
            overviewFa = "آرتمیس موتور یکپارچه کنترل گوشی در DEVEN است که با ترکیب درخت دسترسی‌پذیری (Accessibility) و اسکرین‌شات زنده برای Gemini 4، اپ‌ها را باز می‌کند، تایپ می‌کند، کلیک و اسکرول انجام می‌دهد و تنها پیش از اقدامات حساس (پرداخت، حذف، ارسال پیام بیرونی، رمز عبور یا تنظیمات امنیتی) برای تأیید شما مکث می‌کند.",
            overviewEn = "Artemis is DEVEN's unified OS-control agent. Combining the live Accessibility UI tree with downscaled screenshots for Gemini 4, it navigates apps autonomously, pauses ONLY before sensitive actions (payments, deletes, external sends, passwords, security changes), and auto-promotes completed runs into reusable skills.",
            highlightsFa = listOf(
                "درک ترکیبی صفحه (درخت المان‌ها + اسکرین‌شات زنده در اندروید ۱۱+) و اجرای حلقه ReAct با Gemini 4",
                "اجرای خودکار برای کارهای عادی و توقف اجباری با گیت تأیید انسانی فقط برای اقدامات حساس",
                "اجرای مستقیم با دستور /artemis در کنسول اصلی و کنترل یکپارچه شورای ۹ اپ، استروئید و مهارت‌ها",
                "تبدیل خودکار یا تک‌لمسی مأموریت‌های موفق به مهارت قابل تکرار (SKILL.md) با پارامترهای پویا"
            ),
            highlightsEn = listOf(
                "Hybrid screen perception (indexed Accessibility UI tree + Android 11+ screenshot) with Gemini 4",
                "Autonomous normal actions with mandatory approval gate ONLY before sensitive OS/financial actions",
                "Direct /artemis console command plus unified backend for 9-App Council, Steroids, and Skills",
                "Auto-promotes or 1-tap compiles successful mission traces into parameterized SKILL.md blueprints"
            ),
            bestForFa = "کنترل خودکار اپ‌های گوشی و اپلیکیشن‌های هوش مصنوعی، استخراج پاسخ و ساخت مهارت از اجراهای واقعی.",
            bestForEn = "Autonomous phone & external AI-app automation with human-in-the-loop safety on sensitive steps.",
            proTipFa = "در کنسول اصلی کافی است بنویسید `/artemis <هدف شما>` تا آرتمیس بلافاصله مأموریت را اجرا و به‌عنوان مهارت ذخیره کند.",
            proTipEn = "Type `/artemis <your goal>` in the Nexus Console to launch Artemis immediately and auto-save the run as a skill.",
            keywords = listOf("آرتمیس", "کنترل گوشی", "ایجنت", "دسترسی‌پذیری", "اسکرین‌شات", "artemis", "agent", "phone", "accessibility", "react"),
            accentIndex = 1
        ),
        HelpFeatureGuideItem(
            id = "guide_roundtable",
            category = HelpGuideCategory.AI_COUNCIL,
            targetScreen = AppScreen.ROUNDTABLE_DASHBOARD,
            titleFa = "داشبورد میزگرد ۴ مرحله‌ای AI",
            titleEn = "4-Phase AI Roundtable Dashboard",
            taglineFa = "نمایش زنده و تعاملی هم‌اندیشی عامل‌های تخصصی در ۴ مرحله ساختاریافته",
            taglineEn = "Interactive live visualization of multi-agent deliberation across 4 phases",
            overviewFa = "در این داشبورد اختصاصی می‌توانید موضوعی مطرح کنید تا ۶ عامل تخصصی (معمار، امنیت، مهندس، استراتژیست، منتقد و جمع‌بندی‌کننده) دور یک میز دایره‌ای زنده در ۴ مرحله «پیشنهاد اولیه، نقد متقابل، حل اختلاف و اجماع نهایی» به تصمیم واحد برسند.",
            overviewEn = "Watch up to 6 specialist AI agents deliberate around an interactive circular table through Proposal, Cross-Critique, Resolution, and Final Consensus with live progress tracking.",
            highlightsFa = listOf(
                "نمودار دایره‌ای زنده با خطوط تعامل و نقد بین عامل‌ها و حلقه درصد اجماع",
                "نوار پیشرفت ۴ مرحله‌ای با وضعیت دقیق، درصد پیشرفت و زمان اجرای هر مرحله",
                "کنترل کامل جلسه: شروع، توقف، ادامه، اجرای گام‌به‌گام و تلاش مجدد در خطا",
                "فیلتر کردن دیدگاه‌ها با لمس هر عامل و ذخیره اجماع در خزانه یا تسک پروژه"
            ),
            highlightsEn = listOf(
                "Live circular roundtable canvas with directional critique arcs and consensus ring",
                "4-phase stepper showing status badges, progress percentage, and timing per phase",
                "Full controls: Start, Pause, Resume, Step next phase, Reset, and Retry on error",
                "Tap any seated agent to filter arguments and export consensus to Vault or Tasks"
            ),
            bestForFa = "تصمیم‌گیری‌های معماری حساس، بررسی ریسک محصول و سنجش دیدگاه‌های متضاد قبل از اجرا.",
            bestForEn = "High-stakes architecture choices, risk reviews, and weighing competing trade-offs.",
            proTipFa = "از دکمه «گام بعدی» استفاده کنید تا بعد از مرحله نقد متقابل مکث کنید و ریز نقدها را بخوانید.",
            proTipEn = "Use the Step button to pause right after Cross-Critique and inspect peer challenges first.",
            keywords = listOf("میزگرد", "۴ مرحله", "اجماع", "نقد متقابل", "roundtable", "consensus", "debate", "4-phase"),
            accentIndex = 0
        ),
        HelpFeatureGuideItem(
            id = "guide_ai_council",
            category = HelpGuideCategory.AI_COUNCIL,
            targetScreen = AppScreen.AI_COUNCIL,
            titleFa = "شورای ۹ هوش مصنوعی",
            titleEn = "9-App AI Council",
            taglineFa = "هماهنگی و مقایسه پاسخ چندین مدل و اپلیکیشن هوش مصنوعی در یک جمع‌بندی واحد",
            taglineEn = "Orchestrate and synthesize responses across multiple AI models and apps",
            overviewFa = "شورای هوش مصنوعی به شما اجازه می‌دهد یک پرسش را بین چندین مدل و اپ هوش مصنوعی (مانند Gemini، Claude، ChatGPT و DeepSeek) توزیع کنید، پاسخ‌ها را مقایسه کنید و قطعنامه نهایی را به تسک پروژه یا یادداشت خزانه تبدیل کنید.",
            overviewEn = "Dispatch one topic across multiple AI apps and specialist roles, compare responses side by side, and turn the unified verdict into tasks, workflow nodes, or reusable skills.",
            highlightsFa = listOf(
                "پشتیبانی از ۳ الگوی هم‌فکری: عمیق ۷ مرحله‌ای، سریع ۳ مرحله‌ای و مقایسه مستقیم",
                "مدیریت فهرست اپ‌های هوش مصنوعی فعال و کالیبراسیون انتخابگرها",
                "تبدیل یک‌لمسی نتیجه شورا به یادداشت خزانه، وظیفه پروژه یا مهارت جدید",
                "میانبر مستقیم به داشبورد میزگرد ۴ مرحله‌ای در بالای صفحه"
            ),
            highlightsEn = listOf(
                "3 deliberation modes: 7-Phase Deep, 3-Stage Rapid, and Direct Multi-App Matrix",
                "Configure active AI apps and calibrate selectors cleanly",
                "One-tap conversion of verdicts into Vault notes, project tasks, or runnable skills",
                "Direct header shortcut into the 4-Phase AI Roundtable Dashboard"
            ),
            bestForFa = "مقایسه پاسخ چند هوش مصنوعی مختلف و دریافت خروجی تلفیقی بدون تکرار کپی‌پیست.",
            bestForEn = "Comparing multiple AI perspectives and producing one synthesized deliverable.",
            proTipFa = "از کارت میانبر بالای صفحه شورا برای ورود فوری به نمای گرافیکی میزگرد ۴ مرحله‌ای بهره ببرید.",
            proTipEn = "Tap the top banner inside AI Council to jump straight to the visual 4-Phase Roundtable.",
            keywords = listOf("شورا", "هم‌فکری", "چند مدل", "council", "multi-app", "verdict"),
            accentIndex = 2
        ),
        HelpFeatureGuideItem(
            id = "guide_skill_studio",
            category = HelpGuideCategory.AUTOMATION,
            targetScreen = AppScreen.SKILL_RECORDER,
            titleFa = "استودیو مهارت‌ها و زمان‌بندی",
            titleEn = "Skill Studio & Scheduler",
            taglineFa = "ضبط، ویرایش، زنجیره‌سازی و زمان‌بندی خودکار کارهای تکرارشونده",
            taglineEn = "Record, edit, chain, and schedule reusable multi-step skills",
            overviewFa = "کارهایی را که هر روز انجام می‌دهید به مهارت‌های استاندارد (SKILL.md) با پارامترهای پویا تبدیل کنید. می‌توانید مهارت‌ها را با صدا، متن یا تصویر بسازید، چند مهارت را به صورت زنجیره‌ای پشت هم اجرا کنید و اجرای زمان‌بندی‌شده تعریف کنید.",
            overviewEn = "Turn repeatable workflows into parameterized SKILL.md blueprints. Create skills from recording, natural language, or screenshots, chain them conditionally, and schedule automated runs.",
            highlightsFa = listOf(
                "ضبط گام‌به‌گام اقدامات یا تولید خودکار ساختار مهارت با Gemini",
                "پشتیبانی از پارامترهای پویا مانند {{topic}} برای استفاده مجدد",
                "زنجیره‌سازی چند مهارت با شرط‌های اجرا و لاگ مرحله‌به‌مرحله",
                "زمان‌بندی خودکار پس‌زمینه و اشتراک‌گذاری فایل استاندارد مهارت"
            ),
            highlightsEn = listOf(
                "Step-by-step capture or AI-synthesized skill blueprints via Gemini",
                "Reusable template variables such as {{topic}} for flexible runs",
                "Conditional skill chaining with live per-node execution traces",
                "Background WorkManager scheduling and portable SKILL.md export"
            ),
            bestForFa = "خودکارسازی گزارش‌های روزانه، خلاصه‌سازی منظم و کارهای چندمرحله‌ای تکراری.",
            bestForEn = "Automating daily digests, recurring research flows, and repeatable routines.",
            proTipFa = "یک مهارت پرکاربرد را پین کنید تا با فرمان صوتی یا ویجت صفحه اصلی تنها با یک لمس اجرا شود.",
            proTipEn = "Pin your favorite skill to trigger it instantly via Voice Copilot or home shortcuts.",
            keywords = listOf("مهارت", "ضبط", "زنجیره", "زمان‌بندی", "skill", "recorder", "scheduler", "chain"),
            accentIndex = 1
        ),
        HelpFeatureGuideItem(
            id = "guide_steroids",
            category = HelpGuideCategory.AUTOMATION,
            targetScreen = AppScreen.MOBILE_AI_ON_STEROIDS,
            titleFa = "استروئید هوشمند (اتصال اپ‌ها)",
            titleEn = "Steroids AI (App Connect)",
            taglineFa = "هماهنگ‌سازی و پل ارتباطی هوشمند بین اپلیکیشن‌های گوشی شما",
            taglineEn = "Coordinate and bridge multiple mobile AI apps toward one master goal",
            overviewFa = "بخش استروئید هدف کلان شما را به گام‌های اجرایی میان اپلیکیشن‌های هوش مصنوعی گوشی تقسیم می‌کند و با ریموت شناور، سناریوهای آماده و پل کلیپ‌بورد/اشتراک‌گذاری، جابه‌جایی بین اپ‌ها را بی‌دردسر می‌کند.",
            overviewEn = "Break a master goal into coordinated mobile app handoffs with floating quick controls, reusable scenarios, and smooth Intent/Share/Clipboard bridges across your installed AI tools.",
            highlightsFa = listOf(
                "تعریف هدف کلان و اجرای مرحله‌به‌مرحله سناریوهای چنداپلیکیشنی",
                "ریموت کنترل سریع برای جابه‌جایی و انتقال خروجی بین اپ‌ها",
                "همگام‌سازی خودکار نتایج استخراج‌شده با شورا و خزانه دانش",
                "پشتیبانی از حالت تقسیم صفحه (Split Screen) و پل امن بدون مجوز اضافه"
            ),
            highlightsEn = listOf(
                "Define a master goal and step through coordinated multi-app scenarios",
                "Floating quick-control strip for rapid handoffs and result capture",
                "Automatic bridging of extracted outputs into Council and Knowledge Vault",
                "Supports Split Screen and privacy-friendly Intent/Clipboard relays"
            ),
            bestForFa = "زمانی که می‌خواهید خروجی یک اپ هوش مصنوعی را سریع به اپ دوم و سپس به خزانه منتقل کنید.",
            bestForEn = "Piping outputs from one mobile AI app into another and archiving results cleanly.",
            proTipFa = "نتیجه هر نشست استروئید همراه با فایل پشتیبان ZIP فضای کار ذخیره و بازیابی می‌شود.",
            proTipEn = "Your active Steroids master goal is automatically preserved in full ZIP workspace backups.",
            keywords = listOf("استروئید", "اتصال اپ", "موبایل", "steroids", "bridge", "apps"),
            accentIndex = 0
        ),
        HelpFeatureGuideItem(
            id = "guide_vault",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            targetScreen = AppScreen.OBSIDIAN_NOTEBOOK_VAULT,
            titleFa = "خزانه دانش و یادداشت (Obsidian)",
            titleEn = "Knowledge Vault & Obsidian",
            taglineFa = "مدیریت یادداشت‌های Markdown، پیوندهای [[WikiLink]]، گراف دانش و پشتیبان کامل ZIP",
            taglineEn = "Markdown notes, [[WikiLink]] knowledge graph, NotebookLM bundles & ZIP backup",
            overviewFa = "خزانه دانش مغز دوم شما در DEVEN است. تمام یادداشت‌ها با فرمت استاندارد Markdown و پیوندهای دوطرفه ذخیره می‌شوند، جستجوی تمام‌متن SQLite FTS4 دارند و می‌توانید با یک لمس از کل فضای کار فایل پشتیبان `.zip` بگیرید یا بازیابی کنید.",
            overviewEn = "Your second brain inside DEVEN. Store Markdown notes with bidirectional [[WikiLinks]], run instant SQLite FTS4 full-text search, export NotebookLM study bundles, and create full portable ZIP backups.",
            highlightsFa = listOf(
                "ویرایشگر یادداشت با تشخیص زنده پیوندهای [[WikiLink]] و برچسب‌ها",
                "جستجوی فوق‌سریع تمام‌متن (FTS4) و نمایش گراف ارتباطی یادداشت‌ها",
                "پشتیبان‌گیری کامل ZIP (یادداشت، مهارت، گفتگو، پروژه، زنجیره و تنظیمات + SHA-256)",
                "خروجی فوری خلاصه Markdown و بسته‌های آماده برای مطالعه در NotebookLM"
            ),
            highlightsEn = listOf(
                "Markdown editor with live [[WikiLink]] extraction and tag organization",
                "Fast SQLite FTS4 full-text search and interactive knowledge graph view",
                "Lossless full-workspace ZIP backup & restore with SHA-256 verification",
                "One-tap Markdown summary sharing and NotebookLM source bundle export"
            ),
            bestForFa = "آرشیو منظم دانش پروژه، مستندسازی تصمیم‌ها و گرفتن پشتیبان امن و قابل حمل.",
            bestForEn = "Organizing project knowledge, linking ideas, and safeguarding all workspace data.",
            proTipFa = "قبل از تغییرات بزرگ یا تعویض گوشی، از بخش پشتیبان خزانه یک فایل ZIP کامل ذخیره کنید.",
            proTipEn = "Export a full workspace ZIP before major refactors or switching devices for instant restore.",
            keywords = listOf("خزانه", "یادداشت", "ابسیدین", "پشتیبان", "zip", "vault", "obsidian", "backup", "notes"),
            accentIndex = 5
        ),
        HelpFeatureGuideItem(
            id = "guide_projects",
            category = HelpGuideCategory.CORE,
            targetScreen = AppScreen.PROJECTS,
            titleFa = "پروژه‌ها و مدیریت وظایف",
            titleEn = "Projects & Task Workspace",
            taglineFa = "سازماندهی پروژه‌ها، وظایف اولویت‌دار، مسیر بحرانی و برآورد ریسک",
            taglineEn = "Organize projects, prioritized tasks, critical path & risk simulations",
            overviewFa = "برای هر پروژه کاری فضای جدا بسازید، وظایف را با اولویت ثبت کنید و پیشرفت کار را رصد کنید. خروجی‌های شورا، میزگرد ۴ مرحله‌ای و دستیار Gemini تنها با یک لمس به تسک‌های همین بخش تبدیل می‌شوند.",
            overviewEn = "Maintain dedicated workspaces per project with prioritized tasks, completion tracking, Critical Path analysis, and direct one-tap task creation from Roundtable, Council, or Gemini plans.",
            highlightsFa = listOf(
                "ساخت و جابه‌جایی سریع بین چندین پروژه مستقل با ذخیره ماندگار",
                "افزودن، تکمیل و حذف تسک‌ها همراه با نمایش تعداد کارهای باز در منو",
                "تحلیل مسیر بحرانی (CPM) و شبیه‌سازی ریسک زمان‌بندی پروژه",
                "دریافت مستقیم گام‌های اجرایی از اجماع میزگرد و شورا"
            ),
            highlightsEn = listOf(
                "Create and switch between multiple persistent project workspaces",
                "Add, complete, and manage tasks with live open-task badge in the drawer",
                "Critical Path Method (CPM) and Monte Carlo delivery risk simulation",
                "Direct task ingestion from Roundtable consensus and AI Council verdicts"
            ),
            bestForFa = "تبدیل ایده‌ها و تصمیم‌های هوش مصنوعی به فهرست کارهای قابل پیگیری.",
            bestForEn = "Turning AI plans and consensus verdicts into concrete, trackable deliverables.",
            proTipFa = "پروژه فعال در بالای منوی همبرگری نمایش داده می‌شود و تمام تسک‌های جدید به آن اضافه می‌شوند.",
            proTipEn = "Your active project appears at the top of the drawer and receives all newly promoted tasks.",
            keywords = listOf("پروژه", "تسک", "وظایف", "ریسک", "projects", "tasks", "cpm"),
            accentIndex = 3
        ),
        HelpFeatureGuideItem(
            id = "guide_prompt_mcp",
            category = HelpGuideCategory.AUTOMATION,
            targetScreen = AppScreen.PROMPT_MCP_STUDIO,
            titleFa = "استودیو پرامپت و پروتکل MCP",
            titleEn = "Prompt Forge & MCP Studio",
            taglineFa = "مهندسی پرامپت ۱۱ بخشی، مقایسه نسخه‌ها، فشرده‌سازی و ابزارهای MCP",
            taglineEn = "11-section prompt engineering, version diffs, compression & MCP tools",
            overviewFa = "در کارگاه پرامپت می‌توانید دستورات حرفه‌ای برای ایجنت‌های کدنویسی (مانند Claude Code و Cursor) کامپایل کنید، تاریخچه نسخه‌ها را با Diff مقایسه و بازیابی کنید و ابزارهای JSON-RPC پروتکل MCP را اجرا نمایید.",
            overviewEn = "Compile structured 11-section prompts tailored for coding agents, compare versions with live LCS diff, compress token budgets without losing locked rules, and invoke MCP tools.",
            highlightsFa = listOf(
                "قالب‌بندی تخصصی پرامپت برای ایجنت‌های مختلف کدنویسی و معماری",
                "مقایسه خط‌به‌خط تغییرات (Live Diff) و بازگشت به نسخه‌های قبلی پرامپت",
                "فشرده‌سازی هوشمند متن با حفظ قوانین قفل‌شده پروژه",
                "اجرای ابزارهای MCP و تست مستقیم خروجی JSON-RPC"
            ),
            highlightsEn = listOf(
                "Target-specific prompt compilation for coding and architecture agents",
                "Line-by-line Live Diff viewer and instant revision rollback",
                "Semantic compression that preserves locked architectural constraints",
                "Direct MCP tool invocation with structured JSON-RPC inspection"
            ),
            bestForFa = "نوشتن پرامپت‌های دقیق، قابل تکرار و استاندارد برای کارهای فنی و کدنویسی.",
            bestForEn = "Crafting precise, versioned, reusable prompts for engineering tasks.",
            proTipFa = "نتایج شورای هوش مصنوعی را می‌توانید با یک دکمه به پرامپت ۱۱ بخشی در این استودیو تبدیل کنید.",
            proTipEn = "Compile Council findings straight into an 11-section prompt with full provenance tracking.",
            keywords = listOf("پرامپت", "mcp", "کدنویسی", "فشرده‌سازی", "prompt", "forge", "diff"),
            accentIndex = 4
        ),
        HelpFeatureGuideItem(
            id = "guide_orchestration",
            category = HelpGuideCategory.AI_COUNCIL,
            targetScreen = AppScreen.ORCHESTRATION,
            titleFa = "پردازش موازی زنده",
            titleEn = "Live Parallel Orchestration",
            taglineFa = "پایش همزمان جریان‌های کاری چندین عامل تخصصی روی یک هدف",
            taglineEn = "Monitor parallel specialist agent streams running toward a unified output",
            overviewFa = "نمای پردازش موازی وضعیت لحظه‌ای جریان‌های کاری عامل‌های مختلف، مصرف توکن، تاخیر پاسخ و جمع‌بندی نهایی را به صورت شفاف در یک صفحه نمایش می‌دهد.",
            overviewEn = "Observe concurrent specialist execution streams, latency telemetry, token accounting, and live synthesis status from one telemetry view.",
            highlightsFa = listOf(
                "نمایش موازی وضعیت هر عامل و پیشرفت لحظه‌ای جریان‌ها",
                "آمار دقیق سرعت پاسخ، تعداد جریان‌های فعال و مصرف توکن",
                "کپی سریع جمع‌بندی نهایی پس از همگرایی جریان‌ها"
            ),
            highlightsEn = listOf(
                "Side-by-side status cards for every active specialist stream",
                "Live latency, active stream count, and token telemetry counters",
                "One-tap copy of the converged synthesis output"
            ),
            bestForFa = "نظارت بر کارهای پیچیده‌ای که به چند تخصص همزمان نیاز دارند.",
            bestForEn = "Tracking multi-faceted tasks executed across parallel specialists.",
            proTipFa = "برای هم‌اندیشی مرحله‌ای با نقد متقابل و کنترل توقف/گام، از «میزگرد ۴ مرحله‌ای AI» استفاده کنید.",
            proTipEn = "For interactive pause/step peer-critique visualization, pair this with the 4-Phase Roundtable.",
            keywords = listOf("پردازش موازی", "ارکستراسیون", "جریان", "orchestration", "streams", "parallel"),
            accentIndex = 0
        ),
        HelpFeatureGuideItem(
            id = "guide_workflows",
            category = HelpGuideCategory.AUTOMATION,
            targetScreen = AppScreen.WORKFLOWS,
            titleFa = "گردش‌کار خودکار و درگاه تایید",
            titleEn = "Automated Workflows & Gates",
            taglineFa = "طراحی گراف مرحله‌به‌مرحله همراه با شرط اجرا و تایید انسانی",
            taglineEn = "Design node-based workflows with conditional expressions & approval gates",
            overviewFa = "گره‌های اجرایی خود را بچینید، شرط‌های منطقی تعریف کنید، برای مراحل حساس درگاه تایید انسانی فعال کنید و گراف‌های موفق را به عنوان پیش‌تنظیم ذخیره نمایید.",
            overviewEn = "Assemble multi-node execution graphs, configure conditional rules, enforce human approval checkpoints before sensitive mutations, and save reusable graph presets.",
            highlightsFa = listOf(
                "افزودن و ویرایش گره‌های گردش‌کار با ارزیابی شرطی",
                "درگاه تایید انسانی (Human Gate) برای جلوگیری از اجرای ناخواسته",
                "ذخیره و بارگذاری پیش‌تنظیم‌های گراف و بازیابی خودکار خطای موقت"
            ),
            highlightsEn = listOf(
                "Add and edit workflow nodes with live condition evaluation",
                "Human-in-the-loop approval checkpoints for sensitive operations",
                "Save/load workflow presets with bounded retry recovery"
            ),
            bestForFa = "ساخت فرآیندهای چندمرحله‌ای که نیازمند کنترل کیفیت و تایید قبل از اقدام نهایی هستند.",
            bestForEn = "Building controlled pipelines that require explicit review gates.",
            proTipFa = "سیاست اجرا را می‌توانید روی «فقط برنامه‌ریزی» بگذارید تا پیش از اجرا، کل نقشه بررسی شود.",
            proTipEn = "Switch execution policy to Plan-Only whenever you want to audit steps before running.",
            keywords = listOf("گردش‌کار", "اتوماسیون", "تایید", "گراف", "workflows", "nodes", "approval"),
            accentIndex = 3
        ),
        HelpFeatureGuideItem(
            id = "guide_channels",
            category = HelpGuideCategory.AI_COUNCIL,
            targetScreen = AppScreen.CHANNELS,
            titleFa = "کانال‌های هم‌اندیشی محدود",
            titleEn = "Scoped Team Channels",
            taglineFa = "اتاق‌های موضوعی مجزا برای گفتگو و کنترل دسترسی عامل‌های بیرونی",
            taglineEn = "Topic-isolated rooms with scoped access tokens for external agents",
            overviewFa = "گفتگوهای معماری، امنیتی و اجرایی را در کانال‌های موضوعی جدا نگه دارید و در صورت نیاز توکن دسترسی محدود و قابل لغو برای عامل‌های خارجی صادر کنید.",
            overviewEn = "Keep architecture, security, and delivery discussions neatly isolated by channel, with revocable scoped tokens and deduplicated message posting.",
            highlightsFa = listOf(
                "تفکیک موضوعی مکالمات برای جلوگیری از شلوغی زمینه (Context)",
                "صدور و لغو آنی توکن محدود برای عامل‌های خارجی با پاک‌سازی خودکار لاگ‌ها",
                "جلوگیری از ثبت پیام تکراری با کلید یکتایی (Idempotency)"
            ),
            highlightsEn = listOf(
                "Topic-separated rooms to keep specialist context clean and focused",
                "Issue and revoke scoped tokens with automatic secret redaction in logs",
                "Idempotency keys prevent duplicate agent posts automatically"
            ),
            bestForFa = "جدا نگه داشتن بحث‌های تخصصی یک پروژه بزرگ بدون تداخل اطلاعات.",
            bestForEn = "Separating specialized project discussions without context pollution.",
            proTipFa = "هر زمان همکاری یک عامل خارجی تمام شد، توکن آن را با یک لمس لغو کنید.",
            proTipEn = "Revoke any scoped external agent token in one tap as soon as a task wraps up.",
            keywords = listOf("کانال", "اتاق", "توکن", "channels", "scoped", "rooms"),
            accentIndex = 2
        ),
        HelpFeatureGuideItem(
            id = "guide_memory",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            targetScreen = AppScreen.MEMORY,
            titleFa = "حافظه معنایی و تصمیم‌های قفل‌شده",
            titleEn = "Semantic Memory & Locked Decisions",
            taglineFa = "ثبت حقایق کلیدی، بودجه توکن و قفل کردن تصمیم‌های غیرقابل‌تغییر",
            taglineEn = "Store verified facts, control context budgets, and lock key decisions",
            overviewFa = "حافظه معنایی تصمیم‌ها و استانداردهای اصلی پروژه شما را حفظ می‌کند تا در تمام تحلیل‌های بعدی لحاظ شوند. با قفل کردن یک تصمیم، هیچ فشرده‌سازی یا بازنویسی خودکاری آن را حذف نمی‌کند.",
            overviewEn = "Preserve core facts and architectural rules across sessions. Lock critical decisions so context compression and subsequent runs always honor them.",
            highlightsFa = listOf(
                "قفل کردن تصمیم‌های حیاتی پروژه برای جلوگیری از تغییر ناخواسته",
                "تنظیم سقف بودجه توکن زمینه برای انتخاب هوشمند مرتبط‌ترین حافظه‌ها",
                "همگام‌سازی کنترل‌شده حافظه با یادداشت‌های خزانه Obsidian"
            ),
            highlightsEn = listOf(
                "Lock critical project decisions against accidental drift or overwrite",
                "Tune token budget caps for relevance-based context selection",
                "Guarded synchronization from memory items to Obsidian Vault notes"
            ),
            bestForFa = "نگهداری قوانین ثابت پروژه (مانند معماری، سبک کد یا الزامات امنیتی) در طول زمان.",
            bestForEn = "Enforcing persistent project rules, invariants, and verified knowledge.",
            proTipFa = "قوانین اصلی محصول خود را قفل کنید تا در خروجی‌های استودیو پرامپت همیشه حفظ شوند.",
            proTipEn = "Lock your non-negotiable constraints so Prompt Studio preserves them automatically.",
            keywords = listOf("حافظه", "تصمیم", "قفل", "memory", "semantic", "facts", "context"),
            accentIndex = 5
        ),
        HelpFeatureGuideItem(
            id = "guide_security_ops",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            targetScreen = AppScreen.SUBSYSTEMS,
            titleFa = "امنیت، سلامت و همگام‌سازی هسته",
            titleEn = "Security, Health & System Ops",
            taglineFa = "پایش سلامت زیرسیستم‌ها، ممیزی حریم خصوصی، رمزنگاری و خودترمیمی",
            taglineEn = "Subsystem diagnostics, privacy audits, encrypted snapshots & self-healing",
            overviewFa = "وضعیت سلامت کل سیستم‌عامل DEVEN را در یک نگاه ببینید، ممیزی خودکار پاک‌سازی کلیدهای حساس در لاگ‌ها را اجرا کنید، دیتابیس محلی را بهینه نمایید و در صورت نیاز به نقطه بازگشت امن برگردید.",
            overviewEn = "Inspect live subsystem health, run automated secret-redaction privacy audits, optimize SQLite WAL performance, and restore safe checkpoints whenever needed.",
            highlightsFa = listOf(
                "بررسی خودکار سلامت، پاک‌سازی رشته‌های حساس و تایید یکپارچگی SHA-256",
                "بهینه‌سازی پایگاه‌داده و حافظه کش برای پاسخ‌دهی سریع‌تر",
                "ثبت نقطه بازگشت سریع (Time-Travel Checkpoint) قبل از تغییرات حساس"
            ),
            highlightsEn = listOf(
                "Automated privacy audit, secret redaction, and SHA-256 integrity checks",
                "SQLite WAL & cache optimization for responsive performance",
                "Quick restore checkpoints for safe rollback before major changes"
            ),
            bestForFa = "اطمینان از پایداری برنامه، بررسی امنیت داده‌ها و نگهداری دوره‌ای فضای کار.",
            bestForEn = "Verifying system health, auditing privacy hygiene, and periodic maintenance.",
            proTipFa = "از دکمه «همگام‌سازی» در پایین منوی همبرگری یا نوار وضعیت بالا هم می‌توانید سریع وضعیت سیستم را ببینید.",
            proTipEn = "Tap the status pill in the top bar anytime to open the unified Health & Sync Center.",
            keywords = listOf("امنیت", "سلامت", "هسته", "ممیزی", "security", "health", "subsystems", "audit"),
            accentIndex = 4
        )
    )

    val quickWorkflows: List<HelpQuickWorkflowItem> = listOf(
        HelpQuickWorkflowItem(
            id = "wf_idea_to_consensus_tasks",
            category = HelpGuideCategory.AI_COUNCIL,
            titleFa = "از یک ایده خام تا تصمیم اجماعی و تسک پروژه",
            titleEn = "From Raw Idea to Consensus Verdict & Tasks",
            summaryFa = "ایده خود را در میزگرد ۴ مرحله‌ای به چالش بکشید و خروجی نهایی را مستقیم به تسک و یادداشت تبدیل کنید.",
            summaryEn = "Stress-test an idea across 4 roundtable phases and turn the verdict directly into Vault notes and tasks.",
            durationFa = "۲ دقیقه",
            durationEn = "2 min",
            stepsFa = listOf(
                "وارد «داشبورد میزگرد ۴ مرحله‌ای AI» شوید و موضوع یا سوال خود را بنویسید.",
                "عامل‌های مورد نظر (حداقل ۲ عامل) را انتخاب کرده و «شروع میزگرد» یا «گام بعدی» را بزنید.",
                "در مرحله نقد متقابل، روی هر عامل ضربه بزنید تا چالش‌ها و دیدگاه اختصاصی آن را ببینید.",
                "پس از رسیدن به اجماع نهایی، دکمه‌های «ذخیره خزانه» و «ثبت تسک» را لمس کنید."
            ),
            stepsEn = listOf(
                "Open the 4-Phase AI Roundtable Dashboard and type or pick a starter topic.",
                "Choose your participating agents (at least 2) and tap Start or Step.",
                "Tap any seated agent around the circle during Cross-Critique to inspect their challenges.",
                "Once Final Consensus completes, tap Vault and Tasks to commit the action plan."
            ),
            startScreen = AppScreen.ROUNDTABLE_DASHBOARD,
            ctaFa = "شروع در میزگرد ۴ مرحله‌ای",
            ctaEn = "Launch Roundtable",
            keywords = listOf("میزگرد", "اجماع", "تسک", "تصمیم", "roundtable", "consensus", "tasks"),
            accentIndex = 0
        ),
        HelpQuickWorkflowItem(
            id = "wf_record_and_schedule_skill",
            category = HelpGuideCategory.AUTOMATION,
            titleFa = "ضبط و زمان‌بندی یک مهارت تکرارشونده",
            titleEn = "Record, Chain & Schedule a Repeatable Skill",
            summaryFa = "کارهای روزمره تکراری را به یک مهارت قابل اجرا با پارامتر تبدیل کنید تا با یک لمس یا طبق برنامه اجرا شود.",
            summaryEn = "Turn a daily routine into a parameterized SKILL.md blueprint with optional scheduling.",
            durationFa = "۳ دقیقه",
            durationEn = "3 min",
            stepsFa = listOf(
                "وارد «استودیو مهارت‌ها» شوید و تب ضبط یا ساخت هوشمند با Gemini را انتخاب کنید.",
                "شرح کوتاه کار یا مراحل آن را ثبت کنید و در صورت نیاز پارامتر (مثل {{topic}}) بگذارید.",
                "مهارت را ذخیره کرده و یک بار اجرا کنید تا گزارش مرحله‌به‌مرحله آن تایید شود.",
                "در تب زمان‌بندی، برنامه اجرای خودکار یا زنجیره چند مهارت را فعال کنید."
            ),
            stepsEn = listOf(
                "Open Skill Studio and choose interactive recording or Gemini skill synthesis.",
                "Define your steps and optional runtime parameters like {{topic}}.",
                "Save and run the skill once to verify every step trace.",
                "Open the Scheduler or Chain tab to automate recurring runs."
            ),
            startScreen = AppScreen.SKILL_RECORDER,
            ctaFa = "ورود به استودیو مهارت‌ها",
            ctaEn = "Open Skill Studio",
            keywords = listOf("مهارت", "ضبط", "زمان‌بندی", "skill", "automate", "schedule"),
            accentIndex = 1
        ),
        HelpQuickWorkflowItem(
            id = "wf_full_zip_backup_restore",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            titleFa = "پشتیبان‌گیری کامل ZIP و بازیابی سریع",
            titleEn = "Full Workspace ZIP Backup & Instant Restore",
            summaryFa = "از تمام یادداشت‌ها، مهارت‌ها، تاریخچه گفتگو، پروژه‌ها، زنجیره‌ها و تنظیمات یک فایل ZIP امن و قابل حمل بسازید.",
            summaryEn = "Export notes, skills, chat history, projects, chains, and settings into one SHA-256 verified ZIP.",
            durationFa = "۱ دقیقه",
            durationEn = "1 min",
            stepsFa = listOf(
                "وارد «خزانه دانش» شوید یا روی نشانگر وضعیت در هدر بالا ضربه بزنید.",
                "گزینه «خروجی پشتیبان ZIP» را بزنید و محل ذخیره فایل را انتخاب کنید.",
                "برای اشتراک متنی سریع وضعیت فعلی، از دکمه «خروجی سریع» در منو یا خزانه استفاده کنید.",
                "برای بازیابی روی دستگاه جدید، همان فایل ZIP را از بخش «بازیابی پشتیبان» انتخاب نمایید."
            ),
            stepsEn = listOf(
                "Open Knowledge Vault or tap the status pill in the top header.",
                "Tap Export ZIP Backup and choose where to save the archive.",
                "For a quick shareable text digest, tap Quick Share in the drawer or Vault.",
                "To restore on another device, pick that ZIP file via Import / Restore."
            ),
            startScreen = AppScreen.OBSIDIAN_NOTEBOOK_VAULT,
            ctaFa = "رفتن به خزانه و پشتیبان",
            ctaEn = "Open Vault & Backup",
            keywords = listOf("پشتیبان", "zip", "بازیابی", "خزانه", "backup", "restore", "export"),
            accentIndex = 5
        ),
        HelpQuickWorkflowItem(
            id = "wf_council_to_prompt_forge",
            category = HelpGuideCategory.AI_COUNCIL,
            titleFa = "تبدیل نتیجه شورای هوش مصنوعی به پرامپت مهندسی‌شده",
            titleEn = "Compile AI Council Findings into an 11-Section Prompt",
            summaryFa = "ابتدا چند مدل را روی موضوع هم‌فکری دهید و سپس نتیجه مستند را به پرامپت آماده برای ابزارهای کدنویسی تبدیل کنید.",
            summaryEn = "Deliberate across multiple AI models and compile traceable findings into a coding-agent prompt.",
            durationFa = "۲ دقیقه",
            durationEn = "2 min",
            stepsFa = listOf(
                "در «شورای ۹ هوش مصنوعی» موضوع فنی را اجرا کرده و قطعنامه نهایی را بگیرید.",
                "وارد «استودیو پرامپت» شوید و گزینه کامپایل از نتایج شورا و حافظه را بزنید.",
                "هدف اجرا (مانند Claude Code یا Cursor) را انتخاب و در صورت نیاز متن را فشرده‌سازی کنید.",
                "پرامپت نهایی را کپی کرده یا به عنوان نسخه جدید ذخیره کنید."
            ),
            stepsEn = listOf(
                "Run your technical topic in 9-App AI Council to generate a unified verdict.",
                "Switch to Prompt Studio and compile from Council findings and locked memories.",
                "Select your target coding agent (Claude Code, Cursor, Gemini) and optionally compress.",
                "Copy the structured 11-section prompt or keep its revision snapshot."
            ),
            startScreen = AppScreen.PROMPT_MCP_STUDIO,
            ctaFa = "باز کردن استودیو پرامپت",
            ctaEn = "Open Prompt Studio",
            keywords = listOf("پرامپت", "شورا", "کدنویسی", "prompt", "council", "forge"),
            accentIndex = 4
        ),
        HelpQuickWorkflowItem(
            id = "wf_steroids_multi_app_bridge",
            category = HelpGuideCategory.AUTOMATION,
            titleFa = "اجرای هماهنگ هدف بین چند اپ هوش مصنوعی گوشی",
            titleEn = "Bridge Multiple Mobile AI Apps with Steroids",
            summaryFa = "یک هدف واحد تعریف کنید و با ریموت سریع، خروجی اپ‌های هوش مصنوعی گوشی را به هم وصل کنید.",
            summaryEn = "Set one master goal and relay prompts and outputs across installed mobile AI apps.",
            durationFa = "۲ دقیقه",
            durationEn = "2 min",
            stepsFa = listOf(
                "وارد بخش «استروئید هوشمند» شوید و هدف کلان خود را ثبت کنید.",
                "سناریوی پیشنهادی را اجرا کنید یا اپ‌های مورد نظر را انتخاب نمایید.",
                "از ریموت شناور برای انتقال سریع پرامپت و ثبت پاسخ در فضای کار استفاده کنید.",
                "در پایان نتیجه جمع‌بندی‌شده را به خزانه دانش ارسال کنید."
            ),
            stepsEn = listOf(
                "Open Steroids AI and enter your master goal.",
                "Pick a ready scenario or choose your target installed AI apps.",
                "Use the quick remote controls to hand off prompts and capture outputs.",
                "Sync the finalized outcome straight to your Knowledge Vault."
            ),
            startScreen = AppScreen.MOBILE_AI_ON_STEROIDS,
            ctaFa = "شروع در استروئید AI",
            ctaEn = "Open Steroids AI",
            keywords = listOf("استروئید", "موبایل", "اپ", "steroids", "relay", "apps"),
            accentIndex = 0
        ),
        HelpQuickWorkflowItem(
            id = "wf_daily_chat_to_vault",
            category = HelpGuideCategory.CORE,
            titleFa = "گفتگوی روزانه، جستجو و آرشیو در خزانه دانش",
            titleEn = "Daily Assistant Chat to Structured Vault Archive",
            summaryFa = "در صفحه خانه پاسخ بگیرید، بهترین بخش‌ها را جستجو یا کپی کنید و با یک لمس در خزانه بایگانی نمایید.",
            summaryEn = "Chat on Home, filter past answers, and archive important threads to your Vault in one tap.",
            durationFa = "۱ دقیقه",
            durationEn = "1 min",
            stepsFa = listOf(
                "در صفحه «خانه» پرسش یا دستور خود را بنویسید یا با دکمه میکروفون صوتی بگویید.",
                "برای پیدا کردن پیام‌های قدیمی‌تر، آیکون جستجوی داخل گفتگو را فعال کنید.",
                "روی دکمه ذخیره در خزانه کنار پیام یا هدر گفتگو بزنید تا به یادداشت Markdown تبدیل شود."
            ),
            stepsEn = listOf(
                "Ask your question on Home via text or tap the top-bar Voice Copilot button.",
                "Use in-chat search to quickly locate any earlier decision or reply.",
                "Tap Archive to Vault to convert important messages into linked Markdown notes."
            ),
            startScreen = AppScreen.NEXUS_CONSOLE,
            ctaFa = "رفتن به صفحه خانه",
            ctaEn = "Go to Home",
            keywords = listOf("خانه", "گفتگو", "آرشیو", "خزانه", "home", "chat", "archive"),
            accentIndex = 2
        )
    )

    val faqItems: List<HelpFaqItem> = listOf(
        HelpFaqItem(
            id = "faq_where_data_stored",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            questionFa = "اطلاعات، گفتگوها و یادداشت‌های من کجا ذخیره می‌شوند؟",
            questionEn = "Where are my chats, notes, skills, and projects stored?",
            answerFa = "تمام یادداشت‌های خزانه، مهارت‌های ضبط‌شده، تاریخچه گفتگوی صفحه خانه، پروژه‌ها، زنجیره‌ها و تنظیمات به صورت خودکار و محلی روی دستگاه ذخیره می‌شوند. در صورت ورود با حساب Google در مرکز وضعیت، امکان همگام‌سازی ابری نیز فعال می‌شود و هر زمان می‌توانید نسخه کامل ZIP روی دستگاه خودتان بگیرید.",
            answerEn = "Your Vault notes, recorded skills, Home chat history, projects, skill chains, and preferences are persisted locally on your device automatically. Signing in via Google in the Status Center enables cloud sync, and you can export a portable full-workspace ZIP backup anytime.",
            relatedScreen = AppScreen.OBSIDIAN_NOTEBOOK_VAULT,
            relatedActionFa = "مدیریت خزانه و پشتیبان",
            relatedActionEn = "Open Vault & Backup",
            keywords = listOf("ذخیره", "داده", "پشتیبان", "ابر", "storage", "backup", "cloud", "local")
        ),
        HelpFaqItem(
            id = "faq_roundtable_vs_council",
            category = HelpGuideCategory.AI_COUNCIL,
            questionFa = "تفاوت «میزگرد ۴ مرحله‌ای AI» با «شورای ۹ هوش مصنوعی» چیست؟",
            questionEn = "What is the difference between 4-Phase AI Roundtable and 9-App AI Council?",
            answerFa = "«میزگرد ۴ مرحله‌ای AI» یک داشبورد بصری و تعاملی است که هم‌اندیشی عامل‌های تخصصی را به صورت زنده در ۴ گام مشخص (پیشنهاد، نقد متقابل، حل اختلاف و اجماع نهایی) با امکان توقف، ادامه، اجرای تک‌مرحله‌ای و فیلتر کردن هر عامل نمایش می‌دهد. در مقابل، «شورای ۹ هوش مصنوعی» روی مدیریت و مقایسه چندین اپلیکیشن هوش مصنوعی نصب‌شده و الگوهای ۷ مرحله‌ای یا مقایسه مستقیم تمرکز دارد.",
            answerEn = "The 4-Phase AI Roundtable is a visual interactive dashboard where specialist agents deliberate step by step through Proposal, Cross-Critique, Resolution, and Final Consensus with Pause, Step, and per-agent filtering. The 9-App AI Council focuses on multi-app orchestration across installed AI apps and 7-phase or direct comparison workflows.",
            relatedScreen = AppScreen.ROUNDTABLE_DASHBOARD,
            relatedActionFa = "مشاهده میزگرد ۴ مرحله‌ای",
            relatedActionEn = "Open AI Roundtable",
            keywords = listOf("تفاوت", "میزگرد", "شورا", "roundtable", "council", "difference")
        ),
        HelpFaqItem(
            id = "faq_zip_backup_contents",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            questionFa = "فایل پشتیبان ZIP دقیقاً چه چیزهایی را ذخیره و بازیابی می‌کند؟",
            questionEn = "What exactly is included in a Full Workspace ZIP backup?",
            answerFa = "پشتیبان کامل نسخه جدید شامل تمام یادداشت‌های `.md` خزانه، مهارت‌های ضبط‌شده (`SKILL.md` و JSON)، تاریخچه گفتگوی کنسول، پروژه‌ها و تسک‌ها، زنجیره‌های مهارت، هدف فعال استروئید، تنظیمات زبان/تم و فایل تایید اصالت `SHA-256` است. همچنین با فایل‌های ZIP نسخه‌های قدیمی‌تر کاملاً سازگار است.",
            answerEn = "A full ZIP archive packages all Obsidian `.md` notes, recorded skills (`SKILL.md` + JSON), console chat history, projects and tasks, skill chains, active Steroids goal, theme/language preferences, and a SHA-256 integrity manifest. It also remains backward-compatible with older backups.",
            relatedScreen = AppScreen.OBSIDIAN_NOTEBOOK_VAULT,
            relatedActionFa = "باز کردن بخش پشتیبان",
            relatedActionEn = "Open Backup Tools",
            keywords = listOf("zip", "پشتیبان", "sha256", "بازیابی", "backup", "restore")
        ),
        HelpFaqItem(
            id = "faq_spotlight_search",
            category = HelpGuideCategory.CORE,
            questionFa = "چطور سریع‌ترین دسترسی را به هر یادداشت، مهارت یا بخش داشته باشم؟",
            questionEn = "How do I jump to any note, skill, project, or screen fastest?",
            answerFa = "آیکون جستجو (ذره‌بین) در نوار بالای برنامه را لمس کنید. جستجوی سراسری به صورت زنده همزمان در ۴ دسته واقعی (اقدامات سریع، مهارت‌های ضبط‌شده، یادداشت‌های خزانه و پروژه‌ها) به همراه فهرست همه بخش‌های برنامه جستجو می‌کند. همچنین داخل منوی همبرگری نیز کادر فیلتر سریع بخش‌ها قرار دارد.",
            answerEn = "Tap the magnifying glass icon in the top bar to open Global Spotlight Search. It searches live across Quick Actions, Recorded Skills, Vault Notes, Projects, and every app workspace. The Navigation Drawer also includes its own instant section filter.",
            relatedScreen = AppScreen.NEXUS_CONSOLE,
            relatedActionFa = "بازگشت به خانه",
            relatedActionEn = "Go to Home",
            keywords = listOf("جستجو", "سراسری", "میانبر", "spotlight", "search", "quick")
        ),
        HelpFaqItem(
            id = "faq_theme_language_pro",
            category = HelpGuideCategory.CORE,
            questionFa = "چطور زبان فارسی/انگلیسی، تم تیره/روشن یا حالت حرفه‌ای را تغییر دهم؟",
            questionEn = "How do I switch between Persian/English, Dark/Light theme, or Pro Mode?",
            answerFa = "منوی همبرگری (گوشه بالا) را باز کنید؛ سه دکمه سریع در بالای منو برای تغییر آنی تم (روشن/تیره)، زبان (فارسی/English) و حالت نمایش (ساده/پیشرفته) قرار دارد. دکمه تغییر تم در نوار بالای صفحه نیز همیشه در دسترس است و تمام انتخاب‌ها به صورت ماندگار ذخیره می‌شوند.",
            answerEn = "Open the Navigation Drawer to find the three quick tiles for Theme (Dark/Light), Language (Persian/English), and Mode (Simple/Pro). You can also toggle the theme directly from the top bar, and all preferences persist automatically.",
            keywords = listOf("زبان", "فارسی", "تم", "تیره", "روشن", "حرفه‌ای", "theme", "language", "pro")
        ),
        HelpFaqItem(
            id = "faq_roundtable_pause_retry",
            category = HelpGuideCategory.AI_COUNCIL,
            questionFa = "اگر وسط اجرای میزگرد ۴ مرحله‌ای اینترنت قطع شد یا خواستم مکث کنم چه می‌شود؟",
            questionEn = "What happens if I pause or encounter a network error mid-roundtable?",
            answerFa = "تمام مراحل تکمیل‌شده قبلی حفظ می‌شوند. اگر «توقف» بزنید، جلسه در وضعیت متوقف می‌ماند تا هر زمان خواستید ادامه دهید یا با «گام بعدی» فقط یک مرحله جلو بروید. در صورت خطای شبکه یا پایان زمان انتظار، پیام خطای واقعی همراه با دکمه «تلاش مجدد» نمایش داده می‌شود تا بدون از دست رفتن مراحل قبل همان مرحله دوباره اجرا شود.",
            answerEn = "Every previously completed phase is preserved. Tapping Pause holds the session so you can inspect outputs and Resume or Step later. If a network or timeout error occurs, an inline banner surfaces the exact error with a Retry button that re-runs only the failed phase.",
            relatedScreen = AppScreen.ROUNDTABLE_DASHBOARD,
            relatedActionFa = "رفتن به میزگرد ۴ مرحله‌ای",
            relatedActionEn = "Go to Roundtable",
            keywords = listOf("خطا", "توقف", "تلاش مجدد", "میزگرد", "pause", "retry", "error", "timeout")
        ),
        HelpFaqItem(
            id = "faq_privacy_secrets",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            questionFa = "امنیت کلیدها و داده‌های حساس در لاگ‌ها چطور حفظ می‌شود؟",
            questionEn = "How are sensitive tokens and secrets protected in logs?",
            answerFa = "موتور پاک‌سازی داخلی DEVEN به صورت خودکار الگوهای حساس (مانند توکن‌های Bearer، کلیدهای API و توکن‌های محدود کانال) را پیش از ثبت در لاگ‌ها یا رویدادهای پایش با برچسب امن جایگزین می‌کند. علاوه بر این، از بخش «امنیت و سلامت سیستم» می‌توانید هر زمان ممیزی حریم خصوصی را اجرا کنید.",
            answerEn = "DEVEN's built-in log sanitizer automatically redacts Bearer tokens, API key patterns, and scoped channel tokens before persisting logs or telemetry events. You can also trigger a full Privacy & Security Audit anytime from Security & Health.",
            relatedScreen = AppScreen.SUBSYSTEMS,
            relatedActionFa = "باز کردن امنیت و سلامت",
            relatedActionEn = "Open Security & Health",
            keywords = listOf("امنیت", "حریم خصوصی", "لاگ", "توکن", "privacy", "security", "redact", "secrets")
        ),
        HelpFaqItem(
            id = "faq_voice_copilot",
            category = HelpGuideCategory.CORE,
            questionFa = "دستیار صوتی چه فرمان‌هایی را می‌فهمد؟",
            questionEn = "What commands does the Voice Copilot understand?",
            answerFa = "با لمس آیکون میکروفون در هدر بالا یا پایین منوی همبرگری، می‌توانید فرمان‌های فارسی یا انگلیسی بدهید؛ از جمله اجرای یک مهارت ضبط‌شده با عبارت صوتی آن، ساخت یادداشت جدید، پرسش از دستیار یا باز کردن بخش‌های اصلی برنامه.",
            answerEn = "Tap the microphone icon in the top bar or drawer footer to speak in Persian or English—trigger pinned skills by their voice phrase, capture quick notes, ask the assistant, or navigate workspaces hands-free.",
            relatedScreen = AppScreen.SKILL_RECORDER,
            relatedActionFa = "تنظیم عبارت صوتی مهارت‌ها",
            relatedActionEn = "Configure Skill Triggers",
            keywords = listOf("صوتی", "میکروفون", "دستیار", "voice", "microphone", "speech")
        ),
        HelpFaqItem(
            id = "faq_minimum_agents",
            category = HelpGuideCategory.AI_COUNCIL,
            questionFa = "چرا در میزگرد ۴ مرحله‌ای نمی‌توان کمتر از ۲ عامل انتخاب کرد؟",
            questionEn = "Why does the 4-Phase Roundtable require at least 2 seated agents?",
            answerFa = "ماهیت مرحله دوم (نقد متقابل) و مرحله سوم (حل اختلاف) بر تعامل و به چالش کشیدن دیدگاه‌ها بین حداقل دو متخصص مختلف استوار است؛ بنابراین سیستم به صورت خودکار حداقل حضور ۲ عامل را تضمین می‌کند تا هم‌اندیشی واقعی شکل بگیرد.",
            answerEn = "Phase 2 (Cross-Critique) and Phase 3 (Resolution) depend on peer-to-peer critique and trade-off reconciliation between distinct perspectives, so the roundtable enforces a minimum of 2 active agents.",
            relatedScreen = AppScreen.ROUNDTABLE_DASHBOARD,
            relatedActionFa = "تنظیم عامل‌های میزگرد",
            relatedActionEn = "Configure Agents",
            keywords = listOf("عامل", "میزگرد", "حداقل", "agents", "minimum", "roundtable")
        ),
        HelpFaqItem(
            id = "faq_offline_mode",
            category = HelpGuideCategory.KNOWLEDGE_OPS,
            questionFa = "کدام بخش‌های برنامه بدون اینترنت (آفلاین) کار می‌کنند؟",
            questionEn = "Which features work fully offline?",
            answerFa = "مدیریت یادداشت‌های خزانه و جستجوی FTS4، مدیریت پروژه‌ها و وظایف، حافظه معنایی، مرور و ویرایش مهارت‌ها، پشتیبان‌گیری و بازیابی کامل ZIP، و همین صفحه جامع راهنما ۱۰۰٪ آفلاین کار می‌کنند. فقط فراخوانی مدل‌های ابری هوش مصنوعی (مانند Gemini و میزگرد زنده) و همگام‌سازی ابری به اتصال اینترنت نیاز دارند.",
            answerEn = "Knowledge Vault notes & FTS4 search, Projects & Tasks, Semantic Memory, Skill browsing/editing, Full ZIP backup & restore, and this entire Help Center work 100% offline. Only live cloud AI inference (Gemini / Roundtable) and cloud sync require internet connectivity.",
            keywords = listOf("آفلاین", "اینترنت", "offline", "internet", "local")
        )
    )

    fun filterFeatureGuides(
        query: String,
        category: HelpGuideCategory
    ): List<HelpFeatureGuideItem> {
        val q = query.trim()
        return featureGuides.filter { item ->
            val catMatch = category == HelpGuideCategory.ALL || item.category == category
            if (!catMatch) return@filter false
            if (q.isEmpty()) return@filter true
            item.titleFa.contains(q, ignoreCase = true) ||
                item.titleEn.contains(q, ignoreCase = true) ||
                item.taglineFa.contains(q, ignoreCase = true) ||
                item.taglineEn.contains(q, ignoreCase = true) ||
                item.overviewFa.contains(q, ignoreCase = true) ||
                item.overviewEn.contains(q, ignoreCase = true) ||
                item.highlightsFa.any { it.contains(q, ignoreCase = true) } ||
                item.highlightsEn.any { it.contains(q, ignoreCase = true) } ||
                item.keywords.any { it.contains(q, ignoreCase = true) }
        }
    }

    fun filterWorkflows(
        query: String,
        category: HelpGuideCategory
    ): List<HelpQuickWorkflowItem> {
        val q = query.trim()
        return quickWorkflows.filter { item ->
            val catMatch = category == HelpGuideCategory.ALL || item.category == category
            if (!catMatch) return@filter false
            if (q.isEmpty()) return@filter true
            item.titleFa.contains(q, ignoreCase = true) ||
                item.titleEn.contains(q, ignoreCase = true) ||
                item.summaryFa.contains(q, ignoreCase = true) ||
                item.summaryEn.contains(q, ignoreCase = true) ||
                item.stepsFa.any { it.contains(q, ignoreCase = true) } ||
                item.stepsEn.any { it.contains(q, ignoreCase = true) } ||
                item.keywords.any { it.contains(q, ignoreCase = true) }
        }
    }

    fun filterFaqs(
        query: String,
        category: HelpGuideCategory
    ): List<HelpFaqItem> {
        val q = query.trim()
        return faqItems.filter { item ->
            val catMatch = category == HelpGuideCategory.ALL || item.category == category
            if (!catMatch) return@filter false
            if (q.isEmpty()) return@filter true
            item.questionFa.contains(q, ignoreCase = true) ||
                item.questionEn.contains(q, ignoreCase = true) ||
                item.answerFa.contains(q, ignoreCase = true) ||
                item.answerEn.contains(q, ignoreCase = true) ||
                item.keywords.any { it.contains(q, ignoreCase = true) }
        }
    }
}
