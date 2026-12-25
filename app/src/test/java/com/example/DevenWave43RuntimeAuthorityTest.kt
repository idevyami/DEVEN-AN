package com.example

import android.content.Context
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ApplicationProvider
import com.example.artemis.ArtemisActionExecutionResult
import com.example.artemis.ArtemisActionPlan
import com.example.artemis.ArtemisActionPlanner
import com.example.artemis.ArtemisActionType
import com.example.artemis.ArtemisDeviceController
import com.example.artemis.ArtemisRiskLevel
import com.example.artemis.ArtemisScreenObservation
import com.example.artemis.ArtemisSessionPhase
import com.example.artemis.ArtemisStepRecord
import com.example.artemis.ArtemisUiElement
import com.example.core.AgentLifecycleState
import com.example.core.AgentReadinessState
import com.example.core.AgentTaskRequest
import com.example.core.AgentTaskResult
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.SharedToolDescriptor
import com.example.core.SharedToolInvocationRequest
import com.example.core.SharedToolInvocationResult
import com.example.core.SharedToolOrigin
import com.example.core.SharedToolRegistry
import com.example.core.ToolAvailabilityStatus
import com.example.core.ToolPermissionTier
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
import kotlinx.coroutines.delay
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
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = NexusApplication::class)
class DevenWave43RuntimeAuthorityTest {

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

    private fun awaitCondition(timeoutMs: Long = 3500L, check: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (check()) return
            Thread.sleep(20L)
        }
        assertTrue("Condition did not become true within ${timeoutMs}ms", check())
    }

    @Test
    fun readinessStates_distinguishRegisteredInitializedAndReady() {
        // Default bootstrap without handlers is strictly REGISTERED (never READY)
        assertEquals(AgentReadinessState.REGISTERED, UnifiedAgentRuntime.readinessState("artemis"))
        assertEquals(AgentReadinessState.REGISTERED, UnifiedAgentRuntime.readinessState("council"))
        assertEquals(AgentReadinessState.REGISTERED, UnifiedAgentRuntime.readinessState("forge"))
        assertEquals(AgentReadinessState.REGISTERED, UnifiedAgentRuntime.readinessState("workflow"))

        // Snapshot restore without bound handler yields INITIALIZED (not READY)
        val snap = UnifiedAgentRuntime.exportSnapshotJson()
        UnifiedAgentRuntime.clearForTest()
        assertTrue(UnifiedAgentRuntime.importSnapshotJson(snap) >= 4)
        assertEquals(AgentReadinessState.INITIALIZED, UnifiedAgentRuntime.readinessState("council"))
        assertFalse(UnifiedAgentRuntime.hasHandlerBound("council"))

        // Binding via MainViewModel upgrades all four agents to READY
        MainViewModel()
        assertEquals(AgentReadinessState.READY, UnifiedAgentRuntime.readinessState("artemis"))
        assertEquals(AgentReadinessState.READY, UnifiedAgentRuntime.readinessState("council"))
        assertEquals(AgentReadinessState.READY, UnifiedAgentRuntime.readinessState("forge"))
        assertEquals(AgentReadinessState.READY, UnifiedAgentRuntime.readinessState("workflow"))
    }

    @Test
    fun approvalEngine_enforcesTtlExpiryApprovedOnceSessionExpiryAndOperationFingerprint() {
        val t0 = 1_000_000L
        val fpA = UnifiedApprovalEngine.computeOperationFingerprint("mcp.remote_call", "{\"a\":1}")
        val fpB = UnifiedApprovalEngine.computeOperationFingerprint("mcp.remote_call", "{\"a\":2}")

        val expiring = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_ttl",
            agentId = "workflow",
            sessionId = "sess_ttl",
            stepId = "step_1",
            summaryFa = "تست",
            summaryEn = "Test",
            reasonFa = "دلیل",
            reasonEn = "Reason",
            ttlMs = 5_000L,
            operationFingerprint = fpA,
            createdAtMs = t0
        )
        assertNotNull(
            UnifiedApprovalEngine.resolveTicket(
                approvalId = expiring.approvalId,
                decision = UnifiedApprovalStatus.APPROVED_ONCE,
                expectedAgentId = "workflow",
                expectedSessionId = "sess_ttl",
                expectedStepId = "step_1",
                nowMs = t0 + 1_000L
            )
        )

        // Mismatched operation fingerprint must reject consumption without burning ticket
        assertNull(
            UnifiedApprovalEngine.consumeApprovedTicket(
                approvalId = expiring.approvalId,
                expectedAgentId = "workflow",
                expectedSessionId = "sess_ttl",
                expectedStepId = "step_1",
                expectedOperationFingerprint = fpB,
                nowMs = t0 + 2_000L
            )
        )
        assertEquals(
            UnifiedApprovalStatus.APPROVED_ONCE,
            UnifiedApprovalEngine.tickets.value.first { it.approvalId == expiring.approvalId }.status
        )

        // Past TTL consumption must return null and mark ticket EXPIRED
        assertNull(
            UnifiedApprovalEngine.consumeApprovedTicket(
                approvalId = expiring.approvalId,
                expectedAgentId = "workflow",
                expectedSessionId = "sess_ttl",
                expectedStepId = "step_1",
                expectedOperationFingerprint = fpA,
                nowMs = t0 + 6_000L
            )
        )
        assertEquals(
            UnifiedApprovalStatus.EXPIRED,
            UnifiedApprovalEngine.tickets.value.first { it.approvalId == expiring.approvalId }.status
        )

        // expireSessionTickets must expire unconsumed APPROVED_ONCE tickets as well as PENDING
        val pending = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_s",
            agentId = "artemis",
            sessionId = "sess_clear",
            stepId = "s1",
            summaryFa = "پ",
            summaryEn = "P",
            reasonFa = "r",
            reasonEn = "r"
        )
        val approved = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_s",
            agentId = "artemis",
            sessionId = "sess_clear",
            stepId = "s2",
            summaryFa = "آ",
            summaryEn = "A",
            reasonFa = "r",
            reasonEn = "r"
        )
        assertNotNull(UnifiedApprovalEngine.resolveTicket(approved.approvalId, UnifiedApprovalStatus.APPROVED_ONCE))
        assertEquals(2, UnifiedApprovalEngine.expireSessionTickets("sess_clear"))
        assertEquals(UnifiedApprovalStatus.EXPIRED, UnifiedApprovalEngine.tickets.value.first { it.approvalId == pending.approvalId }.status)
        assertEquals(UnifiedApprovalStatus.EXPIRED, UnifiedApprovalEngine.tickets.value.first { it.approvalId == approved.approvalId }.status)
    }

    @Test
    fun sharedToolRegistry_neverConsumesApprovalTicketWhenToolIsUnavailable() = runBlocking {
        // Default bootstrap tool mcp.remote_call is UNAVAILABLE
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_no_burn",
            agentId = "workflow",
            sessionId = "corr_no_burn",
            stepId = "node_mcp",
            summaryFa = "MCP",
            summaryEn = "MCP",
            reasonFa = "test",
            reasonEn = "test"
        )
        UnifiedApprovalEngine.resolveTicket(
            approvalId = ticket.approvalId,
            decision = UnifiedApprovalStatus.APPROVED_ONCE,
            expectedAgentId = "workflow",
            expectedSessionId = "corr_no_burn",
            expectedStepId = "node_mcp"
        )

        val res = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "corr_no_burn",
                taskId = "node_mcp",
                approvalTicketId = ticket.approvalId
            )
        )
        assertFalse(res.succeeded)
        assertEquals(ToolAvailabilityStatus.UNAVAILABLE, res.availability)
        // Ticket must still be APPROVED_ONCE (NOT burned by UNAVAILABLE backend!)
        assertEquals(
            UnifiedApprovalStatus.APPROVED_ONCE,
            UnifiedApprovalEngine.tickets.value.first { it.approvalId == ticket.approvalId }.status
        )
    }

    @Test
    fun localMcpTruthfulness_marksLocalAsSimulatedAndUnknownAsError() = runBlocking {
        val state = MainUiState(
            activeProjectId = "proj_astro",
            projects = listOf(WorkspaceProject(id = "proj_astro", name = "ASTRO", description = "Test", isActive = true)),
            mcpServers = listOf(
                McpServerNode(
                    id = "srv_local",
                    name = "Local Conduit",
                    endpoint = "local://deven-conduit",
                    transportType = "LOCAL_IPC",
                    isConnected = true,
                    latencyMs = 4,
                    tools = listOf(McpToolSpec("inspect_context", "Inspect", "{}", "{}")),
                    resources = emptyList()
                )
            )
        )

        val (_, knownJson) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_local",
            server = state.mcpServers.first(),
            toolName = "inspect_context",
            samplePayload = "{}",
            state = state,
            ctx = app
        )
        val knownRes = JSONObject(knownJson).getJSONObject("result")
        assertEquals("SIMULATED", knownRes.getString("status"))
        assertEquals("LOCAL_SIMULATED", knownRes.getString("executionMode"))
        assertFalse(knownRes.getBoolean("isError"))

        val (_, unknownJson) = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
            serverId = "srv_local",
            server = state.mcpServers.first(),
            toolName = "non_existent_remote_tool",
            samplePayload = "{}",
            state = state,
            ctx = app
        )
        val unknownRes = JSONObject(unknownJson).getJSONObject("result")
        assertEquals("UNSUPPORTED_LOCAL_TOOL", unknownRes.getString("status"))
        assertTrue(unknownRes.getBoolean("isError"))

        // Via SharedToolRegistry on MainViewModel: non-HTTP local MCP returns SIMULATED, never AVAILABLE succeeded=true
        val vm = MainViewModel()
        vm._uiState.update { it.copy(mcpServers = state.mcpServers) }
        val argsJson = """{"serverId":"srv_local","toolName":"inspect_context","arguments":"{}"}"""
        val fp = UnifiedApprovalEngine.computeOperationFingerprint("mcp.remote_call", argsJson)
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_sim_mcp",
            agentId = "workflow",
            sessionId = "corr_sim_mcp",
            stepId = "mcp_1",
            summaryFa = "MCP",
            summaryEn = "MCP",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = fp
        )
        UnifiedApprovalEngine.resolveTicket(ticket.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)

        val toolRes = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                argumentsJson = argsJson,
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "corr_sim_mcp",
                taskId = "mcp_1",
                approvalTicketId = ticket.approvalId
            )
        )
        assertFalse(toolRes.succeeded)
        assertEquals(ToolAvailabilityStatus.SIMULATED, toolRes.availability)
    }

    @Test
    fun asyncRuntimeDispatch_doesNotEmitCompletedWhileStillRunning() = runBlocking {
        val desc = UnifiedAgentRuntime.agents.value["council"]!!
        UnifiedAgentRuntime.registerAgent(desc) { req ->
            AgentTaskResult(
                taskId = req.taskId,
                correlationId = req.correlationId,
                agentId = "council",
                succeeded = true,
                outputSummary = "Running asynchronously",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }
        val req = AgentTaskRequest(
            correlationId = "corr_async_life",
            targetAgentId = "council",
            projectId = "proj_astro",
            objective = "Deep review"
        )
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = req.correlationId,
            agentId = req.targetAgentId,
            sessionId = req.correlationId,
            stepId = req.taskId,
            projectId = req.projectId,
            summaryFa = "بررسی شورا",
            summaryEn = "Council review",
            reasonFa = "test",
            reasonEn = "test",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint(req.targetAgentId, req.objective)
        )
        UnifiedApprovalEngine.resolveTicket(ticket.approvalId, UnifiedApprovalStatus.APPROVED_ONCE)
        val res = UnifiedAgentRuntime.dispatchTask(req, approvalTicketId = ticket.approvalId)
        assertTrue(res.succeeded)
        assertEquals(AgentLifecycleState.RUNNING, UnifiedAgentRuntime.agents.value["council"]?.lifecycleState)
        assertFalse(
            DevenSystemEventBus.traceForCorrelation("corr_async_life")
                .any { it.type == DevenSystemEventType.AGENT_COMPLETED }
        )

        UnifiedAgentRuntime.completeAsyncTask(
            agentId = "council",
            correlationId = "corr_async_life",
            taskId = res.taskId,
            projectId = "proj_astro",
            terminalState = AgentLifecycleState.COMPLETED,
            summaryFa = "پایان",
            summaryEn = "Done"
        )
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["council"]?.lifecycleState)
        assertTrue(
            DevenSystemEventBus.traceForCorrelation("corr_async_life")
                .any { it.type == DevenSystemEventType.AGENT_COMPLETED }
        )
    }

    @Test
    fun artemisTimeout_stopsUnderlyingMissionInsteadOfLeavingItRunning() = runBlocking {
        val vm = MainViewModel()
        val hangingPlanner = ArtemisActionPlanner { _, _, _, _, _ ->
            delay(5_000L)
            Result.success(
                ArtemisActionPlan(
                    thought = "Never reached",
                    actionType = ArtemisActionType.WAIT,
                    riskLevel = ArtemisRiskLevel.SAFE,
                    confidencePercent = 90
                )
            )
        }
        val mockDevice = object : ArtemisDeviceController {
            override fun isAccessibilityConnected(): Boolean = true
            override fun supportsVisualScreenshot(): Boolean = false
            override suspend fun observeCurrentScreen(includeScreenshot: Boolean): ArtemisScreenObservation =
                ArtemisScreenObservation(
                    packageName = "com.example",
                    elements = listOf(ArtemisUiElement(1, text = "OK", className = "android.widget.Button", isClickable = true))
                )
            override suspend fun executeAction(
                plan: ArtemisActionPlan,
                lastObservation: ArtemisScreenObservation
            ): ArtemisActionExecutionResult = ArtemisActionExecutionResult(true, "ok", "ok")
        }
        vm.setArtemisDependenciesForTest(hangingPlanner, mockDevice, postActionDelayMs = 0L)

        val req = AgentTaskRequest(
            correlationId = "corr_artemis_timeout",
            targetAgentId = "artemis",
            projectId = vm.uiState.value.activeProjectId,
            objective = "Slow hanging mission",
            requiresApproval = true,
            payload = mapOf("timeoutMs" to "300")
        )
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = req.correlationId,
            agentId = req.targetAgentId,
            sessionId = req.correlationId,
            stepId = req.taskId,
            projectId = req.projectId,
            summaryFa = "تست زمان‌انتظار آرتمیس",
            summaryEn = "Artemis timeout test",
            reasonFa = "تأیید یک‌بارمصرف اجرای مأموریت آرتمیس در تست",
            reasonEn = "Single-use approval for Artemis timeout test mission",
            operationFingerprint = UnifiedApprovalEngine.computeOperationFingerprint(req.targetAgentId, req.objective)
        )
        assertNotNull(
            UnifiedApprovalEngine.resolveTicket(
                approvalId = ticket.approvalId,
                decision = UnifiedApprovalStatus.APPROVED_ONCE,
                expectedAgentId = req.targetAgentId,
                expectedSessionId = req.correlationId,
                expectedStepId = req.taskId
            )
        )
        val res = UnifiedAgentRuntime.dispatchTask(
            req,
            approvalTicketId = ticket.approvalId
        )
        assertFalse(res.succeeded)
        assertEquals(AgentLifecycleState.STOPPED, res.lifecycleState)
        assertTrue(res.outputSummary.contains("stopped", ignoreCase = true))
        awaitCondition {
            vm.artemisCoordinator.state.value.phase == ArtemisSessionPhase.STOPPED
        }
        assertTrue(
            DevenSystemEventBus.traceForCorrelation("corr_artemis_timeout")
                .any { it.type == DevenSystemEventType.WORKFLOW_FAILED }
        )
    }

    @Test
    fun endToEndMiniMission_routesContextSnapshotAndForgeThroughSharedRuntime() = runBlocking {
        val vm = MainViewModel()
        val astro = WorkspaceProject(id = "proj_astro", name = "ASTRO", description = "Telemetry", isActive = true)
        val other = WorkspaceProject(id = "proj_other", name = "OTHER", description = "Billing", isActive = false)
        vm._uiState.update {
            it.copy(
                activeProjectId = astro.id,
                projects = listOf(astro, other),
                memories = listOf(
                    KnowledgePack(
                        id = "m_astro_43",
                        title = "ASTRO Core Rule",
                        summary = "Deterministic retry policy",
                        category = "ARCH",
                        tokenSize = "80 tok",
                        importanceScore = 0.95f,
                        sourceOrigin = "ASTRO",
                        isLockedDecision = true,
                        projectId = astro.id,
                        scope = ContextScope.PROJECT
                    ),
                    KnowledgePack(
                        id = "m_other_43",
                        title = "OTHER Secret Rule",
                        summary = "Private tax ledger",
                        category = "FIN",
                        tokenSize = "80 tok",
                        importanceScore = 0.95f,
                        sourceOrigin = "OTHER",
                        isLockedDecision = true,
                        projectId = other.id,
                        scope = ContextScope.PROJECT
                    )
                )
            )
        }

        val ctxRes = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.context_snapshot",
                agentId = "forge",
                projectId = astro.id,
                correlationId = "corr_e2e_43"
            )
        )
        assertTrue(ctxRes.succeeded)
        assertTrue(ctxRes.outputText.contains("project=proj_astro"))
        assertTrue(ctxRes.outputText.contains("memories=1"))

        val forgeRes = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(
                correlationId = "corr_e2e_43",
                targetAgentId = "forge",
                projectId = astro.id,
                objective = "Compile ASTRO deterministic retry directive"
            )
        )
        assertTrue(forgeRes.succeeded)
        assertEquals(AgentLifecycleState.COMPLETED, forgeRes.lifecycleState)
        val latest = vm.uiState.value.compiledPrompts.first().compiledContent
        assertTrue(latest.contains("ASTRO Core Rule"))
        assertFalse(latest.contains("OTHER Secret Rule"))

        // EventBus trace connects context snapshot + forge start + forge complete under one correlationId
        val trace = DevenSystemEventBus.traceForCorrelation("corr_e2e_43")
        assertTrue(trace.any { it.type == DevenSystemEventType.MCP_TOOL_INVOKED })
        assertTrue(trace.any { it.type == DevenSystemEventType.AGENT_STARTED })
        assertTrue(trace.any { it.type == DevenSystemEventType.AGENT_COMPLETED })
    }

    @Test
    fun productionRouting_andStaleTicketExpiration_coverAllFourAgents() {
        val vm = MainViewModel()

        // startArtemisMission routes through UnifiedAgentRuntime.dispatchTask
        vm.startArtemisMission(goal = "Inspect active window")
        awaitCondition {
            DevenSystemEventBus.events.value.any {
                it.type == DevenSystemEventType.AGENT_STARTED && it.agentId == "artemis"
            }
        }

        // executeMultiAppCouncilDeliberation routes through UnifiedAgentRuntime.dispatchTask
        vm.executeMultiAppCouncilDeliberation("Verify Wave 43 runtime routing")
        awaitCondition {
            DevenSystemEventBus.events.value.any {
                it.type == DevenSystemEventType.AGENT_STARTED && it.agentId == "council"
            }
        }

        // startExecutableNodeGraph routes through UnifiedAgentRuntime.dispatchTask
        vm.startExecutableNodeGraph()
        awaitCondition {
            DevenSystemEventBus.events.value.any {
                it.type == DevenSystemEventType.AGENT_STARTED && it.agentId == "workflow"
            }
        }

        // expireStaleTickets clears expired PENDING and APPROVED_ONCE tickets across sessions
        val t0 = 5_000_000L
        val stalePending = UnifiedApprovalEngine.openTicket(
            correlationId = "c_stale_1",
            agentId = "workflow",
            sessionId = "s_stale",
            stepId = "n1",
            summaryFa = "ک",
            summaryEn = "S",
            reasonFa = "r",
            reasonEn = "r",
            ttlMs = 1_000L,
            createdAtMs = t0
        )
        val staleApproved = UnifiedApprovalEngine.openTicket(
            correlationId = "c_stale_2",
            agentId = "workflow",
            sessionId = "s_stale",
            stepId = "n2",
            summaryFa = "ک",
            summaryEn = "S",
            reasonFa = "r",
            reasonEn = "r",
            ttlMs = 1_000L,
            createdAtMs = t0
        )
        assertNotNull(UnifiedApprovalEngine.resolveTicket(staleApproved.approvalId, UnifiedApprovalStatus.APPROVED_ONCE, nowMs = t0 + 100L))
        assertEquals(2, UnifiedApprovalEngine.expireStaleTickets(nowMs = t0 + 2_000L))
        assertEquals(UnifiedApprovalStatus.EXPIRED, UnifiedApprovalEngine.tickets.value.first { it.approvalId == stalePending.approvalId }.status)
        assertEquals(UnifiedApprovalStatus.EXPIRED, UnifiedApprovalEngine.tickets.value.first { it.approvalId == staleApproved.approvalId }.status)

        vm.workflowAndGovernanceCoordinator.cancelJobs()
    }
}
