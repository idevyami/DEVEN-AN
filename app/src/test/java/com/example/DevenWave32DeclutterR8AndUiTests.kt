package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.cloud.CloudSyncStateSnapshot
import com.example.models.AiResponseStyle
import com.example.models.ConsoleChatThread
import com.example.models.LocalStorageStats
import com.example.ui.components.DevenUnifiedSettingsDialog
import com.example.ui.screens.NexusConsoleThreadBarSection
import com.example.ui.theme.DevoidNexusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave32DeclutterR8AndUiTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun unifiedSettingsDialog_togglesThemeLanguageProModeDiagnosticsAndCloses() {
        var themeToggles = 0
        var languageToggles = 0
        var proModeToggles = 0
        var diagnosticsToggles = 0
        var closeClicks = 0

        composeTestRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                DevenUnifiedSettingsDialog(
                    isPersian = false,
                    isDarkTheme = true,
                    isProMode = false,
                    isDeveloperDiagnosticsEnabled = false,
                    aiResponseStyle = AiResponseStyle.BALANCED,
                    cloudSyncState = CloudSyncStateSnapshot(),
                    storageStats = LocalStorageStats(
                        chatThreadsCount = 2,
                        consoleMessagesCount = 8,
                        vaultNotesCount = 3,
                        projectsCount = 1,
                        totalTasksCount = 4,
                        recordedSkillsCount = 1,
                        pendingWritesCount = 0,
                        cacheSizeKb = 64
                    ),
                    onToggleTheme = { themeToggles++ },
                    onToggleLanguage = { languageToggles++ },
                    onToggleProMode = { proModeToggles++ },
                    onToggleDeveloperDiagnostics = { diagnosticsToggles++ },
                    onSelectAiResponseStyle = {},
                    onTriggerCloudSync = {},
                    onOpenCloudStatusCenter = {},
                    onFlushWrites = {},
                    onClearTempCache = {},
                    onDismiss = { closeClicks++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_toggle_theme_row")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("settings_toggle_language_row")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("settings_toggle_pro_mode_row")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("settings_toggle_dev_diagnostics_row")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("unified_settings_close_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, themeToggles)
        assertEquals(1, languageToggles)
        assertEquals(1, proModeToggles)
        assertEquals(1, diagnosticsToggles)
        assertEquals(1, closeClicks)
    }

    @Test
    fun threadBarSection_hidesArchivedThreadsAndRoutesCallbacks() {
        val activeThread = ConsoleChatThread(
            id = "t_main",
            title = "Main Thread",
            updatedAt = "10:00",
            messages = emptyList(),
            isActive = true
        )
        val secondaryThread = ConsoleChatThread(
            id = "t_work",
            title = "Architecture",
            updatedAt = "10:05",
            messages = emptyList(),
            isActive = false
        )
        val archivedThread = ConsoleChatThread(
            id = "t_archived",
            title = "Old Archive",
            updatedAt = "09:00",
            messages = emptyList(),
            isActive = false,
            isArchived = true
        )

        var createCount = 0
        var selectedThreadId: String? = null
        var pinnedToggleCount = 0
        var renamedThreadId: String? = null

        composeTestRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                NexusConsoleThreadBarSection(
                    threads = listOf(activeThread, secondaryThread, archivedThread),
                    activeThreadId = activeThread.id,
                    pinnedMessagesCount = 2,
                    pinnedOnlyFilter = false,
                    selectedFolderFilter = "ALL",
                    isPersian = false,
                    isDarkTheme = true,
                    onCreateThread = { createCount++ },
                    onSelectThread = { selectedThreadId = it },
                    onTogglePinnedFilter = { pinnedToggleCount++ },
                    onOpenFoldersDialog = {},
                    onRenameActiveThread = { renamedThreadId = it.id },
                    onDeleteActiveThread = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Archived thread must not render in the switcher bar
        composeTestRule.onNodeWithTag("chat_thread_chip_t_archived").assertDoesNotExist()

        // Create button
        composeTestRule.onNodeWithTag("chat_threads_switcher_row")
            .performScrollToNode(hasTestTag("create_chat_thread_button"))
        composeTestRule.onNodeWithTag("create_chat_thread_button")
            .assertIsDisplayed()
            .performClick()

        // Clicking inactive thread invokes onSelectThread
        composeTestRule.onNodeWithTag("chat_threads_switcher_row")
            .performScrollToNode(hasTestTag("chat_thread_chip_t_work"))
        composeTestRule.onNodeWithTag("chat_thread_chip_t_work")
            .assertIsDisplayed()
            .performClick()

        // Clicking pinned filter chip invokes callback
        composeTestRule.onNodeWithTag("chat_threads_switcher_row")
            .performScrollToNode(hasTestTag("chat_pinned_filter_chip"))
        composeTestRule.onNodeWithTag("chat_pinned_filter_chip")
            .performClick()

        // Clicking rename active thread button invokes callback with active thread
        composeTestRule.onNodeWithTag("chat_threads_switcher_row")
            .performScrollToNode(hasTestTag("rename_active_thread_button"))
        composeTestRule.onNodeWithTag("rename_active_thread_button")
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, createCount)
        assertEquals("t_work", selectedThreadId)
        assertEquals(1, pinnedToggleCount)
        assertEquals("t_main", renamedThreadId)
    }

    @Test
    fun remainingSimulatorPanelsAreGatedBehindDeveloperDiagnostics() {
        val channels = File("src/main/java/com/example/ui/screens/LivingWorldChannelsTab.kt").readText()
        assertTrue(channels.contains("state.isDeveloperDiagnosticsEnabled"))
        assertTrue(channels.contains("simulate_bounded_retry_recovery_button"))

        val teach = File("src/main/java/com/example/ui/screens/CouncilTeachAndAutopilotTab.kt").readText()
        assertTrue(teach.contains("simulate_share_sheet_return_button"))
        assertTrue(teach.contains("sim_badge_version_drift_sim"))

        val memory = File("src/main/java/com/example/ui/screens/LivingWorldMemoryKernelTab.kt").readText()
        assertTrue(memory.contains("state.isDeveloperDiagnosticsEnabled"))
        assertTrue(memory.contains("sim_badge_ai_lifecycle"))

        val council = File("src/main/java/com/example/ui/screens/CouncilDeliberationTab.kt").readText()
        assertTrue(council.contains("state.isDeveloperDiagnosticsEnabled"))
        assertTrue(council.contains("single_provider_test_button"))

        val workflow = File("src/main/java/com/example/ui/screens/LivingWorldWorkflowGraphTab.kt").readText()
        assertTrue(workflow.contains("isDeveloperDiagnosticsEnabled"))
        assertTrue(workflow.contains("monte_carlo_risk_simulator_panel"))

        val workspace = File("src/main/java/com/example/ui/screens/NexusConsoleProWorkspaceSection.kt").readText()
        assertTrue(workspace.contains("isDeveloperDiagnosticsEnabled"))
        assertTrue(workspace.contains("it.isSimulated"))
    }

    @Test
    fun backupRulesR8ConfigAndCoordinatorSplitsAreInPlace() {
        val backupRules = File("src/main/res/xml/backup_rules.xml").readText()
        assertTrue(backupRules.contains("""<include domain="sharedpref" path="deven_app_preferences.xml" />"""))
        assertFalse(backupRules.contains("""<include domain="sharedpref" path="deven_hybrid_vault_prefs.xml" />"""))
        assertFalse(backupRules.contains("""path=".""""))
        assertFalse(backupRules.contains("<exclude"))

        val extractionRules = File("src/main/res/xml/data_extraction_rules.xml").readText()
        assertTrue(extractionRules.contains("""<include domain="sharedpref" path="deven_app_preferences.xml" />"""))
        assertFalse(extractionRules.contains("""<include domain="sharedpref" path="deven_hybrid_vault_prefs.xml" />"""))
        assertFalse(extractionRules.contains("""path=".""""))
        assertFalse(extractionRules.contains("<exclude"))

        val proguardRules = File("proguard-rules.pro")
        assertTrue("Missing proguard-rules.pro", proguardRules.exists())
        val proguardText = proguardRules.readText()
        assertTrue(proguardText.contains("WorkflowAccessibilityService"))
        assertTrue(proguardText.contains("com.example.models.**"))

        val gradleText = File("build.gradle.kts").readText()
        assertTrue(gradleText.contains("isMinifyEnabled = true"))
        assertTrue(gradleText.contains("isShrinkResources = true"))
        assertFalse(gradleText.contains("isMinifyEnabled = false"))

        assertTrue(File("src/main/java/com/example/viewmodel/MainProjectsAndChannelsExtensions.kt").exists())
        assertTrue(File("src/main/java/com/example/viewmodel/MainViewModelBootstrapExtensions.kt").exists())
    }
}
