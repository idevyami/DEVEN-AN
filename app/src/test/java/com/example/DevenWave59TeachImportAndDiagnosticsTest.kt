package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeRegistry
import com.example.data.DevenPersistenceManager
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.components.TeachModeImportJsonDialog
import com.example.ui.components.TeachModeRegistryComponent
import com.example.ui.components.buildDevenDiagnosticsText
import com.example.ui.components.sanitizeDiagnosticKeyName
import com.example.ui.theme.DevoidNexusTheme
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
class DevenWave59TeachImportAndDiagnosticsTest {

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
        app.getSharedPreferences("deven_app_settings_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        DevenPersistenceManager.resetWave47TestState()
    }

    @Test
    fun exportAndImportJson_roundTripsSelectorsWhileEnforcingUnverifiedTrustState() {
        val kimi = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_kimi" }
        val calibrated = TeachModeRegistry.getSignatureForApp(kimi).copy(
            primaryInputSelector = "com.moonshot.kimichat:id/custom_prompt_box",
            primarySendSelector = "com.moonshot.kimichat:id/custom_send_btn",
            confidencePercent = 98,
            isUserCalibrated = true,
            lastVerifiedTimestamp = "Verified On Device"
        )
        val exported = TeachModeRegistry.exportSignatureAsJson(calibrated)

        val imported = TeachModeRegistry.parseAndValidateSignatureJson(exported, expectedAppId = "app_kimi")
            .getOrThrow()

        assertEquals("com.moonshot.kimichat:id/custom_prompt_box", imported.primaryInputSelector)
        assertEquals("com.moonshot.kimichat:id/custom_send_btn", imported.primarySendSelector)
        assertEquals(45, imported.confidencePercent)
        assertFalse("Imported signature must stay uncalibrated until confirmed on device", imported.isUserCalibrated)
        assertEquals(TeachModeRegistry.IMPORTED_UNVERIFIED_TIMESTAMP, imported.lastVerifiedTimestamp)

        // Saving and reloading must preserve isUserCalibrated = false!
        TeachModeRegistry.saveSignature(imported)
        val reloaded = TeachModeRegistry.getSignatureForApp(kimi)
        assertFalse("Reloaded imported signature must remain uncalibrated", reloaded.isUserCalibrated)
        assertEquals(45, reloaded.confidencePercent)
        assertEquals("com.moonshot.kimichat:id/custom_prompt_box", reloaded.primaryInputSelector)
    }

    @Test
    fun parseAndValidateSignatureJson_rejectsMalformedMismatchAndOversizedPayloads() {
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson("").isFailure)
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson("{not json").isFailure)
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"app_kimi","packageName":"com.moonshot.kimichat"}"""
            ).isFailure
        )
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"}}""",
                expectedAppId = "app_chatgpt"
            ).isFailure
        )
        val oversized = """{"appId":"app_kimi","packageName":"x","inputMapping":{"primaryViewId":"${"a".repeat(65_000)}"}}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(oversized).isFailure)
    }

    @Test
    fun importJsonDialog_showsValidationErrorForMalformedPayload() {
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                TeachModeImportJsonDialog(
                    selectedAppId = "app_kimi",
                    selectedAppName = "Kimi",
                    isPersian = false,
                    onImportValidatedSignature = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("teach_import_json_input").performTextInput("{bad")
        composeRule.onNodeWithTag("teach_import_validate_button").performClick()
        composeRule.onNodeWithTag("teach_import_error_card").assertIsDisplayed()
    }

    @Test
    fun importJsonDialog_validatesPreviewsAndImportsAsUnverified() {
        val kimi = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_kimi" }
        val exported = TeachModeRegistry.exportSignatureAsJson(
            TeachModeRegistry.getSignatureForApp(kimi).copy(
                primaryInputSelector = "com.moonshot.kimichat:id/preview_input",
                confidencePercent = 99,
                isUserCalibrated = true
            )
        )
        var importedCaptured: com.example.automation.TeachModeAppSignature? = null

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                TeachModeImportJsonDialog(
                    selectedAppId = "app_kimi",
                    selectedAppName = "Kimi",
                    isPersian = false,
                    onImportValidatedSignature = { importedCaptured = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("teach_import_json_input").performTextInput(exported)
        composeRule.onNodeWithTag("teach_import_validate_button").performClick()
        composeRule.onNodeWithTag("teach_import_preview_card")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("UNVERIFIED (45%)", substring = true)
        composeRule.onNodeWithTag("teach_import_confirm_button")
            .performScrollTo()
            .performClick()

        assertTrue(importedCaptured != null)
        assertFalse(importedCaptured!!.isUserCalibrated)
        assertEquals(45, importedCaptured!!.confidencePercent)
        assertEquals("com.moonshot.kimichat:id/preview_input", importedCaptured!!.primaryInputSelector)
    }

    @Test
    fun resetAllCalibrations_promptsConfirmationAndClearsAllOverrides() {
        val apps = AccessibilityController.createDefaultInstalledAiApps()
        val kimi = apps.first { it.id == "app_kimi" }
        val chatGpt = apps.first { it.id == "app_chatgpt" }
        TeachModeRegistry.saveSignature(
            TeachModeRegistry.getSignatureForApp(kimi).copy(confidencePercent = 96, isUserCalibrated = true)
        )
        TeachModeRegistry.saveSignature(
            TeachModeRegistry.getSignatureForApp(chatGpt).copy(confidencePercent = 95, isUserCalibrated = true)
        )

        val appsState = mutableStateOf(apps)
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TeachModeRegistryComponent(
                        installedApps = appsState.value,
                        selectedAppId = "app_kimi",
                        isPersian = false,
                        onSelectApp = {},
                        onCommitSignature = {},
                        onResetSignature = {},
                        onResetAllSignatures = {
                            TeachModeRegistry.resetAllSignaturesToDefault()
                            appsState.value = AccessibilityController.createDefaultInstalledAiApps()
                        },
                        onNotify = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("teach_reset_all_calibrations_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("teach_reset_all_confirm_button")
            .assertIsDisplayed()
            .performClick()

        assertFalse(TeachModeRegistry.getSignatureForApp(kimi).isUserCalibrated)
        assertFalse(TeachModeRegistry.getSignatureForApp(chatGpt).isUserCalibrated)
        assertEquals(45, TeachModeRegistry.getSignatureForApp(kimi).confidencePercent)
        assertEquals(45, TeachModeRegistry.getSignatureForApp(chatGpt).confidencePercent)
    }

    @Test
    fun diagnosticsReport_includesSanitizedFailedKeyNamesWithoutPathsOrSecrets() {
        assertEquals("vault_notes.json", sanitizeDiagnosticKeyName("/data/user/0/pkg/vault_notes.json"))
        assertEquals("key_with_spaces", sanitizeDiagnosticKeyName("key with spaces!"))

        val report = buildDevenDiagnosticsText(
            isPersian = false,
            isDarkTheme = true,
            isProMode = false,
            storageStats = LocalStorageStats(
                chatThreadsCount = 0,
                consoleMessagesCount = 0,
                vaultNotesCount = 0,
                projectsCount = 0,
                totalTasksCount = 0,
                recordedSkillsCount = 0,
                pendingWritesCount = 1,
                cacheSizeKb = 4
            ),
            persistenceHealth = PersistenceHealthSnapshot(
                failedKeys = listOf(
                    "/data/user/0/com.example/files/vault_notes.json",
                    "runtime snapshot?token=secret",
                    "k3",
                    "k4",
                    "k5",
                    "k6_overflow"
                )
            )
        )

        assertTrue(report.contains("failedKeys=6"))
        assertTrue(report.contains("failedKeyNames="))
        assertTrue(report.contains("vault_notes.json"))
        assertFalse("Must strip directory paths", report.contains("/data/user/0"))
        assertFalse("Must cap failedKeyNames list at 5", report.contains("k6_overflow"))
    }
}
