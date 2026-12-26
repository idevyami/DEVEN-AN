package com.example

import android.content.Context
import com.example.core.AgentCapability
import com.example.core.RegisteredAgentDescriptor
import com.example.core.SnapshotPersistOutcome
import com.example.core.SnapshotPersistStatus
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave54FlushTruthfulnessTest {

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
        UnifiedAgentRuntime.clearForTest()
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L, sink = null)
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
        DevenPersistenceManager.onPersistenceError = null
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L, sink = null)
        UnifiedAgentRuntime.clearForTest()
    }

    @Test
    fun emptyQueueFlush_doesNotCreateFalseSuccessTimestamp() {
        assertEquals(0, DevenPersistenceManager.pendingWriteCount())
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)

        val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(outcome.isNoOp)
        assertFalse(outcome.isFullSuccess)
        assertEquals(0, outcome.attemptedCount)
        assertEquals(0, outcome.succeededCount)
        assertEquals(0, outcome.failedCount)
        assertEquals(0, outcome.remainingPendingCount)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
    }

    @Test
    fun successfulPendingWrite_updatesFlushTimestamp() {
        var executed = false
        DevenPersistenceManager.enqueuePendingWriteForTest("w54_ok_key") {
            executed = true
        }
        assertEquals(1, DevenPersistenceManager.pendingWriteCount())

        val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(executed)
        assertTrue(outcome.isFullSuccess)
        assertFalse(outcome.isNoOp)
        assertEquals(1, outcome.attemptedCount)
        assertEquals(1, outcome.succeededCount)
        assertEquals(0, outcome.failedCount)
        assertEquals(0, outcome.remainingPendingCount)
        assertTrue(DevenPersistenceManager.lastSuccessfulFlushAtMs > 0L)
    }

    @Test
    fun failedPendingWrite_doesNotUpdateFlushTimestamp() {
        DevenPersistenceManager.enqueuePendingWriteForTest("w54_fail_key") {
            throw IllegalStateException("disk full")
        }

        val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertFalse(outcome.isFullSuccess)
        assertFalse(outcome.isPartialFailure)
        assertEquals(1, outcome.attemptedCount)
        assertEquals(0, outcome.succeededCount)
        assertEquals(1, outcome.failedCount)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertNotNull(DevenPersistenceManager.lastWriteErrorForKey("w54_fail_key"))
    }

    @Test
    fun partialFailure_doesNotReportTotalSuccessOrUpdateTimestamp() {
        DevenPersistenceManager.enqueuePendingWriteForTest("w54_partial_ok") {
            // succeeds
        }
        DevenPersistenceManager.enqueuePendingWriteForTest("w54_partial_fail") {
            throw IllegalStateException("write error")
        }

        val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(outcome.isPartialFailure)
        assertFalse(outcome.isFullSuccess)
        assertEquals(2, outcome.attemptedCount)
        assertEquals(1, outcome.succeededCount)
        assertEquals(1, outcome.failedCount)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertNotNull(DevenPersistenceManager.lastWriteErrorForKey("w54_partial_fail"))
    }

    @Test
    fun concurrentEnqueueDuringFlush_isReportedAsPendingAndDoesNotStampFullSuccess() {
        var newerWriteRan = false
        DevenPersistenceManager.enqueuePendingWriteForTest("w54_first") {
            // Deterministically enqueue a newer write for a different key while flushing.
            DevenPersistenceManager.enqueuePendingWriteForTest("w54_newer") {
                newerWriteRan = true
            }
        }

        val outcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertFalse(outcome.isFullSuccess)
        assertEquals(1, outcome.attemptedCount)
        assertEquals(1, outcome.succeededCount)
        assertEquals(0, outcome.failedCount)
        assertTrue("Expected newer write to remain pending", outcome.remainingPendingCount >= 1)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)
        assertFalse(newerWriteRan)

        // Second flush drains the newer write and now legitimately stamps success.
        val secondOutcome = DevenPersistenceManager.flushPendingWritesDetailed()
        assertTrue(newerWriteRan)
        assertTrue(secondOutcome.isFullSuccess)
        assertEquals(0, secondOutcome.remainingPendingCount)
        assertTrue(DevenPersistenceManager.lastSuccessfulFlushAtMs > 0L)
    }

    @Test
    fun runtimeSnapshotTimestamp_isTrackedSeparatelyFromDebouncedWriteFlush() {
        var pendingOutcomeCallback: ((SnapshotPersistOutcome) -> Unit)? = null
        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 0L) { _, _, onOutcome ->
            onOutcome(SnapshotPersistOutcome(SnapshotPersistStatus.QUEUED))
            pendingOutcomeCallback = onOutcome
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "w54_agent",
                displayName = "W54",
                capabilities = setOf(AgentCapability.MCP_TOOLS)
            )
        )
        // Merely QUEUED must NOT stamp snapshot persist time.
        assertEquals(0L, UnifiedAgentRuntime.lastSuccessfulSnapshotPersistAtMs)
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)

        // Deliver durable PERSISTED acknowledgement for the queued snapshot.
        pendingOutcomeCallback?.invoke(SnapshotPersistOutcome(SnapshotPersistStatus.PERSISTED))
        assertTrue(UnifiedAgentRuntime.flushSnapshot())
        assertTrue(UnifiedAgentRuntime.lastSuccessfulSnapshotPersistAtMs > 0L)
        // Debounced preference/file write timestamp must remain untouched (0L).
        assertEquals(0L, DevenPersistenceManager.lastSuccessfulFlushAtMs)

        val viewModel = MainViewModel()
        val health = viewModel.getPersistenceHealthSnapshot()
        assertTrue(health.lastSuccessfulSnapshotPersistAtMs > 0L)
        assertEquals(0L, health.lastSuccessfulFlushAtMs)
    }
}
