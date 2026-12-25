package com.example

import android.content.Context
import com.example.core.AgentCapability
import com.example.core.AgentLifecycleState
import com.example.core.AgentReadinessState
import com.example.core.AgentTaskRequest
import com.example.core.AgentTaskResult
import com.example.core.RegisteredAgentDescriptor
import com.example.core.SharedToolInvocationRequest
import com.example.core.SharedToolRegistry
import com.example.core.ToolAvailabilityStatus
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.data.DevenPromptAndEvaluationEngine
import com.example.data.PersistenceWriteStatus
import com.example.data.UserAppPreferences
import com.example.models.AiResponseStyle
import com.example.models.DisplayDensityMode
import com.example.models.MainUiState
import com.example.models.McpServerNode
import com.example.models.McpToolSpec
import com.example.models.NotebookLmSourceBundle
import com.example.models.ObsidianVaultNote
import com.example.viewmodel.MainUnifiedRuntimeBinder
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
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
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave46RemediationTest {

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        DevenPersistenceManager.asyncDebounceEnabled = false
        DevenPersistenceManager.onPersistenceError = null
        app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences(DevenPersistenceManager.PREFS_APP_SETTINGS, Context.MODE_PRIVATE).edit().clear().commit()
        UnifiedAgentRuntime.clearForTest()
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L, sink = null)
        MainUnifiedRuntimeBinder.attachAppContext(app)
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.flushPendingWritesNow()
        DevenPersistenceManager.asyncDebounceEnabled = true
        DevenPersistenceManager.onPersistenceError = null
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L, sink = null)
        UnifiedAgentRuntime.clearForTest()
    }

    private fun makeNote(id: String, title: String, body: String = "Body $id") = ObsidianVaultNote(
        id = id,
        title = title,
        folder = "01_Knowledge_Graph",
        tags = listOf("#test"),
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

    // ─── Phase 1: Persistence Write Accuracy & Retry Safety ─────────────────

    @Test
    fun phase1_syncObsidianVaultDetailed_reportsFailedPartialAndRecoversOnRetry() {
        val base = File(app.cacheDir, "w46_vault_${System.nanoTime()}").apply { mkdirs() }
        try {
            // 1. Directory unavailable (regular file blocks dir path) -> FAILED
            val fileAsDir = File(base, "not_a_dir").apply { writeText("blocker") }
            val n1 = makeNote("n1", "Alpha")
            val n2 = makeNote("n2", "Beta")
            val failedRes = DevenPersistenceManager.syncObsidianVaultMarkdownFilesDetailed(fileAsDir, listOf(n1, n2))
            assertEquals(PersistenceWriteStatus.FAILED, failedRes.status)
            assertEquals(0, failedRes.succeededCount)
            assertEquals(2, failedRes.failedCount)
            assertEquals(listOf("n1", "n2"), failedRes.failedItems)
            assertNotNull(failedRes.errorMessage)

            // 2. Partial failure (one target path blocked by directory) -> PARTIAL + no leftover .tmp files
            val vaultDir = File(base, "vault").apply { mkdirs() }
            val blockedPath = File(vaultDir, DevenPersistenceManager.buildSafeVaultFileName(n2)).apply { mkdirs() }
            val partialRes = DevenPersistenceManager.syncObsidianVaultMarkdownFilesDetailed(vaultDir, listOf(n1, n2))
            assertEquals(PersistenceWriteStatus.PARTIAL, partialRes.status)
            assertEquals(1, partialRes.succeededCount)
            assertEquals(1, partialRes.failedCount)
            assertEquals(listOf("n2"), partialRes.failedItems)
            assertTrue(File(vaultDir, "Alpha.md").isFile)
            assertTrue(vaultDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

            // 3. Clear blocker and retry -> COMPLETED with no duplicates
            blockedPath.deleteRecursively()
            val retryRes = DevenPersistenceManager.syncObsidianVaultMarkdownFilesDetailed(vaultDir, listOf(n1, n2))
            assertEquals(PersistenceWriteStatus.COMPLETED, retryRes.status)
            assertEquals(2, retryRes.succeededCount)
            assertEquals(0, retryRes.failedCount)
            assertEquals(2, vaultDir.listFiles().orEmpty().count { it.extension == "md" })
        } finally {
            base.deleteRecursively()
        }
    }

    @Test
    fun phase1_writeObsidianVaultDetailed_reportsQueuedAsyncAndRetriesFailedWrite() {
        val vaultDir = File(app.filesDir, "obsidian_vault").apply { deleteRecursively() }
        vaultDir.mkdirs()
        val n1 = makeNote("n_ok", "OkNote")
        val n2 = makeNote("n_blk", "BlkNote")
        val blocker = File(vaultDir, DevenPersistenceManager.buildSafeVaultFileName(n2)).apply { mkdirs() }

        try {
            // Sync failure captured for retry
            DevenPersistenceManager.asyncDebounceEnabled = false
            val partial = DevenPersistenceManager.writeObsidianVaultFilesDetailed(listOf(n1, n2))
            assertEquals(PersistenceWriteStatus.PARTIAL, partial.status)
            assertEquals(1, partial.succeededCount)

            // Retry recovers cleanly
            blocker.deleteRecursively()
            val retried = DevenPersistenceManager.retryLastFailedVaultWrite()
            assertNotNull(retried)
            assertEquals(PersistenceWriteStatus.COMPLETED, retried?.status)
            assertEquals(2, retried?.succeededCount)

            // Async mode returns QUEUED truthfully (0 confirmed on disk until flush)
            DevenPersistenceManager.asyncDebounceEnabled = true
            val queued = DevenPersistenceManager.writeObsidianVaultFilesDetailed(listOf(n1))
            assertEquals(PersistenceWriteStatus.QUEUED, queued.status)
            assertEquals(1, queued.requestedCount)
            assertEquals(0, queued.succeededCount)
            DevenPersistenceManager.flushPendingWritesNow()
            assertEquals(PersistenceWriteStatus.COMPLETED, DevenPersistenceManager.lastObsidianVaultWriteResult?.status)
        } finally {
            vaultDir.deleteRecursively()
        }
    }

    @Test
    fun phase1_writeNotebookLmBundlesToDir_neverReportsFakeSuccessOnFailure() {
        val base = File(app.cacheDir, "w46_nb_${System.nanoTime()}").apply { mkdirs() }
        try {
            val fileAsDir = File(base, "blocked_dir").apply { writeText("x") }
            val b1 = makeBundle("b1")
            val b2 = makeBundle("b2")
            val failRes = DevenPersistenceManager.writeNotebookLmBundleFilesToDir(fileAsDir, listOf(b1, b2))
            assertEquals(PersistenceWriteStatus.FAILED, failRes.status)
            assertEquals(0, failRes.succeededCount)
            assertEquals(2, failRes.failedCount)

            val bundleDir = File(base, "bundles").apply { mkdirs() }
            File(bundleDir, "b2_source_pack.md").mkdirs()
            val partialRes = DevenPersistenceManager.writeNotebookLmBundleFilesToDir(bundleDir, listOf(b1, b2))
            assertEquals(PersistenceWriteStatus.PARTIAL, partialRes.status)
            assertEquals(1, partialRes.succeededCount)
            assertEquals(listOf("b2"), partialRes.failedItems)
        } finally {
            base.deleteRecursively()
        }
    }

    // ─── Phase 2: Backup & Privacy Rules ────────────────────────────────────

    @Test
    fun phase2_backupRulesExcludePrivateVaultAndAllowOnlyAppPreferences() {
        val backupXml = File("src/main/res/xml/backup_rules.xml").readText()
        assertTrue(backupXml.contains("""<include domain="sharedpref" path="deven_app_preferences.xml" />"""))
        assertFalse(backupXml.contains("""path="deven_hybrid_vault_prefs.xml""""))
        assertFalse(backupXml.contains("""path="deven_teach_mode_registry"""))

        val extractionXml = File("src/main/res/xml/data_extraction_rules.xml").readText()
        assertTrue(extractionXml.contains("""<include domain="sharedpref" path="deven_app_preferences.xml" />"""))
        assertFalse(extractionXml.contains("""path="deven_hybrid_vault_prefs.xml""""))
        assertFalse(extractionXml.contains("""path="deven_teach_mode_registry"""))
    }

    @Test
    fun phase2_uiPreferencesMigrateIdempotentlyAndPrivateKeysStayInVaultPrefs() {
        val legacySp = app.getSharedPreferences(DevenPersistenceManager.PREFS_NAME, Context.MODE_PRIVATE)
        val settingsSp = app.getSharedPreferences(DevenPersistenceManager.PREFS_APP_SETTINGS, Context.MODE_PRIVATE)

        // Seed legacy vault prefs with mixed UI + device-local + private data
        legacySp.edit()
            .putBoolean("pref_is_dark_theme", false)
            .putBoolean("pref_is_persian", false)
            .putBoolean("pref_is_advanced_pro_mode", true)
            .putString("pref_active_command_route", "WORKFLOWS")
            .putString("pref_active_project_id", "proj_secret_1")
            .putBoolean("pref_has_completed_onboarding", true)
            .putString("pref_ai_response_style", AiResponseStyle.CONCISE.name)
            .putBoolean("pref_is_developer_diagnostics_enabled", true)
            .putBoolean("pref_accessibility_disclosure_accepted", true)
            .putString("pref_wave19_display_density", DisplayDensityMode.COMPACT.name)
            .putString("saved_workspace_projects_json", "[{\"id\":\"proj_secret_1\"}]")
            .commit()

        val loaded = DevenPersistenceManager.loadUserPreferences()
        assertFalse(loaded.isDarkTheme)
        assertFalse(loaded.isPersian)
        assertTrue(loaded.isAdvancedProMode)
        assertEquals("WORKFLOWS", loaded.activeCommandRouteName)
        assertEquals("proj_secret_1", loaded.activeProjectId)
        assertTrue(loaded.hasCompletedOnboarding)
        assertEquals(AiResponseStyle.CONCISE.name, loaded.aiResponseStyleName)
        assertTrue(loaded.isDeveloperDiagnosticsEnabled)
        assertTrue(loaded.accessibilityDisclosureAccepted)
        assertEquals(DisplayDensityMode.COMPACT, DevenPersistenceManager.loadDisplayDensityMode())

        // Verify sensitive/device-local keys are NOT copied into backup-eligible prefs
        assertFalse(settingsSp.contains("saved_workspace_projects_json"))
        assertFalse(settingsSp.contains("pref_active_project_id"))
        assertFalse(settingsSp.contains("pref_accessibility_disclosure_accepted"))
        assertTrue(settingsSp.contains("pref_is_dark_theme"))
        assertTrue(settingsSp.contains("pref_wave19_display_density"))

        // Verify subsequent saveUserPreferences preserves isolation
        DevenPersistenceManager.saveUserPreferences(
            UserAppPreferences(
                isDarkTheme = true,
                isPersian = true,
                activeProjectId = "proj_local_2",
                accessibilityDisclosureAccepted = false
            )
        )
        assertEquals("proj_local_2", legacySp.getString("pref_active_project_id", ""))
        assertFalse(settingsSp.contains("pref_active_project_id"))
        assertFalse(settingsSp.contains("pref_accessibility_disclosure_accepted"))
    }

    // ─── Phase 3: Runtime Snapshot Durability & Bounded Retry ───────────────

    @Test
    fun phase3_snapshotFlush_retainsDirtyOnFailureRetriesBoundedAndRecovers() {
        val attempts = AtomicInteger(0)
        val failMode = java.util.concurrent.atomic.AtomicBoolean(true)
        val persisted = mutableListOf<String>()

        UnifiedAgentRuntime.snapshotRetryBackoffOverrideMs = 15L
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L) { json ->
            attempts.incrementAndGet()
            if (failMode.get()) {
                throw IllegalStateException("Simulated disk full")
            }
            persisted.add(json)
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "snap_test",
                displayName = "Snap Test",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING)
            )
        )
        // First immediate attempt failed -> dirty MUST remain true!
        assertTrue("snapshotDirty must remain true after sink failure", UnifiedAgentRuntime.hasPendingSnapshot())
        assertNotNull(UnifiedAgentRuntime.lastSnapshotError)
        assertTrue(persisted.isEmpty())

        // Allow bounded retries (MAX_SNAPSHOT_RETRIES = 3) to run and confirm no infinite loop
        Thread.sleep(250L)
        assertEquals(4, attempts.get()) // 1 initial + 3 bounded retries
        assertTrue("snapshotDirty must still be true after exhausting retries", UnifiedAgentRuntime.hasPendingSnapshot())

        // Recover sink and flush manually -> persists latest version and clears dirty
        failMode.set(false)
        assertTrue(UnifiedAgentRuntime.flushSnapshot())
        assertFalse(UnifiedAgentRuntime.hasPendingSnapshot())
        assertNull(UnifiedAgentRuntime.lastSnapshotError)
        assertEquals(UnifiedAgentRuntime.currentSnapshotVersion(), UnifiedAgentRuntime.lastSnapshotPersistedVersion())
        assertEquals(1, persisted.size)
        assertTrue(persisted.first().contains("snap_test"))
    }

    @Test
    fun phase3_snapshotFlush_monotonicVersionNoStaleOverwrite() {
        val persistedStates = mutableListOf<String>()
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 200L) { json ->
            persistedStates.add(json)
        }
        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "mono_agent",
                displayName = "Mono",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING)
            )
        )
        UnifiedAgentRuntime.transitionLifecycle("mono_agent", AgentLifecycleState.RUNNING)
        UnifiedAgentRuntime.transitionLifecycle("mono_agent", AgentLifecycleState.COMPLETED)

        assertTrue(UnifiedAgentRuntime.flushSnapshot())
        assertEquals(1, persistedStates.size)
        assertTrue(persistedStates.last().contains("COMPLETED"))
        assertEquals(UnifiedAgentRuntime.currentSnapshotVersion(), UnifiedAgentRuntime.lastSnapshotPersistedVersion())
    }

    // ─── Phase 4: Async Agent Lifecycle Guarantees ──────────────────────────

    @Test
    fun phase4_asyncLifecycle_rejectsNonTerminalGuardsConcurrentAndHandlesExceptions() = runBlocking {
        val taskAGate = CompletableDeferred<Unit>()
        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "worker",
                displayName = "Worker",
                capabilities = setOf(AgentCapability.WORKFLOW_DAG),
                requiresHumanApprovalForSideEffects = true
            )
        ) { req ->
            when (req.taskId) {
                "task_async" -> AgentTaskResult(
                    taskId = req.taskId,
                    correlationId = req.correlationId,
                    agentId = "worker",
                    succeeded = true,
                    outputSummary = "Accepted",
                    lifecycleState = AgentLifecycleState.RUNNING
                )
                "task_throw" -> throw IllegalStateException("Boom")
                "task_cancel" -> {
                    taskAGate.await()
                    throw CancellationException("Cancelled")
                }
                else -> AgentTaskResult(
                    taskId = req.taskId,
                    correlationId = req.correlationId,
                    agentId = "worker",
                    succeeded = true,
                    outputSummary = "Done",
                    lifecycleState = AgentLifecycleState.COMPLETED
                )
            }
        }

        // Start task_async as RUNNING
        val r1 = UnifiedAgentRuntime.dispatchUserInitiated(
            AgentTaskRequest(taskId = "task_async", correlationId = "c1", targetAgentId = "worker", projectId = null, objective = "Run")
        )
        assertEquals(AgentLifecycleState.RUNNING, r1.lifecycleState)
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["worker"]?.lifecycleState)

        // Dispatch unapproved task_blocked while task_async is RUNNING -> aggregate MUST remain RUNNING!
        val blocked = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(taskId = "task_blocked", correlationId = "c2", targetAgentId = "worker", projectId = null, objective = "Blocked")
        )
        assertTrue(blocked.blockedForApproval)
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["worker"]?.lifecycleState)

        // completeAsyncTask MUST reject non-terminal RUNNING target state
        assertFalse(
            UnifiedAgentRuntime.completeAsyncTask(
                agentId = "worker",
                correlationId = "c1",
                taskId = "task_async",
                projectId = null,
                terminalState = AgentLifecycleState.RUNNING,
                summaryFa = "",
                summaryEn = ""
            )
        )
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState("task_async"))

        // Complete task_async legitimately -> COMPLETED
        assertTrue(
            UnifiedAgentRuntime.completeAsyncTask(
                agentId = "worker",
                correlationId = "c1",
                taskId = "task_async",
                projectId = null,
                terminalState = AgentLifecycleState.COMPLETED,
                summaryFa = "done",
                summaryEn = "done"
            )
        )
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.taskState("task_async"))

        // Throwing handler -> FAILED
        val failed = UnifiedAgentRuntime.dispatchUserInitiated(
            AgentTaskRequest(taskId = "task_throw", correlationId = "c3", targetAgentId = "worker", projectId = null, objective = "Fail")
        )
        assertFalse(failed.succeeded)
        assertEquals(AgentLifecycleState.FAILED, failed.lifecycleState)
        assertEquals(AgentLifecycleState.FAILED, UnifiedAgentRuntime.taskState("task_throw"))

        // Cancelled handler -> STOPPED
        val cancelJob = async {
            UnifiedAgentRuntime.dispatchUserInitiated(
                AgentTaskRequest(taskId = "task_cancel", correlationId = "c4", targetAgentId = "worker", projectId = null, objective = "Cancel")
            )
        }
        taskAGate.complete(Unit)
        val caughtCancel = runCatching { withTimeout(2_000L) { cancelJob.await() } }.exceptionOrNull()
        assertTrue(caughtCancel is CancellationException)
        assertEquals(AgentLifecycleState.STOPPED, UnifiedAgentRuntime.taskState("task_cancel"))
    }

    // ─── Phase 5: MCP Permission Boundaries ─────────────────────────────────

    @Test
    fun phase5_localMcpExecute_blocksPrivilegedToolsAndFailsClosedOnUnknown() = runBlocking {
        val vm = MainViewModel()
        MainUnifiedRuntimeBinder.bind(vm)

        // Privileged OS/external-app tools MUST be blocked from bypassing approval under PROJECT_WRITE
        for (privTool in listOf("dispatch_to_installed_ai_app", "capture_semantic_ui_tree")) {
            val res = SharedToolRegistry.invokeTool(
                SharedToolInvocationRequest(
                    toolId = "local.mcp_execute",
                    argumentsJson = JSONObject().put("toolName", privTool).toString(),
                    agentId = "workflow",
                    projectId = null,
                    correlationId = "c_priv_$privTool"
                )
            )
            assertFalse("Expected $privTool to be blocked", res.succeeded)
            assertTrue("Expected blockedForApproval=true for $privTool", res.blockedForApproval)
            assertEquals(ToolAvailabilityStatus.UNAVAILABLE, res.availability)
        }

        // Unknown/unregistered tool MUST fail closed
        val unknown = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.mcp_execute",
                argumentsJson = JSONObject().put("toolName", "arbitrary_shell_exec").toString(),
                agentId = "workflow",
                projectId = null,
                correlationId = "c_unknown"
            )
        )
        assertFalse(unknown.succeeded)
        assertEquals(ToolAvailabilityStatus.UNAVAILABLE, unknown.availability)
        assertTrue(unknown.errorMessage.orEmpty().contains("UNSUPPORTED_LOCAL_TOOL"))

        // Allowed read-only local tool reaches executor and honestly reports SIMULATED (never blocked/unsupported)
        val readSim = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.mcp_execute",
                argumentsJson = JSONObject().put("toolName", "inspect_context").toString(),
                agentId = "workflow",
                projectId = null,
                correlationId = "c_read"
            )
        )
        assertFalse(readSim.blockedForApproval)
        assertEquals(ToolAvailabilityStatus.SIMULATED, readSim.availability)
        assertFalse(readSim.errorMessage.orEmpty().contains("UNSUPPORTED_LOCAL_TOOL"))

        // Allowed project-write local tool writes real disk artifact and returns LOCAL_NATIVE success
        val writeNative = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.mcp_execute",
                argumentsJson = JSONObject()
                    .put("toolName", "upsert_obsidian_note")
                    .put("arguments", JSONObject().put("title", "W46_Native_Check").put("content", "# Hello").toString())
                    .toString(),
                agentId = "workflow",
                projectId = null,
                correlationId = "c_write"
            )
        )
        assertTrue("Expected upsert_obsidian_note LOCAL_NATIVE success, got: $writeNative", writeNative.succeeded)
        assertEquals(ToolAvailabilityStatus.LOCAL_NATIVE, writeNative.availability)
    }

    @Test
    fun phase5_compileSourceBundle_reportsTruthfulNativeWriteOrFailure() {
        val fakeRoot = File(app.cacheDir, "w46_mcp_ctx_${System.nanoTime()}").apply { mkdirs() }
        try {
            val state = MainUiState()
            val server = McpServerNode(
                id = "local_srv",
                name = "Local Conduit",
                endpoint = "local://deven-conduit",
                transportType = "LOCAL_IPC",
                isConnected = true,
                latencyMs = 1,
                tools = listOf(McpToolSpec(name = "compile_source_bundle", description = "Compile", inputSchemaSummary = "{}", samplePayload = "{}")),
                resources = emptyList()
            )
            // Real context -> LOCAL_NATIVE success
            val (_, okJson) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
                serverId = server.id,
                server = server,
                toolName = "compile_source_bundle",
                samplePayload = "{}",
                state = state,
                ctx = app
            )
            val okRes = JSONObject(okJson).getJSONObject("result")
            assertFalse(okRes.getBoolean("isError"))
            assertEquals("LOCAL_NATIVE", okRes.getString("executionMode"))
            assertEquals("SUCCESS", okRes.getString("operationStatus"))
        } finally {
            fakeRoot.deleteRecursively()
        }
    }

    // ─── Phase 6: Bootstrap Reliability & Re-bind Safety ────────────────────

    @Test
    fun phase6_bootstrapReadiness_andIdempotentRebindPreservesRestoredState() {
        UnifiedAgentRuntime.bootstrapDefaults()
        // Before MainUnifiedRuntimeBinder.bind(vm): NO agent READY, NO tool AVAILABLE
        assertEquals(4, UnifiedAgentRuntime.agents.value.size)
        UnifiedAgentRuntime.agents.value.values.forEach { agent ->
            assertEquals(AgentReadinessState.REGISTERED, agent.readinessState)
            assertFalse(UnifiedAgentRuntime.hasHandlerBound(agent.agentId))
        }
        assertEquals(3, SharedToolRegistry.tools.value.size)
        SharedToolRegistry.tools.value.values.forEach { tool ->
            assertEquals(ToolAvailabilityStatus.UNAVAILABLE, tool.availability)
        }

        // Simulate restored PAUSED lifecycle & projectId before ViewModel bind
        UnifiedAgentRuntime.transitionLifecycle("workflow", AgentLifecycleState.PAUSED, projectId = "proj_restored")

        val vm = MainViewModel()
        MainUnifiedRuntimeBinder.bind(vm)
        assertEquals(4, UnifiedAgentRuntime.agents.value.size)
        UnifiedAgentRuntime.agents.value.values.forEach { agent ->
            assertEquals(AgentReadinessState.READY, agent.readinessState)
            assertTrue(UnifiedAgentRuntime.hasHandlerBound(agent.agentId))
        }
        assertEquals(AgentLifecycleState.PAUSED, UnifiedAgentRuntime.agents.value["workflow"]?.lifecycleState)
        assertEquals("proj_restored", UnifiedAgentRuntime.agents.value["workflow"]?.activeProjectId)
        assertEquals(4, SharedToolRegistry.tools.value.size)
        SharedToolRegistry.tools.value.values.forEach { tool ->
            assertEquals(ToolAvailabilityStatus.AVAILABLE, tool.availability)
        }

        // Re-binding a second time must not duplicate agents/tools or reset restored lifecycle
        MainUnifiedRuntimeBinder.bind(vm)
        assertEquals(4, UnifiedAgentRuntime.agents.value.size)
        assertEquals(4, SharedToolRegistry.tools.value.size)
        assertEquals(AgentLifecycleState.PAUSED, UnifiedAgentRuntime.agents.value["workflow"]?.lifecycleState)
    }
}
