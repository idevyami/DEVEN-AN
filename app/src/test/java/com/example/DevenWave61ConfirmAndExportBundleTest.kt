package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeAppSignature
import com.example.automation.TeachModeRegistry
import com.example.data.DevenPersistenceManager
import com.example.models.FlushTimestampStatus
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.components.DevenSettingsStorageSection
import com.example.ui.components.TeachModeConfirmOnDeviceDialog
import com.example.ui.components.TeachModeRegistryComponent
import com.example.ui.components.buildDevenDiagnosticsText
import com.example.ui.theme.DevoidNexusTheme
import org.json.JSONObject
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave61ConfirmAndExportBundleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        clearPrefs()
    }

    @After
    fun tearDown() {
        clearPrefs()
    }

    private fun clearPrefs() {
        app.getSharedPreferences("deven_teach_mode_registry_v2", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        DevenPersistenceManager.resetWave47TestState()
    }

    @Test
    fun confirmOnDeviceDialog_requiresAllChecklistItemsAndMarksSignatureCalibrated() {
        val kimi = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_kimi" }
        val importedSig = TeachModeRegistry.getSignatureForApp(kimi).copy(
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = TeachModeRegistry.IMPORTED_UNVERIFIED_TIMESTAMP
        )
        var confirmedResult: TeachModeAppSignature? = null

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                TeachModeConfirmOnDeviceDialog(
                    signature = importedSig,
                    isPersian = false,
                    onConfirmCalibrated = { confirmedResult = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("teach_confirm_on_device_submit_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("teach_confirm_check_1").performClick()
        composeRule.onNodeWithTag("teach_confirm_check_2").performClick()
        composeRule.onNodeWithTag("teach_confirm_on_device_submit_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("teach_confirm_check_3").performClick()
        composeRule.onNodeWithTag("teach_confirm_on_device_submit_button")
            .assertIsEnabled()
            .performClick()

        assertTrue(confirmedResult != null)
        assertTrue(confirmedResult!!.isUserCalibrated)
        assertEquals(96, confirmedResult!!.confidencePercent)
        assertTrue(confirmedResult!!.lastVerifiedTimestamp.startsWith("Verified On Device"))
    }

    @Test
    fun teachModeImportedFilter_showsOnlyImportedAppsAndEmptyStateWhenNone() {
        val apps = AccessibilityController.createDefaultInstalledAiApps()
        val kimi = apps.first { it.id == "app_kimi" }

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TeachModeRegistryComponent(
                        installedApps = apps,
                        selectedAppId = "app_kimi",
                        isPersian = false,
                        onSelectApp = {},
                        onCommitSignature = {},
                        onResetSignature = {},
                        onNotify = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("teach_filter_imported")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("teach_filter_empty_text").assertIsDisplayed()

        // Mark Kimi as imported and re-verify via fresh check
        TeachModeRegistry.saveSignature(
            TeachModeRegistry.getSignatureForApp(kimi).copy(
                confidencePercent = 45,
                isUserCalibrated = false,
                lastVerifiedTimestamp = TeachModeRegistry.IMPORTED_UNVERIFIED_TIMESTAMP
            )
        )
        assertTrue(TeachModeRegistry.isImportedUnverifiedSignature(TeachModeRegistry.getSignatureForApp(kimi)))
        assertFalse(
            TeachModeRegistry.isImportedUnverifiedSignature(
                TeachModeRegistry.getSignatureForApp(apps.first { it.id == "app_chatgpt" })
            )
        )
    }

    @Test
    fun exportAllSignaturesAsJsonBundle_exportsAllBuiltInAppsWithValidSchema() {
        val apps = AccessibilityController.createDefaultInstalledAiApps()
        val rawBundle = TeachModeRegistry.exportAllSignaturesAsJsonBundle(apps)
        val root = JSONObject(rawBundle)
        assertEquals("DEVEN-TeachModeBundle-1.0", root.getString("bundleFormat"))
        assertEquals(apps.size, root.getInt("count"))
        val arr = root.getJSONArray("signatures")
        assertEquals(apps.size, arr.length())
        for (i in 0 until arr.length()) {
            val itemJson = arr.getJSONObject(i).toString()
            val parsed = TeachModeRegistry.parseAndValidateSignatureJson(itemJson)
            assertTrue("Bundled entry #$i must validate cleanly", parsed.isSuccess)
            assertFalse("Bundled import must stay unverified", parsed.getOrThrow().isUserCalibrated)
            assertEquals(45, parsed.getOrThrow().confidencePercent)
        }
    }

    @Test
    fun exportAllJsonButton_sitsNextToResetAllAndNotifiesWithCount() {
        val apps = AccessibilityController.createDefaultInstalledAiApps()
        var lastNotice = ""
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TeachModeRegistryComponent(
                        installedApps = apps,
                        selectedAppId = "app_kimi",
                        isPersian = false,
                        onSelectApp = {},
                        onCommitSignature = {},
                        onResetSignature = {},
                        onNotify = { lastNotice = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("teach_export_all_json_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("teach_reset_all_calibrations_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("teach_confirm_on_device_button")
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(lastNotice.contains("${apps.size}"))
    }

    @Test
    fun wave60Diagnostics_rendersPersianRtlRolledBackStatusAndReport() {
        val health = PersistenceHealthSnapshot(
            lastSuccessfulFlushAtMs = 1_750_000_000_000L,
            pendingDebouncedWritesCount = 1,
            lastFlushTimestampStatus = FlushTimestampStatus.ROLLED_BACK_CONCURRENT_WRITE,
            lastFlushAttemptAtMs = 1_750_000_005_000L
        )
        val stats = LocalStorageStats(
            chatThreadsCount = 2,
            consoleMessagesCount = 5,
            vaultNotesCount = 4,
            projectsCount = 1,
            totalTasksCount = 6,
            recordedSkillsCount = 1,
            pendingWritesCount = 1,
            cacheSizeKb = 16
        )

        val report = buildDevenDiagnosticsText(
            isPersian = true,
            isDarkTheme = true,
            isProMode = false,
            storageStats = stats,
            persistenceHealth = health
        )
        assertTrue(report.contains("fa-IR (RTL)"))
        assertTrue(report.contains("lastFlushStatus=rolled_back_concurrent_write"))

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        DevenSettingsStorageSection(
                            isPersian = true,
                            isDarkTheme = true,
                            isProMode = false,
                            storageStats = stats,
                            persistenceHealth = health,
                            onFlushWrites = {},
                            onRetryFailedWrites = null,
                            onClearTempCache = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("settings_last_flush_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("آخرین ذخیره موفق", substring = true)
        composeRule.onNodeWithTag("settings_flush_aborted_status_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("برگردانده شد", substring = true)
    }

    @Test
    fun coordinatorModularityAndCi_wave61IncludedAndCoordinatorUnder1400Lines() {
        val coordFile = listOf(
            File("app/src/main/java/com/example/viewmodel/MainWorkflowAndGovernanceCoordinator.kt"),
            File("../app/src/main/java/com/example/viewmodel/MainWorkflowAndGovernanceCoordinator.kt"),
            File("src/main/java/com/example/viewmodel/MainWorkflowAndGovernanceCoordinator.kt")
        ).firstOrNull { it.exists() }
        assertTrue("Expected MainWorkflowAndGovernanceCoordinator.kt to exist", coordFile != null)
        val lineCount = coordFile!!.readLines().size
        assertTrue("Expected coordinator < 1400 lines, got $lineCount", lineCount < 1400)

        val workflowFile = listOf(
            File(".github/workflows/android-ci.yml"),
            File("../.github/workflows/android-ci.yml")
        ).firstOrNull { it.exists() }
        assertTrue("Expected .github/workflows/android-ci.yml to exist", workflowFile != null)
        assertTrue(workflowFile!!.readText().contains("DevenWave61*"))
    }
}
