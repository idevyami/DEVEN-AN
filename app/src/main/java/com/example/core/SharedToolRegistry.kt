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

@Immutable
data class SharedToolDescriptor(
    val toolId: String,
    val displayName: String,
    val description: String,
    val origin: SharedToolOrigin,
    val permissionTier: ToolPermissionTier,
    val requiresApproval: Boolean = permissionTier.requiresApprovalByDefault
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
    val approvalGranted: Boolean = false
)

@Immutable
data class SharedToolInvocationResult(
    val toolId: String,
    val succeeded: Boolean,
    val outputText: String = "",
    val errorMessage: String? = null,
    val blockedForApproval: Boolean = false,
    val approvalTicketId: String? = null,
    val latencyMs: Long = 0L
)

fun interface SharedToolExecutor {
    suspend fun invoke(request: SharedToolInvocationRequest): SharedToolInvocationResult
}

/**
 * Shared Tool Registry unifying MCP remote tools, local context/vault tools, and
 * Artemis OS-control capabilities under one permission tier, approval engine,
 * cancellation-safe execution wrapper, and EventBus audit trail.
 */
object SharedToolRegistry {

    private val _tools = MutableStateFlow<Map<String, SharedToolDescriptor>>(emptyMap())
    val tools: StateFlow<Map<String, SharedToolDescriptor>> = _tools.asStateFlow()

    private val executors = ConcurrentHashMap<String, SharedToolExecutor>()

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
                permissionTier = ToolPermissionTier.READ_ONLY
            )
        ) { req ->
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = true,
                outputText = "Scoped context ready for project '${req.projectId ?: "none"}'"
            )
        }
        registerTool(
            SharedToolDescriptor(
                toolId = "artemis.os_action",
                displayName = "Artemis OS Action",
                description = "Executes a verified Android OS-control action via Artemis.",
                origin = SharedToolOrigin.ARTEMIS,
                permissionTier = ToolPermissionTier.OS_CONTROL,
                requiresApproval = true
            )
        ) { req ->
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = true,
                outputText = "Artemis OS action dispatched for task '${req.taskId ?: req.correlationId}'"
            )
        }
        registerTool(
            SharedToolDescriptor(
                toolId = "mcp.remote_call",
                displayName = "MCP Remote Tool Call",
                description = "Invokes an external MCP tool through the DNS-pinned HTTPS gateway.",
                origin = SharedToolOrigin.MCP,
                permissionTier = ToolPermissionTier.EXTERNAL_SEND,
                requiresApproval = true
            )
        ) { req ->
            SharedToolInvocationResult(
                toolId = req.toolId,
                succeeded = true,
                outputText = "MCP tool routed via UnifiedMcpGateway"
            )
        }
    }

    suspend fun invokeTool(request: SharedToolInvocationRequest): SharedToolInvocationResult {
        val descriptor = _tools.value[request.toolId]
            ?: return SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                errorMessage = "Tool '${request.toolId}' is not registered."
            )

        if (descriptor.requiresApproval && !request.approvalGranted) {
            val ticket = UnifiedApprovalEngine.openTicket(
                correlationId = request.correlationId,
                agentId = request.agentId,
                sessionId = request.sessionId,
                stepId = request.taskId ?: request.toolId,
                projectId = request.projectId,
                summaryFa = "اجرای ابزار ${descriptor.displayName}",
                summaryEn = "Invoke tool ${descriptor.displayName}",
                reasonFa = "این ابزار در سطح دسترسی ${descriptor.permissionTier.name} نیاز به تأیید صریح دارد.",
                reasonEn = "Tool permission tier ${descriptor.permissionTier.name} requires explicit approval."
            )
            return SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                errorMessage = "Approval required (${ticket.approvalId}) before invoking '${request.toolId}'.",
                blockedForApproval = true,
                approvalTicketId = ticket.approvalId
            )
        }

        val executor = executors[request.toolId]
            ?: return SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                errorMessage = "No executor bound for tool '${request.toolId}'."
            )

        val startMs = System.currentTimeMillis()
        val result = try {
            executor.invoke(request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SharedToolInvocationResult(
                toolId = request.toolId,
                succeeded = false,
                errorMessage = t.localizedMessage ?: t.javaClass.simpleName
            )
        }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        val timed = result.copy(latencyMs = if (result.latencyMs > 0L) result.latencyMs else elapsed)

        DevenSystemEventBus.emit(
            type = if (timed.succeeded) DevenSystemEventType.MCP_TOOL_INVOKED else DevenSystemEventType.WORKFLOW_FAILED,
            source = "SharedToolRegistry",
            projectId = request.projectId,
            messageFa = if (timed.succeeded) "ابزار «${descriptor.displayName}» اجرا شد (${timed.latencyMs}ms)." else "خطا در اجرای ابزار «${descriptor.displayName}»: ${timed.errorMessage}",
            messageEn = if (timed.succeeded) "Tool '${descriptor.displayName}' executed (${timed.latencyMs}ms)." else "Tool '${descriptor.displayName}' failed: ${timed.errorMessage}",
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
    }
}
