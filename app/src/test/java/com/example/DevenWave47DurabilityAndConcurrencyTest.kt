package com.example

import android.content.Context
import com.example.core.AgentCapability
import com.example.core.AgentLifecycleState
import com.example.core.AgentTaskRequest
import com.example.core.AgentTaskResult
import com.example.core.RegisteredAgentDescriptor
import com.example.core.SnapshotPersistOutcome
import com.example.core.SnapshotPersistStatus
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.data.PersistenceWriteStatus
import com.example.models.NotebookLmSourceBundle
import com.example.models.ObsidianVaultNote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave47DurabilityAndConcurrencyTest {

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

    private fun makeNote(id: String, title: String, body: String = "Body $id") = ObsidianVaultNote(
        id = id,
        title = title,
        folder = "01_Knowledge_Graph",
        tags = listOf("#w47"),
        wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
        yamlFrontmatter = "---\ntitle: $title\n---",
        markdownBody = body,
        syncTier = "LOCAL",
        updatedAt = "2026-12-25"
    )

    private fun makeBundle(id: String, doc: String = "# Bundle $id") = NotebookLmSourceBundle(
        id = id,
        title = "Bundle $id",
        sourceCount = 1,
        totalWords = 10,
        audioOverviewFocus = "General",
        citationsReady = true,
        compiledDocument = doc,
        podcastBriefingPrompt = "Brief",
        createdAt = "2026-12-25"
    )

    // ─── Phase 1: Snapshot Persistence Completion Contract ──────────────────

    @Test
    fun phase1_asyncQueuedDoesNotClearDirty_andFailureTriggersBoundedRetryUntilPersisted() {
        UnifiedAgentRuntime.snapshotRetryBackoffOverrideMs = 15L
        val submissions = AtomicInteger(0)
        val pendingCallback = AtomicReference<((SnapshotPersistOutcome) -> Unit)?>(null)
        val retryLatch = CountDownLatch(2)
        val finalPersistLatch = CountDownLatch(1)

        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 5_000L) { version, _, onComplete ->
            val attempt = submissions.incrementAndGet()
            onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.QUEUED))
            if (attempt == 1) {
                pendingCallback.set(onComplete)
            } else {
                // Succeed on retry #2
                onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.PERSISTED))
                finalPersistLatch.countDown()
            }
            if (attempt <= 2) {
                retryLatch.countDown()
            }
            assertTrue("Snapshot version must be positive", version > 0L)
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "worker",
                displayName = "Worker",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING),
                requiresHumanApprovalForSideEffects = false
            )
        )
        assertTrue("State change must mark snapshot dirty", UnifiedAgentRuntime.hasPendingSnapshot())

        // Flush hands off to async sink which only reports QUEUED.
        val flushedImmediately = UnifiedAgentRuntime.flushSnapshot()
        assertFalse("QUEUED must NOT report durable flush success", flushedImmediately)
        assertTrue("Dirty flag MUST stay true while QUEUED", UnifiedAgentRuntime.hasPendingSnapshot())
        assertEquals(0L, UnifiedAgentRuntime.lastSnapshotPersistedVersion())
        assertEquals(SnapshotPersistStatus.QUEUED, UnifiedAgentRuntime.lastSnapshotPersistStatus)

        // Calling flush again while same version is QUEUED does not duplicate submission.
        assertFalse(UnifiedAgentRuntime.flushSnapshot())
        assertEquals(1, submissions.get())

        // Async failure arrives -> stays dirty, records error, schedules bounded retry.
        pendingCallback.get()!!.invoke(
            SnapshotPersistOutcome(SnapshotPersistStatus.FAILED, "Disk busy")
        )
        assertTrue("Retry must execute asynchronously after failure", retryLatch.await(3, TimeUnit.SECONDS))
        assertTrue("Final retry must persist cleanly", finalPersistLatch.await(3, TimeUnit.SECONDS))
        assertFalse("Dirty flag clears only after PERSISTED", UnifiedAgentRuntime.hasPendingSnapshot())
        assertEquals(UnifiedAgentRuntime.currentSnapshotVersion(), UnifiedAgentRuntime.lastSnapshotPersistedVersion())
        assertEquals(SnapshotPersistStatus.PERSISTED, UnifiedAgentRuntime.lastSnapshotPersistStatus)
        assertNull(UnifiedAgentRuntime.lastSnapshotError)
        assertEquals(0, UnifiedAgentRuntime.snapshotRetryAttemptsUsed())
    }

    @Test
    fun phase1_persistentFailureStopsAtMaxBoundedRetries() {
        UnifiedAgentRuntime.snapshotRetryBackoffOverrideMs = 10L
        val submissions = AtomicInteger(0)
        val exhaustedLatch = CountDownLatch(4) // 1 initial + 3 retries

        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 5_000L) { _, _, onComplete ->
            submissions.incrementAndGet()
            onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.QUEUED))
            onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.FAILED, "Permanent IO error"))
            exhaustedLatch.countDown()
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "fail_worker",
                displayName = "Fail Worker",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING),
                requiresHumanApprovalForSideEffects = false
            )
        )
        assertFalse(UnifiedAgentRuntime.flushSnapshot())
        assertTrue("Expected initial attempt + 3 retries", exhaustedLatch.await(3, TimeUnit.SECONDS))
        assertEquals("Must stop strictly at MAX_SNAPSHOT_RETRIES (1 + 3 = 4)", 4, submissions.get())
        assertEquals(3, UnifiedAgentRuntime.snapshotRetryAttemptsUsed())
        assertFalse("No further retry should be scheduled once limit reached", UnifiedAgentRuntime.hasScheduledSnapshotTask())
        assertTrue(UnifiedAgentRuntime.hasPendingSnapshot())
        assertEquals(SnapshotPersistStatus.FAILED, UnifiedAgentRuntime.lastSnapshotPersistStatus)
        assertEquals("Permanent IO error", UnifiedAgentRuntime.lastSnapshotError)
    }

    @Test
    fun phase1_staleCompletionForOlderVersionIgnored_andNeverClearsNewerDirtyState() {
        val callbacks = CopyOnWriteArrayList<Pair<Long, (SnapshotPersistOutcome) -> Unit>>()
        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 5_000L) { version, _, onComplete ->
            onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.QUEUED))
            callbacks.add(version to onComplete)
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "stale_agent",
                displayName = "Stale Agent",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING),
                requiresHumanApprovalForSideEffects = false
            )
        )
        val v1 = UnifiedAgentRuntime.currentSnapshotVersion()
        assertFalse(UnifiedAgentRuntime.flushSnapshot())
        assertEquals(1, callbacks.size)

        // Mutate again before v1 finishes -> v2 is now latest.
        UnifiedAgentRuntime.transitionLifecycle("stale_agent", AgentLifecycleState.PAUSED)
        val v2 = UnifiedAgentRuntime.currentSnapshotVersion()
        assertTrue(v2 > v1)
        assertFalse(UnifiedAgentRuntime.flushSnapshot())
        assertEquals(2, callbacks.size)

        // v2 commits first.
        callbacks[1].second(SnapshotPersistOutcome(SnapshotPersistStatus.PERSISTED))
        assertEquals(v2, UnifiedAgentRuntime.lastSnapshotPersistedVersion())
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())

        // Stale FAILED callback for v1 arrives late -> must be ignored completely.
        callbacks[0].second(SnapshotPersistOutcome(SnapshotPersistStatus.FAILED, "Late v1 error"))
        assertEquals(v2, UnifiedAgentRuntime.lastSnapshotPersistedVersion())
        assertEquals(SnapshotPersistStatus.PERSISTED, UnifiedAgentRuntime.lastSnapshotPersistStatus)
        assertNull(UnifiedAgentRuntime.lastSnapshotError)
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())
    }

    @Test
    fun phase1_realPersistenceManagerIntegration_queuedVsCommittedVsCommitFailure_andRestartSeed() {
        // 1. Async debounce mode: QUEUED stays dirty until flushPendingWritesNow executes durable commit.
        DevenPersistenceManager.asyncDebounceEnabled = true
        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 5_000L) { version, json, onComplete ->
            onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.QUEUED))
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck(json, version) { ok, err ->
                onComplete(
                    SnapshotPersistOutcome(
                        status = if (ok) SnapshotPersistStatus.PERSISTED else SnapshotPersistStatus.FAILED,
                        errorMessage = err
                    )
                )
            }
        }
        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "dur_agent",
                displayName = "Durable Agent",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING),
                requiresHumanApprovalForSideEffects = false
            )
        )
        assertFalse("Queued async SharedPreferences write is NOT durable yet", UnifiedAgentRuntime.flushSnapshot())
        assertTrue(UnifiedAgentRuntime.hasPendingSnapshot())
        assertEquals(0L, UnifiedAgentRuntime.lastSnapshotPersistedVersion())

        // Simulate abrupt flush/drain before next state -> durable commit runs and clears dirty.
        DevenPersistenceManager.flushPendingWritesNow()
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())
        val persistedV1 = UnifiedAgentRuntime.lastSnapshotPersistedVersion()
        assertTrue(persistedV1 > 0L)
        assertEquals(persistedV1, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertTrue(DevenPersistenceManager.loadRuntimeSnapshotJson().contains("dur_agent"))

        // 2. Simulate SharedPreferences.commit() returning false -> stays dirty, previous snapshot intact!
        DevenPersistenceManager.asyncDebounceEnabled = false
        DevenPersistenceManager.runtimeSnapshotCommitOverride = { _, _, _ -> false }
        UnifiedAgentRuntime.snapshotRetryBackoffOverrideMs = 60_000L
        UnifiedAgentRuntime.transitionLifecycle("dur_agent", AgentLifecycleState.PAUSED)
        assertFalse(UnifiedAgentRuntime.flushSnapshot())
        assertTrue(UnifiedAgentRuntime.hasPendingSnapshot())
        assertEquals(persistedV1, UnifiedAgentRuntime.lastSnapshotPersistedVersion())
        assertEquals(persistedV1, DevenPersistenceManager.loadRuntimeSnapshotVersion())

        // 3. Simulate process restart: counters start at 0, seed from disk, next mutation persists cleanly!
        DevenPersistenceManager.runtimeSnapshotCommitOverride = null
        val diskVersion = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        val diskJson = DevenPersistenceManager.loadRuntimeSnapshotJson()
        UnifiedAgentRuntime.clearForTest()
        UnifiedAgentRuntime.importSnapshotJson(diskJson)
        UnifiedAgentRuntime.seedPersistedSnapshotVersion(diskVersion)
        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 0L) { version, json, onComplete ->
            onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.QUEUED))
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck(json, version) { ok, err ->
                onComplete(
                    SnapshotPersistOutcome(
                        status = if (ok) SnapshotPersistStatus.PERSISTED else SnapshotPersistStatus.FAILED,
                        errorMessage = err
                    )
                )
            }
        }
        UnifiedAgentRuntime.transitionLifecycle("dur_agent", AgentLifecycleState.COMPLETED)
        assertFalse("Post-restart mutation must advance past diskVersion and persist", UnifiedAgentRuntime.hasPendingSnapshot())
        assertTrue(DevenPersistenceManager.loadRuntimeSnapshotVersion() > diskVersion)
        assertTrue(DevenPersistenceManager.loadRuntimeSnapshotJson().contains("COMPLETED"))
    }

    // ─── Phase 2: Atomic & Symlink-Safe File Replacement ────────────────────

    @Test
    fun phase2_writeTextAtomically_createsReplacesPreservesOnFailure_andLeavesNoTempFiles() {
        val baseDir = File(app.cacheDir, "w47_atomic_${System.nanoTime()}").apply { mkdirs() }
        try {
            val target = File(baseDir, "note.md")
            DevenPersistenceManager.writeTextAtomically(baseDir, target, "first-version-سلام")
            assertEquals("first-version-سلام", target.readText(Charsets.UTF_8))

            DevenPersistenceManager.writeTextAtomically(baseDir, target, "second-version-updated")
            assertEquals("second-version-updated", target.readText(Charsets.UTF_8))

            // Inject atomic rename failure -> throws, preserves previous valid content, removes temp file!
            DevenPersistenceManager.atomicReplaceOverride = { _, _ -> false }
            val failure = runCatching {
                DevenPersistenceManager.writeTextAtomically(baseDir, target, "corrupted-or-uncommitted")
            }
            assertTrue(
                "Atomic rename failure must throw IOException instead of silently overwriting",
                failure.exceptionOrNull() is IOException
            )
            assertEquals("second-version-updated", target.readText(Charsets.UTF_8))
            val leftoverTmp = baseDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
            assertTrue("No temporary files may remain after failure: $leftoverTmp", leftoverTmp.isEmpty())
        } finally {
            DevenPersistenceManager.atomicReplaceOverride = null
            baseDir.deleteRecursively()
        }
    }

    @Test
    fun phase2_writeTextAtomically_rejectsSymlinkEscapeAndOutOfDirTargets() {
        val rootDir = File(app.cacheDir, "w47_symlink_${System.nanoTime()}").apply { mkdirs() }
        val baseDir = File(rootDir, "vault").apply { mkdirs() }
        val outsideFile = File(rootDir, "outside_secret.md").apply { writeText("DO_NOT_TOUCH") }
        try {
            // Out-of-directory target via traversal path
            val traversal = File(baseDir, "../outside_secret.md")
            val traversalRes = runCatching {
                DevenPersistenceManager.writeTextAtomically(baseDir, traversal, "evil")
            }
            assertTrue("Parent traversal must fail with SecurityException", traversalRes.exceptionOrNull() is SecurityException)
            assertEquals("DO_NOT_TOUCH", outsideFile.readText(Charsets.UTF_8))

            // Symlink inside baseDir pointing outside baseDir
            val linkFile = File(baseDir, "escape_link.md")
            val symlinkCreated = runCatching {
                Files.createSymbolicLink(linkFile.toPath(), outsideFile.toPath())
                true
            }.getOrDefault(false)
            assumeTrue("Filesystem does not permit creating symbolic links in test env", symlinkCreated)

            val symlinkRes = runCatching {
                DevenPersistenceManager.writeTextAtomically(baseDir, linkFile, "OVERWRITTEN")
            }
            assertTrue("Symlink destination must fail with SecurityException", symlinkRes.exceptionOrNull() is SecurityException)
            assertEquals("DO_NOT_TOUCH", outsideFile.readText(Charsets.UTF_8))

            // Orphan cleanup must also not delete symlinked .md files or their targets.
            val note = makeNote("n1", "SafeNote", "Valid content")
            val syncRes = DevenPersistenceManager.syncObsidianVaultMarkdownFilesDetailed(baseDir, listOf(note))
            assertEquals(PersistenceWriteStatus.COMPLETED, syncRes.status)
            assertTrue("Symlink file should not be pruned as regular file", Files.isSymbolicLink(linkFile.toPath()))
            assertEquals("DO_NOT_TOUCH", outsideFile.readText(Charsets.UTF_8))
        } finally {
            rootDir.deleteRecursively()
        }
    }

    @Test
    fun phase2_writeTextAtomically_concurrentWritersNeverCorruptOrLeaveTempFiles() {
        val baseDir = File(app.cacheDir, "w47_conc_${System.nanoTime()}").apply { mkdirs() }
        val target = File(baseDir, "shared.md")
        val threadCount = 8
        val iterationsPerThread = 10
        val pool = Executors.newFixedThreadPool(threadCount)
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(threadCount)
        val errors = CopyOnWriteArrayList<Throwable>()

        try {
            repeat(threadCount) { tid ->
                pool.submit {
                    try {
                        startGate.await(5, TimeUnit.SECONDS)
                        repeat(iterationsPerThread) { iter ->
                            val marker = "PAYLOAD_T${tid}_I${iter}_"
                            val content = "$marker${"X".repeat(256)}_END_$marker"
                            DevenPersistenceManager.writeTextAtomically(baseDir, target, content)
                            val read = target.readText(Charsets.UTF_8)
                            assertTrue(
                                "Read must always see a complete atomic payload, saw length=${read.length}",
                                read.startsWith("PAYLOAD_T") && read.contains("_END_PAYLOAD_T")
                            )
                        }
                    } catch (t: Throwable) {
                        errors.add(t)
                    } finally {
                        doneGate.countDown()
                    }
                }
            }
            startGate.countDown()
            assertTrue("Concurrent writers must finish", doneGate.await(15, TimeUnit.SECONDS))
            assertTrue("Expected zero errors during concurrent atomic writes: $errors", errors.isEmpty())
            val leftoverTmp = baseDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
            assertTrue("Expected zero leftover temp files: $leftoverTmp", leftoverTmp.isEmpty())
        } finally {
            pool.shutdownNow()
            baseDir.deleteRecursively()
        }
    }

    // ─── Phase 3: Persistence Result Accounting ─────────────────────────────

    @Test
    fun phase3_obsidianMetadataFailure_isReportedExplicitlyWithoutFakeFailedFileCount() {
        val notes = listOf(makeNote("n1", "One"), makeNote("n2", "Two"))

        // Case A: All files succeed, SharedPreferences commit() fails -> PARTIAL, failedCount=0, metadataSucceeded=false.
        DevenPersistenceManager.obsidianMetadataCommitOverride = { _, _ -> false }
        val metaFail = DevenPersistenceManager.writeObsidianVaultFilesDetailed(notes)
        assertEquals(PersistenceWriteStatus.PARTIAL, metaFail.status)
        assertEquals(2, metaFail.requestedCount)
        assertEquals(2, metaFail.succeededCount)
        assertEquals(0, metaFail.failedCount)
        assertTrue(metaFail.metadataRequired)
        assertFalse(metaFail.metadataSucceeded)
        assertNotNull(metaFail.metadataError)
        assertFalse(metaFail.isFullySucceeded)

        // Case B: 1 file blocked + metadata succeeds -> PARTIAL, failedCount=1, metadataSucceeded=true.
        DevenPersistenceManager.obsidianMetadataCommitOverride = null
        val vaultDir = File(app.filesDir, "obsidian_vault").apply { mkdirs() }
        val blocker = File(vaultDir, DevenPersistenceManager.buildSafeVaultFileName(notes[1])).apply {
            if (isFile) delete()
            assertTrue(mkdirs())
        }
        val partialFile = DevenPersistenceManager.writeObsidianVaultFilesDetailed(notes)
        assertEquals(PersistenceWriteStatus.PARTIAL, partialFile.status)
        assertEquals(1, partialFile.succeededCount)
        assertEquals(1, partialFile.failedCount)
        assertTrue(partialFile.metadataSucceeded)
        assertFalse(partialFile.isFullySucceeded)

        // Case C: All files blocked + metadata fails -> FAILED, succeededCount=0, failedCount=2, metadataSucceeded=false.
        val blocker1 = File(vaultDir, DevenPersistenceManager.buildSafeVaultFileName(notes[0])).apply {
            if (isFile) delete()
            assertTrue(mkdirs())
        }
        DevenPersistenceManager.obsidianMetadataCommitOverride = { _, _ -> false }
        val totalFail = DevenPersistenceManager.writeObsidianVaultFilesDetailed(notes)
        assertEquals(PersistenceWriteStatus.FAILED, totalFail.status)
        assertEquals(0, totalFail.succeededCount)
        assertEquals(2, totalFail.failedCount)
        assertFalse(totalFail.metadataSucceeded)
        assertFalse(totalFail.isFullySucceeded)

        // Case D: Unblock & succeed -> COMPLETED, isFullySucceeded=true.
        blocker.deleteRecursively()
        blocker1.deleteRecursively()
        DevenPersistenceManager.obsidianMetadataCommitOverride = null
        val ok = DevenPersistenceManager.writeObsidianVaultFilesDetailed(notes)
        assertEquals(PersistenceWriteStatus.COMPLETED, ok.status)
        assertEquals(2, ok.succeededCount)
        assertEquals(0, ok.failedCount)
        assertTrue(ok.metadataSucceeded)
        assertTrue(ok.isFullySucceeded)
    }

    // ─── Phase 4: Retry, Superseded Writes & Stale Guard Semantics ──────────

    @Test
    fun phase4_vaultAndNotebookLmRetries_areBoundedAndRejectStaleGeneration() {
        // Obsidian vault retry bounded to 3 attempts
        val vNotes = listOf(makeNote("v1", "Gen1Note"))
        val vaultDir = File(app.filesDir, "obsidian_vault").apply { mkdirs() }
        val vaultBlocker = File(vaultDir, DevenPersistenceManager.buildSafeVaultFileName(vNotes[0])).apply { mkdirs() }
        val initial = DevenPersistenceManager.writeObsidianVaultFilesDetailed(vNotes)
        assertFalse(initial.isFullySucceeded)
        val attempts = AtomicInteger(0)
        DevenPersistenceManager.obsidianMetadataCommitOverride = { _, _ ->
            attempts.incrementAndGet()
            false
        }
        repeat(5) {
            DevenPersistenceManager.retryLastFailedVaultWrite()
        }
        assertEquals("Vault retry must stop after MAX_FILE_RETRY_ATTEMPTS=3", 3, attempts.get())
        vaultBlocker.deleteRecursively()
        DevenPersistenceManager.obsidianMetadataCommitOverride = null

        // Stale retry refused after newer write succeeds
        val newerNote = listOf(makeNote("v2", "Gen2Newer"))
        val newerRes = DevenPersistenceManager.writeObsidianVaultFilesDetailed(newerNote)
        assertTrue(newerRes.isFullySucceeded)
        assertNull("Superseded vault failure must not retry over newer data", DevenPersistenceManager.retryLastFailedVaultWrite())

        // NotebookLM bundle retry bounded & rejects stale generation
        val b1 = listOf(makeBundle("b1"))
        val bundleDir = File(app.filesDir, "notebooklm_bundles").apply { mkdirs() }
        val bBlocker = File(bundleDir, "b1_source_pack.md").apply { mkdirs() }
        val bFail = DevenPersistenceManager.writeNotebookLmBundleFilesDetailed(b1)
        assertEquals(PersistenceWriteStatus.FAILED, bFail.status)
        val bAttempts = AtomicInteger(0)
        DevenPersistenceManager.atomicReplaceOverride = { _, _ ->
            bAttempts.incrementAndGet()
            false
        }
        bBlocker.deleteRecursively()
        repeat(5) {
            DevenPersistenceManager.retryLastFailedNotebookLmWrite()
        }
        assertEquals("NotebookLM retry must stop after MAX_FILE_RETRY_ATTEMPTS=3", 3, bAttempts.get())
        DevenPersistenceManager.atomicReplaceOverride = null
        val bNewer = DevenPersistenceManager.writeNotebookLmBundleFilesDetailed(listOf(makeBundle("b2")))
        assertTrue(bNewer.isFullySucceeded)
        assertNull(DevenPersistenceManager.retryLastFailedNotebookLmWrite())
    }

    @Test
    fun phase4_supersededDebouncedSnapshotInvokesCallback_andStaleVersionRejected() {
        // 1. Superseded debounced snapshot invokes onComplete(false, ...) instead of hanging silently.
        DevenPersistenceManager.asyncDebounceEnabled = true
        val v1Result = AtomicReference<Pair<Boolean, String?>?>(null)
        val v2Result = AtomicReference<Pair<Boolean, String?>?>(null)

        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":1}""", 1L) { ok, err ->
            v1Result.set(ok to err)
        }
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":2}""", 2L) { ok, err ->
            v2Result.set(ok to err)
        }
        assertNotNull("Superseded callback must fire immediately", v1Result.get())
        assertFalse(v1Result.get()!!.first)
        assertTrue(v1Result.get()!!.second.orEmpty().contains("Superseded"))

        DevenPersistenceManager.flushPendingWritesNow()
        assertEquals(true, v2Result.get()?.first)
        assertEquals(2L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":2}""", DevenPersistenceManager.loadRuntimeSnapshotJson())

        // 2. Older snapshot version cannot overwrite newer persisted version.
        DevenPersistenceManager.asyncDebounceEnabled = false
        val staleResult = AtomicReference<Pair<Boolean, String?>?>(null)
        DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck("""{"v":1,"stale":true}""", 1L) { ok, err ->
            staleResult.set(ok to err)
        }
        assertEquals(false, staleResult.get()?.first)
        assertTrue(staleResult.get()?.second.orEmpty().contains("stale", ignoreCase = true))
        assertEquals(2L, DevenPersistenceManager.loadRuntimeSnapshotVersion())
        assertEquals("""{"v":2}""", DevenPersistenceManager.loadRuntimeSnapshotJson())
    }

    // ─── Phase 5: Deterministic Concurrent Agent Lifecycle Verification ───────

    @Test
    fun phase5_concurrentTasksOnSingleAgent_lifecycleTransitionsAndSnapshotsStayConsistent() = runBlocking {
        val capturedSnapshots = CopyOnWriteArrayList<String>()
        UnifiedAgentRuntime.attachSnapshotPersistenceSink(debounceMs = 0L) { _, json, onComplete ->
            capturedSnapshots.add(json)
            onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.PERSISTED))
        }

        val gateA = CompletableDeferred<Unit>()
        val gateB = CompletableDeferred<Unit>()
        val gateC = CompletableDeferred<Unit>()
        val gateD = CompletableDeferred<Unit>()
        val startedA = CompletableDeferred<Unit>()
        val startedB = CompletableDeferred<Unit>()
        val startedC = CompletableDeferred<Unit>()
        val startedD = CompletableDeferred<Unit>()

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "conc",
                displayName = "Concurrent Agent",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING),
                requiresHumanApprovalForSideEffects = false
            )
        ) { req ->
            when (req.taskId) {
                "taskA" -> {
                    startedA.complete(Unit)
                    gateA.await()
                    AgentTaskResult(req.taskId, req.correlationId, req.targetAgentId, true, "A done", AgentLifecycleState.COMPLETED)
                }
                "taskB" -> {
                    startedB.complete(Unit)
                    gateB.await()
                    AgentTaskResult(req.taskId, req.correlationId, req.targetAgentId, true, "B done", AgentLifecycleState.COMPLETED)
                }
                "taskC" -> {
                    startedC.complete(Unit)
                    gateC.await()
                    throw IllegalStateException("Task C boom")
                }
                "taskD" -> {
                    startedD.complete(Unit)
                    gateD.await()
                    throw CancellationException("Task D cancelled")
                }
                else -> error("Unexpected task ${req.taskId}")
            }
        }

        val jobA = async(Dispatchers.Default) {
            UnifiedAgentRuntime.dispatchTask(
                AgentTaskRequest(taskId = "taskA", correlationId = "corrA", targetAgentId = "conc", projectId = "p1", objective = "A")
            )
        }
        val jobB = async(Dispatchers.Default) {
            UnifiedAgentRuntime.dispatchTask(
                AgentTaskRequest(taskId = "taskB", correlationId = "corrB", targetAgentId = "conc", projectId = "p1", objective = "B")
            )
        }

        withTimeout(5_000) {
            startedA.await()
            startedB.await()
        }
        assertEquals(2, UnifiedAgentRuntime.activeTasksForAgent("conc").size)
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["conc"]?.lifecycleState)

        // Complete taskA while taskB remains RUNNING -> aggregate stays RUNNING, snapshot persisted.
        val snapsBeforeA = capturedSnapshots.size
        gateA.complete(Unit)
        val resA = withTimeout(5_000) { jobA.await() }
        assertTrue(resA.succeeded)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.taskState("taskA"))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState("taskB"))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["conc"]?.lifecycleState)
        assertTrue("Snapshot must be persisted on taskA completion while sibling runs", capturedSnapshots.size > snapsBeforeA)

        // Launch taskC which fails while taskB remains RUNNING -> aggregate stays RUNNING.
        val jobC = async(Dispatchers.Default) {
            UnifiedAgentRuntime.dispatchTask(
                AgentTaskRequest(taskId = "taskC", correlationId = "corrC", targetAgentId = "conc", projectId = "p1", objective = "C")
            )
        }
        withTimeout(5_000) { startedC.await() }
        val snapsBeforeC = capturedSnapshots.size
        gateC.complete(Unit)
        val resC = withTimeout(5_000) { jobC.await() }
        assertFalse(resC.succeeded)
        assertEquals(AgentLifecycleState.FAILED, UnifiedAgentRuntime.taskState("taskC"))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState("taskB"))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["conc"]?.lifecycleState)
        assertTrue("Snapshot must be persisted on taskC failure while sibling runs", capturedSnapshots.size > snapsBeforeC)

        // Launch taskD which cancels while taskB remains RUNNING -> aggregate stays RUNNING.
        val jobD = async(Dispatchers.Default) {
            runCatching {
                UnifiedAgentRuntime.dispatchTask(
                    AgentTaskRequest(taskId = "taskD", correlationId = "corrD", targetAgentId = "conc", projectId = "p1", objective = "D")
                )
            }
        }
        withTimeout(5_000) { startedD.await() }
        val snapsBeforeD = capturedSnapshots.size
        gateD.complete(Unit)
        val resD = withTimeout(5_000) { jobD.await() }
        assertTrue(resD.exceptionOrNull() is CancellationException)
        assertEquals(AgentLifecycleState.STOPPED, UnifiedAgentRuntime.taskState("taskD"))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState("taskB"))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["conc"]?.lifecycleState)
        assertTrue("Snapshot must be persisted on taskD cancel while sibling runs", capturedSnapshots.size > snapsBeforeD)

        // Stale duplicate completion for taskA and mismatched correlationId for taskB must both be rejected.
        assertFalse(
            UnifiedAgentRuntime.completeAsyncTask(
                "conc", "corrA", "taskA", "p1", AgentLifecycleState.FAILED, "stale", "stale"
            )
        )
        assertFalse(
            UnifiedAgentRuntime.completeAsyncTask(
                "conc", "wrong_corr", "taskB", "p1", AgentLifecycleState.FAILED, "bad", "bad"
            )
        )
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState("taskB"))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["conc"]?.lifecycleState)

        // Complete taskB -> aggregate transitions to COMPLETED and final snapshot captures COMPLETED.
        gateB.complete(Unit)
        val resB = withTimeout(5_000) { jobB.await() }
        assertTrue(resB.succeeded)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.taskState("taskB"))
        assertEquals(0, UnifiedAgentRuntime.activeTasksForAgent("conc").size)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["conc"]?.lifecycleState)
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())
        assertTrue(capturedSnapshots.last().contains("\"lifecycleState\":\"COMPLETED\""))
    }
}
