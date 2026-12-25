package com.example.viewmodel

import com.example.cloud.DevenLiveIntelligenceGateway
import com.example.cloud.FirebaseDevenLiveIntelligenceGateway
import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import com.example.mcp.McpTransportClient
import com.example.mcp.RealMcpHttpJsonRpcClient
import com.example.mcp.UnifiedMcpGateway
import com.example.models.CompiledPromptArtifact
import com.example.models.NotebookLmSourceBundle
import com.example.models.ObservabilityEventCategory
import com.example.models.ObsidianVaultNote
import com.example.models.PipelineSyncEvent
import com.example.models.PromptRevisionSnapshot
import com.example.models.SpatialPlaceMode
import com.example.models.UnifiedLivePipelineState
import com.example.models.VaultRagUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

/**
 * Unified Cross-Subsystem Auto-Pipeline & Live Intelligence Coordinator.
 * Connects Knowledge Vault (FTS4 + RAG + Enrichment + NotebookLM), Prompt Forge (Live Gemini),
 * Conduit MCP Bridge (Real HTTP JSON-RPC 2.0), Projects (Live AI Task Decomposition),
 * 9-App Council, Workflow DAG, Skill Chains, and Artemis into one shared memory bus.
 */
internal class MainLivePipelineCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState
    private val timeFormat get() = vm.timeFormat

    private val defaultGateway: DevenLiveIntelligenceGateway = FirebaseDevenLiveIntelligenceGateway()
    private val defaultMcpClient: McpTransportClient = RealMcpHttpJsonRpcClient()

    internal var intelligenceGatewayOverrideForTest: DevenLiveIntelligenceGateway? = null
    internal var mcpClientOverrideForTest: McpTransportClient? = null

    internal val intelligenceGateway: DevenLiveIntelligenceGateway
        get() = intelligenceGatewayOverrideForTest ?: defaultGateway

    internal val mcpTransportClient: McpTransportClient
        get() = mcpClientOverrideForTest ?: defaultMcpClient

    internal val unifiedMcpGateway: UnifiedMcpGateway
        get() = UnifiedMcpGateway(transportClient = mcpTransportClient)

    private val _pipelineState = MutableStateFlow(UnifiedLivePipelineState())
    val pipelineState: StateFlow<UnifiedLivePipelineState> = _pipelineState.asStateFlow()

    private var ragJob: Job? = null
    private var enrichJob: Job? = null
    private var notebookLmJob: Job? = null
    private var forgeJob: Job? = null
    private var mcpJob: Job? = null
    private var projectDecomposeJob: Job? = null

    fun cancelJobs() {
        ragJob?.cancel()
        enrichJob?.cancel()
        notebookLmJob?.cancel()
        forgeJob?.cancel()
        mcpJob?.cancel()
        projectDecomposeJob?.cancel()
    }

    fun toggleAutoPipelineSync(enabled: Boolean) {
        _pipelineState.update { it.copy(autoPipelineEnabled = enabled) }
        val isFa = _uiState.value.isPersian
        vm.notifyBanner(
            if (enabled) {
                if (isFa) "خط لوله خودکار حافظه مشترک خزانه فعال شد." else "Shared Vault Auto-Pipeline enabled."
            } else {
                if (isFa) "همگام‌سازی خودکار خط لوله متوقف شد (حالت دستی)." else "Auto-Pipeline sync paused (manual mode)."
            }
        )
    }

    fun setCouncilAiError(error: String?) {
        _pipelineState.update { it.copy(councilAiError = error) }
    }

    fun setWorkflowLiveError(error: String?) {
        _pipelineState.update { it.copy(workflowLiveError = error) }
    }

    fun setOrchestrationLiveError(error: String?) {
        _pipelineState.update { it.copy(orchestrationLiveError = error) }
    }

    fun setChannelsLiveError(error: String?) {
        _pipelineState.update { it.copy(channelsLiveError = error) }
    }

    fun setAutopilotLiveError(error: String?) {
        _pipelineState.update { it.copy(autopilotLiveError = error) }
    }

    fun recordModelTelemetry(modelId: String, usedFallback: Boolean) {
        _pipelineState.update {
            it.copy(
                activeModelId = modelId,
                lastAiUsedFallback = usedFallback
            )
        }
        _uiState.update { state ->
            state.copy(
                aiRequestTelemetry = state.aiRequestTelemetry.copy(
                    activeModelId = modelId,
                    usedFallbackOnLastRequest = usedFallback,
                    rateLimitStateBadge = if (usedFallback) {
                        "FAILOVER ($modelId)"
                    } else {
                        "HEALTHY (GEMINI 4 LIVE)"
                    }
                )
            )
        }
    }

    fun setPromptChainLiveState(loading: Boolean, error: String? = null) {
        _pipelineState.update { it.copy(promptChainLoading = loading, promptChainError = error) }
    }

    fun setSeamlessPipelineLiveState(loading: Boolean, error: String? = null) {
        _pipelineState.update { it.copy(seamlessPipelineLoading = loading, seamlessPipelineError = error) }
    }

    fun setDaisyChainLiveState(loading: Boolean, error: String? = null) {
        _pipelineState.update { it.copy(daisyChainLoading = loading, daisyChainError = error) }
    }

    fun setGitHubInspectLiveState(loading: Boolean, error: String? = null) {
        _pipelineState.update { it.copy(githubInspectLoading = loading, githubInspectError = error) }
    }

    fun setBackgroundThinkingError(error: String?) {
        _pipelineState.update { it.copy(backgroundThinkingError = error) }
    }

    fun setSteroidsAiStatus(loading: Boolean, error: String? = null, summary: String? = null) {
        _pipelineState.update { st ->
            st.copy(
                steroidsAiLoading = loading,
                steroidsLiveError = error,
                steroidsLastAiSummary = summary ?: st.steroidsLastAiSummary
            )
        }
    }

    /**
     * Retrieves the highest-signal shared Knowledge Vault + Active Project + Council context
     * using SQLite FTS4 so every Gemini call across Council, Forge, Projects, DAG & Console
     * is automatically grounded in the user's real workspace knowledge.
     */
    fun buildSharedVaultContextPack(query: String, maxChars: Int = 2400): Pair<String, Int> {
        val snap = _uiState.value
        val activeProj = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
        DevenAdvancedSystemsEngine.rebuildFtsIndex(
            notes = snap.obsidianNotes,
            memories = snap.memories,
            prompts = snap.compiledPrompts,
            projects = snap.projects
        )
        val ftsHits = if (query.isNotBlank()) {
            DevenAdvancedSystemsEngine.searchFtsIndex(
                rawQuery = query,
                categoryFilter = "ALL",
                stateFallback = snap
            ).take(6)
        } else {
            emptyList()
        }

        val topNotes = if (ftsHits.any { it.category == "OBSIDIAN" }) {
            val hitIds = ftsHits.filter { it.category == "OBSIDIAN" }.map { it.docId }.toSet()
            snap.obsidianNotes.filter { it.id in hitIds } +
                snap.obsidianNotes.filter { it.id !in hitIds }.take(2)
        } else {
            snap.obsidianNotes.take(4)
        }

        var sourceCount = 0
        val contextText = buildString {
            if (activeProj != null) {
                sourceCount++
                appendLine("Active Project: ${activeProj.name} (${activeProj.tasks.count { !it.isCompleted }} open / ${activeProj.tasks.size} total tasks)")
                activeProj.tasks.take(5).forEach { t ->
                    val status = if (t.isCompleted) "DONE" else "OPEN"
                    appendLine("  - [$status/${t.priority.name}] ${t.title}")
                }
            }
            if (topNotes.isNotEmpty()) {
                appendLine("\nShared Obsidian Vault Notes:")
                topNotes.take(4).forEach { note ->
                    sourceCount++
                    appendLine("### [[${note.title}]] (${note.folder}) ${note.tags.joinToString(" ")}")
                    appendLine(note.markdownBody.take(420))
                }
            }
            if (ftsHits.isNotEmpty()) {
                appendLine("\nFTS4 Matched Snippets:")
                ftsHits.take(4).forEach { hit ->
                    sourceCount++
                    appendLine("- [${hit.category}] ${hit.title}: ${hit.snippet.take(180)}")
                }
            }
            if (snap.councilUnifiedVerdict.isNotBlank()) {
                sourceCount++
                appendLine("\nLatest AI Council Verdict:")
                appendLine(snap.councilUnifiedVerdict.take(450))
            }
        }.take(maxChars).trim()

        _pipelineState.update { it.copy(contextInjectionsCount = it.contextInjectionsCount + 1) }
        return Pair(contextText, sourceCount)
    }

    /**
     * Publishes verified live outputs from ANY subsystem (Council, Forge, Workflow DAG,
     * Skill Chains, Live MCP, Artemis) directly into the Shared Obsidian Knowledge Vault
     * and refreshes FTS4 so all other subsystems immediately benefit.
     */
    fun publishOutputToSharedVaultPipeline(
        sourceSubsystem: String,
        title: String,
        markdownContent: String,
        tags: List<String> = emptyList(),
        wikiLinks: List<String> = emptyList(),
        folder: String = "05_Auto_Pipeline",
        forceSave: Boolean = false
    ): ObsidianVaultNote? {
        if (!forceSave && !_pipelineState.value.autoPipelineEnabled) return null
        val cleanBody = markdownContent.trim()
        if (cleanBody.isBlank()) return null

        val now = timeFormat.format(Date())
        val activeProj = _uiState.value.projects.firstOrNull { it.id == _uiState.value.activeProjectId }
        val mergedTags = (listOf("#deven/pipeline", "#source/${sourceSubsystem.lowercase(Locale.ROOT)}") + tags)
            .distinct()
            .take(6)
        val mergedLinks = (listOfNotNull(activeProj?.name) + wikiLinks).distinct().take(6)
        val noteId = "note_pipe_${System.currentTimeMillis()}"
        val cleanTitle = title.trim().ifBlank { "$sourceSubsystem Output ($now)" }.take(72)

        val newNote = ObsidianVaultNote(
            id = noteId,
            title = cleanTitle,
            folder = folder,
            tags = mergedTags,
            wikiLinks = mergedLinks,
            yamlFrontmatter = buildString {
                appendLine("---")
                appendLine("title: \"$cleanTitle\"")
                appendLine("source: \"$sourceSubsystem\"")
                appendLine("project: \"${activeProj?.name ?: "DEVEN"}\"")
                appendLine("updated_at: \"$now\"")
                appendLine("tags: [${mergedTags.joinToString(", ") { "\"$it\"" }}]")
                appendLine("---")
            }.trim(),
            markdownBody = buildString {
                appendLine(cleanBody)
                if (mergedLinks.isNotEmpty()) {
                    appendLine()
                    appendLine("Related: ${mergedLinks.joinToString(" • ") { "[[$it]]" }}")
                }
            }.trim(),
            syncTier = "AUTO_PIPELINE_FTS4",
            updatedAt = now
        )

        var updatedNotesForIo: List<ObsidianVaultNote> = emptyList()
        _uiState.update { state ->
            val updatedNotes = (listOf(newNote) + state.obsidianNotes).take(80)
            updatedNotesForIo = updatedNotes
            state.copy(obsidianNotes = updatedNotes)
        }
        vm.persistOnIo {
            DevenPersistenceManager.writeObsidianVaultFiles(updatedNotesForIo)
        }
        val snap = _uiState.value
        DevenAdvancedSystemsEngine.rebuildFtsIndex(
            notes = snap.obsidianNotes,
            memories = snap.memories,
            prompts = snap.compiledPrompts,
            projects = snap.projects
        )

        recordPipelineEvent(
            sourceSubsystem = sourceSubsystem,
            targetSubsystem = "VAULT",
            title = cleanTitle,
            summaryFa = "خروجی $sourceSubsystem به‌طور خودکار در خزانه دانش ثبت و در FTS4 نمایه‌سازی شد.",
            summaryEn = "$sourceSubsystem output auto-synced to Knowledge Vault & FTS4 index."
        )
        return newNote
    }

    fun recordPipelineEvent(
        sourceSubsystem: String,
        targetSubsystem: String,
        title: String,
        summaryFa: String,
        summaryEn: String
    ) {
        val event = PipelineSyncEvent(
            id = "pipe_${System.currentTimeMillis()}_${(10..99).random()}",
            sourceSubsystem = sourceSubsystem,
            targetSubsystem = targetSubsystem,
            title = title.take(56),
            summaryFa = summaryFa,
            summaryEn = summaryEn,
            timestamp = timeFormat.format(Date())
        )
        _pipelineState.update { st ->
            st.copy(
                pipelineFeed = (listOf(event) + st.pipelineFeed).take(16),
                autoSyncedNotesCount = if (targetSubsystem == "VAULT") st.autoSyncedNotesCount + 1 else st.autoSyncedNotesCount
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 1. KNOWLEDGE VAULT: LIVE GEMINI RAG Q&A, NOTE ENRICHMENT & NOTEBOOKLM
    // ═══════════════════════════════════════════════════════════════════════

    fun askVaultRagQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        val isFa = _uiState.value.isPersian
        if (question.isBlank()) {
            vm.notifyBanner(if (isFa) "لطفاً پرسش خود از خزانه دانش را وارد کنید." else "Please enter a question for Knowledge Vault RAG.")
            return
        }
        ragJob?.cancel()
        ragJob = vm.vmScope.launch {
            val startMs = System.currentTimeMillis()
            _pipelineState.update { it.copy(vaultRagState = VaultRagUiState.Loading(question)) }

            val (contextBlock, sourceCount) = buildSharedVaultContextPack(question, maxChars = 4200)
            val availableTitles = _uiState.value.obsidianNotes.map { it.title }
            val result = intelligenceGateway.answerVaultRagQuestion(
                question = question,
                retrievedDocumentsBlock = contextBlock,
                availableNoteTitles = availableTitles,
                isPersian = isFa
            )
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            result.onSuccess { ai ->
                _pipelineState.update {
                    it.copy(
                        vaultRagState = VaultRagUiState.Success(
                            question = question,
                            answerMarkdown = ai.answerMarkdown,
                            citedNoteTitles = ai.citedNoteTitles,
                            followUpSuggestions = ai.followUpSuggestions,
                            confidencePercent = ai.confidencePercent,
                            retrievedSourcesCount = sourceCount,
                            latencyMs = elapsed
                        )
                    )
                }
                recordPipelineEvent(
                    sourceSubsystem = "VAULT_FTS4",
                    targetSubsystem = "RAG_AI",
                    title = question.take(44),
                    summaryFa = "پاسخ مستند RAG از $sourceCount منبع خزانه با ${ai.citedNoteTitles.size} ارجاع تولید شد.",
                    summaryEn = "Grounded RAG answer synthesized from $sourceCount vault sources with ${ai.citedNoteTitles.size} citations."
                )
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "خطا در اجرای پرسش‌وپاسخ RAG با Gemini." else "Vault RAG query failed."
                _pipelineState.update {
                    it.copy(vaultRagState = VaultRagUiState.Error(question = question, message = msg))
                }
                vm.notifyBanner(msg)
            }
        }
    }

    fun saveVaultRagAnswerAsNote(): ObsidianVaultNote? {
        val current = _pipelineState.value.vaultRagState as? VaultRagUiState.Success ?: return null
        val isFa = _uiState.value.isPersian
        val note = publishOutputToSharedVaultPipeline(
            sourceSubsystem = "VAULT_RAG",
            title = "RAG: ${current.question.take(44)}",
            markdownContent = buildString {
                appendLine("# ${current.question}")
                appendLine()
                appendLine(current.answerMarkdown)
                if (current.followUpSuggestions.isNotEmpty()) {
                    appendLine()
                    appendLine("## Follow-up Questions")
                    current.followUpSuggestions.forEach { appendLine("- $it") }
                }
            },
            tags = listOf("#deven/rag", "#gemini-4"),
            wikiLinks = current.citedNoteTitles,
            folder = "01_Knowledge_Graph",
            forceSave = true
        )
        if (note != null) {
            _uiState.update { it.copy(activeObsidianNoteId = note.id) }
            vm.notifyBanner(
                if (isFa) "پاسخ RAG به‌عنوان یادداشت جدید با پیوندهای [[WikiLink]] در خزانه ذخیره شد."
                else "Saved RAG answer as a new Vault note with [[WikiLinks]]."
            )
        }
        return note
    }

    fun enrichActiveObsidianNoteWithGemini() {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val targetNote = snap.obsidianNotes.firstOrNull { it.id == snap.activeObsidianNoteId }
            ?: snap.obsidianNotes.firstOrNull()
        if (targetNote == null) {
            vm.notifyBanner(if (isFa) "یادداشتی برای تحلیل هوشمند انتخاب نشده است." else "No active Obsidian note selected.")
            return
        }

        enrichJob?.cancel()
        enrichJob = vm.vmScope.launch {
            _pipelineState.update { it.copy(noteEnrichmentLoading = true, noteEnrichmentError = null) }
            val existingTitles = snap.obsidianNotes.map { it.title }.filter { it != targetNote.title }
            val result = intelligenceGateway.enrichObsidianNoteWithGemini(
                noteTitle = targetNote.title,
                noteBody = targetNote.markdownBody,
                existingVaultTitles = existingTitles,
                isPersian = isFa
            )
            result.onSuccess { enriched ->
                val now = timeFormat.format(Date())
                var updatedNotesForIo: List<ObsidianVaultNote> = emptyList()
                _uiState.update { state ->
                    val updated = state.obsidianNotes.map { n ->
                        if (n.id == targetNote.id) {
                            val mergedTags = (n.tags + enriched.suggestedTags).distinct().take(10)
                            val mergedLinks = (n.wikiLinks + enriched.suggestedWikiLinks).distinct().take(10)
                            val appendedSection = buildString {
                                appendLine(n.markdownBody.trimEnd())
                                appendLine()
                                appendLine("---")
                                appendLine("### Gemini AI Insight ($now)")
                                appendLine(enriched.executiveSummary)
                                if (enriched.actionItems.isNotEmpty()) {
                                    appendLine()
                                    enriched.actionItems.forEach { appendLine("- [ ] $it") }
                                }
                                if (enriched.suggestedWikiLinks.isNotEmpty()) {
                                    appendLine()
                                    appendLine("Links: ${enriched.suggestedWikiLinks.joinToString(" • ") { "[[$it]]" }}")
                                }
                            }.trim()
                            n.copy(
                                tags = mergedTags,
                                wikiLinks = mergedLinks,
                                markdownBody = appendedSection,
                                updatedAt = now
                            )
                        } else n
                    }
                    updatedNotesForIo = updated
                    state.copy(
                        obsidianNotes = updated,
                        lastStatusBanner = if (isFa) {
                            "یادداشت «${targetNote.title}» با ${enriched.suggestedWikiLinks.size} پیوند [[WikiLink]] و ${enriched.suggestedTags.size} تگ هوشمند غنی‌سازی شد."
                        } else {
                            "Enriched '${targetNote.title}' with ${enriched.suggestedWikiLinks.size} [[WikiLinks]] & ${enriched.suggestedTags.size} tags."
                        }
                    )
                }
                vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updatedNotesForIo) }
                DevenAdvancedSystemsEngine.rebuildFtsIndex(
                    notes = _uiState.value.obsidianNotes,
                    memories = _uiState.value.memories,
                    prompts = _uiState.value.compiledPrompts,
                    projects = _uiState.value.projects
                )
                _pipelineState.update { it.copy(noteEnrichmentLoading = false, noteEnrichmentError = null) }
                recordPipelineEvent(
                    sourceSubsystem = "GEMINI_AI",
                    targetSubsystem = "VAULT",
                    title = targetNote.title,
                    summaryFa = "پیوندها و خلاصه اجرایی یادداشت «${targetNote.title}» با Gemini استخراج شد.",
                    summaryEn = "Extracted executive summary, tags & [[WikiLinks]] for '${targetNote.title}'."
                )
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "تحلیل هوشمند یادداشت با خطا مواجه شد." else "Note AI enrichment failed."
                _pipelineState.update { it.copy(noteEnrichmentLoading = false, noteEnrichmentError = msg) }
                vm.notifyBanner(msg)
            }
        }
    }

    fun synthesizeLiveNotebookLmStudyGuide() {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val activeProj = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
        val notesContext = snap.obsidianNotes.take(6).joinToString("\n\n") { note ->
            "## [[${note.title}]] (${note.folder})\n${note.markdownBody.take(650)}"
        }
        if (notesContext.isBlank()) {
            vm.notifyBanner(if (isFa) "یادداشتی در خزانه برای ساخت بسته مطالعه وجود ندارد." else "No Vault notes available for NotebookLM synthesis.")
            return
        }

        notebookLmJob?.cancel()
        notebookLmJob = vm.vmScope.launch {
            _pipelineState.update { it.copy(notebookLmAiLoading = true, notebookLmAiError = null) }
            val result = intelligenceGateway.synthesizeNotebookLmStudyGuide(
                projectTitle = activeProj?.name ?: "DEVEN Workspace",
                notesContextBlock = notesContext,
                isPersian = isFa
            )
            result.onSuccess { ai ->
                val now = timeFormat.format(Date())
                val bundle = NotebookLmSourceBundle(
                    id = "nlm_live_${System.currentTimeMillis()}",
                    title = if (isFa) "بسته مطالعه زنده Gemini • ${activeProj?.name ?: "خزانه"}" else "Live Gemini Study Guide • ${activeProj?.name ?: "Vault"}",
                    sourceCount = snap.obsidianNotes.take(6).size,
                    totalWords = ai.studyGuideMarkdown.split(Regex("\\s+")).size,
                    audioOverviewFocus = ai.keyTakeaways.joinToString(" • ").ifBlank { "Deep Architecture & Vault Synthesis" },
                    citationsReady = true,
                    compiledDocument = ai.studyGuideMarkdown,
                    podcastBriefingPrompt = ai.podcastBriefingScript,
                    createdAt = now
                )
                _uiState.update { state ->
                    state.copy(
                        notebookBundles = listOf(bundle) + state.notebookBundles,
                        lastStatusBanner = if (isFa) {
                            "بسته مطالعه عمیق و اسکریپت پادکست NotebookLM با Gemini 4 ساخته شد."
                        } else {
                            "Synthesized Live Gemini 4 NotebookLM Study Guide & Audio Overview script."
                        }
                    )
                }
                _pipelineState.update { it.copy(notebookLmAiLoading = false, notebookLmAiError = null) }
                recordPipelineEvent(
                    sourceSubsystem = "VAULT",
                    targetSubsystem = "NOTEBOOKLM",
                    title = bundle.title,
                    summaryFa = "راهنمای مطالعه عمیق از ${bundle.sourceCount} یادداشت خزانه تولید شد.",
                    summaryEn = "Generated deep study guide from ${bundle.sourceCount} vault notes."
                )
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "ساخت بسته مطالعه NotebookLM با خطا مواجه شد." else "NotebookLM live synthesis failed."
                _pipelineState.update { it.copy(notebookLmAiLoading = false, notebookLmAiError = msg) }
                vm.notifyBanner(msg)
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 2. PROMPT FORGE: LIVE GEMINI ENGINEERING, REFINEMENT & 4-AXIS SCORING
    // ═══════════════════════════════════════════════════════════════════════

    fun engineerPromptWithLiveGemini(
        rawDirective: String,
        refineExisting: Boolean = false,
        refinementFocus: String = ""
    ) {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val activePrompt = snap.compiledPrompts.firstOrNull { it.id == snap.activePromptArtifactId }
            ?: snap.compiledPrompts.firstOrNull()
        val directive = rawDirective.trim().ifBlank {
            activePrompt?.rawDirective ?: snap.councilTopic
        }
        if (directive.isBlank()) {
            vm.notifyBanner(if (isFa) "لطفاً دستورالعمل هدف پرامپت را وارد کنید." else "Please enter a prompt directive.")
            return
        }

        forgeJob?.cancel()
        forgeJob = vm.vmScope.launch {
            _pipelineState.update { it.copy(forgeAiLoading = true, forgeAiError = null) }
            val (vaultContext, _) = buildSharedVaultContextPack(directive, maxChars = 1600)
            val result = intelligenceGateway.engineerPromptWithGemini(
                directive = directive,
                targetAgent = snap.selectedTargetAgent,
                existingPrompt = if (refineExisting) activePrompt?.compiledContent.orEmpty() else "",
                refinementFocus = refinementFocus,
                sharedVaultContext = vaultContext,
                councilVerdict = snap.councilUnifiedVerdict,
                isPersian = isFa
            )

            result.onSuccess { ai ->
                val now = timeFormat.format(Date())
                val estTokens = (ai.engineeredPrompt.length / 4).coerceAtLeast(120)
                if (refineExisting && activePrompt != null) {
                    val oldSnapshot = PromptRevisionSnapshot(
                        id = "rev_live_${System.currentTimeMillis()}",
                        promptArtifactId = activePrompt.id,
                        versionTag = activePrompt.versionTag,
                        targetAgent = activePrompt.targetAgent,
                        refinementFocusNote = "Live Gemini 4 Audit: ${ai.scoreBreakdown.auditNote.take(120)}",
                        compiledElevenSectionSpec = activePrompt.compiledContent,
                        includedFactsCount = activePrompt.includedMemoryIds.size,
                        includedCouncilSynthesis = snap.councilUnifiedVerdict.isNotBlank(),
                        qualityScore = activePrompt.qualityScore,
                        timestamp = now
                    )
                    val nextVerNum = (activePrompt.versionTag.removePrefix("v").toDoubleOrNull() ?: 1.0) + 0.1
                    val nextVersion = String.format(Locale.US, "v%.1f", nextVerNum)
                    _uiState.update { state ->
                        val updated = state.compiledPrompts.map { item ->
                            if (item.id == activePrompt.id) {
                                item.copy(
                                    title = ai.title.ifBlank { item.title },
                                    compiledContent = ai.engineeredPrompt,
                                    estimatedTokens = estTokens,
                                    qualityScore = ai.scoreBreakdown.overallScore,
                                    versionTag = nextVersion,
                                    timestamp = now
                                )
                            } else item
                        }
                        DevenPersistenceManager.saveCompiledPrompts(updated)
                        state.copy(
                            spatialMode = SpatialPlaceMode.FORGE_SYNTHESIS,
                            compiledPrompts = updated,
                            promptRevisionHistory = listOf(oldSnapshot) + state.promptRevisionHistory,
                            lastStatusBanner = if (isFa) {
                                "پرامپت با Gemini 4 به نسخه $nextVersion ارتقا یافت (امتیاز کیفیت: ${ai.scoreBreakdown.overallScore}/100)."
                            } else {
                                "Prompt refined by Live Gemini 4 to $nextVersion (Quality: ${ai.scoreBreakdown.overallScore}/100)."
                            }
                        )
                    }
                } else {
                    val artifact = CompiledPromptArtifact(
                        id = "prompt_live_${System.currentTimeMillis()}",
                        title = ai.title,
                        targetAgent = snap.selectedTargetAgent,
                        rawDirective = directive,
                        compiledContent = ai.engineeredPrompt,
                        includedMemoryIds = snap.selectedContextMemoryIds.toList(),
                        estimatedTokens = estTokens,
                        qualityScore = ai.scoreBreakdown.overallScore,
                        versionTag = "v1.0",
                        timestamp = now
                    )
                    _uiState.update { state ->
                        val updated = listOf(artifact) + state.compiledPrompts
                        DevenPersistenceManager.saveCompiledPrompts(updated)
                        state.copy(
                            spatialMode = SpatialPlaceMode.FORGE_SYNTHESIS,
                            compiledPrompts = updated,
                            activePromptArtifactId = artifact.id,
                            lastStatusBanner = if (isFa) {
                                "پرامپت مهندسی‌شده زنده با Gemini 4 ساخته شد (امتیاز کیفیت: ${ai.scoreBreakdown.overallScore}/100)."
                            } else {
                                "Live Gemini 4 engineered prompt compiled (Quality: ${ai.scoreBreakdown.overallScore}/100)."
                            }
                        )
                    }
                }
                _pipelineState.update {
                    it.copy(
                        forgeAiLoading = false,
                        forgeAiError = null,
                        lastPromptScoreBreakdown = ai.scoreBreakdown
                    )
                }
                publishOutputToSharedVaultPipeline(
                    sourceSubsystem = "FORGE",
                    title = "Prompt: ${ai.title}",
                    markdownContent = "${ai.engineeredPrompt}\n\n> Audit (${ai.scoreBreakdown.overallScore}/100): ${ai.scoreBreakdown.auditNote}",
                    tags = listOf("#deven/prompt", "#${snap.selectedTargetAgent.name.lowercase(Locale.ROOT)}")
                )
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "مهندسی زنده پرامپت با Gemini ناموفق بود." else "Live Gemini prompt engineering failed."
                _pipelineState.update { it.copy(forgeAiLoading = false, forgeAiError = msg) }
                vm.notifyBanner(msg)
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 3. CONDUIT MCP BRIDGE: REAL HTTP JSON-RPC 2.0 DISCOVERY & TOOL CALLS
    // ═══════════════════════════════════════════════════════════════════════

    fun discoverLiveMcpServerTools(serverId: String, authHeader: String? = null) {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val server = snap.mcpServers.firstOrNull { it.id == serverId } ?: return
        if (!UnifiedMcpGateway.isRemoteHttpEndpoint(server.endpoint)) {
            vm.notifyBanner(
                if (isFa) {
                    "سرور «${server.name}» از نوع IPC داخلی است (${server.tools.size} ابزار محلی فعال). برای کشف زنده شبکه، یک آدرس http:// یا https:// ثبت کنید."
                } else {
                    "'${server.name}' is a local IPC server (${server.tools.size} built-in tools). Add an http:// or https:// MCP endpoint for live network discovery."
                }
            )
            return
        }

        mcpJob?.cancel()
        mcpJob = vm.vmScope.launch {
            _pipelineState.update { it.copy(mcpLiveLoading = true, mcpLiveError = null) }
            val gatewayResult = unifiedMcpGateway.discoverTools(
                endpoint = server.endpoint,
                authHeader = authHeader,
                projectId = snap.activeProjectId,
                source = "MainLivePipelineCoordinator"
            )
            val result = if (gatewayResult.isSuccess && gatewayResult.data != null) {
                Result.success(gatewayResult.data)
            } else {
                Result.failure(IllegalStateException(gatewayResult.errorMessage ?: "MCP discovery failed"))
            }
            result.onSuccess { disc ->
                val now = timeFormat.format(Date())
                val summary = if (isFa) {
                    "اتصال زنده به ${disc.serverName} (پروتکل ${disc.protocolVersion}) • ${disc.tools.size} ابزار در ${disc.latencyMs}ms کشف شد."
                } else {
                    "Connected to ${disc.serverName} (MCP ${disc.protocolVersion}) • Discovered ${disc.tools.size} live tools in ${disc.latencyMs}ms."
                }
                _uiState.update { state ->
                    val updatedServers = state.mcpServers.map { s ->
                        if (s.id == serverId) {
                            s.copy(
                                isConnected = true,
                                latencyMs = disc.latencyMs,
                                transportType = "STREAMABLE_HTTP_JSONRPC",
                                tools = if (disc.tools.isNotEmpty()) disc.tools else s.tools,
                                lastRpcOutput = "[$now] LIVE MCP DISCOVERY (${disc.tools.size} tools):\n${disc.rawTranscript}"
                            )
                        } else s
                    }
                    state.copy(
                        mcpServers = updatedServers,
                        mcpRpcHistory = (listOf("[$now] DISCOVER ${server.name} -> ${disc.tools.size} tools (${disc.latencyMs}ms)") + state.mcpRpcHistory).take(16),
                        lastStatusBanner = summary
                    )
                }
                _pipelineState.update {
                    it.copy(mcpLiveLoading = false, mcpLiveError = null, mcpLastDiscoverySummary = summary)
                }
                recordPipelineEvent(
                    sourceSubsystem = "MCP_HTTP",
                    targetSubsystem = "CONDUIT",
                    title = disc.serverName,
                    summaryFa = summary,
                    summaryEn = summary
                )
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "اتصال HTTP JSON-RPC به سرور MCP ناموفق بود." else "Live HTTP MCP discovery failed."
                _uiState.update { state ->
                    state.copy(
                        mcpServers = state.mcpServers.map { s ->
                            if (s.id == serverId) s.copy(isConnected = false, lastRpcOutput = "ERROR: $msg") else s
                        }
                    )
                }
                _pipelineState.update { it.copy(mcpLiveLoading = false, mcpLiveError = msg) }
                vm.notifyBanner(msg)
            }
        }
    }

    fun callLiveMcpTool(
        serverId: String,
        toolName: String,
        argumentsJson: String,
        authHeader: String? = null,
        correlationId: String? = null,
        approvalTicketId: String? = null,
        onCompleted: ((Result<String>) -> Unit)? = null
    ) {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val server = snap.mcpServers.firstOrNull { it.id == serverId } ?: return
        val corrId = correlationId?.takeIf { it.isNotBlank() } ?: "corr_mcp_live_${(1000..9999).random()}"
        mcpJob?.cancel()
        mcpJob = vm.vmScope.launch {
            _pipelineState.update { it.copy(mcpLiveLoading = true, mcpLiveError = null) }
            val regResult = MainUnifiedRuntimeBinder.invokeRemoteMcpViaRegistry(
                vm = vm,
                serverId = serverId,
                endpoint = server.endpoint,
                toolName = toolName,
                payload = argumentsJson,
                authHeader = authHeader,
                projectId = snap.activeProjectId,
                agentId = "conduit",
                correlationId = corrId,
                approvalTicketId = approvalTicketId,
                userInitiated = approvalTicketId.isNullOrBlank()
            )
            val result = if (regResult.succeeded) {
                Result.success(
                    com.example.mcp.McpToolCallResult(
                        toolName = toolName,
                        isError = false,
                        outputText = regResult.outputText,
                        latencyMs = regResult.latencyMs.toInt().coerceAtLeast(1)
                    )
                )
            } else {
                Result.failure(IllegalStateException(regResult.errorMessage ?: "MCP tool call failed"))
            }
            result.onSuccess { call ->
                val now = timeFormat.format(Date())
                val formatted = "[$now] LIVE HTTP MCP tools/call '$toolName' (${call.latencyMs}ms):\n${call.outputText}"
                vm.recordObservabilityEvent(
                    correlationId = corrId,
                    category = ObservabilityEventCategory.WORKFLOW_GRAPH,
                    workflowOrPhaseId = serverId,
                    agentOrAppId = server.name,
                    provider = "LIVE HTTP JSON-RPC 2.0",
                    operation = "TOOLS_CALL_$toolName",
                    durationMs = call.latencyMs.toLong(),
                    executionOrigin = server.endpoint,
                    resultState = if (call.isError) "TOOL_ERROR" else "200_OK",
                    confidencePercent = if (call.isError) 50 else 100,
                    rawDetail = call.outputText.take(260)
                )
                _uiState.update { state ->
                    state.copy(
                        spatialMode = SpatialPlaceMode.CONDUIT_MCP_PULSE,
                        mcpServers = state.mcpServers.map { s ->
                            if (s.id == serverId) {
                                s.copy(
                                    isConnected = true,
                                    latencyMs = call.latencyMs,
                                    lastRpcOutput = formatted
                                )
                            } else s
                        },
                        mcpRpcHistory = (listOf(formatted) + state.mcpRpcHistory).take(16),
                        lastStatusBanner = if (isFa) {
                            "ابزار زنده MCP «$toolName» روی ${server.name} در ${call.latencyMs}ms اجرا شد."
                        } else {
                            "Live MCP tool '$toolName' executed on ${server.name} in ${call.latencyMs}ms."
                        }
                    )
                }
                _pipelineState.update { it.copy(mcpLiveLoading = false, mcpLiveError = null) }
                if (!call.isError) {
                    publishOutputToSharedVaultPipeline(
                        sourceSubsystem = "MCP_HTTP",
                        title = "MCP: $toolName (${server.name})",
                        markdownContent = "Endpoint: `${server.endpoint}`\n\n```json\n${call.outputText.take(2000)}\n```",
                        tags = listOf("#deven/mcp", "#tool/$toolName")
                    )
                }
                onCompleted?.invoke(Result.success(call.outputText))
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "فراخوانی زنده ابزار MCP با خطا مواجه شد." else "Live MCP tool call failed."
                _pipelineState.update { it.copy(mcpLiveLoading = false, mcpLiveError = msg) }
                _uiState.update { state ->
                    state.copy(
                        mcpServers = state.mcpServers.map { s ->
                            if (s.id == serverId) s.copy(lastRpcOutput = "LIVE MCP ERROR: $msg") else s
                        }
                    )
                }
                vm.notifyBanner(msg)
                onCompleted?.invoke(Result.failure(err))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 4. PROJECTS WORKSPACE: LIVE GEMINI GOAL-TO-TASKS DECOMPOSER
    // ═══════════════════════════════════════════════════════════════════════

    fun decomposeActiveProjectGoalWithGemini(rawGoal: String) {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val activeProj = snap.projects.firstOrNull { it.id == snap.activeProjectId }
            ?: snap.projects.firstOrNull() ?: return
        val goal = rawGoal.trim().ifBlank { activeProj.name }

        projectDecomposeJob?.cancel()
        projectDecomposeJob = vm.vmScope.launch {
            _pipelineState.update { it.copy(projectDecompositionLoading = true, projectDecompositionError = null) }
            val (vaultContext, _) = buildSharedVaultContextPack(goal, maxChars = 1500)
            val result = intelligenceGateway.decomposeProjectGoalIntoTasks(
                projectName = activeProj.name,
                goal = goal,
                existingTaskTitles = activeProj.tasks.map { it.title },
                sharedVaultContext = vaultContext,
                isPersian = isFa
            )
            result.onSuccess { specs ->
                specs.forEach { spec ->
                    vm.addTaskToActiveProject(
                        title = spec.title,
                        priority = spec.priority
                    )
                }
                _pipelineState.update { it.copy(projectDecompositionLoading = false, projectDecompositionError = null) }
                vm.notifyBanner(
                    if (isFa) {
                        "Gemini هدف پروژه را به ${specs.size} وظیفه اجرایی اولویت‌بندی‌شده تجزیه و اضافه کرد."
                    } else {
                        "Live Gemini decomposed goal into ${specs.size} prioritized tasks in '${activeProj.name}'."
                    }
                )
                publishOutputToSharedVaultPipeline(
                    sourceSubsystem = "PROJECTS",
                    title = "Plan: ${goal.take(44)}",
                    markdownContent = buildString {
                        appendLine("# ${activeProj.name} — $goal")
                        appendLine()
                        specs.forEach { s ->
                            appendLine("- [ ] **[${s.priority.name}]** ${s.title}${if (s.rationale.isNotBlank()) " — ${s.rationale}" else ""}")
                        }
                    },
                    tags = listOf("#deven/project", "#plan")
                )
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "تجزیه هوشمند هدف پروژه با Gemini ناموفق بود." else "Live Gemini project task decomposition failed."
                _pipelineState.update { it.copy(projectDecompositionLoading = false, projectDecompositionError = msg) }
                vm.notifyBanner(msg)
            }
        }
    }
}
