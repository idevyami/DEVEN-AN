package com.example.core

import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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

enum class AgentReadinessState {
    REGISTERED,
    INITIALIZED,
    READY
}

@Immutable
data class RegisteredAgentDescriptor(
    val agentId: String,
    val displayName: String,
    val capabilities: Set<AgentCapability>,
    val requiresHumanApprovalForSideEffects: Boolean = true,
    val lifecycleState: AgentLifecycleState = AgentLifecycleState.IDLE,
    val readinessState: AgentReadinessState = AgentReadinessState.REGISTERED,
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
    val blockedForApproval: Boolean = false,
    val approvalTicketId: String? = null
)

enum class AgentMessageType {
    REQUEST,
    RESPONSE,
    EVENT,
    DELEGATION
}

@Immutable
data class AgentTaskRecord(
    val taskId: String,
    val correlationId: String,
    val agentId: String,
    val projectId: String?,
    val state: AgentLifecycleState,
    val parentTaskId: String? = null,
    val delegationDepth: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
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
    val type: AgentMessageType = AgentMessageType.EVENT,
    val parentTaskId: String? = null,
    val childTaskId: String? = null,
    val delegationDepth: Int = 0,
    val timestampEpochMs: Long = System.currentTimeMillis()
)

enum class PermissionDecision {
    ALLOW,
    REQUIRE_APPROVAL,
    DENY
}

/**
 * Centralized permission policy that determines whether a task dispatch requires explicit
 * human approval based on agent capabilities, operation risk, and data destination—never
 * trusting a caller-supplied requiresApproval=false boolean alone.
 */
object UnifiedPermissionPolicy {
    private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "::1", "[::1]")

    internal fun isExternalDestinationUrl(rawDestination: String): Boolean {
        val trimmed = rawDestination.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.startsWith("local://", ignoreCase = true)) return false
        val normalized = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val uri = runCatching { java.net.URI(normalized) }.getOrNull() ?: return true
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "local") return false
        // Reject userinfo tricks (e.g. http://localhost@evil.com) or spoofed hosts (localhost.evil.com)
        if (!uri.rawUserInfo.isNullOrBlank()) return true
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return true
        return host !in LOOPBACK_HOSTS
    }

    fun evaluate(
        descriptor: RegisteredAgentDescriptor,
        request: AgentTaskRequest,
        userInitiatedSessionLaunch: Boolean = false
    ): PermissionDecision {
        val risk = request.payload["operationRisk"]
            ?.let { raw -> ToolPermissionTier.entries.firstOrNull { it.name == raw } }
        val destination = request.payload["destination"]?.trim().orEmpty()

        if (risk == ToolPermissionTier.OS_CONTROL || risk == ToolPermissionTier.EXTERNAL_SEND) {
            return PermissionDecision.REQUIRE_APPROVAL
        }
        if (isExternalDestinationUrl(destination)) {
            return PermissionDecision.REQUIRE_APPROVAL
        }
        if (descriptor.capabilities.contains(AgentCapability.OS_CONTROL) && !userInitiatedSessionLaunch) {
            return PermissionDecision.REQUIRE_APPROVAL
        }
        // Non-user-initiated dispatches to any side-effecting agent (Artemis, Council, Workflow)
        // MUST require approval regardless of caller-supplied requiresApproval=false.
        if (descriptor.requiresHumanApprovalForSideEffects && !userInitiatedSessionLaunch) {
            return PermissionDecision.REQUIRE_APPROVAL
        }
        if (request.requiresApproval) {
            return PermissionDecision.REQUIRE_APPROVAL
        }
        return PermissionDecision.ALLOW
    }
}

fun interface AgentExecutionHandler {
    suspend fun execute(request: AgentTaskRequest): AgentTaskResult
}

enum class SnapshotPersistStatus {
    QUEUED,
    PERSISTED,
    FAILED
}

data class SnapshotPersistOutcome(
    val status: SnapshotPersistStatus,
    val errorMessage: String? = null
)

fun interface SnapshotPersistenceSink {
    /**
     * Submits [snapshotJson] for monotonic [version] to durable storage.
     * Call [onComplete] with [SnapshotPersistStatus.QUEUED] when accepted asynchronously,
     * and invoke [onComplete] with [SnapshotPersistStatus.PERSISTED] only after durable commit
     * succeeds (or [SnapshotPersistStatus.FAILED] on any error/suppression).
     */
    fun submit(
        version: Long,
        snapshotJson: String,
        onComplete: (SnapshotPersistOutcome) -> Unit
    )
}

/**
 * Shared control-plane runtime providing a single Agent Registry, Lifecycle tracker,
 * correlated Task Dispatcher, and bounded Agent-to-Agent Message Bus across
 * Artemis, AI Council, Forge, and Workflow.
 */
object UnifiedAgentRuntime {

    const val MAX_DELEGATION_DEPTH = 3
    private const val MAX_MESSAGES = 200
    private const val MAX_TASK_HISTORY = 250

    private val _agents = MutableStateFlow<Map<String, RegisteredAgentDescriptor>>(emptyMap())
    val agents: StateFlow<Map<String, RegisteredAgentDescriptor>> = _agents.asStateFlow()

    private val _messages = MutableStateFlow<List<AgentMessage>>(emptyList())
    val messages: StateFlow<List<AgentMessage>> = _messages.asStateFlow()

    private val handlers = ConcurrentHashMap<String, AgentExecutionHandler>()
    private val activeTasks = ConcurrentHashMap<String, AgentTaskRecord>()
    private val userInitiatedTaskTokens = ConcurrentHashMap.newKeySet<String>()

    private const val MAX_SNAPSHOT_RETRIES = 3
    private val SNAPSHOT_RETRY_BACKOFF_MS = longArrayOf(250L, 1000L, 4000L)

    @Volatile
    private var snapshotSink: SnapshotPersistenceSink? = null

    @Volatile
    private var snapshotDebounceMs: Long = 250L

    @Volatile
    var snapshotRetryBackoffOverrideMs: Long? = null

    @Volatile
    var lastSnapshotError: String? = null
        private set

    @Volatile
    var lastSnapshotPersistStatus: SnapshotPersistStatus? = null
        private set

    @Volatile
    var lastSuccessfulSnapshotPersistAtMs: Long = 0L
        private set

    @Volatile
    private var snapshotRetryAttempt: Int = 0

    @Volatile
    private var lastPersistedVersion: Long = 0L

    @Volatile
    private var inFlightVersion: Long = 0L

    private val snapshotVersion = AtomicLong(0L)
    private val snapshotScheduled = AtomicBoolean(false)
    private val snapshotDirty = AtomicBoolean(false)
    private val snapshotHealthRevisionCounter = AtomicLong(0L)
    private val _snapshotHealthRevision = MutableStateFlow(0L)

    /**
     * Monotonically incremented whenever [hasPendingSnapshot], [lastSnapshotError], or
     * [lastSnapshotPersistStatus] changes so UI health indicators react immediately.
     */
    val snapshotHealthRevision: StateFlow<Long> = _snapshotHealthRevision.asStateFlow()

    private fun notifySnapshotHealthChanged() {
        _snapshotHealthRevision.value = snapshotHealthRevisionCounter.incrementAndGet()
    }

    private val snapshotWriteLock = Any()
    private var scheduledPersistFuture: ScheduledFuture<*>? = null
    private val persistExecutor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "DevenRuntimePersist").apply { isDaemon = true }
    }

    fun hasPendingSnapshot(): Boolean = snapshotDirty.get()

    fun currentSnapshotVersion(): Long = snapshotVersion.get()

    fun lastSnapshotPersistedVersion(): Long = lastPersistedVersion

    fun inFlightSnapshotVersion(): Long = inFlightVersion

    fun snapshotRetryAttemptsUsed(): Int = snapshotRetryAttempt

    /**
     * Seeds the in-memory monotonic snapshot version counters from durable storage during app
     * startup so mutations after a process restart advance strictly past the persisted version.
     */
    fun seedPersistedSnapshotVersion(persistedVersion: Long) {
        if (persistedVersion <= 0L) return
        synchronized(snapshotWriteLock) {
            lastPersistedVersion = maxOf(lastPersistedVersion, persistedVersion)
            snapshotVersion.updateAndGet { prev -> maxOf(prev, persistedVersion) }
        }
    }

    /**
     * Advances only the in-memory monotonic allocation counter so the next runtime mutation
     * receives a version strictly greater than [minVersion], without altering [lastPersistedVersion]
     * or clearing [snapshotDirty].
     */
    internal fun bumpSnapshotVersionAtLeast(minVersion: Long) {
        if (minVersion <= 0L) return
        snapshotVersion.updateAndGet { prev -> maxOf(prev, minVersion) }
    }

    /**
     * Attaches an explicit async-capable [SnapshotPersistenceSink] distinguishing
     * QUEUED acceptance from durable PERSISTED completion or FAILED writes.
     */
    fun attachSnapshotPersistenceSink(
        debounceMs: Long = 250L,
        sink: SnapshotPersistenceSink?
    ) {
        synchronized(snapshotWriteLock) {
            snapshotSink = sink
            snapshotDebounceMs = debounceMs.coerceAtLeast(0L)
            inFlightVersion = 0L
            if (sink == null) {
                scheduledPersistFuture?.cancel(false)
                scheduledPersistFuture = null
                snapshotScheduled.set(false)
                lastSnapshotPersistStatus = null
            }
        }
    }

    /**
     * Convenience wrapper for synchronous sinks; throws are converted to [SnapshotPersistStatus.FAILED].
     */
    fun attachSnapshotSink(
        debounceMs: Long = 250L,
        sink: ((String) -> Unit)?
    ) {
        if (sink == null) {
            attachSnapshotPersistenceSink(debounceMs, null)
            return
        }
        attachSnapshotPersistenceSink(debounceMs) { _, json, onComplete ->
            val result = runCatching { sink(json) }
            if (result.isSuccess) {
                onComplete(SnapshotPersistOutcome(SnapshotPersistStatus.PERSISTED))
            } else {
                val err = result.exceptionOrNull()
                onComplete(
                    SnapshotPersistOutcome(
                        status = SnapshotPersistStatus.FAILED,
                        errorMessage = err?.message ?: err?.javaClass?.simpleName ?: "Snapshot write failed"
                    )
                )
            }
        }
    }

    internal fun hasScheduledSnapshotTask(): Boolean = snapshotScheduled.get()

    private fun cancelScheduledSnapshotLocked() {
        scheduledPersistFuture?.cancel(false)
        scheduledPersistFuture = null
        snapshotScheduled.set(false)
    }

    private fun scheduleSnapshotTaskLocked(delayMs: Long) {
        if (snapshotSink == null) return
        if (!snapshotScheduled.compareAndSet(false, true)) return
        scheduledPersistFuture = persistExecutor.schedule(
            {
                snapshotScheduled.set(false)
                flushSnapshot()
            },
            delayMs.coerceAtLeast(1L),
            TimeUnit.MILLISECONDS
        )
    }

    private fun handleSnapshotPersistOutcome(version: Long, outcome: SnapshotPersistOutcome) {
        synchronized(snapshotWriteLock) {
            // Ignore stale outcomes from superseded/older versions.
            if (version < lastPersistedVersion) return
            if (inFlightVersion > 0L && version < inFlightVersion) return

            when (outcome.status) {
                SnapshotPersistStatus.QUEUED -> {
                    if (version >= inFlightVersion) {
                        inFlightVersion = version
                        lastSnapshotPersistStatus = SnapshotPersistStatus.QUEUED
                        notifySnapshotHealthChanged()
                    }
                    // Never clear snapshotDirty or bump lastPersistedVersion while merely QUEUED.
                }

                SnapshotPersistStatus.PERSISTED -> {
                    if (inFlightVersion == version) {
                        inFlightVersion = 0L
                    }
                    if (version > lastPersistedVersion) {
                        lastPersistedVersion = version
                    }
                    snapshotRetryAttempt = 0
                    lastSnapshotError = null
                    lastSnapshotPersistStatus = SnapshotPersistStatus.PERSISTED
                    lastSuccessfulSnapshotPersistAtMs = System.currentTimeMillis()
                    if (snapshotVersion.get() <= lastPersistedVersion) {
                        cancelScheduledSnapshotLocked()
                        snapshotDirty.set(false)
                    } else {
                        snapshotDirty.set(true)
                        scheduleSnapshotTaskLocked(snapshotDebounceMs.coerceAtLeast(1L))
                    }
                    notifySnapshotHealthChanged()
                }

                SnapshotPersistStatus.FAILED -> {
                    if (inFlightVersion == version) {
                        inFlightVersion = 0L
                    }
                    lastSnapshotError = outcome.errorMessage ?: "Snapshot persist failed"
                    lastSnapshotPersistStatus = SnapshotPersistStatus.FAILED
                    snapshotDirty.set(true)
                    notifySnapshotHealthChanged()
                    Log.w(
                        "UnifiedAgentRuntime",
                        "Snapshot persist failed (version=$version, retry=$snapshotRetryAttempt/$MAX_SNAPSHOT_RETRIES): $lastSnapshotError"
                    )
                    cancelScheduledSnapshotLocked()
                    if (snapshotRetryAttempt < MAX_SNAPSHOT_RETRIES) {
                        val backoffMs = snapshotRetryBackoffOverrideMs
                            ?: SNAPSHOT_RETRY_BACKOFF_MS[snapshotRetryAttempt.coerceAtMost(SNAPSHOT_RETRY_BACKOFF_MS.lastIndex)]
                        snapshotRetryAttempt++
                        scheduleSnapshotTaskLocked(backoffMs.coerceAtLeast(1L))
                    }
                }
            }
        }
    }

    /**
     * Submits the latest dirty snapshot to the attached [SnapshotPersistenceSink].
     * Returns true ONLY if the latest snapshot version is durably [SnapshotPersistStatus.PERSISTED]
     * (either already clean or acknowledged synchronously). Returns false when merely QUEUED,
     * FAILED, or when no sink is attached.
     */
    fun flushSnapshot(): Boolean {
        val sink: SnapshotPersistenceSink
        val versionToWrite: Long
        val payload: String
        synchronized(snapshotWriteLock) {
            sink = snapshotSink ?: return false
            if (!snapshotDirty.get()) return true
            versionToWrite = snapshotVersion.get()
            if (versionToWrite <= lastPersistedVersion) {
                cancelScheduledSnapshotLocked()
                snapshotDirty.set(false)
                snapshotRetryAttempt = 0
                lastSnapshotError = null
                lastSnapshotPersistStatus = SnapshotPersistStatus.PERSISTED
                notifySnapshotHealthChanged()
                return true
            }
            if (inFlightVersion == versionToWrite && lastSnapshotPersistStatus == SnapshotPersistStatus.QUEUED) {
                return false
            }
            cancelScheduledSnapshotLocked()
            inFlightVersion = versionToWrite
            lastSnapshotPersistStatus = SnapshotPersistStatus.QUEUED
            notifySnapshotHealthChanged()
            payload = exportSnapshotJson()
        }

        val terminalDelivered = AtomicBoolean(false)
        val submitResult = runCatching {
            sink.submit(versionToWrite, payload) { outcome ->
                if (outcome.status == SnapshotPersistStatus.QUEUED) {
                    if (!terminalDelivered.get()) {
                        handleSnapshotPersistOutcome(versionToWrite, outcome)
                    }
                } else if (terminalDelivered.compareAndSet(false, true)) {
                    handleSnapshotPersistOutcome(versionToWrite, outcome)
                }
            }
        }
        if (submitResult.isFailure && terminalDelivered.compareAndSet(false, true)) {
            val err = submitResult.exceptionOrNull()
            handleSnapshotPersistOutcome(
                versionToWrite,
                SnapshotPersistOutcome(
                    status = SnapshotPersistStatus.FAILED,
                    errorMessage = err?.message ?: err?.javaClass?.simpleName ?: "Snapshot submit failed"
                )
            )
        }
        return synchronized(snapshotWriteLock) {
            lastPersistedVersion >= versionToWrite && !snapshotDirty.get()
        }
    }

    private fun scheduleSnapshotPersist() {
        val version = snapshotVersion.incrementAndGet()
        if (snapshotSink == null) return
        snapshotDirty.set(true)
        notifySnapshotHealthChanged()
        if (snapshotDebounceMs <= 0L) {
            flushSnapshot()
            return
        }
        synchronized(snapshotWriteLock) {
            if (version > lastPersistedVersion) {
                scheduleSnapshotTaskLocked(snapshotDebounceMs)
            }
        }
    }

    fun hasHandlerBound(agentId: String): Boolean = handlers.containsKey(agentId)

    fun readinessState(agentId: String): AgentReadinessState? = _agents.value[agentId]?.readinessState

    fun taskState(taskId: String): AgentLifecycleState? = activeTasks[taskId]?.state

    fun activeTasksForAgent(agentId: String): List<AgentTaskRecord> =
        activeTasks.values.filter {
            it.agentId == agentId &&
                (it.state == AgentLifecycleState.RUNNING || it.state == AgentLifecycleState.AWAITING_APPROVAL)
        }

    private fun isTerminalState(state: AgentLifecycleState): Boolean =
        state == AgentLifecycleState.COMPLETED ||
            state == AgentLifecycleState.FAILED ||
            state == AgentLifecycleState.STOPPED

    private fun recordTaskState(
        taskId: String,
        correlationId: String,
        agentId: String,
        projectId: String?,
        state: AgentLifecycleState,
        parentTaskId: String? = null,
        delegationDepth: Int = 0
    ) {
        if (activeTasks.size >= MAX_TASK_HISTORY) {
            val oldestTerminal = activeTasks.values
                .filter { isTerminalState(it.state) }
                .minByOrNull { it.updatedAtMs }
            if (oldestTerminal != null) activeTasks.remove(oldestTerminal.taskId)
        }
        val prev = activeTasks[taskId]
        activeTasks[taskId] = AgentTaskRecord(
            taskId = taskId,
            correlationId = correlationId,
            agentId = agentId,
            projectId = projectId ?: prev?.projectId,
            state = state,
            parentTaskId = parentTaskId ?: prev?.parentTaskId,
            delegationDepth = if (delegationDepth > 0) delegationDepth else (prev?.delegationDepth ?: 0),
            updatedAtMs = System.currentTimeMillis()
        )
    }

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
        if (handler != null) {
            handlers[descriptor.agentId] = handler
        }
        val effectiveReadiness = when {
            handlers.containsKey(descriptor.agentId) -> AgentReadinessState.READY
            else -> descriptor.readinessState
        }
        _agents.update { current ->
            val existing = current[descriptor.agentId]
            val isDefaultIncoming =
                descriptor.lifecycleState == AgentLifecycleState.IDLE ||
                    descriptor.lifecycleState == AgentLifecycleState.REGISTERED
            val mergedLifecycle = if (
                existing != null &&
                isDefaultIncoming &&
                existing.lifecycleState != AgentLifecycleState.REGISTERED &&
                existing.lifecycleState != AgentLifecycleState.IDLE
            ) {
                existing.lifecycleState
            } else {
                descriptor.lifecycleState
            }
            current + (
                descriptor.agentId to descriptor.copy(
                    lifecycleState = mergedLifecycle,
                    readinessState = effectiveReadiness,
                    activeProjectId = descriptor.activeProjectId ?: existing?.activeProjectId,
                    activeCorrelationId = descriptor.activeCorrelationId ?: existing?.activeCorrelationId,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        scheduleSnapshotPersist()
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
        if (updated != null) {
            scheduleSnapshotPersist()
        }
        return updated
    }

    fun sendAgentMessage(
        correlationId: String,
        projectId: String?,
        fromAgentId: String,
        toAgentId: String,
        subject: String,
        body: String,
        type: AgentMessageType = AgentMessageType.EVENT,
        parentTaskId: String? = null,
        childTaskId: String? = null,
        delegationDepth: Int = 0
    ): AgentMessage {
        val msg = AgentMessage(
            correlationId = correlationId,
            projectId = projectId,
            fromAgentId = fromAgentId,
            toAgentId = toAgentId,
            subject = subject.trim(),
            body = body.trim(),
            type = type,
            parentTaskId = parentTaskId,
            childTaskId = childTaskId,
            delegationDepth = delegationDepth
        )
        _messages.update { current ->
            val keepOld = minOf(current.size, MAX_MESSAGES - 1)
            ArrayList<AgentMessage>(keepOld + 1).apply {
                add(msg)
                for (i in 0 until keepOld) add(current[i])
            }
        }
        DevenSystemEventBus.emit(
            type = DevenSystemEventType.AGENT_STARTED,
            source = "UnifiedAgentRuntime",
            projectId = projectId,
            messageFa = "پیام ایجنت ($fromAgentId → $toAgentId) [${type.name}]: ${msg.subject}",
            messageEn = "Agent message ($fromAgentId -> $toAgentId) [${type.name}]: ${msg.subject}",
            correlationId = correlationId,
            taskId = childTaskId ?: parentTaskId,
            agentId = toAgentId
        )
        scheduleSnapshotPersist()
        return msg
    }

    /**
     * Performs bounded Agent-to-Agent delegation with typed envelopes, authoritative parent/child
     * task verification, server-derived depth cap (caller-supplied [delegationDepth] is never
     * trusted to lower depth), and full UnifiedPermissionPolicy enforcement.
     */
    suspend fun delegateTask(
        fromAgentId: String,
        toAgentId: String,
        objective: String,
        projectId: String?,
        correlationId: String,
        parentTaskId: String? = null,
        delegationDepth: Int = 0,
        payload: Map<String, String> = emptyMap(),
        approvalTicketId: String? = null
    ): AgentTaskResult {
        val childTaskId = "task_${UUID.randomUUID().toString().take(8)}"
        val cleanParentId = parentTaskId?.trim()?.takeIf { it.isNotBlank() }
        val authoritativeDepth = if (cleanParentId != null) {
            val parentRecord = activeTasks[cleanParentId]
            if (parentRecord == null || parentRecord.agentId != fromAgentId || parentRecord.correlationId != correlationId) {
                val reason = if (parentRecord == null) {
                    "Delegation rejected: unknown parentTaskId '$cleanParentId'."
                } else {
                    "Delegation rejected: parentTaskId '$cleanParentId' does not belong to agent '$fromAgentId' in correlation '$correlationId'."
                }
                sendAgentMessage(
                    correlationId = correlationId,
                    projectId = projectId,
                    fromAgentId = toAgentId,
                    toAgentId = fromAgentId,
                    subject = "Delegation rejected: invalid parent task",
                    body = reason,
                    type = AgentMessageType.RESPONSE,
                    parentTaskId = cleanParentId,
                    childTaskId = childTaskId,
                    delegationDepth = 0
                )
                return AgentTaskResult(
                    taskId = childTaskId,
                    correlationId = correlationId,
                    agentId = toAgentId,
                    succeeded = false,
                    outputSummary = reason,
                    lifecycleState = AgentLifecycleState.FAILED
                )
            }
            parentRecord.delegationDepth + 1
        } else {
            // Root delegation starts at depth 1 (ignore negative/spoofed caller values)
            maxOf(1, delegationDepth.coerceAtLeast(0))
        }
        if (authoritativeDepth > MAX_DELEGATION_DEPTH) {
            sendAgentMessage(
                correlationId = correlationId,
                projectId = projectId,
                fromAgentId = toAgentId,
                toAgentId = fromAgentId,
                subject = "Delegation rejected: depth limit",
                body = "Exceeded MAX_DELEGATION_DEPTH ($MAX_DELEGATION_DEPTH) at depth $authoritativeDepth.",
                type = AgentMessageType.RESPONSE,
                parentTaskId = cleanParentId,
                childTaskId = childTaskId,
                delegationDepth = authoritativeDepth
            )
            return AgentTaskResult(
                taskId = childTaskId,
                correlationId = correlationId,
                agentId = toAgentId,
                succeeded = false,
                outputSummary = "Delegation blocked: exceeded max depth ($MAX_DELEGATION_DEPTH).",
                lifecycleState = AgentLifecycleState.FAILED
            )
        }
        sendAgentMessage(
            correlationId = correlationId,
            projectId = projectId,
            fromAgentId = fromAgentId,
            toAgentId = toAgentId,
            subject = objective.take(80),
            body = objective,
            type = AgentMessageType.DELEGATION,
            parentTaskId = cleanParentId,
            childTaskId = childTaskId,
            delegationDepth = authoritativeDepth
        )
        val childReq = AgentTaskRequest(
            taskId = childTaskId,
            correlationId = correlationId,
            targetAgentId = toAgentId,
            projectId = projectId,
            objective = objective,
            payload = payload + mapOf(
                "parentTaskId" to cleanParentId.orEmpty(),
                "delegationDepth" to authoritativeDepth.toString()
            )
        )
        val childResult = dispatchTask(childReq, approvalTicketId = approvalTicketId)
        sendAgentMessage(
            correlationId = correlationId,
            projectId = projectId,
            fromAgentId = toAgentId,
            toAgentId = fromAgentId,
            subject = if (childResult.succeeded) "Delegation completed" else "Delegation ended (${childResult.lifecycleState.name})",
            body = childResult.outputSummary,
            type = AgentMessageType.RESPONSE,
            parentTaskId = cleanParentId,
            childTaskId = childTaskId,
            delegationDepth = authoritativeDepth
        )
        return childResult
    }

    fun messagesForCorrelation(correlationId: String): List<AgentMessage> {
        return _messages.value.asReversed().filter { it.correlationId == correlationId }
    }

    /**
     * Internal launch path for direct user-initiated UI button taps on coordinators whose own
     * internal gates (e.g., ArtemisSafetyEngine, Workflow human gates) guard every sensitive step.
     */
    internal suspend fun dispatchUserInitiated(request: AgentTaskRequest): AgentTaskResult {
        userInitiatedTaskTokens.add(request.taskId)
        return try {
            dispatchTask(request)
        } finally {
            userInitiatedTaskTokens.remove(request.taskId)
        }
    }

    suspend fun dispatchTask(
        request: AgentTaskRequest,
        approvalTicketId: String? = null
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

        val isUserLaunch = userInitiatedTaskTokens.remove(request.taskId)
        val policyDecision = UnifiedPermissionPolicy.evaluate(
            descriptor = descriptor,
            request = request,
            userInitiatedSessionLaunch = isUserLaunch
        )
        val parentTaskId = request.payload["parentTaskId"]?.takeIf { it.isNotBlank() }
        val delegationDepth = request.payload["delegationDepth"]?.toIntOrNull() ?: 0

        if (policyDecision == PermissionDecision.DENY) {
            recordTaskState(request.taskId, request.correlationId, request.targetAgentId, request.projectId, AgentLifecycleState.FAILED, parentTaskId, delegationDepth)
            return AgentTaskResult(
                taskId = request.taskId,
                correlationId = request.correlationId,
                agentId = request.targetAgentId,
                succeeded = false,
                outputSummary = "Blocked by UnifiedPermissionPolicy.",
                lifecycleState = AgentLifecycleState.FAILED
            )
        }

        if (policyDecision == PermissionDecision.REQUIRE_APPROVAL) {
            val fingerprint = UnifiedApprovalEngine.computeOperationFingerprint(request.targetAgentId, request.objective)
            val providedId = approvalTicketId?.takeIf { it.isNotBlank() }
            if (providedId == null) {
                recordTaskState(request.taskId, request.correlationId, request.targetAgentId, request.projectId, AgentLifecycleState.AWAITING_APPROVAL, parentTaskId, delegationDepth)
                if (activeTasksForAgent(request.targetAgentId).none { it.state == AgentLifecycleState.RUNNING }) {
                    transitionLifecycle(request.targetAgentId, AgentLifecycleState.AWAITING_APPROVAL, request.projectId, request.correlationId)
                }
                val ticket = UnifiedApprovalEngine.openTicket(
                    correlationId = request.correlationId,
                    agentId = request.targetAgentId,
                    sessionId = request.correlationId,
                    stepId = request.taskId,
                    projectId = request.projectId,
                    summaryFa = "وظیفه در ${descriptor.displayName}",
                    summaryEn = "Task on ${descriptor.displayName}",
                    reasonFa = "وظیفه «${request.objective.take(60)}» منتظر تأیید صریح و یک‌بارمصرف است.",
                    reasonEn = "Task '${request.objective.take(60)}' awaits a single-use approved ticket.",
                    operationFingerprint = fingerprint
                )
                return AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = request.targetAgentId,
                    succeeded = false,
                    outputSummary = "Awaiting explicit approval ticket (${ticket.approvalId}) before dispatching task.",
                    lifecycleState = AgentLifecycleState.AWAITING_APPROVAL,
                    blockedForApproval = true,
                    approvalTicketId = ticket.approvalId
                )
            }
            val consumed = UnifiedApprovalEngine.consumeApprovedTicket(
                approvalId = providedId,
                expectedAgentId = request.targetAgentId,
                expectedSessionId = request.correlationId,
                expectedStepId = request.taskId,
                expectedOperationFingerprint = fingerprint
            )
            if (consumed == null) {
                if (activeTasksForAgent(request.targetAgentId).none { it.state == AgentLifecycleState.RUNNING }) {
                    transitionLifecycle(request.targetAgentId, AgentLifecycleState.AWAITING_APPROVAL, request.projectId, request.correlationId)
                }
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.APPROVAL_REQUIRED,
                    source = "UnifiedAgentRuntime",
                    projectId = request.projectId,
                    messageFa = "اجرای وظیفه در ${descriptor.displayName} رد شد: تیکت تأیید نامعتبر یا مصرف‌شده است.",
                    messageEn = "Task on ${descriptor.displayName} blocked: invalid, mismatched, expired, or consumed approval ticket.",
                    severity = DevenEventSeverity.WARNING,
                    correlationId = request.correlationId,
                    taskId = request.taskId,
                    agentId = request.targetAgentId
                )
                return AgentTaskResult(
                    taskId = request.taskId,
                    correlationId = request.correlationId,
                    agentId = request.targetAgentId,
                    succeeded = false,
                    outputSummary = "Invalid, expired, mismatched, or already-consumed approval ticket '$providedId'.",
                    lifecycleState = AgentLifecycleState.AWAITING_APPROVAL,
                    blockedForApproval = true,
                    approvalTicketId = providedId
                )
            }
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

        recordTaskState(request.taskId, request.correlationId, request.targetAgentId, request.projectId, AgentLifecycleState.RUNNING, parentTaskId, delegationDepth)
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

        val result = try {
            handler.execute(request)
        } catch (ce: CancellationException) {
            recordTaskState(request.taskId, request.correlationId, request.targetAgentId, request.projectId, AgentLifecycleState.STOPPED, parentTaskId, delegationDepth)
            if (activeTasksForAgent(request.targetAgentId).isEmpty()) {
                transitionLifecycle(
                    agentId = request.targetAgentId,
                    nextState = AgentLifecycleState.STOPPED,
                    projectId = request.projectId,
                    correlationId = request.correlationId
                )
            } else {
                scheduleSnapshotPersist()
            }
            DevenSystemEventBus.emit(
                type = DevenSystemEventType.WORKFLOW_FAILED,
                source = "UnifiedAgentRuntime",
                projectId = request.projectId,
                messageFa = "وظیفه در ${descriptor.displayName} لغو شد.",
                messageEn = "Task on ${descriptor.displayName} cancelled.",
                severity = DevenEventSeverity.WARNING,
                correlationId = request.correlationId,
                parentEventId = startEvent.id,
                taskId = request.taskId,
                agentId = request.targetAgentId
            )
            throw ce
        } catch (t: Throwable) {
            AgentTaskResult(
                taskId = request.taskId,
                correlationId = request.correlationId,
                agentId = request.targetAgentId,
                succeeded = false,
                outputSummary = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName,
                lifecycleState = AgentLifecycleState.FAILED
            )
        }
        recordTaskState(request.taskId, request.correlationId, request.targetAgentId, request.projectId, result.lifecycleState, parentTaskId, delegationDepth)
        val remainingActive = activeTasksForAgent(request.targetAgentId)
        if (remainingActive.isEmpty() || result.lifecycleState == AgentLifecycleState.RUNNING) {
            transitionLifecycle(
                agentId = request.targetAgentId,
                nextState = result.lifecycleState,
                projectId = request.projectId,
                correlationId = request.correlationId
            )
        } else {
            scheduleSnapshotPersist()
        }
        // Only emit AGENT_COMPLETED for terminal COMPLETED results; async RUNNING acceptances
        // must remain in RUNNING until completeAsyncTask(...) reports real terminal completion.
        when {
            result.succeeded && result.lifecycleState == AgentLifecycleState.RUNNING -> Unit
            result.succeeded && result.lifecycleState == AgentLifecycleState.COMPLETED -> {
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.AGENT_COMPLETED,
                    source = "UnifiedAgentRuntime",
                    projectId = request.projectId,
                    messageFa = "پایان موفق در ${descriptor.displayName}",
                    messageEn = "Completed on ${descriptor.displayName}",
                    severity = DevenEventSeverity.INFO,
                    correlationId = request.correlationId,
                    parentEventId = startEvent.id,
                    taskId = request.taskId,
                    agentId = request.targetAgentId
                )
            }
            else -> {
                val warnOnly = result.lifecycleState == AgentLifecycleState.STOPPED ||
                    result.lifecycleState == AgentLifecycleState.PAUSED ||
                    result.lifecycleState == AgentLifecycleState.AWAITING_APPROVAL
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.WORKFLOW_FAILED,
                    source = "UnifiedAgentRuntime",
                    projectId = request.projectId,
                    messageFa = "توقف/خطا در ${descriptor.displayName}: ${result.outputSummary.take(80)}",
                    messageEn = "${result.lifecycleState.name} on ${descriptor.displayName}: ${result.outputSummary.take(80)}",
                    severity = if (warnOnly) DevenEventSeverity.WARNING else DevenEventSeverity.ERROR,
                    correlationId = request.correlationId,
                    parentEventId = startEvent.id,
                    taskId = request.taskId,
                    agentId = request.targetAgentId
                )
            }
        }
        return result
    }

    /**
     * Completes an async agent task previously accepted in [AgentLifecycleState.RUNNING] state.
     * Task-scoped guard: ignores stale or mismatched completions so a cancelled older task A
     * can never overwrite the lifecycle of a newer active task B on the same agent.
     * Returns true if applied, false if ignored as stale/mismatched.
     */
    fun completeAsyncTask(
        agentId: String,
        correlationId: String,
        taskId: String?,
        projectId: String?,
        terminalState: AgentLifecycleState,
        summaryFa: String,
        summaryEn: String
    ): Boolean {
        val descriptor = _agents.value[agentId] ?: return false
        val safeTaskId = taskId?.trim()?.takeIf { it.isNotBlank() } ?: return false
        val current = activeTasks[safeTaskId] ?: return false
        if (current.agentId != agentId || current.correlationId != correlationId || isTerminalState(current.state)) {
            return false
        }
        if (!isTerminalState(terminalState) && terminalState != AgentLifecycleState.PAUSED) {
            return false
        }
        recordTaskState(
            taskId = safeTaskId,
            correlationId = correlationId,
            agentId = agentId,
            projectId = projectId ?: current.projectId,
            state = terminalState,
            parentTaskId = current.parentTaskId,
            delegationDepth = current.delegationDepth
        )
        // Only overwrite the aggregate agent lifecycle when no other newer task is still active!
        val otherActive = activeTasksForAgent(agentId).firstOrNull { it.taskId != safeTaskId }
        if (otherActive == null) {
            transitionLifecycle(
                agentId = agentId,
                nextState = terminalState,
                projectId = projectId ?: current.projectId,
                correlationId = correlationId
            )
        } else {
            scheduleSnapshotPersist()
        }
        when (terminalState) {
            AgentLifecycleState.COMPLETED -> {
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.AGENT_COMPLETED,
                    source = "UnifiedAgentRuntime",
                    projectId = projectId,
                    messageFa = summaryFa.ifBlank { "پایان موفق در ${descriptor.displayName}" },
                    messageEn = summaryEn.ifBlank { "Completed on ${descriptor.displayName}" },
                    severity = DevenEventSeverity.INFO,
                    correlationId = correlationId,
                    taskId = taskId,
                    agentId = agentId
                )
            }
            AgentLifecycleState.STOPPED, AgentLifecycleState.PAUSED -> {
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.WORKFLOW_FAILED,
                    source = "UnifiedAgentRuntime",
                    projectId = projectId,
                    messageFa = summaryFa.ifBlank { "توقف در ${descriptor.displayName}" },
                    messageEn = summaryEn.ifBlank { "${terminalState.name} on ${descriptor.displayName}" },
                    severity = DevenEventSeverity.WARNING,
                    correlationId = correlationId,
                    taskId = taskId,
                    agentId = agentId
                )
            }
            else -> {
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.WORKFLOW_FAILED,
                    source = "UnifiedAgentRuntime",
                    projectId = projectId,
                    messageFa = summaryFa.ifBlank { "خطا در ${descriptor.displayName}" },
                    messageEn = summaryEn.ifBlank { "Failed on ${descriptor.displayName}" },
                    severity = DevenEventSeverity.ERROR,
                    correlationId = correlationId,
                    taskId = taskId,
                    agentId = agentId
                )
            }
        }
        return true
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
            put("readinessState", d.readinessState.name)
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
                    put("type", m.type.name)
                    if (m.parentTaskId != null) put("parentTaskId", m.parentTaskId)
                    if (m.childTaskId != null) put("childTaskId", m.childTaskId)
                    put("delegationDepth", m.delegationDepth)
                    put("timestampEpochMs", m.timestampEpochMs)
                }
            )
        }
        val tasksArr = JSONArray()
        activeTasks.values
            .sortedByDescending { it.updatedAtMs }
            .take(MAX_TASK_HISTORY)
            .forEach { t ->
                tasksArr.put(
                    JSONObject().apply {
                        put("taskId", t.taskId)
                        put("correlationId", t.correlationId)
                        put("agentId", t.agentId)
                        if (t.projectId != null) put("projectId", t.projectId)
                        put("state", t.state.name)
                        if (t.parentTaskId != null) put("parentTaskId", t.parentTaskId)
                        put("delegationDepth", t.delegationDepth)
                        put("updatedAtMs", t.updatedAtMs)
                    }
                )
            }
        root.put("agents", agentsArr)
        root.put("messages", messagesArr)
        root.put("tasks", tasksArr)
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
                readinessState = if (handlers.containsKey(agentId)) AgentReadinessState.READY else AgentReadinessState.INITIALIZED,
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
                val typeRaw = obj.optString("type", AgentMessageType.EVENT.name)
                val parsedType = AgentMessageType.entries.firstOrNull { it.name == typeRaw } ?: AgentMessageType.EVENT
                add(
                    AgentMessage(
                        id = obj.optString("id", "msg_restored_$i"),
                        correlationId = obj.optString("correlationId", ""),
                        projectId = obj.optString("projectId", "").takeIf { it.isNotBlank() },
                        fromAgentId = obj.optString("fromAgentId", "unknown"),
                        toAgentId = obj.optString("toAgentId", "unknown"),
                        subject = obj.optString("subject", ""),
                        body = obj.optString("body", ""),
                        type = parsedType,
                        parentTaskId = obj.optString("parentTaskId", "").takeIf { it.isNotBlank() },
                        childTaskId = obj.optString("childTaskId", "").takeIf { it.isNotBlank() },
                        delegationDepth = obj.optInt("delegationDepth", 0),
                        timestampEpochMs = obj.optLong("timestampEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }.take(MAX_MESSAGES)
        if (restoredMessages.isNotEmpty()) {
            _messages.value = restoredMessages
        }

        val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
        for (i in 0 until minOf(tasksArr.length(), MAX_TASK_HISTORY)) {
            val obj = tasksArr.optJSONObject(i) ?: continue
            val taskId = obj.optString("taskId", "").takeIf { it.isNotBlank() } ?: continue
            val agentId = obj.optString("agentId", "").takeIf { it.isNotBlank() } ?: continue
            val rawState = obj.optString("state", AgentLifecycleState.IDLE.name)
            // After process restart, any RUNNING task is safely surfaced as PAUSED until explicitly resumed
            val restoredState = when (val parsed = AgentLifecycleState.entries.firstOrNull { it.name == rawState } ?: AgentLifecycleState.IDLE) {
                AgentLifecycleState.RUNNING -> AgentLifecycleState.PAUSED
                else -> parsed
            }
            activeTasks[taskId] = AgentTaskRecord(
                taskId = taskId,
                correlationId = obj.optString("correlationId", ""),
                agentId = agentId,
                projectId = obj.optString("projectId", "").takeIf { it.isNotBlank() },
                state = restoredState,
                parentTaskId = obj.optString("parentTaskId", "").takeIf { it.isNotBlank() },
                delegationDepth = obj.optInt("delegationDepth", 0),
                updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
            )
        }
        return restoredAgents.size
    }

    fun clearForTest() {
        synchronized(snapshotWriteLock) {
            scheduledPersistFuture?.cancel(false)
            scheduledPersistFuture = null
            snapshotScheduled.set(false)
            snapshotDirty.set(false)
            snapshotRetryAttempt = 0
            lastSnapshotError = null
            lastSnapshotPersistStatus = null
            lastSuccessfulSnapshotPersistAtMs = 0L
            snapshotRetryBackoffOverrideMs = null
            snapshotVersion.set(0L)
            lastPersistedVersion = 0L
            inFlightVersion = 0L
        }
        _agents.value = emptyMap()
        _messages.value = emptyList()
        handlers.clear()
        activeTasks.clear()
        userInitiatedTaskTokens.clear()
        UnifiedApprovalEngine.clearForTest()
        SharedToolRegistry.clearForTest()
        notifySnapshotHealthChanged()
    }
}
