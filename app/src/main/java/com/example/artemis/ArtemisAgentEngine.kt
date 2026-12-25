package com.example.artemis

import android.content.Context
import com.example.core.AgentLifecycleState
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.UnifiedAgentRuntime
import com.example.core.UnifiedApprovalEngine
import com.example.core.UnifiedApprovalStatus
import com.example.data.DevenPersistenceManager
import com.example.skills.RecordedSkill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.example.models.DevenDateFormats
import java.util.Date

/**
 * Unified Autonomous OS-Control Agent Engine (Artemis).
 * Executes the Perceive -> Reason -> Guardrail -> Act -> Verify ReAct loop with:
 * - Hybrid Accessibility UI tree + live downscaled screenshot perception
 * - Structured JSON planning via Gemini 4 (with automatic failover; injectable for deterministic testing)
 * - Dual-layer risk classification that pauses ONLY on sensitive actions
 * - Pause / Resume / Emergency Stop controls + anti-loop stuck detection
 * - Automatic or 1-tap promotion of successful missions into reusable RecordedSkill entries
 */
class ArtemisAgentEngine(
    private val scope: CoroutineScope,
    private val plannerProvider: () -> ArtemisActionPlanner,
    private val deviceControllerProvider: () -> ArtemisDeviceController,
    private val isPersianProvider: () -> Boolean,
    private val contextProvider: () -> Context? = { null },
    private val onAutoPromoteSkill: (RecordedSkill) -> Unit = {},
    private val onStatusBanner: (String) -> Unit = {},
    private val postActionDelayMsProvider: () -> Long = { 850L },
    private val projectIdProvider: () -> String? = { null }
) {
    private val timeFormat = DevenDateFormats.time

    private val _state = MutableStateFlow(
        ArtemisSessionState(
            accessibilityConnected = runCatching { deviceControllerProvider().isAccessibilityConnected() }.getOrDefault(false),
            hybridVisionAvailable = runCatching { deviceControllerProvider().supportsVisualScreenshot() }.getOrDefault(true)
        )
    )
    val state: StateFlow<ArtemisSessionState> = _state.asStateFlow()

    private val isPausedFlow = MutableStateFlow(false)
    private var activeJob: Job? = null
    private var pendingApprovalDeferred: CompletableDeferred<ArtemisApprovalDecision>? = null
    private var activeApprovalTicketId: String? = null
    private var lastRejectionFeedback: String = ""

    init {
        ArtemisNotificationBridge.activeEngineRef = this
    }

    fun refreshAccessibilityStatus() {
        val controller = deviceControllerProvider()
        _state.update {
            it.copy(
                accessibilityConnected = controller.isAccessibilityConnected(),
                hybridVisionAvailable = controller.supportsVisualScreenshot()
            )
        }
    }

    fun setAutoSaveAsSkill(enabled: Boolean) {
        _state.update { it.copy(autoSaveAsSkill = enabled) }
    }

    fun incrementUnifiedDispatchCount() {
        _state.update { it.copy(unifiedDispatchCount = it.unifiedDispatchCount + 1) }
    }

    fun startMission(
        goal: String,
        origin: ArtemisOriginSource = ArtemisOriginSource.ARTEMIS_SCREEN,
        maxSteps: Int = ArtemisSessionState.DEFAULT_MAX_STEPS,
        initialHint: String = "",
        onMissionFinished: ((ArtemisSessionState) -> Unit)? = null
    ) {
        val cleanGoal = goal.trim()
        val isFa = isPersianProvider()
        if (cleanGoal.isBlank()) {
            onStatusBanner(
                if (isFa) "لطفاً هدف مأموریت آرتمیس را وارد کنید." else "Please enter a mission goal for Artemis."
            )
            return
        }

        val controller = deviceControllerProvider()
        val a11yReady = controller.isAccessibilityConnected()
        if (!a11yReady) {
            val errMsg = if (isFa) {
                "سرویس دسترسی‌پذیری (Accessibility) فعال نیست. برای کنترل زنده گوشی، ابتدا سرویس DEVEN را در تنظیمات دسترسی‌پذیری اندروید فعال کنید."
            } else {
                "Android Accessibility Service is disabled. Enable the DEVEN Accessibility Service in Android Settings to let Artemis control your phone."
            }
            _state.update {
                it.copy(
                    goal = cleanGoal,
                    origin = origin,
                    phase = ArtemisSessionPhase.ERROR,
                    accessibilityConnected = false,
                    hybridVisionAvailable = controller.supportsVisualScreenshot(),
                    pendingApproval = null,
                    errorMessage = errMsg
                )
            }
            onStatusBanner(errMsg)
            return
        }

        // Cancel any previous run cleanly
        activeJob?.cancel()
        pendingApprovalDeferred?.cancel()
        pendingApprovalDeferred = null
        isPausedFlow.value = false
        lastRejectionFeedback = ""

        val previousSessionId = _state.value.sessionId
        if (previousSessionId.isNotBlank()) {
            UnifiedApprovalEngine.expireSessionTickets(previousSessionId)
        }
        activeApprovalTicketId = null

        val sessionId = "artemis_${System.currentTimeMillis()}"
        val activeProjectId = projectIdProvider()
        val startedStamp = timeFormat.format(Date())
        val boundedMaxSteps = maxSteps.coerceIn(1, 25)

        _state.update {
            it.copy(
                sessionId = sessionId,
                goal = cleanGoal,
                origin = origin,
                phase = ArtemisSessionPhase.PERCEIVING,
                currentStep = 0,
                maxSteps = boundedMaxSteps,
                accessibilityConnected = true,
                hybridVisionAvailable = controller.supportsVisualScreenshot(),
                pendingApproval = null,
                steps = emptyList(),
                finalOutput = "",
                errorMessage = null,
                savedSkillId = null,
                savedSkillTitle = null,
                unifiedDispatchCount = it.unifiedDispatchCount + 1,
                startedAt = startedStamp,
                completedAt = ""
            )
        }
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "artemis",
            nextState = AgentLifecycleState.RUNNING,
            projectId = activeProjectId,
            correlationId = sessionId
        )

        val planner = plannerProvider()
        val ctx = contextProvider()
        var currentHint = initialHint
        var lastSignature = ""
        var repeatedSignatureCount = 0

        activeJob = scope.launch {
            try {
                for (stepNum in 1..boundedMaxSteps) {
                    if (!isActive) break
                    waitIfPaused()

                    val stepStartMs = System.currentTimeMillis()
                    val faNow = isPersianProvider()

                    // 1. PERCEIVE
                    _state.update {
                        it.copy(
                            phase = ArtemisSessionPhase.PERCEIVING,
                            currentStep = stepNum,
                            errorMessage = null
                        )
                    }
                    ArtemisNotificationBridge.showLiveProgressNotification(
                        context = ctx,
                        goal = cleanGoal,
                        stepNumber = stepNum,
                        maxSteps = boundedMaxSteps,
                        statusText = if (faNow) "در حال درک صفحه و المان‌ها..." else "Perceiving active screen...",
                        isPersian = faNow
                    )

                    val observation = controller.observeCurrentScreen(includeScreenshot = true)
                    val signature = observation.structuralSignature()
                    if (signature.isNotBlank() && signature == lastSignature) {
                        repeatedSignatureCount++
                    } else {
                        lastSignature = signature
                        repeatedSignatureCount = 0
                    }

                    if (repeatedSignatureCount >= 3) {
                        val loopHint = "WARNING: The screen did not change for 3 consecutive steps. Try a different strategy (scroll, press back, launch the target app explicitly, or FINISH/FAIL honestly)."
                        currentHint = listOf(currentHint, loopHint).filter { it.isNotBlank() }.joinToString("\n")
                    }

                    _state.update {
                        it.copy(
                            lastObservedPackage = observation.packageName,
                            lastObservedElementCount = observation.elements.size,
                            lastHadScreenshot = observation.hasVisualScreenshot,
                            phase = ArtemisSessionPhase.REASONING
                        )
                    }

                    // 2. REASON
                    val historySnapshot = _state.value.steps
                    val planResult = planner.planNextAction(
                        goal = cleanGoal,
                        observation = observation,
                        stepHistory = historySnapshot,
                        extraHint = currentHint,
                        isPersian = faNow
                    )
                    currentHint = ""

                    val plan = planResult.getOrElse { err ->
                        val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (faNow) {
                            "خطا در تصمیم‌گیری Gemini برای گام $stepNum."
                        } else {
                            "Gemini planning failed on step $stepNum."
                        }
                        finishWithError(errMsg, ctx)
                        onMissionFinished?.invoke(_state.value)
                        return@launch
                    }

                    // 3. GUARDRAIL (Dual-layer risk check)
                    val riskAssessment = ArtemisRiskClassifier.evaluate(plan, observation)
                    var approvalOutcomeLabel = ""
                    var sensitiveTicketId: String? = null
                    var sensitiveActionFingerprint: String? = null

                    if (riskAssessment.riskLevel == ArtemisRiskLevel.SENSITIVE) {
                        val targetSummary = resolveTargetLabel(plan, observation)
                        val pending = ArtemisPendingApproval(
                            sessionId = sessionId,
                            stepNumber = stepNum,
                            actionPlan = plan,
                            targetSummary = targetSummary,
                            riskReasonFa = riskAssessment.reasonFa,
                            riskReasonEn = riskAssessment.reasonEn,
                            activePackage = observation.packageName
                        )
                        val deferred = CompletableDeferred<ArtemisApprovalDecision>()
                        pendingApprovalDeferred = deferred
                        val actionFp = UnifiedApprovalEngine.computeOperationFingerprint(
                            "${plan.actionType.name}@${observation.packageName}",
                            "${plan.targetElementId ?: ""}:${plan.inputText}"
                        )
                        sensitiveActionFingerprint = actionFp
                        val ticket = UnifiedApprovalEngine.openTicket(
                            correlationId = sessionId,
                            agentId = "artemis",
                            sessionId = sessionId,
                            stepId = "step_$stepNum",
                            projectId = activeProjectId,
                            summaryFa = "اقدام حساس آرتمیس: ${plan.actionType.titleFa}",
                            summaryEn = "Sensitive Artemis action: ${plan.actionType.titleEn}",
                            reasonFa = riskAssessment.reasonFa,
                            reasonEn = riskAssessment.reasonEn,
                            operationFingerprint = actionFp
                        )
                        sensitiveTicketId = ticket.approvalId
                        activeApprovalTicketId = ticket.approvalId
                        _state.update {
                            it.copy(
                                phase = ArtemisSessionPhase.AWAITING_APPROVAL,
                                pendingApproval = pending
                            )
                        }
                        UnifiedAgentRuntime.transitionLifecycle(
                            agentId = "artemis",
                            nextState = AgentLifecycleState.AWAITING_APPROVAL,
                            projectId = activeProjectId,
                            correlationId = sessionId
                        )
                        DevenSystemEventBus.emit(
                            type = DevenSystemEventType.APPROVAL_REQUIRED,
                            source = "ArtemisAgentEngine",
                            projectId = activeProjectId,
                            messageFa = "آرتمیس در گام $stepNum برای اقدام حساس (${plan.actionType.titleFa}) متوقف شد.",
                            messageEn = "Artemis paused on step $stepNum for sensitive action (${plan.actionType.titleEn}).",
                            severity = DevenEventSeverity.WARNING,
                            correlationId = sessionId,
                            taskId = "step_$stepNum",
                            agentId = "artemis"
                        )
                        ArtemisNotificationBridge.showSensitiveApprovalNotification(
                            context = ctx,
                            pending = pending,
                            isPersian = faNow
                        )
                        onStatusBanner(
                            if (faNow) {
                                "آرتمیس منتظر تأیید شما برای اقدام حساس (${plan.actionType.titleFa}) است."
                            } else {
                                "Artemis paused for your approval on sensitive action (${plan.actionType.titleEn})."
                            }
                        )

                        val decision = deferred.await()
                        pendingApprovalDeferred = null
                        val ticketDecision = when (decision) {
                            ArtemisApprovalDecision.APPROVE_ONCE -> UnifiedApprovalStatus.APPROVED_ONCE
                            ArtemisApprovalDecision.REJECT_AND_REPLAN -> UnifiedApprovalStatus.REJECTED
                            ArtemisApprovalDecision.ABORT_MISSION -> UnifiedApprovalStatus.EXPIRED
                        }
                        UnifiedApprovalEngine.resolveTicket(
                            approvalId = ticket.approvalId,
                            decision = ticketDecision,
                            expectedAgentId = "artemis",
                            expectedSessionId = sessionId,
                            expectedStepId = "step_$stepNum"
                        )
                        activeApprovalTicketId = null
                        _state.update { it.copy(pendingApproval = null) }

                        when (decision) {
                            ArtemisApprovalDecision.ABORT_MISSION -> {
                                stopMissionInternal(ctx)
                                onMissionFinished?.invoke(_state.value)
                                return@launch
                            }
                            ArtemisApprovalDecision.REJECT_AND_REPLAN -> {
                                val latency = (System.currentTimeMillis() - stepStartMs).coerceAtLeast(1L)
                                val rejectedRecord = ArtemisStepRecord(
                                    stepNumber = stepNum,
                                    timestamp = timeFormat.format(Date()),
                                    activePackage = observation.packageName,
                                    observedElementsCount = observation.elements.size,
                                    hadScreenshot = observation.hasVisualScreenshot,
                                    thought = plan.thought,
                                    actionType = plan.actionType,
                                    actionTargetLabel = targetSummary,
                                    inputText = plan.inputText,
                                    riskLevel = ArtemisRiskLevel.SENSITIVE,
                                    riskReason = if (faNow) riskAssessment.reasonFa else riskAssessment.reasonEn,
                                    approvalOutcome = if (faNow) "رد توسط کاربر" else "REJECTED BY USER",
                                    executionSuccess = false,
                                    executionDetail = if (faNow) {
                                        "کاربر این اقدام حساس را رد کرد؛ درخواست مسیر جایگزین به Gemini ارسال شد."
                                    } else {
                                        "User rejected sensitive action; requesting safer alternative."
                                    },
                                    latencyMs = latency
                                )
                                _state.update { it.copy(steps = it.steps + rejectedRecord) }
                                currentHint = buildString {
                                    append("The user REJECTED the previous sensitive action (${plan.actionType.name} on '$targetSummary'). ")
                                    if (lastRejectionFeedback.isNotBlank()) {
                                        append("User feedback: $lastRejectionFeedback. ")
                                    }
                                    append("Do NOT repeat that sensitive action. Choose a safe alternative or FINISH/FAIL gracefully.")
                                }
                                lastRejectionFeedback = ""
                                continue
                            }
                            ArtemisApprovalDecision.APPROVE_ONCE -> {
                                approvalOutcomeLabel = if (faNow) "تأییدشده توسط کاربر" else "APPROVED BY USER"
                            }
                        }
                    }

                    // 4. ACT (Re-observe and re-verify target after any human approval pause)
                    waitIfPaused()
                    var executionObservation = observation
                    var executionPlan = plan
                    if (riskAssessment.riskLevel == ArtemisRiskLevel.SENSITIVE) {
                        val freshObservation = controller.observeCurrentScreen(
                            includeScreenshot = (plan.targetElementId == null)
                        )
                        val verification = ArtemisTargetVerifier.verifyAfterApproval(
                            plan = plan,
                            approvedObservation = observation,
                            freshObservation = freshObservation
                        )
                        if (!verification.isValid) {
                            val latency = (System.currentTimeMillis() - stepStartMs).coerceAtLeast(1L)
                            val targetSummary = resolveTargetLabel(plan, observation)
                            val isSensitiveInput = ArtemisSecretRedactor.containsSensitiveSecret(plan.inputText) ||
                                ArtemisSecretRedactor.isLikelyOtpOnly(plan.inputText) ||
                                observation.elements.any { it.isPassword }
                            val driftRecord = ArtemisStepRecord(
                                stepNumber = stepNum,
                                timestamp = timeFormat.format(Date()),
                                activePackage = freshObservation.packageName.ifBlank { observation.packageName },
                                observedElementsCount = freshObservation.elements.size,
                                hadScreenshot = freshObservation.hasVisualScreenshot,
                                thought = plan.thought,
                                actionType = plan.actionType,
                                actionTargetLabel = targetSummary,
                                inputText = ArtemisSecretRedactor.redactForLog(plan.inputText, isSensitiveInput),
                                riskLevel = ArtemisRiskLevel.SENSITIVE,
                                riskReason = if (faNow) verification.reasonFa else verification.reasonEn,
                                approvalOutcome = if (faNow) "توقف به‌دلیل تغییر صفحه" else "BLOCKED (TARGET DRIFT)",
                                executionSuccess = false,
                                executionDetail = if (faNow) verification.reasonFa else verification.reasonEn,
                                latencyMs = latency
                            )
                            _state.update { it.copy(steps = it.steps + driftRecord) }
                            DevenSystemEventBus.emit(
                                type = DevenSystemEventType.WORKFLOW_FAILED,
                                source = "ArtemisTargetVerifier",
                                messageFa = verification.reasonFa,
                                messageEn = verification.reasonEn,
                                severity = DevenEventSeverity.WARNING,
                                correlationId = sessionId,
                                taskId = "step_$stepNum",
                                agentId = "artemis"
                            )
                            sensitiveTicketId?.let { UnifiedApprovalEngine.expireTicket(it) }
                            onStatusBanner(if (faNow) verification.reasonFa else verification.reasonEn)
                            currentHint = "SAFETY STOP: After user approval, the screen or target element changed (${verification.reasonEn}). Re-observe carefully and propose a fresh action (or ask for approval again if still sensitive)."
                            continue
                        }
                        val consumedTicket = sensitiveTicketId?.let { tid ->
                            UnifiedApprovalEngine.consumeApprovedTicket(
                                approvalId = tid,
                                expectedAgentId = "artemis",
                                expectedSessionId = sessionId,
                                expectedStepId = "step_$stepNum",
                                expectedOperationFingerprint = sensitiveActionFingerprint
                            )
                        }
                        if (consumedTicket == null) {
                            DevenSystemEventBus.emit(
                                type = DevenSystemEventType.APPROVAL_REQUIRED,
                                source = "ArtemisAgentEngine",
                                projectId = activeProjectId,
                                severity = DevenEventSeverity.WARNING,
                                correlationId = sessionId,
                                taskId = "step_$stepNum",
                                agentId = "artemis",
                                messageFa = "اجرای اقدام حساس متوقف شد: تیکت تأیید منقضی یا نامعتبر بود.",
                                messageEn = "Blocked sensitive action: approval ticket expired, mismatched, or already consumed."
                            )
                            currentHint = "SAFETY STOP: Approval ticket could not be consumed (expired or mismatched). Request fresh approval before retrying."
                            continue
                        }
                        executionObservation = freshObservation
                        if (verification.refreshedElementId != null && verification.refreshedElementId != plan.targetElementId) {
                            executionPlan = plan.copy(targetElementId = verification.refreshedElementId)
                        }
                    }

                    _state.update { it.copy(phase = ArtemisSessionPhase.ACTING) }
                    UnifiedAgentRuntime.transitionLifecycle(
                        agentId = "artemis",
                        nextState = AgentLifecycleState.RUNNING,
                        projectId = activeProjectId,
                        correlationId = sessionId
                    )
                    val execResult = controller.executeAction(executionPlan, executionObservation)
                    val latencyMs = (System.currentTimeMillis() - stepStartMs).coerceAtLeast(1L)
                    val targetElForLog = executionPlan.targetElementId?.let { id ->
                        executionObservation.elements.firstOrNull { it.elementId == id }
                    }
                    val sensitiveLogInput = targetElForLog?.isPassword == true ||
                        (riskAssessment.riskLevel == ArtemisRiskLevel.SENSITIVE &&
                            (ArtemisSecretRedactor.containsSensitiveSecret(executionPlan.inputText) ||
                                ArtemisSecretRedactor.isLikelyOtpOnly(executionPlan.inputText) ||
                                executionObservation.elements.any { it.isPassword }))

                    val stepRecord = ArtemisStepRecord(
                        stepNumber = stepNum,
                        timestamp = timeFormat.format(Date()),
                        activePackage = executionObservation.packageName,
                        observedElementsCount = executionObservation.elements.size,
                        hadScreenshot = executionObservation.hasVisualScreenshot,
                        thought = executionPlan.thought,
                        actionType = executionPlan.actionType,
                        actionTargetLabel = execResult.targetLabel.ifBlank { resolveTargetLabel(executionPlan, executionObservation) },
                        inputText = ArtemisSecretRedactor.redactForLog(executionPlan.inputText, sensitiveLogInput),
                        riskLevel = riskAssessment.riskLevel,
                        riskReason = if (riskAssessment.riskLevel == ArtemisRiskLevel.SENSITIVE) {
                            if (faNow) riskAssessment.reasonFa else riskAssessment.reasonEn
                        } else "",
                        approvalOutcome = approvalOutcomeLabel,
                        executionSuccess = execResult.succeeded,
                        executionDetail = if (faNow) execResult.detailFa else execResult.detailEn,
                        latencyMs = latencyMs
                    )

                    _state.update { state ->
                        val accumulatedOut = when {
                            execResult.extractedText.isNotBlank() -> execResult.extractedText
                            else -> state.finalOutput
                        }
                        state.copy(
                            steps = state.steps + stepRecord,
                            finalOutput = accumulatedOut
                        )
                    }

                    // 5. VERIFY & CHECK TERMINATION
                    if (plan.actionType == ArtemisActionType.FINISH) {
                        val finalSummary = plan.extractedResult.ifBlank {
                            _state.value.finalOutput.ifBlank { plan.thought }
                        }
                        completeMissionSuccessfully(finalSummary, ctx)
                        onMissionFinished?.invoke(_state.value)
                        return@launch
                    }

                    if (plan.actionType == ArtemisActionType.FAIL) {
                        finishWithError(
                            plan.thought.ifBlank {
                                if (faNow) "آرتمیس نتوانست این مأموریت را تکمیل کند." else "Artemis could not complete this mission."
                            },
                            ctx
                        )
                        onMissionFinished?.invoke(_state.value)
                        return@launch
                    }

                    val delayMs = postActionDelayMsProvider()
                    if (delayMs > 0L) {
                        delay(delayMs)
                    }
                }

                // Reached step ceiling cleanly
                val faEnd = isPersianProvider()
                val ceilingSummary = _state.value.finalOutput.ifBlank {
                    if (faEnd) {
                        "آرتمیس به سقف ایمنی $boundedMaxSteps گام رسید. می‌توانید گام‌های اجراشده را بررسی یا مأموریت را ادامه دهید."
                    } else {
                        "Artemis reached the safety ceiling of $boundedMaxSteps steps. Review executed steps or continue."
                    }
                }
                completeMissionSuccessfully(ceilingSummary, ctx)
                onMissionFinished?.invoke(_state.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val faErr = isPersianProvider()
                finishWithError(
                    e.localizedMessage?.takeIf { it.isNotBlank() } ?: if (faErr) {
                        "خطای غیرمنتظره در موتور آرتمیس."
                    } else {
                        "Unexpected error in Artemis engine."
                    },
                    ctx
                )
                onMissionFinished?.invoke(_state.value)
            }
        }
    }

    fun resolvePendingApproval(
        decision: ArtemisApprovalDecision,
        rejectionReason: String = "",
        expectedSessionId: String? = null,
        expectedStepNumber: Int? = null
    ) {
        val pending = _state.value.pendingApproval
        if (expectedSessionId != null && pending?.sessionId != expectedSessionId) return
        if (expectedStepNumber != null && pending?.stepNumber != expectedStepNumber) return
        if (decision == ArtemisApprovalDecision.REJECT_AND_REPLAN) {
            lastRejectionFeedback = rejectionReason.trim()
        }
        pendingApprovalDeferred?.complete(decision)
    }

    fun pauseMission() {
        if (!_state.value.phase.isActive) return
        isPausedFlow.value = true
        _state.update { it.copy(phase = ArtemisSessionPhase.PAUSED) }
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "artemis",
            nextState = AgentLifecycleState.PAUSED,
            projectId = projectIdProvider(),
            correlationId = _state.value.sessionId.takeIf { it.isNotBlank() }
        )
    }

    fun resumeMission() {
        if (_state.value.phase != ArtemisSessionPhase.PAUSED) return
        isPausedFlow.value = false
        _state.update { it.copy(phase = ArtemisSessionPhase.PERCEIVING) }
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "artemis",
            nextState = AgentLifecycleState.RUNNING,
            projectId = projectIdProvider(),
            correlationId = _state.value.sessionId.takeIf { it.isNotBlank() }
        )
    }

    fun stopMission() {
        pendingApprovalDeferred?.complete(ArtemisApprovalDecision.ABORT_MISSION)
        pendingApprovalDeferred = null
        activeJob?.cancel()
        activeJob = null
        isPausedFlow.value = false
        stopMissionInternal(contextProvider())
    }

    fun saveCurrentSessionAsSkill(): RecordedSkill? {
        val snap = _state.value
        if (snap.goal.isBlank() && snap.steps.isEmpty()) return null
        val skill = ArtemisTraceToSkillCompiler.compileFromSession(snap)
        onAutoPromoteSkill(skill)
        val isFa = isPersianProvider()
        _state.update {
            it.copy(
                savedSkillId = skill.id,
                savedSkillTitle = if (isFa) skill.titleFa else skill.titleEn
            )
        }
        onStatusBanner(
            if (isFa) "مأموریت آرتمیس به‌عنوان مهارت «${skill.titleFa}» ذخیره شد."
            else "Saved Artemis mission as reusable skill '${skill.titleEn}'."
        )
        return skill
    }

    fun cancelAll() {
        activeJob?.cancel()
        pendingApprovalDeferred?.cancel()
        ArtemisNotificationBridge.dismissNotification(contextProvider())
    }

    private suspend fun waitIfPaused() {
        if (isPausedFlow.value) {
            isPausedFlow.first { !it }
        }
    }

    private fun completeMissionSuccessfully(finalSummary: String, ctx: Context?) {
        val completedAt = timeFormat.format(Date())
        val isFa = isPersianProvider()
        ArtemisNotificationBridge.dismissNotification(ctx)

        val preSnap = _state.value
        val promotedSkill = if (preSnap.autoSaveAsSkill && preSnap.steps.isNotEmpty() && preSnap.savedSkillId == null) {
            val compiled = ArtemisTraceToSkillCompiler.compileFromSession(
                preSnap.copy(
                    phase = ArtemisSessionPhase.COMPLETED,
                    finalOutput = finalSummary,
                    completedAt = completedAt
                )
            )
            onAutoPromoteSkill(compiled)
            compiled
        } else null

        _state.update {
            it.copy(
                phase = ArtemisSessionPhase.COMPLETED,
                pendingApproval = null,
                finalOutput = finalSummary,
                errorMessage = null,
                completedAt = completedAt,
                savedSkillId = promotedSkill?.id ?: it.savedSkillId,
                savedSkillTitle = promotedSkill?.let { sk -> if (isFa) sk.titleFa else sk.titleEn } ?: it.savedSkillTitle
            )
        }

        val currentSnap = _state.value
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "artemis",
            nextState = AgentLifecycleState.COMPLETED,
            projectId = projectIdProvider(),
            correlationId = currentSnap.sessionId.takeIf { it.isNotBlank() }
        )
        DevenPersistenceManager.saveRuntimeSnapshotJson(UnifiedAgentRuntime.exportSnapshotJson())
        if (promotedSkill != null) {
            onStatusBanner(
                if (isFa) "مأموریت آرتمیس به‌عنوان مهارت «${promotedSkill.titleFa}» ذخیره شد."
                else "Saved Artemis mission as reusable skill '${promotedSkill.titleEn}'."
            )
        } else {
            onStatusBanner(
                if (isFa) "مأموریت آرتمیس با موفقیت در ${currentSnap.steps.size} گام تکمیل شد."
                else "Artemis mission completed in ${currentSnap.steps.size} steps."
            )
        }
    }

    private fun finishWithError(message: String, ctx: Context?) {
        ArtemisNotificationBridge.dismissNotification(ctx)
        val snapSession = _state.value.sessionId
        if (snapSession.isNotBlank()) {
            UnifiedApprovalEngine.expireSessionTickets(snapSession)
        }
        activeApprovalTicketId = null
        _state.update {
            it.copy(
                phase = ArtemisSessionPhase.ERROR,
                pendingApproval = null,
                errorMessage = message,
                completedAt = timeFormat.format(Date())
            )
        }
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "artemis",
            nextState = AgentLifecycleState.FAILED,
            projectId = projectIdProvider(),
            correlationId = snapSession.takeIf { it.isNotBlank() }
        )
        DevenPersistenceManager.saveRuntimeSnapshotJson(UnifiedAgentRuntime.exportSnapshotJson())
        onStatusBanner(message)
    }

    private fun stopMissionInternal(ctx: Context?) {
        val isFa = isPersianProvider()
        ArtemisNotificationBridge.dismissNotification(ctx)
        val snapSession = _state.value.sessionId
        if (snapSession.isNotBlank()) {
            UnifiedApprovalEngine.expireSessionTickets(snapSession)
        }
        activeApprovalTicketId = null
        _state.update {
            it.copy(
                phase = ArtemisSessionPhase.STOPPED,
                pendingApproval = null,
                completedAt = timeFormat.format(Date())
            )
        }
        UnifiedAgentRuntime.transitionLifecycle(
            agentId = "artemis",
            nextState = AgentLifecycleState.STOPPED,
            projectId = projectIdProvider(),
            correlationId = snapSession.takeIf { it.isNotBlank() }
        )
        DevenPersistenceManager.saveRuntimeSnapshotJson(UnifiedAgentRuntime.exportSnapshotJson())
        onStatusBanner(
            if (isFa) "اجرای ایجنت آرتمیس توسط کاربر متوقف شد." else "Artemis agent mission stopped by user."
        )
    }

    private fun resolveTargetLabel(
        plan: ArtemisActionPlan,
        observation: ArtemisScreenObservation
    ): String {
        val el = plan.targetElementId?.let { id ->
            observation.elements.firstOrNull { it.elementId == id }
        }
        return when {
            el != null -> el.displayLabel
            plan.targetPackageOrApp.isNotBlank() -> plan.targetPackageOrApp
            plan.xNormalized != null && plan.yNormalized != null ->
                "(${(plan.xNormalized * 100).toInt()}%, ${(plan.yNormalized * 100).toInt()}%)"
            else -> plan.actionType.badge
        }
    }
}
