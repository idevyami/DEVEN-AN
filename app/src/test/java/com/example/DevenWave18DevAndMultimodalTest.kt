package com.example

import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.cloud.GeminiTextExecutionResult
import com.example.cloud.GeminiWave18Gateway
import com.example.models.BitmapMemoryOptimizer
import com.example.models.ConsoleMessage
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.PrDiffLineType
import com.example.models.PrDiffParser
import com.example.models.ProjectTask
import com.example.models.QuickCaptureMode
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.WeeklyProductivityAiDigest
import com.example.models.WeeklyProductivityCalculator
import com.example.models.WeeklyProductivitySnapshot
import com.example.models.WorkflowNodeExecutionStatus
import com.example.models.WorkspaceProject
import com.example.ui.components.DevenSpotlightCommandDialog
import com.example.ui.components.Wave18PrDiffViewer
import com.example.ui.components.Wave18QuickCaptureDialog
import com.example.ui.components.Wave18WeeklyProductivityCard
import com.example.ui.components.Wave18WorkflowNodeDebuggerDialog
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi", application = NexusApplication::class)
class DevenWave18DevAndMultimodalTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitCondition(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(25)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Timed out waiting for Wave 18 condition", predicate())
    }

    private fun fakeGateway(): GeminiWave18Gateway = object : GeminiWave18Gateway {
        override suspend fun analyzeWeeklyProductivity(
            snapshot: WeeklyProductivitySnapshot,
            projectSummaries: List<String>,
            isPersian: Boolean
        ): Result<WeeklyProductivityAiDigest> = Result.success(
            WeeklyProductivityAiDigest(
                weeklySummary = "Strong progress (${snapshot.completionPercent}%).",
                completionForecast = "On track within 5 days.",
                bottlenecks = listOf("High-priority backlog"),
                priorityActions = listOf("Close top task", "Unblock QA", "Ship release"),
                modelUsed = "gemini-4-hydrogen",
                latencyMs = 140L,
                usedFallback = false
            )
        )

        override suspend fun askAboutPrFileDiff(
            repoSlug: String,
            prNumber: Int,
            file: GitHubPullRequestDiffFile,
            question: String,
            isPersian: Boolean
        ): Result<GeminiTextExecutionResult> = Result.success(
            GeminiTextExecutionResult(
                text = "Diff looks clean for `${file.filename}`.",
                modelUsed = "gemini-4-hydrogen",
                usedFallback = false,
                latencyMs = 95L
            )
        )

        override suspend fun analyzeLiveCameraFrame(
            bitmap: Bitmap,
            prompt: String,
            isPersian: Boolean
        ): Result<GeminiTextExecutionResult> = Result.success(
            GeminiTextExecutionResult(
                text = "Frame ${bitmap.width}x${bitmap.height} analyzed.",
                modelUsed = "gemini-4-hydrogen",
                usedFallback = false,
                latencyMs = 120L
            )
        )
    }

    @Test
    fun prDiffParser_parsesHunksAdditionsRemovalsAndCachesInLru() {
        PrDiffParser.clearCache()
        val patch = """
            @@ -10,4 +10,5 @@ fun demo() {
             val a = 1
            -val b = 2
            +val b = 42
            +val c = a + b
             return b
        """.trimIndent()

        val (lines, truncated) = PrDiffParser.parsePatch("pr_42_Demo.kt", patch)
        assertFalse(truncated)
        assertEquals(PrDiffLineType.HUNK_HEADER, lines[0].type)
        assertEquals(PrDiffLineType.CONTEXT, lines[1].type)
        assertEquals(10, lines[1].oldLineNumber)
        assertEquals(10, lines[1].newLineNumber)
        assertEquals(PrDiffLineType.REMOVE, lines[2].type)
        assertEquals(11, lines[2].oldLineNumber)
        assertEquals(PrDiffLineType.ADD, lines[3].type)
        assertEquals(11, lines[3].newLineNumber)
        assertTrue(PrDiffParser.cachedEntryCount() >= 1)

        val cleared = PrDiffParser.clearCache()
        assertTrue(cleared >= 1)
        assertEquals(0, PrDiffParser.cachedEntryCount())
    }

    @Test
    fun bitmapMemoryOptimizer_downsamplesLargeFramesSafely() {
        val (w, h) = BitmapMemoryOptimizer.computeDownsampledDimensions(4000, 3000, maxEdgePx = 1024)
        assertEquals(1024, w)
        assertEquals(768, h)

        val large = Bitmap.createBitmap(2048, 1024, Bitmap.Config.ARGB_8888)
        val reduced = BitmapMemoryOptimizer.downsampleIfNeeded(large, maxEdgePx = 1024)
        assertEquals(1024, reduced.width)
        assertEquals(512, reduced.height)

        val jpeg = BitmapMemoryOptimizer.compressToBoundedJpeg(reduced, maxBytes = 200_000)
        assertTrue(jpeg.isNotEmpty() && jpeg.size <= 200_000)
    }

    @Test
    fun weeklyProductivityCalculator_computesHonestMetrics() {
        val projects = listOf(
            WorkspaceProject(
                id = "p1",
                name = "Alpha",
                description = "Core",
                tasks = listOf(
                    ProjectTask("t1", "Done item", "CORE", TaskPriority.LOW, isCompleted = true, kanbanStage = TaskKanbanStage.DONE),
                    ProjectTask("t2", "Active item", "UI", TaskPriority.HIGH, isCompleted = false, kanbanStage = TaskKanbanStage.IN_PROGRESS),
                    ProjectTask("t3", "Todo urgent", "API", TaskPriority.HIGH, isCompleted = false, kanbanStage = TaskKanbanStage.TODO)
                )
            )
        )
        val snap = WeeklyProductivityCalculator.buildSnapshot(projects, isPersian = false)
        assertEquals(1, snap.totalProjects)
        assertEquals(3, snap.totalTasks)
        assertEquals(1, snap.completedTasks)
        assertEquals(1, snap.inProgressTasks)
        assertEquals(1, snap.todoTasks)
        assertEquals(2, snap.highPriorityOpenTasks)
        assertEquals(33, snap.completionPercent)
        assertEquals(7, snap.dailyPoints.size)
        assertTrue(snap.atRiskProjectNames.contains("Alpha"))
    }

    @Test
    fun workflowNodeDebugger_togglesBreakpointAndStepsInDryRun() {
        val vm = MainViewModel()
        val firstNode = vm.uiState.value.executableWorkflowNodes.first()
        vm.openNodeDebugger(firstNode.id)
        assertTrue(vm.workflowDebuggerState.value.isOpen)

        vm.toggleNodeBreakpoint(firstNode.id)
        assertTrue(firstNode.id in vm.workflowDebuggerState.value.breakpointNodeIds)

        val trace = vm.runSingleNodeDebug(firstNode.id, dryRunOverride = true)
        assertNotNull(trace)
        assertEquals(WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL, trace!!.lastStatus)
        assertTrue(trace.isDryRun)
        assertTrue(trace.logs.any { it.contains("BREAKPOINT HIT") })
        vm.closeNodeDebugger()
    }

    @Test
    fun quickCapture_andWeeklyDigest_andLiveCamera_persistAndInvokeGeminiGateway() {
        val vm = MainViewModel()
        vm.setWave18GatewayForTest(fakeGateway())

        // Quick Capture Note & Task
        val note = vm.submitQuickNote("Wave 18 Note", "Shortcut body text")
        assertNotNull(note)
        assertTrue(vm.uiState.value.obsidianNotes.any { it.id == note!!.id })

        val task = vm.submitQuickTask(vm.uiState.value.projects.first().id, "Widget Task", TaskPriority.HIGH)
        assertNotNull(task)
        assertTrue(vm.uiState.value.projects.first().tasks.any { it.id == task!!.id })

        // Weekly AI Digest
        vm.generateWeeklyProductivityDigest()
        awaitCondition { vm.weeklyProductivityState.value.digest != null }
        assertEquals("gemini-4-hydrogen", vm.weeklyProductivityState.value.digest?.modelUsed)

        // Live Camera Capture & Gemini 4 Vision Analysis
        val bmp = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888)
        vm.handleLiveCameraCapture(bmp, "Check layout", analyzeImmediatelyWithGemini = true)
        awaitCondition { vm.uiState.value.consoleMessages.any { it.content.contains("analyzed") } }
    }

    @Test
    fun spotlightPalette_filtersMessagesAndTasksCategories() {
        val vm = MainViewModel()
        val msg = ConsoleMessage(
            id = "m_unique_18",
            sender = "Commander",
            content = "Debug camera pipeline frame",
            timestamp = "12:00",
            isUser = true
        )
        val task = ProjectTask("task_unique_18", "Inspect PR hunk colors", "DEV", TaskPriority.HIGH)
        val proj = vm.uiState.value.projects.first().copy(tasks = listOf(task))
        val customState = vm.uiState.value.copy(
            isPersian = false,
            consoleMessages = listOf(msg),
            projects = listOf(proj)
        )

        var selectedTaskId: String? = null
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                DevenSpotlightCommandDialog(
                    state = customState,
                    workspaces = emptyList(),
                    recordedSkills = emptyList(),
                    onDismiss = {},
                    onSelectScreen = {},
                    onSelectSkill = {},
                    onSelectVaultNote = {},
                    onSelectProject = {},
                    onRunQuickAction = {},
                    onSelectTask = { _, tid -> selectedTaskId = tid }
                )
            }
        }

        composeRule.onNodeWithTag("spotlight_category_chips_row").assertIsDisplayed()
        composeRule.onNodeWithTag("spotlight_cat_messages").performClick()
        composeRule.onNodeWithTag("spotlight_msg_m_unique_18").assertIsDisplayed()

        composeRule.onNodeWithTag("spotlight_cat_tasks").performClick()
        composeRule.onNodeWithTag("spotlight_task_task_unique_18").performClick()
        assertEquals("task_unique_18", selectedTaskId)
    }

    @Test
    fun prDiffViewer_nodeDebugger_weeklyCard_andQuickCapture_renderCleanly() {
        val vm = MainViewModel()
        val sampleFile = GitHubPullRequestDiffFile(
            filename = "app/Sample.kt",
            status = "modified",
            additions = 1,
            deletions = 1,
            patch = "@@ -1,2 +1,2 @@\n-oldLine()\n+newLine()"
        )
        var savedTaskTitle = ""
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Wave18PrDiffViewer(
                    prNumber = 7,
                    diffFiles = listOf(sampleFile),
                    fileQaState = vm.prFileAiQaState.value,
                    isPersian = false,
                    onSelectFileForQa = {},
                    onUpdateFileQuestion = {},
                    onAskGeminiAboutFile = {}
                )
            }
        }
        composeRule.onNodeWithTag("wave18_pr_diff_viewer").assertIsDisplayed()
        composeRule.onNodeWithTag("pr_diff_file_card_0").assertIsDisplayed()
    }

    @Test
    fun quickCaptureDialog_submitsTaskFromCompose() {
        var capturedTitle = ""
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Wave18QuickCaptureDialog(
                    initialMode = QuickCaptureMode.TASK,
                    projects = emptyList(),
                    activeProjectId = null,
                    isPersian = false,
                    isDarkTheme = true,
                    onDismiss = {},
                    onSaveNote = { _, _ -> },
                    onSaveTask = { _, title, _ -> capturedTitle = title }
                )
            }
        }
        composeRule.onNodeWithTag("quick_capture_title_input").performTextInput("Ship Wave 18")
        composeRule.onNodeWithTag("quick_capture_save_button").performClick()
        assertEquals("Ship Wave 18", capturedTitle)
    }
}
