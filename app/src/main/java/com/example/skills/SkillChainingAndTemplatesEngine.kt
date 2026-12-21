package com.example.skills

enum class SkillBranchCondition(
    val titleFa: String,
    val titleEn: String,
    val badge: String
) {
    ALWAYS("همیشه اجرا شود", "Always Execute", "ALWAYS"),
    IF_PREV_SUCCESS("اگر گام قبل موفق بود", "If Previous Succeeded", "IF OK"),
    IF_OUTPUT_CONTAINS("اگر خروجی شامل کلمه کلیدی بود", "If Output Contains Keyword", "IF MATCH"),
    IF_BATTERY_HEALTHY("اگر باتری گوشی مناسب بود (>۲۰٪)", "If Phone Battery Healthy (>20%)", "BATTERY OK"),
    FALLBACK_ON_FAIL("فقط هنگام خطای گام قبلی (Fallback)", "Fallback Only on Previous Fail", "FALLBACK")
}

enum class LiveNodeStatus(
    val labelFa: String,
    val labelEn: String
) {
    PENDING("در انتظار", "PENDING"),
    RUNNING("در حال اجرا", "RUNNING"),
    SUCCEEDED("موفق", "OK"),
    SKIPPED("رد شده (شرط)", "SKIPPED"),
    FAILED("خطا", "FAILED")
}

data class SkillChainNode(
    val id: String,
    val orderIndex: Int,
    val skillId: String,
    val branchCondition: SkillBranchCondition = SkillBranchCondition.IF_PREV_SUCCESS,
    val conditionKeyword: String = "",
    val paramMappingJson: String = ""
)

data class SkillChainWorkflow(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val descriptionFa: String,
    val descriptionEn: String,
    val nodes: List<SkillChainNode>,
    val runsCount: Int = 0,
    val lastExecutedAt: String = "—"
)

data class SkillChainNodeTrace(
    val nodeId: String,
    val skillId: String,
    val skillTitle: String,
    val branchCondition: SkillBranchCondition,
    val status: LiveNodeStatus,
    val outputSummary: String,
    val durationMs: Long
)

data class SkillChainExecutionReport(
    val runId: String,
    val chainId: String,
    val chainTitle: String,
    val traces: List<SkillChainNodeTrace>,
    val executedCount: Int,
    val skippedCount: Int,
    val finalOutput: String,
    val completedAt: String
)

data class SkillTemplatePreset(
    val id: String,
    val skill: RecordedSkill,
    val highlightBadge: String,
    val isVisionReady: Boolean = false
)

sealed interface VisionAnalysisUiState {
    data object Idle : VisionAnalysisUiState
    data class Loading(val label: String) : VisionAnalysisUiState
    data class Success(val resultText: String, val completedAt: String) : VisionAnalysisUiState
    data class Error(val message: String) : VisionAnalysisUiState
}

object SkillChainingAndTemplatesEngine {

    fun evaluateBranchCondition(
        condition: SkillBranchCondition,
        prevSucceeded: Boolean,
        prevOutput: String,
        conditionKeyword: String,
        batteryPercent: Int
    ): Boolean {
        return when (condition) {
            SkillBranchCondition.ALWAYS -> true
            SkillBranchCondition.IF_PREV_SUCCESS -> prevSucceeded
            SkillBranchCondition.IF_OUTPUT_CONTAINS -> {
                val kw = conditionKeyword.trim()
                prevSucceeded && (kw.isBlank() || prevOutput.contains(kw, ignoreCase = true))
            }
            SkillBranchCondition.IF_BATTERY_HEALTHY -> batteryPercent > 20
            SkillBranchCondition.FALLBACK_ON_FAIL -> !prevSucceeded
        }
    }

    fun buildStarterChains(): List<SkillChainWorkflow> = listOf(
        SkillChainWorkflow(
            id = "chain_split_audit_omni",
            titleFa = "زنجیره اتصال دوپنجره‌ای ← ممیزی هوشمند ← تمرکز گوشی",
            titleEn = "Chain: Split-Screen Relay -> Live Gemini Audit -> Phone Focus",
            descriptionFa = "ابتدا خروجی تحلیل از Claude/DeepSeek را جمع‌آوری کرده، در صورت موفقیت با Gemini/MCP ممیزی می‌کند و اگر خطایی رخ دهد به حالت تمرکز گوشی سوییچ می‌کند.",
            descriptionEn = "Runs Split-Screen app handoff, branches conditionally into Gemini/MCP audit on success, with Phone Focus fallback.",
            nodes = listOf(
                SkillChainNode(
                    id = "cn_1",
                    orderIndex = 1,
                    skillId = "skill_split_claude_deepseek",
                    branchCondition = SkillBranchCondition.ALWAYS
                ),
                SkillChainNode(
                    id = "cn_2",
                    orderIndex = 2,
                    skillId = "skill_gemini_council_mcp",
                    branchCondition = SkillBranchCondition.IF_PREV_SUCCESS
                ),
                SkillChainNode(
                    id = "cn_3",
                    orderIndex = 3,
                    skillId = "skill_phone_focus_control",
                    branchCondition = SkillBranchCondition.IF_BATTERY_HEALTHY
                )
            ),
            runsCount = 1,
            lastExecutedAt = "11:20:00"
        )
    )

    fun buildPresetTemplates(): List<SkillTemplatePreset> {
        val t1 = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = "tmpl_vision_ui_inspector",
                slug = "gemini-vision-screenshot-auditor",
                titleFa = "تحلیلگر اسکرین‌شات و باگ با Gemini 4 Vision",
                titleEn = "Gemini 4 Vision Screenshot & UI Auditor",
                descriptionFa = "تصویر انتخاب‌شده را با Gemini 4 Vision تحلیل کرده، خطاهای UI یا کد را استخراج و در خزانه Obsidian ذخیره می‌کند.",
                descriptionEn = "Inspects a picked screenshot with Gemini 4 Vision, extracts UI issues/text, and saves an Obsidian audit note.",
                category = SkillCategory.AI_WORKFLOW,
                voiceTriggerPhrase = "تحلیل اسکرین‌شات",
                sourceOrigin = "TEMPLATE_GALLERY",
                parameters = listOf(
                    SkillParameterSpec("focus_question", "سوال تحلیل تصویر", "Inspection Focus", "اشکالات UI، خطاها و اقدام بعدی را استخراج کن", true)
                ),
                steps = listOf(
                    RecordedSkillStep(
                        id = "tv1_s1",
                        orderIndex = 1,
                        actionType = SkillStepActionType.GEMINI_VISION_ANALYZE,
                        titleFa = "تحلیل تصویر با Gemini 4 Vision",
                        titleEn = "Analyze Image via Gemini 4 Vision",
                        targetAppOrControl = "gemini-4-vision",
                        payloadTemplate = "{{focus_question}}"
                    ),
                    RecordedSkillStep(
                        id = "tv1_s2",
                        orderIndex = 2,
                        actionType = SkillStepActionType.CLIPBOARD_SHARE_BRIDGE,
                        titleFa = "کپی خلاصه تحلیل تصویر روی کلیپ‌بورد",
                        titleEn = "Copy Vision Findings to Clipboard",
                        targetAppOrControl = "CLIPBOARD",
                        payloadTemplate = "{{prev_output}}"
                    ),
                    RecordedSkillStep(
                        id = "tv1_s3",
                        orderIndex = 3,
                        actionType = SkillStepActionType.OBSIDIAN_SAVE_NOTE,
                        titleFa = "ذخیره گزارش بصری در Obsidian",
                        titleEn = "Save Vision Report to Obsidian",
                        targetAppOrControl = "02_Recorded_Skills",
                        payloadTemplate = "Vision inspection for {{focus_question}}: {{prev_output}}"
                    )
                ),
                compiledSkillMarkdown = "",
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )

        val t2 = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = "tmpl_multi_ai_debate_bridge",
                slug = "multi-ai-claude-chatgpt-council-bridge",
                titleFa = "مناظره زنده Claude و ChatGPT + اجماع شورا",
                titleEn = "Claude vs ChatGPT Split-Screen + Council Debate",
                descriptionFa = "پرسش مشخصی را به کلود و چت‌جی‌پی‌تی در حالت دوپنجره‌ای می‌فرستد و سپس با موتور زنده Gemini نتیجه‌گیری نهایی می‌گیرد.",
                descriptionEn = "Stages a structured debate topic across Claude and ChatGPT Split-Screen and synthesizes consensus via Gemini 4.",
                category = SkillCategory.APP_CONNECT,
                voiceTriggerPhrase = "مناظره هوش مصنوعی",
                sourceOrigin = "TEMPLATE_GALLERY",
                parameters = listOf(
                    SkillParameterSpec("debate_topic", "موضوع مناظره", "Debate Topic", "بهینه‌سازی معماری Offline-First اندروید", true)
                ),
                steps = listOf(
                    RecordedSkillStep(
                        id = "tv2_s1",
                        orderIndex = 1,
                        actionType = SkillStepActionType.SPLIT_SCREEN_CONNECT,
                        titleFa = "باز کردن Claude در پنجره بالا",
                        titleEn = "Open Claude in Split-Screen",
                        targetAppOrControl = "com.anthropic.claude",
                        payloadTemplate = "Present 3 architectural arguments regarding {{debate_topic}}."
                    ),
                    RecordedSkillStep(
                        id = "tv2_s2",
                        orderIndex = 2,
                        actionType = SkillStepActionType.LAUNCH_APP_OR_DEEPLINK,
                        titleFa = "باز کردن ChatGPT برای دیدگاه مقابل",
                        titleEn = "Launch ChatGPT for Counter-Perspective",
                        targetAppOrControl = "com.openai.chatgpt",
                        payloadTemplate = "Red-team trade-offs regarding {{debate_topic}}."
                    ),
                    RecordedSkillStep(
                        id = "tv2_s3",
                        orderIndex = 3,
                        actionType = SkillStepActionType.GEMINI_AI_REASON,
                        titleFa = "داوری و جمع‌بندی نهایی با Gemini 4",
                        titleEn = "Synthesize Verdict with Live Gemini 4",
                        targetAppOrControl = "gemini-4-hydrogen",
                        payloadTemplate = "Issue a unified technical verdict on {{debate_topic}}."
                    )
                ),
                compiledSkillMarkdown = "",
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )

        val t3 = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = "tmpl_morning_comm_phone_prep",
                slug = "morning-focus-wifi-alarm-omni-prep",
                titleFa = "روتین صبحگاهی گوشی: Wi-Fi، آلارم و همگام‌سازی",
                titleEn = "Morning Phone Routine: Wi-Fi, Alarms & Sync",
                descriptionFa = "تنظیمات Wi-Fi، صفحه نمایش و آلارم گوشی را باز کرده و همگام‌سازی روزانه خزانه دانش را اجرا می‌کند.",
                descriptionEn = "Opens Wi-Fi, Display & Alarm controls cleanly and refreshes 10-subsystem Omni-Sync.",
                category = SkillCategory.PHONE_CONTROL,
                voiceTriggerPhrase = "روتین صبحگاهی",
                sourceOrigin = "TEMPLATE_GALLERY",
                parameters = listOf(
                    SkillParameterSpec("daily_priority", "اولویت امروز", "Today's Top Priority", "بازبینی اهداف پروژه DEVEN", true)
                ),
                steps = listOf(
                    RecordedSkillStep(
                        id = "tv3_s1",
                        orderIndex = 1,
                        actionType = SkillStepActionType.PHONE_SYSTEM_CONTROL,
                        titleFa = "بررسی اتصال Wi-Fi",
                        titleEn = "Open Wi-Fi Settings",
                        targetAppOrControl = PhoneSystemControlTarget.WIFI_SETTINGS.code,
                        payloadTemplate = "Check Wi-Fi connectivity"
                    ),
                    RecordedSkillStep(
                        id = "tv3_s2",
                        orderIndex = 2,
                        actionType = SkillStepActionType.PHONE_SYSTEM_CONTROL,
                        titleFa = "بررسی آلارم‌های روزانه",
                        titleEn = "Open Alarms & Clock",
                        targetAppOrControl = PhoneSystemControlTarget.ALARMS_CLOCK.code,
                        payloadTemplate = "Verify schedule alarms"
                    ),
                    RecordedSkillStep(
                        id = "tv3_s3",
                        orderIndex = 3,
                        actionType = SkillStepActionType.COUNCIL_OR_FORGE_SYNC,
                        titleFa = "همگام‌سازی ۱۰ زیرسیستم برای {{daily_priority}}",
                        titleEn = "Run Omni-Sync for {{daily_priority}}",
                        targetAppOrControl = "OMNI_SYNC_BUS",
                        payloadTemplate = "{{daily_priority}}"
                    )
                ),
                compiledSkillMarkdown = "",
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )

        val t4 = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = "tmpl_zero_trust_security_mcp",
                slug = "zero-trust-security-mcp-vault-audit",
                titleFa = "اسکن امنیتی Zero-Trust + ابزار MCP + تایید انسانی",
                titleEn = "Zero-Trust Security Scan + MCP + Approval Gate",
                descriptionFa = "فایل یا مسیر حساس را با MCP می‌خواند، توسط Gemini بررسی امنیتی می‌کند و پیش از ثبت گزارش درگه تایید انسانی باز می‌کند.",
                descriptionEn = "Reads workspace file via MCP, runs security review in Gemini, and requires human approval before saving Obsidian note.",
                category = SkillCategory.HYBRID_OMNI,
                voiceTriggerPhrase = "اسکن امنیتی مهارت",
                sourceOrigin = "TEMPLATE_GALLERY",
                parameters = listOf(
                    SkillParameterSpec("target_file", "فایل یا مسیر بررسی", "File / Path Target", "firestore.rules", true)
                ),
                steps = listOf(
                    RecordedSkillStep(
                        id = "tv4_s1",
                        orderIndex = 1,
                        actionType = SkillStepActionType.MCP_TOOL_CALL,
                        titleFa = "خواندن فایل با MCP",
                        titleEn = "Read Target via Local MCP",
                        targetAppOrControl = "fs.read_file",
                        payloadTemplate = "/workspace/{{target_file}}"
                    ),
                    RecordedSkillStep(
                        id = "tv4_s2",
                        orderIndex = 2,
                        actionType = SkillStepActionType.GEMINI_AI_REASON,
                        titleFa = "ارزیابی Zero-Trust با Gemini",
                        titleEn = "Run Zero-Trust Evaluation",
                        targetAppOrControl = "gemini-4-hydrogen",
                        payloadTemplate = "Audit {{target_file}} for zero-trust access control & injection safety."
                    ),
                    RecordedSkillStep(
                        id = "tv4_s3",
                        orderIndex = 3,
                        actionType = SkillStepActionType.WAIT_OR_APPROVAL_GATE,
                        titleFa = "درگاه تایید انسانی",
                        titleEn = "Human Approval Checkpoint",
                        targetAppOrControl = "ZERO_TRUST_GATE",
                        payloadTemplate = "Confirm security audit of {{target_file}}",
                        requiresApproval = true
                    )
                ),
                compiledSkillMarkdown = "",
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )

        return listOf(
            SkillTemplatePreset("preset_1", t1, "VISION AI", isVisionReady = true),
            SkillTemplatePreset("preset_2", t2, "APP CONNECT", isVisionReady = false),
            SkillTemplatePreset("preset_3", t3, "PHONE CTRL", isVisionReady = false),
            SkillTemplatePreset("preset_4", t4, "ZERO TRUST", isVisionReady = false)
        )
    }
}
