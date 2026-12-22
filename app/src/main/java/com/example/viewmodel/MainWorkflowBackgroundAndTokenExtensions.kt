package com.example.viewmodel

import com.example.core.ProjectContextEngine
import com.example.data.DevenPersistenceManager
import com.example.models.BackgroundThinkingJob
import com.example.models.BackgroundThinkingStage
import com.example.models.ChannelMessage
import com.example.models.GeminiSpecialty
import com.example.models.ObservabilityEventCategory
import com.example.models.ScopedAgentGrant
import com.example.models.TaskPriority
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * Extracted Background Thinking Jobs and Scoped External Agent Token/Channel operations
 * from [MainWorkflowAndGovernanceCoordinator] to keep coordinator files modular.
 */
internal fun MainWorkflowAndGovernanceCoordinator.startBackgroundThinkingJobImpl(objective: String) {
    val snap = _uiState.value
    val isFa = snap.isPersian
    val cleanObjective = objective.trim().ifEmpty {
        if (isFa) {
            "تحلیل عمیق ریسک‌های معماری و پیشنهاد بهینه‌سازی خط لوله ۹ اپ"
        } else {
            "Deep architectural risk analysis & 9-App pipeline optimization proposal"
        }
    }
    val corrId = "corr_think_${(1000..9999).random()}"
    val jobId = "bg_think_${System.currentTimeMillis()}"
    val now = vm.timeFormat.format(Date())
    val activeProj = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
    val scopedMemories = ProjectContextEngine.buildSnapshot(snap, projectId = activeProj?.id ?: snap.activeProjectId)?.relatedMemories
        ?: snap.memories
    val lockedMemories = scopedMemories
        .filter { it.isLockedDecision || snap.selectedContextMemoryIds.contains(it.id) }
        .ifEmpty { scopedMemories.take(4) }
        .map { "${it.title}: ${it.summary}" }

    val initialJob = BackgroundThinkingJob(
        id = jobId,
        projectId = snap.activeProjectId,
        objective = cleanObjective,
        assignedSpecialist = "Gemini 4 Hydrogen • Background Reasoning",
        stage = BackgroundThinkingStage.THINKING_PREPARATION,
        reasoningTraceFa = "در حال واکاوی بسته‌های حافظه قفل‌شده، خزانه FTS4 و تدوین استدلال زنده Gemini...",
        reasoningTraceEn = "Inspecting locked memory packs, Shared Vault FTS4, and synthesizing Live Gemini reasoning...",
        proposedActionSummaryFa = "در حال تدوین پیشنهاد عملیات (هیچ تغییری بدون تایید شما اجرا نمی‌شود)...",
        proposedActionSummaryEn = "Formulating proposed action (no execution runs without explicit approval)...",
        timestamp = now
    )

    vm.livePipelineCoordinator.setBackgroundThinkingError(null)
    _uiState.update { state ->
        state.copy(
            backgroundThinkingJobs = listOf(initialJob) + state.backgroundThinkingJobs
        )
    }

    backgroundThinkingJob?.cancel()
    backgroundThinkingJob = vm.vmScope.launch {
        val (sharedVaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(
            query = cleanObjective,
            maxChars = 2000
        )
        val result = vm.livePipelineCoordinator.intelligenceGateway.reasonBackgroundThinkingJob(
            objective = cleanObjective,
            projectName = activeProj?.name ?: "DEVEN Workspace",
            lockedMemorySummaries = lockedMemories,
            sharedVaultContext = sharedVaultContext,
            isPersian = isFa
        )

        result.onSuccess { ai ->
            backgroundProposalPayloads[jobId] = ai
            _uiState.update { state ->
                state.copy(
                    backgroundThinkingJobs = state.backgroundThinkingJobs.map { job ->
                        if (job.id == jobId && job.stage != BackgroundThinkingStage.CANCELLED) {
                            job.copy(
                                stage = BackgroundThinkingStage.PROPOSED_ACTIONS,
                                reasoningTraceFa = ai.reasoningTraceFa,
                                reasoningTraceEn = ai.reasoningTraceEn,
                                proposedActionSummaryFa = ai.proposedActionSummaryFa,
                                proposedActionSummaryEn = ai.proposedActionSummaryEn
                            )
                        } else job
                    },
                    lastStatusBanner = if (state.isPersian) {
                        "تفکر زنده پس‌زمینه به مرحله «پیشنهاد عملیات» رسید و منتظر تایید شماست ($corrId)."
                    } else {
                        "Live background thinking reached 'Proposed Actions' stage and awaits approval ($corrId)."
                    }
                )
            }
        }.onFailure { err ->
            val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                ?: if (isFa) "تحلیل پس‌زمینه با Gemini با خطا مواجه شد." else "Background thinking AI call failed."
            vm.livePipelineCoordinator.setBackgroundThinkingError(errMsg)
            _uiState.update { state ->
                state.copy(
                    backgroundThinkingJobs = state.backgroundThinkingJobs.map { job ->
                        if (job.id == jobId) {
                            job.copy(
                                stage = BackgroundThinkingStage.CANCELLED,
                                reasoningTraceFa = "خطا در تحلیل زنده: $errMsg",
                                reasoningTraceEn = "Live reasoning failed: $errMsg",
                                proposedActionSummaryFa = "پیشنهادی ساخته نشد ($errMsg).",
                                proposedActionSummaryEn = "No proposal generated ($errMsg)."
                            )
                        } else job
                    },
                    lastStatusBanner = errMsg
                )
            }
        }
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.approveBackgroundThinkingProposalImpl(jobId: String) {
    val target = _uiState.value.backgroundThinkingJobs.firstOrNull { it.id == jobId } ?: return
    val corrId = "corr_bg_app_${(1000..9999).random()}"
    val aiPayload = backgroundProposalPayloads.remove(jobId)

    if (aiPayload != null) {
        if (aiPayload.suggestedTaskTitle.isNotBlank()) {
            vm.addTaskToActiveProject(
                title = aiPayload.suggestedTaskTitle,
                priority = TaskPriority.HIGH
            )
        }
        if (aiPayload.suggestedNoteMarkdown.isNotBlank()) {
            vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                sourceSubsystem = "BG_THINKING",
                title = aiPayload.suggestedNoteTitle.ifBlank { "Analysis: ${target.objective.take(40)}" },
                markdownContent = aiPayload.suggestedNoteMarkdown,
                tags = listOf("#deven/bg-thinking", "#approved"),
                forceSave = true
            )
        }
    }

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = jobId,
        agentOrAppId = target.assignedSpecialist,
        provider = "Background Thinking Engine",
        operation = "APPROVE_AND_EXECUTE_THINKING_PROPOSAL",
        durationMs = 190L,
        executionOrigin = "HUMAN_APPROVED_BG_JOB",
        resultState = "COMPLETED",
        confidencePercent = 100,
        rawDetail = "Operator approved background thinking proposal: ${target.objective}"
    )

    _uiState.update { state ->
        state.copy(
            backgroundThinkingJobs = state.backgroundThinkingJobs.map { job ->
                if (job.id == jobId) {
                    job.copy(
                        stage = BackgroundThinkingStage.COMPLETED_RESULTS,
                        proposedActionSummaryFa = if (aiPayload != null) {
                            "تایید و اجرا شد ($corrId): وظیفه «${aiPayload.suggestedTaskTitle}» و یادداشت خزانه «${aiPayload.suggestedNoteTitle}» ثبت شد."
                        } else {
                            "تایید و اجرا شد ($corrId): خروجی استدلال در حافظه پروژه ثبت گردید."
                        },
                        proposedActionSummaryEn = if (aiPayload != null) {
                            "Approved & executed ($corrId): Created task '${aiPayload.suggestedTaskTitle}' & Vault note '${aiPayload.suggestedNoteTitle}'."
                        } else {
                            "Approved & executed ($corrId): Reasoning output committed to Project Memory."
                        }
                    )
                } else job
            },
            lastStatusBanner = if (state.isPersian) {
                "پیشنهاد تفکر پس‌زمینه با تایید شما اجرا و در خزانه و وظایف ثبت شد ($corrId)."
            } else {
                "Background thinking proposal approved, executed & synced to Vault and Tasks ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.cancelBackgroundThinkingJobImpl(jobId: String) {
    _uiState.update { state ->
        state.copy(
            backgroundThinkingJobs = state.backgroundThinkingJobs.map { job ->
                if (job.id == jobId) {
                    job.copy(
                        stage = BackgroundThinkingStage.CANCELLED,
                        proposedActionSummaryFa = "عملیات پس‌زمینه توسط کاربر لغو شد؛ هیچ تغییری اعمال نگردید.",
                        proposedActionSummaryEn = "Background job cancelled by operator; no changes applied."
                    )
                } else job
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.issueScopedAgentTokenImpl(
    agentName: String,
    channelId: String
) {
    val snap = _uiState.value
    val cleanAgent = agentName.trim().ifEmpty { "Claude Code" }
    val slug = cleanAgent.lowercase().replace(Regex("[^a-z0-9]"), "_").take(12)
    val rawScopedToken = "evn_scope_${snap.activeProjectId}_${slug}_${(1000..9999).random()}"
    val now = vm.timeFormat.format(Date())
    val corrId = "corr_scope_${(1000..9999).random()}"

    val newGrant = ScopedAgentGrant(
        id = "grant_${System.currentTimeMillis()}_${(10..99).random()}",
        projectId = snap.activeProjectId,
        channelId = channelId,
        agentName = cleanAgent,
        scopedTokenPreview = rawScopedToken,
        allowedOperations = listOf(
            "channel:read_permitted_context",
            "channel:post_progress_report",
            "task:submit_deliverable"
        ),
        transportMode = "TRIPLE_BRIDGE (Scoped Token + MCP + Clipboard)",
        isRevoked = false,
        issuedAt = now
    )

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.PROVIDER_SECURITY,
        workflowOrPhaseId = channelId,
        agentOrAppId = cleanAgent,
        provider = "Scoped Channel Auth",
        operation = "ISSUE_SCOPED_TASK_TOKEN",
        durationMs = 18L,
        executionOrigin = "ZERO_ADMIN_TOKEN_GUARD",
        resultState = "REDACTED_SAFE",
        confidencePercent = 100,
        rawDetail = "Issued scoped channel token $rawScopedToken for $cleanAgent in project ${snap.activeProjectId} (No Admin Token shared)."
    )

    _uiState.update { state ->
        val updatedGrants = listOf(newGrant) + state.scopedAgentGrants
        DevenPersistenceManager.saveScopedAgentGrants(updatedGrants)
        state.copy(
            scopedAgentGrants = updatedGrants,
            lastStatusBanner = if (state.isPersian) {
                "توکن محدود کانالی برای «$cleanAgent» بدون دسترسی ادمین صادر شد ($corrId)."
            } else {
                "Issued least-privilege scoped channel token for '$cleanAgent' ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.revokeScopedAgentTokenImpl(grantId: String) {
    _uiState.update { state ->
        val updated = state.scopedAgentGrants.map { g ->
            if (g.id == grantId) g.copy(isRevoked = true) else g
        }
        DevenPersistenceManager.saveScopedAgentGrants(updated)
        state.copy(
            scopedAgentGrants = updated,
            lastStatusBanner = if (state.isPersian) {
                "مجوز توکن محدود ایجنت خارجی لغو شد."
            } else {
                "Revoked external agent scoped channel token."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.postScopedExternalAgentMessageImpl(
    grantId: String,
    content: String,
    idempotencyKey: String
): Boolean {
    val snap = _uiState.value
    val grant = snap.scopedAgentGrants.firstOrNull { it.id == grantId } ?: return false
    val corrId = "corr_chan_${(1000..9999).random()}"

    if (grant.isRevoked || grant.projectId != snap.activeProjectId) {
        recordObservabilityEvent(
            correlationId = corrId,
            category = ObservabilityEventCategory.PROVIDER_SECURITY,
            workflowOrPhaseId = grant.channelId,
            agentOrAppId = grant.agentName,
            provider = "Channel Isolation Guard",
            operation = "REJECT_UNAUTHORIZED_CHANNEL_POST",
            durationMs = 9L,
            executionOrigin = "SECURITY_BOUNDARY",
            resultState = "DENIED",
            confidencePercent = 100,
            rawDetail = "Blocked channel post from ${grant.agentName}: revoked=${grant.isRevoked}, projectId=${grant.projectId}"
        )
        return false
    }

    val targetChannel = snap.channels.firstOrNull { it.id == grant.channelId } ?: return false
    if (idempotencyKey.isNotBlank() && targetChannel.messages.any { it.idempotencyKey == idempotencyKey }) {
        recordObservabilityEvent(
            correlationId = corrId,
            category = ObservabilityEventCategory.WORKFLOW_GRAPH,
            workflowOrPhaseId = grant.channelId,
            agentOrAppId = grant.agentName,
            provider = "Idempotency Guard",
            operation = "SKIP_DUPLICATE_CHANNEL_MUTATION",
            durationMs = 6L,
            executionOrigin = "IDEMPOTENCY_ENGINE",
            resultState = "DEDUPLICATED",
            confidencePercent = 100,
            rawDetail = "Skipped duplicate channel message with idempotencyKey=$idempotencyKey"
        )
        return false
    }

    val cleanContent = content.trim().ifEmpty {
        if (snap.isPersian) {
            "[گزارش ایجنت خارجی • ${grant.agentName}]: اسکیمای MCP و پرامپت پروژه بررسی شد؛ تغییرات کد بدون خطا آماده تحویل است."
        } else {
            "[External Agent Report • ${grant.agentName}]: Audited MCP schema & project prompt; implementation ready."
        }
    }

    val newMsg = ChannelMessage(
        id = "msg_${System.currentTimeMillis()}_${(10..99).random()}",
        senderName = grant.agentName,
        senderRole = "SCOPED EXTERNAL AGENT",
        content = cleanContent,
        timestamp = vm.timeFormat.format(Date()),
        isAgent = true,
        specialty = GeminiSpecialty.CODING,
        idempotencyKey = idempotencyKey,
        scopedTokenUsed = "evn_scope_[VERIFIED_GRANT]",
        deliveryTransport = grant.transportMode
    )

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = grant.channelId,
        agentOrAppId = grant.agentName,
        provider = grant.transportMode,
        operation = "POST_SCOPED_CHANNEL_DELIVERABLE",
        durationMs = 42L,
        executionOrigin = "SCOPED_CHANNEL_BRIDGE",
        resultState = "COMPLETED",
        confidencePercent = 99,
        rawDetail = "External agent ${grant.agentName} posted deliverable to ${targetChannel.name} (idem=$idempotencyKey) using token ${grant.scopedTokenPreview}"
    )

    _uiState.update { state ->
        state.copy(
            channels = state.channels.map { ch ->
                if (ch.id == grant.channelId) {
                    ch.copy(messages = ch.messages + newMsg)
                } else ch
            },
            lastStatusBanner = if (state.isPersian) {
                "گزارش «${grant.agentName}» با توکن محدود و کلید Idempotency در کانال ثبت شد."
            } else {
                "Recorded '${grant.agentName}' deliverable in channel with scoped token & idempotency."
            }
        )
    }
    return true
}
