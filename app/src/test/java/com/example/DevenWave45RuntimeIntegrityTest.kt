package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ApplicationProvider
import com.example.core.AgentLifecycleState
import com.example.core.AgentTaskRequest
import com.example.core.AgentTaskResult
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.SharedToolInvocationRequest
import com.example.core.SharedToolRegistry
import com.example.core.ToolAvailabilityStatus
import com.example.core.UnifiedAgentRuntime
import com.example.core.UnifiedApprovalEngine
import com.example.core.UnifiedApprovalStatus
import com.example.core.UnifiedPermissionPolicy
import com.example.models.McpServerNode
import com.example.models.McpToolSpec
import com.example.viewmodel.MainUnifiedRuntimeBinder
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = NexusApplication::class)
class DevenWave45RuntimeIntegrityTest {

    private lateinit var app: Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        DevenSystemEventBus.clear()
        DevenSystemEventBus.attachPersistenceSink(null)
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L, sink = null)
        UnifiedAgentRuntime.clearForTest()
        UnifiedAgentRuntime.bootstrapDefaults()
        MainUnifiedRuntimeBinder.attachAppContext(app)
    }

    @After
    fun tearDown() {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun completeAsyncTask_rejectsNullBlankUnknownAndEvictedTasks() = runBlocking {
        MainViewModel()
        val initialState = UnifiedAgentRuntime.agents.value["council"]?.lifecycleState

        assertFalse(
            UnifiedAgentRuntime.completeAsyncTask(
                agentId = "council",
                correlationId = "corr_null",
                taskId = null,
                projectId = "proj_astro",
                terminalState = AgentLifecycleState.COMPLETED,
                summaryFa = "null",
                summaryEn = "null"
            )
        )
        assertFalse(
            UnifiedAgentRuntime.completeAsyncTask(
                agentId = "council",
                correlationId = "corr_blank",
                taskId = "   ",
                projectId = "proj_astro",
                terminalState = AgentLifecycleState.FAILED,
                summaryFa = "blank",
                summaryEn = "blank"
            )
        )
        assertFalse(
            UnifiedAgentRuntime.completeAsyncTask(
                agentId = "council",
                correlationId = "corr_evicted",
                taskId = "task_never_registered_or_evicted",
                projectId = "proj_astro",
                terminalState = AgentLifecycleState.STOPPED,
                summaryFa = "evicted",
                summaryEn = "evicted"
            )
        )
        assertEquals(initialState, UnifiedAgentRuntime.agents.value["council"]?.lifecycleState)
        assertNull(UnifiedAgentRuntime.taskState("task_never_registered_or_evicted"))
    }

    @Test
    fun delegateTask_rejectsSpoofedParentAndEnforcesAuthoritativeDepth() = runBlocking {
        MainViewModel()
        // Bind forge handler returning RUNNING so we can chain parent -> child -> grandchild -> blocked
        val forgeDesc = UnifiedAgentRuntime.agents.value["forge"]!!
        UnifiedAgentRuntime.registerAgent(forgeDesc) { req ->
            AgentTaskResult(
                taskId = req.taskId,
                correlationId = req.correlationId,
                agentId = "forge",
                succeeded = true,
                outputSummary = "OK ${req.taskId}",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }
        val councilDesc = UnifiedAgentRuntime.agents.value["council"]!!
        UnifiedAgentRuntime.registerAgent(councilDesc) { req ->
            AgentTaskResult(
                taskId = req.taskId,
                correlationId = req.correlationId,
                agentId = "council",
                succeeded = true,
                outputSummary = "Root ${req.taskId}",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }

        val rootReq = AgentTaskRequest(
            taskId = "root_c_45",
            correlationId = "corr_del_45",
            targetAgentId = "council",
            projectId = "proj_astro",
            objective = "Root mission"
        )
        val rootTicket = UnifiedApprovalEngine.openTicket(
            correlationId = rootReq.correlationId,
            agentId = rootReq.targetAgentId,
            sessionId = rootReq.correlationId,
            stepId = rootReq.taskId,
            projectId = rootReq.projectId,
            summaryFa = "ریشه",
            summaryEn = "Root",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint(rootReq.targetAgentId, rootReq.objective)
        )
        UnifiedApprovalEngine.resolveTicket(rootTicket.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)
        assertTrue(UnifiedAgentRuntime.dispatchTask(rootReq, approvalTicketId = rootTicket.approvalId).succeeded)

        // 1. Unknown parentTaskId is rejected
        val badParent = UnifiedAgentRuntime.delegateTask(
            fromAgentId = "council",
            toAgentId = "forge",
            objective = "Spoofed parent",
            projectId = "proj_astro",
            correlationId = "corr_del_45",
            parentTaskId = "fake_parent_999",
            delegationDepth = 0
        )
        assertFalse(badParent.succeeded)
        assertTrue(badParent.outputSummary.contains("unknown parentTaskId"))

        // 2. Wrong fromAgentId claiming another agent's parentTaskId is rejected
        val wrongOwner = UnifiedAgentRuntime.delegateTask(
            fromAgentId = "forge",
            toAgentId = "forge",
            objective = "Hijack parent",
            projectId = "proj_astro",
            correlationId = "corr_del_45",
            parentTaskId = rootReq.taskId,
            delegationDepth = 0
        )
        assertFalse(wrongOwner.succeeded)
        assertTrue(wrongOwner.outputSummary.contains("does not belong"))

        // 3. Chain depth 1 -> 2 -> 3 succeeds; depth 4 fails even when caller passes delegationDepth = 0!
        val d1 = UnifiedAgentRuntime.delegateTask("council", "forge", "Step 1", "proj_astro", "corr_del_45", parentTaskId = rootReq.taskId, delegationDepth = 0)
        assertTrue(d1.succeeded)
        val d2 = UnifiedAgentRuntime.delegateTask("forge", "forge", "Step 2", "proj_astro", "corr_del_45", parentTaskId = d1.taskId, delegationDepth = 0)
        assertTrue(d2.succeeded)
        val d3 = UnifiedAgentRuntime.delegateTask("forge", "forge", "Step 3", "proj_astro", "corr_del_45", parentTaskId = d2.taskId, delegationDepth = 0)
        assertTrue(d3.succeeded)

        val d4Blocked = UnifiedAgentRuntime.delegateTask("forge", "forge", "Step 4 spoofed 0", "proj_astro", "corr_del_45", parentTaskId = d3.taskId, delegationDepth = 0)
        assertFalse(d4Blocked.succeeded)
        assertTrue(d4Blocked.outputSummary.contains("max depth"))
    }

    @Test
    fun permissionPolicy_blocksCouncilWorkflowBypassAndSpoofedLocalhostUrls() = runBlocking {
        MainViewModel()

        // Council & Workflow cannot bypass approval with requiresApproval=false when not user-initiated
        val councilRes = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(
                correlationId = "corr_pol_council",
                targetAgentId = "council",
                projectId = "proj_astro",
                objective = "Autonomous council side-effect",
                requiresApproval = false
            )
        )
        assertFalse(councilRes.succeeded)
        assertTrue(councilRes.blockedForApproval)
        assertNotNull(councilRes.approvalTicketId)

        val wfRes = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(
                correlationId = "corr_pol_wf",
                targetAgentId = "workflow",
                projectId = "proj_astro",
                objective = "Autonomous workflow side-effect",
                requiresApproval = false
            )
        )
        assertFalse(wfRes.succeeded)
        assertTrue(wfRes.blockedForApproval)
        assertNotNull(wfRes.approvalTicketId)

        // Spoofed localhost hostnames MUST be treated as EXTERNAL destinations
        assertTrue(UnifiedPermissionPolicy.isExternalDestinationUrl("https://localhost.attacker.com/hook"))
        assertTrue(UnifiedPermissionPolicy.isExternalDestinationUrl("http://localhost@evil.com/steal"))
        assertTrue(UnifiedPermissionPolicy.isExternalDestinationUrl("http://127.0.0.1.evil.com/x"))
        assertFalse(UnifiedPermissionPolicy.isExternalDestinationUrl("local://deven-conduit"))
        assertFalse(UnifiedPermissionPolicy.isExternalDestinationUrl("http://127.0.0.1:8080/mcp"))
        assertFalse(UnifiedPermissionPolicy.isExternalDestinationUrl("http://localhost:3000/rpc"))
    }

    @Test
    fun localMcpExecuteViaRegistry_writesRealDiskArtifactAsLocalNative() = runBlocking {
        val vm = MainViewModel()
        val localServer = McpServerNode(
            id = "srv_native_45",
            name = "Local Conduit",
            endpoint = "local://deven-conduit",
            transportType = "LOCAL_IPC",
            isConnected = true,
            latencyMs = 2,
            tools = listOf(McpToolSpec("upsert_obsidian_note", "Write note", "{}", "{}")),
            resources = emptyList()
        )
        vm._uiState.update { it.copy(mcpServers = listOf(localServer)) }

        val res = MainUnifiedRuntimeBinder.invokeLocalMcpViaRegistry(
            vm = vm,
            serverId = "srv_native_45",
            toolName = "upsert_obsidian_note",
            payload = """{"title":"Wave45_Registry_Native","content":"Written through SharedToolRegistry"}""",
            projectId = vm.uiState.value.activeProjectId,
            agentId = "workflow",
            correlationId = "corr_native_45"
        )
        assertTrue("Expected real LOCAL_NATIVE write through SharedToolRegistry, got: $res", res.succeeded)
        assertEquals(ToolAvailabilityStatus.LOCAL_NATIVE, res.availability)
        assertTrue(res.outputText.contains("LOCAL_NATIVE"))
        assertTrue(res.outputText.contains("WRITTEN_TO_DISK"))
    }

    @Test
    fun staticAuthorityChecks_noRunBlockingInCouncilAndWorkflowRejectsSimulated() {
        val council = File("src/main/java/com/example/viewmodel/MainCouncilAndVaultCoordinator.kt").readText()
        val invokeBody = council.substringAfter("fun invokeMcpToolRpc(").substringBefore("fun registerCustomMcpServer(")
        assertFalse("Council invokeMcpToolRpc must NOT use runBlocking", invokeBody.contains("runBlocking"))

        val workflow = File("src/main/java/com/example/viewmodel/MainWorkflowAndGovernanceCoordinator.kt").readText()
        assertTrue("Workflow must route remote HTTP MCP through invokeRemoteMcpViaRegistry", workflow.contains("invokeRemoteMcpViaRegistry("))
        assertTrue("Workflow must check !regRes.succeeded so SIMULATED never reports success", workflow.contains("if (!regRes.succeeded)"))

        val pipeline = File("src/main/java/com/example/viewmodel/MainLivePipelineCoordinator.kt").readText()
        assertTrue("LivePipeline callLiveMcpTool must route through SharedToolRegistry remote helper", pipeline.contains("invokeRemoteMcpViaRegistry("))
    }

    @Test
    fun remoteMcpViaRegistry_blocksAutonomousCallWithoutApprovalTicket() = runBlocking {
        val vm = MainViewModel()
        val res = MainUnifiedRuntimeBinder.invokeRemoteMcpViaRegistry(
            vm = vm,
            serverId = "srv_ext_45",
            endpoint = "https://mcp.example.com/rpc",
            toolName = "inspect_repo",
            payload = "{}",
            projectId = "proj_astro",
            agentId = "workflow",
            correlationId = "corr_remote_block_45",
            userInitiated = false
        )
        assertFalse(res.succeeded)
        assertTrue(res.blockedForApproval)
        assertNotNull(res.approvalTicketId)
    }
}
