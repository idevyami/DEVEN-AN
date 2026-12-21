package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.GeminiWave21BriefingGateway
import com.example.cloud.GeminiWave21DailyBriefingService
import com.example.data.DevenJsonSerializationCodec
import com.example.data.DevenPersistenceManager
import com.example.models.ChatThreadFolderHelper
import com.example.models.CompletedFocusRecord
import com.example.models.ConsoleChatThread
import com.example.models.DailyBriefingCodec
import com.example.models.DailyBriefingResult
import com.example.models.DailyBriefingUiState
import com.example.models.FocusSessionMode
import com.example.models.FocusSessionState
import com.example.models.FocusTelemetryCalculator
import com.example.models.ObsidianVaultNote
import com.example.models.TaskPriority
import com.example.models.ThreadColorTag
import com.example.models.VaultNoteVersionSnapshot
import com.example.models.WorkflowRuleAction
import com.example.models.WorkflowRuleTrigger
import com.example.models.WorkspaceProject
import com.example.ui.components.Wave20FocusTimerDialog
import com.example.ui.components.Wave21DailyBriefingCard
import com.example.ui.components.Wave21VaultVersionStrip
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave21PolishAndBriefingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        DevenPersistenceManager.asyncDebounceEnabled = false
        app.getSharedPreferences("deven_hybrid_vault_prefs", 0).edit().clear().commit()
    }

    private fun pumpMainLooper(ms: Long = 160L) {
        val deadline = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun restoreVaultNoteFromSnapshot_restoresOldBodyAndSnapshotsCurrentForUndo() {
        val vm = MainViewModel()
        val note = vm.uiState.value.obsidianNotes.first()
        val originalBody = note.markdownBody

        vm.updateObsidianNote(note.id, note.title, "Second revision body", "#v2")
        val afterEdit = vm.uiState.value.obsidianNotes.first { it.id == note.id }
        assertEquals("Second revision body", afterEdit.markdownBody)

        val snapOriginal = vm.versionsForNote(note.id).first { it.markdownBody == originalBody }
        assertTrue(vm.restoreVaultNoteFromSnapshot(snapOriginal))

        val afterRestore = vm.uiState.value.obsidianNotes.first { it.id == note.id }
        assertEquals(originalBody, afterRestore.markdownBody)
        assertTrue(
            "Current body before restore should be saved so restore is reversible",
            vm.versionsForNote(note.id).any { it.markdownBody == "Second revision body" }
        )
    }

    @Test
    fun focusTelemetryAndAutoCycle_computesGoalAndQueuesPendingBreak() {
        val history = listOf(
            CompletedFocusRecord("f1", "t1", "Spec", 25, FocusSessionMode.FOCUS, "09:00"),
            CompletedFocusRecord("f2", "t1", "Spec", 25, FocusSessionMode.FOCUS, "09:40"),
            CompletedFocusRecord("f3", "t2", "Tests", 15, FocusSessionMode.FOCUS, "10:15"),
            CompletedFocusRecord("b1", "t1", "Spec", 5, FocusSessionMode.BREAK, "09:25")
        )
        assertEquals(65, FocusTelemetryCalculator.totalFocusMinutes(history))
        assertEquals(50, FocusTelemetryCalculator.focusMinutesForTask(history, "t1"))
        assertEquals(mapOf("t1" to 50, "t2" to 15), FocusTelemetryCalculator.focusMinutesByTaskMap(history))
        assertEquals(0.65f, FocusTelemetryCalculator.goalProgressFraction(65, 100), 0.001f)

        val vm = MainViewModel()
        vm.setFocusDailyGoal(150)
        vm.setFocusAutoCycleEnabled(true)
        vm.openFocusTimer(null, "t1", "Spec")
        vm.setFocusDuration(25, FocusSessionMode.FOCUS)
        vm.completeFocusSessionNow(app)

        assertEquals(150, vm.focusSession.value.dailyGoalMinutes)
        assertEquals(FocusSessionMode.BREAK, vm.focusSession.value.pendingNextMode)
        assertEquals(5, vm.focusSession.value.pendingNextDurationMinutes)

        vm.confirmPendingFocusCycle(app)
        assertNull(vm.focusSession.value.pendingNextMode)
        assertEquals(FocusSessionMode.BREAK, vm.focusSession.value.mode)
        assertEquals(5, vm.focusSession.value.durationMinutes)
        assertTrue(vm.focusSession.value.isRunning)
    }

    @Test
    fun updateWorkflowPriorityRule_updatesFieldsAndTargetNodeId() {
        val vm = MainViewModel()
        val nodes = vm.uiState.value.executableWorkflowNodes
        val targetNode = nodes.last()

        val created = vm.addWorkflowPriorityRule(
            name = "Initial Rule",
            trigger = WorkflowRuleTrigger.TASK_CREATED,
            requiredPriority = TaskPriority.MEDIUM,
            action = WorkflowRuleAction.ARCHIVE_AUDIT_LOG,
            targetNodeId = nodes.first().id
        )

        val updated = vm.updateWorkflowPriorityRule(
            ruleId = created.id,
            name = "Critical Release Gate",
            trigger = WorkflowRuleTrigger.TASK_MOVED_TO_IN_PROGRESS,
            requiredPriority = TaskPriority.HIGH,
            action = WorkflowRuleAction.FLAG_HUMAN_GATE,
            targetNodeId = targetNode.id
        )
        assertTrue(updated)

        val saved = vm.workflowPriorityRules.value.first { it.id == created.id }
        assertEquals("Critical Release Gate", saved.name)
        assertEquals(WorkflowRuleTrigger.TASK_MOVED_TO_IN_PROGRESS, saved.trigger)
        assertEquals(TaskPriority.HIGH, saved.requiredPriority)
        assertEquals(WorkflowRuleAction.FLAG_HUMAN_GATE, saved.action)
        assertEquals(targetNode.id, saved.targetNodeId)
    }

    @Test
    fun consoleThreadColorLabelsAndBulkArchive_preserveAtLeastOneActiveThread() {
        val raw = listOf(
            ConsoleChatThread(
                id = "t1",
                title = "Core",
                messages = emptyList(),
                updatedAt = "10:00",
                colorTag = ThreadColorTag.PRIMARY.name,
                isArchived = false
            ),
            ConsoleChatThread(
                id = "t2",
                title = "Old Sprint",
                messages = emptyList(),
                updatedAt = "10:05",
                colorTag = ThreadColorTag.ERROR.name,
                isArchived = true
            )
        )
        val restored = DevenJsonSerializationCodec.chatThreadsFromJsonArray(
            DevenJsonSerializationCodec.chatThreadsToJsonArray(raw)
        )
        assertEquals("PRIMARY", restored.first { it.id == "t1" }.colorTag)
        assertFalse(restored.first { it.id == "t1" }.isArchived)
        assertEquals("ERROR", restored.first { it.id == "t2" }.colorTag)
        assertTrue(restored.first { it.id == "t2" }.isArchived)

        assertEquals(
            listOf("t1"),
            ChatThreadFolderHelper.filterThreads(restored, "ALL", "", false, includeArchived = false).map { it.id }
        )
        assertEquals(
            listOf("t2"),
            ChatThreadFolderHelper.filterThreads(restored, "ALL", "", false, includeArchived = true).map { it.id }
        )

        val vm = MainViewModel()
        val firstId = vm.uiState.value.chatThreads.first().id
        val secondThread = vm.createChatThread("Release Thread")
        vm.setThreadColorTag(secondThread.id, ThreadColorTag.TERTIARY)
        assertEquals("TERTIARY", vm.uiState.value.chatThreads.first { it.id == secondThread.id }.colorTag)

        // Attempting to archive all threads must keep at least 1 active thread.
        val archivedCount = vm.archiveThreads(setOf(firstId, secondThread.id))
        assertTrue(archivedCount >= 1)
        assertTrue(vm.uiState.value.chatThreads.any { !it.isArchived })

        val archivedThread = vm.uiState.value.chatThreads.first { it.isArchived }
        vm.restoreArchivedThread(archivedThread.id)
        assertFalse(vm.uiState.value.chatThreads.first { it.id == archivedThread.id }.isArchived)
    }

    @Test
    fun dailyBriefing_parseGenerateSaveToVaultAndPersistRoundTrip() {
        val rawJson = """
            {
              "headline": "Ship Wave 21 Polish Today",
              "topPriorities": ["Verify Vault restore", "Track focus goal ring"],
              "riskWatch": "Two screens remain large.",
              "suggestedFirstStep": "Run a 25-minute focus block on tests.",
              "noteConnections": ["DEVEN Core Spec"]
            }
        """.trimIndent()
        val parsed = GeminiWave21DailyBriefingService.parseBriefingJson(
            rawJson = rawJson,
            modelUsed = "gemini-4-hydrogen",
            latencyMs = 142L,
            isPersian = false
        )
        assertEquals("Ship Wave 21 Polish Today", parsed.headline)
        assertEquals(2, parsed.topPriorities.size)
        assertEquals("gemini-4-hydrogen", parsed.modelUsed)

        val jsonRoundTrip = DailyBriefingCodec.fromJson(DailyBriefingCodec.toJson(parsed))
        assertNotNull(jsonRoundTrip)
        assertEquals(parsed.headline, jsonRoundTrip!!.headline)

        val vm = MainViewModel()
        vm.setWave21BriefingGatewayForTest(object : GeminiWave21BriefingGateway {
            override suspend fun generateDailyBriefing(
                project: WorkspaceProject?,
                vaultNotes: List<ObsidianVaultNote>,
                totalFocusMinutes: Int,
                dailyGoalMinutes: Int,
                isPersian: Boolean
            ): Result<DailyBriefingResult> = Result.success(parsed)
        })
        vm.generateDailyBriefing()
        pumpMainLooper()

        assertEquals(parsed.headline, vm.dailyBriefingState.value.result?.headline)
        val savedNote = vm.saveDailyBriefingToVault()
        assertNotNull(savedNote)
        assertTrue(savedNote!!.markdownBody.contains("Ship Wave 21 Polish Today"))
    }

    @Test
    fun wave21Components_renderVersionStripBriefingAndFocusPendingBanner() {
        val snapshot = VaultNoteVersionSnapshot(
            id = "s1",
            noteId = "n1",
            title = "Roadmap",
            markdownBody = "Old roadmap draft",
            savedAtLabel = "2026-12-19 09:00"
        )
        var restoredClicked = false
        val briefing = DailyBriefingResult(
            headline = "Focus on Release Quality",
            topPriorities = listOf("Close Wave 21"),
            riskWatch = "None",
            suggestedFirstStep = "Verify unit tests",
            noteConnections = listOf("Roadmap"),
            generatedAtLabel = "09:30",
            modelUsed = "gemini-4-hydrogen"
        )
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Wave21VaultVersionStrip(
                        versions = listOf(snapshot),
                        isPersian = false,
                        onCompareSnapshot = {},
                        onRestoreSnapshot = { restoredClicked = true }
                    )
                    Wave21DailyBriefingCard(
                        briefingState = DailyBriefingUiState(result = briefing),
                        totalFocusMinutes = 50,
                        dailyGoalMinutes = 100,
                        isPersian = false,
                        onGenerate = {},
                        onSaveToVault = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("vault_version_strip_toggle").performClick()
        composeRule.onNodeWithTag("vault_snapshot_restore_s1").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(restoredClicked)

        composeRule.onNodeWithTag("daily_briefing_header_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("daily_briefing_generate_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("daily_briefing_save_vault_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun wave20FocusTimerDialog_displaysGoalRingAndPendingCycleBanner() {
        val session = FocusSessionState(
            isDialogOpen = true,
            taskId = "t1",
            taskTitle = "Polish UX",
            mode = FocusSessionMode.FOCUS,
            durationMinutes = 25,
            dailyGoalMinutes = 100,
            autoCycleEnabled = true,
            pendingNextMode = FocusSessionMode.BREAK,
            pendingNextDurationMinutes = 5
        )
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Wave20FocusTimerDialog(
                    session = session,
                    completedHistory = listOf(
                        CompletedFocusRecord("f1", "t1", "Polish UX", 25, FocusSessionMode.FOCUS, "10:00")
                    ),
                    isPersian = false,
                    onDismiss = {},
                    onSelectPreset = { _, _ -> },
                    onToggleCompletionAlert = {},
                    onStartOrResume = {},
                    onPause = {},
                    onReset = {},
                    onCompleteNow = {}
                )
            }
        }
        composeRule.onNodeWithTag("focus_daily_goal_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("focus_pending_cycle_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("focus_confirm_cycle_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("focus_dismiss_cycle_btn").performScrollTo().assertIsDisplayed()
    }
}
