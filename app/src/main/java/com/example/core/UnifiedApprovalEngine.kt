package com.example.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest
import java.util.UUID

enum class UnifiedApprovalStatus {
    PENDING,
    APPROVED_ONCE,
    CONSUMED,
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
    val ttlMs: Long = UnifiedApprovalEngine.DEFAULT_TTL_MS,
    val expiresAtMs: Long = createdAtMs + ttlMs,
    val operationFingerprint: String? = null,
    val resolvedAtMs: Long? = null
)

/**
 * Single session-, agent-, step-, TTL-, and operation-bound approval coordinator shared across
 * Artemis, Workflow, SharedToolRegistry, and UnifiedAgentRuntime. Rejects stale, expired,
 * duplicate, already-consumed, cross-agent, cross-session, or argument-tampered approval
 * decisions deterministically.
 */
object UnifiedApprovalEngine {

    const val DEFAULT_TTL_MS = 5 * 60_000L
    private const val MAX_HISTORY = 150

    private val _tickets = MutableStateFlow<List<UnifiedApprovalTicket>>(emptyList())
    val tickets: StateFlow<List<UnifiedApprovalTicket>> = _tickets.asStateFlow()

    fun computeOperationFingerprint(operation: String, arguments: String): String {
        val normalized = "${operation.trim()}|${arguments.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    fun openTicket(
        correlationId: String,
        agentId: String,
        sessionId: String,
        stepId: String,
        projectId: String? = null,
        summaryFa: String,
        summaryEn: String,
        reasonFa: String,
        reasonEn: String,
        ttlMs: Long = DEFAULT_TTL_MS,
        operationFingerprint: String? = null,
        createdAtMs: Long = System.currentTimeMillis()
    ): UnifiedApprovalTicket {
        val safeTtlMs = ttlMs.coerceAtLeast(1L)
        val ticket = UnifiedApprovalTicket(
            correlationId = correlationId,
            agentId = agentId,
            sessionId = sessionId,
            stepId = stepId,
            projectId = projectId,
            summaryFa = summaryFa,
            summaryEn = summaryEn,
            reasonFa = reasonFa,
            reasonEn = reasonEn,
            createdAtMs = createdAtMs,
            ttlMs = safeTtlMs,
            expiresAtMs = createdAtMs + safeTtlMs,
            operationFingerprint = operationFingerprint?.takeIf { it.isNotBlank() }
        )
        _tickets.update { current ->
            val keepOld = minOf(current.size, MAX_HISTORY - 1)
            ArrayList<UnifiedApprovalTicket>(keepOld + 1).apply {
                add(ticket)
                for (i in 0 until keepOld) add(current[i])
            }
        }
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

    fun pendingTickets(nowMs: Long = System.currentTimeMillis()): List<UnifiedApprovalTicket> =
        _tickets.value.filter { it.status == UnifiedApprovalStatus.PENDING && nowMs <= it.expiresAtMs }

    fun resolveTicket(
        approvalId: String,
        decision: UnifiedApprovalStatus,
        expectedAgentId: String? = null,
        expectedSessionId: String? = null,
        expectedStepId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): UnifiedApprovalTicket? {
        if (decision == UnifiedApprovalStatus.PENDING || decision == UnifiedApprovalStatus.CONSUMED) return null
        var resolvedTicket: UnifiedApprovalTicket? = null
        _tickets.update { current ->
            val target = current.firstOrNull { it.approvalId == approvalId } ?: return@update current
            // Reject duplicate, cross-agent, cross-session, or stale step resolutions
            if (target.status != UnifiedApprovalStatus.PENDING) return@update current
            if (nowMs > target.expiresAtMs) {
                val expired = target.copy(status = UnifiedApprovalStatus.EXPIRED, resolvedAtMs = nowMs)
                return@update current.map { if (it.approvalId == approvalId) expired else it }
            }
            if (expectedAgentId != null && target.agentId != expectedAgentId) return@update current
            if (expectedSessionId != null && target.sessionId != expectedSessionId) return@update current
            if (expectedStepId != null && target.stepId != expectedStepId) return@update current

            val updated = target.copy(
                status = decision,
                resolvedAtMs = nowMs
            )
            resolvedTicket = updated
            current.map { if (it.approvalId == approvalId) updated else it }
        }
        return resolvedTicket
    }

    /**
     * Atomically verifies and consumes a single-use APPROVED_ONCE ticket bound to
     * exact [expectedAgentId], [expectedSessionId], [expectedStepId], optional
     * [expectedOperationFingerprint], and non-expired TTL.
     * Returns null if missing, unapproved, expired, rejected, already consumed, or mismatched.
     */
    fun consumeApprovedTicket(
        approvalId: String,
        expectedAgentId: String,
        expectedSessionId: String,
        expectedStepId: String,
        expectedOperationFingerprint: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): UnifiedApprovalTicket? {
        if (approvalId.isBlank()) return null
        var consumedTicket: UnifiedApprovalTicket? = null
        _tickets.update { current ->
            val target = current.firstOrNull { it.approvalId == approvalId } ?: return@update current
            if (target.status != UnifiedApprovalStatus.APPROVED_ONCE) return@update current
            if (nowMs > target.expiresAtMs) {
                val expired = target.copy(status = UnifiedApprovalStatus.EXPIRED, resolvedAtMs = nowMs)
                return@update current.map { if (it.approvalId == approvalId) expired else it }
            }
            if (target.agentId != expectedAgentId) return@update current
            if (target.sessionId != expectedSessionId) return@update current
            if (target.stepId != expectedStepId) return@update current
            if (target.operationFingerprint != null && target.operationFingerprint != expectedOperationFingerprint) {
                return@update current
            }

            val updated = target.copy(
                status = UnifiedApprovalStatus.CONSUMED,
                resolvedAtMs = nowMs
            )
            consumedTicket = updated
            current.map { if (it.approvalId == approvalId) updated else it }
        }
        return consumedTicket
    }

    fun expireSessionTickets(
        sessionId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        var expiredCount = 0
        _tickets.update { current ->
            current.map { ticket ->
                val isExpirable = ticket.status == UnifiedApprovalStatus.PENDING ||
                    ticket.status == UnifiedApprovalStatus.APPROVED_ONCE
                if (ticket.sessionId == sessionId && isExpirable) {
                    expiredCount++
                    ticket.copy(status = UnifiedApprovalStatus.EXPIRED, resolvedAtMs = nowMs)
                } else {
                    ticket
                }
            }
        }
        return expiredCount
    }

    fun expireStaleTickets(nowMs: Long = System.currentTimeMillis()): Int {
        var expiredCount = 0
        _tickets.update { current ->
            current.map { ticket ->
                val isExpirable = ticket.status == UnifiedApprovalStatus.PENDING ||
                    ticket.status == UnifiedApprovalStatus.APPROVED_ONCE
                if (isExpirable && nowMs > ticket.expiresAtMs) {
                    expiredCount++
                    ticket.copy(status = UnifiedApprovalStatus.EXPIRED, resolvedAtMs = nowMs)
                } else {
                    ticket
                }
            }
        }
        return expiredCount
    }

    fun expireTicket(
        approvalId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (approvalId.isBlank()) return false
        var expired = false
        _tickets.update { current ->
            current.map { ticket ->
                val isExpirable = ticket.status == UnifiedApprovalStatus.PENDING ||
                    ticket.status == UnifiedApprovalStatus.APPROVED_ONCE
                if (ticket.approvalId == approvalId && isExpirable) {
                    expired = true
                    ticket.copy(status = UnifiedApprovalStatus.EXPIRED, resolvedAtMs = nowMs)
                } else {
                    ticket
                }
            }
        }
        return expired
    }

    fun clearForTest() {
        _tickets.value = emptyList()
    }
}
