package com.example

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.DevenPersistenceManager
import com.example.models.CompletedFocusRecord
import com.example.models.FocusAnalyticsCalculator
import com.example.models.FocusSessionMode
import com.example.models.FocusTimerCodec
import com.example.models.HistoryArchiveCategory
import com.example.models.HistoryArchiveEntry
import com.example.models.ProjectTask
import com.example.models.QuickTaskConversionRequest
import com.example.models.QuickTaskConversionSource
import com.example.models.SafetyCheckpointCodec
import com.example.models.SteroidsAppControlScenario
import com.example.models.SteroidsScenarioCodec
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.WorkspaceProject
import com.example.ui.components.DevenSpotlightCommandDialog
import com.example.ui.components.Wave22FocusAnalyticsCard
import com.example.ui.components.Wave22QuickTaskConvertDialog
import com.example.ui.components.Wave22SafetyCheckpointsCard
import com.example.ui.components.Wave22SteroidsScenarioEditorDialog
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave22OrchestrationPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        DevenPersistenceManager.asyncDebounceEnabled = false
        app.getSharedPreferences("deven_hybrid_vault_prefs", 0).edit().clear().commit()
    }

    @Test
    fun focusRecordCodec_roundTripsProjectIdAndDayKeyWithLegacyFallback() {
        val today = FocusAnalyticsCalculator.todayDayKey()
        val modern = CompletedFocusRecord(
            id = "f_modern",
            taskId = "t1",
            taskTitle = "Build analytics chart",
            durationMinutes = 30,
            mode = FocusSessionMode.FOCUS,
            completedAtLabel = "$today 10:15",
            projectId = "proj_alpha",
            dayKey = today
        )
        val encoded = FocusTimerCodec.historyToJsonArray(listOf(modern))
        val decoded = FocusTimerCodec.historyFromJsonArray(encoded)
        assertEquals(1, decoded.size)
        assertEquals("proj_alpha", decoded.first().projectId)
        assertEquals(today, decoded.first().dayKey)

        // Legacy payload missing projectId and dayKey should still parse safely
        val legacyArr = JSONArray(
            """[{"id":"f_old","taskId":"t1","taskTitle":"Old","durationMinutes":25,"mode":"FOCUS","completedAtLabel":"2026-12-01 09:00"}]"""
        )
        val parsedLegacy = FocusTimerCodec.historyFromJsonArray(legacyArr)
        assertEquals(1, parsedLegacy.size)
        assertEquals("", parsedLegacy.first().projectId)
        assertEquals("", parsedLegacy.first().dayKey)
    }

    @Test
    fun focusAnalyticsCalculator_groupsByProjectAndBuilds7DayTrend() {
        val today = FocusAnalyticsCalculator.todayDayKey()
        val projA = WorkspaceProject(id = "pA", name = "Core", description = "", tasks = listOf(ProjectTask(id = "tA", title = "API", category = "DEV", priority = TaskPriority.HIGH)))
        val projB = WorkspaceProject(id = "pB", name = "Docs", description = "", tasks = emptyList())

        val records = listOf(
            CompletedFocusRecord("1", "tA", "API", 25, FocusSessionMode.FOCUS, "$today 09:00", projectId = "pA", dayKey = today),
            CompletedFocusRecord("2", "", "Deep Work", 15, FocusSessionMode.FOCUS, "$today 10:00", projectId = "pB", dayKey = today),
            CompletedFocusRecord("3", "tA", "Legacy API", 20, FocusSessionMode.FOCUS, "$today 11:00", projectId = "", dayKey = today),
            CompletedFocusRecord("4", "tA", "Break", 5, FocusSessionMode.BREAK, "$today 11:25", projectId = "pA", dayKey = today)
        )

        val breakdown = FocusAnalyticsCalculator.computeProjectBreakdown(records, listOf(projA, projB), "General")
        assertEquals(2, breakdown.size)
        assertEquals("pA", breakdown[0].projectId)
        assertEquals(45, breakdown[0].minutes)
        assertEquals(2, breakdown[0].sessionCount)
        assertEquals("pB", breakdown[1].projectId)
        assertEquals(15, breakdown[1].minutes)

        val trend = FocusAnalyticsCalculator.computeLast7DaysTrend(records, isPersian = false)
        assertEquals(7, trend.size)
        assertEquals(60, trend.last().minutes)
        assertEquals(60, FocusAnalyticsCalculator.todayFocusMinutes(records))
    }

    @Test
    fun safetyCheckpoints_autoCaptureOnDestructiveOpsCapAt8AndRestoreReversibly() {
        val vm = MainViewModel()
        val originalProjectsCount = vm.uiState.value.projects.size
        val activeId = vm.uiState.value.activeProjectId

        // Capture >8 checkpoints manually to confirm ring-buffer cap
        repeat(10) { i ->
            vm.captureAutoSafetyCheckpoint("MANUAL_$i", "نقطه $i", "CP $i")
        }
        assertEquals(SafetyCheckpointCodec.MAX_CHECKPOINTS, vm.safetyCheckpoints.value.size)

        // Add a completed task and clear completed tasks -> should auto-capture CLEAR_DONE_TASKS
        vm.addTaskToActiveProject("Finish Wave 22", TaskPriority.HIGH)
        val addedTaskId = vm.uiState.value.projects.first { it.id == activeId }.tasks.first().id
        vm.toggleTaskCompletion(addedTaskId)
        val removed = vm.clearCompletedTasksInActiveProject()
        assertTrue(removed >= 1)
        val latestCp = vm.safetyCheckpoints.value.first()
        assertEquals("CLEAR_DONE_TASKS", latestCp.actionCode)

        // Restore that checkpoint -> task should return AND a BEFORE_RESTORE checkpoint is created
        assertTrue(vm.restoreSafetyCheckpoint(latestCp.id))
        assertEquals(originalProjectsCount, vm.uiState.value.projects.size)
        val restoredTasks = vm.uiState.value.projects.first { it.id == activeId }.tasks
        assertTrue(restoredTasks.any { it.title == "Finish Wave 22" })
        assertEquals("BEFORE_RESTORE", vm.safetyCheckpoints.value.first().actionCode)

        // Delete console conversation -> should auto-capture CLEAR_CHAT
        vm.clearConsoleConversation()
        assertEquals("CLEAR_CHAT", vm.safetyCheckpoints.value.first().actionCode)
    }

    @Test
    fun quickTaskConversion_addsTaskToTargetProjectAndSchedulesReminder() {
        val vm = MainViewModel()
        val targetProject = vm.uiState.value.projects.first()
        vm.openQuickTaskConverter(
            sourceType = QuickTaskConversionSource.CHAT_MESSAGE,
            initialTitle = "Audit Compose recompositions",
            sourceExcerpt = "From chat thread"
        )
        assertNotNull(vm.quickConvertRequest.value)

        val created = vm.submitQuickTaskConversion(
            context = app,
            title = "Audit Compose recompositions",
            projectId = targetProject.id,
            priority = TaskPriority.HIGH,
            stage = TaskKanbanStage.IN_PROGRESS,
            reminderDelayMinutes = 30L
        )
        assertNotNull(created)
        assertTrue(vm.quickConvertRequest.value == null)
        val found = vm.uiState.value.projects.first { it.id == targetProject.id }.tasks.firstOrNull { it.id == created?.id }
        assertNotNull(found)
        assertEquals(TaskPriority.HIGH, found?.priority)
        assertEquals(TaskKanbanStage.IN_PROGRESS, found?.kanbanStage)
        assertTrue(vm.taskReminders.value.any { it.taskId == created?.id })
    }

    @Test
    fun steroidsScenarioEditor_updatesPersistsAndReloads() {
        val vm = MainViewModel()
        val scenario = vm.uiState.value.steroidsControlScenarios.first()

        val updated = vm.updateSteroidsScenario(
            scenarioId = scenario.id,
            title = "Custom Split Review",
            useSplitScreen = false,
            actionSteps = listOf("launch_app", "inject_prompt", "verify_output")
        )
        assertNotNull(updated)
        assertEquals("Custom Split Review", updated?.titleEn)
        assertFalse(updated?.useSplitScreenLaunch ?: true)
        assertEquals(listOf("LAUNCH_APP", "INJECT_PROMPT", "VERIFY_OUTPUT"), updated?.actionSequenceBadges)

        val persisted = DevenPersistenceManager.loadCustomSteroidsScenarios()
        val roundTripped = SteroidsScenarioCodec.fromJsonArray(SteroidsScenarioCodec.toJsonArray(persisted))
        val match = roundTripped.firstOrNull { it.id == scenario.id }
        assertNotNull(match)
        assertEquals("Custom Split Review", match?.titleEn)
        assertEquals(false, match?.useSplitScreenLaunch)
    }

    @Test
    fun wave22Cards_renderFocusAnalyticsAndSafetyCheckpointRestore() {
        val vm = MainViewModel()
        val state = vm.uiState.value
        val today = FocusAnalyticsCalculator.todayDayKey()
        val focusList = listOf(
            CompletedFocusRecord("f1", "t1", "Focus Item Alpha", 25, FocusSessionMode.FOCUS, "$today 09:00", projectId = state.activeProjectId, dayKey = today)
        )
        var restoredCpId: String? = null
        val sampleCp = vm.captureAutoSafetyCheckpoint("TEST_UI", "نقطه تست", "UI Checkpoint")

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Wave22FocusAnalyticsCard(
                        records = focusList,
                        projects = state.projects,
                        dailyGoalMinutes = 100,
                        isPersian = false,
                        initiallyExpanded = true,
                        onOpenFocusTimer = {}
                    )
                    Wave22SafetyCheckpointsCard(
                        checkpoints = listOf(sampleCp),
                        isPersian = false,
                        initiallyExpanded = true,
                        onRestoreCheckpoint = { restoredCpId = it },
                        onDeleteCheckpoint = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("wave22_focus_analytics_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wave22_focus_7day_chart").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wave22_checkpoint_restore_${sampleCp.id}").performScrollTo().performClick()
        assertEquals(sampleCp.id, restoredCpId)
    }

    @Test
    fun spotlightDialog_showsHistoryAndFocusCategoriesWithoutFalseEmptyState() {
        val vm = MainViewModel()
        val state = vm.uiState.value
        val today = FocusAnalyticsCalculator.todayDayKey()
        val focusList = listOf(
            CompletedFocusRecord("f1", "t1", "Focus Item Alpha", 25, FocusSessionMode.FOCUS, "$today 09:00", projectId = state.activeProjectId, dayKey = today)
        )
        val historyList = listOf(
            HistoryArchiveEntry("h1", HistoryArchiveCategory.DEBUG_TRACE, "History Trace Beta", "Trace summary", "Details", "GEMINI", 120L, today)
        )

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                DevenSpotlightCommandDialog(
                    state = state,
                    workspaces = emptyList(),
                    recordedSkills = emptyList(),
                    onDismiss = {},
                    onSelectScreen = {},
                    onSelectSkill = {},
                    onSelectVaultNote = {},
                    onSelectProject = {},
                    onRunQuickAction = {},
                    historyEntries = historyList,
                    focusRecords = focusList,
                    onConvertToTask = { _, _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("spotlight_cat_history").performScrollTo().performClick()
        composeRule.onNodeWithTag("spotlight_history_h1").assertIsDisplayed()
        composeRule.onNodeWithTag("spotlight_cat_focus").performScrollTo().performClick()
        composeRule.onNodeWithTag("spotlight_focus_f1").assertIsDisplayed()
    }

    @Test
    fun quickConvertDialog_submitsEditedTitleAndReminder() {
        val vm = MainViewModel()
        val state = vm.uiState.value
        var submittedTitle = ""
        var submittedReminder: Long? = null

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Wave22QuickTaskConvertDialog(
                    request = QuickTaskConversionRequest(QuickTaskConversionSource.CHAT_MESSAGE, "Draft", "Excerpt"),
                    projects = state.projects,
                    activeProjectId = state.activeProjectId,
                    isPersian = false,
                    onDismiss = {},
                    onConfirm = { title, _, _, _, reminderMins ->
                        submittedTitle = title
                        submittedReminder = reminderMins
                    }
                )
            }
        }
        composeRule.onNodeWithTag("wave22_quick_convert_title_input").performTextClearance()
        composeRule.onNodeWithTag("wave22_quick_convert_title_input").performTextInput("Ship Wave 22")
        composeRule.onNodeWithTag("wave22_quick_convert_reminder_30").performScrollTo().performClick()
        composeRule.onNodeWithTag("wave22_quick_convert_submit_btn").performScrollTo().performClick()
        assertEquals("Ship Wave 22", submittedTitle)
        assertEquals(30L, submittedReminder)
    }

    @Test
    fun steroidsScenarioEditorDialog_savesEditedTitleAndSteps() {
        val today = FocusAnalyticsCalculator.todayDayKey()
        val testScenario = SteroidsAppControlScenario(
            id = "sc_test",
            titleFa = "سناریوی تست",
            titleEn = "Test Scenario",
            targetAppId = "app_chatgpt",
            targetAppName = "ChatGPT",
            useSplitScreenLaunch = true,
            actionSequenceBadges = listOf("STEP_ONE", "STEP_TWO"),
            lastExecutionSummaryFa = "",
            lastExecutionSummaryEn = "",
            runsCompleted = 1,
            statusBadge = "READY",
            updatedAt = today
        )
        var savedScenarioTitle = ""

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Wave22SteroidsScenarioEditorDialog(
                    scenario = testScenario,
                    isPersian = false,
                    onDismiss = {},
                    onSave = { title, _, _ -> savedScenarioTitle = title },
                    onSaveAndRun = { title, _, _ -> savedScenarioTitle = title }
                )
            }
        }
        composeRule.onNodeWithTag("wave22_scenario_title_input").performTextClearance()
        composeRule.onNodeWithTag("wave22_scenario_title_input").performTextInput("Edited Scenario")
        composeRule.onNodeWithTag("wave22_scenario_save_btn").performScrollTo().performClick()
        assertEquals("Edited Scenario", savedScenarioTitle)
    }
}
