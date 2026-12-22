package com.example.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DevenSystemEventType(val labelFa: String, val labelEn: String) {
    PROJECT_CREATED("ایجاد پروژه", "Project Created"),
    PROJECT_SELECTED("انتخاب پروژه فعال", "Project Selected"),
    TASK_COMPLETED("تکمیل وظیفه", "Task Completed"),
    TASK_REOPENED("بازگشایی وظیفه", "Task Reopened"),
    AGENT_STARTED("شروع ایجنت", "Agent Started"),
    AGENT_COMPLETED("اتمام ایجنت", "Agent Completed"),
    MCP_TOOL_INVOKED("اجرای ابزار MCP", "MCP Tool Invoked"),
    MCP_FAILED("خطای ارتباط MCP", "MCP Failed"),
    CAPTURE_VERIFIED("دریافت واقعی تأیید شد", "Capture Verified"),
    APPROVAL_REQUIRED("نیازمند تأیید کاربر", "Approval Required"),
    WORKFLOW_FAILED("خطای گردش کار", "Workflow Failed"),
    SYNC_FAILED("خطای همگام‌سازی", "Sync Failed"),
    CONTEXT_SCOPED("بازسازی زمینه پروژه", "Context Scoped")
}

enum class DevenEventSeverity {
    INFO,
    WARNING,
    ERROR
}

@Immutable
data class DevenSystemEvent(
    val id: String = "evt_${UUID.randomUUID().toString().take(8)}",
    val type: DevenSystemEventType,
    val severity: DevenEventSeverity = DevenEventSeverity.INFO,
    val projectId: String? = null,
    val source: String,
    val messageFa: String,
    val messageEn: String,
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val correlationId: String? = null,
    val parentEventId: String? = null,
    val taskId: String? = null,
    val agentId: String? = null
)

/**
 * Thread-safe, bounded event stream providing a single observability spine with
 * optional trace correlation metadata and bounded JSON persistence hooks across
 * Projects, Context Engine, MCP Gateway, Workflows, and Diagnostics.
 */
object DevenSystemEventBus {

    const val DEFAULT_MAX_EVENTS = 150

    private val _events = MutableStateFlow<List<DevenSystemEvent>>(emptyList())
    val events: StateFlow<List<DevenSystemEvent>> = _events.asStateFlow()

    @Volatile
    private var persistenceSink: ((String) -> Unit)? = null

    fun attachPersistenceSink(sink: ((String) -> Unit)?) {
        persistenceSink = sink
    }

    fun emit(
        type: DevenSystemEventType,
        source: String,
        messageFa: String,
        messageEn: String,
        severity: DevenEventSeverity = DevenEventSeverity.INFO,
        projectId: String? = null,
        maxEvents: Int = DEFAULT_MAX_EVENTS,
        correlationId: String? = null,
        parentEventId: String? = null,
        taskId: String? = null,
        agentId: String? = null
    ): DevenSystemEvent {
        val event = DevenSystemEvent(
            type = type,
            severity = severity,
            projectId = projectId,
            source = source,
            messageFa = messageFa,
            messageEn = messageEn,
            correlationId = correlationId?.takeIf { it.isNotBlank() },
            parentEventId = parentEventId?.takeIf { it.isNotBlank() },
            taskId = taskId?.takeIf { it.isNotBlank() },
            agentId = agentId?.takeIf { it.isNotBlank() }
        )
        _events.update { current ->
            (listOf(event) + current).take(maxEvents.coerceAtLeast(1))
        }
        persistenceSink?.invoke(exportToJson(maxEvents = maxEvents.coerceAtLeast(1)))
        return event
    }

    fun eventsForProject(projectId: String): List<DevenSystemEvent> {
        return _events.value.filter { it.projectId == projectId }
    }

    fun eventsForCorrelation(correlationId: String): List<DevenSystemEvent> {
        if (correlationId.isBlank()) return emptyList()
        return _events.value.filter { it.correlationId == correlationId }
    }

    fun exportToJson(maxEvents: Int = DEFAULT_MAX_EVENTS): String {
        val arr = JSONArray()
        _events.value.take(maxEvents.coerceAtLeast(1)).forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("type", e.type.name)
                    put("severity", e.severity.name)
                    if (e.projectId != null) put("projectId", e.projectId)
                    put("source", e.source)
                    put("messageFa", e.messageFa)
                    put("messageEn", e.messageEn)
                    put("timestampEpochMs", e.timestampEpochMs)
                    if (e.correlationId != null) put("correlationId", e.correlationId)
                    if (e.parentEventId != null) put("parentEventId", e.parentEventId)
                    if (e.taskId != null) put("taskId", e.taskId)
                    if (e.agentId != null) put("agentId", e.agentId)
                }
            )
        }
        return arr.toString()
    }

    fun importFromJson(rawJson: String, maxEvents: Int = DEFAULT_MAX_EVENTS): Int {
        if (rawJson.isBlank()) return 0
        val parsed = runCatching { JSONArray(rawJson) }.getOrNull() ?: return 0
        val restored = buildList {
            for (i in 0 until parsed.length()) {
                val obj = parsed.optJSONObject(i) ?: continue
                val typeName = obj.optString("type", "")
                val type = DevenSystemEventType.entries.firstOrNull { it.name == typeName } ?: continue
                val sevName = obj.optString("severity", DevenEventSeverity.INFO.name)
                val sev = DevenEventSeverity.entries.firstOrNull { it.name == sevName } ?: DevenEventSeverity.INFO
                add(
                    DevenSystemEvent(
                        id = obj.optString("id", "evt_restored_$i"),
                        type = type,
                        severity = sev,
                        projectId = obj.optString("projectId", "").takeIf { it.isNotBlank() },
                        source = obj.optString("source", "Restored"),
                        messageFa = obj.optString("messageFa", ""),
                        messageEn = obj.optString("messageEn", ""),
                        timestampEpochMs = obj.optLong("timestampEpochMs", System.currentTimeMillis()),
                        correlationId = obj.optString("correlationId", "").takeIf { it.isNotBlank() },
                        parentEventId = obj.optString("parentEventId", "").takeIf { it.isNotBlank() },
                        taskId = obj.optString("taskId", "").takeIf { it.isNotBlank() },
                        agentId = obj.optString("agentId", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        }.take(maxEvents.coerceAtLeast(1))
        _events.value = restored
        return restored.size
    }

    fun clear() {
        _events.value = emptyList()
    }
}
