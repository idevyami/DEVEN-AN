package com.example.data

import android.util.Log
import com.example.models.ChannelMessage
import com.example.models.CompiledPromptArtifact
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.ContextScope
import com.example.models.EpistemicCertaintyLevel
import com.example.models.ExecutableWorkflowNode
import com.example.models.ExternalAgentTarget
import com.example.models.GeminiSpecialty
import com.example.models.KnowledgePack
import com.example.models.ObsidianVaultNote
import com.example.models.ProjectTask
import com.example.models.RoundtableAgreementDelta
import com.example.models.RoundtableContribution
import com.example.models.RoundtablePhaseState
import com.example.models.RoundtablePhaseStatus
import com.example.models.RoundtablePhaseType
import com.example.models.RoundtableSavedSessionRecord
import com.example.models.SharedChannel
import com.example.models.TaskPriority
import com.example.models.WorkflowNodeCategory
import com.example.models.WorkflowNodeExecutionStatus
import com.example.models.WorkspaceProject
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillBranchCondition
import com.example.skills.SkillCategory
import com.example.skills.SkillChainNode
import com.example.skills.SkillChainWorkflow
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillStepActionType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON serialization/deserialization codecs and zero-leakage log sanitization
 * extracted from [DevenPersistenceManager] for modularity and isolated unit testing.
 */
object DevenJsonSerializationCodec {

    private val BEARER_TOKEN_REGEX = Regex("(?i)bearer\\s+[a-zA-Z0-9_\\-\\.]+")
    private val OPENAI_KEY_REGEX = Regex("sk-[a-zA-Z0-9_\\-]{8,}")
    private val GOOGLE_KEY_REGEX = Regex("AIza[a-zA-Z0-9_\\-]{10,}")
    private val SCOPED_TOKEN_REGEX = Regex("evn_scope_[a-zA-Z0-9_\\-]{6,}")
    private val SECRET_KV_REGEX = Regex("(?i)(api_key|apikey|secret|token)\\s*=\\s*[^\\s&,;]+")

    /**
     * Enforces Part XII & Part XIII Security Boundaries:
     * Never persist or log API keys, bearer tokens, or scoped credentials in cleartext.
     */
    fun sanitizeLogMessage(raw: String): String {
        if (raw.isEmpty()) return raw
        return raw
            .replace(BEARER_TOKEN_REGEX, "Bearer [REDACTED_TOKEN]")
            .replace(OPENAI_KEY_REGEX, "sk-[REDACTED_KEY]")
            .replace(GOOGLE_KEY_REGEX, "AIza[REDACTED_KEY]")
            .replace(SCOPED_TOKEN_REGEX, "evn_scope_[REDACTED_SCOPED_TOKEN]")
            .replace(SECRET_KV_REGEX, "$1=[REDACTED]")
    }

    fun obsidianNotesToJsonArray(notes: List<ObsidianVaultNote>): JSONArray {
        val arr = JSONArray()
        notes.forEach { n ->
            val tagsArr = JSONArray().apply { n.tags.forEach { put(it) } }
            val linksArr = JSONArray().apply { n.wikiLinks.forEach { put(it) } }
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("folder", n.folder)
                    put("tags", tagsArr)
                    put("wikiLinks", linksArr)
                    put("yaml", n.yamlFrontmatter)
                    put("body", n.markdownBody)
                    put("tier", n.syncTier)
                    put("updatedAt", n.updatedAt)
                    put("graphX", n.graphX.toDouble())
                    put("graphY", n.graphY.toDouble())
                    if (n.projectId != null) put("projectId", n.projectId)
                    put("scope", n.scope.name)
                }
            )
        }
        return arr
    }

    fun obsidianNotesFromJsonArray(arr: JSONArray): List<ObsidianVaultNote> {
        val list = mutableListOf<ObsidianVaultNote>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val tagsArr = obj.optJSONArray("tags")
            val tags = mutableListOf<String>()
            if (tagsArr != null) {
                for (t in 0 until tagsArr.length()) tags.add(tagsArr.optString(t))
            }
            val linksArr = obj.optJSONArray("wikiLinks")
            val links = mutableListOf<String>()
            if (linksArr != null) {
                for (l in 0 until linksArr.length()) links.add(linksArr.optString(l))
            }
            list.add(
                ObsidianVaultNote(
                    id = obj.optString("id", "obs_restored_$i"),
                    title = obj.optString("title", "Restored Note"),
                    folder = obj.optString("folder", "01_Knowledge_Graph"),
                    tags = tags.ifEmpty { listOf("#deven/vault", "#obsidian") },
                    wikiLinks = links.ifEmpty { listOf("[[DEVEN-Core-Architecture]]", "[[MCP-Conduit-Bridge]]") },
                    yamlFrontmatter = obj.optString("yaml", "---\ntitle: Restored\n---"),
                    markdownBody = obj.optString("body", ""),
                    syncTier = obj.optString("tier", "TIER 1+2+3 SYNCED"),
                    updatedAt = obj.optString("updatedAt", "2026-11-01"),
                    graphX = obj.optDouble("graphX", 0.35 + (i % 4) * 0.14).toFloat(),
                    graphY = obj.optDouble("graphY", 0.30 + (i % 3) * 0.18).toFloat(),
                    projectId = obj.optString("projectId", "").takeIf { it.isNotBlank() },
                    scope = ContextScope.entries.firstOrNull { it.name == obj.optString("scope", "") }
                        ?: ContextScope.PROJECT
                )
            )
        }
        return list
    }

    fun projectsToJsonArray(projects: List<WorkspaceProject>): JSONArray {
        val arr = JSONArray()
        projects.forEach { proj ->
            val tasksArr = JSONArray()
            proj.tasks.forEach { t ->
                tasksArr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("category", t.category)
                        put("priority", t.priority.name)
                        put("isCompleted", t.isCompleted)
                        put("kanbanStage", t.kanbanStage.name)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", proj.id)
                    put("name", proj.name)
                    put("description", proj.description)
                    put("isActive", proj.isActive)
                    put("tasks", tasksArr)
                }
            )
        }
        return arr
    }

    fun projectsFromJsonArray(arr: JSONArray): List<WorkspaceProject> {
        val list = mutableListOf<WorkspaceProject>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val tasksArr = obj.optJSONArray("tasks")
            val tasks = mutableListOf<ProjectTask>()
            if (tasksArr != null) {
                for (j in 0 until tasksArr.length()) {
                    val tObj = tasksArr.getJSONObject(j)
                    val prioName = tObj.optString("priority", TaskPriority.MEDIUM.name)
                    val prio = TaskPriority.entries.firstOrNull { it.name == prioName } ?: TaskPriority.MEDIUM
                    val completed = tObj.optBoolean("isCompleted", false)
                    val stageName = tObj.optString("kanbanStage", "")
                    val stage = com.example.models.TaskKanbanStage.entries.firstOrNull { it.name == stageName }
                        ?: if (completed) com.example.models.TaskKanbanStage.DONE else com.example.models.TaskKanbanStage.TODO
                    tasks.add(
                        ProjectTask(
                            id = tObj.optString("id", "task_${i}_$j"),
                            title = tObj.optString("title", "Task"),
                            category = tObj.optString("category", "ARCH"),
                            priority = prio,
                            isCompleted = completed || stage == com.example.models.TaskKanbanStage.DONE,
                            kanbanStage = stage
                        )
                    )
                }
            }
            list.add(
                WorkspaceProject(
                    id = obj.optString("id", "proj_$i"),
                    name = obj.optString("name", "Project $i"),
                    description = obj.optString("description", ""),
                    isActive = obj.optBoolean("isActive", i == 0),
                    tasks = tasks
                )
            )
        }
        return list
    }

    fun memoriesToJsonArray(memories: List<KnowledgePack>): JSONArray {
        val arr = JSONArray()
        memories.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("summary", m.summary)
                    put("category", m.category)
                    put("tokenSize", m.tokenSize)
                    put("importanceScore", m.importanceScore.toDouble())
                    put("provenanceBadge", m.provenanceBadge)
                    put("sourceOrigin", m.sourceOrigin)
                    put("isLockedDecision", m.isLockedDecision)
                    put("epistemicLevel", m.epistemicLevel.name)
                    if (m.projectId != null) put("projectId", m.projectId)
                    put("scope", m.scope.name)
                }
            )
        }
        return arr
    }

    fun memoriesFromJsonArray(arr: JSONArray): List<KnowledgePack> {
        val list = mutableListOf<KnowledgePack>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val epName = obj.optString("epistemicLevel", EpistemicCertaintyLevel.OBSERVED_FACT.name)
            val ep = EpistemicCertaintyLevel.entries.firstOrNull { it.name == epName }
                ?: EpistemicCertaintyLevel.OBSERVED_FACT
            list.add(
                KnowledgePack(
                    id = obj.optString("id", "mem_$i"),
                    title = obj.optString("title", "Memory"),
                    summary = obj.optString("summary", ""),
                    category = obj.optString("category", "ARCHITECTURE"),
                    tokenSize = obj.optString("tokenSize", "1.4K tokens"),
                    importanceScore = obj.optDouble("importanceScore", 0.92).toFloat(),
                    provenanceBadge = obj.optString("provenanceBadge", "ESTABLISHED_DECISION"),
                    sourceOrigin = obj.optString("sourceOrigin", "Project Vault"),
                    isLockedDecision = obj.optBoolean("isLockedDecision", true),
                    epistemicLevel = ep,
                    projectId = obj.optString("projectId", "").takeIf { it.isNotBlank() },
                    scope = ContextScope.entries.firstOrNull { it.name == obj.optString("scope", "") }
                        ?: ContextScope.PROJECT
                )
            )
        }
        return list
    }

    fun compiledPromptsToJsonArray(prompts: List<CompiledPromptArtifact>): JSONArray {
        val arr = JSONArray()
        prompts.take(25).forEach { p ->
            val memIds = JSONArray().apply { p.includedMemoryIds.forEach { put(it) } }
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("targetAgent", p.targetAgent.name)
                    put("rawDirective", p.rawDirective)
                    put("compiledContent", p.compiledContent)
                    put("includedMemoryIds", memIds)
                    put("estimatedTokens", p.estimatedTokens)
                    put("qualityScore", p.qualityScore)
                    put("versionTag", p.versionTag)
                    put("timestamp", p.timestamp)
                }
            )
        }
        return arr
    }

    fun compiledPromptsFromJsonArray(arr: JSONArray): List<CompiledPromptArtifact> {
        val list = mutableListOf<CompiledPromptArtifact>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val targetName = obj.optString("targetAgent", ExternalAgentTarget.CLAUDE_CODE.name)
            val target = ExternalAgentTarget.entries.firstOrNull { it.name == targetName }
                ?: ExternalAgentTarget.CLAUDE_CODE
            val memArr = obj.optJSONArray("includedMemoryIds")
            val memIds = mutableListOf<String>()
            if (memArr != null) {
                for (m in 0 until memArr.length()) memIds.add(memArr.optString(m))
            }
            list.add(
                CompiledPromptArtifact(
                    id = obj.optString("id", "prompt_$i"),
                    title = obj.optString("title", "Compiled Prompt"),
                    targetAgent = target,
                    rawDirective = obj.optString("rawDirective", ""),
                    compiledContent = obj.optString("compiledContent", ""),
                    includedMemoryIds = memIds,
                    estimatedTokens = obj.optInt("estimatedTokens", 420),
                    qualityScore = obj.optInt("qualityScore", 96),
                    versionTag = obj.optString("versionTag", "v1.0"),
                    timestamp = obj.optString("timestamp", "12:00:00")
                )
            )
        }
        return list
    }

    fun serializeWorkflowNodesToJson(nodes: List<ExecutableWorkflowNode>): String {
        val arr = JSONArray()
        nodes.forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("orderIndex", n.orderIndex)
                    put("category", n.category.name)
                    put("titleFa", n.titleFa)
                    put("titleEn", n.titleEn)
                    put("assignedTarget", n.assignedTarget)
                    put("requiresHumanApproval", n.requiresHumanApproval)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeWorkflowNodesFromJson(
        jsonStr: String,
        fallback: List<ExecutableWorkflowNode>
    ): List<ExecutableWorkflowNode> {
        if (jsonStr.isBlank()) return fallback
        return try {
            val arr = JSONArray(jsonStr)
            if (arr.length() == 0) return fallback
            val list = mutableListOf<ExecutableWorkflowNode>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val catName = obj.optString("category", WorkflowNodeCategory.START_DIRECTIVE.name)
                val cat = WorkflowNodeCategory.entries.firstOrNull { it.name == catName }
                    ?: WorkflowNodeCategory.START_DIRECTIVE
                list.add(
                    ExecutableWorkflowNode(
                        id = obj.optString("id", "node_restored_$i"),
                        orderIndex = obj.optInt("orderIndex", i + 1),
                        category = cat,
                        titleFa = obj.optString("titleFa", "گره بازیابی‌شده"),
                        titleEn = obj.optString("titleEn", "Restored Node"),
                        assignedTarget = obj.optString("assignedTarget", "Gemini 4"),
                        requiresHumanApproval = obj.optBoolean("requiresHumanApproval", false),
                        status = WorkflowNodeExecutionStatus.IDLE,
                        outputSummaryFa = "",
                        outputSummaryEn = "",
                        retryCount = 0
                    )
                )
            }
            list
        } catch (e: Exception) {
            Log.w("DevenJsonCodec", "Failed parsing persisted JSON array, using fallback", e)
            fallback
        }
    }

    fun channelsToJsonArray(channels: List<SharedChannel>): JSONArray {
        val arr = JSONArray()
        channels.forEach { ch ->
            val partsArr = JSONArray().apply { ch.participants.forEach { put(it) } }
            val msgsArr = JSONArray()
            ch.messages.takeLast(40).forEach { msg ->
                msgsArr.put(
                    JSONObject().apply {
                        put("id", msg.id)
                        put("senderName", msg.senderName)
                        put("senderRole", msg.senderRole)
                        put("content", msg.content)
                        put("timestamp", msg.timestamp)
                        put("isAgent", msg.isAgent)
                        put("specialty", msg.specialty.name)
                        put("idempotencyKey", msg.idempotencyKey)
                        put("scopedTokenUsed", msg.scopedTokenUsed)
                        put("deliveryTransport", msg.deliveryTransport)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", ch.id)
                    put("name", ch.name)
                    put("description", ch.description)
                    put("turnPolicy", ch.turnPolicy)
                    put("participants", partsArr)
                    put("messages", msgsArr)
                    put("projectId", ch.projectId)
                    put("isolationScope", ch.isolationScope)
                }
            )
        }
        return arr
    }

    fun channelsFromJsonArray(arr: JSONArray): List<SharedChannel> {
        val list = mutableListOf<SharedChannel>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val partsArr = obj.optJSONArray("participants")
            val parts = mutableListOf<String>()
            if (partsArr != null) {
                for (p in 0 until partsArr.length()) parts.add(partsArr.optString(p))
            }
            val msgsArr = obj.optJSONArray("messages")
            val msgs = mutableListOf<ChannelMessage>()
            if (msgsArr != null) {
                for (m in 0 until msgsArr.length()) {
                    val mObj = msgsArr.getJSONObject(m)
                    val specName = mObj.optString("specialty", GeminiSpecialty.ORCHESTRATOR.name)
                    val spec = GeminiSpecialty.entries.firstOrNull { it.name == specName }
                        ?: GeminiSpecialty.ORCHESTRATOR
                    msgs.add(
                        ChannelMessage(
                            id = mObj.optString("id", "msg_${i}_$m"),
                            senderName = mObj.optString("senderName", "Specialist"),
                            senderRole = mObj.optString("senderRole", "AGENT"),
                            content = mObj.optString("content", ""),
                            timestamp = mObj.optString("timestamp", "12:00:00"),
                            isAgent = mObj.optBoolean("isAgent", true),
                            specialty = spec,
                            idempotencyKey = mObj.optString("idempotencyKey", ""),
                            scopedTokenUsed = mObj.optString("scopedTokenUsed", "INTERNAL_KERNEL"),
                            deliveryTransport = mObj.optString("deliveryTransport", "INTERNAL_BUS")
                        )
                    )
                }
            }
            list.add(
                SharedChannel(
                    id = obj.optString("id", "chan_$i"),
                    name = obj.optString("name", "Channel $i"),
                    description = obj.optString("description", ""),
                    turnPolicy = obj.optString("turnPolicy", "ROUND_ROBIN"),
                    participants = parts,
                    messages = msgs,
                    projectId = obj.optString("projectId", "proj_deven_core"),
                    isolationScope = obj.optString("isolationScope", "PROJECT_ISOLATED • NO_ADMIN_TOKEN")
                )
            )
        }
        return list
    }

    fun userPreferencesToJson(prefs: UserAppPreferences): JSONObject = JSONObject().apply {
        put("isDarkTheme", prefs.isDarkTheme)
        put("isPersian", prefs.isPersian)
        put("isAdvancedProMode", prefs.isAdvancedProMode)
        put("activeCommandRouteName", prefs.activeCommandRouteName)
        put("activeProjectId", prefs.activeProjectId)
        put("hasCompletedOnboarding", prefs.hasCompletedOnboarding)
        put("aiResponseStyleName", prefs.aiResponseStyleName)
        put("isDeveloperDiagnosticsEnabled", prefs.isDeveloperDiagnosticsEnabled)
        put("accessibilityDisclosureAccepted", prefs.accessibilityDisclosureAccepted)
    }

    fun userPreferencesFromJson(obj: JSONObject): UserAppPreferences = UserAppPreferences(
        isDarkTheme = obj.optBoolean("isDarkTheme", true),
        isPersian = obj.optBoolean("isPersian", true),
        isAdvancedProMode = obj.optBoolean("isAdvancedProMode", false),
        activeCommandRouteName = obj.optString("activeCommandRouteName", ""),
        activeProjectId = obj.optString("activeProjectId", ""),
        hasCompletedOnboarding = obj.optBoolean("hasCompletedOnboarding", false),
        aiResponseStyleName = obj.optString("aiResponseStyleName", "BALANCED"),
        isDeveloperDiagnosticsEnabled = obj.optBoolean("isDeveloperDiagnosticsEnabled", false),
        accessibilityDisclosureAccepted = obj.optBoolean("accessibilityDisclosureAccepted", false)
    )

    fun recordedSkillsToJsonArray(skills: List<RecordedSkill>): JSONArray {
        val arr = JSONArray()
        skills.forEach { skill ->
            val paramsArr = JSONArray()
            skill.parameters.forEach { p ->
                paramsArr.put(
                    JSONObject().apply {
                        put("key", p.key)
                        put("labelFa", p.labelFa)
                        put("labelEn", p.labelEn)
                        put("defaultValue", p.defaultValue)
                        put("required", p.required)
                    }
                )
            }
            val stepsArr = JSONArray()
            skill.steps.forEach { st ->
                stepsArr.put(
                    JSONObject().apply {
                        put("id", st.id)
                        put("orderIndex", st.orderIndex)
                        put("actionType", st.actionType.name)
                        put("titleFa", st.titleFa)
                        put("titleEn", st.titleEn)
                        put("targetAppOrControl", st.targetAppOrControl)
                        put("payloadTemplate", st.payloadTemplate)
                        put("requiresApproval", st.requiresApproval)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", skill.id)
                    put("slug", skill.slug)
                    put("titleFa", skill.titleFa)
                    put("titleEn", skill.titleEn)
                    put("descriptionFa", skill.descriptionFa)
                    put("descriptionEn", skill.descriptionEn)
                    put("category", skill.category.name)
                    put("voiceTriggerPhrase", skill.voiceTriggerPhrase)
                    put("sourceOrigin", skill.sourceOrigin)
                    put("parameters", paramsArr)
                    put("steps", stepsArr)
                    put("compiledSkillMarkdown", skill.compiledSkillMarkdown)
                    put("runsCount", skill.runsCount)
                    put("pinnedToWidget", skill.pinnedToWidget)
                    put("scheduledEnabled", skill.scheduledEnabled)
                    put("syncedToCloud", skill.syncedToCloud)
                    put("updatedAt", skill.updatedAt)
                }
            )
        }
        return arr
    }

    fun recordedSkillsFromJsonArray(arr: JSONArray): List<RecordedSkill> {
        val list = mutableListOf<RecordedSkill>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val catName = obj.optString("category", SkillCategory.AI_WORKFLOW.name)
            val category = SkillCategory.entries.firstOrNull { it.name == catName }
                ?: SkillCategory.AI_WORKFLOW
            val paramsArr = obj.optJSONArray("parameters")
            val params = mutableListOf<SkillParameterSpec>()
            if (paramsArr != null) {
                for (pIdx in 0 until paramsArr.length()) {
                    val pObj = paramsArr.getJSONObject(pIdx)
                    params.add(
                        SkillParameterSpec(
                            key = pObj.optString("key", "param_$pIdx"),
                            labelFa = pObj.optString("labelFa", ""),
                            labelEn = pObj.optString("labelEn", ""),
                            defaultValue = pObj.optString("defaultValue", ""),
                            required = pObj.optBoolean("required", true)
                        )
                    )
                }
            }
            val stepsArr = obj.optJSONArray("steps")
            val steps = mutableListOf<RecordedSkillStep>()
            if (stepsArr != null) {
                for (sIdx in 0 until stepsArr.length()) {
                    val sObj = stepsArr.getJSONObject(sIdx)
                    val actionName = sObj.optString("actionType", SkillStepActionType.LAUNCH_APP_OR_DEEPLINK.name)
                    val actionType = SkillStepActionType.entries.firstOrNull { it.name == actionName }
                        ?: SkillStepActionType.LAUNCH_APP_OR_DEEPLINK
                    steps.add(
                        RecordedSkillStep(
                            id = sObj.optString("id", "step_${i}_$sIdx"),
                            orderIndex = sObj.optInt("orderIndex", sIdx + 1),
                            actionType = actionType,
                            titleFa = sObj.optString("titleFa", ""),
                            titleEn = sObj.optString("titleEn", ""),
                            targetAppOrControl = sObj.optString("targetAppOrControl", ""),
                            payloadTemplate = sObj.optString("payloadTemplate", ""),
                            requiresApproval = sObj.optBoolean("requiresApproval", false)
                        )
                    )
                }
            }
            list.add(
                RecordedSkill(
                    id = obj.optString("id", "skill_restored_$i"),
                    slug = obj.optString("slug", "skill-$i"),
                    titleFa = obj.optString("titleFa", "مهارت بازیابی‌شده"),
                    titleEn = obj.optString("titleEn", "Restored Skill"),
                    descriptionFa = obj.optString("descriptionFa", ""),
                    descriptionEn = obj.optString("descriptionEn", ""),
                    category = category,
                    voiceTriggerPhrase = obj.optString("voiceTriggerPhrase", ""),
                    sourceOrigin = obj.optString("sourceOrigin", "INTERACTIVE_REC"),
                    parameters = params,
                    steps = steps,
                    compiledSkillMarkdown = obj.optString("compiledSkillMarkdown", ""),
                    runsCount = obj.optInt("runsCount", 0),
                    pinnedToWidget = obj.optBoolean("pinnedToWidget", false),
                    scheduledEnabled = obj.optBoolean("scheduledEnabled", false),
                    syncedToCloud = obj.optBoolean("syncedToCloud", false),
                    updatedAt = obj.optString("updatedAt", "12:00:00")
                )
            )
        }
        return list
    }

    fun consoleMessagesToJsonArray(
        messages: List<ConsoleMessage>,
        maxCount: Int = DevenPersistenceManager.MAX_CONSOLE_MESSAGES
    ): JSONArray {
        val bounded = messages.takeLast(maxCount.coerceAtLeast(1))
        val arr = JSONArray()
        bounded.forEach { msg ->
            val citationsArr = JSONArray().apply {
                msg.webCitations.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("title", c.title)
                            put("uri", c.uri)
                            put("domain", c.domain)
                        }
                    )
                }
            }
            val queriesArr = JSONArray().apply { msg.webSearchQueries.forEach { put(it) } }
            val actionItemsArr = JSONArray().apply { msg.extractedActionItems.forEach { put(it) } }
            arr.put(
                JSONObject().apply {
                    put("id", msg.id)
                    put("sender", msg.sender)
                    put("content", sanitizeLogMessage(msg.content))
                    put("timestamp", msg.timestamp)
                    put("isUser", msg.isUser)
                    put("actionTitle", msg.actionTitle ?: "")
                    put("actionBadge", msg.actionBadge ?: "")
                    put("codeSnippet", msg.codeSnippet ?: "")
                    put("isPinned", msg.isPinned)
                    put("webCitations", citationsArr)
                    put("webSearchQueries", queriesArr)
                    put("extractedActionItems", actionItemsArr)
                }
            )
        }
        return arr
    }

    fun consoleMessagesFromJsonArray(arr: JSONArray): List<ConsoleMessage> {
        val list = mutableListOf<ConsoleMessage>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val citations = mutableListOf<com.example.models.WebCitationSource>()
            val cArr = obj.optJSONArray("webCitations")
            if (cArr != null) {
                for (cIdx in 0 until cArr.length()) {
                    val cObj = cArr.optJSONObject(cIdx) ?: continue
                    val uri = cObj.optString("uri", "").ifBlank { cObj.optString("url", "") }
                    if (uri.isNotBlank()) {
                        citations.add(
                            com.example.models.WebCitationSource(
                                title = cObj.optString("title", uri),
                                uri = uri,
                                domain = cObj.optString("domain", "")
                            )
                        )
                    }
                }
            }
            val queries = mutableListOf<String>()
            val qArr = obj.optJSONArray("webSearchQueries")
            if (qArr != null) {
                for (qIdx in 0 until qArr.length()) {
                    val q = qArr.optString(qIdx, "").trim()
                    if (q.isNotEmpty()) queries.add(q)
                }
            }
            val extractedItems = mutableListOf<String>()
            val eArr = obj.optJSONArray("extractedActionItems")
            if (eArr != null) {
                for (eIdx in 0 until eArr.length()) {
                    val item = eArr.optString(eIdx, "").trim()
                    if (item.isNotEmpty()) extractedItems.add(item)
                }
            }
            list.add(
                ConsoleMessage(
                    id = obj.optString("id", "msg_restored_$i"),
                    sender = obj.optString("sender", "DEVEN"),
                    content = obj.optString("content", ""),
                    timestamp = obj.optString("timestamp", "12:00:00"),
                    isUser = obj.optBoolean("isUser", false),
                    actionTitle = obj.optString("actionTitle", "").ifBlank { null },
                    actionBadge = obj.optString("actionBadge", "").ifBlank { null },
                    codeSnippet = obj.optString("codeSnippet", "").ifBlank { null },
                    isPinned = obj.optBoolean("isPinned", false),
                    webCitations = citations,
                    webSearchQueries = queries,
                    extractedActionItems = extractedItems
                )
            )
        }
        return list.takeLast(DevenPersistenceManager.MAX_CONSOLE_MESSAGES)
    }

    fun chatThreadsToJsonArray(
        threads: List<ConsoleChatThread>,
        maxThreads: Int = DevenPersistenceManager.MAX_CHAT_THREADS
    ): JSONArray {
        val arr = JSONArray()
        threads.take(maxThreads.coerceAtLeast(1)).forEach { thread ->
            arr.put(
                JSONObject().apply {
                    put("id", thread.id)
                    put("title", sanitizeLogMessage(thread.title))
                    put("updatedAt", thread.updatedAt)
                    put("isActive", thread.isActive)
                    put("folder", thread.folder.ifBlank { "General" })
                    put("isPinned", thread.isPinned)
                    put("colorTag", thread.colorTag.ifBlank { "DEFAULT" })
                    put("isArchived", thread.isArchived)
                    put("messages", consoleMessagesToJsonArray(thread.messages, DevenPersistenceManager.MAX_CONSOLE_MESSAGES))
                }
            )
        }
        return arr
    }

    fun chatThreadsFromJsonArray(arr: JSONArray): List<ConsoleChatThread> {
        val list = mutableListOf<ConsoleChatThread>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val msgsArr = obj.optJSONArray("messages")
            val msgs = if (msgsArr != null) consoleMessagesFromJsonArray(msgsArr) else emptyList()
            list.add(
                ConsoleChatThread(
                    id = obj.optString("id", "thread_restored_$i"),
                    title = obj.optString("title", "Thread ${i + 1}").ifBlank { "Thread ${i + 1}" },
                    updatedAt = obj.optString("updatedAt", "12:00:00"),
                    messages = msgs,
                    isActive = obj.optBoolean("isActive", i == 0),
                    folder = obj.optString("folder", "General").ifBlank { "General" },
                    isPinned = obj.optBoolean("isPinned", false),
                    colorTag = obj.optString("colorTag", "DEFAULT").ifBlank { "DEFAULT" },
                    isArchived = obj.optBoolean("isArchived", false)
                )
            )
        }
        return list.take(DevenPersistenceManager.MAX_CHAT_THREADS)
    }

    fun skillChainsToJsonArray(chains: List<SkillChainWorkflow>): JSONArray {
        val arr = JSONArray()
        chains.forEach { chain ->
            val nodesArr = JSONArray()
            chain.nodes.forEach { node ->
                nodesArr.put(
                    JSONObject().apply {
                        put("id", node.id)
                        put("orderIndex", node.orderIndex)
                        put("skillId", node.skillId)
                        put("branchCondition", node.branchCondition.name)
                        put("conditionKeyword", node.conditionKeyword)
                        put("paramMappingJson", node.paramMappingJson)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", chain.id)
                    put("titleFa", chain.titleFa)
                    put("titleEn", chain.titleEn)
                    put("descriptionFa", chain.descriptionFa)
                    put("descriptionEn", chain.descriptionEn)
                    put("runsCount", chain.runsCount)
                    put("lastExecutedAt", chain.lastExecutedAt)
                    put("nodes", nodesArr)
                }
            )
        }
        return arr
    }

    fun skillChainsFromJsonArray(arr: JSONArray): List<SkillChainWorkflow> {
        val list = mutableListOf<SkillChainWorkflow>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val nodesArr = obj.optJSONArray("nodes")
            val nodes = mutableListOf<SkillChainNode>()
            if (nodesArr != null) {
                for (nIdx in 0 until nodesArr.length()) {
                    val nObj = nodesArr.getJSONObject(nIdx)
                    val condName = nObj.optString("branchCondition", SkillBranchCondition.IF_PREV_SUCCESS.name)
                    val cond = SkillBranchCondition.entries.firstOrNull { it.name == condName }
                        ?: SkillBranchCondition.IF_PREV_SUCCESS
                    nodes.add(
                        SkillChainNode(
                            id = nObj.optString("id", "cnode_${i}_$nIdx"),
                            orderIndex = nObj.optInt("orderIndex", nIdx + 1),
                            skillId = nObj.optString("skillId", ""),
                            branchCondition = cond,
                            conditionKeyword = nObj.optString("conditionKeyword", ""),
                            paramMappingJson = nObj.optString("paramMappingJson", "")
                        )
                    )
                }
            }
            list.add(
                SkillChainWorkflow(
                    id = obj.optString("id", "chain_restored_$i"),
                    titleFa = obj.optString("titleFa", "زنجیره مهارت"),
                    titleEn = obj.optString("titleEn", "Skill Chain"),
                    descriptionFa = obj.optString("descriptionFa", ""),
                    descriptionEn = obj.optString("descriptionEn", ""),
                    nodes = nodes,
                    runsCount = obj.optInt("runsCount", 0),
                    lastExecutedAt = obj.optString("lastExecutedAt", "—")
                )
            )
        }
        return list
    }

    fun roundtableHistoryToJsonArray(
        sessions: List<RoundtableSavedSessionRecord>,
        maxCount: Int = DevenPersistenceManager.MAX_ROUNDTABLE_HISTORY
    ): JSONArray {
        val arr = JSONArray()
        sessions.take(maxCount.coerceAtLeast(1)).forEach { rec ->
            val dissentArr = JSONArray().apply { rec.dissentNotes.forEach { put(it) } }
            val stepsArr = JSONArray().apply { rec.actionableNextSteps.forEach { put(it) } }
            val agentsArr = JSONArray().apply { rec.enabledAgentIds.forEach { put(it) } }
            val phasesArr = JSONArray().apply {
                rec.phases.forEach { ph ->
                    val contribsArr = JSONArray().apply {
                        ph.contributions.forEach { c ->
                            put(
                                JSONObject().apply {
                                    put("id", c.id)
                                    put("agentId", c.agentId)
                                    put("agentName", c.agentName)
                                    put("roleBadge", c.roleBadge)
                                    put("phase", c.phase.name)
                                    put("headline", c.headline)
                                    put("argumentBody", sanitizeLogMessage(c.argumentBody))
                                    put("targetAgentId", c.targetAgentId ?: "")
                                    put("targetAgentName", c.targetAgentName ?: "")
                                    put("agreementDelta", c.agreementDelta.name)
                                    put("confidencePercent", c.confidencePercent)
                                    put("timestamp", c.timestamp)
                                }
                            )
                        }
                    }
                    put(
                        JSONObject().apply {
                            put("phase", ph.phase.name)
                            put("status", ph.status.name)
                            put("progress", ph.progress.toDouble())
                            put("phaseSummary", sanitizeLogMessage(ph.phaseSummary))
                            put("durationMs", ph.durationMs)
                            put("contributions", contribsArr)
                        }
                    )
                }
            }
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("topic", sanitizeLogMessage(rec.topic))
                    put("savedAt", rec.savedAt)
                    put("consensusScorePercent", rec.consensusScorePercent)
                    put("finalVerdict", sanitizeLogMessage(rec.finalVerdict))
                    put("dissentNotes", dissentArr)
                    put("actionableNextSteps", stepsArr)
                    put("enabledAgentIds", agentsArr)
                    put("phases", phasesArr)
                }
            )
        }
        return arr
    }

    fun roundtableHistoryFromJsonArray(arr: JSONArray): List<RoundtableSavedSessionRecord> {
        val list = mutableListOf<RoundtableSavedSessionRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val dissent = mutableListOf<String>()
            obj.optJSONArray("dissentNotes")?.let { a ->
                for (j in 0 until a.length()) a.optString(j).takeIf { it.isNotBlank() }?.let(dissent::add)
            }
            val steps = mutableListOf<String>()
            obj.optJSONArray("actionableNextSteps")?.let { a ->
                for (j in 0 until a.length()) a.optString(j).takeIf { it.isNotBlank() }?.let(steps::add)
            }
            val agentIds = mutableListOf<String>()
            obj.optJSONArray("enabledAgentIds")?.let { a ->
                for (j in 0 until a.length()) a.optString(j).takeIf { it.isNotBlank() }?.let(agentIds::add)
            }
            val phases = mutableListOf<RoundtablePhaseState>()
            obj.optJSONArray("phases")?.let { pArr ->
                for (pIdx in 0 until pArr.length()) {
                    val pObj = pArr.optJSONObject(pIdx) ?: continue
                    val pType = RoundtablePhaseType.entries.firstOrNull { it.name == pObj.optString("phase") }
                        ?: RoundtablePhaseType.entries.getOrElse(pIdx) { RoundtablePhaseType.PROPOSAL }
                    val pStatus = RoundtablePhaseStatus.entries.firstOrNull { it.name == pObj.optString("status") }
                        ?: RoundtablePhaseStatus.COMPLETED
                    val contribs = mutableListOf<RoundtableContribution>()
                    pObj.optJSONArray("contributions")?.let { cArr ->
                        for (cIdx in 0 until cArr.length()) {
                            val cObj = cArr.optJSONObject(cIdx) ?: continue
                            val delta = RoundtableAgreementDelta.entries.firstOrNull {
                                it.name == cObj.optString("agreementDelta")
                            } ?: RoundtableAgreementDelta.NEUTRAL
                            contribs.add(
                                RoundtableContribution(
                                    id = cObj.optString("id", "rt_c_${i}_${pIdx}_$cIdx"),
                                    agentId = cObj.optString("agentId", "agent_architect"),
                                    agentName = cObj.optString("agentName", "Agent"),
                                    roleBadge = cObj.optString("roleBadge", "AI"),
                                    phase = pType,
                                    headline = cObj.optString("headline", ""),
                                    argumentBody = cObj.optString("argumentBody", ""),
                                    targetAgentId = cObj.optString("targetAgentId", "").ifBlank { null },
                                    targetAgentName = cObj.optString("targetAgentName", "").ifBlank { null },
                                    agreementDelta = delta,
                                    confidencePercent = cObj.optInt("confidencePercent", 85),
                                    timestamp = cObj.optString("timestamp", "")
                                )
                            )
                        }
                    }
                    phases.add(
                        RoundtablePhaseState(
                            phase = pType,
                            status = pStatus,
                            progress = pObj.optDouble("progress", 1.0).toFloat().coerceIn(0f, 1f),
                            contributions = contribs,
                            phaseSummary = pObj.optString("phaseSummary", ""),
                            durationMs = pObj.optLong("durationMs", 0L)
                        )
                    )
                }
            }
            list.add(
                RoundtableSavedSessionRecord(
                    id = obj.optString("id", "rt_saved_$i"),
                    topic = obj.optString("topic", ""),
                    savedAt = obj.optString("savedAt", ""),
                    consensusScorePercent = obj.optInt("consensusScorePercent", 0),
                    finalVerdict = obj.optString("finalVerdict", ""),
                    dissentNotes = dissent,
                    actionableNextSteps = steps,
                    enabledAgentIds = agentIds,
                    phases = phases
                )
            )
        }
        return list.take(DevenPersistenceManager.MAX_ROUNDTABLE_HISTORY)
    }
}
