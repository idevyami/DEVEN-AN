package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.cloud.BackgroundThinkingAiResult
import com.example.cloud.ChainedPromptAiResult
import com.example.cloud.ChainedPromptStageAiSpec
import com.example.cloud.ChannelSpecialistReply
import com.example.cloud.CouncilStageAiResult
import com.example.cloud.CouncilVerdictAiResult
import com.example.cloud.DecomposedTaskSpec
import com.example.cloud.DevenLiveIntelligenceGateway
import com.example.cloud.GEMINI_4_FALLBACK_MODEL
import com.example.cloud.GEMINI_4_PRIMARY_MODEL
import com.example.cloud.Gemini4FailoverExecutor
import com.example.cloud.MultiAppChainAiResult
import com.example.cloud.MultiAppHopAiSpec
import com.example.cloud.NoteEnrichmentAiResult
import com.example.cloud.NotebookLmAiResult
import com.example.cloud.OrchestrationStreamAiResult
import com.example.cloud.PromptEngineerAiResult
import com.example.cloud.PromptScoreBreakdown
import com.example.cloud.SeamlessPipelineAiResult
import com.example.cloud.SeamlessPipelineStageAiSpec
import com.example.cloud.SteroidsAiPlanResult
import com.example.cloud.VaultRagAiResult
import com.example.cloud.WorkflowNodeAiResult
import com.example.models.CouncilPhaseStep
import com.example.models.ExternalAgentTarget
import com.example.models.GeminiSpecialty
import com.example.nativeops.DevenTtsSanitizer
import com.example.nativeops.DevenTtsSpeaker
import com.example.network.GitHubLiveRepoSnapshot
import com.example.network.GitHubRepoInspectorClient
import com.example.ui.components.LiveGeminiBadge
import com.example.ui.screens.NexusConsoleScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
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
class DevenWave12Gemini4AndLiveEnginesTest {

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

    private class FakeTtsSpeaker : DevenTtsSpeaker {
        var lastRawText: String? = null
        var lastPreferPersian: Boolean? = null
        var stopCount = 0
        var releaseCount = 0
        var pendingOnCompleted: (() -> Unit)? = null
        var pendingOnError: ((String) -> Unit)? = null

        override fun speak(
            rawText: String,
            preferPersian: Boolean,
            onStarted: (resolvedLocaleTag: String, cleanPreview: String) -> Unit,
            onCompleted: () -> Unit,
            onError: (String) -> Unit
        ) {
            lastRawText = rawText
            lastPreferPersian = preferPersian
            val clean = DevenTtsSanitizer.stripMarkdownForSpeech(rawText)
            val locale = DevenTtsSanitizer.detectLocaleTag(clean, preferPersian)
            pendingOnCompleted = onCompleted
            pendingOnError = onError
            onStarted(locale, clean.take(80))
        }

        override fun stop() {
            stopCount++
            pendingOnCompleted = null
        }

        override fun release() {
            releaseCount++
        }
    }

    private class FakeGitHubClient(
        var nextResult: Result<GitHubLiveRepoSnapshot>
    ) : GitHubRepoInspectorClient {
        var lastRepoSlug: String? = null
        var lastBranch: String? = null

        override suspend fun inspectRepository(
            repoSlug: String,
            branch: String,
            isPersian: Boolean
        ): Result<GitHubLiveRepoSnapshot> {
            lastRepoSlug = repoSlug
            lastBranch = branch
            return nextResult
        }
    }

    private class FakeWave12LiveGateway(
        var shouldFail: Boolean = false,
        var simulateFallback: Boolean = false
    ) : DevenLiveIntelligenceGateway {
        override suspend fun deliberateCouncilStage(
            topic: String,
            step: CouncilPhaseStep,
            previousStageSummaries: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<CouncilStageAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun synthesizeCouncilFinalVerdict(
            topic: String,
            completedPhases: List<CouncilPhaseStep>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<CouncilVerdictAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun engineerPromptWithGemini(
            directive: String,
            targetAgent: ExternalAgentTarget,
            existingPrompt: String,
            refinementFocus: String,
            sharedVaultContext: String,
            councilVerdict: String,
            isPersian: Boolean
        ): Result<PromptEngineerAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun answerVaultRagQuestion(
            question: String,
            retrievedDocumentsBlock: String,
            availableNoteTitles: List<String>,
            isPersian: Boolean
        ): Result<VaultRagAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun enrichObsidianNoteWithGemini(
            noteTitle: String,
            noteBody: String,
            existingVaultTitles: List<String>,
            isPersian: Boolean
        ): Result<NoteEnrichmentAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun synthesizeNotebookLmStudyGuide(
            projectTitle: String,
            notesContextBlock: String,
            isPersian: Boolean
        ): Result<NotebookLmAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun decomposeProjectGoalIntoTasks(
            projectName: String,
            goal: String,
            existingTaskTitles: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<List<DecomposedTaskSpec>> = Result.failure(UnsupportedOperationException())

        override suspend fun executeLiveWorkflowReasoningNode(
            nodeTitle: String,
            nodeCategory: String,
            projectName: String,
            directive: String,
            previousNodeOutput: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<WorkflowNodeAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun reasonOrchestrationSpecialist(
            directive: String,
            specialty: GeminiSpecialty,
            projectName: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<OrchestrationStreamAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun synthesizeOrchestrationMatrixVerdict(
            directive: String,
            specialistOutputs: List<Pair<String, String>>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<String> = Result.failure(UnsupportedOperationException())

        override suspend fun reasonBackgroundThinkingJob(
            objective: String,
            projectName: String,
            lockedMemorySummaries: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<BackgroundThinkingAiResult> = Result.failure(UnsupportedOperationException())

        override suspend fun deliberateChannelRoundtable(
            channelName: String,
            topic: String,
            projectName: String,
            participantNames: List<String>,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<List<ChannelSpecialistReply>> = Result.failure(UnsupportedOperationException())

        override suspend fun runSteroidsLiveMasterSynthesis(
            masterGoal: String,
            appNames: List<String>,
            folderGrantSummaries: List<String>,
            toolHistorySummary: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<SteroidsAiPlanResult> = Result.failure(UnsupportedOperationException())

        override suspend fun runChainedPromptLive(
            directive: String,
            projectName: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<ChainedPromptAiResult> {
            if (shouldFail) return Result.failure(IllegalStateException("Gemini 4 chain timeout"))
            val model = if (simulateFallback) GEMINI_4_FALLBACK_MODEL else GEMINI_4_PRIMARY_MODEL
            return Result.success(
                ChainedPromptAiResult(
                    stages = listOf(
                        ChainedPromptStageAiSpec(
                            stageOrder = 1,
                            titleFa = "مرحله ۱: استخراج مشخصات",
                            titleEn = "Stage 1: Spec Extraction",
                            promptSent = directive,
                            synthesizedOutput = "Live Gemini 4 spec for $directive",
                            codeAssertions = listOf("StateFlow immutable contract verified"),
                            passedAllChecks = true
                        ),
                        ChainedPromptStageAiSpec(
                            stageOrder = 2,
                            titleFa = "مرحله ۲: تولید پیاده‌سازی",
                            titleEn = "Stage 2: Implementation",
                            promptSent = "Synthesize Kotlin",
                            synthesizedOutput = "Kotlin Compose module generated cleanly",
                            codeAssertions = listOf("Zero blocking main-thread IO"),
                            passedAllChecks = true
                        ),
                        ChainedPromptStageAiSpec(
                            stageOrder = 3,
                            titleFa = "مرحله ۳: ممیزی و اعتبارسنجی",
                            titleEn = "Stage 3: Live Audit",
                            promptSent = "Audit code",
                            synthesizedOutput = "All safety & failover constraints passed",
                            codeAssertions = listOf("48dp touch targets verified"),
                            passedAllChecks = true
                        )
                    ),
                    modelUsed = model,
                    usedFallback = simulateFallback,
                    latencyMs = 115L
                )
            )
        }

        override suspend fun runSeamlessFiveStagePipelineLive(
            directive: String,
            projectName: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<SeamlessPipelineAiResult> {
            if (shouldFail) return Result.failure(IllegalStateException("Gemini 4 pipeline unavailable (503)"))
            val model = if (simulateFallback) GEMINI_4_FALLBACK_MODEL else GEMINI_4_PRIMARY_MODEL
            return Result.success(
                SeamlessPipelineAiResult(
                    stages = listOf(
                        SeamlessPipelineStageAiSpec(1, "COMMAND", "تحلیل دستور", "Parse Directive", "Parsed: $directive"),
                        SeamlessPipelineStageAiSpec(2, "COUNCIL", "سنتز شورا", "Council Synthesis", "Consensus reached"),
                        SeamlessPipelineStageAiSpec(3, "FORGE", "کامپایل پرامپت", "Prompt Forge", "Compiled verified prompt"),
                        SeamlessPipelineStageAiSpec(4, "VAULT", "ثبت خزانه", "Vault Archive", "Grounded in Obsidian FTS4"),
                        SeamlessPipelineStageAiSpec(5, "TASKS", "ایجاد تسک", "Project Tasks", "Promoted actionable tasks")
                    ),
                    noteTitle = "Gemini 4 Live Pipeline Brief",
                    noteMarkdown = "# Live Pipeline\n\nDirective: $directive",
                    proposedTaskTitles = listOf("Ship Gemini 4 failover telemetry", "Verify TTS stop bar"),
                    summaryFa = "پایپ‌لاین زنده ۵ مرحله‌ای با Gemini 4 کامل شد.",
                    summaryEn = "5-stage Live Gemini 4 pipeline completed.",
                    modelUsed = model,
                    usedFallback = simulateFallback,
                    latencyMs = 148L
                )
            )
        }

        override suspend fun synthesizeMultiAppDaisyChainLive(
            directive: String,
            appNames: List<String>,
            protocolBadge: String,
            sharedVaultContext: String,
            isPersian: Boolean
        ): Result<MultiAppChainAiResult> {
            if (shouldFail) return Result.failure(IllegalStateException("Gemini 4 daisy-chain error"))
            val model = if (simulateFallback) GEMINI_4_FALLBACK_MODEL else GEMINI_4_PRIMARY_MODEL
            val hops = appNames.mapIndexed { idx, name ->
                MultiAppHopAiSpec(
                    appName = name,
                    roleBadge = if (idx == 0) "ARCHITECT" else "REVIEWER",
                    handoffPrompt = "Relay #${idx + 1} for $name: $directive",
                    synthesizedOutput = "Live Gemini 4 relay brief prepared for $name."
                )
            }
            return Result.success(
                MultiAppChainAiResult(
                    hops = hops,
                    unifiedSynthesisFa = "رله زنده چنداپلیکیشنی برای ${hops.size} اپ آماده شد.",
                    unifiedSynthesisEn = "Live Gemini 4 multi-app relay synthesized for ${hops.size} apps.",
                    modelUsed = model,
                    usedFallback = simulateFallback,
                    latencyMs = 132L
                )
            )
        }
    }

    // 1. Gemini 4 Failover Executor: Primary Success, Timeout Failover, 503 Failover, and Non-Transient Fail-Fast
    @Test
    fun gemini4FailoverExecutor_primarySuccess_usesGemini4HydrogenWithoutFallback() = runBlocking {
        var fallbackInvoked = false
        val res = Gemini4FailoverExecutor.executeWithFailover(
            primaryTimeoutMs = 1_000L,
            fallbackTimeoutMs = 1_000L,
            primaryCall = { "Primary Gemini 4 answer" },
            fallbackCall = {
                fallbackInvoked = true
                "Fallback answer"
            }
        )
        assertTrue(res.isSuccess)
        val data = res.getOrThrow()
        assertEquals("Primary Gemini 4 answer", data.text)
        assertEquals(GEMINI_4_PRIMARY_MODEL, data.modelUsed)
        assertFalse(data.usedFallback)
        assertFalse(fallbackInvoked)
    }

    @Test
    fun gemini4FailoverExecutor_primaryTimeout_automaticallyFallsBackToGemini35FlashLite() = runBlocking {
        var fallbackInvoked = false
        val res = Gemini4FailoverExecutor.executeWithFailover(
            primaryTimeoutMs = 60L,
            fallbackTimeoutMs = 1_000L,
            primaryCall = {
                delay(400L)
                "Too late"
            },
            fallbackCall = {
                fallbackInvoked = true
                "Recovered on gemini-3.5-flash-lite"
            }
        )
        assertTrue(res.isSuccess)
        val data = res.getOrThrow()
        assertTrue(fallbackInvoked)
        assertEquals("Recovered on gemini-3.5-flash-lite", data.text)
        assertEquals(GEMINI_4_FALLBACK_MODEL, data.modelUsed)
        assertTrue(data.usedFallback)
    }

    @Test
    fun gemini4FailoverExecutor_transient503_fallsBackToSecondaryModel() = runBlocking {
        val res = Gemini4FailoverExecutor.executeWithFailover(
            primaryCall = { throw IllegalStateException("HTTP 503 Service Unavailable: high demand") },
            fallbackCall = { "Fallback succeeded after 503" }
        )
        assertTrue(res.isSuccess)
        val data = res.getOrThrow()
        assertEquals(GEMINI_4_FALLBACK_MODEL, data.modelUsed)
        assertTrue(data.usedFallback)
        assertEquals("Fallback succeeded after 503", data.text)
    }

    @Test
    fun gemini4FailoverExecutor_nonTransientAppCheckOr400_failsFastWithoutCallingFallback() = runBlocking {
        var fallbackInvoked = false
        val res = Gemini4FailoverExecutor.executeWithFailover(
            primaryCall = { throw IllegalStateException("HTTP 403 App Check token rejected") },
            fallbackCall = {
                fallbackInvoked = true
                "Should never run"
            }
        )
        assertTrue(res.isFailure)
        assertFalse(fallbackInvoked)
        assertTrue(res.exceptionOrNull()!!.message!!.contains("App Check"))
    }

    // 2. Bilingual TTS Sanitizer & Lifecycle-Managed TTS State
    @Test
    fun ttsSanitizer_stripsMarkdownAndDetectsPersianAndEnglishLocales() {
        val cleanedFa = DevenTtsSanitizer.stripMarkdownForSpeech("## **سلام** [DEVEN](https://example.com) ```val x = 1``` دنیای زنده")
        assertFalse(cleanedFa.contains("**"))
        assertFalse(cleanedFa.contains("```"))
        assertTrue(cleanedFa.contains("سلام"))
        assertTrue(cleanedFa.contains("DEVEN"))
        assertEquals("fa-IR", DevenTtsSanitizer.detectLocaleTag(cleanedFa, preferPersian = false))

        val cleanedEn = DevenTtsSanitizer.stripMarkdownForSpeech("### Live **Gemini 4** pipeline verified successfully")
        assertEquals("en-US", DevenTtsSanitizer.detectLocaleTag(cleanedEn, preferPersian = true))
    }

    @Test
    fun ttsToggleAndStop_usesInjectedTtsSpeakerAndResetsStateOnCompletionAndStop() {
        val vm = MainViewModel()
        val fakeTts = FakeTtsSpeaker()
        vm.setWave12DependenciesForTest(ttsSpeaker = fakeTts)

        vm.toggleTtsReadAloud("**گزارش زنده Gemini 4 آماده شد**")
        assertTrue(vm.uiState.value.isTtsSpeaking)
        assertEquals("fa-IR", vm.uiState.value.ttsActiveLocaleTag)
        assertTrue(vm.uiState.value.ttsSpokenPreview.contains("گزارش زنده"))

        // Utterance completion callback resets isTtsSpeaking automatically
        fakeTts.pendingOnCompleted?.invoke()
        assertFalse(vm.uiState.value.isTtsSpeaking)
        assertEquals("", vm.uiState.value.ttsSpokenPreview)

        // Start English utterance then explicitly stop
        vm.toggleTtsReadAloud("Live Gemini 4 architecture audit complete.")
        assertTrue(vm.uiState.value.isTtsSpeaking)
        assertEquals("en-US", vm.uiState.value.ttsActiveLocaleTag)

        vm.stopTtsReadAloud()
        assertFalse(vm.uiState.value.isTtsSpeaking)
        assertTrue(fakeTts.stopCount >= 1)
    }

    // 3. Async Live GitHub REST API v3 Inspector (Success + Honest Failure without Fabricated Stats)
    @Test
    fun liveGitHubInspector_successPopulatesLiveRepoMetrics_andFailureReportsHonestErrorWithoutFabrication() {
        val vm = MainViewModel()
        val fakeGh = FakeGitHubClient(
            nextResult = Result.success(
                GitHubLiveRepoSnapshot(
                    repoSlug = "google/gson",
                    branch = "main",
                    httpStatus = 200,
                    primaryLanguage = "Java",
                    starsCount = 23500,
                    openIssuesCount = 412,
                    defaultBranch = "main",
                    rootEntries = listOf("gson/", "pom.xml", "README.md", "CHANGELOG.md"),
                    latestCommitSha = "a1b2c3d",
                    latestCommitMessage = "Optimize JsonReader buffer",
                    totalFilesCount = 4,
                    sourceFilesCount = 2,
                    estimatedBytes = 94_200L,
                    latencyMs = 110L
                )
            )
        )
        vm.setWave12DependenciesForTest(githubClient = fakeGh)

        vm.inspectGitHubRepositoryLive("google/gson", "main")
        awaitCondition {
            !vm.livePipelineState.value.githubInspectLoading &&
                vm.uiState.value.githubRepoInspection.lastCommitSha == "a1b2c3d"
        }

        val successReport = vm.uiState.value.githubRepoInspection
        assertEquals("google/gson", fakeGh.lastRepoSlug)
        assertEquals("a1b2c3d", successReport.lastCommitSha)
        assertTrue(successReport.connectionModeBadge.contains("HTTP 200"))
        assertTrue(successReport.filesInspected.contains("pom.xml"))
        assertNull(vm.livePipelineState.value.githubInspectError)

        // Now simulate a 404 failure and ensure NO fabricated "68 Kotlin classes" appear
        fakeGh.nextResult = Result.failure(IllegalStateException("GitHub repo 'owner/missing' not found (HTTP 404)."))
        vm.inspectGitHubRepositoryLive("owner/missing", "main")
        awaitCondition {
            !vm.livePipelineState.value.githubInspectLoading &&
                vm.livePipelineState.value.githubInspectError != null
        }

        val err = vm.livePipelineState.value.githubInspectError
        assertNotNull(err)
        assertTrue(err!!.contains("HTTP 404"))
        assertEquals("ERROR", vm.uiState.value.githubRepoInspection.lastCommitSha)
        assertEquals(0, vm.uiState.value.githubRepoInspection.kotlinClassesCount)
        assertFalse(vm.uiState.value.githubRepoInspection.findingsSummaryEn.contains("68 Kotlin"))
    }

    // 4. Live Chained Prompt, 5-Stage Seamless Pipeline, and Multi-App Daisy-Chain Relay + Failover Telemetry
    @Test
    fun liveChainedPrompt_fiveStagePipeline_andMultiAppDaisyChain_executeViaLiveGatewayWithErrorRecovery() {
        val vm = MainViewModel()
        val fakeGateway = FakeWave12LiveGateway(shouldFail = false, simulateFallback = true)
        vm.setLivePipelineDependenciesForTest(gateway = fakeGateway, mcpClient = null)

        // 4A. 3-Stage Prompt Chain (with failover telemetry)
        vm.runChainedPromptWithLiveGemini("Harden Compose state bus")
        awaitCondition {
            !vm.livePipelineState.value.promptChainLoading &&
                vm.uiState.value.promptChainSteps.any { it.synthesizedOutput.contains("Live Gemini 4 spec") }
        }
        assertEquals(3, vm.uiState.value.promptChainSteps.size)
        assertNull(vm.livePipelineState.value.promptChainError)
        assertEquals(GEMINI_4_FALLBACK_MODEL, vm.livePipelineState.value.activeModelId)
        assertTrue(vm.livePipelineState.value.lastAiUsedFallback)

        // 4B. 5-Stage Seamless Pipeline (primary model, syncs Vault + Tasks)
        fakeGateway.simulateFallback = false
        val initialVaultCount = vm.uiState.value.obsidianNotes.size
        vm.runSeamlessEndToEndPipelineWithLiveGemini("Deploy Wave 12 Gemini 4 release")
        awaitCondition {
            !vm.livePipelineState.value.seamlessPipelineLoading &&
                vm.uiState.value.latestSeamlessPipelineRun?.summaryEn?.contains("Live Gemini 4") == true
        }
        assertEquals(5, vm.uiState.value.latestSeamlessPipelineRun!!.stages.size)
        assertTrue(vm.uiState.value.obsidianNotes.size >= initialVaultCount + 1)
        assertEquals(GEMINI_4_PRIMARY_MODEL, vm.livePipelineState.value.activeModelId)
        assertFalse(vm.livePipelineState.value.lastAiUsedFallback)

        // 4C. Multi-App Daisy-Chain Relay
        vm.runMultiAppDaisyChainRelayWithLiveGemini("Compare offline-first caching strategies")
        awaitCondition {
            !vm.livePipelineState.value.daisyChainLoading &&
                vm.uiState.value.latestMultiAppChainRun.unifiedChainSynthesisEn.contains("Live Gemini 4")
        }
        assertTrue(vm.uiState.value.latestMultiAppChainRun.hops.isNotEmpty())
        assertNull(vm.livePipelineState.value.daisyChainError)

        // 4D. Honest error reporting on failure
        fakeGateway.shouldFail = true
        vm.runChainedPromptWithLiveGemini("Trigger failure path")
        awaitCondition {
            !vm.livePipelineState.value.promptChainLoading &&
                vm.livePipelineState.value.promptChainError != null
        }
        assertTrue(vm.livePipelineState.value.promptChainError!!.contains("Gemini 4 chain timeout"))
    }

    // 5. Bi-Directional Return Bridge Empty Clipboard Guard (No Fabricated ChatGPT Reply)
    @Test
    fun biDirectionalReturnBridge_emptyClipboard_returnsHonestClipboardEmptyStatusWithoutFabricatedPayload() {
        val vm = MainViewModel()
        val payload = vm.ingestBiDirectionalReturnPayload(sourceChannel = "CLIPBOARD_BRIDGE", rawText = "")

        assertEquals("CLIPBOARD_EMPTY", payload.routedToSubsystem)
        assertTrue(payload.capturedText.isBlank())
        assertEquals(0, payload.wordCount)
        assertFalse(payload.capturedText.contains("Architecture Audit Result"))
    }

    // 6. Compose UI: Gemini 4 Live Badge, Failover Badge, and Live TTS Speaking Stop Strip
    @Test
    fun composeUi_rendersGemini4LiveBadge_failoverBadge_andLiveTtsStopStrip() {
        val vm = MainViewModel()
        val fakeTts = FakeTtsSpeaker()
        vm.setWave12DependenciesForTest(ttsSpeaker = fakeTts)
        vm.toggleTtsReadAloud("Testing live Gemini 4 voice playback strip.")

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                NexusConsoleScreen(viewModel = vm)
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nexus_console_list")
            .performScrollToNode(hasTestTag("home_chat_toolbar"))
        composeRule.onNodeWithTag("console_live_gemini_badge")
            .assertIsDisplayed()
            .assertTextContains("GEMINI 4 LIVE", substring = true)

        composeRule.onNodeWithTag("console_live_tts_strip")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("stop_tts_pill_button")
            .assertIsDisplayed()
            .performClick()

        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.isTtsSpeaking)
    }

    @Test
    fun liveGeminiBadge_displaysFailoverStateWhenUsedFallbackIsTrue() {
        composeRule.setContent {
            DevoidNexusTheme(isDarkTheme = true) {
                LiveGeminiBadge(
                    isPersian = false,
                    isStreaming = false,
                    usedFallback = true,
                    testTag = "failover_badge_test"
                )
            }
        }

        composeRule.onNodeWithTag("failover_badge_test")
            .assertIsDisplayed()
            .assertTextContains("GEMINI 4 FAILOVER", substring = true)
    }
}
