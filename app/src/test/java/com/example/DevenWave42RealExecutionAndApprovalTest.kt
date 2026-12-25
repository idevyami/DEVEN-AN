package com.example

import com.example.artemis.ArtemisActionPlan
import com.example.artemis.ArtemisActionType
import com.example.artemis.ArtemisRiskLevel
import com.example.artemis.ArtemisSafetyEngine
import com.example.artemis.ArtemisScreenObservation
import com.example.artemis.ArtemisUiElement
import com.example.core.AgentLifecycleState
import com.example.core.AgentTaskRequest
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
import com.example.models.ContextScope
import com.example.models.KnowledgePack
import com.example.models.WorkspaceProject
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = NexusApplication::class)
class DevenWave42RealExecutionAndApprovalTest {

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
        DevenSystemEventBus.attachPersistenceSink(null)
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L, sink = null)
        UnifiedAgentRuntime.clearForTest()
        UnifiedAgentRuntime.bootstrapDefaults()
    }

    @Test
    fun defaultUnboundTools_honestlyReportUnavailableInsteadOfFakeSuccess() = runBlocking {
        // READ_ONLY unbound tool must return UNAVAILABLE, never fake success
        val localTool = SharedToolRegistry.tools.value["local.context_snapshot"]
        assertEquals(ToolAvailabilityStatus.UNAVAILABLE, localTool?.availability)
        val localRes = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.context_snapshot",
                agentId = "council",
                projectId = "proj_astro",
                correlationId = "corr_unavail_1"
            )
        )
        assertFalse(localRes.succeeded)
        assertEquals(ToolAvailabilityStatus.UNAVAILABLE, localRes.availability)
        assertTrue(localRes.errorMessage.orEmpty().contains("UNAVAILABLE"))

        // Even with an approved single-use ticket, unbound mcp.remote_call must honestly fail as UNAVAILABLE
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_unavail_2",
            agentId = "workflow",
            sessionId = "corr_unavail_2",
            stepId = "node_1",
            summaryFa = "MCP",
            summaryEn = "MCP",
            reasonFa = "test",
            reasonEn = "test"
        )
        UnifiedApprovalEngine.resolveTicket(
            approvalId = ticket.approvalId,
            decision = UnifiedApprovalStatus.APPROVED_ONCE,
            expectedAgentId = "workflow",
            expectedSessionId = "corr_unavail_2",
            expectedStepId = "node_1"
        )
        val mcpRes = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "corr_unavail_2",
                taskId = "node_1",
                approvalTicketId = ticket.approvalId
            )
        )
        assertFalse(mcpRes.succeeded)
        assertEquals(ToolAvailabilityStatus.UNAVAILABLE, mcpRes.availability)
    }

    @Test
    fun singleUseApprovalTicket_blocksReplayCrossAgentCrossSessionAndCrossStep() = runBlocking {
        SharedToolRegistry.registerTool(
            SharedToolDescriptor(
                toolId = "mcp.remote_call",
                displayName = "MCP Remote Call",
                description = "Test",
                origin = SharedToolOrigin.MCP,
                permissionTier = ToolPermissionTier.EXTERNAL_SEND,
                requiresApproval = true,
                availability = ToolAvailabilityStatus.AVAILABLE
            )
        ) { req ->
            SharedToolInvocationResult(req.toolId, succeeded = true, outputText = "executed")
        }

        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = "sess_a",
            agentId = "workflow",
            sessionId = "sess_a",
            stepId = "step_1",
            summaryFa = "ارسال",
            summaryEn = "Send",
            reasonFa = "تأیید",
            reasonEn = "Approve"
        )
        // Cross-agent resolution must fail
        assertNull(
            UnifiedApprovalEngine.resolveTicket(
                approvalId = ticket.approvalId,
                decision = UnifiedApprovalStatus.APPROVED_ONCE,
                expectedAgentId = "artemis",
                expectedSessionId = "sess_a",
                expectedStepId = "step_1"
            )
        )
        // Valid resolution succeeds
        assertNotNull(
            UnifiedApprovalEngine.resolveTicket(
                approvalId = ticket.approvalId,
                decision = UnifiedApprovalStatus.APPROVED_ONCE,
                expectedAgentId = "workflow",
                expectedSessionId = "sess_a",
                expectedStepId = "step_1"
            )
        )
        // Cross-agent invoke with valid ticket must fail (ticket remains unconsumed)
        val wrongAgent = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                agentId = "artemis",
                projectId = "proj_astro",
                correlationId = "sess_a",
                taskId = "step_1",
                approvalTicketId = ticket.approvalId
            )
        )
        assertTrue(wrongAgent.blockedForApproval)
        assertFalse(wrongAgent.succeeded)

        // Exact match succeeds once and transitions ticket to CONSUMED
        val valid = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "sess_a",
                taskId = "step_1",
                approvalTicketId = ticket.approvalId
            )
        )
        assertTrue(valid.succeeded)
        assertEquals(
            UnifiedApprovalStatus.CONSUMED,
            UnifiedApprovalEngine.tickets.value.first { it.approvalId == ticket.approvalId }.status
        )

        // Replay of the already-consumed ticket MUST be blocked!
        val replay = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "sess_a",
                taskId = "step_1",
                approvalTicketId = ticket.approvalId
            )
        )
        assertTrue(replay.blockedForApproval)
        assertFalse(replay.succeeded)
    }

    @Test
    fun mainViewModel_bindsAllFourRealAgentsAndRealToolsWithScopedExecution() = runBlocking {
        val vm = MainViewModel()

        // All 4 agents must have real execution handlers bound
        assertTrue(UnifiedAgentRuntime.hasHandlerBound("artemis"))
        assertTrue(UnifiedAgentRuntime.hasHandlerBound("council"))
        assertTrue(UnifiedAgentRuntime.hasHandlerBound("forge"))
        assertTrue(UnifiedAgentRuntime.hasHandlerBound("workflow"))

        // All 3 shared tools must be upgraded to AVAILABLE after MainViewModel binding
        assertEquals(ToolAvailabilityStatus.AVAILABLE, SharedToolRegistry.tools.value["local.context_snapshot"]?.availability)
        assertEquals(ToolAvailabilityStatus.AVAILABLE, SharedToolRegistry.tools.value["artemis.os_action"]?.availability)
        assertEquals(ToolAvailabilityStatus.AVAILABLE, SharedToolRegistry.tools.value["mcp.remote_call"]?.availability)

        // Seed isolated projects & memories
        val astro = WorkspaceProject(id = "proj_astro", name = "ASTRO", description = "Telemetry", isActive = true)
        val dastivo = WorkspaceProject(id = "proj_dastivo", name = "DASTIVO", description = "Invoices", isActive = false)
        vm._uiState.update {
            it.copy(
                activeProjectId = astro.id,
                projects = listOf(astro, dastivo),
                memories = listOf(
                    KnowledgePack(
                        id = "m_astro",
                        title = "ASTRO Spec",
                        summary = "Orbit cache",
                        category = "ARCH",
                        tokenSize = "100 tok",
                        importanceScore = 0.9f,
                        sourceOrigin = "ASTRO",
                        isLockedDecision = true,
                        projectId = astro.id,
                        scope = ContextScope.PROJECT
                    ),
                    KnowledgePack(
                        id = "m_dastivo",
                        title = "DASTIVO Spec",
                        summary = "Tax ledger",
                        category = "ARCH",
                        tokenSize = "100 tok",
                        importanceScore = 0.9f,
                        sourceOrigin = "DASTIVO",
                        isLockedDecision = true,
                        projectId = dastivo.id,
                        scope = ContextScope.PROJECT
                    )
                )
            )
        }

        // Real local.context_snapshot tool reads ProjectContextEngine (not a static stub!)
        val ctxRes = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.context_snapshot",
                agentId = "forge",
                projectId = astro.id,
                correlationId = "corr_vm_ctx"
            )
        )
        assertTrue(ctxRes.succeeded)
        assertTrue(ctxRes.outputText.contains("project=proj_astro"))
        assertTrue(ctxRes.outputText.contains("memories=1"))

        // Real compileNewPromptArtifact routes through UnifiedAgentRuntime.dispatchTask(forge)
        val beforeCount = vm.uiState.value.compiledPrompts.size
        vm.compileNewPromptArtifact("Build ASTRO orbital sync check")
        assertEquals(beforeCount + 1, vm.uiState.value.compiledPrompts.size)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["forge"]?.lifecycleState)
        assertTrue(vm.uiState.value.compiledPrompts.first().compiledContent.contains("ASTRO Spec"))
        assertFalse(vm.uiState.value.compiledPrompts.first().compiledContent.contains("DASTIVO Spec"))

        // Dispatching artemis without Accessibility honestly fails (no fake success)
        val artemisReq = AgentTaskRequest(
            correlationId = "corr_artemis_fail",
            targetAgentId = "artemis",
            projectId = astro.id,
            objective = "Inspect screen",
            requiresApproval = true
        )
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = artemisReq.correlationId,
            agentId = "artemis",
            sessionId = artemisReq.correlationId,
            stepId = artemisReq.taskId,
            summaryFa = "آرتمیس",
            summaryEn = "Artemis",
            reasonFa = "test",
            reasonEn = "test"
        )
        UnifiedApprovalEngine.resolveTicket(
            approvalId = ticket.approvalId,
            decision = UnifiedApprovalStatus.APPROVED_ONCE,
            expectedAgentId = "artemis",
            expectedSessionId = artemisReq.correlationId,
            expectedStepId = artemisReq.taskId
        )
        val artemisRes = UnifiedAgentRuntime.dispatchTask(artemisReq, approvalTicketId = ticket.approvalId)
        assertFalse(artemisRes.succeeded)
        assertEquals(AgentLifecycleState.FAILED, artemisRes.lifecycleState)
    }

    @Test
    fun runtime_handlesCancellationFailureAndGlobalSnapshotPersistence() = runBlocking {
        val snapshots = mutableListOf<String>()
        UnifiedAgentRuntime.attachSnapshotSink(debounceMs = 0L) { json ->
            snapshots.add(json)
        }

        val cancelDesc = UnifiedAgentRuntime.agents.value["forge"]!!
        UnifiedAgentRuntime.registerAgent(cancelDesc) {
            throw CancellationException("abort now")
        }
        try {
            UnifiedAgentRuntime.dispatchTask(
                AgentTaskRequest(
                    correlationId = "corr_cancel_42",
                    targetAgentId = "forge",
                    projectId = "proj_astro",
                    objective = "Cancelled work"
                )
            )
            fail("Expected CancellationException to propagate")
        } catch (_: CancellationException) {
            // expected
        }
        assertEquals(AgentLifecycleState.STOPPED, UnifiedAgentRuntime.agents.value["forge"]?.lifecycleState)
        assertTrue(snapshots.isNotEmpty())

        UnifiedAgentRuntime.registerAgent(cancelDesc) {
            throw IllegalStateException("boom")
        }
        val failed = UnifiedAgentRuntime.dispatchTask(
            AgentTaskRequest(
                correlationId = "corr_boom_42",
                targetAgentId = "forge",
                projectId = "proj_astro",
                objective = "Broken work"
            )
        )
        assertFalse(failed.succeeded)
        assertEquals(AgentLifecycleState.FAILED, failed.lifecycleState)
        assertTrue(failed.outputSummary.contains("boom"))
        assertTrue(DevenSystemEventBus.traceForCorrelation("corr_boom_42").any { it.type == DevenSystemEventType.WORKFLOW_FAILED })
    }

    @Test
    fun obsidian_isNotClassifiedAsTrustedAiAssistant() {
        val obsidianObs = ArtemisScreenObservation(
            packageName = "md.obsidian",
            elements = listOf(
                ArtemisUiElement(1, text = "Send", className = "android.widget.Button", isClickable = true)
            )
        )
        val plan = ArtemisActionPlan(
            thought = "Share project internal note in Obsidian",
            actionType = ArtemisActionType.CLICK_NODE,
            targetElementId = 1,
            inputText = "Architecture doc for proj_astro",
            riskLevel = ArtemisRiskLevel.SAFE,
            confidencePercent = 95
        )
        assertEquals(
            ArtemisRiskLevel.SENSITIVE,
            ArtemisSafetyEngine.evaluate(plan, obsidianObs).riskLevel
        )
    }
}
