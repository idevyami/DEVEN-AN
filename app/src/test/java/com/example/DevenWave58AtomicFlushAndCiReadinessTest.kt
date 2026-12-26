package com.example

import android.content.Context
import com.example.data.DevenPersistenceManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave58AtomicFlushAndCiReadinessTest {

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
        app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.beforeFlushTimestampDecisionForTest = null
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
    }

    @Test
    fun enqueueLandingBetweenKeyDrainAndTimestampDecision_neverStampsFalseSuccess() {
        var hookFired = false
        var lateWriteExecuted = false

        DevenPersistenceManager.enqueuePendingWriteForTest("w58_initial") {
            // initial write succeeds cleanly
        }
        DevenPersistenceManager.beforeFlushTimestampDecisionForTest = {
            if (!hookFired) {
                hookFired = true
                // Simulates another thread enqueueing right after the drained keys ran,
                // immediately before flushPendingWritesDetailed enters the atomic queueLock decision.
                DevenPersistenceManager.enqueuePendingWriteForTest("w58_late_arrival") {
                    lateWriteExecuted = true
                }
            }
        }

        val firstOutcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue("Expected test hook to fire", hookFired)
        assertFalse("Late concurrent enqueue must prevent full success", firstOutcome.isFullSuccess)
        assertTrue("Late concurrent enqueue must remain pending", firstOutcome.remainingPendingCount >= 1)
        assertFalse("Late write must not have executed yet", lateWriteExecuted)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertEquals(0L, DevenPersistenceManager.loadLastSuccessfulFlushAtMs())

        // Clearing the hook and flushing again drains the late write and records a true timestamp.
        DevenPersistenceManager.beforeFlushTimestampDecisionForTest = null
        val secondOutcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(lateWriteExecuted)
        assertTrue(secondOutcome.isFullSuccess)
        assertEquals(0, secondOutcome.remainingPendingCount)
        assertTrue(DevenPersistenceManager.lastSuccessfulFlushAtMs > 0L)
        assertEquals(
            DevenPersistenceManager.lastSuccessfulFlushAtMs,
            DevenPersistenceManager.loadLastSuccessfulFlushAtMs()
        )
    }

    @Test
    fun saveLastSuccessfulFlushAtMs_isMonotonicAndNeverRegresses() {
        val newerMs = 1_800_000_000_000L
        val olderMs = 1_700_000_000_000L

        DevenPersistenceManager.saveLastSuccessfulFlushAtMs(newerMs)
        assertEquals(newerMs, DevenPersistenceManager.loadLastSuccessfulFlushAtMs())

        DevenPersistenceManager.saveLastSuccessfulFlushAtMs(olderMs)
        assertEquals(
            "Persisted flush timestamp must never regress to an older value",
            newerMs,
            DevenPersistenceManager.loadLastSuccessfulFlushAtMs()
        )
    }

    @Test
    fun concurrentEnqueueAndFlush_preservesOutcomeAndTimestampInvariants() {
        val executor = Executors.newFixedThreadPool(2)
        val stop = AtomicBoolean(false)
        val started = CountDownLatch(1)
        val enqueuedCount = AtomicInteger(0)
        val invariantViolations = AtomicInteger(0)

        try {
            val producer = executor.submit {
                started.countDown()
                var idx = 0
                while (!stop.get() && idx < 40) {
                    val key = "w58_race_${idx % 5}"
                    DevenPersistenceManager.enqueuePendingWriteForTest(key) {
                        // fast no-op write
                    }
                    enqueuedCount.incrementAndGet()
                    idx++
                    Thread.sleep(1L)
                }
            }

            assertTrue(started.await(2, TimeUnit.SECONDS))
            repeat(35) {
                val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
                if (outcome.isFullSuccess) {
                    if (outcome.attemptedCount <= 0 || outcome.failedCount != 0 || outcome.remainingPendingCount != 0) {
                        invariantViolations.incrementAndGet()
                    }
                    if (DevenPersistenceManager.lastSuccessfulFlushAtMs <= 0L) {
                        invariantViolations.incrementAndGet()
                    }
                }
                Thread.yield()
            }

            stop.set(true)
            assertTrue("Producer did not finish", producer.get(5, TimeUnit.SECONDS) == null)
            assertTrue("Expected concurrent writes to run", enqueuedCount.get() > 0)
            assertEquals("Expected zero atomic flush invariant violations", 0, invariantViolations.get())

            // Final drain leaves queue clean and records durable flush timestamp.
            val finalOutcome = DevenPersistenceManager.flushPendingWritesDetailed()
            assertEquals(0, finalOutcome.remainingPendingCount)
        } finally {
            stop.set(true)
            executor.shutdownNow()
        }
    }

    @Test
    fun ciWorkflow_provisionsKeystoreAndPrebuildsInstrumentationApks() {
        val candidates = listOf(
            File(".github/workflows/android-ci.yml"),
            File("../.github/workflows/android-ci.yml")
        )
        val workflowFile = candidates.firstOrNull { it.exists() }
        assertTrue("Expected .github/workflows/android-ci.yml to exist", workflowFile != null)
        val content = workflowFile!!.readText()
        assertTrue(content.contains("debug.keystore.base64"))
        assertTrue(content.contains("keytool -genkeypair"))
        assertTrue(content.contains(":app:packageDebug :app:packageDebugAndroidTest"))
        assertTrue(content.contains("DevenWave58*"))
        assertTrue(content.contains("ci/google-services.ci.json"))
    }
}
