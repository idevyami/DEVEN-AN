package com.example

import android.content.Context
import android.os.Looper
import com.example.core.SnapshotPersistOutcome
import com.example.core.SnapshotPersistStatus
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.models.ObsidianVaultNote
import com.example.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave51ReactiveHealthAndRetryTest {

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
    fun healthRevisionAndViewModelStateFlow_updateReactivelyWithoutUiStateChange() {
        val viewModel = MainViewModel()
        val deadlineMs = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadlineMs &&
            (DevenPersistenceManager.lastObsidianVaultWriteResult == null ||
                DevenPersistenceManager.lastNotebookLmWriteResult == null)
        ) {
            Thread.sleep(20L)
            shadowOf(Looper.getMainLooper()).idle()
        }
        DevenPersistenceManager.flushPendingWritesNow()
        shadowOf(Looper.getMainLooper()).idle()

        val initialBanner = viewModel.uiState.value.lastStatusBanner
        val initialRev = DevenPersistenceManager.healthRevision.value
        assertFalse(viewModel.persistenceHealth.value.hasAnyIssue)

        // Detach the legacy banner callback so the test proves persistenceHealth reacts strictly
        // via StateFlow (healthRevision) even when uiState.lastStatusBanner never changes.
        DevenPersistenceManager.onPersistenceError = null
        // Force a real Vault metadata commit failure directly inside DevenPersistenceManager.
        DevenPersistenceManager.obsidianMetadataCommitOverride = { _, _ -> false }
        val note = ObsidianVaultNote(
            id = "w51_note_1",
            title = "Reactive Health Check",
            folder = "Specs",
            tags = listOf("wave51"),
            wikiLinks = emptyList(),
            yamlFrontmatter = "---\ntitle: Reactive\n---",
            markdownBody = "body",
            syncTier = "Local",
            updatedAt = "now"
        )
        val failRes = DevenPersistenceManager.writeObsidianVaultFilesDetailed(listOf(note))
        assertFalse(failRes.isFullySucceeded)
        assertTrue(DevenPersistenceManager.healthRevision.value > initialRev)
        assertNotNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_OBSIDIAN_VAULT_WRITE_ERROR))

        // Idle main looper so viewModel's combine observer processes healthRevision emission.
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(initialBanner, viewModel.uiState.value.lastStatusBanner)
        assertTrue(viewModel.persistenceHealth.value.hasAnyIssue)
        assertNotNull(viewModel.persistenceHealth.value.vaultWriteWarning)

        // Retry while still failing -> error must remain visible and NOT be cleared falsely.
        viewModel.retryFailedPersistenceWrites()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.persistenceHealth.value.hasAnyIssue)
        assertNotNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_OBSIDIAN_VAULT_WRITE_ERROR))

        // Now allow commit to succeed -> retry must persist and clear health error reactively.
        DevenPersistenceManager.obsidianMetadataCommitOverride = null
        viewModel.retryFailedPersistenceWrites()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(DevenPersistenceManager.lastWriteErrorForKey(DevenPersistenceManager.KEY_OBSIDIAN_VAULT_WRITE_ERROR))
        assertNull(viewModel.persistenceHealth.value.vaultWriteWarning)
        assertFalse(viewModel.persistenceHealth.value.hasAnyIssue)
    }

    @Test
    fun unifiedAgentRuntime_snapshotHealthRevisionEmitsOnDirtyFailureAndRecovery() {
        val startRev = UnifiedAgentRuntime.snapshotHealthRevision.value
        val shouldFail = java.util.concurrent.atomic.AtomicBoolean(true)
        var queuedRevSeen = -1L
        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 0L) { _, _, onOutcome ->
            onOutcome(SnapshotPersistOutcome(SnapshotPersistStatus.QUEUED))
            queuedRevSeen = UnifiedAgentRuntime.snapshotHealthRevision.value
            if (shouldFail.get()) {
                onOutcome(SnapshotPersistOutcome(SnapshotPersistStatus.FAILED, "Simulated disk error"))
            } else {
                onOutcome(SnapshotPersistOutcome(SnapshotPersistStatus.PERSISTED))
            }
        }

        UnifiedAgentRuntime.registerAgent(
            com.example.core.RegisteredAgentDescriptor(
                agentId = "w51_agent",
                displayName = "W51",
                capabilities = setOf(com.example.core.AgentCapability.MCP_TOOLS)
            )
        )
        val afterFailRev = UnifiedAgentRuntime.snapshotHealthRevision.value
        assertTrue("snapshotHealthRevision must advance on QUEUED", queuedRevSeen > startRev)
        assertTrue("snapshotHealthRevision must advance on failure after QUEUED", afterFailRev > queuedRevSeen)
        assertEquals("Simulated disk error", UnifiedAgentRuntime.lastSnapshotError)
        assertTrue(UnifiedAgentRuntime.hasPendingSnapshot())

        shouldFail.set(false)
        assertTrue(UnifiedAgentRuntime.flushSnapshot())
        assertTrue("snapshotHealthRevision must advance on recovery", UnifiedAgentRuntime.snapshotHealthRevision.value > afterFailRev)
        assertNull(UnifiedAgentRuntime.lastSnapshotError)
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())
    }

    @Test
    fun perCallSyncAsyncMode_doesNotMutateGlobalDebounceFlagUnderConcurrency() {
        // Keep global flag true the entire time while forcing odd versions through Sync path.
        DevenPersistenceManager.asyncDebounceEnabled = true
        val versions = (1L..20L).toList().shuffled()
        val pool = Executors.newFixedThreadPool(6)
        val gate = CountDownLatch(1)
        val done = CountDownLatch(versions.size)
        val callbacks = AtomicInteger(0)
        val errors = CopyOnWriteArrayList<Throwable>()

        try {
            versions.forEach { ver ->
                pool.submit {
                    try {
                        gate.await(5, TimeUnit.SECONDS)
                        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck(
                            rawJson = """{"w51":$ver}""",
                            version = ver,
                            useAsync = (ver % 2L == 0L)
                        ) { _, _ -> callbacks.incrementAndGet() }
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
            assertTrue("Global flag must stay untouched", DevenPersistenceManager.asyncDebounceEnabled)
            assertEquals(versions.size, callbacks.get())
            assertEquals(20L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
            assertEquals("""{"w51":20}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
        } finally {
            pool.shutdownNow()
        }
    }
}
