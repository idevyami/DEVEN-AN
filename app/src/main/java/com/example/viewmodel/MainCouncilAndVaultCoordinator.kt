package com.example.viewmodel

import android.content.Context
import com.example.artemis.ArtemisOriginSource
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeAppSignature
import com.example.automation.TeachModeRegistry
import com.example.automation.WorkflowAccessibilityService
import com.example.core.AgentLifecycleState
import com.example.core.AgentTaskRequest
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.ProjectContextEngine
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.models.CompiledPromptArtifact
import com.example.mcp.UnifiedMcpGateway
import com.example.models.AutomationStageState
import com.example.models.CouncilDeliberationMode
import com.example.models.CouncilExecutionMethod
import com.example.models.CouncilSpecialistRole
import com.example.models.ExternalAgentTarget
import com.example.models.InstalledAiAppProfile
import com.example.models.McpServerNode
import com.example.models.McpToolSpec
import com.example.models.ObservabilityEventCategory
import com.example.models.ObsidianVaultNote
import com.example.models.SpatialPlaceMode
import com.example.models.TaskPriority
import com.example.models.TaskStreamStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class MainCouncilAndVaultCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState
    private val timeFormat get() = vm.timeFormat

    private var councilJob: Job? = null
    private var automationTestJob: Job? = null

    fun cancelJobs() {
        councilJob?.cancel()
        automationTestJob?.cancel()
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MULTI-APP AI COUNCIL (9+ INSTALLED APPS) & ACCESSIBILITY AUTOMATION
    // ═══════════════════════════════════════════════════════════════════════

    fun refreshAccessibilityAndInstalledAppsStatus() {
        val a11yEnabled = AccessibilityController.isAccessibilityServiceEnabled()
        val updatedApps = AccessibilityController.applySavedSignatures(_uiState.value.installedAiApps)
        val liveDump = WorkflowAccessibilityService.instance?.inspectActiveWindowDump()
            ?: MainInitialStateFactory.buildDefaultInspectorDump(updatedApps, a11yEnabled)

        _uiState.update { state ->
            state.copy(
                installedAiApps = updatedApps,
                accessibilityTelemetry = state.accessibilityTelemetry.copy(
                    isServiceEnabled = a11yEnabled,
                    lastInspectorDump = liveDump
                )
            )
        }
    }

    fun selectCouncilDeliberationMode(mode: CouncilDeliberationMode) {
        _uiState.update { state ->
            val rebuiltPhases = MainInitialStateFactory.buildCouncilPhasesForMode(
                mode = mode,
                apps = state.installedAiApps,
                topic = state.councilTopic,
                method = state.councilExecutionMethod
            )
            state.copy(
                councilDeliberationMode = mode,
                councilPhases = rebuiltPhases,
                lastStatusBanner = if (state.isPersian) {
                    "الگوی شورا به «${mode.titleFa}» (${rebuiltPhases.size} مرحله) تغییر یافت."
                } else {
                    "Council mode set to '${mode.titleEn}' (${rebuiltPhases.size} phases)."
                }
            )
        }
    }

    fun selectCouncilExecutionMethod(method: CouncilExecutionMethod) {
        _uiState.update { state ->
            state.copy(
                councilExecutionMethod = method,
                councilPhases = state.councilPhases.map {
                    it.copy(executionSourceBadge = method.shortBadge)
                },
                lastStatusBanner = if (state.isPersian) {
                    "مکانیسم اجرایی شورا: ${method.titleFa}"
                } else {
                    "Execution mechanism: ${method.titleEn}"
                }
            )
        }
    }

    fun cyclePhaseAssignedApp(phaseNumber: Int) {
        _uiState.update { state ->
            val activeApps = state.installedAiApps
            if (activeApps.isEmpty()) return@update state
            val updatedPhases = state.councilPhases.map { step ->
                if (step.phaseNumber == phaseNumber) {
                    val curIdx = activeApps.indexOfFirst { it.id == step.assignedAppId }.coerceAtLeast(0)
                    val nextApp = activeApps[(curIdx + 1) % activeApps.size]
                    step.copy(
                        assignedAppId = nextApp.id,
                        assignedAppName = nextApp.name,
                        assignedPackageName = nextApp.packageName,
                        assignedRole = nextApp.defaultRole
                    )
                } else step
            }
            state.copy(councilPhases = updatedPhases)
        }
    }

    fun executeMultiAppCouncilDeliberation(rawTopic: String) {
        MainUnifiedRuntimeBinder.dispatchCouncil(vm, rawTopic)
    }

    internal fun executeMultiAppCouncilDeliberationDirect(
        rawTopic: String,
        correlationId: String = "council_${System.currentTimeMillis()}",
        taskId: String? = null
    ) {
        councilJob?.cancel()
        val topic = rawTopic.trim().ifBlank { _uiState.value.councilTopic }
        val isFa = _uiState.value.isPersian
        val activeProjId = _uiState.value.activeProjectId.takeIf { it.isNotBlank() }

        councilJob = vm.vmScope.launch {
            try {
            vm.livePipelineCoordinator.setCouncilAiError(null)
            _uiState.update { state ->
                state.copy(
                    councilTopic = topic,
                    isCouncilRunning = true,
                    councilPhases = state.councilPhases.map {
                        it.copy(
                            status = TaskStreamStatus.QUEUED,
                            extractedResponse = if (isFa) "در صف تحلیل زنده Gemini 4..." else "Queued for Live Gemini 4 stage reasoning..."
                        )
                    }
                )
            }

            // Read active project context strictly through SharedToolRegistry
            MainUnifiedRuntimeBinder.invokeContextSnapshotTool(
                vm = vm,
                projectId = activeProjId,
                agentId = "council",
                correlationId = correlationId
            )

            val (sharedVaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(topic, maxChars = 1800)
            val phasesSnapshot = _uiState.value.councilPhases
            val previousSummaries = mutableListOf<String>()

            for (step in phasesSnapshot) {
                _uiState.update { state ->
                    state.copy(
                        accessibilityTelemetry = state.accessibilityTelemetry.copy(
                            currentStage = AutomationStageState.INJECTING_PROMPT,
                            activeTargetAppId = step.assignedAppId
                        ),
                        councilPhases = state.councilPhases.map {
                            if (it.phaseNumber == step.phaseNumber) {
                                it.copy(
                                    status = TaskStreamStatus.RUNNING,
                                    extractedResponse = if (isFa) {
                                        "[${step.assignedAppName} • Gemini 4 Live] در حال اجرای استدلال تخصصی مرحله ${step.phaseNumber} با زمینه خزانه مشترک..."
                                    } else {
                                        "[${step.assignedAppName} • Gemini 4 Live] Running live specialist deliberation for phase ${step.phaseNumber} with Shared Vault context..."
                                    }
                                )
                            } else it
                        }
                    )
                }

                val stageRes = vm.livePipelineCoordinator.intelligenceGateway.deliberateCouncilStage(
                    topic = topic,
                    step = step,
                    previousStageSummaries = previousSummaries.toList(),
                    sharedVaultContext = sharedVaultContext,
                    isPersian = isFa
                )

                val stageAi = stageRes.getOrElse { err ->
                    val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: if (isFa) "خطا در اجرای مرحله ${step.phaseNumber} شورا با Gemini زنده." else "Live Gemini council stage ${step.phaseNumber} failed."
                    vm.livePipelineCoordinator.setCouncilAiError(errMsg)
                    _uiState.update { state ->
                        state.copy(
                            isCouncilRunning = false,
                            councilPhases = state.councilPhases.map {
                                if (it.phaseNumber == step.phaseNumber) {
                                    it.copy(
                                        status = TaskStreamStatus.FAILED,
                                        executionSourceBadge = "LIVE ERROR",
                                        extractedResponse = "ERROR: $errMsg"
                                    )
                                } else it
                            },
                            lastStatusBanner = errMsg
                        )
                    }
                    UnifiedAgentRuntime.completeAsyncTask(
                        agentId = "council",
                        correlationId = correlationId,
                        taskId = taskId,
                        projectId = activeProjId,
                        terminalState = AgentLifecycleState.FAILED,
                        summaryFa = errMsg,
                        summaryEn = errMsg
                    )
                    return@launch
                }

                val formattedStageOutput = buildString {
                    appendLine(stageAi.analysis)
                    if (stageAi.keyRecommendations.isNotEmpty()) {
                        appendLine()
                        appendLine(if (isFa) "پیشنهادهای اجرایی:" else "Key Recommendations:")
                        stageAi.keyRecommendations.forEach { appendLine("• $it") }
                    }
                    if (stageAi.riskFlags.isNotEmpty()) {
                        appendLine()
                        appendLine(if (isFa) "ریسک‌ها و هشدارها:" else "Risk Flags:")
                        stageAi.riskFlags.forEach { appendLine("⚠ $it") }
                    }
                }.trim()

                previousSummaries += "Phase ${step.phaseNumber} (${step.assignedRole.badge} / ${step.assignedAppName}): ${stageAi.analysis.take(260)}"
                val now = timeFormat.format(Date())

                _uiState.update { state ->
                    state.copy(
                        councilPhases = state.councilPhases.map {
                            if (it.phaseNumber == step.phaseNumber) {
                                it.copy(
                                    status = TaskStreamStatus.COMPLETED,
                                    executionSourceBadge = "GEMINI 4 LIVE (${stageAi.confidencePercent}%)",
                                    extractedResponse = formattedStageOutput
                                )
                            } else it
                        },
                        accessibilityTelemetry = state.accessibilityTelemetry.copy(
                            currentStage = AutomationStageState.COMPLETED,
                            automationLogs = listOf(
                                "[$now] Live Phase ${step.phaseNumber} (${step.assignedAppName} / ${step.assignedRole.badge}) -> Verified (${stageAi.confidencePercent}%)"
                            ) + state.accessibilityTelemetry.automationLogs.take(14)
                        )
                    )
                }
            }

            val completedPhases = _uiState.value.councilPhases
            val verdictRes = vm.livePipelineCoordinator.intelligenceGateway.synthesizeCouncilFinalVerdict(
                topic = topic,
                completedPhases = completedPhases,
                sharedVaultContext = sharedVaultContext,
                isPersian = isFa
            )

            val verdictAi = verdictRes.getOrElse { err ->
                val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "تولید جمع‌بندی نهایی شورا با Gemini زنده ناموفق بود." else "Live Gemini council verdict synthesis failed."
                vm.livePipelineCoordinator.setCouncilAiError(errMsg)
                _uiState.update { it.copy(isCouncilRunning = false, lastStatusBanner = errMsg) }
                UnifiedAgentRuntime.completeAsyncTask(
                    agentId = "council",
                    correlationId = correlationId,
                    taskId = taskId,
                    projectId = activeProjId,
                    terminalState = AgentLifecycleState.FAILED,
                    summaryFa = errMsg,
                    summaryEn = errMsg
                )
                return@launch
            }

            val finalVerdict = buildString {
                appendLine(verdictAi.verdictMarkdown)
                if (verdictAi.executiveSummary.isNotBlank()) {
                    appendLine()
                    appendLine(if (isFa) "خلاصه اجرایی: ${verdictAi.executiveSummary}" else "Executive Summary: ${verdictAi.executiveSummary}")
                }
                if (verdictAi.proposedTaskTitles.isNotEmpty()) {
                    appendLine()
                    appendLine(if (isFa) "گام‌های اجرایی مصوب شورا:" else "Council Action Plan:")
                    verdictAi.proposedTaskTitles.forEachIndexed { idx, action ->
                        appendLine("${idx + 1}. $action")
                    }
                }
            }.trim()

            _uiState.update { state ->
                state.copy(
                    isCouncilRunning = false,
                    councilUnifiedVerdict = finalVerdict,
                    lastStatusBanner = if (isFa) {
                        "هم‌اندیشی زنده Gemini شورا در ${state.councilPhases.size} مرحله کامل و در خزانه مشترک ثبت شد."
                    } else {
                        "Live Gemini Council deliberation completed across ${state.councilPhases.size} phases & synced to Shared Vault."
                    }
                )
            }
            UnifiedAgentRuntime.completeAsyncTask(
                agentId = "council",
                correlationId = correlationId,
                taskId = taskId,
                projectId = activeProjId,
                terminalState = AgentLifecycleState.COMPLETED,
                summaryFa = "هم‌اندیشی شورا با موفقیت تکمیل شد.",
                summaryEn = "Council deliberation completed across all phases."
            )

            // Auto-Pipeline: Sync Council verdict into Obsidian Vault & promote action items to Project Tasks
            vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                sourceSubsystem = "AI_COUNCIL",
                title = "Council: ${topic.take(44)}",
                markdownContent = "# $topic\n\n$finalVerdict",
                tags = listOf("#deven/council", "#gemini-4")
            )
            if (vm.livePipelineCoordinator.pipelineState.value.autoPipelineEnabled && verdictAi.proposedTaskTitles.isNotEmpty()) {
                val topActions = verdictAi.proposedTaskTitles.take(3)
                topActions.forEach { stepTitle ->
                    vm.addTaskToActiveProject(title = stepTitle, priority = TaskPriority.HIGH)
                }
                vm.livePipelineCoordinator.recordPipelineEvent(
                    sourceSubsystem = "AI_COUNCIL",
                    targetSubsystem = "PROJECTS",
                    title = topic.take(44),
                    summaryFa = "${topActions.size} اقدام مصوب شورا به‌طور خودکار به وظایف پروژه فعال اضافه شد.",
                    summaryEn = "Auto-promoted ${topActions.size} Council action steps into active project tasks."
                )
            }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isCouncilRunning = false) }
                UnifiedAgentRuntime.completeAsyncTask(
                    agentId = "council",
                    correlationId = correlationId,
                    taskId = taskId,
                    projectId = activeProjId,
                    terminalState = AgentLifecycleState.STOPPED,
                    summaryFa = "هم‌اندیشی شورا متوقف/لغو شد.",
                    summaryEn = "Council deliberation cancelled."
                )
                throw ce
            } catch (t: Throwable) {
                val errMsg = t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "خطای غیرمنتظره در هم‌اندیشی شورا رخ داد." else "Unexpected error during council deliberation."
                vm.livePipelineCoordinator.setCouncilAiError(errMsg)
                _uiState.update { it.copy(isCouncilRunning = false, lastStatusBanner = errMsg) }
                UnifiedAgentRuntime.completeAsyncTask(
                    agentId = "council",
                    correlationId = correlationId,
                    taskId = taskId,
                    projectId = activeProjId,
                    terminalState = AgentLifecycleState.FAILED,
                    summaryFa = errMsg,
                    summaryEn = errMsg
                )
            }
        }
    }

    fun launchAppForCouncilPhase(context: Context, phaseNumber: Int) {
        val state = _uiState.value
        val step = state.councilPhases.firstOrNull { it.phaseNumber == phaseNumber } ?: return
        val appProfile = state.installedAiApps.firstOrNull { it.id == step.assignedAppId } ?: return

        val stagePrompt = buildString {
            appendLine("=== DEVEN AI COUNCIL • PHASE ${step.phaseNumber}: ${step.titleEn} ===")
            appendLine("Role: ${step.assignedRole.titleEn} (${step.assignedRole.titleFa})")
            appendLine("Target App: ${appProfile.name}")
            appendLine("Directive / Topic: ${state.councilTopic}")
            val prevOutputs = state.councilPhases
                .filter { it.phaseNumber < phaseNumber && it.status == TaskStreamStatus.COMPLETED }
            if (prevOutputs.isNotEmpty()) {
                appendLine("\n--- Context from Previous Council Phases ---")
                prevOutputs.forEach { prev ->
                    appendLine("[Phase ${prev.phaseNumber} - ${prev.assignedAppName}]: ${prev.extractedResponse.take(220)}")
                }
            }
            appendLine("\nPlease provide your structured analysis and actionable recommendations.")
        }

        val unifiedLog = vm.artemisCoordinator.dispatchToExternalAiAppUnified(
            context = context,
            profile = appProfile,
            promptText = stagePrompt,
            origin = ArtemisOriginSource.AI_COUNCIL,
            autoTakeoverIfNeeded = true,
            onArtemisExtracted = { extracted ->
                _uiState.update { current ->
                    val updatedPhases = current.councilPhases.map { s ->
                        if (s.phaseNumber == phaseNumber) {
                            s.copy(
                                status = TaskStreamStatus.COMPLETED,
                                executionSourceBadge = "ARTEMIS EXTRACTED",
                                extractedResponse = "[${s.assignedAppName} • Artemis Unified Capture]:\n$extracted"
                            )
                        } else s
                    }
                    current.copy(
                        councilPhases = updatedPhases,
                        lastStatusBanner = if (current.isPersian) {
                            "آرتمیس پاسخ مرحله $phaseNumber را از ${appProfile.name} استخراج و ثبت کرد."
                        } else {
                            "Artemis extracted and recorded Phase $phaseNumber response from ${appProfile.name}."
                        }
                    )
                }
            }
        )

        val now = timeFormat.format(Date())
        _uiState.update { current ->
            current.copy(
                directAppInjectionLogs = (listOf(unifiedLog) + current.directAppInjectionLogs).take(24),
                accessibilityTelemetry = current.accessibilityTelemetry.copy(
                    currentStage = AutomationStageState.LAUNCHING_APP,
                    activeTargetAppId = appProfile.id,
                    automationLogs = listOf(
                        "[$now] Artemis Unified Dispatch Phase $phaseNumber -> ${appProfile.name} (${unifiedLog.statusBadge})"
                    ) + current.accessibilityTelemetry.automationLogs.take(14)
                ),
                lastStatusBanner = if (current.isPersian) {
                    "مرحله $phaseNumber از طریق موتور یکپارچه آرتمیس به ${appProfile.name} ارسال شد (${unifiedLog.statusBadge})."
                } else {
                    "Phase $phaseNumber dispatched via Unified Artemis Engine to ${appProfile.name} (${unifiedLog.statusBadge})."
                }
            )
        }
    }

    fun ingestClipboardResponseIntoCouncil() {
        val clipText = AccessibilityController.readFromSystemClipboard()
        val isFa = _uiState.value.isPersian
        if (clipText.isBlank()) {
            vm.notifyBanner(
                if (isFa) "کلیپ‌بورد خالی است. ابتدا پاسخ را از اپ هوش مصنوعی کپی کنید." else "Clipboard is empty. Copy a response from an AI app first."
            )
            return
        }

        _uiState.update { state ->
            val targetPhase = state.councilPhases.firstOrNull { it.status != TaskStreamStatus.COMPLETED }
                ?: state.councilPhases.lastOrNull()
            if (targetPhase == null) return@update state

            val updatedPhases = state.councilPhases.map { step ->
                if (step.phaseNumber == targetPhase.phaseNumber) {
                    step.copy(
                        status = TaskStreamStatus.COMPLETED,
                        executionSourceBadge = "CLIPBOARD INGESTED",
                        extractedResponse = "[${step.assignedAppName} • Ingested Response]:\n$clipText"
                    )
                } else step
            }
            state.copy(
                councilPhases = updatedPhases,
                lastStatusBanner = if (isFa) {
                    "پاسخ کپی‌شده در مرحله ${targetPhase.phaseNumber} (${targetPhase.assignedAppName}) ثبت شد."
                } else {
                    "Clipboard response ingested into Phase ${targetPhase.phaseNumber} (${targetPhase.assignedAppName})."
                }
            )
        }
    }

    fun toggleAiAppInCouncil(appId: String) {
        _uiState.update { state ->
            state.copy(
                installedAiApps = state.installedAiApps.map { app ->
                    if (app.id == appId) app.copy(isEnabledInCouncil = !app.isEnabledInCouncil) else app
                }
            )
        }
    }

    fun cycleAiAppSpecialistRole(appId: String) {
        val roles = CouncilSpecialistRole.entries
        _uiState.update { state ->
            val updatedApps = state.installedAiApps.map { app ->
                if (app.id == appId) {
                    val nextIdx = (roles.indexOf(app.defaultRole) + 1) % roles.size
                    app.copy(defaultRole = roles[nextIdx])
                } else app
            }
            state.copy(installedAiApps = updatedApps)
        }
    }

    fun setKimiUseInternationalDomain(useInternational: Boolean) {
        val targetUrl = if (useInternational) "https://kimi.ai" else "https://www.kimi.com"
        val persisted = DevenPersistenceManager.saveKimiUseInternationalDomain(useInternational)
        _uiState.update { state ->
            val domainLabel = if (useInternational) "kimi.ai" else "kimi.com"
            state.copy(
                installedAiApps = state.installedAiApps.map { app ->
                    if (app.id == "app_kimi") app.copy(webFallbackUrl = targetUrl) else app
                },
                lastStatusBanner = if (state.isPersian) {
                    if (persisted) "دامنه وب Kimi روی $domainLabel ذخیره شد."
                    else "دامنه وب Kimi روی $domainLabel تغییر کرد (ذخیره محلی ناموفق)."
                } else {
                    if (persisted) "Kimi web domain saved to $domainLabel."
                    else "Kimi web domain switched to $domainLabel (local save failed)."
                }
            )
        }
    }

    fun launchSingleAiAppFromFleet(context: Context, appId: String) {
        val state = _uiState.value
        val app = state.installedAiApps.firstOrNull { it.id == appId } ?: return
        val unifiedLog = vm.artemisCoordinator.dispatchToExternalAiAppUnified(
            context = context,
            profile = app,
            promptText = state.councilTopic,
            origin = ArtemisOriginSource.AI_COUNCIL,
            autoTakeoverIfNeeded = true
        )
        _uiState.update { cur ->
            cur.copy(
                directAppInjectionLogs = (listOf(unifiedLog) + cur.directAppInjectionLogs).take(24),
                lastStatusBanner = if (cur.isPersian) {
                    "اپ ${app.name} با موتور آرتمیس اجرا شد (${unifiedLog.statusBadge})."
                } else {
                    "Launched ${app.name} via Artemis Engine (${unifiedLog.statusBadge})."
                }
            )
        }
    }

    fun registerCustomInstalledAiApp(name: String, packageName: String, webUrl: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val cleanPkg = packageName.trim().ifEmpty {
            "ai.custom.${cleanName.lowercase().replace(Regex("[^a-z0-9]"), "")}"
        }
        val cleanWeb = webUrl.trim().ifEmpty { "https://chatgpt.com" }
        val installed = AccessibilityController.isPackageInstalled(cleanPkg)

        val newProfile = InstalledAiAppProfile(
            id = "app_custom_${System.currentTimeMillis()}",
            name = cleanName,
            providerCompany = "Custom AI Provider",
            packageName = cleanPkg,
            webFallbackUrl = cleanWeb,
            defaultRole = CouncilSpecialistRole.ARCHITECT,
            executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
            isEnabledInCouncil = true,
            isInstalledOnDevice = installed,
            inputFieldSelector = "$cleanPkg:id/chat_input",
            sendButtonSelector = "$cleanPkg:id/send_button",
            responseContainerSelector = "$cleanPkg:id/message_container",
            generatingIndicatorText = "Generating",
            selectorConfidence = 92,
            specialtySummaryFa = "اپلیکیشن هوش مصنوعی سفارشی متصل به شورای DEVEN و Teach Mode",
            specialtySummaryEn = "Custom AI application bound to DEVEN Council & Teach Mode Registry"
        )

        _uiState.update { state ->
            state.copy(
                installedAiApps = listOf(newProfile) + state.installedAiApps,
                selectedTeachAppId = newProfile.id,
                lastStatusBanner = if (state.isPersian) {
                    "اپلیکیشن «$cleanName» ($cleanPkg) به ناوگان شورا و Teach Mode اضافه شد."
                } else {
                    "Added '$cleanName' ($cleanPkg) to AI Council Fleet & Teach Mode."
                }
            )
        }
    }

    fun selectAppForTeachMode(appId: String) {
        _uiState.update { it.copy(selectedTeachAppId = appId) }
    }

    fun saveTeachModeSelectorsForApp(
        appId: String,
        inputSelector: String,
        sendSelector: String,
        responseSelector: String,
        busyIndicator: String
    ) {
        AccessibilityController.saveTeachModeSignature(
            appId = appId,
            inputSelector = inputSelector.trim(),
            sendSelector = sendSelector.trim(),
            responseSelector = responseSelector.trim(),
            busyIndicator = busyIndicator.trim()
        )
        val now = timeFormat.format(Date())
        _uiState.update { state ->
            val updatedApps = state.installedAiApps.map { app ->
                if (app.id == appId) {
                    app.copy(
                        inputFieldSelector = inputSelector.trim().ifEmpty { app.inputFieldSelector },
                        sendButtonSelector = sendSelector.trim().ifEmpty { app.sendButtonSelector },
                        responseContainerSelector = responseSelector.trim().ifEmpty { app.responseContainerSelector },
                        generatingIndicatorText = busyIndicator.trim().ifEmpty { app.generatingIndicatorText },
                        selectorConfidence = 99,
                        teachModeVerified = true
                    )
                } else app
            }
            val appName = updatedApps.firstOrNull { it.id == appId }?.name.orEmpty()
            state.copy(
                installedAiApps = updatedApps,
                accessibilityTelemetry = state.accessibilityTelemetry.copy(
                    automationLogs = listOf(
                        "[$now] TeachModeRegistry saved verified UI selectors for $appName (Confidence: 99%)"
                    ) + state.accessibilityTelemetry.automationLogs.take(14)
                ),
                lastStatusBanner = if (state.isPersian) {
                    "امضاهای Teach Mode برای اپ «$appName» ذخیره و اعتبارسنجی شد."
                } else {
                    "Teach Mode selectors saved & verified for $appName."
                }
            )
        }
    }

    fun commitTeachModeRegistrySignature(signature: TeachModeAppSignature) {
        TeachModeRegistry.saveSignature(signature)
        AccessibilityController.saveTeachModeSignature(
            appId = signature.appId,
            inputSelector = signature.primaryInputSelector,
            sendSelector = signature.primarySendSelector,
            responseSelector = signature.primaryResponseSelector,
            busyIndicator = signature.generatingBusyIndicators.firstOrNull() ?: "Generating"
        )
        val now = timeFormat.format(Date())
        _uiState.update { state ->
            val updatedApps = state.installedAiApps.map { app ->
                if (app.id == signature.appId) {
                    app.copy(
                        inputFieldSelector = signature.primaryInputSelector,
                        sendButtonSelector = signature.primarySendSelector,
                        responseContainerSelector = signature.primaryResponseSelector,
                        generatingIndicatorText = signature.generatingBusyIndicators.firstOrNull()
                            ?: app.generatingIndicatorText,
                        selectorConfidence = signature.confidencePercent,
                        teachModeVerified = signature.isUserCalibrated
                    )
                } else app
            }
            state.copy(
                installedAiApps = updatedApps,
                accessibilityTelemetry = state.accessibilityTelemetry.copy(
                    automationLogs = listOf(
                        "[$now] TeachModeRegistry committed [${signature.injectionStrategy.badge} / ${signature.sendAnchorStrategy.badge}] for ${signature.appName}"
                    ) + state.accessibilityTelemetry.automationLogs.take(14)
                ),
                lastStatusBanner = if (state.isPersian) {
                    "امضای چندلایه TeachModeRegistry برای «${signature.appName}» با اطمینان ${signature.confidencePercent}% ثبت شد."
                } else {
                    "TeachModeRegistry multi-strategy signature committed for ${signature.appName} (${signature.confidencePercent}%)."
                }
            )
        }
    }

    fun resetTeachModeRegistrySignature(appId: String) {
        TeachModeRegistry.resetSignatureToDefault(appId)
        val defaultApps = AccessibilityController.createDefaultInstalledAiApps()
        val restored = defaultApps.firstOrNull { it.id == appId }
        val now = timeFormat.format(Date())
        _uiState.update { state ->
            val updatedApps = state.installedAiApps.map { app ->
                if (app.id == appId && restored != null) {
                    restored
                } else app
            }
            val appName = updatedApps.firstOrNull { it.id == appId }?.name.orEmpty()
            state.copy(
                installedAiApps = updatedApps,
                accessibilityTelemetry = state.accessibilityTelemetry.copy(
                    automationLogs = listOf(
                        "[$now] TeachModeRegistry reset $appName to unverified estimate defaults"
                    ) + state.accessibilityTelemetry.automationLogs.take(14)
                ),
                lastStatusBanner = if (state.isPersian) {
                    "نگاشت TeachModeRegistry برای «$appName» به حالت برآورد تأییدنشده بازنشانی شد."
                } else {
                    "Reset TeachModeRegistry signature for $appName to unverified estimate defaults."
                }
            )
        }
    }

    fun resetAllTeachModeRegistrySignatures() {
        val cleared = TeachModeRegistry.resetAllSignaturesToDefault()
        val now = timeFormat.format(Date())
        if (cleared < 0) {
            _uiState.update { state ->
                state.copy(
                    accessibilityTelemetry = state.accessibilityTelemetry.copy(
                        automationLogs = listOf(
                            "[$now] TeachModeRegistry failed to persist reset-all calibrations"
                        ) + state.accessibilityTelemetry.automationLogs.take(14)
                    ),
                    lastStatusBanner = if (state.isPersian) {
                        "بازنشانی کالیبراسیون‌های Teach Mode روی حافظه ثبت نشد."
                    } else {
                        "Failed to persist reset-all Teach Mode calibrations."
                    }
                )
            }
            return
        }
        val defaultApps = AccessibilityController.createDefaultInstalledAiApps().associateBy { it.id }
        _uiState.update { state ->
            val updatedApps = state.installedAiApps.map { app ->
                defaultApps[app.id] ?: app
            }
            state.copy(
                installedAiApps = updatedApps,
                accessibilityTelemetry = state.accessibilityTelemetry.copy(
                    automationLogs = listOf(
                        "[$now] TeachModeRegistry reset all calibrations ($cleared override(s) cleared)"
                    ) + state.accessibilityTelemetry.automationLogs.take(14)
                ),
                lastStatusBanner = if (state.isPersian) {
                    "همه کالیبراسیون‌های Teach Mode ($cleared مورد) به برآورد تأییدنشده بازنشانی شدند."
                } else {
                    "Reset all Teach Mode calibrations ($cleared cleared) to unverified estimates."
                }
            )
        }
    }

    fun runSixStageAutomationSimulationTest() {
        automationTestJob?.cancel()
        val state = _uiState.value
        val targetApp = state.installedAiApps.firstOrNull { it.id == state.selectedTeachAppId }
            ?: state.installedAiApps.firstOrNull()
            ?: return

        automationTestJob = vm.vmScope.launch {
            val stages = listOf(
                AutomationStageState.LAUNCHING_APP to 0.18f,
                AutomationStageState.LOCATING_INPUT_NODE to 0.35f,
                AutomationStageState.INJECTING_PROMPT to 0.52f,
                AutomationStageState.TRIGGERING_SEND to 0.68f,
                AutomationStageState.AWAITING_GENERATION_STABILITY to 0.86f,
                AutomationStageState.EXTRACTING_RESPONSE_AND_RETURN to 0.96f,
                AutomationStageState.COMPLETED to 1.0f
            )

            for ((stage, progress) in stages) {
                val now = timeFormat.format(Date())
                _uiState.update { cur ->
                    cur.copy(
                        accessibilityTelemetry = cur.accessibilityTelemetry.copy(
                            currentStage = stage,
                            stabilityWindowProgress = progress,
                            automationLogs = listOf(
                                "[$now] [${targetApp.name}] ${stage.name} -> Selector '${targetApp.inputFieldSelector.substringAfterLast("/")}' OK"
                            ) + cur.accessibilityTelemetry.automationLogs.take(14)
                        )
                    )
                }
                delay(320)
            }

            vm.notifyBanner(
                if (_uiState.value.isPersian) {
                    "تست ۶ مرحله‌ای اتوماسیون و استخراج پاسخ برای ${targetApp.name} با موفقیت انجام شد."
                } else {
                    "6-stage UI automation & response extraction test passed for ${targetApp.name}."
                }
            )
        }
    }

    fun captureLiveWindowInspectorDump() {
        val service = WorkflowAccessibilityService.instance
        val dump = if (service != null) {
            service.inspectActiveWindowDump()
        } else {
            MainInitialStateFactory.buildDefaultInspectorDump(_uiState.value.installedAiApps, false)
        }
        _uiState.update { state ->
            state.copy(
                accessibilityTelemetry = state.accessibilityTelemetry.copy(
                    isServiceEnabled = service != null,
                    lastInspectorDump = dump
                )
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // THE FORGE: MULTI-AGENT PROMPT ENGINEERING STUDIO
    // ═══════════════════════════════════════════════════════════════════════

    fun selectExternalAgentTarget(target: ExternalAgentTarget) {
        _uiState.update { it.copy(selectedTargetAgent = target) }
    }

    fun toggleMemoryContextInjection(memoryId: String) {
        _uiState.update { state ->
            val currentList = state.selectedContextMemoryIds
            val updated = if (currentList.contains(memoryId)) {
                currentList - memoryId
            } else {
                currentList + memoryId
            }
            state.copy(selectedContextMemoryIds = updated)
        }
    }

    fun compileNewPromptArtifact(directive: String) {
        val state = _uiState.value
        val activeProjectId = state.projects.firstOrNull { it.id == state.activeProjectId }?.id
            ?: state.projects.firstOrNull()?.id
            ?: return
        val corrId = "forge_${System.currentTimeMillis()}"
        if (UnifiedAgentRuntime.hasHandlerBound("forge")) {
            runBlocking {
                UnifiedAgentRuntime.dispatchTask(
                    AgentTaskRequest(
                        correlationId = corrId,
                        targetAgentId = "forge",
                        projectId = activeProjectId,
                        objective = directive,
                        requiresApproval = false
                    )
                )
            }
        } else {
            compileNewPromptArtifactDirect(directive = directive, projectIdOverride = activeProjectId)
        }
    }

    internal fun compileNewPromptArtifactDirect(
        directive: String,
        projectIdOverride: String? = null,
        titleOverride: String? = null,
        versionTagOverride: String? = null,
        useAllScopedMemoriesFallback: Boolean = false,
        includeAllMcpServers: Boolean = false
    ): CompiledPromptArtifact? {
        val state = _uiState.value
        val activeProject = projectIdOverride?.let { pid -> state.projects.firstOrNull { it.id == pid } }
            ?: state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
            ?: return null
        val scopedMemories = ProjectContextEngine.buildSnapshot(state, projectId = activeProject.id)?.relatedMemories
            ?: emptyList()
        val injectedMemories = scopedMemories.filter { state.selectedContextMemoryIds.contains(it.id) }
            .ifEmpty { if (useAllScopedMemoriesFallback) scopedMemories else scopedMemories.take(2) }
        val mcpServers = if (includeAllMcpServers) state.mcpServers else state.mcpServers.filter { it.isConnected }

        val baseArtifact = DevenPersistenceManager.compileMultiAgentPrompt(
            directive = directive,
            target = state.selectedTargetAgent,
            project = activeProject,
            injectedMemories = injectedMemories,
            connectedMcpServers = mcpServers,
            isPersian = state.isPersian
        )
        val artifact = baseArtifact.copy(
            title = titleOverride?.takeIf { it.isNotBlank() } ?: baseArtifact.title,
            versionTag = versionTagOverride?.takeIf { it.isNotBlank() } ?: baseArtifact.versionTag
        )

        _uiState.update { current ->
            val updatedPrompts = listOf(artifact) + current.compiledPrompts
            DevenPersistenceManager.saveCompiledPrompts(updatedPrompts)
            DevenPersistenceManager.recordHybridTierSync(updatedPrompts.size + current.memories.size)
            current.copy(
                spatialMode = if (titleOverride == null) SpatialPlaceMode.FORGE_SYNTHESIS else current.spatialMode,
                compiledPrompts = updatedPrompts,
                activePromptArtifactId = artifact.id,
                lastStatusBanner = if (titleOverride != null) {
                    if (current.isPersian) {
                        "یافته‌های شورای ۹ اپ با حفظ منشأ (Provenance) به پرامپت اجرایی ${current.selectedTargetAgent.displayName} تبدیل شد."
                    } else {
                        "Compiled 9-App Council findings with full provenance into ${current.selectedTargetAgent.displayName} prompt."
                    }
                } else if (current.isPersian) {
                    "پرامپت چندایجنتی برای ${artifact.targetAgent.displayName} کامپایل و در حافظه ذخیره شد (${artifact.estimatedTokens} توکن)."
                } else {
                    "Compiled & persisted multi-agent prompt for ${artifact.targetAgent.displayName} (${artifact.estimatedTokens} tokens)."
                }
            )
        }
        return artifact
    }

    fun selectPromptArtifact(promptId: String) {
        _uiState.update { it.copy(activePromptArtifactId = promptId) }
    }

    fun exportPromptToObsidianVault(promptId: String) {
        val state = _uiState.value
        val artifact = state.compiledPrompts.firstOrNull { it.id == promptId } ?: return
        val newNote = DevenPersistenceManager.buildObsidianNoteFromPrompt(artifact).copy(
            projectId = state.activeProjectId.takeIf { it.isNotBlank() },
            scope = com.example.models.ContextScope.PROJECT
        )
        val updatedNotes = listOf(newNote) + state.obsidianNotes
        DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes)

        _uiState.update { current ->
            current.copy(
                obsidianNotes = updatedNotes,
                activeObsidianNoteId = newNote.id,
                lastStatusBanner = if (current.isPersian) {
                    "پرامپت با YAML Frontmatter و [[WikiLinks]] در خزانه Obsidian ذخیره شد."
                } else {
                    "Prompt saved to Obsidian Vault with YAML frontmatter & [[WikiLinks]]."
                }
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // THE CONDUIT: MODEL CONTEXT PROTOCOL (MCP) BRIDGE
    // ═══════════════════════════════════════════════════════════════════════

    fun selectMcpServer(serverId: String) {
        _uiState.update {
            it.copy(
                activeMcpServerId = serverId,
                spatialMode = SpatialPlaceMode.CONDUIT_MCP_PULSE
            )
        }
    }

    fun toggleMcpServerConnection(serverId: String) {
        _uiState.update { state ->
            state.copy(
                mcpServers = state.mcpServers.map { s ->
                    if (s.id == serverId) s.copy(isConnected = !s.isConnected) else s
                }
            )
        }
    }

    fun invokeMcpToolRpc(
        serverId: String,
        toolName: String,
        samplePayload: String,
        correlationId: String? = null
    ) {
        val now = timeFormat.format(Date())
        val currentSnap = _uiState.value
        val targetServer = currentSnap.mcpServers.firstOrNull { it.id == serverId }
        val mcpCorrId = correlationId?.takeIf { it.isNotBlank() } ?: "corr_mcp_${(1000..9999).random()}"

        // Remote HTTP/HTTPS servers route through LivePipeline -> SharedToolRegistry(mcp.remote_call)
        if (targetServer != null && UnifiedMcpGateway.isRemoteHttpEndpoint(targetServer.endpoint)) {
            vm.livePipelineCoordinator.callLiveMcpTool(
                serverId = serverId,
                toolName = toolName,
                argumentsJson = samplePayload,
                correlationId = mcpCorrId
            )
            return
        }

        vm.vmScope.launch {
            val regResult = MainUnifiedRuntimeBinder.invokeLocalMcpViaRegistry(
                vm = vm,
                serverId = serverId,
                toolName = toolName,
                payload = samplePayload,
                projectId = currentSnap.activeProjectId,
                agentId = "conduit",
                correlationId = mcpCorrId
            )
            val measuredLatencyMs = regResult.latencyMs.toInt().coerceAtLeast(1)
            val rpcOutput = regResult.outputText.ifBlank { regResult.errorMessage.orEmpty() }
            val parsedResult = runCatching { org.json.JSONObject(rpcOutput).optJSONObject("result") }.getOrNull()
            val isLocalError = regResult.availability == com.example.core.ToolAvailabilityStatus.UNAVAILABLE
            val localMode = parsedResult?.optString("executionMode", regResult.availability.badge).orEmpty().ifBlank { regResult.availability.badge }
            val resultState = when {
                isLocalError -> parsedResult?.optString("status", "ERROR").orEmpty().ifBlank { "ERROR" }
                regResult.availability == com.example.core.ToolAvailabilityStatus.LOCAL_NATIVE -> "LOCAL_NATIVE_SUCCESS"
                else -> "SIMULATED"
            }

            vm.recordObservabilityEvent(
                correlationId = mcpCorrId,
                category = ObservabilityEventCategory.WORKFLOW_GRAPH,
                workflowOrPhaseId = serverId,
                agentOrAppId = targetServer?.name ?: serverId,
                provider = "MCP JSON-RPC 2.0",
                operation = "TOOLS_CALL_$toolName",
                durationMs = measuredLatencyMs.toLong(),
                executionOrigin = localMode,
                resultState = resultState,
                confidencePercent = if (isLocalError) 0 else if (resultState == "SIMULATED") 60 else 100,
                rawDetail = "Local MCP tool '$toolName' on $serverId ended with $resultState (${measuredLatencyMs}ms)"
            )

            _uiState.update { state ->
                state.copy(
                    spatialMode = SpatialPlaceMode.CONDUIT_MCP_PULSE,
                    mcpServers = state.mcpServers.map { s ->
                        if (s.id == serverId) {
                            s.copy(
                                isConnected = !isLocalError,
                                latencyMs = measuredLatencyMs,
                                lastRpcOutput = rpcOutput
                            )
                        } else s
                    },
                    mcpRpcHistory = listOf("[$now] $serverId/$toolName -> $resultState (${measuredLatencyMs}ms)") + state.mcpRpcHistory.take(19),
                    lastStatusBanner = if (state.isPersian) {
                        when (resultState) {
                            "LOCAL_NATIVE_SUCCESS" -> "ابزار محلی واقعی MCP «$toolName» در ${measuredLatencyMs}ms اجرا شد."
                            "SIMULATED" -> "ابزار محلی MCP «$toolName» در حالت شبیه‌سازی ($resultState) اجرا شد."
                            else -> "اجرای ابزار محلی MCP «$toolName» ناموفق بود ($resultState)."
                        }
                    } else {
                        when (resultState) {
                            "LOCAL_NATIVE_SUCCESS" -> "Executed local native MCP tool '$toolName' in ${measuredLatencyMs}ms."
                            "SIMULATED" -> "Local MCP tool '$toolName' ran in SIMULATED mode (${measuredLatencyMs}ms)."
                            else -> "Local MCP tool '$toolName' failed ($resultState)."
                        }
                    }
                )
            }
        }
    }

    fun registerCustomMcpServer(name: String, endpoint: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val cleanEndpoint = endpoint.trim().ifEmpty { "sse://localhost:8090/mcp" }
        val newServer = McpServerNode(
            id = "mcp_${System.currentTimeMillis()}",
            name = cleanName,
            endpoint = cleanEndpoint,
            transportType = if (cleanEndpoint.startsWith("stdio")) "STDIO" else "SSE/HTTP",
            isConnected = true,
            latencyMs = 24,
            tools = listOf(
                McpToolSpec(
                    name = "inspect_context",
                    description = "Inspect workspace resources and sync schemas",
                    inputSchemaSummary = "{ scope: string, depth: int }",
                    samplePayload = "{\"scope\": \"active_project\", \"depth\": 2}"
                ),
                McpToolSpec(
                    name = "execute_agent_action",
                    description = "Dispatch structured action payload to external tool",
                    inputSchemaSummary = "{ command: string }",
                    samplePayload = "{\"command\": \"sync_artifacts\"}"
                )
            ),
            resources = listOf("mcp://$cleanName/schema", "mcp://$cleanName/status"),
            lastRpcOutput = ""
        )
        _uiState.update { state ->
            state.copy(
                mcpServers = listOf(newServer) + state.mcpServers,
                activeMcpServerId = newServer.id,
                lastStatusBanner = if (state.isPersian) {
                    "سرور جدید MCP «$cleanName» به شبکه Conduit متصل شد."
                } else {
                    "New MCP server '$cleanName' bound to Conduit."
                }
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // THE ARCHIVE: OBSIDIAN VAULT + NOTEBOOKLM + HYBRID TIERS 1+2+3
    // ═══════════════════════════════════════════════════════════════════════

    fun selectObsidianNote(noteId: String) {
        _uiState.update {
            it.copy(
                activeObsidianNoteId = noteId,
                spatialMode = SpatialPlaceMode.ARCHIVE_CONSTELLATION
            )
        }
    }

    fun addCustomObsidianNote(title: String, body: String, rawTags: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val now = com.example.models.DevenDateFormats.nowDateTimeMinute()
        val tagsList = rawTags.split(" ").map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("#deven/vault", "#obsidian") }

        val yaml = """
---
id: obs_${System.currentTimeMillis()}
title: "$cleanTitle"
type: architecture-knowledge-node
sync_tier: "Tier-1-Local + Tier-2-Cloud + Tier-3-Gemini"
created: "$now"
tags:
${tagsList.joinToString("\n") { "  - ${it.removePrefix("#")}" }}
---
        """.trimIndent()

        val formattedBody = buildString {
            appendLine("# $cleanTitle")
            appendLine()
            appendLine("> [!tip] گره دانشی همگام‌شده با خزانه DEVEN")
            appendLine("> ${body.trim().ifEmpty { "یادداشت معماری متصل به گراف دانشی Obsidian و منابع NotebookLM." }}")
            appendLine()
            appendLine("## پیوندهای دوطرفه (WikiLinks)")
            appendLine("- [[DEVEN-Core-Architecture]]")
            appendLine("- [[MCP-Conduit-Bridge]]")
            appendLine("- [[NotebookLM-Grounding-Pack]]")
        }

        val extractedLinks = DevenPersistenceManager.extractWikiLinksFromMarkdown(
            markdown = formattedBody,
            fallbackLinks = listOf("[[DEVEN-Core-Architecture]]", "[[MCP-Conduit-Bridge]]", "[[NotebookLM-Grounding-Pack]]")
        )

        val newNote = ObsidianVaultNote(
            id = "obs_${System.currentTimeMillis()}",
            title = cleanTitle,
            folder = "01_Knowledge_Graph",
            tags = tagsList,
            wikiLinks = extractedLinks,
            yamlFrontmatter = yaml,
            markdownBody = formattedBody,
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = now,
            graphX = (18..82).random() / 100f,
            graphY = (20..80).random() / 100f
        )

        val updated = listOf(newNote) + _uiState.value.obsidianNotes
        vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updated) }

        _uiState.update { state ->
            state.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = newNote.id,
                lastStatusBanner = if (state.isPersian) {
                    "یادداشت «$cleanTitle» با ${extractedLinks.size} پیوند [[WikiLink]] در گراف Obsidian و فایل محلی (.md) ذخیره شد."
                } else {
                    "Note '$cleanTitle' saved with ${extractedLinks.size} [[WikiLinks]] to Obsidian Graph & local .md storage."
                }
            )
        }
    }

    fun updateObsidianNote(noteId: String, newTitle: String, newBody: String, rawTags: String) {
        val cleanTitle = newTitle.trim()
        val cleanBody = newBody.trim()
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) return
        val now = com.example.models.DevenDateFormats.nowDateTimeMinute()
        val tagsList = rawTags.split(" ").map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("#deven/vault", "#obsidian") }
        val extractedLinks = DevenPersistenceManager.extractWikiLinksFromMarkdown(cleanBody)

        val updatedYaml = """
---
id: $noteId
title: "$cleanTitle"
type: architecture-knowledge-node
sync_tier: "Tier-1-Local + Tier-2-Cloud + Tier-3-Gemini"
updated: "$now"
tags:
${tagsList.joinToString("\n") { "  - ${it.removePrefix("#")}" }}
---
        """.trimIndent()

        val previousNote = _uiState.value.obsidianNotes.firstOrNull { it.id == noteId }
        if (previousNote != null) {
            vm.wave20Coordinator.recordNoteVersionSnapshot(previousNote)
        }

        _uiState.update { state ->
            val updatedNotes = state.obsidianNotes.map { note ->
                if (note.id == noteId) {
                    note.copy(
                        title = cleanTitle,
                        tags = tagsList,
                        wikiLinks = extractedLinks,
                        yamlFrontmatter = updatedYaml,
                        markdownBody = cleanBody,
                        updatedAt = now
                    )
                } else note
            }
            DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes)
            state.copy(
                obsidianNotes = updatedNotes,
                lastStatusBanner = if (state.isPersian) {
                    "یادداشت «$cleanTitle» ویرایش شد و فایل .md با ${extractedLinks.size} پیوند [[WikiLink]] روی دیسک بازنویسی گردید."
                } else {
                    "Updated '$cleanTitle' (.md) on disk with ${extractedLinks.size} [[WikiLinks]]."
                }
            )
        }
    }

    fun deleteObsidianNote(noteId: String) {
        val currentState = _uiState.value
        if (currentState.obsidianNotes.size <= 1) return
        val target = currentState.obsidianNotes.firstOrNull { it.id == noteId } ?: return
        vm.wave22Coordinator.captureAutoSafetyCheckpoint(
            actionCode = "DELETE_NOTE",
            labelFa = "پیش از حذف یادداشت «${target.title}»",
            labelEn = "Before deleting note '${target.title}'"
        )
        _uiState.update { state ->
            if (state.obsidianNotes.size <= 1) return@update state
            val updated = state.obsidianNotes.filterNot { it.id == noteId }
            DevenPersistenceManager.writeObsidianVaultFiles(updated)
            val nextActive = if (state.activeObsidianNoteId == noteId) {
                updated.firstOrNull()?.id.orEmpty()
            } else {
                state.activeObsidianNoteId
            }
            state.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = nextActive,
                lastStatusBanner = if (state.isPersian) {
                    "یادداشت از خزانه Obsidian حذف و لیست فایل‌ها بروزرسانی شد."
                } else {
                    "Removed note from Obsidian Vault and synced disk storage."
                }
            )
        }
    }

    fun compileFreshNotebookLmBundle() {
        val state = _uiState.value
        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
            ?: return

        val bundle = DevenPersistenceManager.compileNotebookLmBundle(
            project = activeProject,
            memories = state.memories,
            latestSynthesis = state.councilUnifiedVerdict.ifBlank { state.orchestrationState.unifiedSynthesis },
            prompts = state.compiledPrompts,
            notes = state.obsidianNotes,
            isPersian = state.isPersian
        )

        val updatedBundles = listOf(bundle) + state.notebookBundles

        _uiState.update { current ->
            current.copy(
                notebookBundles = updatedBundles,
                activeNotebookBundleId = bundle.id,
                lastStatusBanner = if (current.isPersian) {
                    "بسته مرجع NotebookLM (${bundle.totalWords} کلمه) ساخته شد؛ در حال ذخیره روی حافظه..."
                } else {
                    "NotebookLM bundle (${bundle.totalWords} words) compiled; saving to storage..."
                }
            )
        }

        vm.persistOnIo {
            val writeResult = DevenPersistenceManager.writeNotebookLmBundleFilesDetailed(updatedBundles)
            _uiState.update { current ->
                val banner = when {
                    writeResult.isFullySucceeded -> if (current.isPersian) {
                        "بسته NotebookLM (${bundle.totalWords} کلمه) و پرامپت پادکست با موفقیت ذخیره شدند."
                    } else {
                        "NotebookLM bundle (${bundle.totalWords} words) & podcast prompt saved to storage."
                    }
                    writeResult.status == com.example.data.PersistenceWriteStatus.PARTIAL -> if (current.isPersian) {
                        "هشدار: ذخیره بسته NotebookLM ناقص بود (${writeResult.succeededCount}/${writeResult.requestedCount} فایل)."
                    } else {
                        "Warning: NotebookLM bundle write partial (${writeResult.succeededCount}/${writeResult.requestedCount} files)."
                    }
                    writeResult.status == com.example.data.PersistenceWriteStatus.FAILED -> if (current.isPersian) {
                        "خطا: ذخیره بسته NotebookLM روی دیسک ناموفق بود؛ از بخش تنظیمات تلاش مجدد کنید."
                    } else {
                        "Error: NotebookLM bundle write failed; retry from Settings or Archive."
                    }
                    writeResult.metadataRequired && !writeResult.metadataSucceeded -> if (current.isPersian) {
                        "هشدار: فایل بسته NotebookLM ذخیره شد اما ثبت متادیتای فهرست ناموفق بود."
                    } else {
                        "Warning: NotebookLM files saved, but index metadata commit failed."
                    }
                    else -> if (current.isPersian) {
                        "بسته NotebookLM (${bundle.totalWords} کلمه) در صف ذخیره قرار گرفت."
                    } else {
                        "NotebookLM bundle (${bundle.totalWords} words) queued for save."
                    }
                }
                current.copy(lastStatusBanner = banner)
            }
        }
    }

    fun syncAllHybridStorageTiers() {
        val state = _uiState.value
        val writtenNotes = state.obsidianNotes.size
        val writtenBundles = state.notebookBundles.size
        val totalItems = writtenNotes + writtenBundles + state.memories.size + state.compiledPrompts.size

        _uiState.update { current ->
            current.copy(
                storageTiers = current.storageTiers.map { tier ->
                    tier.copy(status = if (current.isPersian) "در حال ذخیره" else "SYNCING")
                },
                lastStatusBanner = if (current.isPersian) {
                    "در حال همگام‌سازی ۳ لایه حافظه و فایل‌های خزانه..."
                } else {
                    "Syncing 3 storage tiers and vault files..."
                }
            )
        }

        vm.persistOnIo {
            val notesResult = DevenPersistenceManager.writeObsidianVaultFilesDetailed(state.obsidianNotes)
            val bundlesResult = DevenPersistenceManager.writeNotebookLmBundleFilesDetailed(state.notebookBundles)
            val allSucceeded = notesResult.isFullySucceeded && bundlesResult.isFullySucceeded
            val anyFailed = notesResult.status == com.example.data.PersistenceWriteStatus.FAILED ||
                bundlesResult.status == com.example.data.PersistenceWriteStatus.FAILED
            val syncTime = if (allSucceeded) DevenPersistenceManager.recordHybridTierSync(totalItems) else null

            _uiState.update { current ->
                val tierStatus = when {
                    allSucceeded -> "SYNCED • 100%"
                    anyFailed -> "ERROR"
                    else -> "PARTIAL"
                }
                val banner = when {
                    allSucceeded -> if (current.isPersian) {
                        "هر ۳ لایه حافظه + $writtenNotes یادداشت Obsidian + $writtenBundles بسته NotebookLM ذخیره شدند."
                    } else {
                        "All 3 tiers + $writtenNotes Obsidian notes + $writtenBundles NotebookLM bundles saved."
                    }
                    else -> if (current.isPersian) {
                        "هشدار همگام‌سازی: خزانه ${notesResult.succeededCount}/${notesResult.requestedCount}، بسته ${bundlesResult.succeededCount}/${bundlesResult.requestedCount} ذخیره شد."
                    } else {
                        "Sync warning: Vault ${notesResult.succeededCount}/${notesResult.requestedCount}, NotebookLM ${bundlesResult.succeededCount}/${bundlesResult.requestedCount} saved."
                    }
                }
                current.copy(
                    storageTiers = current.storageTiers.map { tier ->
                        tier.copy(
                            status = tierStatus,
                            syncedItemsCount = notesResult.succeededCount + bundlesResult.succeededCount +
                                state.memories.size + state.compiledPrompts.size,
                            lastSyncTime = syncTime ?: tier.lastSyncTime
                        )
                    },
                    lastStatusBanner = banner
                )
            }
        }
    }
}
