package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeRegistry
import com.example.data.DevenPersistenceManager
import com.example.models.FlushTimestampStatus
import com.example.models.LocalStorageStats
import com.example.ui.components.DevenSettingsStorageSection
import com.example.ui.components.buildDevenDiagnosticsText
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.formatPersistenceKeyLabel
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
class DevenWave64ValidationAndHealthHardeningTest {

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
        com.example.core.UnifiedAgentRuntime.clearForTest()
        DevenPersistenceManager.beforeFlushTimestampDecisionForTest = null
        DevenPersistenceManager.beforeFlushTimestampPersistForTest = null
        DevenPersistenceManager.afterFlushTimestampCommitForTest = null
        DevenPersistenceManager.flushTimestampCommitOverrideForTest = null
        DevenPersistenceManager.flushRollbackCommitOverrideForTest = null
        DevenPersistenceManager.onPersistenceError = null
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
        app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun readLongInRange_rejectsFloatingPointNumbersAndAcceptsExactIntegers() {
        val basePrefix = """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"}"""
        val invalidDelays = listOf("12.5", "0.0", "250.0", "1e2", "\"250\"", "true", "null", "-1", "5001", "99999999999999999999999")
        invalidDelays.forEach { bad ->
            val json = """$basePrefix,"sendButtonMapping":{"preSendDelayMs":$bad}}"""
            val res = TeachModeRegistry.parseAndValidateSignatureJson(json)
            assertTrue("Expected preSendDelayMs=$bad to be rejected", res.isFailure)
        }

        val invalidStability = listOf("200.5", "200.0", "1e3", "\"500\"", "false", "null", "199", "10001", "99999999999999999999999")
        invalidStability.forEach { bad ->
            val json = """$basePrefix,"responseExtractionMapping":{"stabilityWindowMs":$bad}}"""
            val res = TeachModeRegistry.parseAndValidateSignatureJson(json)
            assertTrue("Expected stabilityWindowMs=$bad to be rejected", res.isFailure)
        }

        val validJson = """$basePrefix,"sendButtonMapping":{"preSendDelayMs":0},"responseExtractionMapping":{"stabilityWindowMs":10000}}"""
        val valid = TeachModeRegistry.parseAndValidateSignatureJson(validJson)
        assertTrue("Expected boundary integers to be accepted: ${valid.exceptionOrNull()}", valid.isSuccess)
        assertEquals(0L, valid.getOrThrow().preSendDelayMs)
        assertEquals(10_000L, valid.getOrThrow().stabilityWindowMs)
    }

    @Test
    fun parseAndValidateSignatureJson_rejectsOversizedAndNonStringIdentifiersWithoutTruncation() {
        val overAppId = "a".repeat(81)
        val overPkg = "p".repeat(161)
        val overName = "n".repeat(81)
        val exactAppId = "a".repeat(80)
        val exactPkg = "p".repeat(160)
        val exactName = "n".repeat(80)

        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"$overAppId","packageName":"com.example.ok","inputMapping":{"primaryViewId":"id/in"}}"""
            ).isFailure
        )
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"custom_ok","packageName":"$overPkg","inputMapping":{"primaryViewId":"id/in"}}"""
            ).isFailure
        )
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"custom_ok","appName":"$overName","packageName":"com.example.ok","inputMapping":{"primaryViewId":"id/in"}}"""
            ).isFailure
        )
        listOf("123", "true", "[]", "{}", "null").forEach { bad ->
            assertTrue(
                TeachModeRegistry.parseAndValidateSignatureJson(
                    """{"appId":$bad,"packageName":"com.example.ok","inputMapping":{"primaryViewId":"id/in"}}"""
                ).isFailure
            )
            assertTrue(
                TeachModeRegistry.parseAndValidateSignatureJson(
                    """{"appId":"custom_ok","packageName":$bad,"inputMapping":{"primaryViewId":"id/in"}}"""
                ).isFailure
            )
            assertTrue(
                TeachModeRegistry.parseAndValidateSignatureJson(
                    """{"appId":"custom_ok","appName":$bad,"packageName":"com.example.ok","inputMapping":{"primaryViewId":"id/in"}}"""
                ).isFailure
            )
        }

        val boundaryResult = TeachModeRegistry.parseAndValidateSignatureJson(
            """{"appId":"$exactAppId","appName":"$exactName","packageName":"$exactPkg","inputMapping":{"primaryViewId":"id/in"}}"""
        )
        assertTrue(boundaryResult.isSuccess)
        val sig = boundaryResult.getOrThrow()
        assertEquals(exactAppId, sig.appId)
        assertEquals(exactName, sig.appName)
        assertEquals(exactPkg, sig.packageName)
    }

    @Test
    fun parseAndValidateSignatureJson_rejectsOversizedAndNonStringPrimaryViewIds() {
        val overViewId = "id/" + "x".repeat(254) // length 257
        val exactViewId = "id/" + "x".repeat(253) // length 256

        // Oversized primaryViewIds must fail rather than truncating silently
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"$overViewId"}}"""
            ).isFailure
        )
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"},"sendButtonMapping":{"primaryViewId":"$overViewId"}}"""
            ).isFailure
        )
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"},"responseExtractionMapping":{"primaryViewId":"$overViewId"}}"""
            ).isFailure
        )

        // Wrong JSON types must fail even if a valid root fallback exists
        listOf("42", "true", "null", "[]", "{}").forEach { bad ->
            assertTrue(
                TeachModeRegistry.parseAndValidateSignatureJson(
                    """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","primaryInput":"id/fallback","inputMapping":{"primaryViewId":$bad}}"""
                ).isFailure
            )
            assertTrue(
                TeachModeRegistry.parseAndValidateSignatureJson(
                    """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"},"sendButtonMapping":{"primaryViewId":$bad}}"""
                ).isFailure
            )
            assertTrue(
                TeachModeRegistry.parseAndValidateSignatureJson(
                    """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"id/in"},"responseExtractionMapping":{"primaryViewId":$bad}}"""
                ).isFailure
            )
        }

        // Exact 256-char selectors and empty optional send/response selectors succeed
        val valid = TeachModeRegistry.parseAndValidateSignatureJson(
            """{"appId":"app_kimi","packageName":"com.moonshot.kimichat","inputMapping":{"primaryViewId":"$exactViewId"},"sendButtonMapping":{"primaryViewId":""},"responseExtractionMapping":{"primaryViewId":""}}"""
        )
        assertTrue(valid.isSuccess)
        assertEquals(exactViewId, valid.getOrThrow().primaryInputSelector)

        // Built-in exported signature must round-trip cleanly
        val kimi = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_kimi" }
        val exported = TeachModeRegistry.exportSignatureAsJson(TeachModeRegistry.getSignatureForApp(kimi))
        assertTrue(
            TeachModeRegistry.parseAndValidateSignatureJson(
                rawJson = exported,
                expectedAppId = "app_kimi",
                expectedPackageName = kimi.packageName
            ).isSuccess
        )
    }

    @Test
    fun rollbackFailed_propagatesIntoPersistenceHealthWarningCardAndDiagnosticsReport() {
        val vm = MainViewModel()
        var hookFired = false
        var reportedErrorKey: String? = null
        DevenPersistenceManager.onPersistenceError = { key -> reportedErrorKey = key }

        DevenPersistenceManager.enqueuePendingWriteForTest("w64_rb_init") {}
        DevenPersistenceManager.afterFlushTimestampCommitForTest = {
            if (!hookFired) {
                hookFired = true
                DevenPersistenceManager.enqueuePendingWriteForTest("w64_rb_race") {}
            }
        }
        DevenPersistenceManager.flushRollbackCommitOverrideForTest = { false }

        val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertFalse(outcome.isFullSuccess)
        assertEquals(DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP_ROLLBACK, reportedErrorKey)

        val health = vm.getPersistenceHealthSnapshot()
        assertEquals(FlushTimestampStatus.ROLLBACK_FAILED, health.lastFlushTimestampStatus)
        assertTrue(health.hasTimestampPersistenceFailure)
        assertTrue("ROLLBACK_FAILED must surface in hasAnyIssue", health.hasAnyIssue)
        assertTrue(health.lastFlushAttemptAtMs > 0L)

        val stats = LocalStorageStats(
            chatThreadsCount = 1,
            consoleMessagesCount = 2,
            vaultNotesCount = 1,
            projectsCount = 1,
            totalTasksCount = 2,
            recordedSkillsCount = 0,
            pendingWritesCount = outcome.remainingPendingCount,
            cacheSizeKb = 8
        )
        val report = buildDevenDiagnosticsText(
            isPersian = true,
            isDarkTheme = true,
            isProMode = false,
            storageStats = stats,
            persistenceHealth = health
        )
        assertTrue(report.contains("hasAnyIssue=true"))
        assertTrue(report.contains("lastFlushStatus=rollback_failed"))
        assertTrue(report.contains("rollbackFailed=true"))
        assertTrue(report.contains("lastFlushAttemptAtMs=${health.lastFlushAttemptAtMs}"))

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

        composeRule.onNodeWithTag("settings_flush_aborted_status_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("ناموفق بود", substring = true)
        composeRule.onNodeWithTag("settings_persistence_warning_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("settings_warning_rollback_failed_text")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun saveLastSuccessfulFlushAtMs_updatesHealthStatusAndRecoversCleanly() {
        val vm = MainViewModel()
        vm.flushPendingPersistenceNow()
        com.example.core.UnifiedAgentRuntime.clearForTest()
        DevenPersistenceManager.flushPendingWritesNow()
        var reportedErrorKey: String? = null
        DevenPersistenceManager.onPersistenceError = { key -> reportedErrorKey = key }

        // First persist a confirmed baseline timestamp
        assertTrue(DevenPersistenceManager.saveLastSuccessfulFlushAtMs(1_860_000_000_000L))
        assertEquals(1_860_000_000_000L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertEquals(FlushTimestampStatus.CONFIRMED, DevenPersistenceManager.lastFlushTimestampStatus)
        val cleanHealth = vm.getPersistenceHealthSnapshot()
        assertFalse(cleanHealth.hasTimestampPersistenceFailure)
        assertFalse("Expected no active issue, got: $cleanHealth", cleanHealth.hasAnyIssue)

        // Commit failure must report error, preserve confirmed timestamp, and flag hasAnyIssue
        DevenPersistenceManager.flushTimestampCommitOverrideForTest = { false }
        assertFalse(DevenPersistenceManager.saveLastSuccessfulFlushAtMs(1_870_000_000_000L))
        assertEquals(DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP, reportedErrorKey)
        assertEquals(1_860_000_000_000L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertEquals(FlushTimestampStatus.COMMIT_FAILED, DevenPersistenceManager.lastFlushTimestampStatus)
        val failedHealth = vm.getPersistenceHealthSnapshot()
        assertTrue(failedHealth.hasTimestampPersistenceFailure)
        assertTrue(failedHealth.hasAnyIssue)

        // Subsequent commit recovery restores CONFIRMED and clears issue
        DevenPersistenceManager.flushTimestampCommitOverrideForTest = null
        assertTrue(DevenPersistenceManager.saveLastSuccessfulFlushAtMs(1_870_000_000_000L))
        assertEquals(1_870_000_000_000L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertEquals(FlushTimestampStatus.CONFIRMED, DevenPersistenceManager.lastFlushTimestampStatus)
        val recoveredHealth = vm.getPersistenceHealthSnapshot()
        assertFalse(recoveredHealth.hasTimestampPersistenceFailure)
        assertFalse("Expected recovered health without issues, got: $recoveredHealth", recoveredHealth.hasAnyIssue)

        // Verify explicit localized key labels exist
        assertTrue(formatPersistenceKeyLabel(DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP_ROLLBACK, false).contains("rollback", ignoreCase = true))
        assertTrue(formatPersistenceKeyLabel(DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP_ROLLBACK, true).contains("بازگردانی"))
        assertTrue(formatPersistenceKeyLabel(DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP, false).contains("flush", ignoreCase = true))
        assertTrue(formatPersistenceKeyLabel(DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP, true).contains("آخرین ذخیره"))
    }

    @Test
    fun flushAndRetry_warnWhileRollbackFailedUntilCleanFlushConfirms() {
        val vm = MainViewModel()
        var hookFired = false
        DevenPersistenceManager.enqueuePendingWriteForTest("w64_vm_init") {}
        DevenPersistenceManager.afterFlushTimestampCommitForTest = {
            if (!hookFired) {
                hookFired = true
                DevenPersistenceManager.enqueuePendingWriteForTest("w64_vm_race") {}
            }
        }
        DevenPersistenceManager.flushRollbackCommitOverrideForTest = { false }

        vm.flushPendingPersistenceNow()
        assertEquals(FlushTimestampStatus.ROLLBACK_FAILED, vm.persistenceHealth.value.lastFlushTimestampStatus)
        assertTrue(vm.persistenceHealth.value.hasAnyIssue)
        assertTrue(
            vm.uiState.value.lastStatusBanner.contains("Warning", ignoreCase = true) ||
                vm.uiState.value.lastStatusBanner.contains("هشدار")
        )

        // Next flush clears the concurrent write cleanly and confirms durability
        DevenPersistenceManager.afterFlushTimestampCommitForTest = null
        DevenPersistenceManager.flushRollbackCommitOverrideForTest = null
        vm.flushPendingPersistenceNow()
        assertEquals(FlushTimestampStatus.CONFIRMED, vm.persistenceHealth.value.lastFlushTimestampStatus)
        assertFalse(vm.persistenceHealth.value.hasAnyIssue)
    }
}
