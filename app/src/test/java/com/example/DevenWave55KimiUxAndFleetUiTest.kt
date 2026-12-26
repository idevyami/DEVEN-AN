package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeRegistry
import com.example.data.DevenPersistenceManager
import com.example.cloud.CloudSyncStateSnapshot
import com.example.models.AiResponseStyle
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.components.DevenUnifiedSettingsDialog
import com.example.ui.screens.CouncilFleetTab
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave55KimiUxAndFleetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        app.getSharedPreferences("deven_app_settings_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        app.getSharedPreferences("deven_teach_mode_registry_v2", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        DevenPersistenceManager.resetWave47TestState()
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.saveKimiUseInternationalDomain(false)
        DevenPersistenceManager.resetWave47TestState()
    }

    @Test
    fun kimiProfile_defaultsToHonestUnverifiedConfidenceAndBadge() {
        val kimi = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_kimi" }
        val sig = TeachModeRegistry.getSignatureForApp(kimi)

        assertFalse(sig.isUserCalibrated)
        assertEquals(45, kimi.selectorConfidence)
        assertEquals(45, sig.confidencePercent)
        assertTrue(sig.lastVerifiedTimestamp.contains("Unverified", ignoreCase = true))
    }

    @Test
    fun fleetTab_displaysKimiUnverifiedBadgeDomainToggleFiltersAndResetAction() {
        val viewModel = MainViewModel()
        var teachOpened = false

        composeRule.setContent {
            val liveState = viewModel.uiState.collectAsState().value
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                CouncilFleetTab(
                    state = liveState,
                    viewModel = viewModel,
                    isPersian = false,
                    onOpenTeachModeTab = { teachOpened = true }
                )
            }
        }

        // Filter directly to Kimi via search input, confirm inline Reset Fleet Filters appears.
        composeRule.onNodeWithTag("fleet_search_input").performTextInput("kimi")
        composeRule.onNodeWithTag("fleet_reset_filters_inline_button").assertIsDisplayed()

        // Scroll the LazyColumn to Kimi and verify honest Unverified selector badge and lowered confidence.
        composeRule.onNodeWithTag("installed_ai_apps_fleet_list")
            .performScrollToKey("app_kimi")
        composeRule.onNodeWithTag("unverified_selector_badge_app_kimi")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("UNVERIFIED • 45%", substring = true)

        // Toggle kimi.com -> kimi.ai and verify persisted preference updates.
        composeRule.onNodeWithTag("kimi_domain_ai_chip").performScrollTo().performClick()
        assertTrue(DevenPersistenceManager.loadKimiUseInternationalDomain())
        composeRule.onNodeWithTag("kimi_domain_com_chip").performScrollTo().performClick()
        assertFalse(DevenPersistenceManager.loadKimiUseInternationalDomain())

        // Tap one-tap Teach Mode calibration CTA for Kimi.
        composeRule.onNodeWithTag("kimi_calibrate_teach_button").performScrollTo().performClick()
        assertTrue("Expected Teach Mode callback to open", teachOpened)

        // Verify Fleet filter chip + one-tap Reset Fleet Filters action.
        composeRule.onNodeWithTag("fleet_filter_active").performScrollTo().performClick()
        composeRule.onNodeWithTag("fleet_reset_filters_inline_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("fleet_reset_filters_inline_button").assertDoesNotExist()
    }

    @Test
    fun settingsDialog_showsHonestLastSuccessfulFlushTimestamp() {
        val flushedMsState = androidx.compose.runtime.mutableLongStateOf(0L)
        val snapshotMsState = androidx.compose.runtime.mutableLongStateOf(0L)
        val pendingCountState = androidx.compose.runtime.mutableIntStateOf(2)
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                DevenUnifiedSettingsDialog(
                    isPersian = false,
                    isDarkTheme = true,
                    isProMode = false,
                    aiResponseStyle = AiResponseStyle.BALANCED,
                    cloudSyncState = CloudSyncStateSnapshot(),
                    storageStats = LocalStorageStats(
                        chatThreadsCount = 0,
                        consoleMessagesCount = 0,
                        vaultNotesCount = 0,
                        projectsCount = 0,
                        totalTasksCount = 0,
                        recordedSkillsCount = 0,
                        pendingWritesCount = pendingCountState.intValue,
                        cacheSizeKb = 0
                    ),
                    persistenceHealth = PersistenceHealthSnapshot(
                        lastSuccessfulFlushAtMs = flushedMsState.longValue,
                        lastSuccessfulSnapshotPersistAtMs = snapshotMsState.longValue,
                        pendingDebouncedWritesCount = pendingCountState.intValue
                    ),
                    onToggleTheme = {},
                    onToggleLanguage = {},
                    onToggleProMode = {},
                    onSelectAiResponseStyle = {},
                    onTriggerCloudSync = {},
                    onOpenCloudStatusCenter = {},
                    onFlushWrites = {
                        flushedMsState.longValue = 1_700_000_000_000L
                        pendingCountState.intValue = 0
                    },
                    onClearTempCache = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_last_flush_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Not flushed yet (pending: 2)", substring = true)

        composeRule.onNodeWithTag("settings_last_snapshot_persist_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Not persisted yet", substring = true)

        composeRule.onNodeWithTag("settings_flush_writes_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_last_flush_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Last successful flush:", substring = true)

        // Runtime snapshot persist timestamp must remain independently unset.
        composeRule.onNodeWithTag("settings_last_snapshot_persist_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Not persisted yet", substring = true)
    }
}
