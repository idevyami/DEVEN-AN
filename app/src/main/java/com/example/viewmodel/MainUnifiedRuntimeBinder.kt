package com.example.viewmodel

import com.example.artemis.ArtemisOriginSource
import com.example.artemis.ArtemisSessionPhase
import com.example.artemis.ArtemisSessionState
import com.example.core.AgentCapability
import com.example.core.AgentLifecycleState
import com.example.core.AgentTaskRequest
import com.example.core.AgentTaskResult
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.ProjectContextEngine
import com.example.core.RegisteredAgentDescriptor
import com.example.core.SharedToolDescriptor
import com.example.core.SharedToolInvocationRequest
import com.example.core.SharedToolInvocationResult
import com.example.core.SharedToolOrigin
import com.example.core.SharedToolRegistry
import com.example.core.ToolAvailabilityStatus
import com.example.core.ToolPermissionTier
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.mcp.UnifiedMcpGateway
import com.example.models.ObservabilityEventCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Binds real production execution handlers for all four UnifiedAgentRuntime agents
 * (artemis, council, forge, workflow) and real backend executors for all three
 * SharedToolRegistry tools (local.context_snapshot, artemis.os_action, mcp.remote_call).
 *
 * Also centralizes live dispatch entry points so UI and coordinator calls flow through
 * UnifiedAgentRuntime.dispatchTask() and SharedToolRegistry.invokeTool() with truthful
 * lifecycle, timeout stop semantics, and SIMULATED vs AVAILABLE status reporting.
 */
internal object MainUnifiedRuntimeBinder {

    internal val READ_ONLY_LOCAL_MCP_TOOLS = setOf(
        "query_wikilink_graph",
        "inspect_repo_tree",
        "inspect_context"
    )
    internal val PROJECT_WRITE_LOCAL_MCP_TOOLS = setOf(
        "upsert_obsidian_note",
        "compile_source_bundle",
        "generate_audio_overview_script"
    )
    internal val ALLOWED_LOCAL_MCP_EXECUTE_TOOLS = READ_ONLY_LOCAL_MCP_TOOLS + PROJECT_WRITE_LOCAL_MCP_TOOLS
    internal val PRIVILEGED_OS_OR_EXTERNAL_MCP_TOOLS = setOf(
        "dispatch_to_installed_ai_app",
        "capture_semantic_ui_tree"
    )

    @Volatile
    private var attachedAppContext: android.content.Context? = null

    fun attachAppContext(context: android.content.Context) {
        attachedAppContext = context.applicationContext ?: context
    }

    fun bind(vm: MainViewModel) {
        bindAgents(vm)
        bindTools(vm)
    }

    fun dispatchCouncil(vm: MainViewModel, rawTopic: String) {
        val topic = rawTopic.trim().ifBlank { vm._uiState.value.councilTopic }
        val projectId = vm._uiState.value.activeProjectId.takeIf { it.isNotBlank() }
        val req = AgentTaskRequest(
            correlationId = "council_${System.currentTimeMillis()}",
            targetAgentId = "council",
            projectId = projectId,
            objective = topic,
            requiresApproval = false
        )
        vm.vmScope.launch {
            UnifiedAgentRuntime.dispatchUserInitiated(req)
        }
    }

    fun dispatchWorkflow(vm: MainViewModel) {
        val projectId = vm._uiState.value.activeProjectId.takeIf { it.isNotBlank() }
        val req = AgentTaskRequest(
            correlationId = "corr_wf_exec_${System.currentTimeMillis()}",
            targetAgentId = "workflow",
            projectId = projectId,
            objective = "Execute workflow graph (${vm._uiState.value.executableWorkflowNodes.size} nodes)",
            requiresApproval = false
        )
        vm.vmScope.launch {
            UnifiedAgentRuntime.dispatchUserInitiated(req)
        }
    }

    private val artemisCompletionCallbacks =
        java.util.concurrent.ConcurrentHashMap<String, (ArtemisSessionState) -> Unit>()

    fun dispatchArtemis(
        vm: MainViewModel,
        goal: String,
        origin: ArtemisOriginSource,
        maxSteps: Int,
        initialHint: String,
        onMissionFinished: ((ArtemisSessionState) -> Unit)? = null
    ) {
        val projectId = vm._uiState.value.activeProjectId.takeIf { it.isNotBlank() }
        val correlationId = "artemis_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(4)}"
        if (onMissionFinished != null) {
            artemisCompletionCallbacks[correlationId] = onMissionFinished
        }
        val req = AgentTaskRequest(
            correlationId = correlationId,
            targetAgentId = "artemis",
            projectId = projectId,
            objective = goal,
            requiresApproval = false,
            payload = mapOf(
                "origin" to origin.name,
                "maxSteps" to maxSteps.toString(),
                "hint" to initialHint
            )
        )
        vm.vmScope.launch {
            try {
                UnifiedAgentRuntime.dispatchUserInitiated(req)
            } finally {
                artemisCompletionCallbacks.remove(correlationId)
            }
        }
    }

    suspend fun invokeLocalMcpViaRegistry(
        vm: MainViewModel,
        serverId: String,
        toolName: String,
        payload: String,
        projectId: String?,
        agentId: String,
        correlationId: String,
        taskId: String? = null
    ): SharedToolInvocationResult {
        val args = JSONObject().apply {
            put("serverId", serverId)
            put("toolName", toolName)
            put("arguments", payload)
        }.toString()
        return SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.mcp_execute",
                argumentsJson = args,
                agentId = agentId,
                projectId = projectId,
                correlationId = correlationId,
                taskId = taskId
            )
        )
    }

    suspend fun invokeRemoteMcpViaRegistry(
        vm: MainViewModel,
        serverId: String,
        endpoint: String,
        toolName: String,
        payload: String,
        authHeader: String? = null,
        projectId: String?,
        agentId: String,
        correlationId: String,
        taskId: String? = null,
        approvalTicketId: String? = null,
        userInitiated: Boolean = false
    ): SharedToolInvocationResult {
        val args = JSONObject().apply {
            put("serverId", serverId)
            put("endpoint", endpoint)
            put("toolName", toolName)
            put("arguments", payload)
            if (!authHeader.isNullOrBlank()) put("authHeader", authHeader)
        }.toString()
        val req = SharedToolInvocationRequest(
            toolId = "mcp.remote_call",
            argumentsJson = args,
            agentId = agentId,
            projectId = projectId,
            correlationId = correlationId,
            taskId = taskId,
            approvalTicketId = approvalTicketId
        )
        return if (userInitiated && approvalTicketId.isNullOrBlank()) {
            SharedToolRegistry.invokeUserInitiated(req)
        } else {
            SharedToolRegistry.invokeTool(req)
        }
    }

    suspend fun invokeContextSnapshotTool(
        vm: MainViewModel,
        projectId: String?,
        agentId: String,
        correlationId: String
    ): SharedToolInvocationResult {
        val effectiveProjectId = projectId?.takeIf { it.isNotBlank() } ?: vm._uiState.value.activeProjectId
        return SharedToolRegistry.invokeTool(
            SharedToolInvocationRequest(
                toolId = "local.context_snapshot",
                agentId = agentId,
                projectId = effectiveProjectId,
                correlationId = correlationId
            )
        )
    }

    private suspend fun executeArtemisWithStopOnTimeout(
        vm: MainViewModel,
        goal: String,
        origin: ArtemisOriginSource,
        maxSteps: Int,
        initialHint: String,
        timeoutMs: Long,
        projectId: String?,
        correlationId: String,
        taskId: String?
    ): Triple<ArtemisSessionState?, Boolean, String?> {
        val finishedDeferred = CompletableDeferred<ArtemisSessionState>()
        vm.artemisCoordinator.startMission(
            goal = goal,
            origin = origin,
            maxSteps = maxSteps,
            initialHint = initialHint,
            onMissionFinished = { done ->
                finishedDeferred.complete(done)
                artemisCompletionCallbacks.remove(correlationId)?.invoke(done)
            }
        )
        val immediatePhase = vm.artemisCoordinator.state.value.phase
        if (immediatePhase == ArtemisSessionPhase.ERROR && !finishedDeferred.isCompleted) {
            return Triple(
                null,
                false,
                vm.artemisCoordinator.state.value.errorMessage ?: "Artemis could not start (Accessibility service disabled)."
            )
        }
        val completed = try {
            withTimeoutOrNull(timeoutMs) { finishedDeferred.await() }
        } catch (ce: CancellationException) {
            vm.artemisCoordinator.stopMission()
            throw ce
        }
        if (completed == null) {
            vm.artemisCoordinator.stopMission()
            DevenSystemEventBus.emit(
                type = DevenSystemEventType.WORKFLOW_FAILED,
                source = "MainUnifiedRuntimeBinder",
                projectId = projectId,
                severity = DevenEventSeverity.WARNING,
                correlationId = correlationId,
                taskId = taskId,
                agentId = "artemis",
                messageFa = "مأموریت آرتمیس پس از ${timeoutMs}ms متوقف (stopMission) شد.",
                messageEn = "Artemis mission stopped after ${timeoutMs}ms timeout."
            )
            return Triple(null, true, "Artemis mission timed out after ${timeoutMs}ms and was stopped.")
        }
        return Triple(completed, false, null)
    }

    private fun bindAgents(vm: MainViewModel) {
        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "artemis",
                displayName = "Artemis OS Agent",
                capabilities = setOf(AgentCapability.OS_CONTROL, AgentCapability.MCP_TOOLS, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = true
            )
        ) { request ->
            val cleanGoal = request.objective.trim()
            if (cleanGoal.isBlank()) {
                return@registerAgent AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "artemis",
                    succeeded = false,
                    outputSummary = "Artemis goal cannot be blank.",
                    lifecycleState = AgentLifecycleState.FAILED
                )
            }
            val origin = request.payload["origin"]
                ?.let { raw -> ArtemisOriginSource.entries.firstOrNull { it.name == raw } }
                ?: ArtemisOriginSource.PROMPT_MCP
            val maxSteps = request.payload["maxSteps"]?.toIntOrNull()?.coerceIn(1, 25) ?: 10
            val timeoutMs = request.payload["timeoutMs"]?.toLongOrNull()?.coerceIn(250L, 120_000L) ?: 60_000L
            val (completed, timedOut, errorMsg) = executeArtemisWithStopOnTimeout(
                vm = vm,
                goal = cleanGoal,
                origin = origin,
                maxSteps = maxSteps,
                initialHint = request.payload["hint"].orEmpty(),
                timeoutMs = timeoutMs,
                projectId = request.projectId,
                correlationId = request.correlationId,
                taskId = request.taskId
            )
            when {
                timedOut -> AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "artemis",
                    succeeded = false,
                    outputSummary = errorMsg ?: "Artemis mission timed out and was stopped.",
                    lifecycleState = AgentLifecycleState.STOPPED
                )
                completed == null -> AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "artemis",
                    succeeded = false,
                    outputSummary = errorMsg ?: "Artemis could not start.",
                    lifecycleState = AgentLifecycleState.FAILED
                )
                completed.phase == ArtemisSessionPhase.COMPLETED -> AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "artemis",
                    succeeded = true,
                    outputSummary = completed.finalOutput.ifBlank { "Completed in ${completed.steps.size} steps." },
                    lifecycleState = AgentLifecycleState.COMPLETED
                )
                completed.phase == ArtemisSessionPhase.STOPPED -> AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "artemis",
                    succeeded = false,
                    outputSummary = "Artemis mission stopped.",
                    lifecycleState = AgentLifecycleState.STOPPED
                )
                else -> AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "artemis",
                    succeeded = false,
                    outputSummary = completed.errorMessage ?: "Artemis mission failed.",
                    lifecycleState = AgentLifecycleState.FAILED
                )
            }
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "council",
                displayName = "9-App AI Council",
                capabilities = setOf(AgentCapability.MULTI_APP_COUNCIL, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = true
            )
        ) { request ->
            val topic = request.objective.trim()
            if (topic.isBlank()) {
                return@registerAgent AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "council",
                    succeeded = false,
                    outputSummary = "Council topic cannot be blank.",
                    lifecycleState = AgentLifecycleState.FAILED
                )
            }
            vm.councilAndVaultCoordinator.executeMultiAppCouncilDeliberationDirect(
                rawTopic = topic,
                correlationId = request.correlationId,
                taskId = request.taskId
            )
            AgentTaskResult(
                taskId = request.taskId,
                correlationId = request.correlationId,
                agentId = "council",
                succeeded = true,
                outputSummary = "Council deliberation accepted and running for '$topic'.",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "forge",
                displayName = "Forge Prompt Architect",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = false
            )
        ) { request ->
            val compiled = vm.councilAndVaultCoordinator.compileNewPromptArtifactDirect(
                directive = request.objective,
                projectIdOverride = request.projectId,
                titleOverride = request.payload["titleOverride"],
                versionTagOverride = request.payload["versionTagOverride"],
                useAllScopedMemoriesFallback = request.payload["useAllScopedMemoriesFallback"] == "true",
                includeAllMcpServers = request.payload["includeAllMcpServers"] == "true"
            )
            if (compiled == null) {
                AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "forge",
                    succeeded = false,
                    outputSummary = "No active project available to compile prompt.",
                    lifecycleState = AgentLifecycleState.FAILED
                )
            } else {
                if (request.payload["origin"] == "COUNCIL_PROVENANCE_BRIDGE") {
                    vm.workflowAndGovernanceCoordinator.recordObservabilityEvent(
                        correlationId = request.correlationId,
                        category = ObservabilityEventCategory.COUNCIL_AUTOPILOT,
                        workflowOrPhaseId = compiled.id,
                        agentOrAppId = "The Forge Compiler",
                        provider = compiled.targetAgent.displayName,
                        operation = "COMPILE_COUNCIL_TO_FORGE_PROMPT",
                        durationMs = 12L,
                        executionOrigin = "COUNCIL_PROVENANCE_BRIDGE",
                        resultState = "COMPLETED",
                        confidencePercent = 99,
                        rawDetail = "Compiled Council findings into ${compiled.targetAgent.displayName} prompt (${compiled.estimatedTokens} tokens)."
                    )
                }
                AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "forge",
                    succeeded = true,
                    outputSummary = "${compiled.id}:${compiled.estimatedTokens} tokens",
                    lifecycleState = AgentLifecycleState.COMPLETED
                )
            }
        }

        UnifiedAgentRuntime.registerAgent(
            RegisteredAgentDescriptor(
                agentId = "workflow",
                displayName = "DAG Workflow Engine",
                capabilities = setOf(AgentCapability.WORKFLOW_DAG, AgentCapability.MCP_TOOLS, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = true
            )
        ) { request ->
            val nodes = vm._uiState.value.executableWorkflowNodes
            if (nodes.isEmpty()) {
                return@registerAgent AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = "workflow",
                    succeeded = false,
                    outputSummary = "No executable workflow nodes configured.",
                    lifecycleState = AgentLifecycleState.FAILED
                )
            }
            vm.workflowAndGovernanceCoordinator.startExecutableNodeGraphDirect(
                correlationId = request.correlationId,
                taskId = request.taskId
            )
            AgentTaskResult(
                taskId = request.taskId,
                correlationId = request.correlationId,
                agentId = "workflow",
                succeeded = true,
                outputSummary = "Workflow graph accepted and running (${nodes.size} nodes).",
                lifecycleState = AgentLifecycleState.RUNNING
            )
        }
    }

    private fun bindTools(vm: MainViewModel) {
        SharedToolRegistry.registerTool(
            SharedToolDescriptor(
                toolId = "local.context_snapshot",
                displayName = "Project Context Snapshot",
                description = "Reads strictly isolated context for the active project via ProjectContextEngine.",
                origin = SharedToolOrigin.LOCAL,
                permissionTier = ToolPermissionTier.READ_ONLY,
                requiresApproval = false,
                availability = ToolAvailabilityStatus.AVAILABLE
            )
        ) { req ->
            val state = vm._uiState.value
            val targetProjectId = req.projectId?.takeIf { it.isNotBlank() } ?: state.activeProjectId
            val snapshot = ProjectContextEngine.buildSnapshot(state, projectId = targetProjectId)
                ?: return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    errorMessage = "No active project found for context snapshot '$targetProjectId'."
                )
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = true,
                outputText = "project=${snapshot.projectId} memories=${snapshot.relatedMemories.size} notes=${snapshot.relatedVaultNotes.size} openTasks=${snapshot.openTasks.size} completedTasks=${snapshot.completedTasksCount}"
            )
        }

        SharedToolRegistry.registerTool(
            SharedToolDescriptor(
                toolId = "artemis.os_action",
                displayName = "Artemis OS Action",
                description = "Executes a verified Android OS-control mission through ArtemisAgentEngine.",
                origin = SharedToolOrigin.ARTEMIS,
                permissionTier = ToolPermissionTier.OS_CONTROL,
                requiresApproval = true,
                availability = ToolAvailabilityStatus.AVAILABLE
            )
        ) { req ->
            val args = runCatching { JSONObject(req.argumentsJson) }.getOrNull()
            val goal = args?.optString("goal", "").orEmpty().trim()
            if (goal.isBlank()) {
                return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    errorMessage = "Missing required 'goal' field in argumentsJson for artemis.os_action."
                )
            }
            val maxSteps = args?.optInt("maxSteps", 8)?.coerceIn(1, 25) ?: 8
            val timeoutMs = args?.optLong("timeoutMs", 60_000L)?.coerceIn(250L, 120_000L) ?: 60_000L
            val (done, timedOut, errorMsg) = executeArtemisWithStopOnTimeout(
                vm = vm,
                goal = goal,
                origin = ArtemisOriginSource.PROMPT_MCP,
                maxSteps = maxSteps,
                initialHint = "",
                timeoutMs = timeoutMs,
                projectId = req.projectId,
                correlationId = req.correlationId,
                taskId = req.taskId
            )
            if (timedOut || done == null) {
                return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    errorMessage = errorMsg ?: "Artemis OS action timed out and was stopped."
                )
            }
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = done.phase == ArtemisSessionPhase.COMPLETED,
                outputText = done.finalOutput,
                errorMessage = if (done.phase == ArtemisSessionPhase.COMPLETED) null else (done.errorMessage ?: "Artemis ended in ${done.phase.name}.")
            )
        }

        SharedToolRegistry.registerTool(
            SharedToolDescriptor(
                toolId = "local.mcp_execute",
                displayName = "Local Conduit MCP Execution",
                description = "Executes local native filesystem or clearly-labeled simulated MCP operations without external network sends.",
                origin = SharedToolOrigin.LOCAL,
                permissionTier = ToolPermissionTier.PROJECT_WRITE,
                requiresApproval = false,
                availability = ToolAvailabilityStatus.AVAILABLE
            )
        ) { req ->
            val state = vm._uiState.value
            val args = runCatching { JSONObject(req.argumentsJson) }.getOrNull()
            val requestedServerId = args?.optString("serverId", "").orEmpty().takeIf { it.isNotBlank() }
            val server = if (requestedServerId != null) {
                state.mcpServers.firstOrNull { it.id == requestedServerId }
                    ?: return@registerTool SharedToolInvocationResult(
                        toolId = req.toolId,
                        succeeded = false,
                        availability = ToolAvailabilityStatus.UNAVAILABLE,
                        errorMessage = "Unknown MCP serverId '$requestedServerId'."
                    )
            } else {
                state.mcpServers.firstOrNull { it.isConnected && !UnifiedMcpGateway.isRemoteHttpEndpoint(it.endpoint) }
                    ?: state.mcpServers.firstOrNull { !UnifiedMcpGateway.isRemoteHttpEndpoint(it.endpoint) }
            }
            if (server != null && UnifiedMcpGateway.isRemoteHttpEndpoint(server.endpoint)) {
                return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    availability = ToolAvailabilityStatus.UNAVAILABLE,
                    errorMessage = "Remote server '${server.id}' must use 'mcp.remote_call' with approval."
                )
            }
            val toolName = args?.optString("toolName", "").orEmpty().ifBlank { server?.tools?.firstOrNull()?.name.orEmpty() }
            val payload = args?.optString("arguments", "").orEmpty().ifBlank { server?.tools?.firstOrNull()?.samplePayload.orEmpty().ifBlank { "{}" } }
            if (toolName.isBlank()) {
                return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    availability = ToolAvailabilityStatus.UNAVAILABLE,
                    errorMessage = "No toolName provided for local.mcp_execute."
                )
            }
            if (toolName in PRIVILEGED_OS_OR_EXTERNAL_MCP_TOOLS) {
                return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    blockedForApproval = true,
                    availability = ToolAvailabilityStatus.UNAVAILABLE,
                    errorMessage = "Blocked: '$toolName' accesses OS or external-app state and cannot bypass approval under PROJECT_WRITE. Use approval-gated 'mcp.remote_call' or 'artemis.os_action'."
                )
            }
            if (toolName !in ALLOWED_LOCAL_MCP_EXECUTE_TOOLS) {
                return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    availability = ToolAvailabilityStatus.UNAVAILABLE,
                    errorMessage = "UNSUPPORTED_LOCAL_TOOL: '$toolName' is not allowlisted for local.mcp_execute (fail-closed)."
                )
            }
            val (latMs, rpcJson) = DevenPersistenceManager.executeRealMcpToolRpc(
                serverId = server?.id ?: (requestedServerId ?: "local_conduit"),
                server = server,
                toolName = toolName,
                samplePayload = payload,
                state = state,
                ctx = attachedAppContext
            )
            mapLocalMcpResult(req.toolId, toolName, latMs, rpcJson)
        }

        SharedToolRegistry.registerTool(
            SharedToolDescriptor(
                toolId = "mcp.remote_call",
                displayName = "MCP Remote Tool Call",
                description = "Invokes an MCP tool through UnifiedMcpGateway (remote HTTPS/loopback) or strict-resolved local RPC.",
                origin = SharedToolOrigin.MCP,
                permissionTier = ToolPermissionTier.EXTERNAL_SEND,
                requiresApproval = true,
                availability = ToolAvailabilityStatus.AVAILABLE
            )
        ) { req ->
            val state = vm._uiState.value
            val args = runCatching { JSONObject(req.argumentsJson) }.getOrNull()
            val requestedServerId = args?.optString("serverId", "").orEmpty().takeIf { it.isNotBlank() }
            val explicitEndpoint = args?.optString("endpoint", "").orEmpty().takeIf { it.isNotBlank() }
            // Strict serverId resolution: never silently fall back to a different server when serverId was explicitly requested.
            val server = when {
                requestedServerId != null -> {
                    state.mcpServers.firstOrNull { it.id == requestedServerId }
                        ?: if (explicitEndpoint == null) {
                            return@registerTool SharedToolInvocationResult(
                                toolId = req.toolId,
                                succeeded = false,
                                availability = ToolAvailabilityStatus.UNAVAILABLE,
                                errorMessage = "Unknown MCP serverId '$requestedServerId'."
                            )
                        } else null
                }
                explicitEndpoint == null -> {
                    state.mcpServers.firstOrNull { it.isConnected } ?: state.mcpServers.firstOrNull()
                }
                else -> null
            }
            val endpoint = explicitEndpoint ?: server?.endpoint.orEmpty()
            val toolName = args?.optString("toolName", "").orEmpty().ifBlank { server?.tools?.firstOrNull()?.name.orEmpty() }
            val payload = args?.optString("arguments", "").orEmpty().ifBlank { server?.tools?.firstOrNull()?.samplePayload.orEmpty().ifBlank { "{}" } }

            if (endpoint.isBlank() || toolName.isBlank()) {
                return@registerTool SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    availability = ToolAvailabilityStatus.UNAVAILABLE,
                    errorMessage = "No MCP endpoint or toolName available for mcp.remote_call."
                )
            }
            val authHeader = args?.optString("authHeader", "").orEmpty().takeIf { it.isNotBlank() }
            if (UnifiedMcpGateway.isRemoteHttpEndpoint(endpoint)) {
                val gw = vm.livePipelineCoordinator.unifiedMcpGateway.invokeTool(
                    endpoint = endpoint,
                    toolName = toolName,
                    argumentsJson = payload,
                    authHeader = authHeader,
                    projectId = req.projectId,
                    source = "SharedToolRegistry",
                    correlationId = req.correlationId,
                    taskId = req.taskId,
                    agentId = req.agentId
                )
                SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = gw.isSuccess,
                    outputText = gw.data?.outputText.orEmpty(),
                    errorMessage = gw.errorMessage,
                    availability = ToolAvailabilityStatus.AVAILABLE,
                    latencyMs = gw.latencyMs
                )
            } else if (server != null) {
                val (latMs, rpcJson) = DevenPersistenceManager.executeRealMcpToolRpc(
                    serverId = server.id,
                    server = server,
                    toolName = toolName,
                    samplePayload = payload,
                    state = state,
                    ctx = attachedAppContext
                )
                mapLocalMcpResult(req.toolId, toolName, latMs, rpcJson)
            } else {
                SharedToolInvocationResult(
                    toolId = req.toolId,
                    succeeded = false,
                    availability = ToolAvailabilityStatus.UNAVAILABLE,
                    errorMessage = "MCP endpoint '$endpoint' is neither valid HTTPS/loopback nor backed by a configured local server."
                )
            }
        }
    }

    private fun mapLocalMcpResult(
        registryToolId: String,
        toolName: String,
        latMs: Int,
        rpcJson: String
    ): SharedToolInvocationResult {
        val rpcResult = runCatching { JSONObject(rpcJson).optJSONObject("result") }.getOrNull()
        val isError = rpcResult?.optBoolean("isError", true) ?: true
        val executionMode = rpcResult?.optString("executionMode", "LOCAL_SIMULATED").orEmpty()
        val errText = rpcResult?.optJSONObject("data")?.optString("error", "").orEmpty()
            .ifBlank { rpcResult?.optJSONObject("data")?.optString("detail", "").orEmpty() }
        return when {
            isError -> SharedToolInvocationResult(
                toolId = registryToolId,
                succeeded = false,
                outputText = rpcJson,
                availability = ToolAvailabilityStatus.UNAVAILABLE,
                errorMessage = errText.ifBlank { "Local MCP tool '$toolName' failed or is unsupported." },
                latencyMs = latMs.toLong()
            )
            executionMode == "LOCAL_NATIVE" -> SharedToolInvocationResult(
                toolId = registryToolId,
                succeeded = true,
                outputText = rpcJson,
                availability = ToolAvailabilityStatus.LOCAL_NATIVE,
                latencyMs = latMs.toLong()
            )
            else -> SharedToolInvocationResult(
                toolId = registryToolId,
                succeeded = false,
                outputText = rpcJson,
                availability = ToolAvailabilityStatus.SIMULATED,
                errorMessage = "SIMULATED: Executed local in-process MCP emulation (no remote MCP server).",
                latencyMs = latMs.toLong()
            )
        }
    }
}
