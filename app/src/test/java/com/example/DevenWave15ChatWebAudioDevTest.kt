package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.cloud.ConsoleChatStreamEvent
import com.example.cloud.GEMINI_4_PRIMARY_MODEL
import com.example.cloud.GeminiAudioAnalysisGateway
import com.example.cloud.GeminiPrDiffReviewerGateway
import com.example.cloud.GeminiTextExecutionResult
import com.example.cloud.GeminiTextToSkillGateway
import com.example.models.AudioMeetingAnalysisResult
import com.example.models.GitHubInboxState
import com.example.models.GitHubLiveInboxItem
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.PendingConsoleAudio
import com.example.models.ProjectTask
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.TextToSkillBuilderState
import com.example.models.WebCitationSource
import com.example.network.GitHubLiveCreatedItem
import com.example.network.GitHubLiveRepoSnapshot
import com.example.network.GitHubRepoInspectorClient
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillCategory
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
import com.example.ui.components.ConsoleExtractedTasksBanner
import com.example.ui.components.ConsoleWebCitationsStrip
import com.example.ui.components.DevenMarkdownParser
import com.example.ui.components.DevenRichMarkdownText
import com.example.ui.components.MarkdownBlock
import com.example.ui.components.ProjectKanbanBoardView
import com.example.ui.components.Wave15GitHubPrAndIssueInboxSection
import com.example.ui.components.Wave15TextToSkillAiBuilderCard
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave15ChatWebAudioDevTest {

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

    private fun settleViewModelInit() {
        Thread.sleep(80L)
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun markdownParser_handlesHeadingsCodeFencesListsBlockquotesAndTables() {
        val sample = """
            # معماری DEVEN
            > این یک نقل‌قول مهم است

            - گام اول با **متن پررنگ**
            - گام دوم با `inlineCode()`

            1. اجرای تست
            2. انتشار نسخه

            | ستون | وضعیت |
            | --- | --- |
            | Markdown | آماده |
            | Web | زنده |

            ```kotlin
            fun greet(name: String): String {
                // Comment line
                return "Hello " + name
            }
            ```
        """.trimIndent()

        val blocks = DevenMarkdownParser.parse(sample)
        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 1 && it.text.contains("DEVEN") })
        assertTrue(blocks.any { it is MarkdownBlock.Blockquote })
        assertTrue(blocks.any { it is MarkdownBlock.BulletList && it.items.size == 2 })
        assertTrue(blocks.any { it is MarkdownBlock.NumberedList && it.items.size == 2 })
        assertTrue(blocks.any { it is MarkdownBlock.MarkdownTable && it.headers == listOf("ستون", "وضعیت") && it.rows.size == 2 })
        val codeBlock = blocks.filterIsInstance<MarkdownBlock.CodeFence>().firstOrNull()
        assertNotNull(codeBlock)
        assertEquals("kotlin", codeBlock!!.language)
        assertTrue(codeBlock.code.contains("fun greet"))
    }

    @Test
    fun consoleWebSearch_slashWebAndToggleAttachLiveCitationsAndQueries() {
        val vm = MainViewModel()
        settleViewModelInit()

        var capturedQuery = ""
        vm.setWave15WebGroundedStreamerForTest { query, _, _, _ ->
            capturedQuery = query
            flow {
                emit(ConsoleChatStreamEvent.Chunk("در حال جمع‌بندی منابع..."))
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = "## آخرین نسخه Jetpack Compose\nنسخه جدید پایدار منتشر شد.",
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        latencyMs = 142L,
                        usedFallback = false,
                        webCitations = listOf(
                            WebCitationSource(
                                title = "Android Developers — Compose Releases",
                                uri = "https://developer.android.com/jetpack/androidx/releases/compose",
                                domain = "developer.android.com"
                            )
                        ),
                        webSearchQueries = listOf("latest jetpack compose release")
                    )
                )
            }
        }

        vm.sendConsoleDirective("/web آخرین نسخه Jetpack Compose")

        awaitCondition {
            val latest = vm.uiState.value.consoleMessages.lastOrNull { !it.isUser }
            latest != null && !latest.isStreaming && latest.webCitations.isNotEmpty()
        }

        val reply = vm.uiState.value.consoleMessages.last { !it.isUser }
        assertEquals("آخرین نسخه Jetpack Compose", capturedQuery)
        assertEquals("GEMINI 4 WEB", reply.actionBadge)
        assertEquals(1, reply.webCitations.size)
        assertEquals("developer.android.com", reply.webCitations.first().domain)
        assertEquals(listOf("latest jetpack compose release"), reply.webSearchQueries)
    }

    @Test
    fun consoleAudioMeetingAnalysis_extractsTasksAndImportsAllToActiveProject() {
        val vm = MainViewModel()
        settleViewModelInit()

        vm.setWave15AudioAnalyzerForTest(object : GeminiAudioAnalysisGateway {
            override suspend fun analyzeAudioMeeting(
                audio: PendingConsoleAudio,
                userPrompt: String,
                projectContext: String,
                isPersian: Boolean
            ): Result<AudioMeetingAnalysisResult> = Result.success(
                AudioMeetingAnalysisResult(
                    summaryMarkdown = "## خلاصه جلسه اسپرینت\nتیم روی نهایی‌سازی برد کانبان به توافق رسید.",
                    keyDecisions = listOf("استفاده از Gemini 4 برای نقد PR"),
                    actionItems = listOf(
                        "افزودن دکمه کپی جداگانه برای بلوک کد",
                        "تست اتصال API گیت‌هاب با توکن موقت"
                    ),
                    modelUsed = GEMINI_4_PRIMARY_MODEL,
                    latencyMs = 210L
                )
            )
        })

        val fakeAudio = PendingConsoleAudio(
            displayName = "sprint_sync.m4a",
            mimeType = "audio/mp4",
            sizeBytes = 4096L,
            durationSec = 18,
            audioBytes = byteArrayOf(1, 2, 3, 4, 5)
        )
        vm.attachConsoleAudioDirect(fakeAudio)
        assertNotNull(vm.pendingConsoleAudio.value)

        vm.sendConsoleDirective("")

        awaitCondition {
            val latest = vm.uiState.value.consoleMessages.lastOrNull { !it.isUser }
            latest != null && !latest.isStreaming && latest.extractedActionItems.size == 2
        }

        val reply = vm.uiState.value.consoleMessages.last { !it.isUser }
        assertEquals("GEMINI 4 AUDIO", reply.actionBadge)
        assertTrue(reply.content.contains("خلاصه جلسه اسپرینت"))

        val beforeTaskCount = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }.tasks.size
        val imported = vm.addExtractedActionItemsToActiveProject(reply.extractedActionItems)
        assertEquals(2, imported)

        val afterTasks = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }.tasks
        assertEquals(beforeTaskCount + 2, afterTasks.size)
        assertTrue(afterTasks.any { it.title == "افزودن دکمه کپی جداگانه برای بلوک کد" })
    }

    @Test
    fun projectKanbanStageTransitions_syncWithCompletionState() {
        val vm = MainViewModel()
        settleViewModelInit()

        vm.addTaskToActiveProject("طراحی نمای کانبان سه‌ستونه", TaskPriority.HIGH)
        val task = vm.uiState.value.projects
            .first { it.id == vm.uiState.value.activeProjectId }
            .tasks
            .first { it.title == "طراحی نمای کانبان سه‌ستونه" }

        assertEquals(TaskKanbanStage.TODO, task.kanbanStage)
        assertFalse(task.isCompleted)

        vm.moveTaskToKanbanStage(task.id, TaskKanbanStage.IN_PROGRESS)
        val inProg = vm.uiState.value.projects
            .first { it.id == vm.uiState.value.activeProjectId }
            .tasks
            .first { it.id == task.id }
        assertEquals(TaskKanbanStage.IN_PROGRESS, inProg.kanbanStage)
        assertFalse(inProg.isCompleted)

        vm.moveTaskToKanbanStage(task.id, TaskKanbanStage.DONE)
        val done = vm.uiState.value.projects
            .first { it.id == vm.uiState.value.activeProjectId }
            .tasks
            .first { it.id == task.id }
        assertEquals(TaskKanbanStage.DONE, done.kanbanStage)
        assertTrue(done.isCompleted)
    }

    @Test
    fun githubLiveInbox_loadsPrDiffRunsGeminiReviewAndPostsAuthenticatedComment() {
        val vm = MainViewModel()
        settleViewModelInit()

        var postedCommentPat: String? = null
        var postedCommentBody = ""

        vm.setWave12DependenciesForTest(githubClient = object : GitHubRepoInspectorClient {
            override suspend fun inspectRepository(repoSlug: String, branch: String, isPersian: Boolean) =
                Result.failure<GitHubLiveRepoSnapshot>(UnsupportedOperationException())

            override suspend fun listOpenPullRequestsAndIssues(
                repoSlug: String,
                sessionPat: String?,
                isPersian: Boolean
            ): Result<List<GitHubLiveInboxItem>> = Result.success(
                listOf(
                    GitHubLiveInboxItem(
                        number = 42,
                        title = "Add Wave 15 Markdown Renderer",
                        body = "Implements native Compose Markdown blocks.",
                        authorLogin = "deven-dev",
                        isPullRequest = true,
                        state = "open",
                        htmlUrl = "https://github.com/acme/deven/pull/42",
                        commentsCount = 3,
                        updatedAt = "2026-12-06 14:20"
                    )
                )
            )

            override suspend fun fetchPullRequestDiffFiles(
                repoSlug: String,
                prNumber: Int,
                sessionPat: String?,
                isPersian: Boolean
            ): Result<List<GitHubPullRequestDiffFile>> = Result.success(
                listOf(
                    GitHubPullRequestDiffFile(
                        filename = "DevenRichMarkdownRenderer.kt",
                        status = "added",
                        additions = 180,
                        deletions = 0,
                        patch = "@@ -0,0 +1,4 @@\n+fun parse(raw: String) = emptyList<Unit>()"
                    )
                )
            )

            override suspend fun postIssueOrPrComment(
                repoSlug: String,
                issueNumber: Int,
                body: String,
                sessionPat: String?,
                isPersian: Boolean
            ): Result<GitHubLiveCreatedItem> {
                postedCommentPat = sessionPat
                postedCommentBody = body
                if (sessionPat.isNullOrBlank()) {
                    return Result.failure(IllegalStateException("PAT required"))
                }
                return Result.success(
                    GitHubLiveCreatedItem(
                        kind = "COMMENT",
                        number = issueNumber,
                        title = "#$issueNumber Comment",
                        htmlUrl = "https://github.com/$repoSlug/pull/$issueNumber#issuecomment-999",
                        stateLabel = "posted",
                        repoSlug = repoSlug,
                        latencyMs = 85L
                    )
                )
            }
        })

        vm.setWave15PrDiffReviewerForTest(object : GeminiPrDiffReviewerGateway {
            override suspend fun reviewPullRequestDiff(
                repoSlug: String,
                item: GitHubLiveInboxItem,
                diffFiles: List<GitHubPullRequestDiffFile>,
                isPersian: Boolean
            ): Result<GeminiTextExecutionResult> = Result.success(
                GeminiTextExecutionResult(
                    text = "### نقد کد PR #42\n- ساختار تمیز و بدون وابستگی خارجی است.\n- پیشنهاد: تست برای جدول‌های بدون خط پایانی اضافه شود.",
                    modelUsed = GEMINI_4_PRIMARY_MODEL,
                    usedFallback = false,
                    latencyMs = 195L
                )
            )
        })

        vm.loadGitHubOpenInbox("acme/deven")
        awaitCondition { vm.githubInboxState.value.items.size == 1 }

        val pr = vm.githubInboxState.value.items.first()
        vm.selectGitHubInboxItem(pr)
        awaitCondition { vm.githubInboxState.value.diffFiles.size == 1 }

        vm.reviewSelectedGitHubItemWithGemini()
        awaitCondition { vm.githubInboxState.value.aiReviewMarkdown.contains("نقد کد PR #42") }

        vm.applyAiReviewAsGitHubCommentDraft()
        assertTrue(vm.githubInboxState.value.commentDraft.contains("نقد کد PR #42"))

        // Without PAT -> fails cleanly
        vm.postLiveGitHubComment()
        awaitCondition { !vm.githubInboxState.value.commentError.isNullOrBlank() }

        // With RAM-only session PAT -> posts successfully
        vm.setGitHubSessionPat("ghp_wave15_test_token_123456")
        vm.postLiveGitHubComment()
        awaitCondition { vm.githubInboxState.value.lastPostedCommentUrl.contains("issuecomment-999") }
        assertEquals("ghp_wave15_test_token_123456", postedCommentPat)
        assertTrue(postedCommentBody.contains("نقد کد PR #42"))
    }

    @Test
    fun persianTextToSkillBuilder_compilesAndSavesExecutableSkillToLibrary() {
        val vm = MainViewModel()
        settleViewModelInit()

        vm.setWave15TextToSkillForTest(object : GeminiTextToSkillGateway {
            override suspend fun generateSkillFromDescription(
                description: String,
                activeProjectName: String,
                isPersian: Boolean
            ): Result<Pair<RecordedSkill, GeminiTextExecutionResult>> {
                val skill = SkillRecorderEngine.withCompiledMarkdown(
                    RecordedSkill(
                        id = "skill_w15_persian_1",
                        slug = "daily-standup-summarizer",
                        titleFa = "خلاصه‌ساز جلسه روزانه",
                        titleEn = "Daily Standup Summarizer",
                        descriptionFa = "خلاصه گزارش روزانه و ذخیره در خزانه Obsidian",
                        descriptionEn = "Summarizes daily updates and saves to Obsidian Vault",
                        category = SkillCategory.AI_WORKFLOW,
                        voiceTriggerPhrase = "خلاصه روزانه",
                        sourceOrigin = "GEMINI_AI",
                        parameters = listOf(
                            SkillParameterSpec("topic", "موضوع جلسه", "Meeting Topic", "اسپرینت", true)
                        ),
                        steps = listOf(
                            RecordedSkillStep(
                                id = "s1",
                                orderIndex = 1,
                                actionType = SkillStepActionType.GEMINI_AI_REASON,
                                titleFa = "خلاصه‌سازی با Gemini 4",
                                titleEn = "Summarize with Gemini 4",
                                targetAppOrControl = "GEMINI_4",
                                payloadTemplate = "خلاصه {{topic}}"
                            ),
                            RecordedSkillStep(
                                id = "s2",
                                orderIndex = 2,
                                actionType = SkillStepActionType.OBSIDIAN_SAVE_NOTE,
                                titleFa = "ثبت در خزانه Obsidian",
                                titleEn = "Save to Obsidian",
                                targetAppOrControl = "OBSIDIAN",
                                payloadTemplate = "گزارش {{topic}}"
                            )
                        ),
                        compiledSkillMarkdown = ""
                    )
                )
                return Result.success(
                    skill to GeminiTextExecutionResult(
                        text = "{}",
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        usedFallback = false,
                        latencyMs = 175L
                    )
                )
            }
        })

        vm.updateTextToSkillPrompt("هر روز جلسه استندآپ را خلاصه کن و در خزانه ذخیره کن")
        vm.generateSkillFromNaturalLanguage()

        awaitCondition { vm.textToSkillState.value.generatedSkill != null }
        assertEquals("خلاصه‌ساز جلسه روزانه", vm.textToSkillState.value.generatedSkill!!.titleFa)

        val saved = vm.saveGeneratedAiSkillToLibrary(runImmediately = false)
        assertTrue(saved)
        assertTrue(vm.recordedSkills.value.any { it.id == "skill_w15_persian_1" })
    }

    @Test
    fun wave15UiComponents_renderAndRespondToInteractions() {
        var copiedCode = ""
        var addedTasks = false
        var movedStage: TaskKanbanStage? = null
        var reviewClicked = false
        var generateSkillClicked = false

        val sampleTasks = listOf(
            ProjectTask("t1", "پیاده‌سازی مارک‌داون", "UI", TaskPriority.HIGH, false, kanbanStage = TaskKanbanStage.TODO)
        )
        val sampleInbox = GitHubInboxState(
            repoSlug = "acme/deven",
            items = listOf(
                GitHubLiveInboxItem(7, "Fix Compose Scroll", "", "alice", true, "open", "https://github.com/acme/deven/pull/7")
            ),
            selectedItem = GitHubLiveInboxItem(7, "Fix Compose Scroll", "", "alice", true, "open", "https://github.com/acme/deven/pull/7")
        )

        composeRule.setContent {
            DevoidNexusTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DevenRichMarkdownText(
                        markdown = "## تست\n```kotlin\nval x = 42\n```",
                        isPersian = true,
                        onCodeCopied = { copiedCode = it }
                    )
                    ConsoleWebCitationsStrip(
                        citations = listOf(WebCitationSource("Android Docs", "https://developer.android.com", "developer.android.com")),
                        queries = listOf("compose markdown"),
                        isPersian = true
                    )
                    ConsoleExtractedTasksBanner(
                        actionItems = listOf("تسک اول"),
                        isPersian = true,
                        onAddAllTasksToProject = { addedTasks = true },
                        onSaveSummaryToVault = {}
                    )
                    ProjectKanbanBoardView(
                        tasks = sampleTasks,
                        isPersian = true,
                        onMoveTaskStage = { _, stage -> movedStage = stage },
                        onEditTask = {},
                        onDeleteTask = {}
                    )
                    Wave15GitHubPrAndIssueInboxSection(
                        inboxState = sampleInbox,
                        defaultRepoSlug = "acme/deven",
                        hasSessionPat = true,
                        isPersian = true,
                        onLoadInbox = {},
                        onFilterChange = {},
                        onSelectItem = {},
                        onRunAiDiffReview = { reviewClicked = true },
                        onCommentDraftChange = {},
                        onUseAiReviewAsComment = {},
                        onPostLiveComment = {}
                    )
                    Wave15TextToSkillAiBuilderCard(
                        builderState = TextToSkillBuilderState(promptText = "ساخت مهارت تست فارسی"),
                        isPersian = true,
                        onPromptChange = {},
                        onGenerate = { generateSkillClicked = true },
                        onSaveOnly = {},
                        onSaveAndRun = {},
                        onClearDraft = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("markdown_code_copy_button").performScrollTo().performClick()
        assertTrue(copiedCode.contains("val x = 42"))

        composeRule.onNodeWithTag("console_web_citations_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("audio_add_all_tasks_button").performScrollTo().performClick()
        assertTrue(addedTasks)

        composeRule.onNodeWithTag("project_kanban_board").performScrollTo()
        composeRule.onNodeWithTag("kanban_move_next_t1").performScrollTo().performClick()
        assertEquals(TaskKanbanStage.IN_PROGRESS, movedStage)

        composeRule.onNodeWithTag("github_ai_review_diff_button").performScrollTo().performClick()
        assertTrue(reviewClicked)

        composeRule.onNodeWithTag("text_to_skill_generate_button").performScrollTo().performClick()
        assertTrue(generateSkillClicked)
    }
}
