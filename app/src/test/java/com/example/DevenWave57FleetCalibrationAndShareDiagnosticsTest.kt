package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeRegistry
import com.example.cloud.CloudSyncStateSnapshot
import com.example.data.DevenPersistenceManager
import com.example.models.AiResponseStyle
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.components.DevenUnifiedSettingsDialog
import com.example.ui.screens.CouncilFleetTab
import com.example.ui.screens.FleetFilterMode
import com.example.ui.screens.filterInstalledAiApps
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave57FleetCalibrationAndShareDiagnosticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        clearTestPrefs()
    }

    @After
    fun tearDown() {
        clearTestPrefs()
    }

    private fun clearTestPrefs() {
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

    @Test
    fun fleetFilterUncalibrated_updatesCountAfterOneAppCalibrated() {
        val apps = AccessibilityController.createDefaultInstalledAiApps()
        assertEquals(10, filterInstalledAiApps(apps, "", FleetFilterMode.UNCALIBRATED).size)

        val chatGpt = apps.first { it.id == "app_chatgpt" }
        TeachModeRegistry.saveSignature(
            TeachModeRegistry.getSignatureForApp(chatGpt).copy(
                confidencePercent = 95,
                isUserCalibrated = true,
                lastVerifiedTimestamp = "Verified On Device"
            )
        )

        val remaining = filterInstalledAiApps(apps, "", FleetFilterMode.UNCALIBRATED)
        assertEquals(9, remaining.size)
        assertTrue(remaining.none { it.id == "app_chatgpt" })
    }

    @Test
    fun fleetTab_showsCalibrationCounterUncalibratedChipAndPerAppCalibrateCta() {
        val chatGpt = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_chatgpt" }
        TeachModeRegistry.saveSignature(
            TeachModeRegistry.getSignatureForApp(chatGpt).copy(
                confidencePercent = 95,
                isUserCalibrated = true,
                lastVerifiedTimestamp = "Verified On Device"
            )
        )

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

        composeRule.onNodeWithTag("fleet_calibration_progress_card")
            .assertIsDisplayed()
            .assertTextContains("1 / 10 calibrated", substring = true)

        composeRule.onNodeWithTag("fleet_filter_uncalibrated")
            .assertIsDisplayed()
            .assertTextContains("Uncalibrated (9)", substring = true)
            .performClick()

        composeRule.onNodeWithTag("fleet_reset_filters_inline_button").assertIsDisplayed()

        // Non-Kimi uncalibrated app card exposes its own one-tap Calibrate CTA selecting that app.
        composeRule.onNodeWithTag("fleet_search_input").performTextInput("claude")
        composeRule.onNodeWithTag("installed_ai_apps_fleet_list")
            .performScrollToKey("app_claude")
        composeRule.onNodeWithTag("calibrate_teach_button_app_claude")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertTrue("Expected Teach Mode callback to fire", teachOpened)
        assertEquals("app_claude", viewModel.uiState.value.selectedTeachAppId)
    }

    @Test
    fun persianRtlFleet_showsCalibrationCounterAndUncalibratedChip() {
        val viewModel = MainViewModel()

        composeRule.setContent {
            val liveState = viewModel.uiState.collectAsState().value
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                    CouncilFleetTab(
                        state = liveState,
                        viewModel = viewModel,
                        isPersian = true,
                        onOpenTeachModeTab = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("fleet_calibration_progress_card")
            .assertIsDisplayed()
            .assertTextContains("0 از 10 کالیبره‌شده", substring = true)

        composeRule.onNodeWithTag("fleet_filter_uncalibrated")
            .assertIsDisplayed()
            .assertTextContains("کالیبره‌نشده (10)", substring = true)

        composeRule.onNodeWithTag("fleet_search_input").performTextInput("chatgpt")
        composeRule.onNodeWithTag("installed_ai_apps_fleet_list")
            .performScrollToKey("app_chatgpt")
        composeRule.onNodeWithTag("calibrate_teach_button_app_chatgpt")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun persianRtlSettings_shareDiagnosticsLaunchesChooserWithSecretFreeReport() {
        DevenPersistenceManager.saveKimiUseInternationalDomain(true)
        val flushMs = 1_735_000_555_000L
        val snapshotMs = 1_735_000_666_000L

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                    DevenUnifiedSettingsDialog(
                        isPersian = true,
                        isDarkTheme = true,
                        isProMode = false,
                        aiResponseStyle = AiResponseStyle.BALANCED,
                        cloudSyncState = CloudSyncStateSnapshot(),
                        storageStats = LocalStorageStats(
                            chatThreadsCount = 1,
                            consoleMessagesCount = 2,
                            vaultNotesCount = 3,
                            projectsCount = 1,
                            totalTasksCount = 4,
                            recordedSkillsCount = 0,
                            pendingWritesCount = 0,
                            cacheSizeKb = 10
                        ),
                        persistenceHealth = PersistenceHealthSnapshot(
                            lastSuccessfulFlushAtMs = flushMs,
                            lastSuccessfulSnapshotPersistAtMs = snapshotMs,
                            pendingDebouncedWritesCount = 0
                        ),
                        onToggleTheme = {},
                        onToggleLanguage = {},
                        onToggleProMode = {},
                        onSelectAiResponseStyle = {},
                        onTriggerCloudSync = {},
                        onOpenCloudStatusCenter = {},
                        onFlushWrites = {},
                        onClearTempCache = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_share_diagnostics_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        val startedIntent = shadowOf(app).nextStartedActivity
        assertNotNull("Expected share chooser intent to be launched", startedIntent)
        assertEquals(Intent.ACTION_CHOOSER, startedIntent.action)
        val targetIntent = startedIntent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull("Expected wrapped ACTION_SEND intent", targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent!!.action)
        assertEquals("text/plain", targetIntent.type)
        val sharedText = targetIntent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(sharedText.contains("DEVEN Diagnostics"))
        assertTrue(sharedText.contains("locale=fa-IR (RTL)"))
        assertTrue(sharedText.contains("kimiDomain=kimi.ai"))
        assertTrue(sharedText.contains("calibratedSelectors=0/10"))
        assertTrue(sharedText.contains("lastFlushAtMs=$flushMs"))
        assertTrue(sharedText.contains("lastSnapshotPersistAtMs=$snapshotMs"))
        assertFalse(sharedText.contains("CI-PLACEHOLDER"))
        assertFalse(sharedText.contains("AIza"))
    }
}
