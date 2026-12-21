package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
import com.example.mcp.McpDiscoveryResult
import com.example.mcp.McpToolCallResult
import com.example.mcp.McpTransportClient
import com.example.models.BackgroundThinkingStage
import com.example.models.CouncilPhaseStep
import com.example.models.ExternalAgentTarget
import com.example.models.GeminiSpecialty
import com.example.models.McpToolSpec
import com.example.models.TaskPriority
import com.example.models.TaskStreamStatus
import com.example.ui.screens.MobileAiOnSteroidsScreen
import com.example.ui.screens.OrchestrationProcessScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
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
class DevenWave11FullLiveSystemsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitCondition(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            Thread.sleep(15L)
        }
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private class FakeWave11Gateway(
        var failOrchestration: Boolean = false,
        var failChannels: Boolean = false,
        var failBackgroundThinking: Boolean = false,
        var failSteroids: Boolean = false
    ) : DevenLiveIntelligenceGateway {
        var orchestrationCalls = 0
        var channelRoundtableCalls = 0
        var backgroundThinkingCalls = 0
        var steroidsMasterCalls = 0

        override suspend fun deliberateCouncilStage(
            topic: String,
            step: CouncilPhaseStep,
            previousStageSummaries: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<CouncilStageAiResult> {
            return Result.success(
                CouncilStageAiResult(
                    analysis = "Autopilot live phase ${step.phaseNumber} (${step.assignedAppName}) analysis for '$topic'.",
                    keyRecommendations = listOf("Use FTS4 shared memory", "Propagate real error states"),
                    riskFlags = listOf("Validate remote timeouts"),
                    confidencePercent = 95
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
                    verdictMarkdown = "# Live Autopilot Verdict: $topic\nCompleted ${completedPhases.size} phases.",
                    proposedTaskTitles = listOf("Finalize Autopilot Vault Sync"),
                    executiveSummary = "Autopilot queue converged cleanly."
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
                    title = "Prompt: ${directive.take(20)}",
                    engineeredPrompt = "<task>$directive</task>",
                    scoreBreakdown = PromptScoreBreakdown(92, 93, 96, 90, 93, "Solid")
                )
            )
        }

        override suspend fun answerVaultRagQuestion(
            question: String,
            retrievedDocumentsBlock: String,
            availableNoteTitles: List<String>,
            isPersian: Boolean
        ): Result<VaultRagAiResult> = Result.success(VaultRagAiResult("Grounded answer for $question"))

        override suspend fun enrichObsidianNoteWithGemini(
            noteTitle: String,
            noteBody: String,
            existingVaultTitles: List<String>,
            isPersian: Boolean
        ): Result<NoteEnrichmentAiResult> = Result.success(NoteEnrichmentAiResult("Summary"))

        override suspend fun synthesizeNotebookLmStudyGuide(
            projectTitle: String,
            notesContextBlock: String,
            isPersian: Boolean
        ): Result<NotebookLmAiResult> = Result.success(NotebookLmAiResult("# Guide", "Script"))

        override suspend fun decomposeProjectGoalIntoTasks(
            projectName: String,
            goal: String,
            existingTaskTitles: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<List<DecomposedTaskSpec>> = Result.success(
            listOf(DecomposedTaskSpec("Task for $goal", TaskPriority.HIGH))
        )

        override suspend fun executeLiveWorkflowReasoningNode(
            nodeTitle: String,
            nodeCategory: String,
            projectName: String,
            directive: String,
            previousNodeOutput: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<WorkflowNodeAiResult> = Result.success(
            WorkflowNodeAiResult("اجرا شد", "Executed", "OUTPUT")
        )

        override suspend fun reasonOrchestrationSpecialist(
            directive: String,
            specialty: GeminiSpecialty,
            projectName: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<OrchestrationStreamAiResult> {
            orchestrationCalls++
            if (failOrchestration) {
                return Result.failure(IllegalStateException("Gemini 503 upstream overload in ${specialty.name}"))
            }
            return Result.success(
                OrchestrationStreamAiResult(
                    analysis = "Parallel ${specialty.name} output grounded on ${sharedVaultContext.length} vault chars for '$directive'",
                    estimatedTokens = 215,
                    confidencePercent = 96
                )
            )
        }

        override suspend fun synthesizeOrchestrationMatrixVerdict(
            directive: String,
            specialistOutputs: List<Pair<String, String>>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<String> {
            if (failOrchestration) {
                return Result.failure(IllegalStateException("Synthesis aborted"))
            }
            return Result.success(
                "Unified 6-Agent Live Synthesis ($directive): Reconciled ${specialistOutputs.size} streams."
            )
        }

        override suspend fun reasonBackgroundThinkingJob(
            objective: String,
            projectName: String,
            lockedMemorySummaries: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<BackgroundThinkingAiResult> {
            backgroundThinkingCalls++
            if (failBackgroundThinking) {
                return Result.failure(IllegalStateException("Quota exceeded during background thinking"))
            }
            return Result.success(
                BackgroundThinkingAiResult(
                    reasoningTraceFa = "تحلیل زنده هدف «$objective» بر پایه ${lockedMemorySummaries.size} حافظه قفل‌شده",
                    reasoningTraceEn = "Live reasoning for '$objective' using ${lockedMemorySummaries.size} locked memories",
                    proposedActionSummaryFa = "پیشنهاد آماده تایید: ایجاد وظیفه معماری و یادداشت در خزانه",
                    proposedActionSummaryEn = "Proposal ready: Add high-priority task and Vault architecture note",
                    suggestedTaskTitle = "Audit pipeline telemetry invariants",
                    suggestedNoteTitle = "BG Reasoning: ${objective.take(28)}",
                    suggestedNoteMarkdown = "# Background Analysis\n$objective\n\nVerified with Vault FTS4."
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
            channelRoundtableCalls++
            if (failChannels) {
                return Result.failure(IllegalStateException("Channel AI transport unavailable (429)"))
            }
            return Result.success(
                listOf(
                    ChannelSpecialistReply(
                        senderName = participantNames.firstOrNull() ?: "Architect",
                        senderRole = "ARCHITECTURE",
                        content = "Live roundtable reply on '$topic' inside $channelName."
                    ),
                    ChannelSpecialistReply(
                        senderName = participantNames.getOrNull(1) ?: "Security",
                        senderRole = "SECURITY",
                        content = "Confirmed zero-leakage guardrails for $projectName."
                    )
                )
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
            steroidsMasterCalls++
            if (failSteroids) {
                return Result.failure(IllegalStateException("Steroids Gemini plan request timed out"))
            }
            return Result.success(
                SteroidsAiPlanResult(
                    masterBriefingMarkdown = "# Steroids Tactical Swarm Plan\nGoal: $masterGoal\nFolders: ${folderGrantSummaries.joinToString()}",
                    workerPlans = appNames.take(3).map { name ->
                        SteroidsWorkerTacticalPlan(
                            appName = name,
                            tacticalPrompt = "Execute MCP scan for '$masterGoal' on $name",
                            expectedMcpTool = "fs.search_code"
                        )
                    },
                    proposedTasks = listOf("Execute Steroids tactical swarm checkpoint"),
                    summaryFa = "برنامه تاکتیکی زنده استروئید برای ${appNames.size} اپ تولید و با خزانه همگام شد.",
                    summaryEn = "Live Steroids tactical swarm plan generated for ${appNames.size} apps & synced to Vault."
                )
            )
        }
    }

    private class FakeHttpMcpClient : McpTransportClient {
        var discoverCalls = 0
        override suspend fun initializeAndDiscoverTools(
            endpoint: String,
            authHeader: String?
        ): Result<McpDiscoveryResult> {
            discoverCalls++
            return Result.success(
                McpDiscoveryResult(
                    serverName = "Remote Steroids MCP",
                    protocolVersion = "2024-11-05",
                    tools = listOf(McpToolSpec("fs.search_code", "Search workspace files", "{query}", "{}")),
                    latencyMs = 28,
                    rawTranscript = "{}"
                )
            )
        }

        override suspend fun callTool(
            endpoint: String,
            toolName: String,
            argumentsJson: String,
            authHeader: String?
        ): Result<McpToolCallResult> = Result.success(
            McpToolCallResult(toolName = toolName, isError = false, outputText = "ok", rawJson = "{}", latencyMs = 18)
        )
    }

    @Test
    fun orchestrationLiveParallelStreams_andFailureHandling_syncToVaultAndSurfaceErrors() {
        val vm = MainViewModel()
        val gateway = FakeWave11Gateway()
        vm.setLivePipelineDependenciesForTest(gateway, FakeHttpMcpClient())

        vm.triggerOrchestrationTest("Harden cross-subsystem telemetry")

        awaitCondition {
            !vm.uiState.value.orchestrationState.isExecutingBatch &&
                vm.uiState.value.orchestrationState.unifiedSynthesis.contains("Unified 6-Agent Live Synthesis")
        }

        assertEquals(6, gateway.orchestrationCalls)
        assertNull(vm.livePipelineState.value.orchestrationLiveError)
        assertTrue(vm.uiState.value.orchestrationState.taskStreams.all { it.status == TaskStreamStatus.COMPLETED })
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "ORCHESTRATION" && it.targetSubsystem == "VAULT" })

        // Verify real error propagation when Gemini fails
        gateway.failOrchestration = true
        vm.triggerOrchestrationTest("Trigger real failure path")

        awaitCondition {
            !vm.uiState.value.orchestrationState.isExecutingBatch &&
                vm.livePipelineState.value.orchestrationLiveError != null
        }

        assertTrue(vm.uiState.value.orchestrationState.taskStreams.all { it.status == TaskStreamStatus.FAILED })
        assertTrue(vm.livePipelineState.value.orchestrationLiveError!!.contains("503"))
    }

    @Test
    fun channelsRoundtableAndSequentialAutopilot_executeLiveAndPublishToVault() {
        val vm = MainViewModel()
        val gateway = FakeWave11Gateway()
        vm.setLivePipelineDependenciesForTest(gateway, FakeHttpMcpClient())

        val channelId = vm.uiState.value.channels.first().id
        val initialMessagesCount = vm.uiState.value.channels.first().messages.size

        vm.runRoundtableDeliberation(channelId, "Audit Shared Vault Context Injection")
        awaitCondition {
            vm.uiState.value.channels.first { it.id == channelId }.messages.size >= initialMessagesCount + 2
        }
        assertEquals(1, gateway.channelRoundtableCalls)
        assertNull(vm.livePipelineState.value.channelsLiveError)
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "CHANNELS" && it.targetSubsystem == "VAULT" })

        // Failure path in Channels surfaces channelsLiveError cleanly
        gateway.failChannels = true
        vm.runRoundtableDeliberation(channelId, "Failure test")
        awaitCondition {
            vm.livePipelineState.value.channelsLiveError != null
        }
        assertTrue(vm.livePipelineState.value.channelsLiveError!!.contains("429"))

        // Sequential Autopilot runs live stages + final verdict + vault sync
        vm.startSequentialAppAutopilot(context = null)
        awaitCondition(timeoutMs = 7_000L) {
            !vm.uiState.value.sequentialAutopilotState.isRunning &&
                vm.uiState.value.councilUnifiedVerdict.contains("Live Autopilot Verdict")
        }
        assertNull(vm.livePipelineState.value.autopilotLiveError)
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "AUTOPILOT" && it.targetSubsystem == "VAULT" })
    }

    @Test
    fun backgroundThinking_liveReasoningAndApproval_createsVaultNoteAndTask_andHandlesFailure() {
        val vm = MainViewModel()
        val gateway = FakeWave11Gateway()
        vm.setLivePipelineDependenciesForTest(gateway, FakeHttpMcpClient())

        val notesBefore = vm.uiState.value.obsidianNotes.size
        val tasksBefore = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }.tasks.size

        vm.startBackgroundThinkingJob("Verify zero-leakage sandbox boundaries")

        awaitCondition {
            vm.uiState.value.backgroundThinkingJobs.firstOrNull()?.stage == BackgroundThinkingStage.PROPOSED_ACTIONS
        }
        assertEquals(1, gateway.backgroundThinkingCalls)
        assertNull(vm.livePipelineState.value.backgroundThinkingError)

        val newestJobId = vm.uiState.value.backgroundThinkingJobs.first().id
        vm.approveBackgroundThinkingProposal(newestJobId)

        val notesAfter = vm.uiState.value.obsidianNotes.size
        val tasksAfter = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }.tasks.size
        assertEquals(BackgroundThinkingStage.COMPLETED_RESULTS, vm.uiState.value.backgroundThinkingJobs.first().stage)
        assertTrue(notesAfter > notesBefore)
        assertTrue(tasksAfter > tasksBefore)

        // Failure case surfaces backgroundThinkingError & cancels job
        gateway.failBackgroundThinking = true
        vm.startBackgroundThinkingJob("Fail background reasoning")
        awaitCondition {
            vm.livePipelineState.value.backgroundThinkingError != null &&
                vm.uiState.value.backgroundThinkingJobs.first().stage == BackgroundThinkingStage.CANCELLED
        }
        assertTrue(vm.livePipelineState.value.backgroundThinkingError!!.contains("Quota exceeded"))
    }

    @Test
    fun steroidsLiveGeminiMasterCycle_updatesWorkersAddsTasksSyncsVault_andUiRendersControls() {
        val vm = MainViewModel()
        val gateway = FakeWave11Gateway()
        val mcpClient = FakeHttpMcpClient()
        vm.setLivePipelineDependenciesForTest(gateway, mcpClient)

        vm.registerCustomMcpServer(
            name = "Remote Code MCP",
            endpoint = "https://mcp.example.com/rpc"
        )
        val notesBefore = vm.uiState.value.obsidianNotes.size

        composeRule.setContent {
            DevoidNexusTheme(isDarkTheme = true) {
                MobileAiOnSteroidsScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("auto_pipeline_status_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("mobile_ai_on_steroids_screen")
            .performScrollToNode(hasTestTag("steroids_live_ai_plan_btn"))
        composeRule.onNodeWithTag("steroids_live_ai_plan_btn").assertIsDisplayed().performClick()

        awaitCondition {
            !vm.livePipelineState.value.steroidsAiLoading &&
                vm.livePipelineState.value.steroidsLastAiSummary.isNotBlank()
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mobile_ai_on_steroids_screen")
            .performScrollToNode(hasTestTag("steroids_live_ai_summary_card"))
        composeRule.onNodeWithTag("steroids_live_ai_summary_card").assertIsDisplayed()

        assertEquals(1, gateway.steroidsMasterCalls)
        assertTrue(mcpClient.discoverCalls >= 1)
        assertTrue(vm.uiState.value.obsidianNotes.size > notesBefore)
        assertTrue(vm.livePipelineState.value.pipelineFeed.any { it.sourceSubsystem == "STEROIDS_AI" && it.targetSubsystem == "VAULT" })

        val updatedWorker = vm.uiState.value.steroidsSubAgentWorkers.firstOrNull {
            it.lastMcpPromptInjected.contains("Execute MCP scan")
        }
        assertNotNull(updatedWorker)
    }

    @Test
    fun orchestrationUi_rendersAutoPipelineStrip_andLiveGeminiBadge() {
        val vm = MainViewModel()
        val gateway = FakeWave11Gateway(failOrchestration = true)
        vm.setLivePipelineDependenciesForTest(gateway, FakeHttpMcpClient())

        composeRule.setContent {
            DevoidNexusTheme(isDarkTheme = true) {
                OrchestrationProcessScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("orchestration_live_gemini_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_pipeline_status_strip").assertIsDisplayed()

        vm.triggerOrchestrationTest("UI error propagation check")
        awaitCondition {
            vm.livePipelineState.value.orchestrationLiveError != null
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("orchestration_live_error_banner").assertIsDisplayed()
    }
}
