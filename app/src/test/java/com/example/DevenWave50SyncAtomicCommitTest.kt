package com.example

import android.content.Context
import com.example.core.UnifiedAgentRuntime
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave50SyncAtomicCommitTest {

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = false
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
    fun syncPath_concurrentOutOfOrderStorm_commitsStrictlyMonotonicAndEndsAt30() {
        val committedOrder = CopyOnWriteArrayList<Long>()
        val maxSeenInCommit = AtomicLong(0L)
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { ctx, json, ver ->
            val prevMax = maxSeenInCommit.getAndUpdate { cur -> maxOf(cur, ver) }
            assertTrue("Commit order must be strictly monotonic ($ver > $prevMax)", ver > prevMax)
            committedOrder.add(ver)
            ctx.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, json)
                .putLong("saved_unified_runtime_snapshot_version", ver)
                .commit()
        }

        val versions = (1L..30L).toList().shuffled()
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
            assertTrue(done.await(15, TimeUnit.SECONDS))
            assertTrue("Unexpected errors: $errors", errors.isEmpty())
            assertEquals("Every version callback must run exactly once", versions.size, callbacks.get())
            assertTrue("At least the highest version 30 must commit", committedOrder.contains(30L))
            assertEquals(30L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
            assertEquals("""{"v":30}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
            assertEquals(0L, DevenPersistenceManager.inFlightRuntimeSnapshotVersionForTest())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun syncPath_version21InsideCommit_blocksConcurrentVersion20WithoutDropping21() {
        val v21Entered = CountDownLatch(1)
        val releaseV21 = CountDownLatch(1)
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { ctx, json, ver ->
            if (ver == 21L) {
                v21Entered.countDown()
                releaseV21.await(5, TimeUnit.SECONDS)
            }
            ctx.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, json)
                .putLong("saved_unified_runtime_snapshot_version", ver)
                .commit()
        }

        val v21Ok = AtomicReference<Boolean?>(null)
        val v20Result = AtomicReference<Pair<Boolean, String?>?>(null)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val f21 = pool.submit {
                DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":21}""", 21L) { ok, _ ->
                    v21Ok.set(ok)
                }
            }
            assertTrue(v21Entered.await(5, TimeUnit.SECONDS))

            val f20 = pool.submit {
                DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20}""", 20L) { ok, err ->
                    v20Result.set(ok to err)
                }
            }
            f20.get(5, TimeUnit.SECONDS)
            assertEquals(false, v20Result.get()?.first)
            assertTrue(v20Result.get()?.second.orEmpty().contains("stale"))

            releaseV21.countDown()
            f21.get(5, TimeUnit.SECONDS)
            assertEquals(true, v21Ok.get())
            assertEquals(21L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
            assertEquals("""{"v":21}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        } finally {
            releaseV21.countDown()
            pool.shutdownNow()
        }
    }

    @Test
    fun syncPath_callbackRunsOutsideCommitLock_allowingCrossThreadRetryWithoutDeadlock() {
        val attempts = AtomicInteger(0)
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { ctx, json, ver ->
            if (attempts.incrementAndGet() == 1) {
                false
            } else {
                ctx.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, json)
                    .putLong("saved_unified_runtime_snapshot_version", ver)
                    .commit()
            }
        }

        val retryExecutor = Executors.newSingleThreadExecutor()
        val retrySucceeded = AtomicReference<Boolean?>(null)
        try {
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20,"a":1}""", 20L) { ok, _ ->
                assertFalse(ok)
                // Join a different thread performing the retry -> would deadlock if runtimeCommitLock were still held!
                retryExecutor.submit {
                    DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":20,"a":2}""", 20L) { ok2, _ ->
                        retrySucceeded.set(ok2)
                    }
                }.get(5, TimeUnit.SECONDS)
            }
            assertEquals(true, retrySucceeded.get())
            assertEquals(20L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
            assertEquals("""{"v":20,"a":2}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        } finally {
            retryExecutor.shutdownNow()
        }
    }

    @Test
    fun mixedSyncAndAsyncStorm_neverOverwritesNewerVersionAndConvergesTo24() {
        val versions = (1L..24L).toList().shuffled()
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
                        val useAsyncForCall = (ver % 2L == 0L)
                        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck(
                            rawJson = """{"v":$ver}""",
                            version = ver,
                            useAsync = useAsyncForCall
                        ) { _, _ ->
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
            assertTrue(done.await(15, TimeUnit.SECONDS))
            DevenPersistenceManager.flushPendingWritesNow()

            assertTrue("Unexpected errors: $errors", errors.isEmpty())
            assertEquals(versions.size, callbacks.get())
            assertEquals(24L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
            assertEquals("""{"v":24}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
            assertEquals(0L, DevenPersistenceManager.queuedRuntimeSnapshotVersionForTest())
            assertEquals(0L, DevenPersistenceManager.inFlightRuntimeSnapshotVersionForTest())
        } finally {
            pool.shutdownNow()
        }
    }
}
