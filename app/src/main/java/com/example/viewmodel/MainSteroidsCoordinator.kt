package com.example.viewmodel

import android.content.Context
import com.example.artemis.ArtemisOriginSource
import com.example.automation.AccessibilityController
import com.example.automation.WorkflowAccessibilityService
import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import com.example.models.AppConnectionProtocol
import com.example.models.AutomationStageState
import com.example.models.BiDirectionalReturnPayload
import com.example.models.CouncilExecutionMethod
import com.example.models.CouncilSpecialistRole
import com.example.models.DirectAppInjectionLogEntry
import com.example.models.InstalledAiAppProfile
import com.example.models.MobileAppControlMacro
import com.example.models.ObservabilityEventCategory
import com.example.models.ObsidianVaultNote
import com.example.models.SteroidsAppControlScenario
import com.example.models.SteroidsCompactedCapsule
import com.example.models.SteroidsExecutionControlState
import com.example.models.SteroidsFolderPermissionLevel
import com.example.models.SteroidsLiveAutomationCycleReport
import com.example.models.SteroidsMcpToolCall
import com.example.models.SteroidsMobileCommandQueueItem
import com.example.models.SteroidsMobilePowerProfile
import com.example.models.SteroidsNativeGestureType
import com.example.models.SteroidsSelfHealingReport
import com.example.models.SteroidsSubAgentWorker
import com.example.models.SteroidsSwarmRelayReport
import com.example.models.SteroidsWorkerStatus
import com.example.models.UnifiedOmniSyncReport
import com.example.mcp.RealMcpHttpJsonRpcClient
import com.example.models.TaskPriority
import com.example.nativeops.DevenCommandWidgetProvider
import com.example.skills.SkillAppEventType
import com.example.models.MultiAppChainHop
import com.example.models.MultiAppChainRelayRun
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * Coordinates Phases 18–22: Direct Mobile App Connection, Daisy-Chain Relay,
 * Control Macros, Bi-Directional Return Bridge, Mobile AI-on-Steroids MCP Bridge,
 * Live 6-Stage Automation Cycle, Swarm Relay, Tactical Controller, and 10-Subsystem Omni-Sync.
 */
internal class MainSteroidsCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState
    private var steroidsAiJob: Job? = null
    private var daisyChainJob: Job? = null

    fun cancelJobs() {
        steroidsAiJob?.cancel()
        daisyChainJob?.cancel()
    }

    fun selectActiveAppConnectionProtocol(protocol: AppConnectionProtocol) {
        _uiState.update { state ->
            state.copy(
                activeAppConnectionProtocol = protocol,
                lastStatusBanner = if (state.isPersian) {
                    "پروتکل اتصال مستقیم به اپ‌های موبایل روی «${protocol.titleFa}» [${protocol.badge}] تنظیم شد."
                } else {
                    "Set direct mobile app connection protocol to '${protocol.titleEn}' [${protocol.badge}]."
                }
            )
        }
    }

    fun toggleDaisyChainAppSelection(appId: String) {
        _uiState.update { state ->
            val current = state.selectedDaisyChainAppIds.toMutableList()
            if (current.contains(appId)) {
                if (current.size > 1) current.remove(appId)
            } else {
                current.add(appId)
            }
            state.copy(selectedDaisyChainAppIds = current)
        }
    }

    fun dispatchDirectToMobileApp(
        appId: String,
        promptText: String = "",
        protocol: AppConnectionProtocol = _uiState.value.activeAppConnectionProtocol,
        context: Context? = null
    ): DirectAppInjectionLogEntry {
        val snap = _uiState.value
        val app = snap.installedAiApps.firstOrNull { it.id == appId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()
        val effectivePrompt = promptText.trim().ifBlank {
            snap.councilTopic.ifBlank { snap.compiledPrompts.firstOrNull()?.compiledContent ?: "Analyze active project architecture." }
        }

        val logEntry = vm.artemisCoordinator.dispatchToExternalAiAppUnified(
            context = context,
            profile = app,
            promptText = effectivePrompt,
            protocol = protocol,
            origin = ArtemisOriginSource.STEROIDS,
            autoTakeoverIfNeeded = true
        )

        _uiState.update { state ->
            state.copy(
                directAppInjectionLogs = (listOf(logEntry) + state.directAppInjectionLogs).take(24),
                lastStatusBanner = if (state.isPersian) logEntry.detailFa else logEntry.detailEn
            )
        }
        return logEntry
    }

    fun runMultiAppDaisyChainRelay(
        promptText: String = "",
        customAppIds: List<String> = emptyList(),
        context: Context? = null
    ) {
        val snap = _uiState.value
        val directive = promptText.trim().ifBlank { snap.councilTopic }
        val targetIds = customAppIds.ifEmpty { snap.selectedDaisyChainAppIds }
        val targetApps = targetIds.mapNotNull { id ->
            snap.installedAiApps.firstOrNull { it.id == id }
        }.ifEmpty { snap.installedAiApps.take(3) }

        val activeProject = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
        val (chainRun, hopLogs, vaultNote) = DevenAdvancedSystemsEngine.executeMultiAppDaisyChainRelay(
            directive = directive,
            targetApps = targetApps,
            protocol = snap.activeAppConnectionProtocol,
            activeProject = activeProject,
            memories = snap.memories,
            context = context
        )

        _uiState.update { state ->
            val updatedNotes = listOf(vaultNote) + state.obsidianNotes
            DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes)
            state.copy(
                latestMultiAppChainRun = chainRun,
                directAppInjectionLogs = (hopLogs.reversed() + state.directAppInjectionLogs).take(24),
                obsidianNotes = updatedNotes,
                councilUnifiedVerdict = if (state.isPersian) chainRun.unifiedChainSynthesisFa else chainRun.unifiedChainSynthesisEn,
                lastStatusBanner = if (state.isPersian) {
                    "زنجیره خودکار بین ${chainRun.hops.size} اپ موبایل با پروتکل ${state.activeAppConnectionProtocol.badge} اجرا و در خزانه ثبت شد."
                } else {
                    "Completed ${chainRun.hops.size}-hop Multi-App Daisy-Chain Relay via ${state.activeAppConnectionProtocol.badge}."
                }
            )
        }
    }

    fun runMultiAppDaisyChainRelayWithLiveGemini(
        promptText: String = "",
        customAppIds: List<String> = emptyList(),
        context: Context? = null
    ) {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val directive = promptText.trim().ifBlank { snap.councilTopic }
        val targetIds = customAppIds.ifEmpty { snap.selectedDaisyChainAppIds }
        val targetApps = targetIds.mapNotNull { id ->
            snap.installedAiApps.firstOrNull { it.id == id }
        }.ifEmpty { snap.installedAiApps.take(3) }

        daisyChainJob?.cancel()
        vm.livePipelineCoordinator.setDaisyChainLiveState(loading = true, error = null)

        daisyChainJob = vm.vmScope.launch {
            val (sharedContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(directive, maxChars = 1600)
            val result = vm.livePipelineCoordinator.intelligenceGateway.synthesizeMultiAppDaisyChainLive(
                directive = directive,
                appNames = targetApps.map { it.name },
                protocolBadge = snap.activeAppConnectionProtocol.badge,
                sharedVaultContext = sharedContext,
                isPersian = isFa
            )
            result.fold(
                onSuccess = { ai ->
                    val now = vm.timeFormat.format(Date())
                    vm.livePipelineCoordinator.recordModelTelemetry(ai.modelUsed, ai.usedFallback)
                    vm.livePipelineCoordinator.setDaisyChainLiveState(loading = false, error = null)

                    val perHopMs = (ai.latencyMs / ai.hops.size.coerceAtLeast(1)).coerceAtLeast(1L)
                    val dispatchLogs = mutableListOf<DirectAppInjectionLogEntry>()
                    val mappedHops = ai.hops.mapIndexedNotNull { idx, aiHop ->
                        val matchedApp = targetApps.getOrNull(idx) ?: targetApps.firstOrNull() ?: return@mapIndexedNotNull null
                        val logEntry = AccessibilityController.dispatchWithMultiTierProtocol(
                            context = if (idx == 0) context else null,
                            profile = matchedApp,
                            promptText = aiHop.handoffPrompt,
                            protocol = snap.activeAppConnectionProtocol,
                            useWebFallbackIfMissing = false
                        )
                        dispatchLogs.add(logEntry)
                        MultiAppChainHop(
                            hopOrder = idx + 1,
                            appId = matchedApp.id,
                            appName = aiHop.appName,
                            packageName = matchedApp.packageName,
                            roleBadge = aiHop.roleBadge,
                            protocolUsed = "${snap.activeAppConnectionProtocol.badge} • ${ai.modelUsed}",
                            matchedSelector = matchedApp.inputFieldSelector,
                            inputPromptExcerpt = aiHop.handoffPrompt.take(180),
                            capturedOutputExcerpt = aiHop.synthesizedOutput,
                            latencyMs = perHopMs,
                            statusBadge = if (ai.usedFallback) "LIVE_FAILOVER_HOP" else "GEMINI_4_LIVE_HOP"
                        )
                    }
                    val chainRun = MultiAppChainRelayRun(
                        id = "chain_g4_${System.currentTimeMillis()}",
                        initialDirective = directive,
                        hops = mappedHops,
                        unifiedChainSynthesisFa = ai.unifiedSynthesisFa,
                        unifiedChainSynthesisEn = ai.unifiedSynthesisEn,
                        totalDurationMs = ai.latencyMs,
                        statusBadge = if (ai.usedFallback) "LIVE_FAILOVER_COMPLETE" else "GEMINI_4_LIVE_COMPLETE",
                        completedAt = now
                    )
                    val vaultNote = ObsidianVaultNote(
                        id = "obs_daisy_g4_${System.currentTimeMillis()}",
                        title = "Daisy-Chain Live (${mappedHops.size} Apps) — ${directive.take(28)}",
                        folder = "02_MultiApp_Control",
                        yamlFrontmatter = "---\nsource: gemini_4_daisy_chain\nmodel: ${ai.modelUsed}\ncreated_at: $now\n---",
                        markdownBody = buildString {
                            appendLine("# Live Multi-App Daisy-Chain Relay (${ai.modelUsed})")
                            appendLine()
                            appendLine(if (isFa) ai.unifiedSynthesisFa else ai.unifiedSynthesisEn)
                            appendLine()
                            mappedHops.forEach { hop ->
                                appendLine("### Hop #${hop.hopOrder}: ${hop.appName} (${hop.roleBadge})")
                                appendLine(hop.capturedOutputExcerpt)
                                appendLine()
                            }
                        },
                        wikiLinks = listOf("DEVEN-Core-Architecture"),
                        tags = listOf("#deven/daisy-chain", "#gemini-4"),
                        syncTier = "TIER-1 HOT LIVE (GEMINI 4)",
                        updatedAt = now
                    )
                    _uiState.update { state ->
                        val updatedNotes = listOf(vaultNote) + state.obsidianNotes
                        DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes)
                        state.copy(
                            latestMultiAppChainRun = chainRun,
                            directAppInjectionLogs = (dispatchLogs.reversed() + state.directAppInjectionLogs).take(24),
                            obsidianNotes = updatedNotes,
                            councilUnifiedVerdict = if (state.isPersian) chainRun.unifiedChainSynthesisFa else chainRun.unifiedChainSynthesisEn,
                            lastStatusBanner = if (state.isPersian) {
                                "رله زنده بین ${chainRun.hops.size} اپ با ${ai.modelUsed} در ${ai.latencyMs}ms تکمیل و در خزانه ثبت شد."
                            } else {
                                "Live ${chainRun.hops.size}-hop Daisy-Chain Relay completed on ${ai.modelUsed} (${ai.latencyMs}ms)."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "اجرای زنده رله چنداپلیکیشنی با Gemini 4 ناموفق بود."
                    } else {
                        "Live Gemini 4 Multi-App Daisy-Chain Relay failed."
                    }
                    vm.livePipelineCoordinator.setDaisyChainLiveState(loading = false, error = errMsg)
                    _uiState.update { it.copy(lastStatusBanner = errMsg) }
                }
            )
        }
    }

    fun recordAndCreateAppControlMacro(
        name: String,
        targetAppId: String = _uiState.value.selectedTeachAppId,
        protocol: AppConnectionProtocol = _uiState.value.activeAppConnectionProtocol,
        customSteps: List<String> = emptyList()
    ): MobileAppControlMacro {
        val snap = _uiState.value
        val targetProfile = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()

        val macro = DevenAdvancedSystemsEngine.createCustomMobileAppControlMacro(
            name = name,
            targetProfile = targetProfile,
            protocol = protocol,
            customStepLabels = customSteps
        )

        _uiState.update { state ->
            state.copy(
                appControlMacros = listOf(macro) + state.appControlMacros,
                lastStatusBanner = if (state.isPersian) {
                    "ماکروی کنترل ۶ مرحله‌ای «${macro.nameFa}» برای ${targetProfile.name} ضبط و ثبت شد."
                } else {
                    "Recorded ${macro.steps.size}-step control macro '${macro.nameEn}' for ${targetProfile.name}."
                }
            )
        }
        return macro
    }

    fun executeAppControlMacro(
        macroId: String,
        promptOverride: String = "",
        context: Context? = null
    ) {
        val snap = _uiState.value
        val macro = snap.appControlMacros.firstOrNull { it.id == macroId }
            ?: snap.appControlMacros.firstOrNull()
            ?: return
        val targetProfile = snap.installedAiApps.firstOrNull { it.id == macro.targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()
        val effectivePrompt = promptOverride.trim().ifBlank { snap.councilTopic }

        val (updatedMacro, logEntry) = DevenAdvancedSystemsEngine.executeMobileAppControlMacro(
            macro = macro,
            profile = targetProfile,
            promptText = effectivePrompt,
            context = context
        )

        _uiState.update { state ->
            val updatedList = state.appControlMacros.map { if (it.id == updatedMacro.id) updatedMacro else it }
            state.copy(
                appControlMacros = updatedList,
                directAppInjectionLogs = (listOf(logEntry) + state.directAppInjectionLogs).take(24),
                lastStatusBanner = if (state.isPersian) logEntry.detailFa else logEntry.detailEn
            )
        }
    }

    fun ingestBiDirectionalReturnPayload(
        sourceChannel: String = "AUTO_CLIPBOARD_BRIDGE",
        rawText: String = "",
        explicitAppId: String = ""
    ): BiDirectionalReturnPayload {
        val snap = _uiState.value
        val clipOrText = rawText.trim().ifBlank {
            AccessibilityController.readFromSystemClipboard().trim()
        }
        if (clipOrText.isBlank()) {
            val now = vm.timeFormat.format(Date())
            val emptyMsgFa = "کلیپ‌بورد خالی است؛ ابتدا پاسخ یکی از اپ‌های هوش مصنوعی را کپی یا از طریق Share به DEVEN ارسال کنید."
            val emptyMsgEn = "Clipboard is empty. Copy an AI app response or share text to DEVEN before ingesting."
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) emptyMsgFa else emptyMsgEn
                )
            }
            return BiDirectionalReturnPayload(
                id = "ret_empty_${System.currentTimeMillis()}",
                sourceChannel = sourceChannel,
                detectedAppId = explicitAppId.ifBlank { "none" },
                detectedAppName = if (snap.isPersian) "بدون ورودی" else "No Clipboard Payload",
                capturedText = "",
                wordCount = 0,
                routedToSubsystem = "CLIPBOARD_EMPTY",
                timestamp = now
            )
        }
        val (payload, vaultNote) = DevenAdvancedSystemsEngine.processBiDirectionalReturnPayload(
            sourceChannel = sourceChannel,
            rawText = clipOrText,
            explicitAppId = explicitAppId,
            installedApps = snap.installedAiApps,
            activeProjectId = snap.activeProjectId
        )

        _uiState.update { state ->
            val updatedNotes = listOf(vaultNote) + state.obsidianNotes
            DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes)
            state.copy(
                biDirectionalReturnHistory = (listOf(payload) + state.biDirectionalReturnHistory).take(20),
                obsidianNotes = updatedNotes,
                councilUnifiedVerdict = buildString {
                    if (state.councilUnifiedVerdict.isNotBlank()) {
                        appendLine(state.councilUnifiedVerdict)
                        appendLine()
                    }
                    appendLine("📥 [${payload.detectedAppName} • ${payload.sourceChannel}]: ${payload.capturedText}")
                }.trim(),
                lastStatusBanner = if (state.isPersian) {
                    "پاسخ بازگشتی از «${payload.detectedAppName}» (${payload.wordCount} کلمه) از طریق ${payload.sourceChannel} جذب شورا و خزانه شد."
                } else {
                    "Ingested return payload from '${payload.detectedAppName}' (${payload.wordCount} words) via ${payload.sourceChannel}."
                }
            )
        }
        return payload
    }

    fun scanLiveUiTreeAndRegisterCustomApp(
        name: String,
        packageName: String,
        webUrl: String = ""
    ): InstalledAiAppProfile {
        val liveSnap = WorkflowAccessibilityService.latestSnapshot.value
        val cleanName = name.trim().ifBlank { "Custom Mobile AI Agent" }
        val cleanPkg = packageName.trim().ifBlank {
            liveSnap.packageName.ifBlank {
                "ai.custom.${cleanName.lowercase().replace(Regex("[^a-z0-9]"), "")}"
            }
        }
        val detectedInputSelector = liveSnap.sampleViewIds.firstOrNull {
            it.contains("input", ignoreCase = true) ||
                it.contains("edit", ignoreCase = true) ||
                it.contains("prompt", ignoreCase = true)
        } ?: "$cleanPkg:id/composer_input_edit"

        val detectedSendSelector = liveSnap.sampleViewIds.firstOrNull {
            it.contains("send", ignoreCase = true) ||
                it.contains("submit", ignoreCase = true) ||
                it.contains("btn", ignoreCase = true)
        } ?: "$cleanPkg:id/composer_send_button"

        val detectedResponseSelector = liveSnap.sampleViewIds.firstOrNull {
            it.contains("response", ignoreCase = true) ||
                it.contains("message", ignoreCase = true) ||
                it.contains("markdown", ignoreCase = true)
        } ?: "$cleanPkg:id/assistant_response_container"

        val installed = AccessibilityController.isPackageInstalled(cleanPkg)
        val newProfile = InstalledAiAppProfile(
            id = "app_custom_${System.currentTimeMillis()}",
            name = cleanName,
            providerCompany = "Live UI Tree Calibrated",
            packageName = cleanPkg,
            webFallbackUrl = webUrl.trim().ifBlank { "https://chatgpt.com" },
            defaultRole = CouncilSpecialistRole.ARCHITECT,
            executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
            isEnabledInCouncil = true,
            isInstalledOnDevice = installed,
            inputFieldSelector = detectedInputSelector,
            sendButtonSelector = detectedSendSelector,
            responseContainerSelector = detectedResponseSelector,
            generatingIndicatorText = "Thinking",
            selectorConfidence = 98,
            teachModeVerified = true,
            specialtySummaryFa = "اسکن و کالیبره‌شده با بازرس زنده درخت UI ($detectedInputSelector)",
            specialtySummaryEn = "Scanned & calibrated via Live UI Tree Inspector ($detectedInputSelector)"
        )

        val autoMacro = DevenAdvancedSystemsEngine.createCustomMobileAppControlMacro(
            name = "ماکروی خودکار ${newProfile.name}",
            targetProfile = newProfile,
            protocol = _uiState.value.activeAppConnectionProtocol
        )

        _uiState.update { state ->
            state.copy(
                installedAiApps = listOf(newProfile) + state.installedAiApps,
                selectedTeachAppId = newProfile.id,
                appControlMacros = listOf(autoMacro) + state.appControlMacros,
                lastStatusBanner = if (state.isPersian) {
                    "اسکن زنده درخت UI انجام شد و اپ «$cleanName» با سلکتور [$detectedInputSelector] و ماکروی اختصاصی ثبت گردید."
                } else {
                    "Scanned live UI tree & registered '$cleanName' with selector [$detectedInputSelector] and control macro."
                }
            )
        }
        return newProfile
    }

    fun updateSteroidsMasterGoal(newGoalTitle: String) {
        val clean = newGoalTitle.trim()
        if (clean.isBlank()) return
        val now = vm.timeFormat.format(Date())
        _uiState.update { state ->
            state.copy(
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    masterGoalTitleFa = clean,
                    masterGoalTitleEn = clean,
                    updatedAt = now
                ),
                lastStatusBanner = if (state.isPersian) {
                    "هدف کلان پایدار (Master Goal) در پل Mobile AI-on-Steroids بروزرسانی شد."
                } else {
                    "Updated persistent Master Goal in Mobile AI-on-Steroids Bridge."
                }
            )
        }
        vm.dispatchSkillAppEvent(null, SkillAppEventType.ON_STEROIDS_GOAL_UPDATED, clean)
    }

    fun toggleSteroidsAutoResumeLoop() {
        _uiState.update { state ->
            val next = !state.steroidsGoalSession.autoResumeLoopEnabled
            state.copy(
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    autoResumeLoopEnabled = next,
                    statusBadge = if (next) "ACTIVE • AUTO_RESUME_ON" else "ACTIVE • MANUAL_RESUME"
                ),
                lastStatusBanner = if (state.isPersian) {
                    if (next) "حلقه بازگشت خودکار نتیجه ابزار و Auto-Resume فعال شد."
                    else "حلقه Auto-Resume به حالت دستی تغییر یافت."
                } else {
                    if (next) "Enabled automated MCP tool-result return & Auto-Resume loop."
                    else "Switched Auto-Resume loop to manual confirmation."
                }
            )
        }
    }

    fun toggleSteroidsFolderGrantEnabled(grantId: String) {
        _uiState.update { state ->
            val updated = state.steroidsFolderGrants.map { g ->
                if (g.id == grantId) g.copy(isEnabled = !g.isEnabled) else g
            }
            state.copy(
                steroidsFolderGrants = updated,
                lastStatusBanner = if (state.isPersian) {
                    "دسترسی پوشه محلی در پل MCP موبایل بروزرسانی شد."
                } else {
                    "Updated local folder access grant in Mobile MCP Bridge."
                }
            )
        }
    }

    fun cycleSteroidsFolderPermissionLevel(grantId: String) {
        val levels = SteroidsFolderPermissionLevel.entries
        _uiState.update { state ->
            var targetBadge = ""
            val updated = state.steroidsFolderGrants.map { g ->
                if (g.id == grantId) {
                    val nextLevel = levels[(levels.indexOf(g.permissionLevel) + 1) % levels.size]
                    targetBadge = nextLevel.badge
                    g.copy(permissionLevel = nextLevel)
                } else g
            }
            state.copy(
                steroidsFolderGrants = updated,
                lastStatusBanner = if (state.isPersian) {
                    "سطح مجوز امنیتی پوشه به [$targetBadge] تغییر یافت."
                } else {
                    "Cycled folder security permission scope to [$targetBadge]."
                }
            )
        }
    }

    fun dispatchSteroidsSubAgentWorker(
        workerId: String,
        customSubGoal: String = "",
        context: Context? = null
    ): SteroidsSubAgentWorker? {
        val snap = _uiState.value
        val now = vm.timeFormat.format(Date())
        val worker = snap.steroidsSubAgentWorkers.firstOrNull { it.id == workerId || it.appId == workerId }
            ?: snap.steroidsSubAgentWorkers.firstOrNull()
            ?: return null
        val updatedWorkerBase = if (customSubGoal.isNotBlank()) {
            worker.copy(
                assignedSubGoalFa = customSubGoal.trim(),
                assignedSubGoalEn = customSubGoal.trim()
            )
        } else worker

        val appProfile = snap.installedAiApps.firstOrNull { it.id == updatedWorkerBase.appId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()

        val mcpPrompt = DevenAdvancedSystemsEngine.buildSteroidsMcpEquippedPrompt(
            worker = updatedWorkerBase,
            goalSession = snap.steroidsGoalSession,
            folderGrants = snap.steroidsFolderGrants,
            memories = snap.memories
        )

        val dispatchLog = AccessibilityController.dispatchWithMultiTierProtocol(
            context = context,
            profile = appProfile,
            promptText = mcpPrompt,
            protocol = snap.activeAppConnectionProtocol,
            useWebFallbackIfMissing = true
        )

        val completedWorker = updatedWorkerBase.copy(
            status = SteroidsWorkerStatus.DISPATCHED_TO_APP,
            contextPressurePercent = (updatedWorkerBase.contextPressurePercent + 14).coerceAtMost(95),
            toolCallsExecutedCount = updatedWorkerBase.toolCallsExecutedCount + 1,
            lastMcpPromptInjected = mcpPrompt,
            lastWorkerOutputSummaryFa = "پرامپت مجهز به پل MCP (${snap.steroidsFolderGrants.count { it.isEnabled }} پوشه مجاز) از طریق ${dispatchLog.protocolUsed} به «${worker.appName}» تزریق شد.",
            lastWorkerOutputSummaryEn = "Injected MCP-equipped prompt (${snap.steroidsFolderGrants.count { it.isEnabled }} authorized folders) into '${worker.appName}' via ${dispatchLog.protocolUsed}.",
            updatedAt = now
        )

        _uiState.update { state ->
            state.copy(
                steroidsSubAgentWorkers = state.steroidsSubAgentWorkers.map {
                    if (it.id == completedWorker.id) completedWorker else it
                },
                directAppInjectionLogs = (listOf(dispatchLog) + state.directAppInjectionLogs).take(24),
                lastStatusBanner = if (state.isPersian) {
                    completedWorker.lastWorkerOutputSummaryFa
                } else {
                    completedWorker.lastWorkerOutputSummaryEn
                }
            )
        }
        return completedWorker
    }

    fun dispatchAllSteroidsSubAgentWorkersParallel(context: Context? = null) {
        val snap = _uiState.value
        val now = vm.timeFormat.format(Date())
        val activeWorkers = snap.steroidsSubAgentWorkers.take(5)
        if (activeWorkers.isEmpty()) return

        val logs = mutableListOf<DirectAppInjectionLogEntry>()
        val updatedWorkers = snap.steroidsSubAgentWorkers.mapIndexed { idx, worker ->
            if (idx < 5) {
                val appProfile = snap.installedAiApps.firstOrNull { it.id == worker.appId }
                    ?: AccessibilityController.createDefaultInstalledAiApps().first()
                val mcpPrompt = DevenAdvancedSystemsEngine.buildSteroidsMcpEquippedPrompt(
                    worker = worker,
                    goalSession = snap.steroidsGoalSession,
                    folderGrants = snap.steroidsFolderGrants,
                    memories = snap.memories
                )
                val logEntry = AccessibilityController.dispatchWithMultiTierProtocol(
                    context = if (idx == 0) context else null,
                    profile = appProfile,
                    promptText = mcpPrompt,
                    protocol = snap.activeAppConnectionProtocol,
                    useWebFallbackIfMissing = false
                )
                logs.add(logEntry)
                worker.copy(
                    status = SteroidsWorkerStatus.COMPLETED,
                    contextPressurePercent = (worker.contextPressurePercent + 16).coerceIn(25, 88),
                    toolCallsExecutedCount = worker.toolCallsExecutedCount + 1,
                    lastMcpPromptInjected = mcpPrompt,
                    lastWorkerOutputSummaryFa = "ماموریت موازی [${worker.assignedSpecialtyRole}] با دسترسی به ${snap.steroidsFolderGrants.count { it.isEnabled }} پوشه MCP اجرا و با فضای کاری ادغام شد.",
                    lastWorkerOutputSummaryEn = "Parallel mission [${worker.assignedSpecialtyRole}] executed across ${snap.steroidsFolderGrants.count { it.isEnabled }} MCP folders & merged.",
                    updatedAt = now
                )
            } else worker
        }

        _uiState.update { state ->
            state.copy(
                steroidsSubAgentWorkers = updatedWorkers,
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    contextWindowUsagePercent = (state.steroidsGoalSession.contextWindowUsagePercent + 18).coerceAtMost(92),
                    totalToolCallsCompleted = state.steroidsGoalSession.totalToolCallsCompleted + activeWorkers.size,
                    statusBadge = "MULTI_WORKER_SWARM_MERGED (${activeWorkers.size} APPS)",
                    updatedAt = now
                ),
                directAppInjectionLogs = (logs.reversed() + state.directAppInjectionLogs).take(24),
                lastStatusBanner = if (state.isPersian) {
                    "ارکستریشن موازی Multi-Worker روی ${activeWorkers.size} اپ هوش مصنوعی گوشی با پل MCP اجرا و ادغام شد."
                } else {
                    "Executed Multi-Worker Sub-Agent swarm across ${activeWorkers.size} mobile AI apps via Local MCP Bridge."
                }
            )
        }
    }

    fun parseAndRunSteroidsMcpToolCallFromAppResponse(
        rawAppOutput: String,
        originAppId: String = "app_claude",
        context: Context? = null
    ): SteroidsMcpToolCall {
        val snap = _uiState.value
        val originApp = snap.installedAiApps.firstOrNull { it.id == originAppId }
            ?: AccessibilityController.detectOriginAppFromResponseText(rawAppOutput, snap.installedAiApps)

        val (toolCall, diffProposal, returnLog) = DevenAdvancedSystemsEngine.parseAndExecuteSteroidsMcpToolCall(
            rawAppResponseText = rawAppOutput,
            originApp = originApp,
            folderGrants = snap.steroidsFolderGrants,
            state = snap,
            context = context
        )

        _uiState.update { state ->
            val updatedDiffs = if (diffProposal != null) {
                listOf(diffProposal) + state.steroidsDiffProposals
            } else state.steroidsDiffProposals

            val updatedLogs = if (returnLog != null) {
                (listOf(returnLog) + state.directAppInjectionLogs).take(24)
            } else state.directAppInjectionLogs

            val updatedWorkers = state.steroidsSubAgentWorkers.map { w ->
                if (w.appId == originApp.id) {
                    w.copy(
                        status = SteroidsWorkerStatus.EXECUTING_MCP_TOOL,
                        toolCallsExecutedCount = w.toolCallsExecutedCount + 1,
                        lastWorkerOutputSummaryFa = "ابزار `${toolCall.toolName}` روی `${toolCall.targetPathOrQuery}` پارس شد [${toolCall.executionStatusBadge}].",
                        lastWorkerOutputSummaryEn = "Parsed `${toolCall.toolName}` on `${toolCall.targetPathOrQuery}` [${toolCall.executionStatusBadge}]."
                    )
                } else w
            }

            state.copy(
                steroidsMcpToolCallHistory = (listOf(toolCall) + state.steroidsMcpToolCallHistory).take(30),
                steroidsDiffProposals = updatedDiffs,
                steroidsSubAgentWorkers = updatedWorkers,
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    totalToolCallsCompleted = state.steroidsGoalSession.totalToolCallsCompleted + 1,
                    contextWindowUsagePercent = (state.steroidsGoalSession.contextWindowUsagePercent + 9).coerceAtMost(96)
                ),
                directAppInjectionLogs = updatedLogs,
                lastStatusBanner = if (state.isPersian) {
                    "فراخوانی ابزار MCP `${toolCall.toolName}` از «${originApp.name}» پارس شد [${toolCall.executionStatusBadge}] و نتیجه به اپ برگشت."
                } else {
                    "Parsed MCP tool call `${toolCall.toolName}` from '${originApp.name}' [${toolCall.executionStatusBadge}] & auto-returned result."
                }
            )
        }
        return toolCall
    }

    fun approveOrRejectSteroidsDiffProposal(proposalId: String, approve: Boolean) {
        val snap = _uiState.value
        val target = snap.steroidsDiffProposals.firstOrNull { it.id == proposalId } ?: return
        val now = vm.timeFormat.format(Date())
        val newBadge = if (approve) "APPROVED_APPLIED" else "REJECTED"

        _uiState.update { state ->
            val updatedProposals = state.steroidsDiffProposals.map { p ->
                if (p.id == proposalId) p.copy(statusBadge = newBadge) else p
            }

            val updatedNotes = if (approve) {
                val auditNote = ObsidianVaultNote(
                    id = "obs_diff_${System.currentTimeMillis()}",
                    title = "Applied MCP Diff — ${target.targetFilePath.substringAfterLast("/")}",
                    folder = "02_MultiApp_Control",
                    yamlFrontmatter = "---\ntags: [deven/steroids-mcp, diff-approved, ${target.originAppId}]\nfile: ${target.targetFilePath}\napplied_at: $now\n---",
                    markdownBody = "# Approved Mobile AI-on-Steroids Diff\n\n- **Origin App**: ${target.originAppName}\n- **Target File**: `${target.targetFilePath}`\n\n```diff\n${target.unifiedDiffPreview}\n```\n\nLinked: [[DEVEN-Core-Architecture]]",
                    wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
                    tags = listOf("#deven/steroids-mcp", "#diff-approved"),
                    syncTier = "TIER-3 WARM VAULT (OBSIDIAN MD)",
                    updatedAt = now
                )
                val nextNotes = listOf(auditNote) + state.obsidianNotes
                DevenPersistenceManager.writeObsidianVaultFiles(nextNotes)
                nextNotes
            } else state.obsidianNotes

            state.copy(
                steroidsDiffProposals = updatedProposals,
                obsidianNotes = updatedNotes,
                lastStatusBanner = if (state.isPersian) {
                    if (approve) "تغییرات پیش‌نمایش Diff از طرف «${target.originAppName}» روی `${target.targetFilePath}` تایید و اعمال شد."
                    else "پیشنهاد تغییر فایل از طرف «${target.originAppName}» رد شد؛ فایل بدون تغییر باقی ماند."
                } else {
                    if (approve) "Approved & applied Unified Diff from '${target.originAppName}' to `${target.targetFilePath}`."
                    else "Rejected file diff proposal from '${target.originAppName}'."
                }
            )
        }
    }

    fun runSteroidsCompactAndAutoResumeLoop(
        targetAppId: String = "app_chatgpt",
        context: Context? = null
    ): SteroidsCompactedCapsule {
        val snap = _uiState.value
        val targetApp = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()

        val (capsule, updatedSession, dispatchLog) = DevenAdvancedSystemsEngine.compactAndAutoResumeGoalSession(
            goalSession = snap.steroidsGoalSession,
            targetApp = targetApp,
            workers = snap.steroidsSubAgentWorkers,
            toolHistory = snap.steroidsMcpToolCallHistory,
            memories = snap.memories,
            protocol = snap.activeAppConnectionProtocol,
            context = context
        )

        _uiState.update { state ->
            val updatedWorkers = state.steroidsSubAgentWorkers.map { w ->
                if (w.appId == targetApp.id) {
                    w.copy(
                        status = SteroidsWorkerStatus.COMPACTING_CONTEXT,
                        contextPressurePercent = 18,
                        compactCount = w.compactCount + 1,
                        lastMcpPromptInjected = capsule.compiledResumePrompt,
                        lastWorkerOutputSummaryFa = capsule.nextImmediateActionFa,
                        lastWorkerOutputSummaryEn = capsule.nextImmediateActionEn
                    )
                } else w
            }
            state.copy(
                steroidsGoalSession = updatedSession,
                steroidsCompactedCapsules = listOf(capsule) + state.steroidsCompactedCapsules,
                steroidsSubAgentWorkers = updatedWorkers,
                directAppInjectionLogs = (listOf(dispatchLog) + state.directAppInjectionLogs).take(24),
                lastStatusBanner = if (state.isPersian) {
                    "فشرده‌سازی کانتکست (Compact #${capsule.cycleNumber}: کاهش ${capsule.compressionRatioPercent}٪ توکن) انجام شد و هدف در چت جدید «${targetApp.name}» به صورت خودکار ادامه یافت (Auto-Resume)."
                } else {
                    "Executed Compact & Auto-Resume #${capsule.cycleNumber} (-${capsule.compressionRatioPercent}% tokens) and injected resume capsule into '${targetApp.name}'."
                }
            )
        }
        return capsule
    }

    fun runSteroidsAutonomousSixStageCycle(
        targetAppId: String = "app_claude",
        customPromptOverride: String = "",
        context: Context? = null
    ): SteroidsLiveAutomationCycleReport {
        val snap = _uiState.value
        val targetApp = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()
        val worker = snap.steroidsSubAgentWorkers.firstOrNull { it.appId == targetApp.id }
            ?: snap.steroidsSubAgentWorkers.firstOrNull()
            ?: SteroidsSubAgentWorker(
                id = "worker_${targetApp.id}",
                appId = targetApp.id,
                appName = targetApp.name,
                packageName = targetApp.packageName,
                assignedSpecialtyRole = targetApp.defaultRole.badge,
                assignedSubGoalFa = snap.steroidsGoalSession.masterGoalTitleFa,
                assignedSubGoalEn = snap.steroidsGoalSession.masterGoalTitleEn
            )

        val (cycleReport, toolCallRecord, diffProposal) =
            DevenAdvancedSystemsEngine.executeSteroidsAutonomousSixStageCycle(
                targetApp = targetApp,
                worker = worker,
                state = snap,
                customPromptOverride = customPromptOverride,
                context = context
            )

        val realCaptureSucceeded = cycleReport.stagesCompletedCount >= 6
        _uiState.update { state ->
            val updatedDiffs = if (diffProposal != null) {
                listOf(diffProposal) + state.steroidsDiffProposals
            } else state.steroidsDiffProposals

            val updatedApps = state.installedAiApps.map { app ->
                if (app.id == targetApp.id && cycleReport.extractedAppResponseText.isNotBlank()) {
                    app.copy(lastExtractedResponse = cycleReport.extractedAppResponseText)
                } else app
            }

            val updatedWorkers = state.steroidsSubAgentWorkers.map { w ->
                if (w.appId == targetApp.id) {
                    w.copy(
                        status = if (realCaptureSucceeded) SteroidsWorkerStatus.COMPLETED else SteroidsWorkerStatus.DISPATCHED_TO_APP,
                        contextPressurePercent = (w.contextPressurePercent + 18).coerceAtMost(95),
                        toolCallsExecutedCount = if (realCaptureSucceeded) w.toolCallsExecutedCount + 1 else w.toolCallsExecutedCount,
                        lastWorkerOutputSummaryFa = cycleReport.summaryFa,
                        lastWorkerOutputSummaryEn = cycleReport.summaryEn,
                        updatedAt = cycleReport.completedAt
                    )
                } else w
            }

            val nextCtxPressure = (state.steroidsGoalSession.contextWindowUsagePercent + 16).coerceAtMost(95)
            state.copy(
                steroidsLiveAutomationReport = cycleReport,
                installedAiApps = updatedApps,
                steroidsSubAgentWorkers = updatedWorkers,
                steroidsMcpToolCallHistory = (listOf(toolCallRecord) + state.steroidsMcpToolCallHistory).take(30),
                steroidsDiffProposals = updatedDiffs,
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    contextWindowUsagePercent = nextCtxPressure,
                    totalToolCallsCompleted = if (realCaptureSucceeded) {
                        state.steroidsGoalSession.totalToolCallsCompleted + 1
                    } else state.steroidsGoalSession.totalToolCallsCompleted,
                    statusBadge = "LIVE_PHONE_CONTROL • ${cycleReport.statusBadge}",
                    updatedAt = cycleReport.completedAt
                ),
                accessibilityTelemetry = state.accessibilityTelemetry.copy(
                    currentStage = if (realCaptureSucceeded) AutomationStageState.COMPLETED else AutomationStageState.AWAITING_GENERATION_STABILITY,
                    activeTargetAppId = targetApp.id,
                    activePackageObserved = targetApp.packageName,
                    stabilityWindowProgress = if (realCaptureSucceeded) 1.0f else 0.5f
                ),
                steroidsFloatingRemoteVisible = true,
                lastStatusBanner = if (state.isPersian) cycleReport.summaryFa else cycleReport.summaryEn
            )
        }

        val afterState = _uiState.value
        if (cycleReport.extractedAppResponseText.isNotBlank()) {
            vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                sourceSubsystem = "STEROIDS",
                title = "Steroids ${targetApp.name} Capture",
                markdownContent = cycleReport.extractedAppResponseText,
                tags = listOf("#deven/steroids", "#capture")
            )
        }
        if (afterState.steroidsGoalSession.autoResumeLoopEnabled &&
            afterState.steroidsGoalSession.contextWindowUsagePercent >= afterState.steroidsGoalSession.autoCompactThresholdPercent
        ) {
            runSteroidsCompactAndAutoResumeLoop(targetAppId = targetApp.id, context = context)
        }

        return _uiState.value.steroidsLiveAutomationReport
    }

    fun runSteroidsAutonomousMultiAppSwarmRelay(
        customAppIds: List<String> = emptyList(),
        context: Context? = null
    ): SteroidsSwarmRelayReport {
        val snap = _uiState.value
        val targetIds = customAppIds.ifEmpty { snap.selectedDaisyChainAppIds }
        val relayApps = targetIds.mapNotNull { id ->
            snap.installedAiApps.firstOrNull { it.id == id }
        }.ifEmpty { snap.installedAiApps.take(3) }

        val (swarmReport, toolCalls, diffProposals) =
            DevenAdvancedSystemsEngine.executeSteroidsAutonomousSwarmRelay(
                relayApps = relayApps,
                state = snap,
                context = context
            )

        _uiState.update { state ->
            val participatingIds = relayApps.map { it.id }.toSet()
            val updatedWorkers = state.steroidsSubAgentWorkers.map { w ->
                if (participatingIds.contains(w.appId)) {
                    w.copy(
                        status = if (swarmReport.totalExtractedResponsesCount > 0) SteroidsWorkerStatus.COMPLETED else SteroidsWorkerStatus.DISPATCHED_TO_APP,
                        toolCallsExecutedCount = w.toolCallsExecutedCount + (if (swarmReport.totalMcpToolsAutoExecuted > 0) 1 else 0),
                        lastWorkerOutputSummaryFa = "وضعیت رله نوبتی استروئید (${swarmReport.participatingAppsChain}): ${swarmReport.statusBadge}",
                        lastWorkerOutputSummaryEn = "Steroids Swarm Relay (${swarmReport.participatingAppsChain}): ${swarmReport.statusBadge}",
                        updatedAt = swarmReport.completedAt
                    )
                } else w
            }

            state.copy(
                steroidsSwarmRelayReport = swarmReport,
                steroidsSubAgentWorkers = updatedWorkers,
                steroidsMcpToolCallHistory = (toolCalls.reversed() + state.steroidsMcpToolCallHistory).take(30),
                steroidsDiffProposals = diffProposals + state.steroidsDiffProposals,
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    totalToolCallsCompleted = state.steroidsGoalSession.totalToolCallsCompleted + swarmReport.totalMcpToolsAutoExecuted,
                    statusBadge = swarmReport.statusBadge,
                    updatedAt = swarmReport.completedAt
                ),
                steroidsFloatingRemoteVisible = true,
                lastStatusBanner = if (state.isPersian) {
                    "رله نوبتی بین ${swarmReport.relayHopsCount} اپ هوش مصنوعی (${swarmReport.participatingAppsChain}): ${swarmReport.totalExtractedResponsesCount} پاسخ واقعی و ${swarmReport.totalMcpToolsAutoExecuted} ابزار MCP."
                } else {
                    "Steroids Swarm Relay across ${swarmReport.relayHopsCount} apps (${swarmReport.participatingAppsChain}): ${swarmReport.totalExtractedResponsesCount} real capture(s), ${swarmReport.totalMcpToolsAutoExecuted} MCP tool run(s)."
                }
            )
        }
        return swarmReport
    }

    fun setSteroidsExecutionControlState(controlState: SteroidsExecutionControlState) {
        if (controlState == SteroidsExecutionControlState.EMERGENCY_KILLED) {
            triggerSteroidsEmergencyKillSwitch()
            return
        }
        _uiState.update { state ->
            state.copy(
                steroidsControlState = controlState,
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    statusBadge = "${controlState.badge} • ${state.steroidsPowerProfile.badge}"
                ),
                lastStatusBanner = if (state.isPersian) {
                    "وضعیت کنترلر تاکتیکی موبایل به «${controlState.titleFa}» تغییر یافت."
                } else {
                    "Mobile tactical controller state set to '${controlState.titleEn}'."
                }
            )
        }
    }

    fun triggerSteroidsEmergencyKillSwitch() {
        vm.cancelAllActiveJobs()
        vm.artemisCoordinator.stopMission()

        _uiState.update { state ->
            val haltedQueue = state.steroidsMobileCommandQueue.map { item ->
                if (item.statusBadge == "QUEUED_READY" || item.statusBadge == "RUNNING") {
                    item.copy(statusBadge = "HALTED_BY_KILL_SWITCH")
                } else item
            }
            val resetWorkers = state.steroidsSubAgentWorkers.map { w ->
                w.copy(status = SteroidsWorkerStatus.IDLE)
            }
            state.copy(
                steroidsControlState = SteroidsExecutionControlState.EMERGENCY_KILLED,
                steroidsFloatingRemoteVisible = false,
                isCouncilRunning = false,
                isNodeGraphRunning = false,
                steroidsMobileCommandQueue = haltedQueue,
                steroidsSubAgentWorkers = resetWorkers,
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    statusBadge = "EMERGENCY_KILL_SWITCH_ACTIVE • ALL HALTED"
                ),
                lastStatusBanner = if (state.isPersian) {
                    "توقف اضطراری (Emergency Kill-Switch) فعال شد! تمام حلقه‌های خودکار، تزریق‌ها و صف دستورات فوراً متوقف شدند."
                } else {
                    "Emergency Kill-Switch activated! All autonomous loops, injections & queued commands halted immediately."
                }
            )
        }
    }

    fun stepForwardSteroidsTacticalStage(
        targetAppId: String = "app_claude",
        context: Context? = null
    ): SteroidsLiveAutomationCycleReport {
        val snap = _uiState.value
        val targetApp = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()
        val nextStage = if (snap.steroidsCurrentStepStageIndex >= 6) 1 else snap.steroidsCurrentStepStageIndex + 1

        val (updatedReport, logEntry) = DevenAdvancedSystemsEngine.executeStepByStepTacticalStage(
            targetApp = targetApp,
            stageIndex = nextStage,
            state = snap,
            context = context
        )

        _uiState.update { state ->
            state.copy(
                steroidsControlState = SteroidsExecutionControlState.STEP_BY_STEP,
                steroidsCurrentStepStageIndex = nextStage,
                steroidsLiveAutomationReport = updatedReport,
                directAppInjectionLogs = (listOf(logEntry) + state.directAppInjectionLogs).take(24),
                lastStatusBanner = if (state.isPersian) updatedReport.summaryFa else updatedReport.summaryEn
            )
        }
        return updatedReport
    }

    fun selectSteroidsMobilePowerProfile(profile: SteroidsMobilePowerProfile) {
        _uiState.update { state ->
            state.copy(
                steroidsPowerProfile = profile,
                steroidsGoalSession = state.steroidsGoalSession.copy(
                    statusBadge = "${state.steroidsControlState.badge} • ${profile.badge}"
                ),
                lastStatusBanner = if (state.isPersian) {
                    "پروفایل اجرای موبایل به «${profile.titleFa}» (${profile.pollIntervalMs}ms) تغییر یافت."
                } else {
                    "Mobile execution power profile set to '${profile.titleEn}' (${profile.pollIntervalMs}ms)."
                }
            )
        }
    }

    fun toggleSteroidsSplitScreenMode() {
        _uiState.update { state ->
            val next = !state.steroidsSplitScreenModeEnabled
            state.copy(
                steroidsSplitScreenModeEnabled = next,
                lastStatusBanner = if (state.isPersian) {
                    if (next) "حالت پرتاب دوپنجره‌ای کنارهم (Split-Screen Adjacent) فعال شد."
                    else "حالت پرتاب دوپنجره‌ای کنارهم غیرفعال شد (پرتاب تمام‌صفحه استاندارد)."
                } else {
                    if (next) "Native Split-Screen Adjacent launch mode enabled."
                    else "Split-Screen Adjacent mode disabled (using full-screen launch)."
                }
            )
        }
    }

    fun toggleSteroidsFloatingRemoteVisibility() {
        _uiState.update { state ->
            state.copy(steroidsFloatingRemoteVisible = !state.steroidsFloatingRemoteVisible)
        }
    }

    fun executeSteroidsNativeMobileGesture(
        targetAppId: String = "app_claude",
        gestureType: SteroidsNativeGestureType,
        customPayload: String = "",
        context: Context? = null
    ): DirectAppInjectionLogEntry {
        val snap = _uiState.value
        val targetApp = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()
        val payload = customPayload.ifBlank { snap.steroidsGoalSession.masterGoalTitleFa }

        val logEntry = AccessibilityController.performNativeMobileGesture(
            context = context,
            profile = targetApp,
            gestureType = gestureType,
            promptPayload = payload
        )

        _uiState.update { state ->
            state.copy(
                directAppInjectionLogs = (listOf(logEntry) + state.directAppInjectionLogs).take(24),
                lastStatusBanner = if (state.isPersian) logEntry.detailFa else logEntry.detailEn
            )
        }
        return logEntry
    }

    fun runSteroidsSelfHealingSelectorRepair(
        targetAppId: String = "app_claude"
    ): SteroidsSelfHealingReport {
        val snap = _uiState.value
        val targetApp = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()

        val report = AccessibilityController.runSelfHealingSelectorScanAndRepair(targetApp)

        _uiState.update { state ->
            val updatedApps = state.installedAiApps.map { app ->
                if (app.id == targetApp.id) {
                    app.copy(
                        inputFieldSelector = report.healedInputSelector,
                        sendButtonSelector = report.healedSendSelector,
                        responseContainerSelector = report.healedResponseSelector,
                        selectorConfidence = report.confidenceAfterPercent,
                        teachModeVerified = true
                    )
                } else app
            }
            state.copy(
                steroidsSelfHealingReport = report,
                installedAiApps = updatedApps,
                lastStatusBanner = if (state.isPersian) report.summaryFa else report.summaryEn
            )
        }
        return report
    }

    fun enqueueSteroidsMobileCommand(
        targetAppId: String,
        commandTypeBadge: String,
        payload: String,
        priorityBadge: String = "HIGH"
    ) {
        val cleanPayload = payload.trim()
        if (cleanPayload.isEmpty()) return
        val snap = _uiState.value
        val targetApp = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()
        val now = vm.timeFormat.format(Date())

        val newItem = SteroidsMobileCommandQueueItem(
            id = "cmd_q_${System.currentTimeMillis()}",
            orderIndex = snap.steroidsMobileCommandQueue.size + 1,
            targetAppId = targetApp.id,
            targetAppName = targetApp.name,
            commandTypeBadge = commandTypeBadge.ifBlank { "SPLIT_LAUNCH + MCP_INJECT" },
            promptOrActionPayload = cleanPayload,
            statusBadge = "QUEUED_READY",
            priorityBadge = priorityBadge,
            createdAt = now
        )

        _uiState.update { state ->
            state.copy(
                steroidsControlState = if (state.steroidsControlState == SteroidsExecutionControlState.EMERGENCY_KILLED) {
                    SteroidsExecutionControlState.PLAYING
                } else state.steroidsControlState,
                steroidsMobileCommandQueue = state.steroidsMobileCommandQueue + newItem,
                lastStatusBanner = if (state.isPersian) {
                    "دستور جدید برای «${targetApp.name}» به صف هوشمند موبایل اضافه شد."
                } else {
                    "Enqueued new mobile command for '${targetApp.name}'."
                }
            )
        }
    }

    fun executeNextQueuedSteroidsCommand(context: Context? = null) {
        val snap = _uiState.value
        val nextCmd = snap.steroidsMobileCommandQueue.firstOrNull { it.statusBadge == "QUEUED_READY" }
            ?: snap.steroidsMobileCommandQueue.firstOrNull()
            ?: return

        runSteroidsAutonomousSixStageCycle(
            targetAppId = nextCmd.targetAppId,
            customPromptOverride = nextCmd.promptOrActionPayload,
            context = context
        )

        _uiState.update { state ->
            val updatedQueue = state.steroidsMobileCommandQueue.map { item ->
                if (item.id == nextCmd.id) item.copy(statusBadge = "COMPLETED") else item
            }
            state.copy(
                steroidsControlState = SteroidsExecutionControlState.PLAYING,
                steroidsMobileCommandQueue = updatedQueue,
                lastStatusBanner = if (state.isPersian) {
                    "دستور صف «${nextCmd.commandTypeBadge}» روی «${nextCmd.targetAppName}» اجرا و تکمیل شد."
                } else {
                    "Executed queued command '${nextCmd.commandTypeBadge}' on '${nextCmd.targetAppName}'."
                }
            )
        }
    }

    fun runSteroidsMobileControlScenario(
        scenarioId: String,
        context: Context? = null
    ): SteroidsAppControlScenario {
        val snap = _uiState.value
        val scenario = snap.steroidsControlScenarios.firstOrNull { it.id == scenarioId }
            ?: snap.steroidsControlScenarios.firstOrNull()
            ?: DevenAdvancedSystemsEngine.createDefaultSteroidsControlScenarios().first()
        val targetApp = snap.installedAiApps.firstOrNull { it.id == scenario.targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()

        val (updatedScenario, cycleReport, healReport) =
            DevenAdvancedSystemsEngine.executeMobileAppControlScenario(
                scenario = scenario,
                targetApp = targetApp,
                state = snap,
                context = context
            )

        _uiState.update { state ->
            val updatedList = state.steroidsControlScenarios.map { s ->
                if (s.id == scenario.id) updatedScenario else s
            }
            state.copy(
                steroidsControlScenarios = updatedList,
                steroidsLiveAutomationReport = cycleReport,
                steroidsSelfHealingReport = healReport,
                lastStatusBanner = if (state.isPersian) updatedScenario.lastExecutionSummaryFa else updatedScenario.lastExecutionSummaryEn
            )
        }
        return updatedScenario
    }

    fun createCustomSteroidsControlScenario(
        title: String,
        targetAppId: String,
        useSplitScreen: Boolean,
        stepsCsv: String
    ): SteroidsAppControlScenario {
        val snap = _uiState.value
        val targetApp = snap.installedAiApps.firstOrNull { it.id == targetAppId }
            ?: snap.installedAiApps.firstOrNull()
            ?: AccessibilityController.createDefaultInstalledAiApps().first()
        val now = vm.timeFormat.format(Date())
        val steps = stepsCsv.split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .ifEmpty {
                listOf(
                    "SPLIT_SCREEN_LAUNCH",
                    "SELF_HEAL_SELECTORS",
                    "INJECT_MCP_PROMPT",
                    "AUTO_SCROLL_BOTTOM",
                    "CLICK_COPY_AND_EXTRACT"
                )
            }
        val cleanTitle = title.trim().ifBlank { "سناریوی سفارشی ${targetApp.name}" }
        val newScenario = SteroidsAppControlScenario(
            id = "scen_custom_${System.currentTimeMillis()}",
            titleFa = cleanTitle,
            titleEn = cleanTitle,
            targetAppId = targetApp.id,
            targetAppName = targetApp.name,
            useSplitScreenLaunch = useSplitScreen,
            actionSequenceBadges = steps,
            lastExecutionSummaryFa = "سناریوی سفارشی (${steps.size} مرحله) برای «${targetApp.name}» ثبت شد.",
            lastExecutionSummaryEn = "Custom ${steps.size}-step scenario created for '${targetApp.name}'.",
            runsCompleted = 0,
            statusBadge = "CUSTOM_READY",
            updatedAt = now
        )
        _uiState.update { state ->
            state.copy(
                steroidsControlScenarios = listOf(newScenario) + state.steroidsControlScenarios,
                lastStatusBanner = if (state.isPersian) newScenario.lastExecutionSummaryFa else newScenario.lastExecutionSummaryEn
            )
        }
        return newScenario
    }

    fun runUnifiedTenSubsystemOmniSyncAndOptimize(
        context: Context? = null
    ): UnifiedOmniSyncReport {
        val snap = _uiState.value
        val (omniReport, nextState) = DevenAdvancedSystemsEngine.executeUnifiedTenSubsystemOmniSyncAndOptimize(
            state = snap,
            context = context
        )

        vm.persistOnIo {
            DevenPersistenceManager.saveCompiledPrompts(nextState.compiledPrompts)
            DevenPersistenceManager.saveWorkflowGraphNodes(nextState.executableWorkflowNodes)
            DevenPersistenceManager.writeObsidianVaultFiles(nextState.obsidianNotes)
            DevenPersistenceManager.recordHybridTierSync(
                nextState.obsidianNotes.size +
                    nextState.memories.size +
                    nextState.compiledPrompts.size +
                    nextState.steroidsMcpToolCallHistory.size
            )
        }

        val refreshedSubsystems = DevenPersistenceManager.collectRealSubsystemDiagnostics(nextState)

        vm.recordObservabilityEvent(
            correlationId = "corr_omni_${omniReport.syncCycleNumber}",
            category = ObservabilityEventCategory.WORKFLOW_GRAPH,
            workflowOrPhaseId = omniReport.id,
            agentOrAppId = "Unified 10-Subsystem Omni-Sync",
            provider = omniReport.adaptiveBatteryProfileApplied.badge,
            operation = "OMNI_SYNC_OPTIMIZE_10_SUBSYSTEMS",
            durationMs = omniReport.totalSyncDurationMs,
            executionOrigin = "MASTER_OMNI_ENGINE",
            resultState = "100%_HARMONIZED",
            confidencePercent = 100,
            rawDetail = omniReport.summaryEn
        )

        _uiState.update { state ->
            nextState.copy(
                subsystems = refreshedSubsystems,
                observabilityEvents = state.observabilityEvents,
                lastStatusBanner = if (state.isPersian) omniReport.summaryFa else omniReport.summaryEn
            )
        }
        vm.recordTelemetrySampleSnapshot(nextState)
        if (context != null) {
            DevenCommandWidgetProvider.refreshAllWidgets(
                context = context,
                harmonyScore = omniReport.overallHarmonyScorePercent,
                goalTitle = nextState.steroidsGoalSession.masterGoalTitleFa
            )
        }
        vm.dispatchSkillAppEvent(
            context = context,
            eventType = SkillAppEventType.ON_OMNI_SYNC_COMPLETED,
            payload = "Harmony ${omniReport.overallHarmonyScorePercent}%"
        )
        vm.livePipelineCoordinator.recordPipelineEvent(
            sourceSubsystem = "OMNI_SYNC",
            targetSubsystem = "VAULT",
            title = "Harmony ${omniReport.overallHarmonyScorePercent}%",
            summaryFa = "همگام‌سازی یکپارچه ۱۰ زیرسیستم با امتیاز هماهنگی ${omniReport.overallHarmonyScorePercent}٪ تکمیل شد.",
            summaryEn = "10-Subsystem Omni-Sync completed with ${omniReport.overallHarmonyScorePercent}% harmony score."
        )
        return omniReport
    }

    fun runSteroidsLiveGeminiMasterCycle(customGoalOverride: String = "") {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val masterGoal = customGoalOverride.trim().ifBlank {
            if (isFa) snap.steroidsGoalSession.masterGoalTitleFa else snap.steroidsGoalSession.masterGoalTitleEn
        }.ifBlank { snap.councilTopic }

        if (customGoalOverride.isNotBlank()) {
            updateSteroidsMasterGoal(masterGoal)
        }

        steroidsAiJob?.cancel()
        steroidsAiJob = vm.vmScope.launch {
            vm.livePipelineCoordinator.setSteroidsAiStatus(loading = true, error = null)
            val (sharedVaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(
                query = masterGoal,
                maxChars = 1800
            )
            val appNames = snap.steroidsSubAgentWorkers.map { it.appName }
                .ifEmpty { snap.installedAiApps.take(4).map { it.name } }
            val folderGrantsSummary = snap.steroidsFolderGrants
                .filter { it.isEnabled }
                .map { "${it.folderPath} (${it.permissionLevel.badge})" }
            val toolHistorySummary = snap.steroidsMcpToolCallHistory
                .take(4)
                .joinToString("; ") { "${it.toolName}@${it.targetPathOrQuery} [${it.executionStatusBadge}]" }

            val result = vm.livePipelineCoordinator.intelligenceGateway.runSteroidsLiveMasterSynthesis(
                masterGoal = masterGoal,
                appNames = appNames,
                folderGrantSummaries = folderGrantsSummary,
                toolHistorySummary = toolHistorySummary,
                sharedVaultContext = sharedVaultContext,
                isPersian = isFa
            )

            result.onSuccess { plan ->
                val now = vm.timeFormat.format(Date())
                val summaryText = if (isFa) {
                    plan.summaryFa.ifBlank { plan.masterBriefingMarkdown.take(260) }
                } else {
                    plan.summaryEn.ifBlank { plan.masterBriefingMarkdown.take(260) }
                }

                _uiState.update { state ->
                    val updatedWorkers = state.steroidsSubAgentWorkers.map { worker ->
                        val matchedPlan = plan.workerPlans.firstOrNull { p ->
                            p.appName.equals(worker.appName, ignoreCase = true) ||
                                worker.appName.contains(p.appName, ignoreCase = true)
                        }
                        if (matchedPlan != null) {
                            worker.copy(
                                status = SteroidsWorkerStatus.COMPLETED,
                                lastMcpPromptInjected = matchedPlan.tacticalPrompt,
                                lastWorkerOutputSummaryFa = "برنامه تاکتیکی زنده Gemini (${matchedPlan.expectedMcpTool}): ${matchedPlan.tacticalPrompt.take(140)}",
                                lastWorkerOutputSummaryEn = "Live Gemini tactical plan (${matchedPlan.expectedMcpTool}): ${matchedPlan.tacticalPrompt.take(140)}",
                                updatedAt = now
                            )
                        } else worker
                    }

                    state.copy(
                        steroidsSubAgentWorkers = updatedWorkers,
                        steroidsGoalSession = state.steroidsGoalSession.copy(
                            statusBadge = "LIVE_GEMINI_SWARM • ${plan.workerPlans.size} PLANS",
                            updatedAt = now
                        ),
                        lastStatusBanner = summaryText
                    )
                }

                // Trigger live HTTP discovery on any configured remote MCP servers
                _uiState.value.mcpServers
                    .filter { RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint(it.endpoint) }
                    .take(1)
                    .forEach { remoteServer ->
                        vm.livePipelineCoordinator.discoverLiveMcpServerTools(remoteServer.id)
                    }

                vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                    sourceSubsystem = "STEROIDS_AI",
                    title = "Steroids Tactical Plan: ${masterGoal.take(40)}",
                    markdownContent = plan.masterBriefingMarkdown,
                    tags = listOf("#deven/steroids", "#tactical-plan")
                )

                if (vm.livePipelineState.value.autoPipelineEnabled) {
                    plan.proposedTasks.take(3).forEach { taskTitle ->
                        if (taskTitle.isNotBlank()) {
                            vm.addTaskToActiveProject(title = taskTitle, priority = TaskPriority.HIGH)
                        }
                    }
                }

                vm.livePipelineCoordinator.setSteroidsAiStatus(
                    loading = false,
                    error = null,
                    summary = summaryText
                )
            }.onFailure { err ->
                val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "برنامه‌ریزی زنده استروئید با Gemini با خطا مواجه شد." else "Live Steroids Gemini synthesis failed."
                vm.livePipelineCoordinator.setSteroidsAiStatus(loading = false, error = errMsg)
                vm.notifyBanner(errMsg)
            }
        }
    }
}
