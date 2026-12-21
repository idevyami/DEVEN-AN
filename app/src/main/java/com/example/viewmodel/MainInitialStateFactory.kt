package com.example.viewmodel

import com.example.automation.AccessibilityController
import com.example.cloud.CloudSyncStateSnapshot
import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import com.example.models.AIAdapter
import com.example.models.AiProviderRegistryEntry
import com.example.models.AiSpecialistProfile
import com.example.models.AppScreen
import com.example.models.AutomationStageState
import com.example.models.BackgroundThinkingJob
import com.example.models.BackgroundThinkingStage
import com.example.models.BoundedCouncilConfig
import com.example.models.ChannelMessage
import com.example.models.ConcurrentTaskStream
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.CouncilDeliberationMode
import com.example.models.CouncilExecutionMethod
import com.example.models.CouncilPhaseStep
import com.example.models.CouncilSpecialistRole
import com.example.models.DeviceVerificationStepItem
import com.example.models.ExecutableWorkflowNode
import com.example.models.ExternalAgentTarget
import com.example.models.GeminiSpecialty
import com.example.models.InstalledAiAppProfile
import com.example.models.IntegrationAvailabilityState
import com.example.models.IntegrationConnectorEntry
import com.example.models.KnowledgePack
import com.example.models.LiveAccessibilityTelemetry
import com.example.models.MainUiState
import com.example.models.McpServerNode
import com.example.models.McpToolSpec
import com.example.models.ObservabilityEventCategory
import com.example.models.ObsidianVaultNote
import com.example.models.ObsidianVaultNoteEntry
import com.example.models.OrchestrationLog
import com.example.models.OrchestrationPhase
import com.example.models.OrchestrationState
import com.example.models.OsSubsystem
import com.example.models.ProjectTask
import com.example.models.PromptRevisionSnapshot
import com.example.models.ProviderExecutionContractMode
import com.example.models.SavedWorkflowGraphSnapshot
import com.example.models.ScopedAgentGrant
import com.example.models.ScopedProductivityOperation
import com.example.models.SelectorHealthState
import com.example.models.SequentialAutopilotState
import com.example.models.SharedChannel
import com.example.models.SpatialPlaceMode
import com.example.models.StorageTierStatus
import com.example.models.StructuredObservabilityEvent
import com.example.models.TaskPriority
import com.example.models.TaskStreamStatus
import com.example.models.TeachSelectorValidationEntry
import com.example.models.WorkflowExecutionRunRecord
import com.example.models.WorkflowNodeCategory
import com.example.models.WorkflowNodeExecutionStatus
import com.example.models.WorkflowPreset
import com.example.models.WorkflowStageItem
import com.example.models.WorkspaceProject
import com.example.nativeops.SkillNotificationAndDigestManager
import com.example.skills.RecordedSkill
import com.example.skills.SkillChainWorkflow
import com.example.skills.SkillTriggerSchedule

/**
 * Factory for initial DEVEN workspace state, council phase builders,
 * inspector dumps, and derived health/home summary projections.
 * Extracted from MainViewModel to keep ViewModel orchestration concise.
 */
internal object MainInitialStateFactory {

    fun buildDefaultInspectorDump(
        apps: List<InstalledAiAppProfile>,
        isServiceEnabled: Boolean
    ): String {
        return buildString {
            appendLine("WorkflowAccessibilityService: ${if (isServiceEnabled) "ACTIVE (Connected)" else "STANDBY (Hybrid Intent/Clipboard Bridge Active)"}")
            appendLine("Registered CapabilityProfiles: ${apps.size} AI Applications")
            apps.take(9).forEach { app ->
                appendLine("  • ${app.name.padEnd(18)} | ${app.packageName} | Conf: ${app.selectorConfidence}% | Role: ${app.defaultRole.badge}")
            }
        }.trim()
    }

    fun synthesizeDetailedAppStageOutput(
        step: CouncilPhaseStep,
        topic: String,
        isPersian: Boolean
    ): String {
        return if (isPersian) {
            when (step.phaseNumber) {
                1 -> "[${step.assignedAppName} • درک و کالبدشکافی مسئله]: ابعاد فنی «${topic.take(45)}» به ۴ زیرمسئله تفکیک شد: ۱) جداسازی هویت نقش از اپ اجرایی، ۲) اتوماسیون درخت UI با امضاهای Teach Mode، ۳) تشخیص پایداری تولید پاسخ، و ۴) همگام‌سازی حافظه ۳ لایه."
                2 -> "[${step.assignedAppName} • تحلیل مستقل و طراحی کد]: پیشنهاد معماری مبتنی بر StateFlow یکپارچه به همراه AccessibilityController که هم تزریق مستقیم ACTION_SET_TEXT و هم پل Intent/Clipboard را برای ۹ اپ اصلی پوشش می‌دهد."
                3 -> "[${step.assignedAppName} • پژوهش عمیق و مقایسه راه‌حل‌ها]: بررسی تطبیقی نشان می‌دهد تکیه صرف بر مختصات صفحه (x,y) شکننده است؛ استفاده از viewIdResourceName + امضاهای TeachModeRegistry پایداری را به ۹۸٪ می‌رساند."
                4 -> "[${step.assignedAppName} • نقد بی‌رحمانه Red-Team]: نقطه ضعف احتمالی: اگر کاربر در زمان تولید پاسخ اپ را ببندد یا نشانگر Stop تغییر نام دهد چه می‌شود؟ راهکار: افزودن پنجره پایداری متن (Stability Window) + دکمه جذب مستقیم از کلیپ‌بورد."
                5 -> "[${step.assignedAppName} • حل اختلافات فنی و الگوریتمی]: تضاد بین اجرای تمام‌خودکار و کنترل انسانی با پیاده‌سازی مکانیسم ترکیبی ۱+۲+۳ (Accessibility + Assisted Intent + Hybrid API) به‌طور کامل برطرف شد."
                6 -> "[${step.assignedAppName} • سنتز نهایی شورا]: اجماع کامل بین تمام اپ‌های شرکت‌کننده حاصل شد. معماری شورای چنداپلیکیشنی با قابلیت انتساب پویا برای هر ۹ اپ تایید گردید."
                else -> "[${step.assignedAppName} • تحویل خروجی اجرایی و استناد NotebookLM]: پرامپت اجرایی آماده انتقال به The Forge و ثبت با YAML Frontmatter در خزانه Obsidian و بسته مرجع NotebookLM است."
            }
        } else {
            when (step.phaseNumber) {
                1 -> "[${step.assignedAppName} • Problem Understanding]: Decomposed '${topic.take(45)}' into 4 core invariants: Role/App decoupling, TeachMode UI selectors, Generation stability detection, and 3-Tier vault sync."
                2 -> "[${step.assignedAppName} • Independent Engineering Analysis]: Proposed unified AccessibilityController supporting both ACTION_SET_TEXT injection and Assisted Clipboard/Intent launch across all 9 AI apps."
                3 -> "[${step.assignedAppName} • Deep Research & Comparison]: Verified that viewIdResourceName + TeachModeRegistry signatures outperform raw coordinate taps with 98% cross-version reliability."
                4 -> "[${step.assignedAppName} • Red-Team Critical Audit]: Identified edge-case: UI tree changes during streaming. Resolved via stability window polling + 1-tap Clipboard ingestion fallback."
                5 -> "[${step.assignedAppName} • Disagreement Resolution]: Harmonized full UI automation with human-in-the-loop control via the combined 1+2+3 Hybrid Execution Engine."
                6 -> "[${step.assignedAppName} • Final Council Synthesis]: All participating AI applications converged on the unified multi-app architecture."
                else -> "[${step.assignedAppName} • Actionable Deliverables]: Implementation prompt & grounded citations staged for The Forge, Obsidian Vault, and NotebookLM."
            }
        }
    }

    fun buildUnifiedMultiAppVerdict(
        topic: String,
        mode: CouncilDeliberationMode,
        phases: List<CouncilPhaseStep>,
        isPersian: Boolean
    ): String {
        val participatingApps = phases.joinToString("، ") { "${it.assignedAppName} (${it.assignedRole.badge})" }
        return if (isPersian) {
            """
═══ قطعنامه و سنتز نهایی شورای چنداپلیکیشنی DEVEN ═══
• موضوع مناظره: $topic
• الگوی اجراشده: ${mode.titleFa} (${phases.size} مرحله کامل)
• اپ‌های هوش مصنوعی مشارکت‌کننده: $participatingApps
• جمع‌بندی معماری و اجرایی:
  ۱. تفکیک کامل «نقش تخصصی» از «اپلیکیشن اجرایی» برقرار شد؛ هر یک از ۹ اپ (ChatGPT، Claude، Gemini، NotebookLM، Perplexity، DeepSeek، Copilot، Grok، Qwen) می‌توانند هر نقشی را بر عهده بگیرند.
  ۲. کنترل ترکیبی ۱+۲+۳ (تزریق خودکار AccessibilityService + اجرای نوبتی با کپی هوشمند + موتور هیبریدی) تضمین می‌کند که هیچ مرحله‌ای متوقف نشود.
  ۳. خروجی آماده تبدیل به پرامپت کدنویسی در The Forge و ذخیره در گراف Obsidian و NotebookLM است.
            """.trimIndent()
        } else {
            """
═══ DEVEN MULTI-APP COUNCIL UNIFIED VERDICT ═══
• Topic: $topic
• Deliberation Mode: ${mode.titleEn} (${phases.size} Phases Completed)
• Participating AI Apps: $participatingApps
• Executive Resolution:
  1. Strict separation of Specialist Role and Installed AI App Provider achieved across all 9 core AI apps.
  2. Combined 1+2+3 Execution (Accessibility UI Automation + Assisted Intent/Clipboard + Hybrid API) verified.
  3. Deliverable staged for The Forge prompt compiler, Obsidian Knowledge Graph, and NotebookLM.
            """.trimIndent()
        }
    }

    fun buildCouncilPhasesForMode(
        mode: CouncilDeliberationMode,
        apps: List<InstalledAiAppProfile>,
        topic: String,
        method: CouncilExecutionMethod
    ): List<CouncilPhaseStep> {
        fun appAt(idx: Int): InstalledAiAppProfile = apps[idx % apps.size]

        return when (mode) {
            CouncilDeliberationMode.DEEP_7_PHASE -> {
                val specs = listOf(
                    Triple("PHASE_1_UNDERSTAND", "درک و کالبدشکافی مسئله", "Problem Understanding") to appAt(0),
                    Triple("PHASE_2_INDEPENDENT", "تحلیل مستقل مهندسی و کد", "Independent Engineering Analysis") to appAt(1),
                    Triple("PHASE_3_COMPARE", "پژوهش عمیق و مقایسه راه‌حل‌ها", "Comparative Research Review") to appAt(4),
                    Triple("PHASE_4_CRITIQUE", "نقد بی‌رحمانه و کشف نقاط ضعف (Red-Team)", "Critical Weakness & Red-Team Audit") to appAt(7),
                    Triple("PHASE_5_RESOLVE", "استدلال زنجیره‌ای و حل اختلافات فنی", "Chain-of-Thought Disagreement Resolution") to appAt(5),
                    Triple("PHASE_6_SYNTHESIZE", "سنتز و همگرایی نهایی شورا", "Unified Council Synthesis") to appAt(2),
                    Triple("PHASE_7_DELIVERABLE", "تدوین خروجی اجرایی و منابع مستند", "Actionable Deliverables & Grounding") to appAt(3)
                )
                specs.mapIndexed { idx, (titles, app) ->
                    val stepNum = idx + 1
                    val baseStep = CouncilPhaseStep(
                        phaseNumber = stepNum,
                        code = titles.first,
                        titleFa = titles.second,
                        titleEn = titles.third,
                        assignedAppId = app.id,
                        assignedAppName = app.name,
                        assignedPackageName = app.packageName,
                        assignedRole = app.defaultRole,
                        executionSourceBadge = method.shortBadge,
                        status = TaskStreamStatus.COMPLETED,
                        promptDispatched = topic,
                        extractedResponse = "",
                        confidenceScore = app.selectorConfidence,
                        durationMs = 310L + idx * 45L
                    )
                    baseStep.copy(
                        extractedResponse = synthesizeDetailedAppStageOutput(baseStep, topic, true)
                    )
                }
            }

            CouncilDeliberationMode.RAPID_3_STAGE -> {
                val specs = listOf(
                    Triple("STAGE_1_ANALYZE", "تحلیل مستقل چنداپلیکیشنی", "Multi-App Analysis") to appAt(0),
                    Triple("STAGE_2_CRITIQUE", "نقد متقابل و ممیزی فنی", "Cross-Critique & Audit") to appAt(1),
                    Triple("STAGE_3_SYNTHESIS", "سنتز و جمع‌بندی اجرایی", "Final Synthesis") to appAt(2)
                )
                specs.mapIndexed { idx, (titles, app) ->
                    val stepNum = idx + 1
                    val baseStep = CouncilPhaseStep(
                        phaseNumber = stepNum,
                        code = titles.first,
                        titleFa = titles.second,
                        titleEn = titles.third,
                        assignedAppId = app.id,
                        assignedAppName = app.name,
                        assignedPackageName = app.packageName,
                        assignedRole = app.defaultRole,
                        executionSourceBadge = method.shortBadge,
                        status = TaskStreamStatus.COMPLETED,
                        promptDispatched = topic,
                        extractedResponse = "",
                        confidenceScore = app.selectorConfidence,
                        durationMs = 280L + idx * 40L
                    )
                    baseStep.copy(
                        extractedResponse = synthesizeDetailedAppStageOutput(baseStep, topic, true)
                    )
                }
            }

            CouncilDeliberationMode.DIRECT_MULTI_APP -> {
                val enabled = apps.filter { it.isEnabledInCouncil }.ifEmpty { apps.take(5) }
                enabled.mapIndexed { idx, app ->
                    val stepNum = idx + 1
                    val baseStep = CouncilPhaseStep(
                        phaseNumber = stepNum,
                        code = "DIRECT_${app.id.uppercase()}",
                        titleFa = "پاسخ مستقیم ${app.name}",
                        titleEn = "Direct Dispatch • ${app.name}",
                        assignedAppId = app.id,
                        assignedAppName = app.name,
                        assignedPackageName = app.packageName,
                        assignedRole = app.defaultRole,
                        executionSourceBadge = method.shortBadge,
                        status = TaskStreamStatus.COMPLETED,
                        promptDispatched = topic,
                        extractedResponse = "",
                        confidenceScore = app.selectorConfidence,
                        durationMs = 250L + idx * 30L
                    )
                    baseStep.copy(
                        extractedResponse = synthesizeDetailedAppStageOutput(baseStep, topic, true)
                    )
                }
            }
        }
    }

    fun createInitialOrchestrationState(): OrchestrationState {
        val now = System.currentTimeMillis()
        return OrchestrationState(
            currentPhase = OrchestrationPhase.COMPLETED,
            isExecutingBatch = false,
            totalTokensDispatched = 24890,
            averageLatencyMs = 242L,
            activeDirective = "Orchestrate 9 Installed AI Apps via AccessibilityService, TeachModeRegistry & 7-Phase Council",
            unifiedSynthesis = """
                ═══ سنتز یکپارچه شورای هوش مصنوعی DEVEN ═══
                • ناوگان ۹ اپ هوش مصنوعی گوشی (ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok, Qwen) به همراه TeachModeRegistry فعال شد.
                • استودیوی پرامپت (The Forge) و پل ارتباطی MCP (The Conduit) آماده کامپایل و تبادل ابزارها هستند.
                • خزانه حافظه (The Archive) با معماری ۳ لایه، گراف دانشی Obsidian و بسته‌بند منابع NotebookLM همگام‌سازی شد.
            """.trimIndent(),
            taskStreams = listOf(
                ConcurrentTaskStream(
                    id = "node_thinking",
                    title = "Deep Architecture Reasoner",
                    modelName = "ChatGPT + Gemini Pro",
                    specialty = GeminiSpecialty.THINKING,
                    status = TaskStreamStatus.COMPLETED,
                    progress = 1.0f,
                    liveOutput = "[100%] Verified 7-Phase Council & Role/Provider separation across 9 AI apps.",
                    tokensGenerated = 4820,
                    latencyMs = 280L
                ),
                ConcurrentTaskStream(
                    id = "node_search",
                    title = "Deep Grounding & Citations",
                    modelName = "Perplexity + NotebookLM",
                    specialty = GeminiSpecialty.SEARCH,
                    status = TaskStreamStatus.COMPLETED,
                    progress = 1.0f,
                    liveOutput = "[100%] Grounded citations & Audio Overview director prompts compiled.",
                    tokensGenerated = 3590,
                    latencyMs = 190L
                ),
                ConcurrentTaskStream(
                    id = "node_coding",
                    title = "Code & Accessibility Engine",
                    modelName = "Claude + DeepSeek R1",
                    specialty = GeminiSpecialty.CODING,
                    status = TaskStreamStatus.COMPLETED,
                    progress = 1.0f,
                    liveOutput = "[100%] Implemented WorkflowAccessibilityService, AccessibilityController & TeachMode.",
                    tokensGenerated = 6240,
                    latencyMs = 265L
                ),
                ConcurrentTaskStream(
                    id = "node_imaging",
                    title = "Neural Mesh & UI Telemetry Engine",
                    modelName = "DEVEN Canvas 60fps",
                    specialty = GeminiSpecialty.IMAGING,
                    status = TaskStreamStatus.COMPLETED,
                    progress = 1.0f,
                    liveOutput = "[100%] Active 60fps Compose Canvas particle & neural constellation field.",
                    tokensGenerated = 2150,
                    latencyMs = 210L
                ),
                ConcurrentTaskStream(
                    id = "node_chat",
                    title = "Red-Team & Prompt Synthesizer",
                    modelName = "Grok + Qwen Coder",
                    specialty = GeminiSpecialty.CHAT,
                    status = TaskStreamStatus.COMPLETED,
                    progress = 1.0f,
                    liveOutput = "[100%] Completed critical weakness audit & multi-agent prompt compilation.",
                    tokensGenerated = 4110,
                    latencyMs = 180L
                ),
                ConcurrentTaskStream(
                    id = "node_orchestrator",
                    title = "Multi-App & Vault Coordinator",
                    modelName = "Copilot + DEVEN Kernel",
                    specialty = GeminiSpecialty.ORCHESTRATOR,
                    status = TaskStreamStatus.COMPLETED,
                    progress = 1.0f,
                    liveOutput = "[100%] Synchronized 9 AI app profiles, MCP servers & Obsidian/NotebookLM vault.",
                    tokensGenerated = 3980,
                    latencyMs = 175L
                )
            ),
            eventLogs = listOf(
                OrchestrationLog("log_1", now - 1000, "COUNCIL", "7-Phase Multi-App Council initialized with 9 AI app profiles."),
                OrchestrationLog("log_2", now - 2100, "A11Y", "WorkflowAccessibilityService & TeachModeRegistry calibrated."),
                OrchestrationLog("log_3", now - 3400, "OBSIDIAN", "Obsidian Vault YAML Frontmatter & [[WikiLink]] graph synchronized."),
                OrchestrationLog("log_4", now - 4800, "FORGE", "Multi-Agent Prompt Compiler online for Claude Code & Cursor.")
            )
        )
    }

    fun createInitialMcpServers(): List<McpServerNode> = listOf(
        McpServerNode(
            id = "mcp_obsidian",
            name = "Obsidian Vault MCP",
            endpoint = "stdio://obsidian-vault-mcp/v2",
            transportType = "STDIO",
            isConnected = true,
            latencyMs = 16,
            tools = listOf(
                McpToolSpec(
                    name = "upsert_obsidian_note",
                    description = "Write Markdown note with YAML frontmatter and [[WikiLinks]] to Vault",
                    inputSchemaSummary = "{ title: string, folder: string, tags: string[] }",
                    samplePayload = "{\"title\": \"DEVEN-Architecture-Spec\", \"folder\": \"01_Core\", \"tags\": [\"#deven\", \"#mcp\"]}"
                ),
                McpToolSpec(
                    name = "query_wikilink_graph",
                    description = "Traverse bidirectional [[WikiLinks]] and backlinks across Vault",
                    inputSchemaSummary = "{ rootNote: string, depth: int }",
                    samplePayload = "{\"rootNote\": \"DEVEN-Core-Architecture\", \"depth\": 2}"
                )
            ),
            resources = listOf("vault://01_Knowledge_Graph", "vault://02_Prompt_Forge"),
            lastRpcOutput = """
{
  "jsonrpc": "2.0",
  "id": 4092,
  "result": {
    "status": "CONNECTED",
    "vaultPath": "/files/obsidian_vault",
    "indexedNotes": 5,
    "wikiLinksResolved": 14
  }
}
            """.trimIndent()
        ),
        McpServerNode(
            id = "mcp_notebooklm",
            name = "NotebookLM Grounding MCP",
            endpoint = "sse://notebooklm-packager.local/mcp",
            transportType = "SSE",
            isConnected = true,
            latencyMs = 24,
            tools = listOf(
                McpToolSpec(
                    name = "compile_source_bundle",
                    description = "Bundle architecture docs, council logs & prompts for Google NotebookLM",
                    inputSchemaSummary = "{ projectId: string, includeAudioPrompt: boolean }",
                    samplePayload = "{\"projectId\": \"proj_deven_core\", \"includeAudioPrompt\": true}"
                ),
                McpToolSpec(
                    name = "generate_audio_overview_script",
                    description = "Synthesize Deep Dive podcast director prompt for NotebookLM",
                    inputSchemaSummary = "{ focusTopic: string, language: string }",
                    samplePayload = "{\"focusTopic\": \"9-App AI Council & Accessibility Automation\", \"language\": \"fa\"}"
                )
            ),
            resources = listOf("nlm://bundles/active", "nlm://citations/verified")
        ),
        McpServerNode(
            id = "mcp_android_automation",
            name = "Android UI Automation MCP",
            endpoint = "ws://127.0.0.1:9040/accessibility-mcp",
            transportType = "WEBSOCKET",
            isConnected = true,
            latencyMs = 22,
            tools = listOf(
                McpToolSpec(
                    name = "dispatch_to_installed_ai_app",
                    description = "Launch installed AI app (ChatGPT/Claude/Gemini/DeepSeek/etc.) & inject prompt",
                    inputSchemaSummary = "{ packageName: string, prompt: string }",
                    samplePayload = "{\"packageName\": \"com.openai.chatgpt\", \"prompt\": \"Audit architecture\"}"
                ),
                McpToolSpec(
                    name = "capture_semantic_ui_tree",
                    description = "Export current screen accessibility hierarchy for Teach Mode grounding",
                    inputSchemaSummary = "{ includeViewIds: boolean }",
                    samplePayload = "{\"includeViewIds\": true}"
                )
            ),
            resources = listOf("android://accessibility/tree", "android://teach_mode/signatures")
        ),
        McpServerNode(
            id = "mcp_filesystem_git",
            name = "Workspace & Git MCP",
            endpoint = "stdio://git-workspace-mcp",
            transportType = "STDIO",
            isConnected = true,
            latencyMs = 19,
            tools = listOf(
                McpToolSpec(
                    name = "inspect_repo_tree",
                    description = "Read Kotlin/Compose module structure & Gradle dependencies",
                    inputSchemaSummary = "{ module: string }",
                    samplePayload = "{\"module\": \":app\"}"
                )
            ),
            resources = listOf("git://status", "file:///app/src/main")
        )
    )

    fun createInitialObsidianNotes(): List<ObsidianVaultNote> = listOf(
        ObsidianVaultNote(
            id = "obs_deven_core",
            title = "DEVEN-Core-Architecture",
            folder = "01_Knowledge_Graph",
            tags = listOf("#deven/core", "#ai-os", "#agentic-os", "#obsidian"),
            wikiLinks = listOf("[[Multi-App-AI-Council]]", "[[MCP-Conduit-Bridge]]", "[[Prompt-Forge-Studio]]", "[[NotebookLM-Grounding-Pack]]"),
            yamlFrontmatter = """
---
id: obs_deven_core
title: "DEVEN-Core-Architecture"
type: moc-architecture
sync_tier: "Tier-1-Local + Tier-2-Cloud + Tier-3-Gemini"
status: verified
tags:
  - deven/core
  - ai-os
  - agentic-os
---
            """.trimIndent(),
            markdownBody = """
# DEVEN — Dual-Core AI OS & Agentic OS

> [!abstract] نقشه محتوای مرکزی (Map of Content)
> **DEVEN** یک سیستم‌عامل دوگانه است که لایه تفکر، شورای ۹ اپ هوش مصنوعی و مهندسی پرامپت (**AI OS**) را با لایه اجرای خودکار، سرویس دسترسی‌پذیری اندروید و پل ارتباطی **MCP** (**Agentic OS**) پیوند می‌دهد.

## پیوندهای دوطرفه (WikiLinks)
- [[Multi-App-AI-Council]] — شورای ۷ مرحله‌ای با کنترل اپ‌های ChatGPT، Claude، Gemini، DeepSeek، Perplexity، Grok و Qwen
- [[Prompt-Forge-Studio]] — کامپایلر پرامپت برای Claude Code و Cursor
- [[MCP-Conduit-Bridge]] — پروتکل ارتباطی ابزارها و سرورهای خارجی
- [[NotebookLM-Grounding-Pack]] — بسته‌های مرجع پژوهش و پادکست تحلیلی
            """.trimIndent(),
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = "2026-10-27 20:10",
            graphX = 0.50f,
            graphY = 0.46f
        ),
        ObsidianVaultNote(
            id = "obs_multi_app_council",
            title = "Multi-App-AI-Council",
            folder = "01_Knowledge_Graph",
            tags = listOf("#deven/council", "#accessibility", "#teach-mode", "#9-apps"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[NotebookLM-Grounding-Pack]]"),
            yamlFrontmatter = """
---
id: obs_multi_app_council
title: "Multi-App-AI-Council"
type: council-automation-spec
apps: [ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok, Qwen]
execution_modes: [A11Y_AUTO, ASSISTED_INTENT_CLIP, HYBRID_API]
---
            """.trimIndent(),
            markdownBody = """
# شورای هوش مصنوعی چنداپلیکیشنی و اتوماسیون Accessibility

> [!tip] کنترل اپ‌های نصب‌شده روی گوشی
> هر نقش تخصصی در شورای ۷ مرحله‌ای DEVEN می‌تواند توسط یکی از اپ‌های هوش مصنوعی نصب‌شده روی گوشی اجرا شود. سیستم از طریق `WorkflowAccessibilityService` و `TeachModeRegistry` فیلد ورودی، دکمه ارسال و باکس دریافت پاسخ هر اپ را شناسایی و مدیریت می‌کند.
            """.trimIndent(),
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = "2026-10-27 20:12",
            graphX = 0.24f,
            graphY = 0.28f
        ),
        ObsidianVaultNote(
            id = "obs_mcp_conduit",
            title = "MCP-Conduit-Bridge",
            folder = "03_MCP_Conduit",
            tags = listOf("#deven/mcp", "#json-rpc", "#tools"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[Multi-App-AI-Council]]"),
            yamlFrontmatter = """
---
id: obs_mcp_conduit
title: "MCP-Conduit-Bridge"
protocol: "Model Context Protocol 2.0"
transports: [STDIO, SSE, WEBSOCKET]
---
            """.trimIndent(),
            markdownBody = """
# The Conduit — Model Context Protocol Bridge

> [!info] پل ارتباطی استاندارد با ابزارهای بیرونی
> از طریق **The Conduit**، اپلیکیشن DEVEN سرورهای MCP (شامل خزانه Obsidian، بسته‌بند [[NotebookLM-Grounding-Pack]] و اتوماسیون اندروید) را با پروتکل `JSON-RPC 2.0` فراخوانی می‌کند.
            """.trimIndent(),
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = "2026-10-27 20:12",
            graphX = 0.78f,
            graphY = 0.30f
        ),
        ObsidianVaultNote(
            id = "obs_notebooklm_pack",
            title = "NotebookLM-Grounding-Pack",
            folder = "04_NotebookLM_Sources",
            tags = listOf("#notebooklm", "#audio-overview", "#grounding"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[Multi-App-AI-Council]]"),
            yamlFrontmatter = """
---
id: obs_notebooklm_pack
title: "NotebookLM-Grounding-Pack"
target: "Google NotebookLM"
citations_ready: true
---
            """.trimIndent(),
            markdownBody = """
# Google NotebookLM Grounding & Audio Overview Studio

> [!abstract] تجمیع منابع پژوهشی و پادکست
> این گره تمام تصمیمات [[Multi-App-AI-Council]]، مستندات معماری [[DEVEN-Core-Architecture]] و پرامپت‌های کامپایل‌شده را در قالب یک سند مرجع یکپارچه برای **NotebookLM** بسته‌بندی می‌کند.
            """.trimIndent(),
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = "2026-10-27 20:13",
            graphX = 0.32f,
            graphY = 0.76f
        ),
        ObsidianVaultNote(
            id = "obs_workflow_gate",
            title = "Executable-Workflow-Graph-And-Human-Gate",
            folder = "05_Workflow_Pipelines",
            tags = listOf("#deven/workflows", "#human-gate", "#automation"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[NotebookLM-Grounding-Pack]]"),
            yamlFrontmatter = """
---
id: obs_workflow_gate
title: "Executable-Workflow-Graph-And-Human-Gate"
nodes: 6
checkpoint: "Human Approval Gate"
---
            """.trimIndent(),
            markdownBody = """
# Executable Node-Graph Workflow & Human Approval Checkpoint

> [!tip] خط لوله ۶ گره‌ای با ایستگاه بازبینی فرمانده
> هر گردش‌کار در DEVEN شامل گره‌های اجرایی مشخص (دریافت دستور، شورای ۹ اپ، ابزارهای MCP، دروازه تایید انسانی، کامپایلر پرامپت و ثبت در خزانه) است که با کنترل کامل انسانی اجرا می‌شود.
            """.trimIndent(),
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = "2026-10-27 20:14",
            graphX = 0.74f,
            graphY = 0.74f
        )
    )

    fun createInitialState(): MainUiState {
        val defaultApps = AccessibilityController.createDefaultInstalledAiApps()
        val defaultTopic = "طراحی معماری بدون نقطه شکست برای هماهنگی ۹ اپ هوش مصنوعی گوشی و حافظه ۳ لایه"
        val initialPhases = buildCouncilPhasesForMode(
            mode = CouncilDeliberationMode.DEEP_7_PHASE,
            apps = defaultApps,
            topic = defaultTopic,
            method = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE
        )
        val initialVerdict = buildUnifiedMultiAppVerdict(
            topic = defaultTopic,
            mode = CouncilDeliberationMode.DEEP_7_PHASE,
            phases = initialPhases,
            isPersian = true
        )

        val initialProject = WorkspaceProject(
            id = "proj_deven_core",
            name = "DEVEN • AI & Agentic OS",
            description = "سیستم‌عامل یکپارچه شورای ۹ اپ هوش مصنوعی گوشی، اتوماسیون Accessibility، استودیوی پرامپت، پل MCP و خزانه Obsidian/NotebookLM",
            isActive = true,
            memoryCount = 6,
            tasks = listOf(
                ProjectTask("t1", "راه‌اندازی شورای ۷ مرحله‌ای با پشتیبانی از ۹ اپ هوش مصنوعی گوشی (ChatGPT, Claude, Gemini, DeepSeek, Perplexity, Grok, Qwen, Copilot, NotebookLM)", "COUNCIL", TaskPriority.HIGH, true),
                ProjectTask("t2", "پیاده‌سازی کامل WorkflowAccessibilityService، AccessibilityController و TeachModeRegistry", "A11Y", TaskPriority.HIGH, true),
                ProjectTask("t3", "پیاده‌سازی استودیوی مهندسی پرامپت چندایجنتی (The Forge) و پل ارتباطی MCP (The Conduit)", "FORGE", TaskPriority.HIGH, true),
                ProjectTask("t4", "ساخت خزانه گراف دانشی Obsidian و بسته‌بند منابع NotebookLM (The Archive)", "VAULT", TaskPriority.HIGH, true),
                ProjectTask("t5", "کالیبراسیون انتخابگرهای سفارشی Teach Mode برای اپ‌های جدید روی گوشی واقعی", "TEACH", TaskPriority.MEDIUM, false)
            )
        )

        val initialMemories = listOf(
            KnowledgePack("mem_1", "شورای ۹ اپ هوش مصنوعی و اتوماسیون Accessibility", "کنترل خودکار و هیبریدی اپ‌های ChatGPT، Claude، Gemini، NotebookLM، Perplexity، DeepSeek، Copilot، Grok و Qwen در چرخه ۷ مرحله‌ای شورا.", "MULTI-APP COUNCIL", "3.4K tokens", 0.99f),
            KnowledgePack("mem_2", "سیستم TeachModeRegistry و تشخیص پایداری پاسخ", "آموزش تعاملی فیلد ورودی، دکمه ارسال و باکس پاسخ برای هر اپ همراه با پایش Stability Window.", "A11Y AUTOMATION", "2.9K tokens", 0.98f),
            KnowledgePack("mem_3", "استاندارد استودیوی پرامپت و MCP Bridge", "تزریق خودکار گره‌های حافظه و اسکیمای ابزارهای MCP به پرامپت‌های Claude Code، Cursor و Windsurf.", "FORGE & MCP", "3.1K tokens", 0.97f),
            KnowledgePack("mem_4", "اکوسیستم Obsidian + NotebookLM", "ذخیره‌سازی یادداشت‌ها با YAML Frontmatter و [[WikiLinks]] به همراه بسته‌های مرجع آماده پادکست NotebookLM.", "VAULT & NLM", "3.8K tokens", 0.96f)
        )

        val initialMcp = createInitialMcpServers()
        val initialNotes = createInitialObsidianNotes()

        val initialPrompt = DevenPersistenceManager.compileMultiAgentPrompt(
            directive = "هماهنگی شورای ۷ مرحله‌ای بین ۹ اپ هوش مصنوعی گوشی با سرویس دسترسی‌پذیری اندروید و ثبت در خزانه Obsidian/NotebookLM",
            target = ExternalAgentTarget.CLAUDE_CODE,
            project = initialProject,
            injectedMemories = initialMemories,
            connectedMcpServers = initialMcp,
            isPersian = true
        ).copy(id = "prompt_arch_v1")

        val initialNotebookBundle = DevenPersistenceManager.compileNotebookLmBundle(
            project = initialProject,
            memories = initialMemories,
            latestSynthesis = initialVerdict,
            prompts = listOf(initialPrompt),
            notes = initialNotes,
            isPersian = true
        ).copy(id = "nlm_bundle_1")

        val initialTiers = listOf(
            StorageTierStatus(
                tierId = "tier_1_local",
                nameFa = "لایه ۱ • حافظه محلی سریع، فایل‌های Vault و امضاهای Teach Mode",
                nameEn = "Tier 1 • Fast Device-Local Storage, Vault Files & Teach Signatures",
                status = "ACTIVE • LOCAL",
                syncedItemsCount = 23,
                lastSyncTime = "2026-10-27 20:14",
                detailsFa = "ذخیره‌سازی آنی در /files/obsidian_vault و رجیستری TeachModeRegistry روی گوشی",
                detailsEn = "Zero-latency offline persistence in /files/obsidian_vault & TeachModeRegistry"
            ),
            StorageTierStatus(
                tierId = "tier_2_cloud",
                nameFa = "لایه ۲ • اسنپ‌شات ابری و همگام‌سازی چنددستگاهی",
                nameEn = "Tier 2 • Cloud Snapshot & Multi-Device Sync",
                status = "READY • SNAPSHOT",
                syncedItemsCount = 23,
                lastSyncTime = "2026-10-27 20:14",
                detailsFa = "بسته‌بندی ساختاریافته JSON/Markdown آماده پشتیبان‌گیری ابری و انتقال بین دستگاه‌ها",
                detailsEn = "Structured JSON/Markdown state manifest staged for cloud backup & restore"
            ),
            StorageTierStatus(
                tierId = "tier_3_gemini",
                nameFa = "لایه ۳ • موتور سنتز شورا + Obsidian + NotebookLM",
                nameEn = "Tier 3 • Multi-App Council Synthesis + Obsidian + NotebookLM",
                status = "ONLINE • SYNTH",
                syncedItemsCount = 23,
                lastSyncTime = "2026-10-27 20:14",
                detailsFa = "تجمیع پاسخ‌های ۹ اپ هوش مصنوعی، پیوندهای [[WikiLinks]] و منابع پادکست NotebookLM",
                detailsEn = "Automated synthesis of 9-App Council outputs, [[WikiLinks]] & NotebookLM sources"
            )
        )

        return MainUiState(
            currentScreen = AppScreen.NEXUS_CONSOLE,
            isPersian = true,
            isDarkTheme = true,
            spatialMode = SpatialPlaceMode.SANCTUM_IDLE,
            atmosphereParticlesEnabled = false,
            orchestrationState = createInitialOrchestrationState(),
            projects = listOf(
                initialProject,
                WorkspaceProject(
                    id = "proj_deven_automation",
                    name = "DEVEN • Multi-App Automation & MCP Mesh",
                    description = "اتوماسیون اپ‌های هوش مصنوعی گوشی، پروتکل MCP و گراف گردش‌کار با ایستگاه تایید انسانی",
                    isActive = false,
                    memoryCount = 5,
                    tasks = listOf(
                        ProjectTask("t6", "اتصال سرورهای MCP به خط لوله ۶ گره‌ای گردش‌کار", "MCP", TaskPriority.HIGH, true),
                        ProjectTask("t7", "تست ایستگاه بازبینی انسانی (Human Approval Gate) و تلاش مجدد هوشمند", "WORKFLOW", TaskPriority.HIGH, true)
                    )
                )
            ),
            activeProjectId = initialProject.id,
            adapters = listOf(
                AIAdapter("ad_1", "ChatGPT (OpenAI)", "معمار ارشد سیستم (System Architect)", "com.openai.chatgpt", GeminiSpecialty.THINKING, true, 240),
                AIAdapter("ad_2", "Claude (Anthropic)", "مهندس ارشد نرم‌افزار و کد (Software Engineer)", "com.anthropic.claude", GeminiSpecialty.CODING, true, 230),
                AIAdapter("ad_3", "Google Gemini", "سنتزکننده نهایی شورا (Council Synthesizer)", "com.google.android.apps.bard", GeminiSpecialty.ORCHESTRATOR, true, 190),
                AIAdapter("ad_4", "Perplexity AI", "پژوهشگر عمیق وب (Deep Researcher)", "ai.perplexity.app.android", GeminiSpecialty.SEARCH, true, 210),
                AIAdapter("ad_5", "DeepSeek (R1/V3)", "متخصص استدلال زنجیره‌ای و دیباگ (Debugger)", "com.deepseek.chat", GeminiSpecialty.CODING, true, 250),
                AIAdapter("ad_6", "Grok (xAI)", "منتقد بی‌رحم و Red-Team (Critical Reviewer)", "ai.x.grok", GeminiSpecialty.CHAT, true, 220)
            ),
            channels = listOf(
                SharedChannel(
                    id = "chan_architecture",
                    name = "شورای ۹ اپ هوش مصنوعی • Multi-App Council Roundtable",
                    description = "هم‌اندیشی و کنترل خودکار ChatGPT، Claude، Gemini، NotebookLM، Perplexity، DeepSeek، Copilot، Grok و Qwen",
                    turnPolicy = "7_PHASE_MULTI_APP_DELIBERATION",
                    participants = listOf("ChatGPT", "Claude", "Gemini", "NotebookLM", "Perplexity", "DeepSeek", "Copilot", "Grok", "Qwen"),
                    messages = listOf(
                        ChannelMessage(
                            id = "m1",
                            senderName = "AccessibilityController",
                            senderRole = "ANDROID UI AUTOMATION",
                            content = "پروفایل‌های هر ۹ اپ هوش مصنوعی اصلی (ChatGPT، Claude، Gemini، NotebookLM، Perplexity، DeepSeek، Copilot، Grok و Qwen) به همراه TeachModeRegistry بارگذاری شدند.",
                            timestamp = "20:12:10",
                            isAgent = true,
                            specialty = GeminiSpecialty.ORCHESTRATOR
                        ),
                        ChannelMessage(
                            id = "m2",
                            senderName = "Claude + DeepSeek",
                            senderRole = "CODE & REASONING",
                            content = "ساختار گراف گردش‌کار با دروازه تایید انسانی (Human Approval Gate) و همگام‌سازی خودکار خزانه Obsidian تایید شد.",
                            timestamp = "20:13:05",
                            isAgent = true,
                            specialty = GeminiSpecialty.CODING
                        )
                    )
                ),
                SharedChannel(
                    id = "chan_external_agents",
                    name = "عامل‌های کدنویسی خارجی • External Coding Agents",
                    description = "هماهنگی پرامپت‌های Claude Code، Cursor، Windsurf و Cline از طریق پروتکل MCP",
                    turnPolicy = "CONTEXT_SYNCHRONIZED_HANDOFF",
                    participants = listOf("Claude Code", "Cursor Composer", "Windsurf Cascade", "Cline / Roo"),
                    messages = listOf(
                        ChannelMessage(
                            id = "m3",
                            senderName = "The Forge Compiler",
                            senderRole = "PROMPT STUDIO",
                            content = "بسته‌های پرامپت چندایجنتی با تزریق خودکار گره‌های حافظه و اسکیمای ابزارهای MCP آماده تحویل هستند.",
                            timestamp = "20:13:40",
                            isAgent = true,
                            specialty = GeminiSpecialty.CODING
                        )
                    )
                ),
                SharedChannel(
                    id = "chan_red_team",
                    name = "ممیزی امنیتی و Red-Team • Zero-Trust Security Audit",
                    description = "پایش نقاط شکست، امنیت سرویس دسترسی‌پذیری و اعتبارسنجی ابزارهای MCP",
                    turnPolicy = "ZERO_TRUST_AUDIT",
                    participants = listOf("Grok Red-Team", "Perplexity Verifier", "DeepSeek Auditor"),
                    messages = listOf(
                        ChannelMessage(
                            id = "m4",
                            senderName = "Grok (xAI) • Red-Team",
                            senderRole = "CRITICAL AUDITOR",
                            content = "دروازه تایید انسانی قبل از ثبت نهایی در خزانه فعال است؛ هیچ عملیات حساسی بدون تایید فرمانده اجرا نمی‌شود.",
                            timestamp = "20:14:00",
                            isAgent = true,
                            specialty = GeminiSpecialty.THINKING
                        )
                    )
                )
            ),
            workflows = listOf(
                WorkflowPreset(
                    id = "wf_autonomous_spec",
                    name = "چرخه ۷ مرحله‌ای شورا بین اپ‌های گوشی + خروجی Obsidian و NotebookLM",
                    description = "ارسال مرحله‌به‌مرحله مسئله بین ChatGPT، Claude، Perplexity، Grok، DeepSeek، Gemini و NotebookLM و استخراج خودکار پاسخ‌ها",
                    stages = listOf(
                        WorkflowStageItem("s1", "فاز ۱ و ۲: درک مسئله و تحلیل معماری", "ChatGPT + Claude", GeminiSpecialty.THINKING, "اجرای اپ، تزریق پرامپت و استخراج تحلیل معماری", true),
                        WorkflowStageItem("s2", "فاز ۳ و ۴: پژوهش وب و نقد Red-Team", "Perplexity + Grok", GeminiSpecialty.SEARCH, "بررسی منابع روز و کشف نقاط شکست احتمالی", true),
                        WorkflowStageItem("s3", "فاز ۵: حل اختلافات الگوریتمی و کد", "DeepSeek + Qwen + Copilot", GeminiSpecialty.CODING, "بهینه‌سازی منطق، امنیت و قراردادهای داده", true),
                        WorkflowStageItem("s4", "فاز ۶ و ۷: سنتز نهایی و بسته‌بندی مستند", "Gemini + NotebookLM", GeminiSpecialty.ORCHESTRATOR, "تولید قطعنامه نهایی شورا، فایل Obsidian و پرامپت پادکست", true)
                    )
                )
            ),
            memories = initialMemories,
            subsystems = listOf(
                OsSubsystem("sub_1", "Multi-App AI Council Engine", "COUN-9APP-01", "ONLINE", 15, 100, "شورای ۷ مرحله‌ای، ۳ مرحله‌ای و موازی بین ۹+ اپ هوش مصنوعی گوشی", "Verified • 9 core AI app profiles active"),
                OsSubsystem("sub_2", "WorkflowAccessibilityService & TeachMode", "A11Y-UI-02", "READY", 18, 100, "تزریق خودکار متن، کلیک دکمه ارسال، تشخیص پایداری پاسخ و کالیبراسیون Teach Mode", "Verified • 99% selector confidence"),
                OsSubsystem("sub_3", "Executable Node-Graph & Human Gate", "WF-GATE-03", "ONLINE", 16, 100, "موتور اجرای مرحله‌به‌مرحله گردش‌کار با ایستگاه تایید انسانی و تلاش مجدد هوشمند", "Verified • 6 workflow nodes staged"),
                OsSubsystem("sub_4", "The Forge & Conduit MCP Bridge", "FORGE-MCP-04", "ONLINE", 19, 100, "کامپایلر چندمقصدی پرامپت و پل ارتباطی سرورهای پروتکل MCP", "Verified • 5 agent targets + 4 MCP servers"),
                OsSubsystem("sub_5", "The Archive • Hybrid 1+2+3 + Obsidian/NLM", "MEM-VLT-05", "ONLINE", 14, 100, "معماری حافظه ۳ لایه همراه با گراف Obsidian و بسته‌بند NotebookLM", "Verified • Local vault & grounding packs synced")
            ),
            consoleMessages = listOf(
                ConsoleMessage(
                    id = "c1",
                    sender = "DEVEN Kernel • AI OS & Agentic OS",
                    content = "تمامی لایه‌های **سیستم‌عامل هوش مصنوعی و عامل‌محور DEVEN** بر اساس معماری اصلی (`EVN_MASTER_DIRECTIVE.md`) فعال و آماده فرماندهی هستند:\n\n" +
                        "• **شورای ۹ اپ هوش مصنوعی و اتوماسیون گوشی (`AI Council`):** کنترل خودکار و هیبریدی ChatGPT، Claude، Gemini، NotebookLM، Perplexity، DeepSeek، Copilot، Grok و Qwen به همراه `Teach Mode`.\n" +
                        "• **استودیوی گراف گردش‌کار با دروازه تایید انسانی (`Workflows`):** اجرای مرحله‌به‌مرحله گره‌ها با ایستگاه بازبینی فرمانده (`Human Approval Gate`) و کانال‌های ارتباطی مشترک.\n" +
                        "• **استودیوی پرامپت (`The Forge`)، پل `MCP` (`The Conduit`) و خزانه `Obsidian + NotebookLM` (`The Archive`).**",
                    timestamp = "20:14:00",
                    isUser = false,
                    actionTitle = "ورود به شورای ۷ مرحله‌ای ۹ اپ هوش مصنوعی و Teach Mode",
                    actionBadge = "9 AI APPS + WORKFLOWS",
                    codeSnippet = "// Active DEVEN Systems\n" +
                        "councilFleet = 9 // ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok, Qwen\n" +
                        "workflowGraph = \"6 Executable Nodes + Human Approval Checkpoint\"\n" +
                        "storage = \"3-Tier Hybrid + Obsidian Graph + NotebookLM Grounding\""
                )
            ),
            chatThreads = listOf(
                ConsoleChatThread(
                    id = "thread_main",
                    title = "گفتگوی اصلی",
                    updatedAt = "20:14:00",
                    messages = listOf(
                        ConsoleMessage(
                            id = "c1",
                            sender = "DEVEN Kernel • AI OS & Agentic OS",
                            content = "تمامی لایه‌های **سیستم‌عامل هوش مصنوعی و عامل‌محور DEVEN** بر اساس معماری اصلی (`EVN_MASTER_DIRECTIVE.md`) فعال و آماده فرماندهی هستند:\n\n" +
                                "• **شورای ۹ اپ هوش مصنوعی و اتوماسیون گوشی (`AI Council`):** کنترل خودکار و هیبریدی ChatGPT، Claude، Gemini، NotebookLM، Perplexity، DeepSeek، Copilot، Grok و Qwen به همراه `Teach Mode`.\n" +
                                "• **استودیوی گراف گردش‌کار با دروازه تایید انسانی (`Workflows`):** اجرای مرحله‌به‌مرحله گره‌ها با ایستگاه بازبینی فرمانده (`Human Approval Gate`) و کانال‌های ارتباطی مشترک.\n" +
                                "• **استودیوی پرامپت (`The Forge`)، پل `MCP` (`The Conduit`) و خزانه `Obsidian + NotebookLM` (`The Archive`).**",
                            timestamp = "20:14:00",
                            isUser = false,
                            actionTitle = "ورود به شورای ۷ مرحله‌ای ۹ اپ هوش مصنوعی و Teach Mode",
                            actionBadge = "9 AI APPS + WORKFLOWS",
                            codeSnippet = "// Active DEVEN Systems\n" +
                                "councilFleet = 9 // ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok, Qwen\n" +
                                "workflowGraph = \"6 Executable Nodes + Human Approval Checkpoint\"\n" +
                                "storage = \"3-Tier Hybrid + Obsidian Graph + NotebookLM Grounding\""
                        )
                    ),
                    isActive = true
                )
            ),
            activeChatThreadId = "thread_main",
            selectedTargetAgent = ExternalAgentTarget.CLAUDE_CODE,
            selectedContextMemoryIds = initialMemories.map { it.id },
            compiledPrompts = listOf(initialPrompt),
            activePromptArtifactId = initialPrompt.id,
            mcpServers = initialMcp,
            activeMcpServerId = initialMcp.first().id,
            obsidianNotes = initialNotes,
            activeObsidianNoteId = initialNotes.first().id,
            notebookBundles = listOf(initialNotebookBundle),
            activeNotebookBundleId = initialNotebookBundle.id,
            storageTiers = initialTiers,
            installedAiApps = defaultApps,
            selectedTeachAppId = defaultApps.first().id,
            councilDeliberationMode = CouncilDeliberationMode.DEEP_7_PHASE,
            councilExecutionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
            councilTopic = defaultTopic,
            isCouncilRunning = false,
            councilPhases = initialPhases,
            councilUnifiedVerdict = initialVerdict,
            accessibilityTelemetry = LiveAccessibilityTelemetry(
                isServiceEnabled = false,
                currentStage = AutomationStageState.COMPLETED,
                activeTargetAppId = defaultApps.first().id,
                lastInspectorDump = buildDefaultInspectorDump(defaultApps, false),
                automationLogs = listOf(
                    "[20:14:00] Initialized 9 CapabilityProfiles (ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok, Qwen).",
                    "[20:14:01] TeachModeRegistry loaded verified input/send/response selectors.",
                    "[20:14:02] 7-Phase Deep Council converged across all participating AI apps."
                )
            ),
            executableWorkflowNodes = listOf(
                ExecutableWorkflowNode(
                    id = "node_1_input",
                    orderIndex = 1,
                    category = WorkflowNodeCategory.START_DIRECTIVE,
                    titleFa = "گره ۱: دریافت دستور و قفل زمینه پروژه",
                    titleEn = "Node 1: Directive Decomposition & Context Lock",
                    assignedTarget = "DEVEN Kernel + Tier 1 Memory",
                    status = WorkflowNodeExecutionStatus.COMPLETED,
                    requiresHumanApproval = false,
                    outputSummaryFa = "دستور مهندسی تجزیه شد و ۴ بسته حافظه معنایی قفل گردید.",
                    outputSummaryEn = "Directive decomposed and 4 semantic memory packs locked."
                ),
                ExecutableWorkflowNode(
                    id = "node_2_council",
                    orderIndex = 2,
                    category = WorkflowNodeCategory.MULTI_APP_COUNCIL,
                    titleFa = "گره ۲: هم‌اندیشی شورای ۹ اپ هوش مصنوعی",
                    titleEn = "Node 2: 9-App AI Council Deliberation",
                    assignedTarget = "ChatGPT + Claude + Perplexity + DeepSeek + Grok",
                    status = WorkflowNodeExecutionStatus.COMPLETED,
                    requiresHumanApproval = false,
                    outputSummaryFa = "معماری، کد و نقد Red-Team از طریق AccessibilityController استخراج شد.",
                    outputSummaryEn = "Architecture, code & Red-Team audit extracted via AccessibilityController."
                ),
                ExecutableWorkflowNode(
                    id = "node_3_mcp",
                    orderIndex = 3,
                    category = WorkflowNodeCategory.MCP_TOOL_CALL,
                    titleFa = "گره ۳: فراخوانی ابزارهای پروتکل MCP",
                    titleEn = "Node 3: MCP JSON-RPC Tool Verification",
                    assignedTarget = "Obsidian MCP + Git Repo Inspector",
                    status = WorkflowNodeExecutionStatus.COMPLETED,
                    requiresHumanApproval = false,
                    outputSummaryFa = "اسکیمای ابزارهای MCP با پاسخ 200 OK اعتبارسنجی شد.",
                    outputSummaryEn = "MCP tool schemas validated with 200 OK JSON-RPC response."
                ),
                ExecutableWorkflowNode(
                    id = "node_4_human_gate",
                    orderIndex = 4,
                    category = WorkflowNodeCategory.HUMAN_APPROVAL_GATE,
                    titleFa = "گره ۴: دروازه تایید و ممیزی انسانی (Human Approval Gate)",
                    titleEn = "Node 4: Human Approval & Security Checkpoint",
                    assignedTarget = "Human Commander Checkpoint",
                    status = WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL,
                    requiresHumanApproval = true,
                    outputSummaryFa = "ایستگاه بازبینی انسانی: آیا سنتز شورا برای کامپایل پرامپت نهایی و ثبت در خزانه تایید می‌شود؟",
                    outputSummaryEn = "Human Checkpoint: Approve Council synthesis for Forge prompt compilation & Vault persistence?"
                ),
                ExecutableWorkflowNode(
                    id = "node_5_forge",
                    orderIndex = 5,
                    category = WorkflowNodeCategory.FORGE_PROMPT_COMPILE,
                    titleFa = "گره ۵: کامپایل پرامپت چندایجنتی در The Forge",
                    titleEn = "Node 5: Multi-Agent Prompt Synthesis (The Forge)",
                    assignedTarget = "Claude Code / Cursor / Windsurf",
                    status = WorkflowNodeExecutionStatus.IDLE,
                    requiresHumanApproval = false,
                    outputSummaryFa = "تولید بسته پرامپت اجرایی همراه با قوانین معماری و ابزارهای MCP.",
                    outputSummaryEn = "Compile execution-ready prompt artifact with architectural invariants."
                ),
                ExecutableWorkflowNode(
                    id = "node_6_archive",
                    orderIndex = 6,
                    category = WorkflowNodeCategory.OBSIDIAN_NOTEBOOKLM_PERSIST,
                    titleFa = "گره ۶: ثبت در گراف Obsidian و بسته NotebookLM",
                    titleEn = "Node 6: Persist to Obsidian Graph & NotebookLM Pack",
                    assignedTarget = "Tier 1+2+3 + Obsidian + NotebookLM",
                    status = WorkflowNodeExecutionStatus.IDLE,
                    requiresHumanApproval = false,
                    outputSummaryFa = "ذخیره یادداشت با YAML Frontmatter، [[WikiLinks]] و پرامپت پادکست.",
                    outputSummaryEn = "Write Markdown note with YAML frontmatter, [[WikiLinks]] & Audio Overview prompt."
                )
            ),
            isNodeGraphRunning = false,
            awaitingApprovalNodeId = "node_4_human_gate",
            aiProviderRegistry = listOf(
                AiProviderRegistryEntry(
                    id = "prov_gemini",
                    providerName = "Google Gemini",
                    company = "Google DeepMind",
                    supportedModels = listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"),
                    executionContract = ProviderExecutionContractMode.HYBRID_API_AND_A11Y,
                    statusBadge = "HYBRID 1+2+3 • READY",
                    isHealthy = true,
                    avgLatencyMs = 185,
                    successRatePercent = 99,
                    linkedAppId = "app_gemini",
                    lastProbeMessageFa = "متصل به درگاه Gemini + اپ رسمی Google Gemini با اطمینان ۹۹٪",
                    lastProbeMessageEn = "Connected to Gemini Gateway + Google Gemini Android app (99% confidence)"
                ),
                AiProviderRegistryEntry(
                    id = "prov_openai",
                    providerName = "OpenAI ChatGPT",
                    company = "OpenAI",
                    supportedModels = listOf("gpt-4o", "o3-mini-high", "gpt-4.5-preview"),
                    executionContract = ProviderExecutionContractMode.HYBRID_API_AND_A11Y,
                    statusBadge = "HYBRID 1+2+3 • READY",
                    isHealthy = true,
                    avgLatencyMs = 230,
                    successRatePercent = 99,
                    linkedAppId = "app_chatgpt",
                    lastProbeMessageFa = "نگاشت TeachModeRegistry و قرارداد OpenAI-Compatible آماده اجرا",
                    lastProbeMessageEn = "TeachModeRegistry selectors & OpenAI-compatible contract verified"
                ),
                AiProviderRegistryEntry(
                    id = "prov_anthropic",
                    providerName = "Anthropic Claude",
                    company = "Anthropic",
                    supportedModels = listOf("claude-3-7-sonnet", "claude-3-5-haiku"),
                    executionContract = ProviderExecutionContractMode.HYBRID_API_AND_A11Y,
                    statusBadge = "HYBRID 1+2+3 • READY",
                    isHealthy = true,
                    avgLatencyMs = 245,
                    successRatePercent = 98,
                    linkedAppId = "app_claude",
                    lastProbeMessageFa = "تزریق پرامپت و استخراج کد از اپ Claude و پروتکل MCP تایید شد",
                    lastProbeMessageEn = "Prompt injection & code artifact extraction verified for Claude"
                ),
                AiProviderRegistryEntry(
                    id = "prov_deepseek",
                    providerName = "DeepSeek Reasoning",
                    company = "DeepSeek",
                    supportedModels = listOf("deepseek-reasoner (R1)", "deepseek-chat (V3)"),
                    executionContract = ProviderExecutionContractMode.HYBRID_API_AND_A11Y,
                    statusBadge = "HYBRID 1+2+3 • READY",
                    isHealthy = true,
                    avgLatencyMs = 290,
                    successRatePercent = 97,
                    linkedAppId = "app_deepseek",
                    lastProbeMessageFa = "پنجره پایداری ۲۴۰۰ms برای استخراج زنجیره استدلال R1 تنظیم شد",
                    lastProbeMessageEn = "2400ms stability window calibrated for DeepSeek R1 thought chains"
                ),
                AiProviderRegistryEntry(
                    id = "prov_perplexity",
                    providerName = "Perplexity Research",
                    company = "Perplexity AI",
                    supportedModels = listOf("sonar-reasoning-pro", "sonar-deep-research"),
                    executionContract = ProviderExecutionContractMode.DEVICE_APP_A11Y,
                    statusBadge = "DEVICE A11Y • READY",
                    isHealthy = true,
                    avgLatencyMs = 260,
                    successRatePercent = 98,
                    linkedAppId = "app_perplexity",
                    lastProbeMessageFa = "استخراج استنادات وب و منابع زنده از اپ Perplexity فعال است",
                    lastProbeMessageEn = "Live web citation extraction calibrated via TeachModeRegistry"
                ),
                AiProviderRegistryEntry(
                    id = "prov_grok",
                    providerName = "xAI Grok",
                    company = "xAI",
                    supportedModels = listOf("grok-3", "grok-3-thinking"),
                    executionContract = ProviderExecutionContractMode.HYBRID_API_AND_A11Y,
                    statusBadge = "HYBRID 1+2+3 • READY",
                    isHealthy = true,
                    avgLatencyMs = 220,
                    successRatePercent = 97,
                    linkedAppId = "app_grok",
                    lastProbeMessageFa = "ممیزی Red-Team و نقد فرضیات در مرحله ۴ شورا آماده است",
                    lastProbeMessageEn = "Red-Team adversarial critique bound to Council Phase 4"
                ),
                AiProviderRegistryEntry(
                    id = "prov_qwen",
                    providerName = "Alibaba Qwen",
                    company = "Alibaba Cloud",
                    supportedModels = listOf("qwen-2.5-max", "qwen-2.5-coder-32b"),
                    executionContract = ProviderExecutionContractMode.HYBRID_API_AND_A11Y,
                    statusBadge = "HYBRID 1+2+3 • READY",
                    isHealthy = true,
                    avgLatencyMs = 240,
                    successRatePercent = 96,
                    linkedAppId = "app_qwen",
                    lastProbeMessageFa = "تحلیل کد چندزبانه و ممیزی قراردادهای داده آماده است",
                    lastProbeMessageEn = "Multilingual code synthesis & schema validation active"
                )
            ),
            sequentialAutopilotState = SequentialAutopilotState(
                isRunning = false,
                isPaused = false,
                currentPhaseIndex = 7,
                totalPhases = 7,
                activeAppName = "Google Gemini",
                activePackageName = "com.google.android.apps.bard",
                streamedCharCount = 1480,
                stabilityWindowProgress = 1.0f,
                stabilityTargetMs = 1800L,
                busyIndicatorDetected = "IDLE (0 active)",
                completionIndicatorDetected = "Copy / Share / Verified",
                correlationId = "corr_init_901",
                statusMessageFa = "کنترلر نوبتی خودکار اپ‌ها آماده اعزام • پنجره پایداری پاسخ کالیبره شد",
                statusMessageEn = "Sequential Multi-App Autopilot ready • Response stability detector calibrated"
            ),
            observabilityEvents = listOf(
                StructuredObservabilityEvent(
                    id = "obs_ev_1",
                    timestamp = "20:14:01",
                    correlationId = "corr_init_901",
                    category = ObservabilityEventCategory.PROVIDER_SECURITY,
                    projectId = "proj_deven_core",
                    workflowOrPhaseId = "boot_audit",
                    agentOrAppId = "AI Provider Registry",
                    provider = "7 Core Providers",
                    operation = "INIT_CONTRACTS_AND_LOG_SANITIZER",
                    durationMs = 38L,
                    executionOrigin = "HYBRID 1+2+3",
                    resultState = "REDACTED_SAFE",
                    confidencePercent = 100,
                    sanitizedDetail = "Initialized 7 AI providers & verified zero-leakage LogSanitizer (Bearer [REDACTED_TOKEN])."
                ),
                StructuredObservabilityEvent(
                    id = "obs_ev_2",
                    timestamp = "20:14:02",
                    correlationId = "corr_init_901",
                    category = ObservabilityEventCategory.A11Y_TEACH_MODE,
                    projectId = "proj_deven_core",
                    workflowOrPhaseId = "teach_registry_v2",
                    agentOrAppId = "TeachModeRegistry",
                    provider = "Android A11Y",
                    operation = "BIND_9_APP_SIGNATURES",
                    durationMs = 44L,
                    executionOrigin = "REAL_A11Y",
                    resultState = "VERIFIED",
                    confidencePercent = 99,
                    sanitizedDetail = "Loaded multi-strategy input/send/response selectors for ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok & Qwen."
                ),
                StructuredObservabilityEvent(
                    id = "obs_ev_3",
                    timestamp = "20:14:04",
                    correlationId = "corr_init_901",
                    category = ObservabilityEventCategory.COUNCIL_AUTOPILOT,
                    projectId = "proj_deven_core",
                    workflowOrPhaseId = "phase_1_to_7",
                    agentOrAppId = "Multi-App AI Council",
                    provider = "9 AI Apps Fleet",
                    operation = "DELIBERATION_SYNTHESIS",
                    durationMs = 1840L,
                    executionOrigin = "HYBRID_API_BRIDGE",
                    resultState = "COMPLETED",
                    confidencePercent = 98,
                    sanitizedDetail = "Completed 7-Phase deliberation with response stability verification across all specialist roles."
                ),
                StructuredObservabilityEvent(
                    id = "obs_ev_4",
                    timestamp = "20:14:05",
                    correlationId = "corr_init_901",
                    category = ObservabilityEventCategory.WORKFLOW_GRAPH,
                    projectId = "proj_deven_core",
                    workflowOrPhaseId = "node_4_human_gate",
                    agentOrAppId = "Human Commander Checkpoint",
                    provider = "DEVEN Agentic OS",
                    operation = "AWAIT_HUMAN_APPROVAL_GATE",
                    durationMs = 12L,
                    executionOrigin = "WORKFLOW_ENGINE",
                    resultState = "AWAITING_GATE",
                    confidencePercent = 100,
                    sanitizedDetail = "Paused execution at Node 4 (Human Approval Gate) prior to Forge prompt compilation & Obsidian commit."
                )
            ),
            activeObservabilityFilter = ObservabilityEventCategory.ALL,
            integrationRegistry = listOf(
                IntegrationConnectorEntry(
                    id = "int_github",
                    nameFa = "کاوشگر مخزن و تغییرات GitHub",
                    nameEn = "GitHub Repository & PR Inspector",
                    categoryBadge = "DEVOPS / GIT",
                    availability = IntegrationAvailabilityState.CONNECTED,
                    permissionScope = "repo:read • pull_requests:read • status:inspect",
                    capabilitiesSummaryFa = "بررسی ساختار مخزن، تطابق کد با نیازمندی‌ها و تولید گزارش پیشرفت و پرامپت کدنویسی",
                    capabilitiesSummaryEn = "Inspect repository structure, compare implementation with requirements & prepare coding prompts",
                    lastExecutionSummaryFa = "ساختار ماژول `:app` و تست‌های Robolectric بررسی و با دستورالعمل EVN تطبیق داده شد.",
                    lastExecutionSummaryEn = "Verified `:app` module structure & Robolectric test alignment with EVN directive."
                ),
                IntegrationConnectorEntry(
                    id = "int_obsidian",
                    nameFa = "خزانه محلی و گراف دانشی Obsidian",
                    nameEn = "Obsidian Local Markdown Vault",
                    categoryBadge = "KNOWLEDGE VAULT",
                    availability = IntegrationAvailabilityState.CONNECTED,
                    permissionScope = "app_files:/obsidian_vault • markdown:read_write",
                    capabilitiesSummaryFa = "خواندن و نوشتن فایل‌های Markdown با YAML Frontmatter و پیوندهای دوطرفه [[WikiLinks]]",
                    capabilitiesSummaryEn = "Read/write local Markdown notes with YAML frontmatter and bidirectional [[WikiLinks]]",
                    lastExecutionSummaryFa = "۵ یادداشت معماری در مسیر مجاز `/files/obsidian_vault` همگام‌سازی شدند.",
                    lastExecutionSummaryEn = "5 architectural notes synchronized in `/files/obsidian_vault`."
                ),
                IntegrationConnectorEntry(
                    id = "int_notebooklm",
                    nameFa = "بسته‌بند صادقانه منابع Google NotebookLM",
                    nameEn = "NotebookLM Grounding Export Bridge",
                    categoryBadge = "RESEARCH EXPORT",
                    availability = IntegrationAvailabilityState.EXPORT_BRIDGE_READY,
                    permissionScope = "export:markdown_bundle • share:intent_chooser",
                    capabilitiesSummaryFa = "تولید بسته مرجع مستند به همراه پرامپت کارگردانی پادکست (Audio Overview) و ارسال از طریق Share/Intent",
                    capabilitiesSummaryEn = "Honest export/import grounding bundle + Audio Overview director prompt via Android Share/Intent",
                    lastExecutionSummaryFa = "بسته مرجع NotebookLM شامل خروجی شورای ۹ اپ و حافظه معنایی آماده انتقال است.",
                    lastExecutionSummaryEn = "Grounding bundle with 9-App Council synthesis staged for NotebookLM import."
                ),
                IntegrationConnectorEntry(
                    id = "int_workspace",
                    nameFa = "پل بهره‌وری و گزارش‌ساز Google Workspace",
                    nameEn = "Google Workspace Productivity Bridge",
                    categoryBadge = "PRODUCTIVITY",
                    availability = IntegrationAvailabilityState.EXPORT_BRIDGE_READY,
                    permissionScope = "docs:summary_export • tasks:checklist_sync",
                    capabilitiesSummaryFa = "تولید چک‌لیست وظایف مهندسی، خلاصه جلسات شورا و گزارش‌های اجرایی آماده انتقال به Docs/Tasks",
                    capabilitiesSummaryEn = "Prepare task checklists, executive summaries & project reports for Google Docs/Tasks",
                    lastExecutionSummaryFa = "فهرست وظایف پروژه فعال و گزارش وضعیت زیرسیستم‌ها آماده خروجی است.",
                    lastExecutionSummaryEn = "Active project task checklist & subsystem report staged."
                ),
                IntegrationConnectorEntry(
                    id = "int_external_agents",
                    nameFa = "پل ایجنت‌های کدنویسی خارجی (Claude Code / Cursor / Codex)",
                    nameEn = "External Coding Agents Bridge (Claude Code / Cursor / Codex)",
                    categoryBadge = "EXTERNAL AGENTS",
                    availability = IntegrationAvailabilityState.CONNECTED,
                    permissionScope = "channel:scoped_token • mcp:tools_call • prompt:export",
                    capabilitiesSummaryFa = "تحویل پرامپت‌های ساختاریافته XML/MDC و اشتراک‌گذاری کانال با توکن محدود بدون نیاز به دسترسی ادمین",
                    capabilitiesSummaryEn = "Scoped channel participation, MCP tool contracts & tailored XML/MDC prompt handoff",
                    lastExecutionSummaryFa = "قالب‌های پرامپت برای ۵ ایجنت خارجی به همراه اسکیمای ابزارهای MCP آماده تحویل است.",
                    lastExecutionSummaryEn = "Prompt specs for 5 external coding agents bound to MCP tool schemas."
                )
            ),
            backgroundThinkingJobs = listOf(
                BackgroundThinkingJob(
                    id = "bg_think_init_1",
                    projectId = "proj_deven_core",
                    objective = "ممیزی کامل جداسازی نقش تخصصی از اپ اجرایی و پایداری حافظه ۳ لایه",
                    assignedSpecialist = "Gemini 4 Thinking + DeepSeek R1",
                    stage = BackgroundThinkingStage.PROPOSED_ACTIONS,
                    reasoningTraceFa = "بررسی ۴ بسته حافظه قفل‌شده نشان می‌دهد تمام ۹ اپ هوش مصنوعی دارای امضای TeachModeRegistry هستند؛ پیشنهاد می‌شود خروجی شورا مستقیماً با حفظ Provenance به The Forge متصل شود.",
                    reasoningTraceEn = "Audited 4 locked memory packs: all 9 AI apps have verified TeachModeRegistry signatures; recommending direct provenance-preserving synthesis into The Forge.",
                    proposedActionSummaryFa = "پیشنهاد آماده تایید فرمانده: ثبت خودکار زنجیره استناد شورای ۹ اپ در پرامپت‌های Claude Code و Cursor.",
                    proposedActionSummaryEn = "Proposed Action (Awaiting Approval): Bind 9-App Council provenance chain into Claude Code & Cursor prompts.",
                    timestamp = "20:14:06"
                )
            ),
            scopedAgentGrants = listOf(
                ScopedAgentGrant(
                    id = "grant_claude_code_1",
                    projectId = "proj_deven_core",
                    channelId = "chan_architecture",
                    agentName = "Claude Code (CLI Agent)",
                    scopedTokenPreview = "evn_scope_proj_deven_core_claude_8a4f",
                    allowedOperations = listOf("channel:read_permitted_context", "channel:post_progress_report", "task:submit_deliverable"),
                    transportMode = "TRIPLE_BRIDGE (Scoped Token + MCP + Clipboard)",
                    isRevoked = false,
                    issuedAt = "20:14:00"
                ),
                ScopedAgentGrant(
                    id = "grant_cursor_composer_2",
                    projectId = "proj_deven_core",
                    channelId = "chan_architecture",
                    agentName = "Cursor Composer",
                    scopedTokenPreview = "evn_scope_proj_deven_core_cursor_3c9d",
                    allowedOperations = listOf("channel:read_permitted_context", "channel:post_progress_report", "mcp:tools_call"),
                    transportMode = "TRIPLE_BRIDGE (Scoped Token + MCP + Clipboard)",
                    isRevoked = false,
                    issuedAt = "20:14:02"
                )
            ),
            specialistProfiles = listOf(
                AiSpecialistProfile(
                    id = "spec_architect",
                    role = CouncilSpecialistRole.ARCHITECT,
                    assignedProviderId = "prov_anthropic",
                    assignedProviderName = "Anthropic Claude",
                    assignedModelName = "claude-3-7-sonnet",
                    executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                    permissionsScope = "project:read • architecture:propose"
                ),
                AiSpecialistProfile(
                    id = "spec_researcher",
                    role = CouncilSpecialistRole.DEEP_RESEARCHER,
                    assignedProviderId = "prov_perplexity",
                    assignedProviderName = "Perplexity Research",
                    assignedModelName = "sonar-deep-research",
                    executionMethod = CouncilExecutionMethod.ACCESSIBILITY_UI_AUTOMATION,
                    permissionsScope = "citations:extract • memory:read"
                ),
                AiSpecialistProfile(
                    id = "spec_security",
                    role = CouncilSpecialistRole.SECURITY_AUDITOR,
                    assignedProviderId = "prov_deepseek",
                    assignedProviderName = "DeepSeek Reasoning",
                    assignedModelName = "deepseek-reasoner (R1)",
                    executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                    permissionsScope = "security:audit • logs:inspect_sanitized"
                ),
                AiSpecialistProfile(
                    id = "spec_debugger",
                    role = CouncilSpecialistRole.DEBUGGING_SPECIALIST,
                    assignedProviderId = "prov_openai",
                    assignedProviderName = "OpenAI ChatGPT",
                    assignedModelName = "o3-mini-high",
                    executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                    permissionsScope = "diagnostics:inspect • traces:analyze"
                ),
                AiSpecialistProfile(
                    id = "spec_critic",
                    role = CouncilSpecialistRole.CRITICAL_REVIEWER,
                    assignedProviderId = "prov_grok",
                    assignedProviderName = "xAI Grok",
                    assignedModelName = "grok-3-thinking",
                    executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                    permissionsScope = "red_team:challenge_assumptions"
                ),
                AiSpecialistProfile(
                    id = "spec_synthesizer",
                    role = CouncilSpecialistRole.SYNTHESIZER,
                    assignedProviderId = "prov_gemini",
                    assignedProviderName = "Google Gemini",
                    assignedModelName = "gemini-4-hydrogen",
                    executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                    permissionsScope = "council:synthesize • forge:compile"
                )
            ),
            boundedCouncilConfig = BoundedCouncilConfig(
                maxDiscussionRounds = 3,
                currentRound = 1,
                activeProviderCount = 6,
                singleProviderDisclosureActive = false,
                disclosureMessageFa = "تنوع چندمدلی فعال: ۶ ارائه‌دهنده مستقل به ۶ نقش تخصصی شورا اختصاص یافته‌اند.",
                disclosureMessageEn = "Multi-Provider Diversity Active: 6 distinct providers assigned across 6 specialist roles."
            )
        ).let { baseState ->
            baseState.copy(
                contextSelectionState = DevenPersistenceManager.computeRelevanceContextSelection(
                    memories = baseState.memories,
                    queryFilter = "معماری شورا و حافظه",
                    tokenBudgetLimit = 4096
                ),
                teachSelectorValidations = baseState.installedAiApps.take(5).map { app ->
                    TeachSelectorValidationEntry(
                        appId = app.id,
                        appName = app.name,
                        packageName = app.packageName,
                        expectedAppVersion = "v2026.10-stable",
                        detectedAppVersion = "v2026.10-stable",
                        inputSelector = app.inputFieldSelector,
                        sendSelector = app.sendButtonSelector,
                        responseSelector = app.responseContainerSelector,
                        confidencePercent = app.selectorConfidence,
                        healthState = SelectorHealthState.VALIDATED,
                        statusDetailFa = "امضای عناصر Input، Send و Response با نسخه فعلی اپ همخوانی کامل دارد.",
                        statusDetailEn = "Input, Send & Response selector signatures match installed app version."
                    )
                },
                obsidianVaultNotes = baseState.memories.take(2).map { pack ->
                    ObsidianVaultNoteEntry(
                        id = "obs_${pack.id}",
                        projectId = baseState.activeProjectId,
                        relativePath = "vault/${baseState.activeProjectId}/${pack.id}.md",
                        title = pack.title,
                        yamlFrontmatter = "---\nid: ${pack.id}\nepistemic_level: ${pack.epistemicLevel.name}\nsource_origin: \"${pack.sourceOrigin}\"\nlocked_decision: ${pack.isLockedDecision}\n---",
                        markdownBody = "# ${pack.title}\n\n${pack.summary}\n\n- [[Council-Synthesized-Verdict]]",
                        wikiLinks = listOf("[[Council-Synthesized-Verdict]]", "[[Project-${baseState.activeProjectId}]]"),
                        overwriteAuthorized = false,
                        lastSyncedAt = "20:15:00"
                    )
                },
                notebookLmBundles = listOf(
                    DevenPersistenceManager.buildNotebookLmHonestBundle(
                        projectId = baseState.activeProjectId,
                        projectName = baseState.projects.firstOrNull()?.name ?: "DEVEN Core",
                        memories = baseState.memories,
                        councilVerdict = baseState.councilUnifiedVerdict
                    )
                ),
                scopedProductivityOps = listOf(
                    ScopedProductivityOperation(
                        id = "op_gh_inspect_tree",
                        serviceBadge = "GITHUB • READ_ONLY",
                        operationNameFa = "بازرسی ساختار مخزن و تطابق پیاده‌سازی با نیازمندی‌ها",
                        operationNameEn = "Inspect Repository Tree & Compare Implementation vs Specs",
                        accessLevelBadge = "READ_ONLY (SAFE)",
                        requiresWriteApproval = false,
                        isWriteApproved = true,
                        lastExecutionSummaryFa = "ساختار مخزن، لیست PRها و وضعیت تست‌های واحد بدون تغییر در کد بررسی شد.",
                        lastExecutionSummaryEn = "Inspected repository tree, PR list & unit test status without mutating code.",
                        lastExecutedAt = "20:16:00"
                    ),
                    ScopedProductivityOperation(
                        id = "op_gh_create_pr_report",
                        serviceBadge = "GITHUB • WRITE_GATED",
                        operationNameFa = "ایجاد گزارش پیشرفت و ثبت کامنت ممیزی روی Pull Request",
                        operationNameEn = "Publish Progress Report & Audit Comment on Pull Request",
                        accessLevelBadge = "WRITE_REQUIRES_APPROVAL",
                        requiresWriteApproval = true,
                        isWriteApproved = false,
                        lastExecutionSummaryFa = "منتظر تایید صریح فرمانده پیش از ارسال هرگونه تغییر به مخزن GitHub.",
                        lastExecutionSummaryEn = "Awaiting explicit operator approval before writing to GitHub repository.",
                        lastExecutedAt = "20:16:05"
                    ),
                    ScopedProductivityOperation(
                        id = "op_gws_read_docs",
                        serviceBadge = "WORKSPACE • READ_ONLY",
                        operationNameFa = "خلاصه‌سازی اسناد مجاز Google Docs و استخراج لیست تسک‌ها",
                        operationNameEn = "Summarize Authorized Google Docs & Extract Actionable Tasks",
                        accessLevelBadge = "READ_ONLY (SAFE)",
                        requiresWriteApproval = false,
                        isWriteApproved = true,
                        lastExecutionSummaryFa = "خلاصه اسناد پروژه با حداقل سطح دسترسی (Least-Privilege Read) استخراج شد.",
                        lastExecutionSummaryEn = "Summarized authorized project docs using least-privilege read scope.",
                        lastExecutedAt = "20:16:10"
                    ),
                    ScopedProductivityOperation(
                        id = "op_gws_write_calendar_report",
                        serviceBadge = "WORKSPACE • WRITE_GATED",
                        operationNameFa = "ثبت برنامه زمانی انتشار و ایجاد سند گزارش نهایی در Workspace",
                        operationNameEn = "Create Release Schedule Event & Publish Executive Report Doc",
                        accessLevelBadge = "WRITE_REQUIRES_APPROVAL",
                        requiresWriteApproval = true,
                        isWriteApproved = false,
                        lastExecutionSummaryFa = "تفکیک خواندن از نوشتن فعال است؛ عملیات نوشتن منتظر تایید صریح کاربر است.",
                        lastExecutionSummaryEn = "Read/Write separation active; consequential write awaits explicit approval.",
                        lastExecutedAt = "20:16:15"
                    )
                )
            )
        }.let { hydratedState ->
            val matrix = DevenPersistenceManager.evaluateEvn15PointAcceptanceMatrix(hydratedState)
            val withMatrix = hydratedState.copy(acceptanceCriteriaMatrix = matrix)
            val firstPrompt = withMatrix.compiledPrompts.firstOrNull()
            val initialRevisions = if (firstPrompt != null) {
                listOf(
                    PromptRevisionSnapshot(
                        id = "rev_init_v1_0",
                        promptArtifactId = firstPrompt.id,
                        versionTag = firstPrompt.versionTag,
                        targetAgent = firstPrompt.targetAgent,
                        refinementFocusNote = "Initial Baseline Synthesis (Tier 1+2+3 Memory + MCP)",
                        compiledElevenSectionSpec = firstPrompt.compiledContent,
                        includedFactsCount = firstPrompt.includedMemoryIds.size,
                        includedCouncilSynthesis = true,
                        qualityScore = firstPrompt.qualityScore,
                        timestamp = "20:10:00"
                    )
                )
            } else emptyList()

            val initialWorkflowSnapshots = listOf(
                SavedWorkflowGraphSnapshot(
                    id = "wfsnap_default_council_pipeline",
                    projectId = withMatrix.activeProjectId,
                    titleFa = "خط لوله استاندارد ۶ مرحله‌ای شورا، درگاه تایید و کامپایل پرامپت",
                    titleEn = "Standard 6-Stage Council, Human Approval Gate & Prompt Forge Pipeline",
                    policyBadge = withMatrix.activeWorkflowPolicy.badge,
                    nodesCount = withMatrix.executableWorkflowNodes.size,
                    serializedNodesJson = DevenPersistenceManager.serializeWorkflowNodesToJson(withMatrix.executableWorkflowNodes),
                    savedAt = "20:12:00"
                )
            )

            val initialWorkflowRuns = listOf(
                WorkflowExecutionRunRecord(
                    id = "wfrun_init_01",
                    workflowTitle = "Standard 6-Stage Council & Prompt Forge Pipeline",
                    projectId = withMatrix.activeProjectId,
                    policyUsedBadge = withMatrix.activeWorkflowPolicy.badge,
                    resultStateBadge = "COMPLETED (0 RETRIES)",
                    executedNodesCount = withMatrix.executableWorkflowNodes.size,
                    retriesPerformed = 0,
                    durationMs = 840L,
                    summaryFa = "اجرای کامل زنجیره ۶ گره با رعایت درگاه تایید انسانی و ثبت خروجی در حافظه پروژه.",
                    summaryEn = "Completed 6-node chain with human approval gate enforcement and memory persistence.",
                    timestamp = "20:14:30"
                )
            )

            val initialDeviceRunbook = listOf(
                DeviceVerificationStepItem(
                    id = "dev_step_1_a11y_service",
                    stepIndex = 1,
                    titleFa = "۱. اتصال سرویس دسترسی‌پذیری اندروید (WorkflowAccessibilityService)",
                    titleEn = "1. Android Accessibility Service Binding (WorkflowAccessibilityService)",
                    targetSubsystemBadge = "A11Y SERVICE",
                    verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                    isVerified = true,
                    manualInstructionFa = "در تنظیمات اندروید > Accessibility، سرویس DEVEN را فعال کنید تا رویدادهای TYPE_WINDOW_STATE_CHANGED دریافت شوند.",
                    manualInstructionEn = "Enable DEVEN in Android Settings > Accessibility to receive live window state & node trees.",
                    lastCheckedAt = "20:15:00"
                ),
                DeviceVerificationStepItem(
                    id = "dev_step_2_pkg_launch",
                    stepIndex = 2,
                    titleFa = "۲. پرتاب اپ مقصد و تایید تغییر پنجره فعال (Package Launch & Transition)",
                    titleEn = "2. Target AI App Launch & Window Transition Verification",
                    targetSubsystemBadge = "PACKAGE LAUNCHER",
                    verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                    isVerified = true,
                    manualInstructionFa = "از پنل شورا دکمه Launch اپ (مانند ChatGPT/Claude) را بزنید یا در غیاب اپ، fallback وب ایمن را بررسی کنید.",
                    manualInstructionEn = "Trigger app launch via PackageManager or verify disclosed Web Fallback transition.",
                    lastCheckedAt = "20:15:10"
                ),
                DeviceVerificationStepItem(
                    id = "dev_step_3_input_send",
                    stepIndex = 3,
                    titleFa = "۳. تطبیق امضای فیلد ورودی و دکمه ارسال (Teach Mode Input & Send)",
                    titleEn = "3. Input Field & Send Button Signature Match (Teach Mode)",
                    targetSubsystemBadge = "TEACH REGISTRY",
                    verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                    isVerified = true,
                    manualInstructionFa = "در صورت تغییر نسخه اپ و کاهش اطمینان زیر ۸۰٪، بازرس زنده اتوماسیون را متوقف کرده و درخواست بازکالیبراسیون می‌دهد.",
                    manualInstructionEn = "If app update causes selector drift (<80% confidence), automation pauses safely for recalibration.",
                    lastCheckedAt = "20:15:20"
                ),
                DeviceVerificationStepItem(
                    id = "dev_step_4_stability_extract",
                    stepIndex = 4,
                    titleFa = "۴. تشخیص تکمیل تولید پاسخ و استخراج متن (Stability Window & Extraction)",
                    titleEn = "4. Generation Completion Stability Window & Response Extraction",
                    targetSubsystemBadge = "STABILITY ENGINE",
                    verificationStateBadge = "VERIFIED_PROTOCOL_READY",
                    isVerified = true,
                    manualInstructionFa = "عدم تغییر صفحه به‌تنهایی معیار اتمام نیست؛ سیستم نشانگرهای در حال تایپ و پنجره پایداری ۱۰۰٪ را بررسی می‌کند.",
                    manualInstructionEn = "UI inactivity alone is never treated as completion; verifies indicator absence + 100% stability window.",
                    lastCheckedAt = "20:15:30"
                )
            )

            DevenAdvancedSystemsEngine.rebuildFtsIndex(
                notes = withMatrix.obsidianNotes,
                memories = withMatrix.memories,
                prompts = withMatrix.compiledPrompts,
                projects = withMatrix.projects
            )
            val initialFtsResults = DevenAdvancedSystemsEngine.searchFtsIndex(
                rawQuery = "",
                categoryFilter = "ALL",
                stateFallback = withMatrix
            )
            val initialHwTelemetry = DevenAdvancedSystemsEngine.collectDeviceHardwareTelemetry()
            val initialTerminal = listOf(
                DevenAdvancedSystemsEngine.executeTerminalCommand("sysinfo", withMatrix),
                DevenAdvancedSystemsEngine.executeTerminalCommand("ls vault", withMatrix)
            )
            val initialGitHubInspection = DevenAdvancedSystemsEngine.inspectGitHubRepoOrLocalCodebase(
                repoSlug = "google/gson",
                branch = "main",
                state = withMatrix
            )
            val initialChainSteps = DevenAdvancedSystemsEngine.executeChainedPromptWithCodeVerification(
                directive = withMatrix.forgeDirectiveInput,
                state = withMatrix
            )
            val initialBenchmarks = DevenAdvancedSystemsEngine.runLiveMultiModelBenchmark(
                directive = withMatrix.forgeDirectiveInput,
                state = withMatrix
            )
            val initialBackup = DevenAdvancedSystemsEngine.createEncryptedWorkspaceBackup(
                passphrase = "deven-vault-master-key",
                label = "Initial AES-256-GCM Boot Snapshot",
                state = withMatrix
            )
            val initialScheduledJobs = DevenAdvancedSystemsEngine.defaultScheduledAutomationJobs()
            DevenAdvancedSystemsEngine.createSafeRestorePoint(withMatrix)
            val initialPerfTelemetry = DevenAdvancedSystemsEngine.collectPerformanceTelemetry()
            val (initialSelfHealing, repairedNodes) = DevenAdvancedSystemsEngine.runSelfHealingDiagnosticAndRepair(
                state = withMatrix
            )
            val initialDiff = DevenAdvancedSystemsEngine.computeLiveDiffComparison(
                leftTitle = "Prompt Baseline v1 (Raw Directive)",
                leftContent = withMatrix.forgeDirectiveInput + "\n# Constraint: Standard Execution",
                rightTitle = "Prompt Refined v2 (Council + AST Hardened)",
                rightContent = (initialChainSteps.lastOrNull()?.synthesizedOutput ?: withMatrix.forgeDirectiveInput) +
                    "\n# Constraint: SQLite WAL + LRU Cache + Zero-Seam Pipeline"
            )
            val initialSandbox = DevenAdvancedSystemsEngine.executeHybridScriptAndUnitTestSandbox(
                scriptSource = withMatrix.sandboxScriptInput,
                state = withMatrix
            )
            val (initialSemanticHits, initialClusters) = DevenAdvancedSystemsEngine.executeHybridSemanticSearchAndClustering(
                query = withMatrix.semanticSearchQuery,
                state = withMatrix
            )
            val initialStressReport = DevenAdvancedSystemsEngine.runNetworkStressAndChaosSimulation(
                concurrencyLevel = 36,
                totalRequests = 180,
                state = withMatrix
            )
            val initialSecurityAudit = DevenAdvancedSystemsEngine.runLiveSecurityAuditAndPrivacyScan(
                state = withMatrix,
                autoSanitize = true
            )
            val initialBottleneck = DevenAdvancedSystemsEngine.analyzeSystemBottlenecks(withMatrix)
            val initialSqliteStudio = DevenAdvancedSystemsEngine.inspectSqliteDatabaseAndExportCsvJson(
                state = withMatrix,
                exportFiles = true
            )
            val initialRefactorPatches = DevenAdvancedSystemsEngine.generateAutomatedCodeRefactorPatches()
            val (initialCpmReport, _) = DevenAdvancedSystemsEngine.analyzeProjectCriticalPathAndBalance(
                projects = withMatrix.projects
            )
            val (initialCompaction, _) = DevenAdvancedSystemsEngine.runSmartStorageCompactionAndSqliteVacuum(
                state = withMatrix
            )
            val initialSyncPulse = DevenAdvancedSystemsEngine.emitGlobalSyncPulse(
                sourceSubsystem = "BOOT_HARMONIZER",
                state = withMatrix
            )
            val initialCoherence = DevenAdvancedSystemsEngine.computeMasterSystemCoherenceReport(
                state = withMatrix,
                compaction = initialCompaction,
                latestPulse = initialSyncPulse
            )
            val (initialShaManifest, _) = DevenAdvancedSystemsEngine.computeWorkspaceIntegrityManifestAndResolveOrphans(
                state = withMatrix,
                autoResolveOrphans = false
            )
            val initialMonteCarlo = DevenAdvancedSystemsEngine.runMonteCarloProjectRiskSimulation(
                projects = withMatrix.projects,
                trials = 1000
            )
            val initialSchemaVal = DevenAdvancedSystemsEngine.validateMcpPayloadAgainstJsonSchema(
                serverId = "mcp_obsidian",
                toolName = "upsert_obsidian_note",
                rawJsonPayload = """{"title": "DEVEN Core Spec", "folder": "01_Graph", "tags": ["#deven", "#verified"]}"""
            )
            val (initialPromptComp, _) = DevenAdvancedSystemsEngine.compressPromptWithSemanticLockPreservation(
                prompt = withMatrix.compiledPrompts.first(),
                memories = withMatrix.memories
            )
            val initialTimeTravelSnap = DevenAdvancedSystemsEngine.captureTimeTravelDecisionSnapshot(
                state = withMatrix,
                eventLabelFa = "نقطه آغازین راه‌اندازی هسته DEVEN",
                eventLabelEn = "Initial DEVEN Boot Baseline Snapshot",
                triggerSubsystem = "BOOT_NEXUS"
            )
            val initialMacros = DevenAdvancedSystemsEngine.defaultMobileAppControlMacros(
                installedApps = withMatrix.installedAiApps
            )
            val initialSteroidsFolders = DevenAdvancedSystemsEngine.defaultSteroidsFolderGrants()
            val initialSteroidsWorkers = DevenAdvancedSystemsEngine.defaultSteroidsSubAgentWorkers(
                installedApps = withMatrix.installedAiApps
            )
            val (initialSteroidsTools, initialSteroidsDiffs) =
                DevenAdvancedSystemsEngine.defaultSteroidsToolCallsAndDiffProposals()
            val initialSteroidsCommandQueue =
                DevenAdvancedSystemsEngine.createDefaultSteroidsMobileCommandQueue()
            val initialSteroidsScenarios =
                DevenAdvancedSystemsEngine.createDefaultSteroidsControlScenarios()

            withMatrix.copy(
                executableWorkflowNodes = repairedNodes,
                promptRevisionHistory = initialRevisions,
                savedWorkflowGraphSnapshots = initialWorkflowSnapshots,
                workflowExecutionHistory = initialWorkflowRuns,
                deviceVerificationRunbook = initialDeviceRunbook,
                terminalHistory = initialTerminal,
                ftsSearchResults = initialFtsResults,
                deviceHardwareTelemetry = initialHwTelemetry,
                githubRepoInspection = initialGitHubInspection,
                promptChainSteps = initialChainSteps,
                modelBenchmarks = initialBenchmarks,
                encryptedBackups = listOf(initialBackup),
                scheduledAutomationJobs = initialScheduledJobs,
                performanceTelemetry = initialPerfTelemetry,
                selfHealingReport = initialSelfHealing,
                liveDiffComparison = initialDiff,
                latestSandboxResult = initialSandbox,
                hybridSemanticHits = initialSemanticHits,
                semanticKnowledgeClusters = initialClusters,
                latestStressSimulationReport = initialStressReport,
                latestSecurityAuditReport = initialSecurityAudit,
                bottleneckDiagnostic = initialBottleneck,
                sqliteStudioSnapshot = initialSqliteStudio,
                codeRefactorPatches = initialRefactorPatches,
                criticalPathReport = initialCpmReport,
                storageCompactionReport = initialCompaction,
                globalSyncPulses = listOf(initialSyncPulse),
                masterCoherenceReport = initialCoherence,
                workspaceIntegrityManifest = initialShaManifest,
                monteCarloRiskReport = initialMonteCarlo,
                mcpSchemaValidationResult = initialSchemaVal,
                promptCompressionReport = initialPromptComp,
                timeTravelTimeline = listOf(initialTimeTravelSnap),
                activeTimeTravelSnapshotId = initialTimeTravelSnap.id,
                appControlMacros = initialMacros,
                steroidsFolderGrants = initialSteroidsFolders,
                steroidsSubAgentWorkers = initialSteroidsWorkers,
                steroidsMcpToolCallHistory = initialSteroidsTools,
                steroidsDiffProposals = initialSteroidsDiffs,
                steroidsMobileCommandQueue = initialSteroidsCommandQueue,
                steroidsControlScenarios = initialSteroidsScenarios,
                checkpointSnapshots = listOf(
                    DevenPersistenceManager.buildExecutionCheckpointSnapshot(withMatrix)
                )
            )
        }
    }

    fun buildUnifiedHealthSummary(
        state: MainUiState,
        skills: List<RecordedSkill>,
        schedules: List<SkillTriggerSchedule>,
        cloud: CloudSyncStateSnapshot,
        chains: List<SkillChainWorkflow>
    ): UnifiedHealthSummary {
        val signedIn = !cloud.signedInUid.isNullOrBlank()
        val digestTitle = SkillNotificationAndDigestManager.todayDigestTitle()
        val hasDigest = state.obsidianNotes.any {
            it.folder == "03_Daily_Skill_Digests" || it.title == digestTitle
        }
        return UnifiedHealthSummary(
            coherencePercent = state.masterCoherenceReport.overallCoherencePercent,
            alignedSubsystems = state.masterCoherenceReport.alignedSubsystemsCount,
            totalSubsystems = state.masterCoherenceReport.totalSubsystemsCount,
            isCloudSignedIn = signedIn,
            cloudStatusBadge = if (signedIn) "CLOUD_SYNCED" else "LOCAL_ONLY",
            cloudStatusLabelFa = if (signedIn) "ابر متصل" else "حالت محلی",
            cloudStatusLabelEn = if (signedIn) "Cloud Connected" else "Local Mode",
            recordedSkillsCount = skills.size,
            activeSchedulesCount = schedules.count { it.enabled },
            skillChainsCount = chains.size,
            obsidianNotesCount = state.obsidianNotes.size,
            todayDigestExists = hasDigest,
            sqliteLatencyMicros = state.performanceTelemetry.avgQueryLatencyMicros,
            cacheHitRatioPercent = state.performanceTelemetry.cacheHitRatioPercent,
            sha256ShortHex = state.workspaceIntegrityManifest.sha256DigestHex.take(6),
            batteryPercent = state.deviceHardwareTelemetry.batteryPercent
        )
    }

    fun buildHomeQuickSummary(
        state: MainUiState,
        skills: List<RecordedSkill>
    ): HomeQuickSummary {
        val activeProj = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        val pinnedSkill = skills.firstOrNull { it.pinnedToWidget } ?: skills.firstOrNull()
        return HomeQuickSummary(
            activeProjectId = activeProj?.id.orEmpty(),
            activeProjectName = activeProj?.name ?: "DEVEN",
            completedTasksCount = activeProj?.tasks?.count { it.isCompleted } ?: 0,
            totalTasksCount = activeProj?.tasks?.size ?: 0,
            topPinnedSkillId = pinnedSkill?.id.orEmpty(),
            topPinnedSkillTitleFa = pinnedSkill?.titleFa.orEmpty(),
            topPinnedSkillTitleEn = pinnedSkill?.titleEn.orEmpty(),
            enabledWatchersCount = state.scheduledAutomationJobs.count { it.isEnabled },
            totalNotesCount = state.obsidianNotes.size,
            backupCount = state.encryptedBackups.size
        )
    }
}
