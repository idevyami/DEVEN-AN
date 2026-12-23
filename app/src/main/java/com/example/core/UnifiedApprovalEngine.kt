package com.example.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

enum class UnifiedApprovalStatus {
    PENDING,
    APPROVED_ONCE,
    REJECTED,
    EXPIRED
}

@Immutable
data class UnifiedApprovalTicket(
    val approvalId: String = "apr_${UUID.randomUUID().toString().take(8)}",
    val correlationId: String,
    val agentId: String,
    val sessionId: String,
    val stepId: String,
    val projectId: String? = null,
    val summaryFa: String,
    val summaryEn: String,
    val reasonFa: String,
    val reasonEn: String,
    val status: UnifiedApprovalStatus = UnifiedApprovalStatus.PENDING,
    val createdAtMs: Long = System.currentTimeMillis(),
    val resolvedAtMs: Long? = null
)

/**
 * Single session- and step-bound approval coordinator shared across Artemis, Workflow,
 * SharedToolRegistry, and UnifiedAgentRuntime. Rejects stale, duplicate, or cross-session
 * approval decisions deterministically.
 */
object UnifiedApprovalEngine {

    private const val MAX_HISTORY = 150

    private val _tickets = MutableStateFlow<List<UnifiedApprovalTicket>>(emptyList())
    val tickets: StateFlow<List<UnifiedApprovalTicket>> = _tickets.asStateFlow()

    fun openTicket(
        correlationId: String,
        agentId: String,
        sessionId: String,
        stepId: String,
        projectId: String? = null,
        summaryFa: String,
        summaryEn: String,
        reasonFa: String,
        reasonEn: String
    ): UnifiedApprovalTicket {
        val ticket = UnifiedApprovalTicket(
            correlationId = correlationId,
            agentId = agentId,
            sessionId = sessionId,
            stepId = stepId,
            projectId = projectId,
            summaryFa = summaryFa,
            summaryEn = summaryEn,
            reasonFa = reasonFa,
            reasonEn = reasonEn
        )
        _tickets.update { current -> (listOf(ticket) + current).take(MAX_HISTORY) }
        DevenSystemEventBus.emit(
            type = DevenSystemEventType.APPROVAL_REQUIRED,
            source = "UnifiedApprovalEngine",
            projectId = projectId,
            messageFa = "درخواست تأیید (${ticket.approvalId}): ${summaryFa.take(80)}",
            messageEn = "Approval ticket (${ticket.approvalId}): ${summaryEn.take(80)}",
            severity = DevenEventSeverity.WARNING,
            correlationId = correlationId,
            taskId = stepId,
            agentId = agentId
        )
        return ticket
    }

    fun pendingTickets(): List<UnifiedApprovalTicket> =
        _tickets.value.filter { it.status == UnifiedApprovalStatus.PENDING }

    fun resolveTicket(
        approvalId: String,
        decision: UnifiedApprovalStatus,
        expectedSessionId: String? = null,
        expectedStepId: String? = null
    ): UnifiedApprovalTicket? {
        if (decision == UnifiedApprovalStatus.PENDING) return null
        var resolvedTicket: UnifiedApprovalTicket? = null
        _tickets.update { current ->
            val target = current.firstOrNull { it.approvalId == approvalId } ?: return@update current
            // Reject duplicate, cross-session, or stale step resolutions
            if (target.status != UnifiedApprovalStatus.PENDING) return@update current
            if (expectedSessionId != null && target.sessionId != expectedSessionId) return@update current
            if (expectedStepId != null && target.stepId != expectedStepId) return@update current

            val updated = target.copy(
                status = decision,
                resolvedAtMs = System.currentTimeMillis()
            )
            resolvedTicket = updated
            current.map { if (it.approvalId == approvalId) updated else it }
        }
        return resolvedTicket
    }

    fun expireSessionTickets(sessionId: String): Int {
        var expiredCount = 0
        val now = System.currentTimeMillis()
        _tickets.update { current ->
            current.map { ticket ->
                if (ticket.sessionId == sessionId && ticket.status == UnifiedApprovalStatus.PENDING) {
                    expiredCount++
                    ticket.copy(status = UnifiedApprovalStatus.EXPIRED, resolvedAtMs = now)
                } else {
                    ticket
                }
            }
        }
        return expiredCount
    }

    fun clearForTest() {
        _tickets.value = emptyList()
    }
}
