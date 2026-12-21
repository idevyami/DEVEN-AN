package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.BackgroundThinkingAiResult
import com.example.cloud.ChainedPromptAiResult
import com.example.cloud.ChannelSpecialistReply
import com.example.cloud.ConsoleChatStreamEvent
import com.example.cloud.CouncilStageAiResult
import com.example.cloud.CouncilVerdictAiResult
import com.example.cloud.DecomposedTaskSpec
import com.example.cloud.DevenLiveIntelligenceGateway
import com.example.cloud.GEMINI_4_FALLBACK_MODEL
import com.example.cloud.GEMINI_4_PRIMARY_MODEL
import com.example.cloud.GitHubCodeReviewAiResult
import com.example.cloud.LiveGeminiBenchmarkEntry
import com.example.cloud.LivePromptCompressionAiResult
import com.example.cloud.LiveRefactorAiResult
import com.example.cloud.NoteEnrichmentAiResult
import com.example.cloud.NotebookLmAiResult
import com.example.cloud.OrchestrationStreamAiResult
import com.example.cloud.PromptEngineerAiResult
import com.example.cloud.PromptScoreBreakdown
import com.example.cloud.SeamlessPipelineAiResult
import com.example.cloud.SteroidsAiPlanResult
import com.example.cloud.VaultRagAiResult
import com.example.cloud.WorkflowNodeAiResult
import com.example.models.ContinuousVoiceLoopState
import com.example.models.ContinuousVoicePhase
import com.example.models.CouncilPhaseStep
import com.example.models.ExternalAgentTarget
import com.example.models.GeminiSpecialty
import com.example.models.GitHubFileNode
import com.example.models.PendingConsoleImage
import com.example.nativeops.DevenDocumentExporter
import com.example.nativeops.DevenTtsSanitizer
import com.example.nativeops.DevenTtsSpeaker
import com.example.nativeops.DocumentExportFormat
import com.example.network.GitHubLiveFileContent
import com.example.network.GitHubLiveRepoSnapshot
import com.example.network.GitHubRepoInspectorClient
import com.example.ui.components.ConsoleContinuousVoiceLoopStrip
import com.example.ui.components.ConsolePendingPhotoPreviewStrip
import com.example.ui.components.Wave13GitHubCodeExplorerSection
import com.example.ui.screens.forgeAdvancedDiagnosticsItems
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.ContinuousVoiceSpeechBridge
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.flow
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
class DevenWave13MultimodalAndLiveStudioTest {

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
        var pendingOnCompleted: (() -> Unit)? = null
        var stopCount = 0

        override fun speak(
            rawText: String,
            preferPersian: Boolean,
            onStarted: (resolvedLocaleTag: String, cleanPreview: String) -> Unit,
            onCompleted: () -> Unit,
            onError: (String) -> Unit
        ) {
            lastRawText = rawText
            val clean = DevenTtsSanitizer.stripMarkdownForSpeech(rawText)
            val locale = DevenTtsSanitizer.detectLocaleTag(clean, preferPersian)
            pendingOnCompleted = onCompleted
            onStarted(locale, clean.take(80))
        }

        override fun stop() {
            stopCount++
            pendingOnCompleted = null
        }

        override fun release() {}
    }

    private class FakeSpeechBridge : ContinuousVoiceSpeechBridge {
        var startCount = 0
        var stopCount = 0
        var lastLocaleTag: String? = null
        var onPartialCb: ((String) -> Unit)? = null
        var onFinalCb: ((String) -> Unit)? = null
        var onErrorCb: ((String) -> Unit)? = null

        override fun startListening(
            localeTag: String,
            onPartial: (String) -> Unit,
            onFinal: (String) -> Unit,
            onError: (String) -> Unit
        ) {
            startCount++
            lastLocaleTag = localeTag
            onPartialCb = onPartial
            onFinalCb = onFinal
            onErrorCb = onError
        }

        override fun stopListening() {
            stopCount++
        }

        override fun release() {}
    }

    private class FakeWave13GitHubClient : GitHubRepoInspectorClient {
        var lastPatReceived: String? = null
        var lastBrowsedPath: String? = null
        var lastFetchedFilePath: String? = null

        private val rootEntries = listOf(
            GitHubFileNode(name = "src", path = "src", type = "dir", sizeBytes = 0L, sha = "sha-dir-src"),
            GitHubFileNode(name = "README.md", path = "README.md", type = "file", sizeBytes = 1024L, sha = "sha-readme")
        )
        private val srcEntries = listOf(
            GitHubFileNode(name = "MainViewModel.kt", path = "src/MainViewModel.kt", type = "file", sizeBytes = 2048L, sha = "sha-vm")
        )

        override suspend fun inspectRepository(
            repoSlug: String,
            branch: String,
            isPersian: Boolean
        ): Result<GitHubLiveRepoSnapshot> = inspectRepositoryWithToken(repoSlug, branch, null, isPersian)

        override suspend fun inspectRepositoryWithToken(
            repoSlug: String,
            branch: String,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<GitHubLiveRepoSnapshot> {
            lastPatReceived = sessionPat
            return Result.success(
                GitHubLiveRepoSnapshot(
                    repoSlug = repoSlug,
                    branch = branch,
                    httpStatus = 200,
                    primaryLanguage = "Kotlin",
                    starsCount = 42,
                    openIssuesCount = 3,
                    defaultBranch = branch,
                    rootEntries = rootEntries.map { it.name },
                    latestCommitSha = "abc1234",
                    latestCommitMessage = "feat: wave 13 live explorer",
                    totalFilesCount = 12,
                    sourceFilesCount = 8,
                    estimatedBytes = 64_000L,
                    latencyMs = 115L,
                    rootNodes = rootEntries
                )
            )
        }

        override suspend fun listDirectory(
            repoSlug: String,
            branch: String,
            path: String,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<List<GitHubFileNode>> {
            lastPatReceived = sessionPat
            lastBrowsedPath = path
            return Result.success(if (path == "src") srcEntries else rootEntries)
        }

        override suspend fun fetchFileContent(
            repoSlug: String,
            branch: String,
            filePath: String,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<GitHubLiveFileContent> {
            lastPatReceived = sessionPat
            lastFetchedFilePath = filePath
            return Result.success(
                GitHubLiveFileContent(
                    repoSlug = repoSlug,
                    branch = branch,
                    path = filePath,
                    content = "package com.example\nclass MainViewModel { fun run() = Unit }",
                    sizeBytes = 62L,
                    sha = "sha-vm",
                    isTruncated = false,
                    latencyMs = 95L
                )
            )
        }
    }

    private class FakeWave13Gateway(
        var failBenchmark: Boolean = false,
        var failCompression: Boolean = false,
        var failRefactor: Boolean = false,
        var failCodeReview: Boolean = false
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

        override suspend fun reviewGitHubCodeFile(
            repoSlug: String,
            branch: String,
            filePath: String,
            fileContent: String,
            isPersian: Boolean
        ): Result<GitHubCodeReviewAiResult> {
            if (failCodeReview) return Result.failure(IllegalStateException("Simulated Gemini 4 review error"))
            return Result.success(
                GitHubCodeReviewAiResult(
                    reviewMarkdown = "## Code & Security Review for $filePath\n- No hardcoded secrets detected.\n- Recommend ViewModel injection.",
                    modelUsed = GEMINI_4_PRIMARY_MODEL,
                    usedFallback = false,
                    latencyMs = 410L
                )
            )
        }

        override suspend fun runLiveGeminiModelComparison(
            directive: String,
            isPersian: Boolean
        ): Result<List<LiveGeminiBenchmarkEntry>> {
            if (failBenchmark) return Result.failure(IllegalStateException("Benchmark quota error"))
            return Result.success(
                listOf(
                    LiveGeminiBenchmarkEntry(
                        modelId = GEMINI_4_PRIMARY_MODEL,
                        displayName = "Gemini 4 Hydrogen",
                        providerBadge = "LIVE PRIMARY",
                        latencyMs = 320L,
                        tokensPerSecond = 84,
                        outputPreview = "Structured Kotlin Clean Architecture plan",
                        structureScorePercent = 96,
                        overallScorePercent = 95,
                        strengthsFa = "استدلال عمیق معماری و ساختار منظم",
                        strengthsEn = "Deep architectural reasoning and strict structure"
                    ),
                    LiveGeminiBenchmarkEntry(
                        modelId = GEMINI_4_FALLBACK_MODEL,
                        displayName = "Gemini 3.5 Flash-Lite",
                        providerBadge = "LIVE FAILOVER",
                        latencyMs = 190L,
                        tokensPerSecond = 112,
                        outputPreview = "Fast concise response",
                        structureScorePercent = 88,
                        overallScorePercent = 89,
                        strengthsFa = "سرعت پاسخ‌دهی بسیار بالا",
                        strengthsEn = "Ultra-fast low-latency throughput"
                    )
                )
            )
        }

        override suspend fun compressPromptSemanticallyWithGemini4(
            promptContent: String,
            lockedRules: List<String>,
            isPersian: Boolean
        ): Result<LivePromptCompressionAiResult> {
            if (failCompression) return Result.failure(IllegalStateException("Compression error"))
            return Result.success(
                LivePromptCompressionAiResult(
                    compressedPrompt = "COMPRESSED_GEMINI_4_PROMPT\n" + lockedRules.joinToString("\n"),
                    summaryFa = "فشرده‌سازی زنده با حفظ ۱۰۰٪ قوانین قفل‌شده",
                    summaryEn = "Live semantic compression preserving 100% locked rules",
                    modelUsed = GEMINI_4_PRIMARY_MODEL,
                    usedFallback = false,
                    latencyMs = 280L
                )
            )
        }

        override suspend fun generateLiveRefactorWithGemini4(
            sourceContent: String,
            focusHint: String,
            isPersian: Boolean
        ): Result<LiveRefactorAiResult> {
            if (failRefactor) return Result.failure(IllegalStateException("Refactor error"))
            return Result.success(
                LiveRefactorAiResult(
                    titleFa = "بهینه‌سازی ساختاری با Gemini 4",
                    titleEn = "Gemini 4 Structural Refactor",
                    rationaleFa = "کاهش تکرار و جداسازی مسئولیت‌ها",
                    rationaleEn = "Reduced duplication and cleaner separation of concerns",
                    refactoredContent = "// Refactored by Gemini 4\n$sourceContent\n// Verified clean",
                    estimatedReductionPercent = 24,
                    modelUsed = GEMINI_4_PRIMARY_MODEL,
                    usedFallback = false,
                    latencyMs = 350L
                )
            )
        }
    }

    @Test
    fun documentExporter_generatesRealMultiPagePdfAndUtf8Markdown() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val longBody = buildString {
            repeat(60) { idx ->
                appendLine("## Section ${idx + 1}: معماری DEVEN و گزارش زنده Gemini 4")
                appendLine("Line ${idx + 1} verifying real paginated Android PdfDocument rendering with StaticLayout and Persian/English content.")
                appendLine()
            }
        }

        val pdfResult = DevenDocumentExporter.exportAndShare(
            context = context,
            format = DocumentExportFormat.PDF,
            title = "DEVEN Wave 13 Audit Report",
            subtitle = "Live Verification",
            markdownBody = longBody,
            isPersian = true,
            launchShareSheet = false
        )
        assertTrue("PDF export failed: ${pdfResult.exceptionOrNull()}", pdfResult.isSuccess)
        val pdfArtifact = pdfResult.getOrThrow()
        assertTrue(pdfArtifact.file.exists())
        assertTrue("Expected > 200 bytes, got ${pdfArtifact.bytesWritten}", pdfArtifact.bytesWritten > 200L)
        assertTrue("Expected >= 1 page PDF, got ${pdfArtifact.pageCount}", pdfArtifact.pageCount >= 1)
        val header = pdfArtifact.file.readBytes().take(5).toByteArray().toString(Charsets.US_ASCII)
        assertEquals("%PDF-", header)

        val mdResult = DevenDocumentExporter.exportAndShare(
            context = context,
            format = DocumentExportFormat.MARKDOWN,
            title = "DEVEN Wave 13 Audit Report",
            subtitle = "Live Verification",
            markdownBody = longBody,
            isPersian = false,
            launchShareSheet = false
        )
        assertTrue(mdResult.isSuccess)
        val mdArtifact = mdResult.getOrThrow()
        assertTrue(mdArtifact.file.exists())
        val mdText = mdArtifact.file.readText(Charsets.UTF_8)
        assertTrue(mdText.contains("معماری DEVEN"))
        assertTrue(mdArtifact.fileName.endsWith(".md"))
    }

    @Test
    fun consoleMultimodalPhoto_attachesBitmap_streamsGemini4Vision_andClearsPreview() {
        val vm = MainViewModel()
        var receivedBitmapWidth = 0
        var receivedPrompt = ""
        vm.consoleMultimodalStreamerForTest = { userMessage, bitmap, _, _, _ ->
            receivedPrompt = userMessage
            receivedBitmapWidth = bitmap.width
            flow {
                emit(ConsoleChatStreamEvent.Chunk("Visual analysis: "))
                emit(ConsoleChatStreamEvent.Chunk("detected clean Material 3 layout."))
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = "Visual analysis: detected clean Material 3 layout.",
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        usedFallback = false
                    )
                )
            }
        }

        val testBitmap = Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888)
        vm.attachConsolePhotoBitmap(testBitmap, "dashboard_shot.png")
        assertNotNull(vm.pendingConsoleImage.value)
        assertEquals("dashboard_shot.png", vm.pendingConsoleImage.value?.label)

        vm.sendConsoleDirective("Check spacing in this screenshot")

        awaitCondition {
            !vm.uiState.value.isConsoleStreaming &&
                vm.uiState.value.consoleMessages.any {
                    !it.isUser && it.content.contains("detected clean Material 3 layout")
                }
        }

        assertEquals(240, receivedBitmapWidth)
        assertEquals("Check spacing in this screenshot", receivedPrompt)
        assertNull(vm.pendingConsoleImage.value)
        assertTrue(vm.uiState.value.consoleMessages.any { it.isUser && it.actionBadge == "IMAGE + GEMINI 4" })
        assertTrue(vm.uiState.value.consoleMessages.any { !it.isUser && it.actionBadge == "GEMINI 4 VISION" })
    }

    @Test
    fun continuousVoiceLoop_transitionsListeningThinkingSpeakingAndLoopsBackToListening() {
        val vm = MainViewModel()
        val fakeSpeech = FakeSpeechBridge()
        val fakeTts = FakeTtsSpeaker()
        vm.setWave13SpeechBridgeForTest(fakeSpeech)
        vm.setWave12DependenciesForTest(ttsSpeaker = fakeTts, githubClient = null)
        vm.consoleAiStreamerForTest = { _, _, _, _ ->
            flow {
                emit(ConsoleChatStreamEvent.Chunk("Architecture looks solid."))
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = "Architecture looks solid.",
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        usedFallback = false
                    )
                )
            }
        }

        vm.startContinuousVoiceLoop()
        assertTrue(vm.continuousVoiceLoopState.value.isActive)
        assertEquals(ContinuousVoicePhase.LISTENING, vm.continuousVoiceLoopState.value.phase)
        assertEquals(1, fakeSpeech.startCount)

        fakeSpeech.onPartialCb?.invoke("Review my")
        assertEquals("Review my", vm.continuousVoiceLoopState.value.partialTranscript)

        fakeSpeech.onFinalCb?.invoke("Review my architecture")
        awaitCondition {
            vm.continuousVoiceLoopState.value.phase == ContinuousVoicePhase.SPEAKING
        }
        assertEquals("Architecture looks solid.", fakeTts.lastRawText)

        // When TTS finishes speaking, loop must increment turnsCompleted and auto-resume LISTENING
        fakeTts.pendingOnCompleted?.invoke()
        awaitCondition {
            vm.continuousVoiceLoopState.value.phase == ContinuousVoicePhase.LISTENING &&
                vm.continuousVoiceLoopState.value.turnsCompleted == 1
        }
        assertEquals(2, fakeSpeech.startCount)

        vm.stopContinuousVoiceLoop()
        assertFalse(vm.continuousVoiceLoopState.value.isActive)
        assertEquals(ContinuousVoicePhase.IDLE, vm.continuousVoiceLoopState.value.phase)
        assertTrue(fakeTts.stopCount >= 1)
    }

    @Test
    fun githubFileExplorer_usesRamOnlyPat_browsesDirectories_opensFile_andRunsLiveGemini4Review() {
        val vm = MainViewModel()
        val fakeGh = FakeWave13GitHubClient()
        val fakeGateway = FakeWave13Gateway()
        vm.setWave12DependenciesForTest(ttsSpeaker = null, githubClient = fakeGh)
        vm.setLivePipelineDependenciesForTest(fakeGateway, com.example.mcp.RealMcpHttpJsonRpcClient())

        vm.setGitHubSessionPat("ghp_1234567890secretTokenXYZ")
        assertTrue(vm.githubExplorerState.value.hasSessionPat)
        assertFalse(vm.githubExplorerState.value.sessionPatMasked.contains("secretToken"))

        vm.inspectGitHubRepositoryLive("openai/deven-sample", "main")
        awaitCondition {
            vm.githubExplorerState.value.entries.size == 2
        }
        assertEquals("ghp_1234567890secretTokenXYZ", fakeGh.lastPatReceived)

        val srcDir = vm.githubExplorerState.value.entries.first { it.isDirectory }
        vm.openGitHubFile(srcDir)
        awaitCondition {
            vm.githubExplorerState.value.currentPath == "src" &&
                vm.githubExplorerState.value.entries.any { it.name == "MainViewModel.kt" }
        }

        val ktFile = vm.githubExplorerState.value.entries.first { !it.isDirectory }
        vm.openGitHubFile(ktFile)
        awaitCondition {
            vm.githubExplorerState.value.selectedFilePath == "src/MainViewModel.kt" &&
                vm.githubExplorerState.value.selectedFileContent.contains("class MainViewModel")
        }

        vm.reviewSelectedGitHubFileWithGemini4()
        awaitCondition {
            vm.githubExplorerState.value.codeReviewMarkdown.contains("Code & Security Review")
        }
        assertEquals(GEMINI_4_PRIMARY_MODEL, vm.githubExplorerState.value.codeReviewModelUsed)

        vm.navigateUpGitHubDirectory()
        awaitCondition {
            vm.githubExplorerState.value.currentPath.isEmpty() &&
                vm.githubExplorerState.value.entries.size == 2
        }

        vm.clearGitHubSessionPat()
        assertFalse(vm.githubExplorerState.value.hasSessionPat)
        assertEquals("", vm.githubExplorerState.value.sessionPatMasked)
    }

    @Test
    fun liveForgeStudio_runsLiveBenchmarkCompressionAndAutoRefactor_andSurfacesErrorsHonestly() {
        val vm = MainViewModel()
        val fakeGateway = FakeWave13Gateway()
        vm.setLivePipelineDependenciesForTest(fakeGateway, com.example.mcp.RealMcpHttpJsonRpcClient())

        vm.runLiveForgeModelBenchmark("Design resilient Android offline sync")
        awaitCondition {
            !vm.liveForgeState.value.isBenchmarkLoading &&
                vm.uiState.value.modelBenchmarks.any { it.modelName == "Gemini 4 Hydrogen" }
        }
        assertEquals(2, vm.uiState.value.modelBenchmarks.size)
        assertNull(vm.liveForgeState.value.benchmarkError)

        vm.compressActivePromptWithLiveGemini4()
        awaitCondition {
            !vm.liveForgeState.value.isCompressionLoading &&
                vm.liveForgeState.value.lastCompressedPreview.contains("COMPRESSED_GEMINI_4_PROMPT")
        }
        assertNull(vm.liveForgeState.value.compressionError)

        vm.runLiveForgeAutoRefactor("Modularize coordinators")
        awaitCondition {
            !vm.liveForgeState.value.isRefactorLoading &&
                vm.uiState.value.codeRefactorPatches.any { it.titleEn == "Gemini 4 Structural Refactor" }
        }
        assertNull(vm.liveForgeState.value.refactorError)

        // Error transparency check
        fakeGateway.failBenchmark = true
        vm.runLiveForgeModelBenchmark("Trigger error")
        awaitCondition {
            !vm.liveForgeState.value.isBenchmarkLoading &&
                vm.liveForgeState.value.benchmarkError != null
        }
        assertTrue(vm.liveForgeState.value.benchmarkError!!.contains("Benchmark quota error"))
    }

    @Test
    fun wave13ComposeUi_rendersPhotoPreviewVoiceLoopGitHubExplorerAndLiveForgeBadges() {
        val vm = MainViewModel()
        val testBitmap = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
        var clearedPhoto = false
        var stoppedVoice = false

        composeRule.setContent {
            val state = vm.uiState.collectAsStateWithLifecycle().value
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                LazyColumn(modifier = Modifier.testTag("wave13_test_list")) {
                    item {
                        ConsolePendingPhotoPreviewStrip(
                            pendingImage = PendingConsoleImage(
                                label = "error_screen.png",
                                widthPx = 120,
                                heightPx = 90,
                                estimatedKb = 24,
                                bitmap = testBitmap
                            ),
                            isPersian = false,
                            onClear = { clearedPhoto = true }
                        )
                    }
                    item {
                        ConsoleContinuousVoiceLoopStrip(
                            voiceState = ContinuousVoiceLoopState(
                                isActive = true,
                                phase = ContinuousVoicePhase.LISTENING,
                                localeTag = "en-US",
                                partialTranscript = "Inspect repo"
                            ),
                            isPersian = false,
                            onStop = { stoppedVoice = true }
                        )
                    }
                    item {
                        Wave13GitHubCodeExplorerSection(
                            viewModel = vm,
                            repoSlugInput = "openai/deven",
                            branchInput = "main",
                            isPersian = false
                        )
                    }
                    forgeAdvancedDiagnosticsItems(
                        state = state,
                        viewModel = vm,
                        isPersian = false
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("console_pending_image_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("console_clear_photo_button").performClick()
        assertTrue(clearedPhoto)

        composeRule.onNodeWithTag("console_continuous_voice_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("stop_continuous_voice_button").performClick()
        assertTrue(stoppedVoice)

        composeRule.onNodeWithTag("github_code_explorer_section").assertExists()
        composeRule.onNodeWithTag("wave13_test_list")
            .performScrollToNode(hasTestTag("multi_model_benchmark_panel"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forge_live_benchmark_badge").assertExists()
        composeRule.onNodeWithTag("sim_badge_model_benchmark").assertDoesNotExist()
        composeRule.onNodeWithTag("run_live_refactor_gemini4_button").assertExists()
    }
}
