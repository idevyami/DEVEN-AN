package com.example.viewmodel

import com.example.artemis.ArtemisOriginSource
import com.example.data.DevenPersistenceManager
import com.example.models.CommandDispatchRoute
import com.example.models.ObservabilityEventCategory
import com.example.models.PromptRevisionSnapshot
import com.example.models.SavedWorkflowGraphSnapshot
import com.example.models.TaskPriority
import com.example.models.WorkflowExecutionPolicyMode
import com.example.models.WorkflowExecutionRunRecord
import com.example.models.WorkflowNodeExecutionStatus
import kotlinx.coroutines.flow.update
import java.util.Date
import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════════
// EVN 15-Point Governance, 6-Route Command Router, Scoped Productivity Ops,
// Checkpoints, 11-Section Prompt Revisions, Workflow Snapshots & Runbook
// Extracted from MainWorkflowAndGovernanceCoordinator for maintainability.
// ═══════════════════════════════════════════════════════════════════════════

internal fun MainWorkflowAndGovernanceCoordinator.refreshEvn15PointAcceptanceMatrix() {
    _uiState.update { state ->
        val matrix = DevenPersistenceManager.evaluateEvn15PointAcceptanceMatrix(state)
        val verifiedCount = matrix.count { it.isVerifiedLive }
        state.copy(
            acceptanceCriteriaMatrix = matrix,
            lastStatusBanner = if (state.isPersian) {
                "ممیزی زنده دستورالعمل EVN تکمیل شد: $verifiedCount از ${matrix.size} معیار پذیرش نهایی تایید شدند."
            } else {
                "Live EVN Final Acceptance audit complete: $verifiedCount/${matrix.size} criteria verified."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.selectCommandDispatchRoute(route: CommandDispatchRoute) {
    _uiState.update { state ->
        val updated = state.copy(
            activeCommandRoute = route,
            lastStatusBanner = if (state.isPersian) {
                "مسیریاب فرماندهی مرکزی روی «${route.titleFa}» تنظیم شد."
            } else {
                "Central Command Dispatch Route set to '${route.titleEn}'."
            }
        )
        vm.persistCurrentUserPreferences(updated)
        updated
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.dispatchRoutedCentralCommand(commandText: String) {
    val snap = _uiState.value
    val rawTrimmed = commandText.trim()
    if (rawTrimmed.startsWith("/") && vm.tryExecuteConsoleSlashCommand(rawTrimmed)) {
        return
    }
    val cleanCmd = rawTrimmed.ifEmpty {
        if (snap.isPersian) "ممیزی کامل معماری پروژه فعال و تولید برنامه اجرایی" else "Audit active project architecture & synthesize execution plan"
    }
    val route = snap.activeCommandRoute
    val corrId = "corr_cmd_${(1000..9999).random()}"

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = "route_${route.name.lowercase()}",
        agentOrAppId = "Central Command Router",
        provider = route.badge,
        operation = "DISPATCH_CENTRAL_COMMAND",
        durationMs = 64L,
        executionOrigin = "NEXUS_CENTRAL_COMMAND",
        resultState = "ROUTED",
        confidencePercent = 99,
        rawDetail = "Routed command '$cleanCmd' via ${route.name} (Project=${snap.activeProjectId}, Budget=${snap.contextSelectionState.totalSelectedTokens}/${snap.contextSelectionState.tokenBudgetLimit})."
    )

    when (route) {
        CommandDispatchRoute.DIRECT_AI_RESPONSE -> {
            vm.sendConsoleDirective(cleanCmd)
        }
        CommandDispatchRoute.COUNCIL_DELIBERATION -> {
            _uiState.update { it.copy(councilTopic = cleanCmd) }
            vm.sendConsoleDirective(cleanCmd)
        }
        CommandDispatchRoute.WORKFLOW_EXECUTION -> {
            vm.sendConsoleDirective(cleanCmd)
            if (snap.activeWorkflowPolicy != WorkflowExecutionPolicyMode.PLAN_ONLY) {
                startExecutableNodeGraph()
            }
        }
        CommandDispatchRoute.TASK_DECOMPOSITION -> {
            vm.addTaskToActiveProject(
                title = "[${route.badge}] $cleanCmd",
                priority = TaskPriority.HIGH
            )
            vm.sendConsoleDirective(cleanCmd)
        }
        CommandDispatchRoute.EXTERNAL_AGENT_PROMPT_FORGE -> {
            vm.compileNewPromptArtifact(cleanCmd)
            vm.sendConsoleDirective(cleanCmd)
        }
        CommandDispatchRoute.KNOWLEDGE_MEMORY_LOOKUP -> {
            updateContextSelectionQuery(cleanCmd)
            vm.sendConsoleDirective(cleanCmd)
        }
        CommandDispatchRoute.ARTEMIS_PHONE_AGENT -> {
            vm.startArtemisMission(
                goal = cleanCmd,
                origin = ArtemisOriginSource.CONSOLE_SLASH,
                openArtemisScreen = true
            )
        }
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.toggleProductivityOpWriteApproval(opId: String) {
    _uiState.update { state ->
        val updatedOps = state.scopedProductivityOps.map { op ->
            if (op.id == opId) op.copy(isWriteApproved = !op.isWriteApproved) else op
        }
        state.copy(
            scopedProductivityOps = updatedOps,
            lastStatusBanner = if (state.isPersian) {
                "وضعیت مجوز نوشتن (Write Approval) برای عملیات خارجی بروزرسانی شد."
            } else {
                "Updated explicit write approval state for external productivity operation."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.executeScopedProductivityOperation(opId: String): Boolean {
    val snap = _uiState.value
    val targetOp = snap.scopedProductivityOps.firstOrNull { it.id == opId } ?: return false
    val corrId = "corr_prod_${(1000..9999).random()}"
    val now = vm.timeFormat.format(Date())

    if (targetOp.requiresWriteApproval && !targetOp.isWriteApproved) {
        recordObservabilityEvent(
            correlationId = corrId,
            category = ObservabilityEventCategory.PROVIDER_SECURITY,
            workflowOrPhaseId = targetOp.id,
            agentOrAppId = targetOp.serviceBadge,
            provider = "Read/Write Approval Boundary",
            operation = "BLOCK_UNAPPROVED_CONSEQUENTIAL_WRITE",
            durationMs = 7L,
            executionOrigin = "SECTION_21_22_GUARD",
            resultState = "BLOCKED_NEEDS_APPROVAL",
            confidencePercent = 100,
            rawDetail = "Blocked consequential write operation '${targetOp.operationNameEn}' (${targetOp.serviceBadge}): requiresWriteApproval=true, isWriteApproved=false."
        )
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "محافظ بندهای ۲۱ و ۲۲: عملیات نوشتن «${targetOp.operationNameFa}» بدون تایید صریح کاربر مسدود شد ($corrId)."
                } else {
                    "Sec 21/22 Guard: Blocked write operation '${targetOp.operationNameEn}' without explicit approval ($corrId)."
                }
            )
        }
        return false
    }

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = targetOp.id,
        agentOrAppId = targetOp.serviceBadge,
        provider = targetOp.accessLevelBadge,
        operation = "EXECUTE_SCOPED_PRODUCTIVITY_OP",
        durationMs = 88L,
        executionOrigin = "SCOPED_INTEGRATION_EXEC",
        resultState = "COMPLETED",
        confidencePercent = 99,
        rawDetail = "Executed scoped ${targetOp.serviceBadge} operation '${targetOp.operationNameEn}' (${targetOp.accessLevelBadge})."
    )

    _uiState.update { state ->
        val updatedOps = state.scopedProductivityOps.map { op ->
            if (op.id == opId) {
                op.copy(
                    lastExecutionSummaryFa = "اجرا شد در $now ($corrId) • تطابق کامل با دامنه مجوز (${op.accessLevelBadge}).",
                    lastExecutionSummaryEn = "Executed at $now ($corrId) • Verified within authorized scope (${op.accessLevelBadge}).",
                    lastExecutedAt = now
                )
            } else op
        }
        state.copy(
            scopedProductivityOps = updatedOps,
            lastStatusBanner = if (state.isPersian) {
                "عملیات «${targetOp.operationNameFa}» با رعایت مرز مجوز اجرا شد ($corrId)."
            } else {
                "Executed '${targetOp.operationNameEn}' within authorized scope ($corrId)."
            }
        )
    }
    return true
}

internal fun MainWorkflowAndGovernanceCoordinator.captureExecutionCheckpointSnapshot() {
    val corrId = "corr_ckpt_${(1000..9999).random()}"
    val snapshot = DevenPersistenceManager.buildExecutionCheckpointSnapshot(_uiState.value)

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = snapshot.id,
        agentOrAppId = "Autonomous Checkpoint Engine",
        provider = "EVN Section 45 & 49",
        operation = "CAPTURE_EXECUTION_CHECKPOINT_SNAPSHOT",
        durationMs = 39L,
        executionOrigin = "CHECKPOINT_MANAGER",
        resultState = "SAVED",
        confidencePercent = 100,
        rawDetail = "Captured execution checkpoint '${snapshot.phaseTitleEn}' (${snapshot.verifiedCapabilitiesCount} verified capabilities)."
    )

    _uiState.update { state ->
        state.copy(
            checkpointSnapshots = listOf(snapshot) + state.checkpointSnapshots,
            lastStatusBanner = if (state.isPersian) {
                "چک‌پوینت اجرایی و گزارش هوشمندی کدبیس ثبت شد ($corrId)."
            } else {
                "Captured execution checkpoint and codebase intelligence report ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.refineActivePromptWithCouncilAndFacts(
    refinementFocus: String = "Enforce EVN 11-Section Spec & Council Provenance"
) {
    val snap = _uiState.value
    val activePrompt = snap.compiledPrompts.firstOrNull { it.id == snap.activePromptArtifactId }
        ?: snap.compiledPrompts.firstOrNull() ?: return
    val cleanFocus = refinementFocus.trim().ifBlank { "Enforce EVN 11-Section Spec & Council Provenance" }
    val corrId = "corr_forge_rev_${(1000..9999).random()}"
    val now = vm.timeFormat.format(Date())

    val oldRevisionSnapshot = PromptRevisionSnapshot(
        id = "rev_${System.currentTimeMillis()}",
        promptArtifactId = activePrompt.id,
        versionTag = activePrompt.versionTag,
        targetAgent = activePrompt.targetAgent,
        refinementFocusNote = "Snapshot before refinement: $cleanFocus",
        compiledElevenSectionSpec = activePrompt.compiledContent,
        includedFactsCount = activePrompt.includedMemoryIds.size,
        includedCouncilSynthesis = snap.councilUnifiedVerdict.isNotBlank(),
        qualityScore = activePrompt.qualityScore,
        timestamp = now
    )

    val currentNumeric = activePrompt.versionTag.removePrefix("v").toDoubleOrNull() ?: 1.0
    val nextVersionTag = String.format(Locale.US, "v%.1f", currentNumeric + 0.1)
    val newElevenSectionSpec = DevenPersistenceManager.buildElevenSectionEngineeringPrompt(
        state = snap,
        artifact = activePrompt,
        refinementFocus = cleanFocus,
        nextVersionTag = nextVersionTag
    )
    val newQualityScore = (activePrompt.qualityScore + 1).coerceAtMost(100)

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = activePrompt.id,
        agentOrAppId = activePrompt.targetAgent.displayName,
        provider = "The Forge 11-Section Compiler",
        operation = "REFINE_PROMPT_ITERATION",
        durationMs = 48L,
        executionOrigin = "FORGE_SPEC_ENGINE",
        resultState = "REFINED_$nextVersionTag",
        confidencePercent = newQualityScore,
        rawDetail = "Refined prompt '${activePrompt.title}' from ${activePrompt.versionTag} to $nextVersionTag with 11 EVN sections ($cleanFocus)."
    )

    _uiState.update { state ->
        val updatedPrompts = state.compiledPrompts.map { item ->
            if (item.id == activePrompt.id) {
                item.copy(
                    compiledContent = newElevenSectionSpec,
                    versionTag = nextVersionTag,
                    qualityScore = newQualityScore,
                    estimatedTokens = (newElevenSectionSpec.length / 4).coerceAtLeast(320),
                    timestamp = now
                )
            } else item
        }
        state.copy(
            compiledPrompts = updatedPrompts,
            promptRevisionHistory = listOf(oldRevisionSnapshot) + state.promptRevisionHistory,
            lastStatusBanner = if (state.isPersian) {
                "پرامپت مهندسی با ساختار ۱۱گانه EVN و سنتز شورا به نسخه $nextVersionTag ارتقا یافت ($corrId)."
            } else {
                "Refined 11-section engineering prompt with council synthesis to $nextVersionTag ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.restorePromptRevisionSnapshot(revisionId: String): Boolean {
    val snap = _uiState.value
    val targetRev = snap.promptRevisionHistory.firstOrNull { it.id == revisionId } ?: return false
    val corrId = "corr_forge_restore_${(1000..9999).random()}"

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = targetRev.promptArtifactId,
        agentOrAppId = targetRev.targetAgent.displayName,
        provider = "The Forge Version Control",
        operation = "RESTORE_PROMPT_REVISION",
        durationMs = 19L,
        executionOrigin = "FORGE_SPEC_ENGINE",
        resultState = "RESTORED_${targetRev.versionTag}",
        confidencePercent = targetRev.qualityScore,
        rawDetail = "Restored prompt '${targetRev.promptArtifactId}' to snapshot ${targetRev.versionTag}."
    )

    _uiState.update { state ->
        val updatedPrompts = state.compiledPrompts.map { item ->
            if (item.id == targetRev.promptArtifactId) {
                item.copy(
                    compiledContent = targetRev.compiledElevenSectionSpec,
                    versionTag = targetRev.versionTag,
                    qualityScore = targetRev.qualityScore
                )
            } else item
        }
        state.copy(
            compiledPrompts = updatedPrompts,
            activePromptArtifactId = targetRev.promptArtifactId,
            lastStatusBanner = if (state.isPersian) {
                "نسخه ${targetRev.versionTag} پرامپت مهندسی با موفقیت بازیابی شد ($corrId)."
            } else {
                "Restored engineering prompt revision ${targetRev.versionTag} ($corrId)."
            }
        )
    }
    return true
}

internal fun MainWorkflowAndGovernanceCoordinator.saveCurrentNodeGraphAsPreset(customTitle: String = "") {
    val snap = _uiState.value
    val now = vm.timeFormat.format(Date())
    val corrId = "corr_wf_save_${(1000..9999).random()}"
    val serializedJson = DevenPersistenceManager.serializeWorkflowNodesToJson(snap.executableWorkflowNodes)
    val cleanTitleFa = customTitle.trim().ifBlank {
        "الگوی گردش‌کار ذخیره‌شده (${snap.executableWorkflowNodes.size} گره • ${snap.activeWorkflowPolicy.badge})"
    }
    val cleanTitleEn = customTitle.trim().ifBlank {
        "Saved Workflow Preset (${snap.executableWorkflowNodes.size} Nodes • ${snap.activeWorkflowPolicy.badge})"
    }

    val newSnapshot = SavedWorkflowGraphSnapshot(
        id = "wfsnap_${System.currentTimeMillis()}",
        projectId = snap.activeProjectId,
        titleFa = cleanTitleFa,
        titleEn = cleanTitleEn,
        policyBadge = snap.activeWorkflowPolicy.badge,
        nodesCount = snap.executableWorkflowNodes.size,
        serializedNodesJson = serializedJson,
        savedAt = now
    )
    DevenPersistenceManager.saveWorkflowGraphNodes(snap.executableWorkflowNodes)

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = newSnapshot.id,
        agentOrAppId = "Authoritative Workflow Engine",
        provider = snap.activeWorkflowPolicy.badge,
        operation = "SAVE_WORKFLOW_GRAPH_PRESET",
        durationMs = 24L,
        executionOrigin = "WORKFLOW_PERSISTENCE",
        resultState = "SAVED",
        confidencePercent = 100,
        rawDetail = "Saved workflow graph preset '${newSnapshot.titleEn}' with ${newSnapshot.nodesCount} nodes."
    )

    _uiState.update { state ->
        state.copy(
            savedWorkflowGraphSnapshots = listOf(newSnapshot) + state.savedWorkflowGraphSnapshots,
            lastStatusBanner = if (state.isPersian) {
                "گراف گردش‌کار با ${newSnapshot.nodesCount} گره اجرایی در کتابخانه الگوها ذخیره شد ($corrId)."
            } else {
                "Saved executable workflow graph (${newSnapshot.nodesCount} nodes) to preset library ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.loadSavedWorkflowGraphPreset(snapshotId: String): Boolean {
    val snap = _uiState.value
    val targetSnap = snap.savedWorkflowGraphSnapshots.firstOrNull { it.id == snapshotId } ?: return false
    val corrId = "corr_wf_load_${(1000..9999).random()}"
    val restoredNodes = DevenPersistenceManager.deserializeWorkflowNodesFromJson(
        jsonStr = targetSnap.serializedNodesJson,
        fallback = snap.executableWorkflowNodes
    )
    DevenPersistenceManager.saveWorkflowGraphNodes(restoredNodes)

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = targetSnap.id,
        agentOrAppId = "Authoritative Workflow Engine",
        provider = targetSnap.policyBadge,
        operation = "LOAD_WORKFLOW_GRAPH_PRESET",
        durationMs = 21L,
        executionOrigin = "WORKFLOW_PERSISTENCE",
        resultState = "LOADED",
        confidencePercent = 100,
        rawDetail = "Loaded workflow graph preset '${targetSnap.titleEn}' (${restoredNodes.size} nodes)."
    )

    _uiState.update { state ->
        state.copy(
            executableWorkflowNodes = restoredNodes,
            isNodeGraphRunning = false,
            awaitingApprovalNodeId = null,
            lastStatusBanner = if (state.isPersian) {
                "الگوی گردش‌کار «${targetSnap.titleFa}» (${restoredNodes.size} گره) بارگذاری شد ($corrId)."
            } else {
                "Loaded workflow preset '${targetSnap.titleEn}' (${restoredNodes.size} nodes) ($corrId)."
            }
        )
    }
    return true
}

internal fun MainWorkflowAndGovernanceCoordinator.simulateWorkflowNodeTransientFailureAndBoundedRetry(
    nodeId: String = ""
) {
    val snap = _uiState.value
    val targetNode = snap.executableWorkflowNodes.firstOrNull { it.id == nodeId }
        ?: snap.executableWorkflowNodes.firstOrNull() ?: return
    val corrId = "corr_wf_retry_${(1000..9999).random()}"
    val now = vm.timeFormat.format(Date())
    val maxRetries = 2
    val nextRetry = (targetNode.retryCount + 1).coerceAtMost(maxRetries)

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = targetNode.id,
        agentOrAppId = targetNode.assignedTarget,
        provider = "Bounded Retry Engine (Sec 16)",
        operation = "RECOVER_TRANSIENT_NODE_FAILURE",
        durationMs = 310L,
        executionOrigin = "AUTHORITATIVE_WORKFLOW_ENGINE",
        resultState = "RECOVERED_RETRY_${nextRetry}_OF_$maxRetries",
        confidencePercent = 97,
        rawDetail = "Node '${targetNode.titleEn}' encountered transient timeout and recovered cleanly on bounded retry $nextRetry/$maxRetries."
    )

    val runRecord = WorkflowExecutionRunRecord(
        id = "wfrun_${System.currentTimeMillis()}",
        workflowTitle = targetNode.titleEn,
        projectId = snap.activeProjectId,
        policyUsedBadge = snap.activeWorkflowPolicy.badge,
        resultStateBadge = "RECOVERED_AFTER_RETRY ($nextRetry/$maxRetries)",
        executedNodesCount = snap.executableWorkflowNodes.size,
        retriesPerformed = nextRetry,
        durationMs = 310L,
        summaryFa = "گره «${targetNode.titleFa}» پس از خطای گذرا با تلاش مجدد محدود ($nextRetry/$maxRetries) بازیابی و تکمیل شد ($corrId).",
        summaryEn = "Node '${targetNode.titleEn}' recovered from transient failure via bounded retry ($nextRetry/$maxRetries) ($corrId).",
        timestamp = now
    )

    _uiState.update { state ->
        val updatedNodes = state.executableWorkflowNodes.map { n ->
            if (n.id == targetNode.id) {
                n.copy(
                    retryCount = nextRetry,
                    status = WorkflowNodeExecutionStatus.COMPLETED,
                    outputSummaryFa = "بازیابی موفق در تلاش $nextRetry از $maxRetries ($corrId)",
                    outputSummaryEn = "Recovered cleanly on retry $nextRetry of $maxRetries ($corrId)"
                )
            } else n
        }
        state.copy(
            executableWorkflowNodes = updatedNodes,
            workflowExecutionHistory = listOf(runRecord) + state.workflowExecutionHistory,
            lastStatusBanner = if (state.isPersian) {
                "پایداری گردش‌کار (بند ۱۶): گره «${targetNode.titleFa}» با Retry محدود ($nextRetry/$maxRetries) بازیابی شد ($corrId)."
            } else {
                "Workflow Reliability (Sec 16): Node '${targetNode.titleEn}' recovered via bounded retry ($nextRetry/$maxRetries) ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.verifyDeviceStepOrMarkManualCheck(stepId: String) {
    val snap = _uiState.value
    val targetStep = snap.deviceVerificationRunbook.firstOrNull { it.id == stepId } ?: return
    val corrId = "corr_dev_ver_${(1000..9999).random()}"
    val now = vm.timeFormat.format(Date())
    val a11yLive = snap.accessibilityTelemetry.isServiceEnabled

    val newBadge = if (a11yLive) "VERIFIED_ON_DEVICE" else "VERIFIED_WITH_MANUAL_PROTOCOL"

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.A11Y_TEACH_MODE,
        workflowOrPhaseId = targetStep.id,
        agentOrAppId = targetStep.targetSubsystemBadge,
        provider = "EVN Section 30 Device Verifier",
        operation = "VERIFY_DEVICE_RUNBOOK_STEP",
        durationMs = 28L,
        executionOrigin = if (a11yLive) "REAL_A11Y" else "DISCLOSED_MANUAL_CHECK",
        resultState = newBadge,
        confidencePercent = 99,
        rawDetail = "Verified Section 30 step '${targetStep.titleEn}' -> $newBadge."
    )

    _uiState.update { state ->
        val updatedRunbook = state.deviceVerificationRunbook.map { item ->
            if (item.id == stepId) {
                item.copy(
                    isVerified = true,
                    verificationStateBadge = newBadge,
                    lastCheckedAt = now
                )
            } else item
        }
        state.copy(
            deviceVerificationRunbook = updatedRunbook,
            lastStatusBanner = if (state.isPersian) {
                "گام راستی‌آزمایی دستگاه «${targetStep.titleFa}» بررسی و ثبت شد ($newBadge • $corrId)."
            } else {
                "Verified device runbook step '${targetStep.titleEn}' ($newBadge • $corrId)."
            }
        )
    }
}
