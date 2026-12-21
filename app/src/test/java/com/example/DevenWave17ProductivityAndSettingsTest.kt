package com.example

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.cloud.CloudSyncStateSnapshot
import com.example.cloud.GeminiSprintPlannerGateway
import com.example.data.DevenJsonSerializationCodec
import com.example.data.DevenPersistenceManager
import com.example.data.UserAppPreferences
import com.example.models.AiResponseStyle
import com.example.models.AiSprintPlannedTask
import com.example.models.AiSprintPlannerResult
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.Wave17Catalog
import com.example.ui.components.DevenUnifiedSettingsDialog
import com.example.ui.components.MarkdownFormatAction
import com.example.ui.components.MarkdownQuickFormatToolbar
import com.example.ui.components.applyMarkdownSnippet
import com.example.ui.components.filterConsoleSlashCommands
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi", application = NexusApplication::class)
class DevenWave17ProductivityAndSettingsTest {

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
        assertTrue("Timed out waiting for Wave 17 condition", predicate())
    }

    @Test
    fun aiResponseStyle_persistsAcrossStorageAndCodecAndViewModel() {
        val prefs = UserAppPreferences(
            isDarkTheme = true,
            isPersian = true,
            isAdvancedProMode = true,
            activeProjectId = "proj_core",
            aiResponseStyleName = AiResponseStyle.TECHNICAL_DEEP.name
        )
        val encoded = DevenJsonSerializationCodec.userPreferencesToJson(prefs)
        val decoded = DevenJsonSerializationCodec.userPreferencesFromJson(encoded)
        assertNotNull(decoded)
        assertEquals(AiResponseStyle.TECHNICAL_DEEP.name, decoded!!.aiResponseStyleName)

        DevenPersistenceManager.saveUserPreferences(prefs)
        DevenPersistenceManager.flushPendingWritesNow()
        val loaded = DevenPersistenceManager.loadUserPreferences()
        assertNotNull(loaded)
        assertEquals(AiResponseStyle.TECHNICAL_DEEP.name, loaded!!.aiResponseStyleName)

        val vm = MainViewModel()
        vm.setAiResponseStyle(AiResponseStyle.CREATIVE_COACH)
        assertEquals(AiResponseStyle.CREATIVE_COACH, vm.uiState.value.aiResponseStyle)
        DevenPersistenceManager.flushPendingWritesNow()
        val restoredAfterVm = DevenPersistenceManager.loadUserPreferences()
        assertEquals(AiResponseStyle.CREATIVE_COACH.name, restoredAfterVm?.aiResponseStyleName)
    }

    @Test
    fun slashCommandFilter_andConsoleSlashDispatch_supportWave17Commands() {
        // Pure filter tests
        val allOnSlash = filterConsoleSlashCommands("/")
        assertTrue("Expected full slash catalog on '/'", allOnSlash.size >= 10)
        assertTrue(allOnSlash.any { it.command == "/daily" })
        assertTrue(allOnSlash.any { it.command == "/web" })
        assertTrue(allOnSlash.any { it.command == "/vault" })
        assertTrue(allOnSlash.any { it.command == "/debate" })

        val webFiltered = filterConsoleSlashCommands("/w")
        assertTrue(webFiltered.any { it.command == "/web" })

        val dailyFiltered = filterConsoleSlashCommands("/da")
        assertTrue(dailyFiltered.any { it.command == "/daily" })

        // Once user enters a space + arguments, autocomplete popup hides
        assertTrue(filterConsoleSlashCommands("/web kotlin compose").isEmpty())
        assertTrue(filterConsoleSlashCommands("hello world").isEmpty())

        // ViewModel dispatch for /daily and /vault
        val vm = MainViewModel()
        val initialNotesCount = vm.uiState.value.obsidianNotes.size
        vm.sendConsoleDirective("/vault Wave17 Test Note | Markdown body with [[DEVEN-Core-Architecture]]")
        awaitCondition {
            vm.uiState.value.obsidianNotes.size > initialNotesCount
        }
        assertTrue(
            vm.uiState.value.obsidianNotes.any { it.title.contains("Wave17 Test Note") }
        )

        vm.sendConsoleDirective("/daily")
        awaitCondition {
            vm.uiState.value.obsidianNotes.any { it.folder == "00-Daily" }
        }
    }

    @Test
    fun todayDailyVaultNote_createsOnceAndIsIdempotent() {
        val vm = MainViewModel()
        val testDate = "2026-12-08"

        val first = vm.openOrCreateTodayDailyNote(dateOverrideIso = testDate)
        assertEquals("obs_daily_$testDate", first.id)
        assertEquals("00-Daily", first.folder)
        assertEquals(first.id, vm.uiState.value.activeObsidianNoteId)
        val countAfterFirst = vm.uiState.value.obsidianNotes.count { it.id == "obs_daily_$testDate" }
        assertEquals(1, countAfterFirst)

        // Calling again for the exact same date must open existing note without duplicating
        val second = vm.openOrCreateTodayDailyNote(dateOverrideIso = testDate)
        assertEquals(first.id, second.id)
        val countAfterSecond = vm.uiState.value.obsidianNotes.count { it.id == "obs_daily_$testDate" }
        assertEquals(1, countAfterSecond)
    }

    @Test
    fun markdownQuickFormatter_appendsValidMarkdownSnippets() {
        val h2 = applyMarkdownSnippet("Intro", MarkdownFormatAction.H2, isPersian = false)
        assertTrue(h2.contains("\n## Section Heading"))

        val bold = applyMarkdownSnippet("Hello", MarkdownFormatAction.BOLD, isPersian = false)
        assertTrue(bold.contains("**bold text**"))

        val code = applyMarkdownSnippet("", MarkdownFormatAction.CODE, isPersian = false)
        assertTrue(code.contains("```kotlin") && code.contains("```"))

        val checklist = applyMarkdownSnippet("Tasks", MarkdownFormatAction.CHECKLIST, isPersian = true)
        assertTrue(checklist.contains("\n- [ ] "))

        val quote = applyMarkdownSnippet("Note", MarkdownFormatAction.QUOTE, isPersian = false)
        assertTrue(quote.contains("\n> "))

        val link = applyMarkdownSnippet("See", MarkdownFormatAction.WIKILINK, isPersian = false)
        assertTrue(link.contains("[[DEVEN-Core-Architecture]]"))
    }

    @Test
    fun projectStarterTemplate_createsAndActivatesProjectWithKanbanTasks() {
        val vm = MainViewModel()
        val template = Wave17Catalog.projectStarterTemplates.first()
        val beforeCount = vm.uiState.value.projects.size

        val created = vm.createProjectFromTemplate(template)
        val state = vm.uiState.value
        assertEquals(beforeCount + 1, state.projects.size)
        assertEquals(created.id, state.activeProjectId)
        assertEquals(template.tasks.size, created.tasks.size)
        assertTrue(created.tasks.any { it.kanbanStage == TaskKanbanStage.IN_PROGRESS })
        assertTrue(created.tasks.any { it.kanbanStage == TaskKanbanStage.TODO })
    }

    @Test
    fun aiSprintPlanner_generatesPreviewHandlesFailureWithoutMockAndAppliesToKanban() {
        val vm = MainViewModel()

        // 1. Failure path must NOT fabricate mock tasks
        vm.setWave17SprintPlannerForTest(object : GeminiSprintPlannerGateway {
            override suspend fun generateKanbanSprintPlan(
                sprintGoal: String,
                projectName: String,
                existingTaskTitles: List<String>,
                isPersian: Boolean
            ): Result<AiSprintPlannerResult> = Result.failure(IllegalStateException("Network offline"))
        })
        vm.updateSprintGoalInput("Optimize cold start and polish Kanban")
        vm.generateAiSprintPlan()
        awaitCondition {
            !vm.aiSprintPlannerState.value.isGenerating &&
                vm.aiSprintPlannerState.value.errorMessage != null
        }
        assertTrue(vm.aiSprintPlannerState.value.plannedTasks.isEmpty())
        assertTrue(vm.aiSprintPlannerState.value.errorMessage!!.contains("Network offline"))

        // 2. Success path populates structured Kanban tasks and applies without duplicates
        vm.setWave17SprintPlannerForTest(object : GeminiSprintPlannerGateway {
            override suspend fun generateKanbanSprintPlan(
                sprintGoal: String,
                projectName: String,
                existingTaskTitles: List<String>,
                isPersian: Boolean
            ): Result<AiSprintPlannerResult> = Result.success(
                AiSprintPlannerResult(
                    sprintSummary = "Focused 1-week stabilization sprint.",
                    tasks = listOf(
                        AiSprintPlannedTask(
                            title = "Wave17 Benchmark Compose Recomposition",
                            category = "PERF",
                            priority = TaskPriority.HIGH,
                            kanbanStage = TaskKanbanStage.IN_PROGRESS
                        ),
                        AiSprintPlannedTask(
                            title = "Wave17 Verify Offline Queue Flush",
                            category = "QA",
                            priority = TaskPriority.MEDIUM,
                            kanbanStage = TaskKanbanStage.TODO
                        )
                    ),
                    modelUsed = "gemini-4-hydrogen",
                    latencyMs = 420L,
                    usedFallback = false
                )
            )
        })

        vm.generateAiSprintPlan()
        awaitCondition {
            !vm.aiSprintPlannerState.value.isGenerating &&
                vm.aiSprintPlannerState.value.plannedTasks.size == 2
        }
        assertNull(vm.aiSprintPlannerState.value.errorMessage)
        assertEquals("gemini-4-hydrogen", vm.aiSprintPlannerState.value.modelUsed)

        val activeId = vm.uiState.value.activeProjectId
        val beforeTaskCount = vm.uiState.value.projects.first { it.id == activeId }.tasks.size
        val appliedCount = vm.applyPlannedSprintTasksToActiveProject()
        assertEquals(2, appliedCount)

        val updatedProject = vm.uiState.value.projects.first { it.id == activeId }
        assertEquals(beforeTaskCount + 2, updatedProject.tasks.size)
        val benchTask = updatedProject.tasks.firstOrNull { it.title == "Wave17 Benchmark Compose Recomposition" }
        assertNotNull(benchTask)
        assertEquals(TaskKanbanStage.IN_PROGRESS, benchTask!!.kanbanStage)
        assertEquals(TaskPriority.HIGH, benchTask.priority)
        assertTrue(vm.aiSprintPlannerState.value.plannedTasks.isEmpty())
    }

    @Test
    fun storageStatsAndTransientCacheCleanup_preserveUserData() {
        val vm = MainViewModel()
        val notesBefore = vm.uiState.value.obsidianNotes.size
        val projectsBefore = vm.uiState.value.projects.size

        val stats = vm.getLocalStorageStats()
        assertEquals(notesBefore, stats.vaultNotesCount)
        assertEquals(projectsBefore, stats.projectsCount)
        assertTrue(stats.chatThreadsCount >= 1)

        vm.flushPendingPersistenceNow()
        assertEquals(0, DevenPersistenceManager.pendingWriteCount())

        vm.clearTransientCacheAndNotify()
        assertEquals(notesBefore, vm.uiState.value.obsidianNotes.size)
        assertEquals(projectsBefore, vm.uiState.value.projects.size)
        assertFalse(vm.uiState.value.lastStatusBanner.isBlank())
    }

    @Test
    fun unifiedSettingsDialog_rendersAndSwitchesAiStyleAndClearsCache() {
        var selectedStyle = AiResponseStyle.BALANCED
        var cacheCleared = false

        composeRule.setContent {
            DevoidNexusTheme(isDarkTheme = true, isPersian = false) {
                DevenUnifiedSettingsDialog(
                    isPersian = false,
                    isDarkTheme = true,
                    isProMode = false,
                    aiResponseStyle = selectedStyle,
                    cloudSyncState = CloudSyncStateSnapshot(),
                    storageStats = com.example.models.LocalStorageStats(
                        chatThreadsCount = 2,
                        consoleMessagesCount = 8,
                        vaultNotesCount = 5,
                        projectsCount = 2,
                        totalTasksCount = 9,
                        recordedSkillsCount = 3,
                        pendingWritesCount = 0,
                        cacheSizeKb = 12
                    ),
                    onToggleTheme = {},
                    onToggleLanguage = {},
                    onToggleProMode = {},
                    onSelectAiResponseStyle = { selectedStyle = it },
                    onTriggerCloudSync = {},
                    onOpenCloudStatusCenter = {},
                    onFlushWrites = {},
                    onClearTempCache = { cacheCleared = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("unified_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ai_style_concise").performScrollTo().performClick()
        assertEquals(AiResponseStyle.CONCISE, selectedStyle)

        composeRule.onNodeWithTag("settings_clear_cache_button").performScrollTo().performClick()
        assertTrue(cacheCleared)
    }

    @Test
    fun projectsWorkspaceScreen_rendersWave17SprintPlannerAndStarterTemplates() {
        val vm = MainViewModel()
        composeRule.setContent {
            DevoidNexusTheme(isDarkTheme = true, isPersian = false) {
                ProjectsWorkspaceScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("ai_sprint_planner_card"))
        composeRule.onNodeWithTag("ai_sprint_planner_card").assertIsDisplayed()
        composeRule.onNodeWithTag("generate_sprint_plan_button").assertIsDisplayed()

        composeRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("project_starter_templates_row"))
        composeRule.onNodeWithTag("project_starter_templates_row").assertIsDisplayed()
    }

    @Test
    fun markdownQuickFormatToolbar_appendsH2OnTap() {
        var formattedText = "Start"
        composeRule.setContent {
            DevoidNexusTheme(isDarkTheme = true, isPersian = false) {
                MarkdownQuickFormatToolbar(
                    currentText = formattedText,
                    onTextUpdated = { formattedText = it },
                    isPersian = false,
                    testTagPrefix = "test_md"
                )
            }
        }
        composeRule.onNodeWithTag("test_md_h2").performClick()
        assertTrue(formattedText.contains("## Section Heading"))
    }
}
