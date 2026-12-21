package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.DevenJsonSerializationCodec
import com.example.data.DevenPersistenceManager
import com.example.models.ChatThreadFolderHelper
import com.example.models.CombinedReportBuilder
import com.example.models.CombinedReportConfig
import com.example.models.CompletedFocusRecord
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.FocusSessionMode
import com.example.models.FocusSessionState
import com.example.models.FocusTimerCodec
import com.example.models.HistoryArchiveCategory
import com.example.models.HistoryArchiveEntry
import com.example.models.ObsidianVaultNote
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.TextDualDiffEngine
import com.example.models.VaultNoteVersionSnapshot
import com.example.models.VaultVersionCodec
import com.example.models.WorkflowNodeExecutionStatus
import com.example.models.WorkflowRuleAction
import com.example.models.WorkflowRuleTrigger
import com.example.nativeops.DevenDocumentExporter
import com.example.ui.components.Wave20DualDiffDialog
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave20IntelligenceAndFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        DevenPersistenceManager.asyncDebounceEnabled = false
        app.getSharedPreferences("deven_hybrid_vault_prefs", 0).edit().clear().commit()
    }

    private fun pumpMainLooper(ms: Long = 120L) {
        val deadline = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun focusTimer_countdownPauseResumeAndPersistenceRoundTrip() {
        val baseNow = 1_000_000L
        val running = FocusSessionState(
            taskId = "task_42",
            taskTitle = "Ship Wave 20",
            mode = FocusSessionMode.FOCUS,
            durationMinutes = 25,
            isRunning = true,
            isPaused = false,
            targetEndTimeMillis = baseNow + 15 * 60_000L
        )
        assertEquals("15:00", FocusTimerCodec.formatMmSs(running.computeRemainingMillis(baseNow)))
        assertEquals(0.4f, running.progressFraction(baseNow), 0.01f)

        val serialized = FocusTimerCodec.stateToJson(running)
        val restored = FocusTimerCodec.stateFromJson(serialized)
        assertEquals("task_42", restored.taskId)
        assertEquals("Ship Wave 20", restored.taskTitle)
        assertEquals(FocusSessionMode.FOCUS, restored.mode)
        assertEquals(running.targetEndTimeMillis, restored.targetEndTimeMillis)

        val vm = MainViewModel()
        vm.openFocusTimer(null, "task_42", "Ship Wave 20")
        vm.setFocusDuration(15, FocusSessionMode.FOCUS)
        vm.startOrResumeFocus(app)
        assertTrue(vm.focusSession.value.isRunning)
        vm.pauseFocus(app)
        assertTrue(vm.focusSession.value.isPaused)
        assertFalse(vm.focusSession.value.isRunning)

        val logged = vm.completeFocusSessionNow(app)
        assertEquals(15, logged.durationMinutes)
        assertEquals(1, vm.completedFocusHistory.value.size)
        pumpMainLooper()
        assertTrue(vm.historyArchive.value.any { it.modelUsed == "FOCUS_TIMER" })
    }

    @Test
    fun combinedReportBuilder_generatesMarkdownAndWritesRealFile() {
        val vm = MainViewModel()
        val project = vm.uiState.value.projects.first()
        val note = ObsidianVaultNote(
            id = "n_rep",
            title = "Architecture Spec",
            folder = "01-Core",
            tags = listOf("#arch"),
            wikiLinks = listOf("[[DEVEN]]"),
            yamlFrontmatter = "---\n---",
            markdownBody = "Dual diff and rule automation engine details.",
            syncTier = "Local",
            updatedAt = "2026-12-19"
        )
        val hist = HistoryArchiveEntry(
            id = "h_rep",
            category = HistoryArchiveCategory.PR_SECURITY,
            title = "Security Audit",
            summary = "Zero critical findings",
            fullContent = "All checks passed.",
            timestampLabel = "12:00",
            isPinned = true
        )
        val focus = listOf(
            CompletedFocusRecord("f1", "t1", "Audit", 25, FocusSessionMode.FOCUS, "11:30")
        )
        val md = CombinedReportBuilder.buildMarkdown(
            project = project,
            vaultNotes = listOf(note),
            historyEntries = listOf(hist),
            focusRecords = focus,
            config = CombinedReportConfig(selectedNoteIds = setOf("n_rep")),
            isPersian = false
        )
        assertTrue(md.contains(project.name))
        assertTrue(md.contains("25 min"))
        assertTrue(md.contains("Architecture Spec"))
        assertTrue(md.contains("Security Audit"))

        val outFile = File(app.cacheDir, "deven_exports_test/combined_wave20.md")
        val bytes = DevenDocumentExporter.exportMarkdownToFile(outFile, "Wave 20", "Test", md)
        assertTrue(outFile.exists())
        assertTrue(bytes > 0L)
        assertTrue(outFile.readText().contains("Architecture Spec"))
    }

    @Test
    fun textDualDiffEngine_andVaultVersionCodec_roundTrip() {
        val diff = TextDualDiffEngine.compare(
            leftTitle = "v1",
            leftText = "line A\nline B\nline C",
            rightTitle = "v2",
            rightText = "line A\nline B modified\nline C\nline D"
        )
        assertEquals(2, diff.unchangedCount)
        assertEquals(1, diff.removedCount)
        assertEquals(2, diff.addedCount)

        val snap = VaultNoteVersionSnapshot("v1", "note_1", "Spec", "old body", "2026-12-19 10:00")
        val roundTripped = VaultVersionCodec.fromJsonArray(VaultVersionCodec.toJsonArray(listOf(snap)))
        assertEquals(1, roundTripped.size)
        assertEquals("old body", roundTripped.first().markdownBody)

        val vm = MainViewModel()
        val firstNote = vm.uiState.value.obsidianNotes.first()
        val originalBody = firstNote.markdownBody
        vm.updateObsidianNote(firstNote.id, firstNote.title, "Updated Wave 20 body", "#wave20")
        val versions = vm.versionsForNote(firstNote.id)
        assertTrue(versions.isNotEmpty())
        assertEquals(originalBody, versions.first().markdownBody)
    }

    @Test
    fun workflowPriorityRules_fireOnTaskCreationAndStageMove() {
        val vm = MainViewModel()
        val ruleCreate = vm.addWorkflowPriorityRule(
            name = "Gate Critical Tasks",
            trigger = WorkflowRuleTrigger.TASK_CREATED,
            requiredPriority = TaskPriority.HIGH,
            action = WorkflowRuleAction.FLAG_HUMAN_GATE
        )
        vm.addWorkflowPriorityRule(
            name = "Audit In Progress",
            trigger = WorkflowRuleTrigger.TASK_MOVED_TO_IN_PROGRESS,
            requiredPriority = TaskPriority.HIGH,
            action = WorkflowRuleAction.ARCHIVE_AUDIT_LOG
        )

        vm.addTaskToActiveProject("Harden Auth Token", TaskPriority.HIGH)
        pumpMainLooper()

        val firstNode = vm.uiState.value.executableWorkflowNodes.first()
        assertTrue(firstNode.requiresHumanApproval)
        assertEquals(WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL, firstNode.status)
        assertEquals(1, vm.workflowPriorityRules.value.first { it.id == ruleCreate.id }.fireCount)
        assertTrue(vm.historyArchive.value.any { it.modelUsed == "AUTO_RULE" && it.title.contains("Gate Critical Tasks") })

        val createdTask = vm.uiState.value.projects
            .first { it.id == vm.uiState.value.activeProjectId }
            .tasks.first { it.title == "Harden Auth Token" }
        vm.moveTaskToKanbanStage(createdTask.id, TaskKanbanStage.IN_PROGRESS)
        pumpMainLooper()
        assertTrue(vm.historyArchive.value.any { it.title.contains("Audit In Progress") })
    }

    @Test
    fun chatThreadFolders_serializationPinningAndFiltering() {
        val threads = listOf(
            ConsoleChatThread(
                id = "t_eng",
                title = "Compose Refactor",
                messages = listOf(ConsoleMessage(id = "m1", sender = "User", content = "Split screens", isUser = true, timestamp = "10:00")),
                updatedAt = "10:00",
                folder = "Engineering",
                isPinned = false
            ),
            ConsoleChatThread(
                id = "t_plan",
                title = "Q1 Roadmap",
                messages = emptyList(),
                updatedAt = "10:05",
                folder = "Planning",
                isPinned = true
            )
        )
        val json = DevenJsonSerializationCodec.chatThreadsToJsonArray(threads)
        val restored = DevenJsonSerializationCodec.chatThreadsFromJsonArray(json)
        assertEquals("Engineering", restored.first { it.id == "t_eng" }.folder)
        assertTrue(restored.first { it.id == "t_plan" }.isPinned)

        val filtered = ChatThreadFolderHelper.filterThreads(restored, "ALL", "split", pinnedOnly = false)
        assertEquals(listOf("t_eng"), filtered.map { it.id })

        val pinned = ChatThreadFolderHelper.filterThreads(restored, "ALL", "", pinnedOnly = true)
        assertEquals(listOf("t_plan"), pinned.map { it.id })

        val vm = MainViewModel()
        assertTrue(vm.createChatThreadFolder("Security"))
        val activeId = vm.uiState.value.activeChatThreadId
        vm.assignThreadToFolder(activeId, "Security")
        vm.togglePinChatThread(activeId)
        val updated = vm.uiState.value.chatThreads.first { it.id == activeId }
        assertEquals("Security", updated.folder)
        assertTrue(updated.isPinned)
    }

    @Test
    @Config(qualifiers = "w840dp-h1000dp-xhdpi")
    fun wave20DualDiffDialog_rendersSplitPaneOnTablet() {
        val diff = TextDualDiffEngine.compare(
            leftTitle = "Draft A",
            leftText = "alpha\nbeta",
            rightTitle = "Draft B",
            rightText = "alpha\nbeta-2\ngamma"
        )
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Wave20DualDiffDialog(
                    diff = diff,
                    isPersian = false,
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("wave20_dual_diff_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("dual_diff_split_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("dual_diff_added_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("dual_diff_removed_pill").assertIsDisplayed()
    }
}
