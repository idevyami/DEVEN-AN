package com.example

import android.speech.tts.TextToSpeech
import com.example.ui.screens.VaultPodcastStartOutcome
import com.example.ui.screens.resolveVaultPodcastStartOutcome
import com.example.ui.screens.shouldInitializeVaultTts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave28CompletionAndRtlTest {

    @Test
    fun vaultPodcastTts_outcomesReflectRealEngineState() {
        assertFalse(shouldInitializeVaultTts(0))
        assertTrue(shouldInitializeVaultTts(1))

        assertEquals(
            VaultPodcastStartOutcome.INIT_FAILED,
            resolveVaultPodcastStartOutcome(
                engineAvailable = false,
                isEngineReady = false,
                initFailed = false
            )
        )
        assertEquals(
            VaultPodcastStartOutcome.INIT_FAILED,
            resolveVaultPodcastStartOutcome(
                engineAvailable = true,
                isEngineReady = true,
                initFailed = true
            )
        )
        assertEquals(
            VaultPodcastStartOutcome.NOT_READY,
            resolveVaultPodcastStartOutcome(
                engineAvailable = true,
                isEngineReady = false,
                initFailed = false
            )
        )
        assertEquals(
            VaultPodcastStartOutcome.LANGUAGE_UNAVAILABLE,
            resolveVaultPodcastStartOutcome(
                engineAvailable = true,
                isEngineReady = true,
                initFailed = false,
                languageResult = TextToSpeech.LANG_MISSING_DATA
            )
        )
        assertEquals(
            VaultPodcastStartOutcome.LANGUAGE_UNAVAILABLE,
            resolveVaultPodcastStartOutcome(
                engineAvailable = true,
                isEngineReady = true,
                initFailed = false,
                languageResult = TextToSpeech.LANG_NOT_SUPPORTED
            )
        )
        assertEquals(
            VaultPodcastStartOutcome.SPEAK_FAILED,
            resolveVaultPodcastStartOutcome(
                engineAvailable = true,
                isEngineReady = true,
                initFailed = false,
                languageResult = TextToSpeech.LANG_AVAILABLE,
                speakResult = TextToSpeech.ERROR
            )
        )
        assertEquals(
            VaultPodcastStartOutcome.STARTED,
            resolveVaultPodcastStartOutcome(
                engineAvailable = true,
                isEngineReady = true,
                initFailed = false,
                languageResult = TextToSpeech.LANG_AVAILABLE,
                speakResult = TextToSpeech.SUCCESS
            )
        )
    }

    @Test
    fun wave28_uiHasNoLegacyDirectionalIconsOrAlwaysTrueReportCheck() {
        val uiRoot = File("src/main/java/com/example/ui")
        assertTrue("UI source root must exist", uiRoot.exists())

        val forbiddenIcons = listOf(
            "Icons.Outlined.OpenInNew",
            "Icons.Outlined.PlaylistAddCheck",
            "Icons.Outlined.MergeType",
            "Icons.Default.HelpOutline",
            "Icons.Outlined.CompareArrows",
            "Icons.Rounded.CompareArrows",
            "Icons.Default.CompareArrows"
        )

        val violations = mutableListOf<String>()
        uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                forbiddenIcons.forEach { icon ->
                    if (text.contains(icon)) {
                        violations.add("${file.name}: $icon")
                    }
                }
            }
        assertTrue("Found non-AutoMirrored legacy icons: $violations", violations.isEmpty())

        val reportDialog = File("src/main/java/com/example/ui/components/Wave20CombinedReportDialog.kt")
        assertTrue(reportDialog.exists())
        val reportText = reportDialog.readText()
        assertFalse(
            "Always-true context null check must be removed",
            reportText.contains("context != null")
        )
        assertTrue(reportText.contains("if (isPersian) \"خروجی PDF\" else \"Export PDF\""))
    }

    @Test
    fun lifecycleAndAccessibilityWiring_arePresentAndSafe() {
        val mainActivity = File("src/main/java/com/example/MainActivity.kt").readText()
        assertTrue(mainActivity.contains("DevenPersistenceManager.flushOnLifecycleStopAsync("))
        assertTrue(mainActivity.contains("com.example.core.UnifiedAgentRuntime.flushSnapshot()"))
        assertTrue(mainActivity.contains("if (!isChangingConfigurations)"))
        assertTrue(mainActivity.contains("activeViewModel?.onAppBackgrounded()"))

        val persistenceMgr = File("src/main/java/com/example/data/DevenPersistenceManager.kt").readText()
        val flushFnStart = persistenceMgr.indexOf("fun flushOnLifecycleStopAsync(")
        assertTrue("Expected flushOnLifecycleStopAsync in DevenPersistenceManager.kt", flushFnStart >= 0)
        val flushFnBody = persistenceMgr.substring(flushFnStart, (flushFnStart + 900).coerceAtMost(persistenceMgr.length))
        assertTrue("flushOnLifecycleStopAsync must delegate to flushPendingWritesNow()", flushFnBody.contains("flushPendingWritesNow()"))

        val mainVm = File("src/main/java/com/example/viewmodel/MainViewModel.kt").readText()
        assertTrue(mainVm.contains("fun onAppBackgrounded()"))
        assertTrue(mainVm.contains("stopTtsReadAloud()"))
        assertTrue(mainVm.contains("stopVoiceMemoRecording()"))

        val vaultScreen = File("src/main/java/com/example/ui/screens/ArchiveKnowledgeVaultScreen.kt").readText()
        assertTrue(vaultScreen.contains("UtteranceProgressListener"))
        assertTrue(vaultScreen.contains("Lifecycle.Event.ON_STOP"))

        val accessibilityService = File("src/main/java/com/example/automation/WorkflowAccessibilityService.kt").readText()
        assertTrue(accessibilityService.contains("isNodeCheckedCompat(node)"))
        assertTrue(accessibilityService.contains("Build.VERSION.SDK_INT >= 36"))
    }
}
