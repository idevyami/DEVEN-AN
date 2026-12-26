package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.cloud.CloudSyncStateSnapshot
import com.example.data.DevenPersistenceManager
import com.example.models.AiResponseStyle
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.components.DevenUnifiedSettingsDialog
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.formatPersistenceErrorBanner
import com.example.viewmodel.formatPersistenceKeyLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenReleaseReadinessUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun formatPersistenceErrorBanner_mapsFriendlyLabelsAndIncludesErrorDetail() {
        val enLabel = formatPersistenceKeyLabel(
            DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON,
            isPersian = false
        )
        assertEquals("Agent runtime snapshot", enLabel)

        val enBanner = formatPersistenceErrorBanner(
            key = DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON,
            errorDetail = "Disk full",
            isPersian = false
        )
        assertTrue(enBanner.contains("Agent runtime snapshot"))
        assertTrue(enBanner.contains("Disk full"))

        val faBanner = formatPersistenceErrorBanner(
            key = "saved_workspace_projects_json",
            errorDetail = "IO timeout",
            isPersian = true
        )
        assertTrue(faBanner.contains("پروژه‌ها و وظایف"))
        assertTrue(faBanner.contains("IO timeout"))
    }

    @Test
    fun settingsDialog_showsPersistenceWarningAndTriggersRetryAction() {
        var retried = false
        val stats = LocalStorageStats(
            chatThreadsCount = 2,
            consoleMessagesCount = 5,
            vaultNotesCount = 3,
            projectsCount = 1,
            totalTasksCount = 4,
            recordedSkillsCount = 1,
            pendingWritesCount = 1,
            cacheSizeKb = 12
        )
        val health = PersistenceHealthSnapshot(
            failedKeys = listOf("saved_workspace_projects_json"),
            failedKeyDetails = listOf("Projects & tasks: commit returned false"),
            hasPendingSnapshot = true,
            lastSnapshotError = "Disk quota exceeded",
            vaultWriteWarning = "Obsidian vault: partial write (1/2 files)"
        )

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                DevenUnifiedSettingsDialog(
                    isPersian = false,
                    isDarkTheme = true,
                    isProMode = false,
                    aiResponseStyle = AiResponseStyle.BALANCED,
                    cloudSyncState = CloudSyncStateSnapshot(),
                    storageStats = stats,
                    persistenceHealth = health,
                    onToggleTheme = {},
                    onToggleLanguage = {},
                    onToggleProMode = {},
                    onSelectAiResponseStyle = {},
                    onTriggerCloudSync = {},
                    onOpenCloudStatusCenter = {},
                    onFlushWrites = {},
                    onRetryFailedWrites = { retried = true },
                    onClearTempCache = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_persistence_warning_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Local persistence warning").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_retry_failed_writes_button").performScrollTo().performClick()
        assertTrue("Retry callback must be invoked", retried)
    }

    @Test
    fun settingsDialog_hidesPersistenceWarningWhenHealthy() {
        val stats = LocalStorageStats(
            chatThreadsCount = 1,
            consoleMessagesCount = 2,
            vaultNotesCount = 1,
            projectsCount = 1,
            totalTasksCount = 2,
            recordedSkillsCount = 0,
            pendingWritesCount = 0,
            cacheSizeKb = 4
        )
        composeRule.setContent {
            DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                DevenUnifiedSettingsDialog(
                    isPersian = true,
                    isDarkTheme = true,
                    isProMode = false,
                    aiResponseStyle = AiResponseStyle.BALANCED,
                    cloudSyncState = CloudSyncStateSnapshot(),
                    storageStats = stats,
                    persistenceHealth = PersistenceHealthSnapshot(),
                    onToggleTheme = {},
                    onToggleLanguage = {},
                    onToggleProMode = {},
                    onSelectAiResponseStyle = {},
                    onTriggerCloudSync = {},
                    onOpenCloudStatusCenter = {},
                    onFlushWrites = {},
                    onRetryFailedWrites = {},
                    onClearTempCache = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_persistence_warning_card").assertDoesNotExist()
    }

    @Test
    fun navigationDrawerSheet_showsSettingsWarningDotOnlyWhenPersistenceHasIssue() {
        val showWarning = androidx.compose.runtime.mutableStateOf(true)
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                com.example.ui.components.DevenNavigationDrawerSheet(
                    currentScreen = com.example.models.AppScreen.NEXUS_CONSOLE,
                    items = emptyList(),
                    isPersian = false,
                    isDarkTheme = true,
                    isProMode = false,
                    activeProjectName = "DEVEN",
                    coherencePercent = 95,
                    totalTrackedEntities = 10,
                    isCloudSignedIn = false,
                    onSelectScreen = {},
                    onToggleTheme = {},
                    onToggleLanguage = {},
                    onToggleProMode = {},
                    onOpenVoiceCopilot = {},
                    onHarmonizeSystem = {},
                    onOpenStatusCenter = {},
                    onCloseDrawer = {},
                    onOpenUnifiedSettings = {},
                    hasPersistenceWarning = showWarning.value,
                    isPersistenceError = true
                )
            }
        }

        composeRule.onNodeWithTag("settings_warning_dot", useUnmergedTree = true).assertIsDisplayed()

        composeRule.runOnIdle { showWarning.value = false }
        composeRule.onNodeWithTag("settings_warning_dot", useUnmergedTree = true).assertDoesNotExist()
    }
}
