package com.example

import android.content.Context
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave49PersistenceConcurrencyTest {

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = true
        DevenPersistenceManager.onPersistenceError = null
        app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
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
    fun queuedVersion20_rejectsLowerVersion19AndDuplicate20_andCommitsVersion20() {
        val v20Calls = AtomicInteger(0)
        val v20Result = AtomicReference<Pair<Boolean, String?>?>(null)
        val v19Calls = AtomicInteger(0)
        val v19Result = AtomicReference<Pair<Boolean, String?>?>(null)
        val v20DupCalls = AtomicInteger(0)
        val v20DupResult = AtomicReference<Pair<Boolean, String?>?>(null)

        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20}""", 20L) { ok, err ->
            v20Calls.incrementAndGet()
            v20Result.set(ok to err)
        }
        assertEquals(20L, DevenPersistenceManager.queuedRuntimeSnapshotVersionForTest())

        // Lower version 19 arrives while 20 is queued -> rejected immediately without cancelling 20!
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":19}""", 19L) { ok, err ->
            v19Calls.incrementAndGet()
            v19Result.set(ok to err)
        }
        assertEquals(1, v19Calls.get())
        assertEquals(false, v19Result.get()?.first)
        assertTrue(v19Result.get()?.second.orEmpty().contains("stale"))
        assertEquals(0, v20Calls.get())
        assertEquals(20L, DevenPersistenceManager.queuedRuntimeSnapshotVersionForTest())

        // Duplicate version 20 arrives while 20 is queued -> rejected immediately without cancelling 20!
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20,"dup":true}""", 20L) { ok, err ->
            v20DupCalls.incrementAndGet()
            v20DupResult.set(ok to err)
        }
        assertEquals(1, v20DupCalls.get())
        assertEquals(false, v20DupResult.get()?.first)
        assertTrue(v20DupResult.get()?.second.orEmpty().contains("duplicate"))
        assertEquals(0, v20Calls.get())

        // Drain queue -> original v20 commits durably!
        DevenPersistenceManager.flushPendingWritesNow()
        assertEquals(1, v20Calls.get())
        assertEquals(true, v20Result.get()?.first)
        assertNull(v20Result.get()?.second)
        assertEquals(20L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":20}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        assertEquals(0L, DevenPersistenceManager.queuedRuntimeSnapshotVersionForTest())
        assertEquals(0L, DevenPersistenceManager.inFlightRuntimeSnapshotVersionForTest())
    }

    @Test
    fun queuedVersion20_supersededByHigherVersion21_commitsVersion21() {
        val v20Calls = AtomicInteger(0)
        val v20Err = AtomicReference<String?>(null)
        val v21Calls = AtomicInteger(0)
        val v21Ok = AtomicReference<Boolean?>(null)

        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20}""", 20L) { ok, err ->
            v20Calls.incrementAndGet()
            assertFalse(ok)
            v20Err.set(err)
        }
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":21}""", 21L) { ok, _ ->
            v21Calls.incrementAndGet()
            v21Ok.set(ok)
        }

        assertEquals(1, v20Calls.get())
        assertTrue(v20Err.get().orEmpty().contains("Superseded"))
        assertEquals(21L, DevenPersistenceManager.queuedRuntimeSnapshotVersionForTest())

        DevenPersistenceManager.flushPendingWritesNow()
        assertEquals(1, v21Calls.get())
        assertEquals(true, v21Ok.get())
        assertEquals(21L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":21}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
    }

    @Test
    fun inFlightVersion20_rejectsConcurrentLowerVersion19_andCommitsVersion20() {
        val enteredCommit = CountDownLatch(1)
        val releaseCommit = CountDownLatch(1)
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { ctx, json, ver ->
            if (ver == 20L) {
                enteredCommit.countDown()
                releaseCommit.await(5, TimeUnit.SECONDS)
            }
            ctx.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, json)
                .putLong("saved_unified_runtime_snapshot_version", ver)
                .commit()
        }

        val v20Calls = AtomicInteger(0)
        val v20Ok = AtomicReference<Boolean?>(null)
        val v19Calls = AtomicInteger(0)
        val v19Result = AtomicReference<Pair<Boolean, String?>?>(null)
        val executor = Executors.newSingleThreadExecutor()
        try {
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20,"inflight":true}""", 20L) { ok, _ ->
                v20Calls.incrementAndGet()
                v20Ok.set(ok)
            }
            val flushFuture = executor.submit {
                DevenPersistenceManager.flushPendingWritesNow()
            }
            assertTrue("v20 must enter commit()", enteredCommit.await(5, TimeUnit.SECONDS))
            assertEquals(20L, DevenPersistenceManager.inFlightRuntimeSnapshotVersionForTest())

            // While v20 is mid-commit, v19 arrives -> MUST be rejected immediately!
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":19,"late":true}""", 19L) { ok, err ->
                v19Calls.incrementAndGet()
                v19Result.set(ok to err)
            }
            assertEquals(1, v19Calls.get())
            assertEquals(false, v19Result.get()?.first)
            assertTrue(v19Result.get()?.second.orEmpty().contains("queued/in-flight 20"))

            releaseCommit.countDown()
            flushFuture.get(5, TimeUnit.SECONDS)
        } finally {
            releaseCommit.countDown()
            executor.shutdownNow()
        }

        assertEquals(1, v20Calls.get())
        assertEquals(true, v20Ok.get())
        assertEquals(20L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":20,"inflight":true}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        assertEquals(0L, DevenPersistenceManager.inFlightRuntimeSnapshotVersionForTest())
    }

    @Test
    fun failedInFlightVersion20_clearsInFlightBeforeCallback_allowingImmediateRetryOfVersion20() {
        val failOnce = AtomicInteger(0)
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { ctx, json, ver ->
            if (failOnce.incrementAndGet() == 1) {
                false
            } else {
                ctx.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, json)
                    .putLong("saved_unified_runtime_snapshot_version", ver)
                    .commit()
            }
        }

        val retryOk = AtomicReference<Boolean?>(null)
        val firstCalls = AtomicInteger(0)
        val retryCalls = AtomicInteger(0)

        DevenPersistenceManager.asyncDebounceEnabled = false
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20,"attempt":1}""", 20L) { ok, _ ->
            firstCalls.incrementAndGet()
            assertFalse(ok)
            assertEquals(0L, DevenPersistenceManager.inFlightRuntimeSnapshotVersionForTest())
            // Immediate synchronous retry of v20 inside the failure callback must succeed!
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20,"attempt":2}""", 20L) { ok2, _ ->
                retryCalls.incrementAndGet()
                retryOk.set(ok2)
            }
        }

        assertEquals(1, firstCalls.get())
        assertEquals(1, retryCalls.get())
        assertEquals(true, retryOk.get())
        assertEquals(20L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":20,"attempt":2}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
    }

    @Test
    fun concurrentOutOfOrderSubmissionStorm_alwaysConvergesToHighestVersion20() {
        val versions = (1L..20L).toList().shuffled()
        val pool = Executors.newFixedThreadPool(8)
        val gate = CountDownLatch(1)
        val done = CountDownLatch(versions.size)
        val callbacks = AtomicInteger(0)
        val errors = CopyOnWriteArrayList<Throwable>()

        try {
            versions.forEach { ver ->
                pool.submit {
                    try {
                        gate.await(5, TimeUnit.SECONDS)
                        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":$ver}""", ver) { _, _ ->
                            callbacks.incrementAndGet()
                        }
                    } catch (t: Throwable) {
                        errors.add(t)
                    } finally {
                        done.countDown()
                    }
                }
            }
            gate.countDown()
            assertTrue(done.await(10, TimeUnit.SECONDS))
            DevenPersistenceManager.flushPendingWritesNow()

            assertTrue("Unexpected errors: $errors", errors.isEmpty())
            assertEquals("Every submitted version must deliver callback exactly once", versions.size, callbacks.get())
            assertEquals(20L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
            assertEquals("""{"v":20}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
            assertEquals(0L, DevenPersistenceManager.queuedRuntimeSnapshotVersionForTest())
            assertEquals(0L, DevenPersistenceManager.inFlightRuntimeSnapshotVersionForTest())
        } finally {
            pool.shutdownNow()
        }
    }
}
