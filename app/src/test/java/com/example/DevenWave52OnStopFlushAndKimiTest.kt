package com.example

import android.content.Context
import android.os.Looper
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeRegistry
import com.example.data.DevenPersistenceManager
import com.example.models.ObsidianVaultNote
import com.example.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave52OnStopFlushAndKimiTest {

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
        DevenPersistenceManager.onPersistenceError = null
        app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.obsidianMetadataCommitOverride = null
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
        DevenPersistenceManager.onPersistenceError = null
    }

    @Test
    fun flushOnLifecycleStopAsync_doesNotBlockMainThreadUnderConcurrentHydrationAndActivityStop() {
        val sampleNote = ObsidianVaultNote(
            id = "w52_stress_note",
            title = "Stress Note",
            folder = "Stress",
            tags = listOf("wave52"),
            wikiLinks = emptyList(),
            yamlFrontmatter = "---\ntitle: Stress\n---",
            markdownBody = "wave52 content",
            syncTier = "Local",
            updatedAt = "now"
        )
        val pool = Executors.newFixedThreadPool(4)
        val done = CountDownLatch(12)
        val failed = AtomicReference<Throwable?>(null)
        val completedCallback = CountDownLatch(1)
        val callbackResult = AtomicBoolean(false)

        try {
            repeat(6) { idx ->
                pool.submit {
                    try {
                        DevenPersistenceManager.writeObsidianVaultFilesDetailed(
                            listOf(sampleNote.copy(id = "w52_note_$idx", markdownBody = "rev $idx"))
                        )
                    } catch (t: Throwable) {
                        failed.compareAndSet(null, t)
                    } finally {
                        done.countDown()
                    }
                }
                pool.submit {
                    try {
                        DevenPersistenceManager.loadSavedObsidianNotes(listOf(sampleNote))
                    } catch (t: Throwable) {
                        failed.compareAndSet(null, t)
                    } finally {
                        done.countDown()
                    }
                }
            }

            val startNs = System.nanoTime()
            val future = DevenPersistenceManager.flushOnLifecycleStopAsync(
                timeoutMs = 2_000L,
                beforeFlush = { /* lightweight snapshot hook */ },
                onComplete = { ok ->
                    callbackResult.set(ok)
                    completedCallback.countDown()
                }
            )
            val dispatchMs = (System.nanoTime() - startNs) / 1_000_000L
            assertTrue("flushOnLifecycleStopAsync must return promptly (took ${dispatchMs}ms)", dispatchMs < 250L)

            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            shadowOf(Looper.getMainLooper()).idle()
            controller.pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idle()

            assertTrue("Concurrent IO tasks must finish without deadlock", done.await(10, TimeUnit.SECONDS))
            assertTrue("Lifecycle flush future must complete", future.get(10, TimeUnit.SECONDS))
            assertTrue("onComplete callback must fire", completedCallback.await(5, TimeUnit.SECONDS))
            assertTrue("onComplete must report completed within timeout", callbackResult.get())
            assertEquals("Unexpected error during stress test", null, failed.get())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun flushOnLifecycleStopAsync_reportsTimeoutGracefullyWithoutBlockingCaller() {
        val release = CountDownLatch(1)
        val callbackLatch = CountDownLatch(1)
        val completedWithinTimeout = AtomicBoolean(true)
        val beforeFlushRan = AtomicBoolean(false)
        val savedCallback = AtomicBoolean(false)
        val events = java.util.Collections.synchronizedList(mutableListOf<String>())

        try {
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck(
                rawJson = """{"w52_timeout":77}""",
                version = 77L,
                useAsync = true
            ) { ok, _ ->
                if (ok) savedCallback.set(true)
            }
            val startNs = System.nanoTime()
            val future = DevenPersistenceManager.flushOnLifecycleStopAsync(
                timeoutMs = 120L,
                beforeFlush = {
                    events.add("beforeFlush")
                    beforeFlushRan.set(true)
                    release.await(3, TimeUnit.SECONDS)
                },
                onComplete = { ok ->
                    events.add("onComplete:$ok")
                    completedWithinTimeout.set(ok)
                    callbackLatch.countDown()
                }
            )
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            assertTrue("Caller must return immediately on slow flush (took ${elapsedMs}ms)", elapsedMs < 150L)
            assertTrue("Timeout callback must fire", callbackLatch.await(3, TimeUnit.SECONDS))
            assertFalse("Callback must report false when flush exceeds timeout", completedWithinTimeout.get())
            assertTrue("beforeFlush must have started prior to timeout", beforeFlushRan.get())
            assertEquals("beforeFlush", events.first())
            release.countDown()
            assertTrue("Slow flush must still finish cleanly after release", future.get(3, TimeUnit.SECONDS))
            assertEquals("Queued snapshot must not be lost after timeout", 77L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
            assertEquals("""{"w52_timeout":77}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
            assertEquals(0, DevenPersistenceManager.pendingWriteCount())
        } finally {
            release.countDown()
        }
    }

    @Test
    fun kimiProfile_hasFallbackHintTeachSignatureAndDynamicProviderCount() {
        val viewModel = MainViewModel()
        val state = viewModel.uiState.value

        val kimi = state.installedAiApps.first { it.id == "app_kimi" }
        assertEquals("com.moonshot.kimichat", kimi.packageName)
        assertTrue(kimi.specialtySummaryEn.contains("kimi.com"))
        assertTrue(kimi.specialtySummaryEn.contains("kimi.ai"))
        assertTrue(kimi.specialtySummaryFa.contains("kimi.ai"))

        val deepLink = AccessibilityController.resolveDeepLinkUriForApp(kimi, "hello kimi")
        assertTrue("Kimi deep link must target kimi.com", deepLink.startsWith("https://www.kimi.com/?q="))

        val kimiSig = TeachModeRegistry.getSignatureForApp(kimi)
        assertEquals("com.moonshot.kimichat", kimiSig.packageName)
        assertFalse("Fresh Kimi signature starts uncalibrated to surface Teach CTA", kimiSig.isUserCalibrated)

        val distinctSpecialistProviders = state.specialistProfiles.map { it.assignedProviderId }.distinct().size
        assertEquals(distinctSpecialistProviders, state.boundedCouncilConfig.activeProviderCount)
        assertTrue(
            "Disclosure text must reflect registry provider count",
            state.boundedCouncilConfig.disclosureMessageEn.contains(state.aiProviderRegistry.size.toString())
        )
    }
}
