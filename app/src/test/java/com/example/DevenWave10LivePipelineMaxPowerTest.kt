package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.cloud.BackgroundThinkingAiResult
import com.example.cloud.ChannelSpecialistReply
import com.example.cloud.CouncilStageAiResult
import com.example.cloud.CouncilVerdictAiResult
import com.example.cloud.DecomposedTaskSpec
import com.example.cloud.DevenLiveIntelligenceGateway
import com.example.cloud.NoteEnrichmentAiResult
import com.example.cloud.NotebookLmAiResult
import com.example.cloud.OrchestrationStreamAiResult
import com.example.cloud.PromptEngineerAiResult
import com.example.cloud.PromptScoreBreakdown
import com.example.cloud.SteroidsAiPlanResult
import com.example.cloud.SteroidsWorkerTacticalPlan
import com.example.cloud.VaultRagAiResult
import com.example.cloud.WorkflowNodeAiResult
import com.example.models.GeminiSpecialty
import com.example.mcp.McpDiscoveryResult
import com.example.mcp.McpToolCallResult
import com.example.mcp.McpTransportClient
import com.example.mcp.RealMcpHttpJsonRpcClient
import com.example.models.CouncilDeliberationMode
import com.example.models.CouncilPhaseStep
import com.example.models.ExternalAgentTarget
import com.example.models.McpToolSpec
import com.example.models.TaskPriority
import com.example.models.TaskStreamStatus
import com.example.models.VaultRagUiState
import com.example.models.WorkflowExecutionPolicyMode
import com.example.models.WorkflowNodeExecutionStatus
import com.example.ui.screens.ArchiveKnowledgeVaultScreen
import com.example.ui.screens.ProjectsWorkspaceScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave10LivePipelineMaxPowerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitCondition(timeoutMs: Long = 4_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            Thread.sleep(15L)
        }
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private class FakeLiveIntelligenceGateway(
        var failWorkflowNodes: Boolean = false
    ) : DevenLiveIntelligenceGateway {
        var councilStageCalls = 0
        var workflowNodeCalls = 0

        override suspend fun deliberateCouncilStage(
            topic: String,
            step: CouncilPhaseStep,
            previousStageSummaries: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<CouncilStageAiResult> {
            councilStageCalls++
            return Result.success(
                CouncilStageAiResult(
                    analysis = "Live Gemini stage ${step.phaseNumber} analysis for '$topic' with vault grounding (${sharedVaultContext.length} chars).",
                    keyRecommendations = listOf("Modularize state bus", "Enforce real error boundaries"),
                    riskFlags = listOf("Watch timeout ceilings"),
                    confidencePercent = 94
                )
            )
        }

        override suspend fun synthesizeCouncilFinalVerdict(
            topic: String,
            completedPhases: List<CouncilPhaseStep>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<CouncilVerdictAiResult> {
            return Result.success(
                CouncilVerdictAiResult(
                    verdictMarkdown = "# Unified Live Verdict: $topic\nSynthesized ${completedPhases.size} live phases.",
                    proposedTaskTitles = listOf("Wire Vault RAG index", "Deploy HTTP MCP endpoint"),
                    executiveSummary = "All phases converged on live unified architecture."
                )
            )
        }

        override suspend fun engineerPromptWithGemini(
            directive: String,
            targetAgent: ExternalAgentTarget,
            existingPrompt: String,
            refinementFocus: String,
            sharedVaultContext: String,
            councilVerdict: String,
            isPersian: Boolean
        ): Result<PromptEngineerAiResult> {
            return Result.success(
                PromptEngineerAiResult(
                    title = "Live Engineered: ${directive.take(24)}",
                    engineeredPrompt = "<context>$sharedVaultContext</context>\n<task>$directive</task>\n<focus>$refinementFocus</focus>",
                    scoreBreakdown = PromptScoreBreakdown(
                        clarityScore = 95,
                        structureScore = 96,
                        safetyScore = 98,
                        contextScore = 91,
                        overallScore = 95,
                        auditNote = "Grounded with Vault FTS4 and strict verification contract."
                    )
                )
            )
        }

        override suspend fun answerVaultRagQuestion(
            question: String,
            retrievedDocumentsBlock: String,
            availableNoteTitles: List<String>,
            isPersian: Boolean
        ): Result<VaultRagAiResult> {
            val firstTitle = availableNoteTitles.firstOrNull() ?: "Architecture Spec"
            return Result.success(
                VaultRagAiResult(
                    answerMarkdown = "Based on [[$firstTitle]], the unified pipeline grounds all workspaces via SQLite FTS4.",
                    citedNoteTitles = listOf(firstTitle),
                    followUpSuggestions = listOf("How does Auto-Pipeline sync Council verdicts?"),
                    confidencePercent = 93
                )
            )
        }

        override suspend fun enrichObsidianNoteWithGemini(
            noteTitle: String,
            noteBody: String,
            existingVaultTitles: List<String>,
            isPersian: Boolean
        ): Result<NoteEnrichmentAiResult> {
            return Result.success(
                NoteEnrichmentAiResult(
                    executiveSummary = "Core architecture note summarizing '$noteTitle'.",
                    suggestedTags = listOf("#ai-enriched", "#architecture"),
                    suggestedWikiLinks = listOf("Shared Pipeline Bus", "Artemis Engine"),
                    actionItems = listOf("Verify FTS4 index refresh after save")
                )
            )
        }

        override suspend fun synthesizeNotebookLmStudyGuide(
            projectTitle: String,
            notesContextBlock: String,
            isPersian: Boolean
        ): Result<NotebookLmAiResult> {
            return Result.success(
                NotebookLmAiResult(
                    studyGuideMarkdown = "# Live Study Guide: $projectTitle\n\nSynthesized from live Vault notes.",
                    podcastBriefingScript = "Host A: Welcome to the DEVEN deep dive for $projectTitle!",
                    keyTakeaways = listOf("Unified Vault RAG", "Live HTTP JSON-RPC MCP")
                )
            )
        }

        override suspend fun decomposeProjectGoalIntoTasks(
            projectName: String,
            goal: String,
            existingTaskTitles: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<List<DecomposedTaskSpec>> {
            return Result.success(
                listOf(
                    DecomposedTaskSpec("Implement live HTTP MCP handshake", TaskPriority.HIGH, "Core transport"),
                    DecomposedTaskSpec("Connect Vault RAG citation chips", TaskPriority.HIGH, "User traceability"),
                    DecomposedTaskSpec("Verify DAG error halt & retry", TaskPriority.MEDIUM, "Reliability")
                )
            )
        }

        override suspend fun executeLiveWorkflowReasoningNode(
            nodeTitle: String,
            nodeCategory: String,
            projectName: String,
            directive: String,
            previousNodeOutput: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<WorkflowNodeAiResult> {
            workflowNodeCalls++
            if (failWorkflowNodes) {
                return Result.failure(IllegalStateException("Simulated Gemini upstream 503 error"))
            }
            return Result.success(
                WorkflowNodeAiResult(
                    summaryFa = "اجرای زنده گره $nodeTitle برای $projectName با موفقیت انجام شد.",
                    summaryEn = "Live execution of $nodeTitle for $projectName succeeded.",
                    outputPayload = "NODE_OUTPUT[$nodeTitle] <- prev(${previousNodeOutput.length} chars)"
                )
            )
        }

        override suspend fun reasonOrchestrationSpecialist(
            directive: String,
            specialty: GeminiSpecialty,
            projectName: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<OrchestrationStreamAiResult> {
            return Result.success(
                OrchestrationStreamAiResult(
                    analysis = "Live ${specialty.name} stream result for '$directive'",
                    estimatedTokens = 180,
                    confidencePercent = 93
                )
            )
        }

        override suspend fun synthesizeOrchestrationMatrixVerdict(
            directive: String,
            specialistOutputs: List<Pair<String, String>>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<String> {
            return Result.success("Unified live synthesis across ${specialistOutputs.size} streams for '$directive'")
        }

        override suspend fun reasonBackgroundThinkingJob(
            objective: String,
            projectName: String,
            lockedMemorySummaries: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<BackgroundThinkingAiResult> {
            return Result.success(
                BackgroundThinkingAiResult(
                    reasoningTraceFa = "تحلیل زنده: $objective",
                    reasoningTraceEn = "Live analysis: $objective",
                    proposedActionSummaryFa = "پیشنهاد ثبت یادداشت و وظیفه",
                    proposedActionSummaryEn = "Propose note and task",
                    suggestedTaskTitle = "Follow up: ${objective.take(28)}",
                    suggestedNoteTitle = "BG: ${objective.take(28)}",
                    suggestedNoteMarkdown = "# $objective\nGrounded in ${lockedMemorySummaries.size} memory packs."
                )
            )
        }

        override suspend fun deliberateChannelRoundtable(
            channelName: String,
            topic: String,
            projectName: String,
            participantNames: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<List<ChannelSpecialistReply>> {
            return Result.success(
                participantNames.take(2).map { p ->
                    ChannelSpecialistReply(senderName = p, senderRole = "SPECIALIST", content = "Channel reply on $topic")
                }
            )
        }

        override suspend fun runSteroidsLiveMasterSynthesis(
            masterGoal: String,
            appNames: List<String>,
            folderGrantSummaries: List<String>,
            toolHistorySummary: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<SteroidsAiPlanResult> {
            return Result.success(
                SteroidsAiPlanResult(
                    masterBriefingMarkdown = "# Tactical Master Plan: $masterGoal",
                    workerPlans = appNames.take(2).map {
                        SteroidsWorkerTacticalPlan(it, "MCP prompt for $it", "fs.search_code")
                    },
                    proposedTasks = listOf("Verify live MCP output"),
                    summaryFa = "برنامه تاکتیکی استروئید آماده شد.",
                    summaryEn = "Steroids tactical plan ready."
                )
            )
        }
    }

    private class FakeMcpTransportClient : McpTransportClient {
        var discoverCalls = 0
        var toolCalls = 0

        override suspend fun initializeAndDiscoverTools(
            endpoint: String,
            authHeader: String?
        ): Result<McpDiscoveryResult> {
            discoverCalls++
            return Result.success(
                McpDiscoveryResult(
                    serverName = "Remote GitHub MCP",
                    protocolVersion = "2024-11-05",
                    tools = listOf(
                        McpToolSpec(
                            name = "search_repositories",
                            description = "Search GitHub repos live",
                            inputSchemaSummary = "{ query:string }",
                            samplePayload = """{"query":"jetpack compose"}"""
                        )
                    ),
                    latencyMs = 42,
                    rawTranscript = """{"jsonrpc":"2.0","id":2,"result":{"tools":[{"name":"search_repositories"}]}}"""
                )
            )
        }

        override suspend fun callTool(
            endpoint: String,
            toolName: String,
            argumentsJson: String,
            authHeader: String?
        ): Result<McpToolCallResult> {
            toolCalls++
            return Result.success(
                McpToolCallResult(
                    toolName = toolName,
                    isError = false,
                    outputText = "Found 3 live repositories for $argumentsJson",
                    rawJson = """{"jsonrpc":"2.0","result":{"content":[{"type":"text","text":"Found 3 live repositories"}]}}""",
                    latencyMs = 55
                )
            )
        }
    }

    @Test
    fun vaultRag_noteEnrichment_andNotebookLmStudyGuide_runLiveAndPersistToVault() {
        val vm = MainViewModel()
        vm.setLivePipelineDependenciesForTest(FakeLiveIntelligenceGateway(), FakeMcpTransportClient())

        // 1. Live Vault RAG Q&A
        vm.askVaultRagQuestion("How does DEVEN connect its workspaces?")
        awaitCondition { vm.livePipelineState.value.vaultRagState is VaultRagUiState.Success }

        val ragSuccess = vm.livePipelineState.value.vaultRagState as VaultRagUiState.Success
        assertTrue(ragSuccess.answerMarkdown.contains("SQLite FTS4"))
        assertTrue(ragSuccess.citedNoteTitles.isNotEmpty())
        assertTrue(ragSuccess.retrievedSourcesCount > 0)

        val savedNote = vm.saveVaultRagAnswerAsNote()
        assertNotNull(savedNote)
        assertTrue(vm.uiState.value.obsidianNotes.any { it.id == savedNote!!.id })

        // 2. Live Note Enrichment with [[WikiLinks]] & #tags
        val targetId = vm.uiState.value.activeObsidianNoteId
        vm.enrichActiveObsidianNoteWithGemini()
        awaitCondition {
            !vm.livePipelineState.value.noteEnrichmentLoading &&
                vm.uiState.value.obsidianNotes.any { it.id == targetId && it.tags.contains("#ai-enriched") }
        }
        val enriched = vm.uiState.value.obsidianNotes.first { it.id == targetId }
        assertTrue(enriched.wikiLinks.contains("Shared Pipeline Bus"))

        // 3. Live NotebookLM Study Guide synthesis
        val bundleCountBefore = vm.uiState.value.notebookBundles.size
        vm.synthesizeLiveNotebookLmStudyGuide()
        awaitCondition {
            !vm.livePipelineState.value.notebookLmAiLoading &&
                vm.uiState.value.notebookBundles.size > bundleCountBefore
        }
        assertTrue(vm.uiState.value.notebookBundles.first().compiledDocument.contains("Live Study Guide"))
    }

    @Test
    fun promptForgeLiveGemini_engineersAndRefinesWithFourAxisScoringAndVaultSync() {
        val vm = MainViewModel()
        vm.setLivePipelineDependenciesForTest(FakeLiveIntelligenceGateway(), FakeMcpTransportClient())

        val initialPromptCount = vm.uiState.value.compiledPrompts.size
        vm.engineerPromptWithLiveGemini("Design zero-trust Android MCP bridge")
        awaitCondition {
            !vm.livePipelineState.value.forgeAiLoading &&
                vm.uiState.value.compiledPrompts.size > initialPromptCount
        }

        val score = vm.livePipelineState.value.lastPromptScoreBreakdown
        assertNotNull(score)
        assertEquals(95, score!!.overallScore)
        assertTrue(vm.uiState.value.compiledPrompts.first().compiledContent.contains("<context>"))
        // Auto-Pipeline must have synced Forge output into Obsidian Vault
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "FORGE" && it.targetSubsystem == "VAULT" })

        // Refine active prompt with Live Gemini
        vm.refineActivePromptWithLiveGemini("Add strict timeout guardrails")
        awaitCondition {
            !vm.livePipelineState.value.forgeAiLoading &&
                vm.uiState.value.compiledPrompts.first().versionTag == "v1.1"
        }
        assertTrue(vm.uiState.value.compiledPrompts.first().compiledContent.contains("Add strict timeout guardrails"))
    }

    @Test
    fun realMcpHttpJsonRpcClient_parsesJsonAndSse_andLiveCoordinatorDiscoversAndCallsTools() {
        // Unit-verify RealMcpHttpJsonRpcClient JSON + SSE parser & URL validation
        assertTrue(RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint("https://mcp.example.com/rpc"))
        assertFalse(RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint("local://obsidian"))
        val ssePayload = "event: message\ndata: {\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"ok\":true}}\n"
        val parsedSse = RealMcpHttpJsonRpcClient.extractJsonRpcPayload(ssePayload)
        assertTrue(parsedSse.getJSONObject("result").getBoolean("ok"))

        // Coordinator live HTTP discovery + tools/call
        val vm = MainViewModel()
        val fakeMcp = FakeMcpTransportClient()
        vm.setLivePipelineDependenciesForTest(FakeLiveIntelligenceGateway(), fakeMcp)

        vm.registerCustomMcpServer("Live Remote GitHub MCP", "https://mcp.example.com/v1")
        val remoteServer = vm.uiState.value.mcpServers.first { it.endpoint == "https://mcp.example.com/v1" }

        vm.discoverLiveMcpServerTools(remoteServer.id, authHeader = "tok_test_123")
        awaitCondition { !vm.livePipelineState.value.mcpLiveLoading && fakeMcp.discoverCalls == 1 }

        val updatedServer = vm.uiState.value.mcpServers.first { it.id == remoteServer.id }
        assertTrue(updatedServer.isConnected)
        assertEquals("search_repositories", updatedServer.tools.first().name)
        assertNull(vm.livePipelineState.value.mcpLiveError)

        // Calling invokeMcpToolRpc on a remote https:// server MUST route to live HTTP client!
        vm.invokeMcpToolRpc(remoteServer.id, "search_repositories", """{"query":"android"}""")
        awaitCondition { !vm.livePipelineState.value.mcpLiveLoading && fakeMcp.toolCalls == 1 }
        val afterCall = vm.uiState.value.mcpServers.first { it.id == remoteServer.id }
        assertTrue(afterCall.lastRpcOutput.contains("Found 3 live repositories"))
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "MCP_HTTP" && it.targetSubsystem == "VAULT" })
    }

    @Test
    fun councilLiveDeliberation_andProjectGoalDecomposition_autoSyncToSharedVaultPipeline() {
        val vm = MainViewModel()
        val fakeAi = FakeLiveIntelligenceGateway()
        vm.setLivePipelineDependenciesForTest(fakeAi, FakeMcpTransportClient())

        // Switch to 3-phase rapid council mode for fast live verification
        vm.selectCouncilDeliberationMode(CouncilDeliberationMode.RAPID_3_STAGE)
        val notesBefore = vm.uiState.value.obsidianNotes.size
        vm.executeMultiAppCouncilDeliberation("Optimize DEVEN Shared Pipeline Latency")
        awaitCondition {
            !vm.uiState.value.isCouncilRunning &&
                vm.uiState.value.councilUnifiedVerdict.contains("Unified Live Verdict")
        }

        assertTrue(fakeAi.councilStageCalls >= 3)
        assertTrue(vm.uiState.value.councilPhases.all { it.status == TaskStreamStatus.COMPLETED })
        assertTrue(vm.uiState.value.obsidianNotes.size > notesBefore)
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "AI_COUNCIL" && it.targetSubsystem == "VAULT" })
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "AI_COUNCIL" && it.targetSubsystem == "PROJECTS" })

        // Project Goal-to-Tasks Decomposer
        val activeProjBefore = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }
        val tasksBefore = activeProjBefore.tasks.size
        vm.decomposeActiveProjectGoalWithGemini("Launch v2.0 Live MCP + Vault RAG")
        awaitCondition {
            !vm.livePipelineState.value.projectDecompositionLoading &&
                vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }.tasks.size >= tasksBefore + 3
        }
        val updatedProj = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }
        assertTrue(updatedProj.tasks.any { it.title.contains("Implement live HTTP MCP handshake") })
    }

    @Test
    fun workflowDagLiveExecution_runsLiveAndSurfacesHonestErrorOnFailure() {
        val vm = MainViewModel()
        val fakeAi = FakeLiveIntelligenceGateway(failWorkflowNodes = false)
        vm.setLivePipelineDependenciesForTest(fakeAi, FakeMcpTransportClient())
        vm.selectWorkflowExecutionPolicy(WorkflowExecutionPolicyMode.EXECUTE_PREDEFINED_WORKFLOW)

        // Ensure no human approval stops auto-run for this test
        vm.uiState.value.executableWorkflowNodes.filter { it.requiresHumanApproval }.forEach {
            vm.toggleWorkflowNodeHumanGate(it.id)
        }

        vm.startExecutableNodeGraph()
        awaitCondition {
            !vm.uiState.value.isNodeGraphRunning &&
                vm.uiState.value.executableWorkflowNodes.all { it.status == WorkflowNodeExecutionStatus.COMPLETED }
        }
        assertTrue(fakeAi.workflowNodeCalls >= 1)
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "WORKFLOW_DAG" && it.targetSubsystem == "VAULT" })

        // Failure case: must halt with FAILED node and surface honest workflowLiveError
        fakeAi.failWorkflowNodes = true
        vm.startExecutableNodeGraph()
        awaitCondition {
            !vm.uiState.value.isNodeGraphRunning &&
                vm.livePipelineState.value.workflowLiveError != null
        }
        assertTrue(vm.livePipelineState.value.workflowLiveError!!.contains("503"))
        assertTrue(vm.uiState.value.executableWorkflowNodes.any { it.status == WorkflowNodeExecutionStatus.FAILED })
    }

    @Test
    fun uiVerification_vaultRagAndProjectsDecomposerRenderAndRespond() {
        val vm = MainViewModel()
        vm.setLivePipelineDependenciesForTest(FakeLiveIntelligenceGateway(), FakeMcpTransportClient())

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false) {
                ProjectsWorkspaceScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("project_ai_decompose_card").assertIsDisplayed()
        composeRule.onNodeWithTag("project_ai_goal_input").performTextInput("Ship Live MCP Engine")
        composeRule.onNodeWithTag("project_ai_decompose_btn").performClick()

        awaitCondition {
            !vm.livePipelineState.value.projectDecompositionLoading &&
                vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }
                    .tasks.any { it.title.contains("Implement live HTTP MCP handshake") }
        }
    }
}
