package com.example

import android.content.Context
import com.example.core.AgentCapability
import com.example.core.AgentLifecycleState
import com.example.core.RegisteredAgentDescriptor
import com.example.core.SnapshotPersistStatus
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave48PersistenceIntegrationTest {

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.resetWave47TestState()
        DevenPersistenceManager.asyncDebounceEnabled = false
        DevenPersistenceManager.onPersistenceError = null
        app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences(DevenPersistenceManager.PREFS_APP_SETTINGS, Context.MODE_PRIVATE).edit().clear().commit()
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

    // ─── Phase 1: Snapshot Version Consistency ───────────────────────────────

    @Test
    fun phase1_restoreVersionN_thenLegacyApi_allocatesStrictlyHigherVersion() {
        // Seed persisted version 10 on disk (simulating a pre-restart session).
        val sp = app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString("saved_unified_runtime_snapshot_json", """{"agents":[],"v":10}""")
            .putLong("saved_unified_runtime_snapshot_version", 10L)
            .commit()

        // Fresh in-memory counters (0L).
        DevenPersistenceManager.resetWave47TestState()
        UnifiedAgentRuntime.clearForTest()

        // Legacy API must NOT allocate 1 and fail as stale; it must allocate 11 > 10!
        DevenPersistenceManager.saveRuntimeSnapshotJson("""{"agents":[],"v":11}""")

        assertEquals(11L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"agents":[],"v":11}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        assertNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON))
    }

    @Test
    fun phase1_interleavingLegacyAndAcknowledgedApis_preservesStrictMonotonicOrderWithoutClearingDirty() {
        app.wireRuntimePersistence()
        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "interleave_agent",
                displayName = "Interleave",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING),
                requiresHumanApprovalForSideEffects = false
            )
        )
        // Flush initial runtime snapshot via production sink (same sequence as MainActivity.onStop).
        UnifiedAgentRuntime.flushSnapshot()
        DevenPersistenceManager.flushPendingWritesNow()
        val vAfterRuntime = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        assertTrue(vAfterRuntime >= 1L)

        // Interleave a legacy snapshot write -> must bump above vAfterRuntime.
        DevenPersistenceManager.saveRuntimeSnapshotJson("""{"legacy":true}""")
        val vAfterLegacy = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        assertTrue("Legacy write must strictly advance version ($vAfterLegacy > $vAfterRuntime)", vAfterLegacy > vAfterRuntime)

        // Interleave an explicit stale (vAfterRuntime) and duplicate (vAfterLegacy) call -> BOTH rejected!
        val staleCalls = AtomicInteger(0)
        val staleOutcome = AtomicReference<Pair<Boolean, String?>?>(null)
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"stale":true}""", vAfterRuntime) { ok, err ->
            staleCalls.incrementAndGet()
            staleOutcome.set(ok to err)
        }
        assertEquals(1, staleCalls.get())
        assertEquals(false, staleOutcome.get()?.first)
        assertTrue(staleOutcome.get()?.second.orEmpty().contains("stale"))

        val dupCalls = AtomicInteger(0)
        val dupOutcome = AtomicReference<Pair<Boolean, String?>?>(null)
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"dup":true}""", vAfterLegacy) { ok, err ->
            dupCalls.incrementAndGet()
            dupOutcome.set(ok to err)
        }
        assertEquals(1, dupCalls.get())
        assertEquals(false, dupOutcome.get()?.first)
        assertTrue(dupOutcome.get()?.second.orEmpty().contains("duplicate"))
        assertEquals(vAfterLegacy, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"legacy":true}""", DevenPersistenceManager.loadRuntimeSnapshotJson())

        // Next runtime mutation must allocate strictly above vAfterLegacy and persist cleanly.
        UnifiedAgentRuntime.transitionLifecycle("interleave_agent", AgentLifecycleState.PAUSED)
        UnifiedAgentRuntime.flushSnapshot()
        DevenPersistenceManager.flushPendingWritesNow()
        val vFinal = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        assertTrue("Runtime mutation after legacy write must get strictly higher version ($vFinal > $vAfterLegacy)", vFinal > vAfterLegacy)
        assertTrue(DevenPersistenceManager.loadRuntimeSnapshotJson().contains("PAUSED"))
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())
    }

    @Test
    fun phase1_failedCommitDoesNotAdvanceVersion_retrySucceeds_andCallbackFiresExactlyOnce() {
        val sp = app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, """{"v":5}""")
            .putLong("saved_unified_runtime_snapshot_version", 5L)
            .commit()

        // Throwing commit override -> callback fires exactly once with false, disk stays v5.
        val failCallbacks = AtomicInteger(0)
        val failErr = AtomicReference<String?>(null)
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { _, _, _ ->
            throw IllegalStateException("Injected IO fault")
        }
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":6}""", 6L) { ok, err ->
            failCallbacks.incrementAndGet()
            assertFalse(ok)
            failErr.set(err)
        }
        assertEquals(1, failCallbacks.get())
        assertTrue(failErr.get().orEmpty().contains("Injected IO fault"))
        assertEquals(5L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":5}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        assertNotNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON))

        // Retry with same version 6 after clearing fault -> succeeds because durable version stayed 5!
        DevenPersistenceManager.runtimeSnapshotCommitOverride = null
        val retryCallbacks = AtomicInteger(0)
        val retryOk = AtomicReference<Boolean?>(null)
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":6,"retried":true}""", 6L) { ok, err ->
            retryCallbacks.incrementAndGet()
            retryOk.set(ok)
            assertNull(err)
        }
        assertEquals(1, retryCallbacks.get())
        assertEquals(true, retryOk.get())
        assertEquals(6L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":6,"retried":true}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        assertNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON))
    }

    // ─── Phase 2: Atomic Replacement Behavior Across API Levels ──────────────

    @Test
    fun phase2_unsupportedAtomicMove_failsTruthfullyPreservesDestinationAndCleansTempFiles() {
        val baseDir = File(app.cacheDir, "w48_unsupported_${System.nanoTime()}").apply { mkdirs() }
        try {
            val target = File(baseDir, "state.md")
            target.writeText("ORIGINAL_SAFE_CONTENT", Charsets.UTF_8)

            DevenPersistenceManager.forceAtomicMoveUnsupportedForTest = true
            val result = runCatching {
                DevenPersistenceManager.writeTextAtomically(baseDir, target, "NEW_UNSAFE_OVERWRITE")
            }
            assertTrue(
                "AtomicMoveNotSupportedException must fail with IOException instead of falling back",
                result.exceptionOrNull() is IOException
            )
            assertTrue(
                "Wrapped cause must preserve AtomicMoveNotSupportedException",
                result.exceptionOrNull()?.cause is AtomicMoveNotSupportedException
            )
            assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("unsupported", ignoreCase = true))
            assertEquals("ORIGINAL_SAFE_CONTENT", target.readText(Charsets.UTF_8))
            val leftoverTmp = baseDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
            assertTrue("Temp files must be cleaned up on failure: $leftoverTmp", leftoverTmp.isEmpty())
        } finally {
            DevenPersistenceManager.forceAtomicMoveUnsupportedForTest = false
            baseDir.deleteRecursively()
        }
    }

    @Test
    fun phase2_legacyApi24RenamePath_replacesExistingPreservesOnFailureAndCleansTempFiles() {
        val baseDir = File(app.cacheDir, "w48_api24_${System.nanoTime()}").apply { mkdirs() }
        try {
            DevenPersistenceManager.forceLegacyRenamePathForTest = true
            val target = File(baseDir, "legacy.md")
            DevenPersistenceManager.writeTextAtomically(baseDir, target, "API24_V1")
            assertEquals("API24_V1", target.readText(Charsets.UTF_8))

            DevenPersistenceManager.writeTextAtomically(baseDir, target, "API24_V2")
            assertEquals("API24_V2", target.readText(Charsets.UTF_8))

            // Inject rename failure on legacy path -> existing content preserved, no .tmp leftovers.
            DevenPersistenceManager.atomicReplaceOverride = { _, _ -> false }
            val fail = runCatching {
                DevenPersistenceManager.writeTextAtomically(baseDir, target, "API24_BAD")
            }
            assertTrue(
                "Legacy rename failure must throw IOException",
                fail.exceptionOrNull() is IOException
            )
            assertEquals("API24_V2", target.readText(Charsets.UTF_8))
            assertTrue(baseDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty().isEmpty())

            // Directory destination must also throw IOException and stay intact.
            val dirTarget = File(baseDir, "dir_blocker.md").apply { mkdirs() }
            val dirFail = runCatching {
                DevenPersistenceManager.atomicReplaceOverride = null
                DevenPersistenceManager.writeTextAtomically(baseDir, dirTarget, "CANNOT_OVERWRITE_DIR")
            }
            assertTrue(
                "Directory destination must throw IOException",
                dirFail.exceptionOrNull() is IOException
            )
            assertTrue(dirTarget.isDirectory)
            assertTrue(baseDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty().isEmpty())
        } finally {
            DevenPersistenceManager.atomicReplaceOverride = null
            DevenPersistenceManager.forceLegacyRenamePathForTest = false
            baseDir.deleteRecursively()
        }
    }

    @Test
    fun phase2_brokenSymlinkAndConcurrentReplacement_areSafe() {
        val rootDir = File(app.cacheDir, "w48_sym_${System.nanoTime()}").apply { mkdirs() }
        val baseDir = File(rootDir, "vault").apply { mkdirs() }
        try {
            val missingOutside = File(rootDir, "does_not_exist.md")
            val brokenLink = File(baseDir, "broken.md")
            val created = runCatching {
                Files.createSymbolicLink(brokenLink.toPath(), missingOutside.toPath())
                true
            }.getOrDefault(false)
            assumeTrue("Symlink creation unsupported in test env", created)

            val res = runCatching {
                DevenPersistenceManager.writeTextAtomically(baseDir, brokenLink, "SHOULD_REJECT")
            }
            assertTrue("Broken symlink must be rejected with SecurityException", res.exceptionOrNull() is SecurityException)
            assertFalse("Target outside baseDir must not be created", missingOutside.exists())

            // Concurrent replacement against a real target.
            val shared = File(baseDir, "concurrent.md")
            val pool = Executors.newFixedThreadPool(6)
            val gate = CountDownLatch(1)
            val done = CountDownLatch(6)
            val errors = CopyOnWriteArrayList<Throwable>()
            try {
                repeat(6) { tid ->
                    pool.submit {
                        try {
                            gate.await(5, TimeUnit.SECONDS)
                            repeat(8) { iter ->
                                val tag = "T${tid}_I${iter}"
                                DevenPersistenceManager.writeTextAtomically(baseDir, shared, "START_${tag}_END_$tag")
                                val read = shared.readText(Charsets.UTF_8)
                                assertTrue(read.startsWith("START_") && read.contains("_END_"))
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
                assertTrue("Unexpected concurrent errors: $errors", errors.isEmpty())
                assertTrue(baseDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty().isEmpty())
            } finally {
                pool.shutdownNow()
            }
        } finally {
            rootDir.deleteRecursively()
        }
    }

    // ─── Phase 3: Production Persistence Integration (Real Async Wiring) ────

    @Test
    fun phase3_productionWiring_asyncCommitFailureRetrySupersedeAndRestartRecovery() {
        // Keep real asynchronous debounce ON — no fake immediate sink!
        DevenPersistenceManager.asyncDebounceEnabled = true
        UnifiedAgentRuntime.snapshotRetryBackoffOverrideMs = 20L
        val errorEvents = CopyOnWriteArrayList<String>()
        DevenPersistenceManager.onPersistenceError = { key -> errorEvents.add(key) }

        app.wireRuntimePersistence()

        // 1. Trigger a real failure on first async commit after enqueue.
        val firstFailLatch = CountDownLatch(1)
        val retrySuccessLatch = CountDownLatch(1)
        val commitCalls = AtomicInteger(0)
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { ctx, json, ver ->
            val call = commitCalls.incrementAndGet()
            if (call == 1) {
                firstFailLatch.countDown()
                false // Fail durable commit once!
            } else {
                val ok = ctx.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, json)
                    .putLong("saved_unified_runtime_snapshot_version", ver)
                    .commit()
                if (ok) retrySuccessLatch.countDown()
                ok
            }
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "prod_agent",
                displayName = "Production Agent",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING),
                requiresHumanApprovalForSideEffects = false
            )
        )
        // Before debounce fires, state MUST remain dirty (QUEUED / scheduled, not persisted).
        assertTrue(UnifiedAgentRuntime.hasPendingSnapshot())

        // Flush immediately hands off to real async DevenPersistenceManager debounced queue -> still NOT durable.
        assertFalse(UnifiedAgentRuntime.flushSnapshot())
        assertTrue(UnifiedAgentRuntime.hasPendingSnapshot())
        assertEquals(SnapshotPersistStatus.QUEUED, UnifiedAgentRuntime.lastSnapshotPersistStatus)

        // Wait for real async debounce + failed commit -> then automatic bounded retry succeeds!
        assertTrue("First async commit must fire", firstFailLatch.await(5, TimeUnit.SECONDS))
        assertTrue("Automatic retry must durably commit after transient failure", retrySuccessLatch.await(5, TimeUnit.SECONDS))

        // Wait briefly for callback post-processing on persistenceScope thread.
        val cleanDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (UnifiedAgentRuntime.hasPendingSnapshot() && System.nanoTime() < cleanDeadline) {
            Thread.yield()
        }
        assertFalse("Dirty flag must clear after real async retry commits", UnifiedAgentRuntime.hasPendingSnapshot())
        assertEquals(SnapshotPersistStatus.PERSISTED, UnifiedAgentRuntime.lastSnapshotPersistStatus)
        assertTrue("onPersistenceError must have observed the initial commit failure", errorEvents.isNotEmpty())
        val vCommitted = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        assertTrue(vCommitted > 0L)
        assertTrue(DevenPersistenceManager.loadRuntimeSnapshotJson().contains("prod_agent"))

        // 2. Superseded rapid mutations converge to latest durable state with monotonic version.
        DevenPersistenceManager.runtimeSnapshotCommitOverride = null
        UnifiedAgentRuntime.transitionLifecycle("prod_agent", AgentLifecycleState.RUNNING)
        UnifiedAgentRuntime.transitionLifecycle("prod_agent", AgentLifecycleState.COMPLETED)
        UnifiedAgentRuntime.flushSnapshot()
        DevenPersistenceManager.flushPendingWritesNow()

        val vAfterBurst = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        assertTrue("Version must advance strictly after rapid burst ($vAfterBurst > $vCommitted)", vAfterBurst > vCommitted)
        assertTrue(DevenPersistenceManager.loadRuntimeSnapshotJson().contains("COMPLETED"))
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())

        // 3. Simulated process restart via exact production wireRuntimePersistence().
        UnifiedAgentRuntime.clearForTest()
        DevenPersistenceManager.resetWave47TestState()
        app.wireRuntimePersistence()

        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["prod_agent"]?.lifecycleState)
        assertEquals(vAfterBurst, UnifiedAgentRuntime.lastSnapshotPersistedVersion())

        // Next mutation after restart persists with version > vAfterBurst.
        UnifiedAgentRuntime.transitionLifecycle("prod_agent", AgentLifecycleState.PAUSED)
        UnifiedAgentRuntime.flushSnapshot()
        DevenPersistenceManager.flushPendingWritesNow()
        val vPostRestart = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        assertTrue("Post-restart version must stay monotonic ($vPostRestart > $vAfterBurst)", vPostRestart > vAfterBurst)
        assertTrue(DevenPersistenceManager.loadRuntimeSnapshotJson().contains("PAUSED"))
    }

    // ─── Phase 4: Persistence Queue Failure & Flush Semantics ────────────────

    @Test
    fun phase4_debouncedQueue_supersededAndFailedWritesDeliverExactOnceOutcomesAndFlushPreservesError() {
        DevenPersistenceManager.asyncDebounceEnabled = true
        val errorsSeen = CopyOnWriteArrayList<String>()
        DevenPersistenceManager.onPersistenceError = { key -> errorsSeen.add(key) }

        val v1Calls = AtomicInteger(0)
        val v1Msg = AtomicReference<String?>(null)
        val v2Calls = AtomicInteger(0)
        val v2Result = AtomicReference<Pair<Boolean, String?>?>(null)

        DevenPersistenceManager.runtimeSnapshotCommitOverride = { _, _, _ -> false }

        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"q":1}""", 1L) { ok, err ->
            v1Calls.incrementAndGet()
            assertFalse(ok)
            v1Msg.set(err)
        }
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"q":2}""", 2L) { ok, err ->
            v2Calls.incrementAndGet()
            v2Result.set(ok to err)
        }

        // Superseded v1 delivered exactly once immediately.
        assertEquals(1, v1Calls.get())
        assertTrue(v1Msg.get().orEmpty().contains("Superseded"))
        assertEquals(0, v2Calls.get())

        // Flushing drains v2, which fails -> flush must NOT hide error; v2 callback fires exactly once.
        DevenPersistenceManager.flushPendingWritesNow()
        assertEquals(1, v1Calls.get())
        assertEquals(1, v2Calls.get())
        assertEquals(false, v2Result.get()?.first)
        assertEquals(0L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertTrue(DevenPersistenceManager.lastFailedWriteKeys().contains(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON))
        assertNotNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON))
        assertTrue(errorsSeen.contains(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON))

        // Recovery write clears lastWriteErrorForKey.
        DevenPersistenceManager.runtimeSnapshotCommitOverride = null
        val v3Ok = AtomicReference<Boolean?>(null)
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"q":3}""", 3L) { ok, _ -> v3Ok.set(ok) }
        DevenPersistenceManager.flushPendingWritesNow()
        assertEquals(true, v3Ok.get())
        assertEquals(3L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON))
    }
}
