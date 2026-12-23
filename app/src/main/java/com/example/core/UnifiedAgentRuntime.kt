package com.example.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class AgentCapability(val badge: String) {
    OS_CONTROL("OS_CONTROL"),
    MULTI_APP_COUNCIL("COUNCIL"),
    PROMPT_ENGINEERING("FORGE"),
    WORKFLOW_DAG("WORKFLOW"),
    MCP_TOOLS("MCP"),
    MEMORY_CONTEXT("CONTEXT")
}

enum class AgentLifecycleState {
    REGISTERED,
    IDLE,
    RUNNING,
    AWAITING_APPROVAL,
    PAUSED,
    COMPLETED,
    FAILED,
    STOPPED
}

@Immutable
data class RegisteredAgentDescriptor(
    val agentId: String,
    val displayName: String,
    val capabilities: Set<AgentCapability>,
    val requiresHumanApprovalForSideEffects: Boolean = true,
    val lifecycleState: AgentLifecycleState = AgentLifecycleState.IDLE,
    val activeProjectId: String? = null,
    val activeCorrelationId: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class AgentTaskRequest(
    val taskId: String = "task_${UUID.randomUUID().toString().take(8)}",
    val correlationId: String = "corr_${UUID.randomUUID().toString().take(8)}",
    val targetAgentId: String,
    val projectId: String?,
    val objective: String,
    val requiresApproval: Boolean = false,
    val payload: Map<String, String> = emptyMap()
)

@Immutable
data class AgentTaskResult(
    val taskId: String,
    val correlationId: String,
    val agentId: String,
    val succeeded: Boolean,
    val outputSummary: String,
    val lifecycleState: AgentLifecycleState,
    val blockedForApproval: Boolean = false
)

@Immutable
data class AgentMessage(
    val id: String = "msg_${UUID.randomUUID().toString().take(8)}",
    val correlationId: String,
    val projectId: String?,
    val fromAgentId: String,
    val toAgentId: String,
    val subject: String,
    val body: String,
    val timestampEpochMs: Long = System.currentTimeMillis()
)

fun interface AgentExecutionHandler {
    suspend fun execute(request: AgentTaskRequest): AgentTaskResult
}

/**
 * Shared control-plane runtime providing a single Agent Registry, Lifecycle tracker,
 * correlated Task Dispatcher, and bounded Agent-to-Agent Message Bus across
 * Artemis, AI Council, Forge, and Workflow.
 */
object UnifiedAgentRuntime {

    private const val MAX_MESSAGES = 200

    private val _agents = MutableStateFlow<Map<String, RegisteredAgentDescriptor>>(emptyMap())
    val agents: StateFlow<Map<String, RegisteredAgentDescriptor>> = _agents.asStateFlow()

    private val _messages = MutableStateFlow<List<AgentMessage>>(emptyList())
    val messages: StateFlow<List<AgentMessage>> = _messages.asStateFlow()

    private val handlers = ConcurrentHashMap<String, AgentExecutionHandler>()

    fun bootstrapDefaults() {
        registerAgent(
            RegisteredAgentDescriptor(
                agentId = "artemis",
                displayName = "Artemis OS Agent",
                capabilities = setOf(AgentCapability.OS_CONTROL, AgentCapability.MCP_TOOLS, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = true
            )
        )
        registerAgent(
            RegisteredAgentDescriptor(
                agentId = "council",
                displayName = "9-App AI Council",
                capabilities = setOf(AgentCapability.MULTI_APP_COUNCIL, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = true
            )
        )
        registerAgent(
            RegisteredAgentDescriptor(
                agentId = "forge",
                displayName = "Forge Prompt Architect",
                capabilities = setOf(AgentCapability.PROMPT_ENGINEERING, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = false
            )
        )
        registerAgent(
            RegisteredAgentDescriptor(
                agentId = "workflow",
                displayName = "DAG Workflow Engine",
                capabilities = setOf(AgentCapability.WORKFLOW_DAG, AgentCapability.MCP_TOOLS, AgentCapability.MEMORY_CONTEXT),
                requiresHumanApprovalForSideEffects = true
            )
        )
        SharedToolRegistry.bootstrapDefaults()
    }

    fun registerAgent(
        descriptor: RegisteredAgentDescriptor,
        handler: AgentExecutionHandler? = null
    ) {
        _agents.update { current ->
            current + (descriptor.agentId to descriptor.copy(updatedAtMs = System.currentTimeMillis()))
        }
        if (handler != null) {
            handlers[descriptor.agentId] = handler
        }
    }

    fun transitionLifecycle(
        agentId: String,
        nextState: AgentLifecycleState,
        projectId: String? = null,
        correlationId: String? = null
    ): RegisteredAgentDescriptor? {
        var updated: RegisteredAgentDescriptor? = null
        _agents.update { current ->
            val existing = current[agentId] ?: return@update current
            val next = existing.copy(
                lifecycleState = nextState,
                activeProjectId = projectId ?: existing.activeProjectId,
                activeCorrelationId = correlationId ?: existing.activeCorrelationId,
                updatedAtMs = System.currentTimeMillis()
            )
            updated = next
            current + (agentId to next)
        }
        return updated
    }

    fun sendAgentMessage(
        correlationId: String,
        projectId: String?,
        fromAgentId: String,
        toAgentId: String,
        subject: String,
        body: String
    ): AgentMessage {
        val msg = AgentMessage(
            correlationId = correlationId,
            projectId = projectId,
            fromAgentId = fromAgentId,
            toAgentId = toAgentId,
            subject = subject.trim(),
            body = body.trim()
        )
        _messages.update { current -> (listOf(msg) + current).take(MAX_MESSAGES) }
        DevenSystemEventBus.emit(
            type = DevenSystemEventType.AGENT_STARTED,
            source = "UnifiedAgentRuntime",
            projectId = projectId,
            messageFa = "پیام ایجنت ($fromAgentId → $toAgentId): ${msg.subject}",
            messageEn = "Agent message ($fromAgentId -> $toAgentId): ${msg.subject}",
            correlationId = correlationId,
            agentId = toAgentId
        )
        return msg
    }

    fun messagesForCorrelation(correlationId: String): List<AgentMessage> {
        return _messages.value.asReversed().filter { it.correlationId == correlationId }
    }

    suspend fun dispatchTask(
        request: AgentTaskRequest,
        approvalGranted: Boolean = false
    ): AgentTaskResult {
        val descriptor = _agents.value[request.targetAgentId]
            ?: return AgentTaskResult(
                taskId = request.taskId,
                correlationId = request.correlationId,
                agentId = request.targetAgentId,
                succeeded = false,
                outputSummary = "Agent '${request.targetAgentId}' is not registered.",
                lifecycleState = AgentLifecycleState.FAILED
            )

        if (request.requiresApproval && descriptor.requiresHumanApprovalForSideEffects && !approvalGranted) {
            transitionLifecycle(request.targetAgentId, AgentLifecycleState.AWAITING_APPROVAL, request.projectId, request.correlationId)
            val ticket = UnifiedApprovalEngine.openTicket(
                correlationId = request.correlationId,
                agentId = request.targetAgentId,
                sessionId = request.correlationId,
                stepId = request.taskId,
                projectId = request.projectId,
                summaryFa = "وظیفه در ${descriptor.displayName}",
                summaryEn = "Task on ${descriptor.displayName}",
                reasonFa = "وظیفه «${request.objective.take(60)}» منتظر تأیید صریح است.",
                reasonEn = "Task '${request.objective.take(60)}' awaits explicit approval."
            )
            return AgentTaskResult(
                taskId = request.taskId,
                correlationId = request.correlationId,
                agentId = request.targetAgentId,
                succeeded = false,
                outputSummary = "Awaiting explicit user approval (${ticket.approvalId}) before dispatching task.",
                lifecycleState = AgentLifecycleState.AWAITING_APPROVAL,
                blockedForApproval = true
            )
        }

        val handler = handlers[request.targetAgentId]
            ?: return AgentTaskResult(
                taskId = request.taskId,
                correlationId = request.correlationId,
                agentId = request.targetAgentId,
                succeeded = false,
                outputSummary = "No execution handler bound for agent '${request.targetAgentId}'.",
                lifecycleState = AgentLifecycleState.FAILED
            )

        transitionLifecycle(request.targetAgentId, AgentLifecycleState.RUNNING, request.projectId, request.correlationId)
        val startEvent = DevenSystemEventBus.emit(
            type = DevenSystemEventType.AGENT_STARTED,
            source = "UnifiedAgentRuntime",
            projectId = request.projectId,
            messageFa = "شروع وظیفه در ${descriptor.displayName}",
            messageEn = "Started task on ${descriptor.displayName}",
            correlationId = request.correlationId,
            taskId = request.taskId,
            agentId = request.targetAgentId
        )

        val result = handler.execute(request)
        transitionLifecycle(
            agentId = request.targetAgentId,
            nextState = result.lifecycleState,
            projectId = request.projectId,
            correlationId = request.correlationId
        )
        DevenSystemEventBus.emit(
            type = if (result.succeeded) DevenSystemEventType.AGENT_COMPLETED else DevenSystemEventType.WORKFLOW_FAILED,
            source = "UnifiedAgentRuntime",
            projectId = request.projectId,
            messageFa = if (result.succeeded) "پایان موفق در ${descriptor.displayName}" else "خطا در ${descriptor.displayName}: ${result.outputSummary.take(80)}",
            messageEn = if (result.succeeded) "Completed on ${descriptor.displayName}" else "Failed on ${descriptor.displayName}: ${result.outputSummary.take(80)}",
            severity = if (result.succeeded) DevenEventSeverity.INFO else DevenEventSeverity.ERROR,
            correlationId = request.correlationId,
            parentEventId = startEvent.id,
            taskId = request.taskId,
            agentId = request.targetAgentId
        )
        return result
    }

    fun exportSnapshotJson(): String {
        val root = JSONObject()
        val agentsArr = JSONArray()
        _agents.value.values.forEach { d ->
            agentsArr.put(
                JSONObject().apply {
                    put("agentId", d.agentId)
                    put("displayName", d.displayName)
                    put("lifecycleState", d.lifecycleState.name)
                    put("requiresApproval", d.requiresHumanApprovalForSideEffects)
                    if (d.activeProjectId != null) put("activeProjectId", d.activeProjectId)
                    if (d.activeCorrelationId != null) put("activeCorrelationId", d.activeCorrelationId)
                    put("updatedAtMs", d.updatedAtMs)
                    put("capabilities", JSONArray().apply {
                        d.capabilities.forEach { put(it.name) }
                    })
                }
            )
        }
        val messagesArr = JSONArray()
        _messages.value.take(MAX_MESSAGES).forEach { m ->
            messagesArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("correlationId", m.correlationId)
                    if (m.projectId != null) put("projectId", m.projectId)
                    put("fromAgentId", m.fromAgentId)
                    put("toAgentId", m.toAgentId)
                    put("subject", m.subject)
                    put("body", m.body)
                    put("timestampEpochMs", m.timestampEpochMs)
                }
            )
        }
        root.put("agents", agentsArr)
        root.put("messages", messagesArr)
        return root.toString()
    }

    fun importSnapshotJson(rawJson: String): Int {
        if (rawJson.isBlank()) return 0
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return 0
        val agentsArr = root.optJSONArray("agents") ?: JSONArray()
        val restoredAgents = mutableMapOf<String, RegisteredAgentDescriptor>()
        for (i in 0 until agentsArr.length()) {
            val obj = agentsArr.optJSONObject(i) ?: continue
            val agentId = obj.optString("agentId", "").takeIf { it.isNotBlank() } ?: continue
            val stateRaw = obj.optString("lifecycleState", AgentLifecycleState.IDLE.name)
            // After process restart, any RUNNING agent is safely surfaced as PAUSED until explicitly resumed
            val restoredState = when (val parsed = AgentLifecycleState.entries.firstOrNull { it.name == stateRaw } ?: AgentLifecycleState.IDLE) {
                AgentLifecycleState.RUNNING -> AgentLifecycleState.PAUSED
                else -> parsed
            }
            val capsArr = obj.optJSONArray("capabilities") ?: JSONArray()
            val caps = buildSet {
                for (c in 0 until capsArr.length()) {
                    AgentCapability.entries.firstOrNull { it.name == capsArr.optString(c) }?.let(::add)
                }
            }
            restoredAgents[agentId] = RegisteredAgentDescriptor(
                agentId = agentId,
                displayName = obj.optString("displayName", agentId),
                capabilities = caps,
                requiresHumanApprovalForSideEffects = obj.optBoolean("requiresApproval", true),
                lifecycleState = restoredState,
                activeProjectId = obj.optString("activeProjectId", "").takeIf { it.isNotBlank() },
                activeCorrelationId = obj.optString("activeCorrelationId", "").takeIf { it.isNotBlank() },
                updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
            )
        }
        if (restoredAgents.isNotEmpty()) {
            _agents.update { current -> current + restoredAgents }
        }

        val messagesArr = root.optJSONArray("messages") ?: JSONArray()
        val restoredMessages = buildList {
            for (i in 0 until messagesArr.length()) {
                val obj = messagesArr.optJSONObject(i) ?: continue
                add(
                    AgentMessage(
                        id = obj.optString("id", "msg_restored_$i"),
                        correlationId = obj.optString("correlationId", ""),
                        projectId = obj.optString("projectId", "").takeIf { it.isNotBlank() },
                        fromAgentId = obj.optString("fromAgentId", "unknown"),
                        toAgentId = obj.optString("toAgentId", "unknown"),
                        subject = obj.optString("subject", ""),
                        body = obj.optString("body", ""),
                        timestampEpochMs = obj.optLong("timestampEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }.take(MAX_MESSAGES)
        if (restoredMessages.isNotEmpty()) {
            _messages.value = restoredMessages
        }
        return restoredAgents.size
    }

    fun clearForTest() {
        _agents.value = emptyMap()
        _messages.value = emptyList()
        handlers.clear()
        UnifiedApprovalEngine.clearForTest()
        SharedToolRegistry.clearForTest()
    }
}
