package com.example.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    val timestampEpochMs: Long = System.currentTimeMillis()
)

/**
 * Lightweight, thread-safe, bounded event stream providing a single observability spine
 * across Projects, Context Engine, MCP Gateway, Workflows, and Diagnostics.
 */
object DevenSystemEventBus {

    const val DEFAULT_MAX_EVENTS = 150

    private val _events = MutableStateFlow<List<DevenSystemEvent>>(emptyList())
    val events: StateFlow<List<DevenSystemEvent>> = _events.asStateFlow()

    fun emit(
        type: DevenSystemEventType,
        source: String,
        messageFa: String,
        messageEn: String,
        severity: DevenEventSeverity = DevenEventSeverity.INFO,
        projectId: String? = null,
        maxEvents: Int = DEFAULT_MAX_EVENTS
    ): DevenSystemEvent {
        val event = DevenSystemEvent(
            type = type,
            severity = severity,
            projectId = projectId,
            source = source,
            messageFa = messageFa,
            messageEn = messageEn
        )
        _events.update { current ->
            (listOf(event) + current).take(maxEvents.coerceAtLeast(1))
        }
        return event
    }

    fun eventsForProject(projectId: String): List<DevenSystemEvent> {
        return _events.value.filter { it.projectId == projectId }
    }

    fun clear() {
        _events.value = emptyList()
    }
}
