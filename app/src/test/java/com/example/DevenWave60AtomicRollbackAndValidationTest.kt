package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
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
import com.example.models.FlushTimestampStatus
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.components.DevenSettingsStorageSection
import com.example.ui.components.TeachModeImportJsonDialog
import com.example.ui.components.buildDevenDiagnosticsText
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave60AtomicRollbackAndValidationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        clearAllState()
    }

    @After
    fun tearDown() {
        clearAllState()
    }

    private fun clearAllState() {
        TeachModeRegistry.resetAllCommitOverrideForTest = null
        DevenPersistenceManager.beforeFlushTimestampDecisionForTest = null
        DevenPersistenceManager.beforeFlushTimestampPersistForTest = null
        DevenPersistenceManager.afterFlushTimestampCommitForTest = null
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
        app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        app.getSharedPreferences("deven_teach_mode_registry_v2", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun enqueueBeforeTimestampCommit_abortsPersistAndMarksAbortedStatus() {
        var hookFired = false
        var lateWriteExecuted = false

        DevenPersistenceManager.enqueuePendingWriteForTest("w60_init_pre_commit") {}
        DevenPersistenceManager.beforeFlushTimestampPersistForTest = {
            if (!hookFired) {
                hookFired = true
                DevenPersistenceManager.enqueuePendingWriteForTest("w60_late_pre_commit") {
                    lateWriteExecuted = true
                }
            }
        }

        val firstOutcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(hookFired)
        assertFalse(firstOutcome.isFullSuccess)
        assertFalse(firstOutcome.timestampPersisted)
        assertTrue(firstOutcome.remainingPendingCount >= 1)
        assertFalse(lateWriteExecuted)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertEquals(0L, DevenPersistenceManager.loadLastSuccessfulFlushAtMs())
        assertEquals(
            FlushTimestampStatus.ABORTED_CONCURRENT_WRITE,
            DevenPersistenceManager.lastFlushTimestampStatus
        )

        DevenPersistenceManager.beforeFlushTimestampPersistForTest = null
        val secondOutcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(lateWriteExecuted)
        assertTrue(secondOutcome.isFullSuccess)
        assertTrue(secondOutcome.timestampPersisted)
        assertEquals(0, secondOutcome.remainingPendingCount)
        assertEquals(
            FlushTimestampStatus.CONFIRMED,
            DevenPersistenceManager.lastFlushTimestampStatus
        )
        assertEquals(
            DevenPersistenceManager.lastSuccessfulFlushAtMs,
            DevenPersistenceManager.loadLastSuccessfulFlushAtMs()
        )
    }

    @Test
    fun enqueueDuringTimestampCommit_rollsBackDiskToZeroAndMarksRolledBackStatus() {
        var hookFired = false
        var lateWriteExecuted = false

        DevenPersistenceManager.enqueuePendingWriteForTest("w60_init_during_commit") {}
        DevenPersistenceManager.afterFlushTimestampCommitForTest = {
            if (!hookFired) {
                hookFired = true
                DevenPersistenceManager.enqueuePendingWriteForTest("w60_late_during_commit") {
                    lateWriteExecuted = true
                }
            }
        }

        val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(hookFired)
        assertFalse("Concurrent write during commit must prevent full success", outcome.isFullSuccess)
        assertFalse(outcome.timestampPersisted)
        assertTrue(outcome.remainingPendingCount >= 1)
        assertFalse(lateWriteExecuted)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertEquals(
            "Disk timestamp must roll back to 0 when a write lands during commit",
            0L,
            DevenPersistenceManager.loadLastSuccessfulFlushAtMs()
        )
        assertEquals(
            FlushTimestampStatus.ROLLED_BACK_CONCURRENT_WRITE,
            DevenPersistenceManager.lastFlushTimestampStatus
        )
    }

    @Test
    fun enqueueDuringTimestampCommit_preservesPreviousNonZeroFlushTimestamp() {
        DevenPersistenceManager.enqueuePendingWriteForTest("w60_wave1") {}
        val wave1Outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(wave1Outcome.isFullSuccess)
        val wave1MemoryTs = DevenPersistenceManager.lastSuccessfulFlushAtMs
        val wave1DiskTs = DevenPersistenceManager.loadLastSuccessfulFlushAtMs()
        assertTrue(wave1MemoryTs > 0L)
        assertEquals(wave1MemoryTs, wave1DiskTs)

        Thread.sleep(5L)

        var hookFired = false
        DevenPersistenceManager.enqueuePendingWriteForTest("w60_wave2") {}
        DevenPersistenceManager.afterFlushTimestampCommitForTest = {
            if (!hookFired) {
                hookFired = true
                DevenPersistenceManager.enqueuePendingWriteForTest("w60_wave2_race") {}
            }
        }

        val wave2Outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(hookFired)
        assertFalse(wave2Outcome.isFullSuccess)
        assertFalse(wave2Outcome.timestampPersisted)
        assertTrue(wave2Outcome.remainingPendingCount >= 1)
        assertEquals(wave1MemoryTs, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertEquals(wave1DiskTs, DevenPersistenceManager.loadLastSuccessfulFlushAtMs())
        assertEquals(
            FlushTimestampStatus.ROLLED_BACK_CONCURRENT_WRITE,
            DevenPersistenceManager.lastFlushTimestampStatus
        )
    }

    @Test
    fun settingsDiagnosticsCard_showsAbortedFlushStatusAndIncludesTokenInReport() {
        val health = PersistenceHealthSnapshot(
            lastSuccessfulFlushAtMs = 1_750_000_000_000L,
            pendingDebouncedWritesCount = 1,
            lastFlushTimestampStatus = FlushTimestampStatus.ROLLED_BACK_CONCURRENT_WRITE,
            lastFlushAttemptAtMs = 1_750_000_005_000L
        )
        val stats = LocalStorageStats(
            chatThreadsCount = 1,
            consoleMessagesCount = 2,
            vaultNotesCount = 3,
            projectsCount = 1,
            totalTasksCount = 4,
            recordedSkillsCount = 0,
            pendingWritesCount = 1,
            cacheSizeKb = 12
        )

        val report = buildDevenDiagnosticsText(
            isPersian = false,
            isDarkTheme = true,
            isProMode = false,
            storageStats = stats,
            persistenceHealth = health
        )
        assertTrue(report.contains("lastFlushStatus=rolled_back_concurrent_write"))

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Column {
                    DevenSettingsStorageSection(
                        isPersian = false,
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

        composeRule.onNodeWithTag("settings_flush_aborted_status_text")
            .assertIsDisplayed()
            .assertTextContains("rolled back", substring = true)
    }

    @Test
    fun parseAndValidateSignatureJson_rejectsSpoofedPackageNameEvenWhenAppIdMatches() {
        val spoofedBuiltInJson =
            """{"appId":"app_kimi","packageName":"com.evil.fakekimi","inputMapping":{"primaryViewId":"id/input"}}"""
        val builtInResult = TeachModeRegistry.parseAndValidateSignatureJson(
            rawJson = spoofedBuiltInJson,
            expectedAppId = "app_kimi"
        )
        assertTrue("Built-in packageName mismatch must fail", builtInResult.isFailure)
        assertTrue(builtInResult.exceptionOrNull()?.message.orEmpty().contains("packageName mismatch"))

        val spoofedCustomJson =
            """{"appId":"app_custom_x","packageName":"com.evil.clone","inputMapping":{"primaryViewId":"id/input"}}"""
        val customResult = TeachModeRegistry.parseAndValidateSignatureJson(
            rawJson = spoofedCustomJson,
            expectedAppId = "app_custom_x",
            expectedPackageName = "com.legit.custom"
        )
        assertTrue("Explicit expectedPackageName mismatch must fail", customResult.isFailure)
        assertTrue(customResult.exceptionOrNull()?.message.orEmpty().contains("packageName mismatch"))

        val validCustomJson =
            """{"appId":"app_custom_x","packageName":"com.legit.custom","inputMapping":{"primaryViewId":"id/input"}}"""
        val validCustomResult = TeachModeRegistry.parseAndValidateSignatureJson(
            rawJson = validCustomJson,
            expectedAppId = "app_custom_x",
            expectedPackageName = "com.legit.custom"
        )
        assertTrue(validCustomResult.isSuccess)
    }

    @Test
    fun importJsonDialog_rejectsMismatchedPackageNameAndShowsErrorCard() {
        val spoofedJson =
            """{"appId":"app_kimi","packageName":"com.spoofed.kimi","inputMapping":{"primaryViewId":"id/in"}}"""
        var imported = false
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                TeachModeImportJsonDialog(
                    selectedAppId = "app_kimi",
                    selectedAppName = "Kimi",
                    selectedPackageName = "com.moonshot.kimichat",
                    isPersian = false,
                    onImportValidatedSignature = { imported = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("teach_import_json_input").performTextInput(spoofedJson)
        composeRule.onNodeWithTag("teach_import_validate_button").performClick()
        composeRule.onNodeWithTag("teach_import_error_card").assertIsDisplayed()
        assertFalse(imported)
    }

    @Test
    fun importJsonDialog_validPayloadDisplaysPackageMatchedVerificationRow() {
        val validJson =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"}}"""
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                TeachModeImportJsonDialog(
                    selectedAppId = "app_kimi",
                    selectedAppName = "Kimi",
                    selectedPackageName = "com.moonshot.kimichat",
                    isPersian = false,
                    onImportValidatedSignature = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("teach_import_json_input").performTextInput(validJson)
        composeRule.onNodeWithTag("teach_import_validate_button").performClick()
        composeRule.onNodeWithTag("teach_import_preview_card")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Package matched: com.moonshot.kimichat", substring = true)
            .assertTextContains("UNVERIFIED (45%)", substring = true)
    }

    @Test
    fun resetAllSignaturesCommitFailure_returnsMinusOneAndPreservesUiCalibrations() {
        val vm = MainViewModel()
        val apps = AccessibilityController.createDefaultInstalledAiApps()
        val kimi = apps.first { it.id == "app_kimi" }
        val calibrated = TeachModeRegistry.getSignatureForApp(kimi).copy(
            confidencePercent = 96,
            isUserCalibrated = true
        )
        vm.commitTeachModeRegistrySignature(calibrated)
        val beforeKimi = vm.uiState.value.installedAiApps.first { it.id == "app_kimi" }
        assertTrue(beforeKimi.teachModeVerified)

        TeachModeRegistry.resetAllCommitOverrideForTest = { false }
        assertEquals(-1, TeachModeRegistry.resetAllSignaturesToDefault())
        vm.resetAllTeachModeRegistrySignatures()

        val afterKimi = vm.uiState.value.installedAiApps.first { it.id == "app_kimi" }
        assertTrue(
            "UI must keep calibrated status when reset-all commit fails",
            afterKimi.teachModeVerified
        )
        assertTrue(
            "Persisted calibration must remain intact when commit fails",
            TeachModeRegistry.getSignatureForApp(kimi).isUserCalibrated
        )
        assertTrue(
            vm.uiState.value.lastStatusBanner.contains("Failed to persist reset-all", ignoreCase = true) ||
                vm.uiState.value.lastStatusBanner.contains("ثبت نشد")
        )

        TeachModeRegistry.resetAllCommitOverrideForTest = null
        assertEquals(1, TeachModeRegistry.resetAllSignaturesToDefault())
        assertEquals(0, TeachModeRegistry.resetAllSignaturesToDefault())
    }

    @Test
    fun ciWorkflow_runsWave60AndRetriesInstrumentedTestsWithDualAttemptLogs() {
        val workflowFile = listOf(
            File(".github/workflows/android-ci.yml"),
            File("../.github/workflows/android-ci.yml")
        ).firstOrNull { it.exists() }
        assertTrue("Expected .github/workflows/android-ci.yml to exist", workflowFile != null)
        val content = workflowFile!!.readText()
        assertTrue(content.contains("DevenWave60*"))
        assertTrue(
            content.contains("script: bash .github/scripts/run-instrumented-tests.sh com.example.DevenFilesystemDurabilityInstrumentedTest")
        )
        assertFalse(
            "Inline multiline loop must not be passed to android-emulator-runner /bin/sh",
            content.contains("for ATTEMPT in 1 2; do")
        )
        assertTrue(content.contains("ci-androidtest-artifacts/"))
        assertTrue(content.contains("app/build/outputs/androidTest-results/connected/"))
        assertTrue(content.contains("connected-androidtest-attempt-*.log"))
        assertTrue(content.contains("emulator-logcat-attempt-*.txt"))

        val scriptFile = listOf(
            File(".github/scripts/run-instrumented-tests.sh"),
            File("../.github/scripts/run-instrumented-tests.sh")
        ).firstOrNull { it.exists() }
        assertTrue("Expected .github/scripts/run-instrumented-tests.sh to exist", scriptFile != null)
        val script = scriptFile!!.readText()
        assertTrue(script.startsWith("#!/usr/bin/env bash"))
        assertTrue(script.contains("set -uo pipefail"))
        assertTrue(script.contains("sys.boot_completed"))
        assertTrue(script.contains("for ATTEMPT in 1 2; do"))
        assertTrue(script.contains("PIPESTATUS[0]"))
        assertTrue(script.contains("rm -rf \"\$RESULTS_DIR\" \"\$REPORTS_DIR\""))
        assertTrue(script.contains("python3 is required for strict connected androidTest XML verification."))
        assertFalse(script.contains("skipping XML test count inspection"))
        assertTrue(script.contains("ci-androidtest-artifacts"))
        assertTrue(script.contains("FAILED TEST CASES:"))
        assertTrue(script.contains("VERIFY_EXIT\" -eq 2"))
        assertTrue(script.contains("connected-androidtest-attempt-\${ATTEMPT}.log"))
        assertTrue(script.contains("emulator-logcat-attempt-\${ATTEMPT}.txt"))
        assertTrue(script.contains("exit \"\$STATUS\""))
    }

    @Test
    fun rollbackCommitFailure_reportsRollbackFailedInsteadOfRolledBack() {
        var hookFired = false
        var reportedErrorKey: String? = null
        val previousCallback = DevenPersistenceManager.onPersistenceError
        DevenPersistenceManager.onPersistenceError = { key -> reportedErrorKey = key }
        try {
            DevenPersistenceManager.enqueuePendingWriteForTest("w60_rb_fail") {}
            DevenPersistenceManager.afterFlushTimestampCommitForTest = {
                if (!hookFired) {
                    hookFired = true
                    DevenPersistenceManager.enqueuePendingWriteForTest("w60_rb_race") {}
                }
            }
            DevenPersistenceManager.flushRollbackCommitOverrideForTest = { false }

            val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
            assertTrue(hookFired)
            assertFalse(outcome.isFullSuccess)
            assertFalse(outcome.timestampPersisted)
            assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
            assertEquals(FlushTimestampStatus.ROLLBACK_FAILED, DevenPersistenceManager.lastFlushTimestampStatus)
            assertEquals("last_flush_timestamp_rollback", reportedErrorKey)
        } finally {
            DevenPersistenceManager.onPersistenceError = previousCallback
            DevenPersistenceManager.flushRollbackCommitOverrideForTest = null
        }
    }

    @Test
    fun saveLastSuccessfulFlushAtMs_returnsFalseAndReportsErrorWhenCommitFails() {
        var reportedErrorKey: String? = null
        val previousCallback = DevenPersistenceManager.onPersistenceError
        DevenPersistenceManager.onPersistenceError = { key -> reportedErrorKey = key }
        try {
            DevenPersistenceManager.flushTimestampCommitOverrideForTest = { false }
            val ok = DevenPersistenceManager.saveLastSuccessfulFlushAtMs(1_850_000_000_000L)
            assertFalse("saveLastSuccessfulFlushAtMs must return false on failed commit", ok)
            assertEquals("last_flush_timestamp", reportedErrorKey)

            DevenPersistenceManager.flushTimestampCommitOverrideForTest = null
            assertTrue(DevenPersistenceManager.saveLastSuccessfulFlushAtMs(1_850_000_000_000L))
        } finally {
            DevenPersistenceManager.onPersistenceError = previousCallback
            DevenPersistenceManager.flushTimestampCommitOverrideForTest = null
        }
    }

    @Test
    fun parseAndValidateSignatureJson_strictlyRejectsMalformedArraysOversizedListsAndInvalidStrategies() {
        // Non-array where array is expected
        val badArrayType =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in","fallbackViewIds":"not_an_array"}}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(badArrayType).isFailure)

        // Non-string element inside array
        val badArrayElement =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in","fallbackViewIds":["id/a",42]}}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(badArrayElement).isFailure)

        // Oversized array (> 16 items) must fail instead of truncating silently
        val seventeenItems = (1..17).joinToString(",") { "\"id/f$it\"" }
        val oversizedArray =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in","fallbackViewIds":[$seventeenItems]}}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(oversizedArray).isFailure)

        // Invalid injectionStrategy must fail instead of defaulting
        val badInjection =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in","injectionStrategy":"MAGIC_TELEPATHY"}}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(badInjection).isFailure)

        // Invalid anchorStrategy must fail instead of defaulting
        val badAnchor =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"},"sendButtonMapping":{"anchorStrategy":"UNKNOWN_ANCHOR"}}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(badAnchor).isFailure)

        // Non-object mapping field must fail
        val badMappingObj =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":"bad"}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(badMappingObj).isFailure)

        // Out-of-range delay must fail
        val badDelay =
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"},"sendButtonMapping":{"preSendDelayMs":99999}}"""
        assertTrue(TeachModeRegistry.parseAndValidateSignatureJson(badDelay).isFailure)
    }
}
