package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.automation.AccessibilityController
import com.example.cloud.configureAppCheck
import com.example.data.DevenPromptAndEvaluationEngine
import com.example.data.DevenSecurityAndPipelineEngine
import com.example.models.DevenDateFormats
import com.example.models.MainUiState
import com.example.models.RoundtableSessionState
import com.example.nativeops.DevenDocumentExporter
import com.example.nativeops.DocumentExportFormat
import com.example.nativeops.NightlyWorkScheduler
import com.example.nativeops.SkillNotificationAndDigestManager
import com.example.skills.SkillTriggerWorkManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave27HardeningAndAppCheckTest {

    private lateinit var app: Application

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("deven_skill_daily_digest_prefs", 0).edit().clear().commit()
        app.getSharedPreferences("deven_nightly_work_prefs", 0).edit().clear().commit()
    }

    @Test
    fun dateFormats_remainThreadSafeAndAsciiUnderPersianLocale() {
        val originalLocale = Locale.getDefault()
        val pool = Executors.newFixedThreadPool(6)
        try {
            Locale.setDefault(Locale.forLanguageTag("fa-IR"))
            val tasks = (1..24).map {
                Callable {
                    val time = DevenDateFormats.nowTime()
                    val minute = DevenDateFormats.nowTimeMinute()
                    val dayKey = DevenDateFormats.todayDayKey()
                    val compact = DevenDateFormats.nowCompactFileStamp()
                    val dateTime = DevenDateFormats.nowDateTimeMinute()
                    listOf(time, minute, dayKey, compact, dateTime)
                }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            val asciiRegex = Regex("^[0-9:\\-_ ]+$")
            results.forEach { stamps ->
                stamps.forEach { value ->
                    assertTrue("Expected ASCII timestamp but got: $value", asciiRegex.matches(value))
                }
            }
            val fileName = DevenDocumentExporter.buildSafeFileName("گزارش!!! / Test Report", DocumentExportFormat.MARKDOWN)
            assertTrue(fileName.endsWith(".md"))
            assertFalse(fileName.contains("/"))
            assertTrue(Regex("^[a-z0-9_\\.]+$").matches(fileName))
        } finally {
            Locale.setDefault(originalLocale)
            pool.shutdownNow()
        }
    }

    @Test
    fun backgroundEngines_handleEmptyCollectionsWithoutCrashing() {
        val emptyState = MainUiState(
            projects = emptyList(),
            encryptedBackups = emptyList(),
            installedAiApps = emptyList(),
            obsidianNotes = emptyList(),
            memories = emptyList()
        )

        // MCP RPC calls with empty projects must return valid JSON-RPC payloads
        val (_, bundleRpc) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_test",
            server = null,
            toolName = "compile_source_bundle",
            samplePayload = "{}",
            state = emptyState,
            ctx = app
        )
        assertTrue(bundleRpc.contains("\"jsonrpc\": \"2.0\""))

        val (_, contextRpc) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_test",
            server = null,
            toolName = "inspect_context",
            samplePayload = "{}",
            state = emptyState,
            ctx = app
        )
        assertTrue(contextRpc.contains("\"activeProject\": \"DEVEN\""))

        val (_, unknownRpc) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_test",
            server = null,
            toolName = "custom_ping",
            samplePayload = "{}",
            state = emptyState,
            ctx = app
        )
        assertTrue(unknownRpc.contains("\"projectScope\": \"DEVEN\""))

        // Roundtable empty phases fallback must not crash
        val emptyRoundtable = RoundtableSessionState(phases = emptyList(), currentPhaseIndex = 5, selectedInspectedPhaseIndex = -1)
        assertNotNull(emptyRoundtable.activePhase)
        assertNotNull(emptyRoundtable.inspectedPhase)

        // Self-healing diagnostic report with empty backups must succeed
        val (report, _) = DevenSecurityAndPipelineEngine.runSelfHealingDiagnosticAndRepair(emptyState, app)
        assertNotNull(report)

        // Origin detector with empty app list must safely fall back
        val fallbackOrigin = AccessibilityController.detectOriginAppFromResponseText("Claude response", emptyList())
        assertTrue(fallbackOrigin.id.isNotBlank())
    }

    @Test
    fun dailyDigestAndWorkScheduler_persistIdempotentlyAndSanitizeNames() {
        val firstNote = SkillNotificationAndDigestManager.appendDailyDigestEntry(
            context = app,
            entryId = "evt_unique_1",
            skillTitleFa = "گزارش روزانه",
            skillTitleEn = "Daily Brief",
            triggerSource = "WORKMANAGER",
            summaryFa = "اجرا شد",
            summaryEn = "Completed cleanly",
            stepsCount = 3
        )
        val duplicateNote = SkillNotificationAndDigestManager.appendDailyDigestEntry(
            context = app,
            entryId = "evt_unique_1",
            skillTitleFa = "گزارش روزانه",
            skillTitleEn = "Daily Brief",
            triggerSource = "WORKMANAGER",
            summaryFa = "تکراری",
            summaryEn = "Duplicate entry should be ignored",
            stepsCount = 3
        )
        assertEquals(firstNote.markdownBody, duplicateNote.markdownBody)
        assertNotNull(SkillNotificationAndDigestManager.loadTodayDigestNoteIfExists(app))

        val safeWorkName = SkillTriggerWorkManager.buildUniqueWorkName("skill/!@#123", "sched:456*")
        assertFalse(safeWorkName.contains("/"))
        assertFalse(safeWorkName.contains(":"))
        val delay = SkillTriggerWorkManager.computeDelayMillisUntilNextClockTime(targetHour = 25, targetMinute = 75)
        assertTrue(delay >= 60_000L)

        val nightlyState = NightlyWorkScheduler.loadState(app)
        assertEquals("—", nightlyState.lastRunTimestamp)
    }

    @Test
    fun appCheck_releaseSourceSetExcludesDebugFactoryAndConfigureIsCrashSafe() {
        // Headless test context must never throw when configureAppCheck runs
        configureAppCheck(app, null)

        val releaseInstaller = File("src/release/java/com/example/cloud/AppCheckProviderInstaller.kt")
        assertTrue("Release AppCheck installer must exist", releaseInstaller.exists())
        val releaseText = releaseInstaller.readText()
        assertFalse("Release installer must never reference DebugAppCheckProviderFactory", releaseText.contains("DebugAppCheckProviderFactory"))
        assertTrue("Release installer must use RecaptchaAppCheckProviderFactory", releaseText.contains("RecaptchaAppCheckProviderFactory"))

        val mainSetup = File("src/main/java/com/example/cloud/AppCheckSetup.kt")
        assertTrue("Main AppCheckSetup must exist", mainSetup.exists())
        assertFalse("Main AppCheckSetup must not import debug App Check factory", mainSetup.readText().contains("DebugAppCheckProviderFactory"))

        val gradleFile = File("build.gradle.kts")
        assertTrue(gradleFile.exists())
        val gradleText = gradleFile.readText()
        assertTrue("firebase-appcheck-debug must be debugImplementation", gradleText.contains("debugImplementation(libs.firebase.appcheck.debug)"))
        assertFalse("firebase-appcheck-debug must not be implementation", gradleText.contains("implementation(libs.firebase.appcheck.debug)"))
    }
}
