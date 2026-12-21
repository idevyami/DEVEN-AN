package com.example

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.DevenPersistenceManager
import com.example.ui.components.DevenOnboardingGuideDialog
import com.example.ui.screens.ProjectsWorkspaceScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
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
class DevenWave33ReliabilityAndUiTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun onboardingGuideDialog_togglesThemeLanguageNavigatesStepsAndCompletes() {
        var themeToggles = 0
        var languageToggles = 0
        var completedCount = 0

        composeTestRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                DevenOnboardingGuideDialog(
                    isPersian = false,
                    isDarkTheme = true,
                    onToggleTheme = { themeToggles++ },
                    onToggleLanguage = { languageToggles++ },
                    onComplete = { completedCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Step 1 toggles
        composeTestRule.onNodeWithTag("onboarding_theme_toggle").performClick()
        composeTestRule.onNodeWithTag("onboarding_language_toggle").performClick()
        composeTestRule.onNodeWithTag("onboarding_back_button").assertDoesNotExist()

        // Step 1 -> Step 2 -> Back to Step 1 -> Step 2 -> Step 3 -> Complete
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_back_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_back_button").assertDoesNotExist()

        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, completedCount)

        // Final step button calls onComplete
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, themeToggles)
        assertEquals(1, languageToggles)
        assertEquals(1, completedCount)
    }

    @Test
    fun onboardingGuideDialog_skipCompletesImmediately() {
        var completedCount = 0

        composeTestRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                DevenOnboardingGuideDialog(
                    isPersian = false,
                    isDarkTheme = true,
                    onToggleTheme = {},
                    onToggleLanguage = {},
                    onComplete = { completedCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, completedCount)
    }

    @Test
    fun projectsWorkspaceScreen_createsNewProjectAndSwitchesViews() {
        val vm = MainViewModel()
        val initialCount = vm.uiState.value.projects.size

        composeTestRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                ProjectsWorkspaceScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("toggle_new_project_button"))
        composeTestRule.onNodeWithTag("toggle_new_project_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("new_project_name_input"))
        composeTestRule.onNodeWithTag("new_project_name_input")
            .performTextInput("Wave 33 QA")
        composeTestRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("create_project_submit_button"))
        composeTestRule.onNodeWithTag("create_project_submit_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(initialCount + 1, vm.uiState.value.projects.size)
        assertTrue(vm.uiState.value.projects.any { it.name == "Wave 33 QA" })

        composeTestRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("projects_view_kanban_toggle"))
        composeTestRule.onNodeWithTag("projects_view_kanban_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("projects_view_list_toggle").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun mainActivitySanitizeIncomingSharedText_validatesAndTruncatesPayloads() {
        assertEquals("", MainActivity.sanitizeIncomingSharedText(null))

        val wrongAction = Intent(Intent.ACTION_VIEW).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "ignored")
        }
        assertEquals("", MainActivity.sanitizeIncomingSharedText(wrongAction))

        val wrongMime = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_TEXT, "ignored")
        }
        assertEquals("", MainActivity.sanitizeIncomingSharedText(wrongMime))

        val validShort = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "hello deven")
        }
        assertEquals("hello deven", MainActivity.sanitizeIncomingSharedText(validShort))

        val hugePayload = "x".repeat(MainActivity.MAX_SHARED_INTENT_CHARS + 500)
        val oversized = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain; charset=utf-8"
            putExtra(Intent.EXTRA_TEXT, hugePayload)
        }
        val sanitized = MainActivity.sanitizeIncomingSharedText(oversized)
        assertEquals(MainActivity.MAX_SHARED_INTENT_CHARS, sanitized.length)
    }

    @Test
    fun themeTokenErrorLoggingAndScreenSplitsAreInPlace() {
        val markdownRenderer = File("src/main/java/com/example/ui/components/DevenRichMarkdownRenderer.kt").readText()
        assertFalse(markdownRenderer.contains("Color(0x"))
        assertTrue(markdownRenderer.contains("VoidemDiffRemove"))

        val themeText = File("src/main/java/com/example/ui/theme/Theme.kt").readText()
        assertTrue(themeText.contains("val VoidemDiffRemove"))
        assertTrue(themeText.contains("diffRemove ="))

        // Error listener wired cleanly
        val bootstrap = File("src/main/java/com/example/viewmodel/MainViewModelBootstrapExtensions.kt").readText()
        assertTrue(bootstrap.contains("onPersistenceError"))
        assertTrue(bootstrap.contains("Log.w("))

        val skillCoordinator = File("src/main/java/com/example/viewmodel/MainSkillStudioCoordinator.kt").readText()
        assertTrue(skillCoordinator.contains("Cloud repository unavailable for skill publish"))

        val cloudCoordinator = File("src/main/java/com/example/viewmodel/MainCloudAndBackupCoordinator.kt").readText()
        assertTrue(cloudCoordinator.contains("Failed to initialize Firestore repository"))

        val widgetProvider = File("src/main/java/com/example/nativeops/DevenCommandWidgetProvider.kt").readText()
        assertTrue(widgetProvider.contains("Failed refreshing DEVEN home widgets"))

        // Modular screen splits
        assertTrue(File("src/main/java/com/example/ui/screens/MobileAiOnSteroidsBridgeAndSyncSection.kt").exists())
        assertTrue(File("src/main/java/com/example/ui/screens/NexusConsoleComposerBarSection.kt").exists())
        assertTrue(File("src/main/java/com/example/ui/screens/NexusConsoleHeaderAndHeroSection.kt").exists())

        val steroidsLines = File("src/main/java/com/example/ui/screens/MobileAiOnSteroidsScreen.kt").readLines().size
        val consoleLines = File("src/main/java/com/example/ui/screens/NexusConsoleScreen.kt").readLines().size
        assertTrue("Expected MobileAiOnSteroidsScreen < 1750 lines, got $steroidsLines", steroidsLines < 1750)
        assertTrue("Expected NexusConsoleScreen < 1750 lines, got $consoleLines", consoleLines < 1750)

        // Ensure persistence error hook can be safely invoked & cleared
        var capturedKey: String? = null
        val prev = DevenPersistenceManager.onPersistenceError
        try {
            DevenPersistenceManager.onPersistenceError = { capturedKey = it }
            DevenPersistenceManager.onPersistenceError?.invoke("test_key")
            assertEquals("test_key", capturedKey)
        } finally {
            DevenPersistenceManager.onPersistenceError = prev
        }
    }
}
