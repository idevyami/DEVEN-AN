package com.example

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeRegistry
import com.example.cloud.CloudSyncStateSnapshot
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.models.AiResponseStyle
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.components.DevenUnifiedSettingsDialog
import com.example.ui.components.TeachModeRegistryComponent
import com.example.ui.screens.CouncilFleetTab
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave56HonestSelectorsAndDiagnosticsTest {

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
    fun allTenBuiltInApps_defaultToUnverifiedEstimate45Confidence() {
        val builtInApps = AccessibilityController.createDefaultInstalledAiApps()
        assertEquals("Expected 10 built-in AI apps", 10, builtInApps.size)

        builtInApps.forEach { profile ->
            val signature = TeachModeRegistry.getSignatureForApp(profile)
            assertEquals("Expected honest 45% profile confidence for ${profile.id}", 45, profile.selectorConfidence)
            assertEquals("Expected honest 45% signature confidence for ${profile.id}", 45, signature.confidencePercent)
            assertFalse("Expected uncalibrated default for ${profile.id}", signature.isUserCalibrated)
            assertEquals(
                "Expected Unverified Estimate timestamp for ${profile.id}",
                "Unverified Estimate",
                signature.lastVerifiedTimestamp
            )
        }
    }

    @Test
    fun teachMode_showsResetKimiCalibrationAndRevertsToUnverifiedEstimate() {
        val kimiDefault = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_kimi" }
        val calibratedKimi = TeachModeRegistry.getSignatureForApp(kimiDefault).copy(
            primaryInputSelector = "com.moonshot.kimichat:id/verified_input",
            confidencePercent = 96,
            isUserCalibrated = true,
            lastVerifiedTimestamp = "Verified On Device"
        )
        TeachModeRegistry.saveSignature(calibratedKimi)

        val appsState = mutableStateOf(
            listOf(kimiDefault.copy(selectorConfidence = 96))
        )

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TeachModeRegistryComponent(
                        installedApps = appsState.value,
                        selectedAppId = "app_kimi",
                        isPersian = false,
                        onSelectApp = {},
                        onCommitSignature = {},
                        onResetSignature = { appId ->
                            TeachModeRegistry.resetSignatureToDefault(appId)
                            appsState.value = listOf(kimiDefault)
                        },
                        onNotify = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("teach_reset_calibration_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Reset Kimi Calibration", substring = true)
            .performClick()

        val reverted = TeachModeRegistry.getSignatureForApp(kimiDefault)
        assertFalse(reverted.isUserCalibrated)
        assertEquals(45, reverted.confidencePercent)
        assertEquals("Unverified Estimate", reverted.lastVerifiedTimestamp)
    }

    @Test
    fun persistenceTimestamps_persistLocallyAcrossViewModelRestart() {
        UnifiedAgentRuntime.clearForTest()
        DevenPersistenceManager.resetWave47TestState()
        assertEquals(0L, UnifiedAgentRuntime.lastSuccessfulSnapshotPersistAtMs)

        val expectedFlushMs = 1_735_000_111_000L
        val expectedSnapshotMs = 1_735_000_222_000L

        DevenPersistenceManager.saveLastSuccessfulFlushAtMs(expectedFlushMs)
        DevenPersistenceManager.saveLastSuccessfulSnapshotPersistAtMs(expectedSnapshotMs)

        // Fresh ViewModel simulates a cold restart reading persisted timestamps from disk.
        val restartedViewModel = MainViewModel()
        val snapshot = restartedViewModel.getPersistenceHealthSnapshot()

        assertEquals(expectedFlushMs, snapshot.lastSuccessfulFlushAtMs)
        assertEquals(expectedSnapshotMs, snapshot.lastSuccessfulSnapshotPersistAtMs)
    }

    @Test
    fun persianRtlFleet_showsUnverifiedBadgesForKimiAndChatGpt() {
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

        composeRule.onNodeWithTag("fleet_search_input").performTextInput("chatgpt")
        composeRule.onNodeWithTag("installed_ai_apps_fleet_list")
            .performScrollToKey("app_chatgpt")
        composeRule.onNodeWithTag("unverified_selector_badge_app_chatgpt")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("تأییدنشده", substring = true)

        composeRule.onNodeWithTag("fleet_search_input").performTextClearance()
        composeRule.onNodeWithTag("fleet_search_input").performTextInput("kimi")
        composeRule.onNodeWithTag("installed_ai_apps_fleet_list")
            .performScrollToKey("app_kimi")
        composeRule.onNodeWithTag("unverified_selector_badge_app_kimi")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("تأییدنشده", substring = true)
    }

    @Test
    fun persianRtlSettings_displaysTimestampsAndCopiesSecretFreeDiagnostics() {
        DevenPersistenceManager.saveKimiUseInternationalDomain(true)
        val flushMs = 1_735_000_333_000L
        val snapshotMs = 1_735_000_444_000L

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
                            cacheSizeKb = 12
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

        composeRule.onNodeWithTag("settings_last_flush_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("آخرین ذخیره موفق:", substring = true)

        composeRule.onNodeWithTag("settings_last_snapshot_persist_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("آخرین اسنپ‌شات ران‌تایم:", substring = true)

        composeRule.onNodeWithTag("settings_copy_diagnostics_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("settings_copy_diagnostics_button")
            .assertTextContains("کپی شد", substring = true)

        val clipboard = app.getSystemService(ClipboardManager::class.java)
        val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
        assertNotNull("Expected diagnostics text on clipboard", clipText)
        assertTrue(clipText!!.contains("DEVEN Diagnostics"))
        assertTrue(clipText.contains("locale=fa-IR (RTL)"))
        assertTrue(clipText.contains("kimiDomain=kimi.ai"))
        assertTrue(clipText.contains("calibratedSelectors=0/10"))
        assertTrue(clipText.contains("lastFlushAtMs=$flushMs"))
        assertTrue(clipText.contains("lastSnapshotPersistAtMs=$snapshotMs"))
        assertFalse("Diagnostics must not contain placeholder or secret API keys", clipText.contains("CI-PLACEHOLDER"))
        assertFalse("Diagnostics must not contain google-services keys", clipText.contains("AIza"))
    }
}
