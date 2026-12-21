package com.example

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.robolectric.shadows.ShadowLooper
import com.example.cloud.ConsoleChatStreamEvent
import com.example.cloud.GEMINI_4_PRIMARY_MODEL
import com.example.cloud.GEMINI_IMAGE_GEN_MODEL
import com.example.cloud.GeminiImageGeneratorGateway
import com.example.cloud.GeneratedImageOutput
import com.example.cloud.KnowledgeGraphAutoLinkResult
import com.example.cloud.KnowledgeGraphAutoLinkerGateway
import com.example.models.AiImageAspectRatioOption
import com.example.models.AiImageStudioState
import com.example.models.ConsoleDocumentKind
import com.example.models.GitHubCreatedArtifact
import com.example.models.GitHubFileNode
import com.example.models.GitHubWriteOpsState
import com.example.models.KnowledgeGraphAutoLinkState
import com.example.models.KnowledgeGraphAutoLinkSuggestion
import com.example.models.ObsidianVaultNote
import com.example.models.PendingConsoleDocument
import com.example.models.PendingConsoleImage
import com.example.network.GitHubLiveCreatedItem
import com.example.network.GitHubLiveFileContent
import com.example.network.GitHubLiveRepoSnapshot
import com.example.network.GitHubRepoInspectorClient
import com.example.ui.components.ConsolePendingDocumentPreviewStrip
import com.example.ui.components.InteractiveZoomableKnowledgeGraphCard
import com.example.ui.components.KnowledgeGraphLayoutBuilder
import com.example.ui.components.Wave14AiImageStudioCard
import com.example.ui.components.Wave14GitHubLiveWriteOpsSection
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.flow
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
class DevenWave14MultimodalAndDevTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitCondition(timeoutMs: Long = 4_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (predicate()) return
            Thread.sleep(15L)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private class FakeWave14ImageGenerator(
        private val shouldFail: Boolean = false
    ) : GeminiImageGeneratorGateway {
        var lastPrompt: String? = null
        var lastRatio: AiImageAspectRatioOption? = null
        var lastSourceBitmap: Bitmap? = null

        override suspend fun generateOrEditImage(
            prompt: String,
            aspectRatio: AiImageAspectRatioOption,
            sourceBitmap: Bitmap?,
            isPersian: Boolean
        ): Result<GeneratedImageOutput> {
            lastPrompt = prompt
            lastRatio = aspectRatio
            lastSourceBitmap = sourceBitmap
            if (shouldFail) {
                return Result.failure(IllegalStateException("Quota exceeded on $GEMINI_IMAGE_GEN_MODEL"))
            }
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            return Result.success(
                GeneratedImageOutput(
                    bitmap = bmp,
                    modelUsed = GEMINI_IMAGE_GEN_MODEL,
                    latencyMs = 420L
                )
            )
        }
    }

    private class FakeWave14GitHubClient : GitHubRepoInspectorClient {
        var lastIssueTitle: String? = null
        var lastIssueLabels: List<String> = emptyList()
        var lastPrHead: String? = null
        var lastPrBase: String? = null
        var lastPrDraft: Boolean = false

        override suspend fun inspectRepository(
            repoSlug: String,
            branch: String,
            isPersian: Boolean
        ): Result<GitHubLiveRepoSnapshot> = Result.failure(UnsupportedOperationException("unused"))

        override suspend fun listDirectory(
            repoSlug: String,
            branch: String,
            path: String,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<List<GitHubFileNode>> = Result.success(emptyList())

        override suspend fun fetchFileContent(
            repoSlug: String,
            branch: String,
            filePath: String,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<GitHubLiveFileContent> = Result.failure(UnsupportedOperationException("unused"))

        override suspend fun listBranches(
            repoSlug: String,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<List<String>> = Result.success(listOf("main", "develop", "feature/wave14-ai"))

        override suspend fun createIssue(
            repoSlug: String,
            title: String,
            body: String,
            labels: List<String>,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<GitHubLiveCreatedItem> {
            if (sessionPat.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Missing PAT"))
            }
            lastIssueTitle = title
            lastIssueLabels = labels
            return Result.success(
                GitHubLiveCreatedItem(
                    kind = "ISSUE",
                    number = 108,
                    title = title,
                    htmlUrl = "https://github.com/$repoSlug/issues/108",
                    stateLabel = "open",
                    repoSlug = repoSlug,
                    latencyMs = 140L
                )
            )
        }

        override suspend fun createPullRequest(
            repoSlug: String,
            title: String,
            body: String,
            headBranch: String,
            baseBranch: String,
            isDraft: Boolean,
            sessionPat: String?,
            isPersian: Boolean
        ): Result<GitHubLiveCreatedItem> {
            if (sessionPat.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Missing PAT"))
            }
            lastPrHead = headBranch
            lastPrBase = baseBranch
            lastPrDraft = isDraft
            return Result.success(
                GitHubLiveCreatedItem(
                    kind = "PR",
                    number = 214,
                    title = title,
                    htmlUrl = "https://github.com/$repoSlug/pull/214",
                    stateLabel = if (isDraft) "draft" else "open",
                    repoSlug = repoSlug,
                    latencyMs = 190L
                )
            )
        }
    }

    private class FakeWave14GraphAutoLinker(
        private val targetNoteTitleOverride: String? = null
    ) : KnowledgeGraphAutoLinkerGateway {
        override suspend fun discoverSemanticLinks(
            notes: List<ObsidianVaultNote>,
            isPersian: Boolean
        ): Result<KnowledgeGraphAutoLinkResult> {
            val targetTitle = targetNoteTitleOverride
                ?: notes.drop(1).firstOrNull { candidate ->
                    notes.first().wikiLinks.none { it.equals("[[${candidate.title}]]", ignoreCase = true) }
                }?.title
                ?: notes[1].title
            val source = notes.firstOrNull { !it.title.equals(targetTitle, ignoreCase = true) } ?: notes.first()
            return Result.success(
                KnowledgeGraphAutoLinkResult(
                    suggestions = listOf(
                        KnowledgeGraphAutoLinkSuggestion(
                            sourceNoteId = source.id,
                            sourceTitle = source.title,
                            targetTitle = targetTitle,
                            wikiLinkTag = "[[$targetTitle]]",
                            rationale = "Shared architecture domain"
                        )
                    ),
                    modelUsed = GEMINI_4_PRIMARY_MODEL,
                    usedFallback = false,
                    latencyMs = 215L
                )
            )
        }
    }

    @Test
    fun consolePdfAndCodeDocumentAttachmentStreamsLiveGemini4AnalysisAndClearsPendingDoc() {
        val vm = MainViewModel()
        var capturedDocName: String? = null
        var capturedKind: ConsoleDocumentKind? = null

        vm.consoleDocumentStreamerForTest = { _, doc, _, _, _ ->
            capturedDocName = doc.fileName
            capturedKind = doc.kind
            flow {
                emit(ConsoleChatStreamEvent.Chunk("PDF architectural summary complete. "))
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = "PDF architectural summary complete.",
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        latencyMs = 150L,
                        usedFallback = false
                    )
                )
            }
        }

        val pdfDoc = PendingConsoleDocument(
            fileName = "architecture_spec.pdf",
            mimeType = "application/pdf",
            sizeBytes = 64 * 1024L,
            kind = ConsoleDocumentKind.PDF,
            pdfBytes = "%PDF-1.7 sample".toByteArray()
        )
        vm.attachConsoleDocumentDirect(pdfDoc)
        assertNotNull(vm.pendingConsoleDocument.value)

        vm.sendConsoleDirective("")

        awaitCondition {
            !vm.uiState.value.isConsoleStreaming &&
                vm.uiState.value.consoleMessages.any { it.content.contains("PDF architectural summary complete") }
        }

        assertEquals("architecture_spec.pdf", capturedDocName)
        assertEquals(ConsoleDocumentKind.PDF, capturedKind)
        assertNull("Pending document should be consumed after sending", vm.pendingConsoleDocument.value)
        val assistantMsg = vm.uiState.value.consoleMessages.last { !it.isUser }
        assertTrue(
            "Expected GEMINI 4 DOC badge, got: ${assistantMsg.actionBadge}",
            assistantMsg.actionBadge?.contains("GEMINI 4 DOC") == true
        )
    }

    @Test
    fun aiImageStudioGeneratesAndEditsPhotoWithStrictMockBanOnError() {
        val vm = MainViewModel()
        val fakeGen = FakeWave14ImageGenerator(shouldFail = false)
        vm.setWave14ImageGeneratorForTest(fakeGen)

        vm.selectAiImageAspectRatio(AiImageAspectRatioOption.LANDSCAPE_16_9)
        vm.updateAiImagePrompt("Minimalist cyber studio desk with cyan rim light")
        vm.generateOrEditAiImage(context = null, useAttachedPhotoForEdit = false)

        awaitCondition {
            !vm.aiImageStudioState.value.isGenerating && vm.aiImageStudioState.value.latestImage != null
        }

        val generated = vm.aiImageStudioState.value.latestImage!!
        assertEquals(AiImageAspectRatioOption.LANDSCAPE_16_9, generated.aspectRatio)
        assertEquals(GEMINI_IMAGE_GEN_MODEL, generated.modelUsed)
        assertFalse(generated.isEditedFromPhoto)
        assertNull(fakeGen.lastSourceBitmap)

        // Attach generated image to console and run photo-edit flow
        vm.attachGeneratedImageToConsoleForEdit(generated)
        assertNotNull(vm.pendingConsoleImage.value)
        vm.generateOrEditAiImage(
            context = null,
            promptOverride = "Add warm sunset lighting",
            useAttachedPhotoForEdit = true
        )

        awaitCondition {
            !vm.aiImageStudioState.value.isGenerating && vm.aiImageStudioState.value.history.size == 2
        }
        assertNotNull(fakeGen.lastSourceBitmap)
        assertTrue(vm.aiImageStudioState.value.latestImage!!.isEditedFromPhoto)

        // Strict mock ban: when API fails, no fake image is added and explicit error is surfaced
        val prevCount = vm.aiImageStudioState.value.history.size
        vm.setWave14ImageGeneratorForTest(FakeWave14ImageGenerator(shouldFail = true))
        vm.generateOrEditAiImage(context = null, promptOverride = "Trigger quota failure")
        awaitCondition {
            !vm.aiImageStudioState.value.isGenerating && !vm.aiImageStudioState.value.errorMessage.isNullOrBlank()
        }
        assertEquals(prevCount, vm.aiImageStudioState.value.history.size)
        assertTrue(vm.aiImageStudioState.value.errorMessage!!.contains("Quota exceeded"))
    }

    @Test
    fun liveGitHubWriteOpsLoadsBranchesCreatesIssueAndPullRequestAndEnforcesPat() {
        val vm = MainViewModel()
        val fakeGh = FakeWave14GitHubClient()
        vm.setWave12DependenciesForTest(githubClient = fakeGh)

        // Without PAT, creating an Issue must fail explicitly
        vm.clearGitHubSessionPat()
        vm.createLiveGitHubIssue(
            repoSlug = "octocat/deven",
            title = "Add PDF multimodal reader",
            body = "Details",
            labelsCsv = "enhancement, ai"
        )
        awaitCondition { !vm.githubWriteOpsState.value.lastError.isNullOrBlank() }
        assertTrue(vm.githubWriteOpsState.value.createdArtifacts.isEmpty())

        // With RAM-only PAT, branches + Issue + Draft PR succeed with real artifact URLs
        vm.setGitHubSessionPat("ghp_wave14_test_session_token")
        vm.loadGitHubBranches("octocat/deven")
        awaitCondition { vm.githubWriteOpsState.value.branches.size == 3 }
        assertTrue(vm.githubWriteOpsState.value.branches.contains("feature/wave14-ai"))

        vm.createLiveGitHubIssue(
            repoSlug = "octocat/deven",
            title = "Add PDF multimodal reader",
            body = "Live Gemini 4 PDF support",
            labelsCsv = "enhancement, ai"
        )
        awaitCondition { vm.githubWriteOpsState.value.createdArtifacts.any { it.kind == "ISSUE" && it.number == 108 } }
        assertEquals(listOf("enhancement", "ai"), fakeGh.lastIssueLabels)

        vm.createLiveGitHubPullRequest(
            repoSlug = "octocat/deven",
            title = "feat: Wave 14 live studio",
            body = "Adds image studio & GitHub writes",
            headBranch = "feature/wave14-ai",
            baseBranch = "main",
            isDraft = true
        )
        awaitCondition { vm.githubWriteOpsState.value.createdArtifacts.any { it.kind == "PR" && it.number == 214 } }
        assertEquals("feature/wave14-ai", fakeGh.lastPrHead)
        assertEquals("main", fakeGh.lastPrBase)
        assertTrue(fakeGh.lastPrDraft)
    }

    @Test
    fun knowledgeGraphAiAutoLinkDiscoversAndPersistsSemanticWikiLinksIntoGraphEdges() {
        val vm = MainViewModel()
        // Allow MainViewModel async IO hydration to settle before mutating vault notes
        Thread.sleep(80L)
        ShadowLooper.idleMainLooper()
        // Create a guaranteed unlinked note so AI Auto-Link always has a new target to link
        vm.saveGeminiOutputToObsidian(
            title = "Wave14_Semantic_Target",
            markdownContent = "Semantic target note for AI graph linking verification."
        )
        val createdTarget = vm.uiState.value.obsidianNotes.firstOrNull {
            it.title.contains("Wave14_Semantic_Target")
        } ?: vm.uiState.value.obsidianNotes.last()
        vm.setWave14GraphAutoLinkerForTest(FakeWave14GraphAutoLinker(targetNoteTitleOverride = createdTarget.title))

        assertTrue(vm.uiState.value.obsidianNotes.size >= 2)
        val firstNoteBefore = vm.uiState.value.obsidianNotes.first { it.id != createdTarget.id }
        val expectedWikiTag = "[[${createdTarget.title}]]"

        vm.runKnowledgeGraphAiAutoLink()

        awaitCondition {
            !vm.knowledgeGraphAutoLinkState.value.isRunning &&
                vm.knowledgeGraphAutoLinkState.value.lastAddedLinksCount >= 1
        }

        val updatedFirstNote = vm.uiState.value.obsidianNotes.first { it.id == firstNoteBefore.id }
        assertTrue(
            "Expected $expectedWikiTag in wikiLinks: ${updatedFirstNote.wikiLinks}",
            updatedFirstNote.wikiLinks.any { it.equals(expectedWikiTag, ignoreCase = true) }
        )

        val (_, edges) = KnowledgeGraphLayoutBuilder.buildGraph(vm.uiState.value)
        assertTrue(
            "KnowledgeGraphLayoutBuilder should emit semantic WikiLink edges",
            edges.any { it.isSemanticWikiEdge }
        )
    }

    @Test
    fun wave14ComposeComponentsRenderAndRespondToUserInteractions() {
        val sampleBmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        var clearedDoc = false
        var generatedClicked = false
        var autoLinkClicked = false
        var createIssueClicked = false

        val sampleDoc = PendingConsoleDocument(
            fileName = "MainViewModel.kt",
            mimeType = "text/x-kotlin",
            sizeBytes = 18 * 1024L,
            kind = ConsoleDocumentKind.CODE_OR_TEXT,
            textContent = "class MainViewModel {}"
        )
        val sampleStudio = AiImageStudioState(
            promptInput = "Cyberpunk Persian calligraphy",
            selectedAspectRatio = AiImageAspectRatioOption.SQUARE_1_1
        )
        val sampleGhWrite = GitHubWriteOpsState(
            branches = listOf("main", "feat/wave14"),
            createdArtifacts = listOf(
                GitHubCreatedArtifact(
                    id = "gh_1",
                    kind = "ISSUE",
                    number = 42,
                    title = "Ship Wave 14",
                    htmlUrl = "https://github.com/octocat/deven/issues/42",
                    stateLabel = "open",
                    repoSlug = "octocat/deven",
                    createdAt = "12:00"
                )
            )
        )
        val sampleState = MainViewModel().uiState.value

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.testTag("wave14_test_lazy_col")
                ) {
                    item {
                        ConsolePendingDocumentPreviewStrip(
                            pendingDocument = sampleDoc,
                            isPersian = false,
                            onQuickPromptSelect = {},
                            onClear = { clearedDoc = true }
                        )
                    }
                    item {
                        Wave14AiImageStudioCard(
                            studioState = sampleStudio,
                            pendingConsoleImage = PendingConsoleImage(
                                bitmap = sampleBmp,
                                label = "ref.png",
                                widthPx = 48,
                                heightPx = 48,
                                estimatedKb = 12
                            ),
                            isPersian = false,
                            onPromptChange = {},
                            onSelectAspectRatio = {},
                            onGenerate = { generatedClicked = true },
                            onEditAttachedPhoto = {},
                            onCancel = {},
                            onShareImage = {},
                            onAttachForEdit = {},
                            onSelectHistoryRecord = {},
                            onDismissError = {}
                        )
                    }
                    item {
                        Wave14GitHubLiveWriteOpsSection(
                            writeState = sampleGhWrite,
                            repoSlug = "octocat/deven",
                            defaultBranch = "main",
                            isPersian = false,
                            onLoadBranches = {},
                            onCreateIssue = { _, _, _, _ -> createIssueClicked = true },
                            onCreatePullRequest = { _, _, _, _, _, _ -> }
                        )
                    }
                    item {
                        InteractiveZoomableKnowledgeGraphCard(
                            state = sampleState,
                            onNavigateToScreen = {},
                            autoLinkState = KnowledgeGraphAutoLinkState(),
                            onRunAiAutoLink = { autoLinkClicked = true }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("console_pending_doc_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("console_clear_doc_button").performClick()
        assertTrue(clearedDoc)

        composeRule.onNodeWithTag("wave14_test_lazy_col")
            .performScrollToNode(hasTestTag("wave14_ai_image_studio_card"))
        composeRule.onNodeWithTag("ai_image_generate_button").performClick()
        assertTrue(generatedClicked)
        composeRule.onNodeWithTag("ai_image_edit_photo_button").assertIsDisplayed()

        composeRule.onNodeWithTag("wave14_test_lazy_col")
            .performScrollToNode(hasTestTag("wave14_github_write_ops_section"))
        composeRule.onNodeWithTag("github_submit_issue_button").performClick()
        assertTrue(createIssueClicked)
        composeRule.onNodeWithTag("github_created_artifact_card_42").assertExists()

        composeRule.onNodeWithTag("wave14_test_lazy_col")
            .performScrollToNode(hasTestTag("graph_ai_autolink_button"))
        composeRule.onNodeWithTag("graph_ai_autolink_button").performClick()
        assertTrue(autoLinkClicked)
    }
}
