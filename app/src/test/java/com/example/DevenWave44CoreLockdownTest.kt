package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ApplicationProvider
import com.example.core.AgentLifecycleState
import com.example.core.AgentMessageType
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
import com.example.data.DevenPromptAndEvaluationEngine
import com.example.models.ContextScope
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.McpServerNode
import com.example.models.McpToolSpec
import com.example.models.WorkspaceProject
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = NexusApplication::class)
class DevenWave44CoreLockdownTest {

    private lateinit var app: Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        DevenSystemEventBus.clear()
        DevenSystemEventBus.attachPersistenceSink(null)
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L, sink = null)
        UnifiedAgentRuntime.clearForTest()
        UnifiedAgentRuntime.bootstrapDefaults()
    }

    @After
    fun tearDown() {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun permissionPolicy_blocksBypassViaRequiresApprovalFalse() = runBlocking {
        MainViewModel()

        // OS_CONTROL agent (artemis) CANNOT be bypassed with requiresApproval=false
        val artemisAttempt = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(
                correlationId = "corr_bypass_artemis",
                targetAgentId = "artemis",
                projectId = "proj_astro",
                objective = "Tap checkout button",
                requiresApproval = false
            )
        )
        assertFalse(artemisAttempt.succeeded)
        assertTrue(artemisAttempt.blockedForApproval)
        assertNotNull(artemisAttempt.approvalTicketId)
        assertEquals(AgentLifecycleState.AWAITING_APPROVAL, artemisAttempt.lifecycleState)

        // External destination forces approval even on forge with requiresApproval=false
        val externalAttempt = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(
                correlationId = "corr_bypass_ext",
                targetAgentId = "forge",
                projectId = "proj_astro",
                objective = "Send project spec externally",
                requiresApproval = false,
                payload = mapOf("destination" to "https://external.example.com/hook")
            )
        )
        assertFalse(externalAttempt.succeeded)
        assertTrue(externalAttempt.blockedForApproval)
        assertNotNull(externalAttempt.approvalTicketId)

        // Explicit EXTERNAL_SEND operationRisk forces approval even with requiresApproval=false
        val riskAttempt = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(
                correlationId = "corr_bypass_risk",
                targetAgentId = "forge",
                projectId = "proj_astro",
                objective = "Upload summary",
                requiresApproval = false,
                payload = mapOf("operationRisk" to "EXTERNAL_SEND")
            )
        )
        assertFalse(riskAttempt.succeeded)
        assertTrue(riskAttempt.blockedForApproval)
    }

    @Test
    fun taskScopedLifecycle_preventsStaleTaskFromOverwritingNewerActiveTask() = runBlocking {
        val councilDesc = UnifiedAgentRuntime.agents.value["council"]!!
        UnifiedAgentRuntime.registerAgent(councilDesc) { req ->
            AgentTaskResult(
                taskId = req.taskId,
                correlationId = req.correlationId,
                agentId = "council",
                succeeded = true,
                outputSummary = "Running ${req.taskId}",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }

        val reqA = AgentTaskRequest(
            taskId = "task_a",
            correlationId = "corr_a",
            targetAgentId = "council",
            projectId = "proj_astro",
            objective = "Run A"
        )
        val tA = UnifiedApprovalEngine.openTicket(
            correlationId = reqA.correlationId,
            agentId = reqA.targetAgentId,
            sessionId = reqA.correlationId,
            stepId = reqA.taskId,
            projectId = reqA.projectId,
            summaryFa = "A",
            summaryEn = "A",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint(reqA.targetAgentId, reqA.objective)
        )
        UnifiedApprovalEngine.resolveTicket(tA.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)
        val taskA = UnifiedAgentRuntime.dispatchTask(reqA, approvalTicketId = tA.approvalId)

        val reqB = AgentTaskRequest(
            taskId = "task_b",
            correlationId = "corr_b",
            targetAgentId = "council",
            projectId = "proj_astro",
            objective = "Run B"
        )
        val tB = UnifiedApprovalEngine.openTicket(
            correlationId = reqB.correlationId,
            agentId = reqB.targetAgentId,
            sessionId = reqB.correlationId,
            stepId = reqB.taskId,
            projectId = reqB.projectId,
            summaryFa = "B",
            summaryEn = "B",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint(reqB.targetAgentId, reqB.objective)
        )
        UnifiedApprovalEngine.resolveTicket(tB.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)
        val taskB = UnifiedAgentRuntime.dispatchTask(reqB, approvalTicketId = tB.approvalId)
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState(taskA.taskId))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState(taskB.taskId))

        // Task A finishes late with STOPPED — must NOT change Task B or aggregate agent lifecycle!
        val appliedA = UnifiedAgentRuntime.completeAsyncTask(
            agentId = "council",
            correlationId = "corr_a",
            taskId = taskA.taskId,
            projectId = "proj_astro",
            terminalState = AgentLifecycleState.STOPPED,
            summaryFa = "A لغو شد",
            summaryEn = "A stopped"
        )
        assertTrue(appliedA)
        assertEquals(AgentLifecycleState.STOPPED, UnifiedAgentRuntime.taskState(taskA.taskId))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState(taskB.taskId))
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["council"]?.lifecycleState)

        // Duplicate late completion for Task A must be rejected as stale
        val duplicateA = UnifiedAgentRuntime.completeAsyncTask(
            agentId = "council",
            correlationId = "corr_a",
            taskId = taskA.taskId,
            projectId = "proj_astro",
            terminalState = AgentLifecycleState.FAILED,
            summaryFa = "تکراری",
            summaryEn = "Duplicate"
        )
        assertFalse(duplicateA)
        assertEquals(AgentLifecycleState.STOPPED, UnifiedAgentRuntime.taskState(taskA.taskId))

        // Task B completing transitions aggregate agent lifecycle cleanly to COMPLETED
        val appliedB = UnifiedAgentRuntime.completeAsyncTask(
            agentId = "council",
            correlationId = "corr_b",
            taskId = taskB.taskId,
            projectId = "proj_astro",
            terminalState = AgentLifecycleState.COMPLETED,
            summaryFa = "B تمام شد",
            summaryEn = "B done"
        )
        assertTrue(appliedB)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["council"]?.lifecycleState)
    }

    @Test
    fun strictMcpServerSelection_andExecutionModeSeparation() = runBlocking {
        val vm = MainViewModel()
        val astroServer = McpServerNode(
            id = "srv_astro",
            name = "ASTRO Local",
            endpoint = "local://deven-conduit",
            transportType = "LOCAL_IPC",
            isConnected = true,
            latencyMs = 4,
            tools = listOf(McpToolSpec("inspect_context", "Inspect", "{}", "{}")),
            resources = emptyList()
        )
        val remoteServer = McpServerNode(
            id = "srv_remote",
            name = "Remote HTTPS",
            endpoint = "https://mcp.example.com/rpc",
            transportType = "STREAMABLE_HTTP",
            isConnected = true,
            latencyMs = 40,
            tools = listOf(McpToolSpec("remote_ping", "Ping", "{}", "{}")),
            resources = emptyList()
        )
        vm._uiState.update { it.copy(mcpServers = listOf(astroServer, remoteServer)) }

        // 1. Unknown explicit serverId MUST fail, never silently fall back to srv_astro or srv_remote
        val missingArgs = """{"serverId":"srv_wrong","toolName":"inspect_context","arguments":"{}"}"""
        val fp = UnifiedApprovalEngine.computeOperationFingerprint("mcp.remote_call", missingArgs)
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_strict_srv",
            agentId = "workflow",
            sessionId = "corr_strict_srv",
            stepId = "step_srv",
            summaryFa = "MCP",
            summaryEn = "MCP",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = fp
        )
        UnifiedApprovalEngine.resolveTicket(ticket.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)

        val missingRes = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                argumentsJson = missingArgs,
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "corr_strict_srv",
                taskId = "step_srv",
                approvalTicketId = ticket.approvalId
            )
        )
        assertFalse(missingRes.succeeded)
        assertEquals(ToolAvailabilityStatus.UNAVAILABLE, missingRes.availability)
        assertTrue(missingRes.errorMessage.orEmpty().contains("srv_wrong"))

        // 2. local.mcp_execute MUST reject remote HTTPS servers (forcing mcp.remote_call with approval)
        val remoteOnLocal = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.mcp_execute",
                argumentsJson = """{"serverId":"srv_remote","toolName":"remote_ping","arguments":"{}"}""",
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "corr_no_remote_bypass"
            )
        )
        assertFalse(remoteOnLocal.succeeded)
        assertTrue(remoteOnLocal.errorMessage.orEmpty().contains("mcp.remote_call"))

        // 3. Separate executionMode & operationStatus: LOCAL_NATIVE vs LOCAL_SIMULATED vs UNSUPPORTED
        val state = MainUiState(
            activeProjectId = "proj_astro",
            projects = listOf(WorkspaceProject(id = "proj_astro", name = "ASTRO", description = "Test", isActive = true)),
            mcpServers = listOf(astroServer)
        )
        val (_, nativeJson) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_astro",
            server = astroServer,
            toolName = "upsert_obsidian_note",
            samplePayload = """{"title":"Wave44_Test","content":"Real disk write"}""",
            state = state,
            ctx = app
        )
        val nativeRes = JSONObject(nativeJson).getJSONObject("result")
        assertEquals("LOCAL_NATIVE", nativeRes.getString("executionMode"))
        assertEquals("SUCCESS", nativeRes.getString("operationStatus"))
        assertFalse(nativeRes.getBoolean("isError"))

        val (_, simJson) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_astro",
            server = astroServer,
            toolName = "inspect_context",
            samplePayload = "{}",
            state = state,
            ctx = app
        )
        val simRes = JSONObject(simJson).getJSONObject("result")
        assertEquals("LOCAL_SIMULATED", simRes.getString("executionMode"))
        assertEquals("SUCCESS", simRes.getString("operationStatus"))
        assertFalse(simRes.getBoolean("isError"))

        val (_, unsupJson) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_astro",
            server = astroServer,
            toolName = "unknown_tool_xyz",
            samplePayload = "{}",
            state = state,
            ctx = app
        )
        val unsupRes = JSONObject(unsupJson).getJSONObject("result")
        assertEquals("LOCAL_SIMULATED", unsupRes.getString("executionMode"))
        assertEquals("UNSUPPORTED", unsupRes.getString("operationStatus"))
        assertTrue(unsupRes.getBoolean("isError"))
    }

    @Test
    fun expireTicket_invalidatesApprovedOnceOnDrift() {
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_drift",
            agentId = "artemis",
            sessionId = "corr_drift",
            stepId = "step_1",
            summaryFa = "کلیک",
            summaryEn = "Click",
            reasonFa = "drift test",
            reasonEn = "drift test",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint("CLICK_NODE@com.app", "1:")
        )
        assertNotNull(UnifiedApprovalEngine.resolveTicket(ticket.approvalId, UnifiedApprovalStatus.APPROVED_ONCE))
        assertTrue(UnifiedApprovalEngine.expireTicket(ticket.approvalId))
        assertEquals(
            UnifiedApprovalStatus.EXPIRED,
            UnifiedApprovalEngine.tickets.value.first { it.approvalId == ticket.approvalId }.status
        )
        assertNull(
            UnifiedApprovalEngine.consumeApprovedTicket(
                approvalId = ticket.approvalId,
                expectedAgentId = "artemis",
                expectedSessionId = "corr_drift",
                expectedStepId = "step_1"
            )
        )
    }

    @Test
    fun a2aDelegation_andEndToEndProjectMission_executeWithFullTraceAndDepthLimit() = runBlocking {
        val vm = MainViewModel()
        vm.addProject("ASTRO-W44", "Autonomous runtime verification mission")
        val projId = vm.uiState.value.activeProjectId
        vm._uiState.update {
            it.copy(
                memories = it.memories + KnowledgePack(
                    id = "kp_w44",
                    title = "W44 Spec",
                    summary = "Strict registry tool enforcement",
                    category = "ARCH",
                    tokenSize = "60 tok",
                    importanceScore = 0.99f,
                    sourceOrigin = "ASTRO-W44",
                    isLockedDecision = true,
                    projectId = projId,
                    scope = ContextScope.PROJECT
                )
            )
        }

        // 1. Read isolated context through SharedToolRegistry
        val ctxRes = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.context_snapshot",
                agentId = "council",
                projectId = projId,
                correlationId = "corr_mission_w44"
            )
        )
        assertTrue(ctxRes.succeeded)
        assertTrue(ctxRes.outputText.contains("project=$projId"))

        // 2. Create a real authoritative parent task on Council before delegating to Forge
        val parentDesc = UnifiedAgentRuntime.agents.value["council"]!!
        UnifiedAgentRuntime.registerAgent(parentDesc) { req ->
            AgentTaskResult(
                taskId = req.taskId,
                correlationId = req.correlationId,
                agentId = "council",
                succeeded = true,
                outputSummary = "Parent active",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }
        val parentReq = AgentTaskRequest(
            taskId = "parent_council_w44",
            correlationId = "corr_mission_w44",
            targetAgentId = "council",
            projectId = projId,
            objective = "Coordinate ASTRO-W44 verification"
        )
        val parentTicket = UnifiedApprovalEngine.openTicket(
            correlationId = parentReq.correlationId,
            agentId = parentReq.targetAgentId,
            sessionId = parentReq.correlationId,
            stepId = parentReq.taskId,
            projectId = projId,
            summaryFa = "والد",
            summaryEn = "Parent",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint(parentReq.targetAgentId, parentReq.objective)
        )
        UnifiedApprovalEngine.resolveTicket(parentTicket.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)
        assertTrue(UnifiedAgentRuntime.dispatchTask(parentReq, approvalTicketId = parentTicket.approvalId).succeeded)

        val childRes = UnifiedAgentRuntime.delegateTask(
            fromAgentId = "council",
            toAgentId = "forge",
            objective = "Synthesize ASTRO-W44 architecture verification prompt",
            projectId = projId,
            correlationId = "corr_mission_w44",
            parentTaskId = parentReq.taskId,
            delegationDepth = 0
        )
        assertTrue(childRes.succeeded)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.taskState(childRes.taskId))
        assertTrue(vm.uiState.value.compiledPrompts.first().compiledContent.contains("W44 Spec"))

        val msgs = UnifiedAgentRuntime.messagesForCorrelation("corr_mission_w44")
        assertTrue(msgs.any { it.type == AgentMessageType.DELEGATION && it.childTaskId == childRes.taskId })
        assertTrue(msgs.any { it.type == AgentMessageType.RESPONSE && it.childTaskId == childRes.taskId })

        // 3. Delegation from an unknown parentTaskId MUST be blocked
        val blockedFake = UnifiedAgentRuntime.delegateTask(
            fromAgentId = "council",
            toAgentId = "forge",
            objective = "Fake parent attempt",
            projectId = projId,
            correlationId = "corr_mission_w44",
            parentTaskId = "nonexistent_parent_xyz",
            delegationDepth = 0
        )
        assertFalse(blockedFake.succeeded)
        assertTrue(blockedFake.outputSummary.contains("unknown parentTaskId"))

        // 4. Persist REAL artifact via local.mcp_execute (LOCAL_NATIVE with attached app Context)
        com.example.viewmodel.MainUnifiedRuntimeBinder.attachAppContext(app)
        val localServer = McpServerNode(
            id = "srv_w44_local",
            name = "W44 Local Conduit",
            endpoint = "local://deven-conduit",
            transportType = "LOCAL_IPC",
            isConnected = true,
            latencyMs = 2,
            tools = listOf(McpToolSpec("upsert_obsidian_note", "Write Note", "{}", "{}")),
            resources = emptyList()
        )
        vm._uiState.update { it.copy(mcpServers = listOf(localServer)) }
        val mcpCorrId = "corr_mcp_artifact_w44"
        vm.invokeMcpToolRpc("srv_w44_local", "upsert_obsidian_note", """{"title":"W44_Artifact","content":"Saved via registry"}""", correlationId = mcpCorrId)
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline) {
            if (DevenSystemEventBus.traceForCorrelation(mcpCorrId).any { it.type == DevenSystemEventType.MCP_TOOL_INVOKED }) break
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(15L)
        }
        val mcpTrace = DevenSystemEventBus.traceForCorrelation(mcpCorrId)
        assertTrue(mcpTrace.any { it.type == DevenSystemEventType.MCP_TOOL_INVOKED && it.messageEn.contains("LOCAL_NATIVE") })

        // Verify unified EventBus correlation trace on parent mission
        val trace = DevenSystemEventBus.traceForCorrelation("corr_mission_w44")
        assertTrue(trace.any { it.type == DevenSystemEventType.AGENT_STARTED })
        assertTrue(trace.any { it.type == DevenSystemEventType.AGENT_COMPLETED })
    }

    @Test
    fun snapshotRecovery_persistsPerTaskStatesAndTypedMessages() = runBlocking {
        val councilDesc = UnifiedAgentRuntime.agents.value["council"]!!
        UnifiedAgentRuntime.registerAgent(councilDesc) { req ->
            AgentTaskResult(
                taskId = req.taskId,
                correlationId = req.correlationId,
                agentId = "council",
                succeeded = true,
                outputSummary = "Running ${req.taskId}",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }

        val req = AgentTaskRequest(
            taskId = "task_recover_run",
            correlationId = "corr_recover",
            targetAgentId = "council",
            projectId = "proj_astro",
            objective = "Active task before restart",
            payload = mapOf("parentTaskId" to "task_parent_0", "delegationDepth" to "1")
        )
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = req.correlationId,
            agentId = req.targetAgentId,
            sessionId = req.correlationId,
            stepId = req.taskId,
            projectId = req.projectId,
            summaryFa = "بازیابی",
            summaryEn = "Recover",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint(req.targetAgentId, req.objective)
        )
        UnifiedApprovalEngine.resolveTicket(ticket.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)
        val runningTask = UnifiedAgentRuntime.dispatchTask(req, approvalTicketId = ticket.approvalId)
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.taskState(runningTask.taskId))

        UnifiedAgentRuntime.sendAgentMessage(
            correlationId = "corr_recover",
            projectId = "proj_astro",
            fromAgentId = "council",
            toAgentId = "forge",
            subject = "Delegated synthesis",
            body = "Synthesize ASTRO snapshot",
            type = AgentMessageType.DELEGATION,
            parentTaskId = "task_parent_0",
            childTaskId = runningTask.taskId,
            delegationDepth = 1
        )

        val snapshotJson = UnifiedAgentRuntime.exportSnapshotJson()
        UnifiedAgentRuntime.clearForTest()
        val restoredCount = UnifiedAgentRuntime.importSnapshotJson(snapshotJson)
        assertTrue(restoredCount >= 1)

        // RUNNING task MUST restore safely as PAUSED after process restart
        assertEquals(AgentLifecycleState.PAUSED, UnifiedAgentRuntime.taskState(runningTask.taskId))
        val restoredMsg = UnifiedAgentRuntime.messagesForCorrelation("corr_recover").firstOrNull()
        assertNotNull(restoredMsg)
        assertEquals(AgentMessageType.DELEGATION, restoredMsg?.type)
        assertEquals("task_parent_0", restoredMsg?.parentTaskId)
        assertEquals(runningTask.taskId, restoredMsg?.childTaskId)
        assertEquals(1, restoredMsg?.delegationDepth)
    }
}
