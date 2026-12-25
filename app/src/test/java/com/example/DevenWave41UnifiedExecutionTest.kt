package com.example

import com.example.artemis.ArtemisActionExecutionResult
import com.example.artemis.ArtemisActionPlan
import com.example.artemis.ArtemisActionPlanner
import com.example.artemis.ArtemisActionType
import com.example.artemis.ArtemisAgentEngine
import com.example.artemis.ArtemisApprovalDecision
import com.example.artemis.ArtemisDeviceController
import com.example.artemis.ArtemisOriginSource
import com.example.artemis.ArtemisRiskLevel
import com.example.artemis.ArtemisSafetyEngine
import com.example.artemis.ArtemisScreenObservation
import com.example.artemis.ArtemisSessionPhase
import com.example.artemis.ArtemisStepRecord
import com.example.artemis.ArtemisUiElement
import com.example.core.AgentLifecycleState
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.SharedToolDescriptor
import com.example.core.SharedToolInvocationRequest
import com.example.core.SharedToolInvocationResult
import com.example.core.SharedToolOrigin
import com.example.core.SharedToolRegistry
import com.example.core.ToolPermissionTier
import com.example.core.UnifiedAgentRuntime
import com.example.core.UnifiedApprovalEngine
import com.example.core.UnifiedApprovalStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
class DevenWave41UnifiedExecutionTest {

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
        DevenSystemEventBus.attachPersistenceSink(null)
        UnifiedAgentRuntime.clearForTest()
        UnifiedAgentRuntime.bootstrapDefaults()
    }

    @Test
    fun unifiedApprovalEngine_rejectsDuplicateCrossSessionAndStaleResolutions() {
        val ticket = UnifiedApprovalEngine.openTicket(
            correlationId = "corr_w41_apr",
            agentId = "artemis",
            sessionId = "sess_1",
            stepId = "step_2",
            projectId = "proj_astro",
            summaryFa = "ارسال پیام",
            summaryEn = "Send message",
            reasonFa = "نیاز به تأیید",
            reasonEn = "Needs approval"
        )
        assertEquals(1, UnifiedApprovalEngine.pendingTickets().size)

        // Wrong session must fail
        assertNull(
            UnifiedApprovalEngine.resolveTicket(
                approvalId = ticket.approvalId,
                decision = UnifiedApprovalStatus.APPROVED_ONCE,
                expectedSessionId = "sess_other",
                expectedStepId = "step_2"
            )
        )
        // Wrong step must fail
        assertNull(
            UnifiedApprovalEngine.resolveTicket(
                approvalId = ticket.approvalId,
                decision = UnifiedApprovalStatus.APPROVED_ONCE,
                expectedSessionId = "sess_1",
                expectedStepId = "step_9"
            )
        )
        // Valid resolution succeeds once
        val approved = UnifiedApprovalEngine.resolveTicket(
            approvalId = ticket.approvalId,
            decision = UnifiedApprovalStatus.APPROVED_ONCE,
            expectedSessionId = "sess_1",
            expectedStepId = "step_2"
        )
        assertNotNull(approved)
        assertEquals(UnifiedApprovalStatus.APPROVED_ONCE, approved?.status)

        // Duplicate resolution must fail
        assertNull(
            UnifiedApprovalEngine.resolveTicket(
                approvalId = ticket.approvalId,
                decision = UnifiedApprovalStatus.REJECTED,
                expectedSessionId = "sess_1",
                expectedStepId = "step_2"
            )
        )

        // Session expiration clears pending tickets
        UnifiedApprovalEngine.openTicket(
            correlationId = "corr_w41_exp",
            agentId = "workflow",
            sessionId = "sess_expire",
            stepId = "node_1",
            summaryFa = "گام",
            summaryEn = "Step",
            reasonFa = "دلیل",
            reasonEn = "Reason"
        )
        assertEquals(1, UnifiedApprovalEngine.expireSessionTickets("sess_expire"))
        assertEquals(0, UnifiedApprovalEngine.pendingTickets().size)
    }

    @Test
    fun sharedToolRegistry_enforcesApprovalTiersPropagatesCancellationAndEmitsEvents() = runBlocking {
        assertTrue(SharedToolRegistry.toolsForTier(ToolPermissionTier.READ_ONLY).any { it.toolId == "local.context_snapshot" })
        assertTrue(SharedToolRegistry.toolsForTier(ToolPermissionTier.OS_CONTROL).any { it.toolId == "artemis.os_action" })

        // Bind a real AVAILABLE test executor on mcp.remote_call (bootstrapDefaults are honestly UNAVAILABLE)
        SharedToolRegistry.registerTool(
            SharedToolDescriptor(
                toolId = "mcp.remote_call",
                displayName = "MCP Remote Tool Call",
                description = "Test executor",
                origin = SharedToolOrigin.MCP,
                permissionTier = ToolPermissionTier.EXTERNAL_SEND,
                requiresApproval = true,
                availability = com.example.core.ToolAvailabilityStatus.AVAILABLE
            )
        ) { req ->
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = true,
                outputText = "ok:${req.taskId}"
            )
        }

        val blocked = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "corr_tool_41",
                taskId = "node_mcp_1"
            )
        )
        assertTrue(blocked.blockedForApproval)
        assertFalse(blocked.succeeded)
        val ticketId = blocked.approvalTicketId
        assertNotNull(ticketId)

        UnifiedApprovalEngine.resolveTicket(
            approvalId = ticketId!!,
            decision = UnifiedApprovalStatus.APPROVED_ONCE,
            expectedAgentId = "workflow",
            expectedSessionId = "corr_tool_41",
            expectedStepId = "node_mcp_1"
        )

        val approved = SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "mcp.remote_call",
                agentId = "workflow",
                projectId = "proj_astro",
                correlationId = "corr_tool_41",
                taskId = "node_mcp_1",
                approvalTicketId = ticketId
            )
        )
        assertTrue(approved.succeeded)
        val trace = DevenSystemEventBus.traceForCorrelation("corr_tool_41")
        assertTrue(trace.any { it.type == DevenSystemEventType.APPROVAL_REQUIRED })
        assertTrue(trace.any { it.type == DevenSystemEventType.MCP_TOOL_INVOKED })

        // CancellationException must propagate instead of being swallowed
        SharedToolRegistry.registerTool(
            SharedToolDescriptor(
                toolId = "test.cancel_tool",
                displayName = "Cancel Test Tool",
                description = "Throws CancellationException",
                origin = SharedToolOrigin.LOCAL,
                permissionTier = ToolPermissionTier.READ_ONLY
            )
        ) {
            throw CancellationException("simulated coroutine cancellation")
        }
        try {
            SharedToolRegistry.invokeTool(
                SharedToolInvocationRequest(
                    toolId = "test.cancel_tool",
                    agentId = "workflow",
                    projectId = "proj_astro",
                    correlationId = "corr_cancel_41"
                )
            )
            fail("Expected CancellationException to propagate")
        } catch (_: CancellationException) {
            // expected
        }
    }

    @Test
    fun unifiedAgentRuntime_snapshotRoundTripConvertsRunningToPausedAndPreservesMessages() {
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "artemis",
            nextState = AgentLifecycleState.RUNNING,
            projectId = "proj_astro",
            correlationId = "sess_snap_41"
        )
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "council",
            nextState = AgentLifecycleState.COMPLETED,
            projectId = "proj_astro",
            correlationId = "council_snap_41"
        )
        UnifiedAgentRuntime.sendAgentMessage(
            correlationId = "sess_snap_41",
            projectId = "proj_astro",
            fromAgentId = "council",
            toAgentId = "forge",
            subject = "Handoff ready",
            body = "Synthesized findings"
        )

        val snapshotJson = UnifiedAgentRuntime.exportSnapshotJson()
        UnifiedAgentRuntime.clearForTest()
        val restoredCount = UnifiedAgentRuntime.importSnapshotJson(snapshotJson)
        assertEquals(4, restoredCount)

        // RUNNING must restore safely as PAUSED after process restart
        assertEquals(AgentLifecycleState.PAUSED, UnifiedAgentRuntime.agents.value["artemis"]?.lifecycleState)
        assertEquals("proj_astro", UnifiedAgentRuntime.agents.value["artemis"]?.activeProjectId)
        assertEquals("sess_snap_41", UnifiedAgentRuntime.agents.value["artemis"]?.activeCorrelationId)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["council"]?.lifecycleState)
        assertEquals(1, UnifiedAgentRuntime.messagesForCorrelation("sess_snap_41").size)
    }

    @Test
    fun artemisEngine_drivesUnifiedRuntimeLifecycleAndUnifiedApprovalTicket() = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var callCount = 0
            val obs = ArtemisScreenObservation(
                packageName = "com.example.bank",
                elements = listOf(
                    ArtemisUiElement(10, text = "Confirm Transfer", className = "android.widget.Button", isClickable = true)
                ),
                visibleTextSummary = "Transfer $50"
            )
            val engine = ArtemisAgentEngine(
                scope = testScope,
                plannerProvider = {
                    object : ArtemisActionPlanner {
                        override suspend fun planNextAction(
                            goal: String,
                            observation: ArtemisScreenObservation,
                            stepHistory: List<ArtemisStepRecord>,
                            extraHint: String,
                            isPersian: Boolean
                        ): Result<ArtemisActionPlan> {
                            callCount++
                            return if (callCount == 1) {
                                Result.success(
                                    ArtemisActionPlan(
                                        thought = "Tap confirm",
                                        actionType = ArtemisActionType.CLICK_NODE,
                                        targetElementId = 10,
                                        riskLevel = ArtemisRiskLevel.SENSITIVE,
                                        confidencePercent = 95
                                    )
                                )
                            } else {
                                Result.success(
                                    ArtemisActionPlan(
                                        thought = "Done",
                                        actionType = ArtemisActionType.FINISH,
                                        extractedResult = "Completed transfer",
                                        riskLevel = ArtemisRiskLevel.SAFE,
                                        confidencePercent = 99
                                    )
                                )
                            }
                        }
                    }
                },
                deviceControllerProvider = {
                    object : ArtemisDeviceController {
                        override fun isAccessibilityConnected(): Boolean = true
                        override fun supportsVisualScreenshot(): Boolean = false
                        override suspend fun observeCurrentScreen(includeScreenshot: Boolean): ArtemisScreenObservation = obs
                        override suspend fun executeAction(
                            plan: ArtemisActionPlan,
                            lastObservation: ArtemisScreenObservation
                        ): ArtemisActionExecutionResult = ArtemisActionExecutionResult(true, "انجام شد", "Done")
                    }
                },
                isPersianProvider = { false },
                postActionDelayMsProvider = { 0L },
                projectIdProvider = { "proj_astro" }
            )

            engine.startMission(
                goal = "Confirm test transfer",
                origin = ArtemisOriginSource.AI_COUNCIL,
                maxSteps = 4
            )

            withTimeout(2_000L) {
                while (engine.state.value.phase != ArtemisSessionPhase.AWAITING_APPROVAL) {
                    kotlinx.coroutines.delay(10L)
                }
            }

            assertEquals(AgentLifecycleState.AWAITING_APPROVAL, UnifiedAgentRuntime.agents.value["artemis"]?.lifecycleState)
            assertEquals("proj_astro", UnifiedAgentRuntime.agents.value["artemis"]?.activeProjectId)
            val openTickets = UnifiedApprovalEngine.pendingTickets()
            assertEquals(1, openTickets.size)
            assertEquals("artemis", openTickets.first().agentId)
            assertEquals("step_1", openTickets.first().stepId)

            val sessionId = engine.state.value.sessionId
            engine.resolvePendingApproval(
                decision = ArtemisApprovalDecision.APPROVE_ONCE,
                expectedSessionId = sessionId,
                expectedStepNumber = 1
            )

            withTimeout(2_000L) {
                while (engine.state.value.phase != ArtemisSessionPhase.COMPLETED) {
                    kotlinx.coroutines.delay(10L)
                }
            }

            assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["artemis"]?.lifecycleState)
            assertEquals(0, UnifiedApprovalEngine.pendingTickets().size)
            val resolvedTicket = UnifiedApprovalEngine.tickets.value.first { it.approvalId == openTickets.first().approvalId }
            assertEquals(UnifiedApprovalStatus.CONSUMED, resolvedTicket.status)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun outboundPolicyDefault_allowsProjectInternalToTrustedAiAppsAndStillBlocksSecrets() {
        val claudeObs = ArtemisScreenObservation(
            packageName = "com.anthropic.claude",
            elements = listOf(
                ArtemisUiElement(1, text = "Send", className = "android.widget.Button", isClickable = true)
            )
        )
        val projectSend = ArtemisActionPlan(
            thought = "Send internal project summary",
            actionType = ArtemisActionType.CLICK_NODE,
            targetElementId = 1,
            inputText = "Review module graph for proj_astro",
            riskLevel = ArtemisRiskLevel.SAFE,
            confidencePercent = 94
        )
        assertTrue(ArtemisSafetyEngine.DEFAULT_ALLOW_PROJECT_INTERNAL_TO_AI_APPS)
        assertEquals(ArtemisRiskLevel.SAFE, ArtemisSafetyEngine.evaluate(projectSend, claudeObs).riskLevel)
        assertEquals(
            ArtemisRiskLevel.SENSITIVE,
            ArtemisSafetyEngine.evaluate(projectSend, claudeObs, allowProjectInternalToAiApps = false).riskLevel
        )
        assertEquals(
            ArtemisRiskLevel.SENSITIVE,
            ArtemisSafetyEngine.evaluate(projectSend.copy(inputText = "API_KEY=sk-1234567890abcdefgh"), claudeObs).riskLevel
        )
        assertEquals(
            ArtemisRiskLevel.SENSITIVE,
            ArtemisSafetyEngine.evaluate(projectSend.copy(inputText = "Shaba IR120170000000123456789012"), claudeObs).riskLevel
        )
        assertEquals(
            ArtemisRiskLevel.SENSITIVE,
            ArtemisSafetyEngine.evaluate(projectSend.copy(inputText = "CONFIDENTIAL launch notes"), claudeObs).riskLevel
        )
    }
}
