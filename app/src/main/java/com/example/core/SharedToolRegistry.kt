package com.example.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

enum class SharedToolOrigin(val badge: String) {
    MCP("MCP"),
    LOCAL("LOCAL"),
    ARTEMIS("ARTEMIS")
}

enum class ToolPermissionTier(val requiresApprovalByDefault: Boolean) {
    READ_ONLY(false),
    PROJECT_WRITE(false),
    EXTERNAL_SEND(true),
    OS_CONTROL(true)
}

enum class ToolAvailabilityStatus(val badge: String) {
    AVAILABLE("AVAILABLE"),
    LOCAL_NATIVE("LOCAL_NATIVE"),
    UNAVAILABLE("UNAVAILABLE"),
    SIMULATED("SIMULATED")
}

@Immutable
data class SharedToolDescriptor(
    val toolId: String,
    val displayName: String,
    val description: String,
    val origin: SharedToolOrigin,
    val permissionTier: ToolPermissionTier,
    val requiresApproval: Boolean = permissionTier.requiresApprovalByDefault,
    val availability: ToolAvailabilityStatus = ToolAvailabilityStatus.AVAILABLE
)

@Immutable
data class SharedToolInvocationRequest(
    val toolId: String,
    val argumentsJson: String = "{}",
    val agentId: String,
    val projectId: String?,
    val correlationId: String,
    val taskId: String? = null,
    val sessionId: String = correlationId,
    val approvalTicketId: String? = null
)

@Immutable
data class SharedToolInvocationResult(
    val toolId: String,
    val succeeded: Boolean,
    val outputText: String = "",
    val errorMessage: String? = null,
    val blockedForApproval: Boolean = false,
    val approvalTicketId: String? = null,
    val availability: ToolAvailabilityStatus = ToolAvailabilityStatus.AVAILABLE,
    val latencyMs: Long = 0L
)

fun interface SharedToolExecutor {
    suspend fun invoke(request: SharedToolInvocationRequest): SharedToolInvocationResult
}

/**
 * Shared Tool Registry unifying MCP remote tools, local context/vault tools, and
 * Artemis OS-control capabilities under one permission tier, single-use ticket-bound
 * approval engine, honest backend availability status, cancellation-safe execution
 * wrapper, and EventBus audit trail.
 */
object SharedToolRegistry {

    private val _tools = MutableStateFlow<Map<String, SharedToolDescriptor>>(emptyMap())
    val tools: StateFlow<Map<String, SharedToolDescriptor>> = _tools.asStateFlow()

    private val executors = ConcurrentHashMap<String, SharedToolExecutor>()
    private val userInitiatedToolTokens = ConcurrentHashMap.newKeySet<String>()

    fun registerTool(
        descriptor: SharedToolDescriptor,
        executor: SharedToolExecutor
    ) {
        _tools.update { it + (descriptor.toolId to descriptor) }
        executors[descriptor.toolId] = executor
    }

    fun toolsForTier(tier: ToolPermissionTier): List<SharedToolDescriptor> =
        _tools.value.values.filter { it.permissionTier == tier }

    fun bootstrapDefaults() {
        registerTool(
            SharedToolDescriptor(
                toolId = "local.context_snapshot",
                displayName = "Project Context Snapshot",
                description = "Reads strictly isolated context for the active project.",
                origin = SharedToolOrigin.LOCAL,
                permissionTier = ToolPermissionTier.READ_ONLY,
                availability = ToolAvailabilityStatus.UNAVAILABLE
            )
        ) { req ->
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = false,
                availability = ToolAvailabilityStatus.UNAVAILABLE,
                errorMessage = "UNAVAILABLE: No live ProjectContextEngine executor bound for '${req.toolId}'."
            )
        }
        registerTool(
            SharedToolDescriptor(
                toolId = "artemis.os_action",
                displayName = "Artemis OS Action",
                description = "Executes a verified Android OS-control action via Artemis.",
                origin = SharedToolOrigin.ARTEMIS,
                permissionTier = ToolPermissionTier.OS_CONTROL,
                requiresApproval = true,
                availability = ToolAvailabilityStatus.UNAVAILABLE
            )
        ) { req ->
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = false,
                availability = ToolAvailabilityStatus.UNAVAILABLE,
                errorMessage = "UNAVAILABLE: No live Artemis device executor bound for '${req.toolId}'."
            )
        }
        registerTool(
            SharedToolDescriptor(
                toolId = "mcp.remote_call",
                displayName = "MCP Remote Tool Call",
                description = "Invokes an external MCP tool through the DNS-pinned HTTPS gateway.",
                origin = SharedToolOrigin.MCP,
                permissionTier = ToolPermissionTier.EXTERNAL_SEND,
                requiresApproval = true,
                availability = ToolAvailabilityStatus.UNAVAILABLE
            )
        ) { req ->
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = false,
                availability = ToolAvailabilityStatus.UNAVAILABLE,
                errorMessage = "UNAVAILABLE: No live UnifiedMcpGateway executor bound for '${req.toolId}'."
            )
        }
    }

    /**
     * Internal invocation path for explicit user-initiated UI button taps on tools whose
     * caller directly displays the target server and output. Keeps autonomous agent calls on
     * [invokeTool] strictly ticket-gated while ensuring every tool execution flows through
     * SharedToolRegistry auditing, availability checks, and cancellation handling.
     */
    internal suspend fun invokeUserInitiated(request: SharedToolInvocationRequest): SharedToolInvocationResult {
        val token = "${request.correlationId}|${request.toolId}|${request.taskId.orEmpty()}"
        userInitiatedToolTokens.add(token)
        return try {
            invokeTool(request)
        } finally {
            userInitiatedToolTokens.remove(token)
        }
    }

    suspend fun invokeTool(request: SharedToolInvocationRequest): SharedToolInvocationResult {
        val descriptor = _tools.value[request.toolId]
            ?: return SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                availability = ToolAvailabilityStatus.UNAVAILABLE,
                errorMessage = "Tool '${request.toolId}' is not registered."
            )

        val executor = executors[request.toolId]
            ?: return SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                availability = ToolAvailabilityStatus.UNAVAILABLE,
                errorMessage = "No executor bound for tool '${request.toolId}'."
            )

        if (descriptor.availability == ToolAvailabilityStatus.UNAVAILABLE) {
            val unavailableResult = SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                availability = ToolAvailabilityStatus.UNAVAILABLE,
                errorMessage = "UNAVAILABLE: Real backend executor is not bound for '${request.toolId}'."
            )
            DevenSystemEventBus.emit(
                type = DevenSystemEventType.WORKFLOW_FAILED,
                source = "SharedToolRegistry",
                projectId = request.projectId,
                messageFa = "ابزار «${descriptor.displayName}» هنوز به موتور اجرایی واقعی متصل نیست.",
                messageEn = unavailableResult.errorMessage ?: "Tool unavailable.",
                severity = DevenEventSeverity.WARNING,
                correlationId = request.correlationId,
                taskId = request.taskId,
                agentId = request.agentId
            )
            return unavailableResult
        }

        val token = "${request.correlationId}|${request.toolId}|${request.taskId.orEmpty()}"
        val isUserInitiatedTap = userInitiatedToolTokens.remove(token)
        if (descriptor.requiresApproval && !isUserInitiatedTap) {
            val expectedStepId = request.taskId ?: request.toolId
            val fingerprint = UnifiedApprovalEngine.computeOperationFingerprint(request.toolId, request.argumentsJson)
            val providedTicketId = request.approvalTicketId?.takeIf { it.isNotBlank() }
            if (providedTicketId == null) {
                val ticket = UnifiedApprovalEngine.openTicket(
                    correlationId = request.correlationId,
                    agentId = request.agentId,
                    sessionId = request.sessionId,
                    stepId = expectedStepId,
                    projectId = request.projectId,
                    summaryFa = "اجرای ابزار ${descriptor.displayName}",
                    summaryEn = "Invoke tool ${descriptor.displayName}",
                    reasonFa = "این ابزار در سطح دسترسی ${descriptor.permissionTier.name} نیاز به تأیید صریح و یک‌بارمصرف دارد.",
                    reasonEn = "Tool permission tier ${descriptor.permissionTier.name} requires a single-use approved ticket.",
                    operationFingerprint = fingerprint
                )
                return SharedToolInvocationResult(
                    toolId = request.toolId,
                    succeeded = false,
                    errorMessage = "Approval ticket required (${ticket.approvalId}) before invoking '${request.toolId}'.",
                    blockedForApproval = true,
                    approvalTicketId = ticket.approvalId,
                    availability = descriptor.availability
                )
            }

            val consumed = UnifiedApprovalEngine.consumeApprovedTicket(
                approvalId = providedTicketId,
                expectedAgentId = request.agentId,
                expectedSessionId = request.sessionId,
                expectedStepId = expectedStepId,
                expectedOperationFingerprint = fingerprint
            )
            if (consumed == null) {
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.APPROVAL_REQUIRED,
                    source = "SharedToolRegistry",
                    projectId = request.projectId,
                    messageFa = "درخواست اجرای ابزار «${descriptor.displayName}» رد شد: تیکت تأیید نامعتبر یا مصرف‌شده است.",
                    messageEn = "Blocked tool '${descriptor.displayName}': approval ticket is invalid, mismatched, expired, or already consumed.",
                    severity = DevenEventSeverity.WARNING,
                    correlationId = request.correlationId,
                    taskId = expectedStepId,
                    agentId = request.agentId
                )
                return SharedToolInvocationResult(
                    toolId = request.toolId,
                    succeeded = false,
                    errorMessage = "Invalid, expired, mismatched, or already-consumed approval ticket '$providedTicketId'.",
                    blockedForApproval = true,
                    approvalTicketId = providedTicketId,
                    availability = descriptor.availability
                )
            }
        }

        val startMs = System.currentTimeMillis()
        val result = try {
            executor.invoke(request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                availability = descriptor.availability,
                errorMessage = t.localizedMessage ?: t.javaClass.simpleName
            )
        }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        val timed = result.copy(
            latencyMs = if (result.latencyMs > 0L) result.latencyMs else elapsed,
            availability = if (result.availability == ToolAvailabilityStatus.AVAILABLE) descriptor.availability else result.availability
        )

        DevenSystemEventBus.emit(
            type = if (timed.succeeded) DevenSystemEventType.MCP_TOOL_INVOKED else DevenSystemEventType.WORKFLOW_FAILED,
            source = "SharedToolRegistry",
            projectId = request.projectId,
            messageFa = if (timed.succeeded) "ابزار «${descriptor.displayName}» [${timed.availability.badge}] اجرا شد (${timed.latencyMs}ms)." else "خطا در اجرای ابزار «${descriptor.displayName}» [${timed.availability.badge}]: ${timed.errorMessage}",
            messageEn = if (timed.succeeded) "Tool '${descriptor.displayName}' [${timed.availability.badge}] executed (${timed.latencyMs}ms)." else "Tool '${descriptor.displayName}' [${timed.availability.badge}] failed: ${timed.errorMessage}",
            severity = if (timed.succeeded) DevenEventSeverity.INFO else DevenEventSeverity.ERROR,
            correlationId = request.correlationId,
            taskId = request.taskId,
            agentId = request.agentId
        )
        return timed
    }

    fun clearForTest() {
        _tools.value = emptyMap()
        executors.clear()
        userInitiatedToolTokens.clear()
    }
}
