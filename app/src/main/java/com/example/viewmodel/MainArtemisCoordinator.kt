package com.example.viewmodel

import android.content.Context
import com.example.artemis.AndroidArtemisDeviceBridge
import com.example.artemis.ArtemisActionPlanner
import com.example.artemis.ArtemisAgentEngine
import com.example.artemis.ArtemisApprovalDecision
import com.example.artemis.ArtemisDeviceController
import com.example.artemis.ArtemisGeminiPlanner
import com.example.artemis.ArtemisMissionPreset
import com.example.artemis.ArtemisOriginSource
import com.example.artemis.ArtemisSessionPhase
import com.example.artemis.ArtemisSessionState
import com.example.artemis.ArtemisTraceToSkillCompiler
import com.example.automation.AccessibilityController
import com.example.core.UnifiedAgentRuntime
import com.example.models.AppConnectionProtocol
import com.example.models.AppScreen
import com.example.models.DirectAppInjectionLogEntry
import com.example.models.InstalledAiAppProfile
import com.example.skills.RecordedSkill
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * ViewModel Coordinator for the Unified Artemis OS-Control Agent.
 * Serves as the single phone & external AI-app control backbone across:
 * - Dedicated Artemis Command Screen
 * - Nexus Console (`/artemis` slash command & CommandDispatchRoute.ARTEMIS_PHONE_AGENT)
 * - 9-App AI Council & AI App Fleet
 * - Mobile AI on Steroids autonomous dispatch
 * - Skill Recorder Studio playback & auto-promotion of completed traces
 */
internal class MainArtemisCoordinator(
    private val vm: MainViewModel
) {
    private val livePlanner: ArtemisActionPlanner = ArtemisGeminiPlanner()
    private val liveDeviceBridge: ArtemisDeviceController = AndroidArtemisDeviceBridge()

    internal var plannerOverrideForTest: ArtemisActionPlanner? = null
    internal var deviceControllerOverrideForTest: ArtemisDeviceController? = null
    internal var postActionDelayMsForTest: Long? = null

    private var lastContext: Context? = null

    private val engine: ArtemisAgentEngine = ArtemisAgentEngine(
        scope = vm.vmScope,
        plannerProvider = { plannerOverrideForTest ?: livePlanner },
        deviceControllerProvider = { deviceControllerOverrideForTest ?: liveDeviceBridge },
        isPersianProvider = { vm._uiState.value.isPersian },
        contextProvider = { lastContext },
        onAutoPromoteSkill = { skill ->
            vm.skillStudioCoordinator.registerExternalSynthesizedSkill(skill)
        },
        onStatusBanner = { message ->
            vm._uiState.update { it.copy(lastStatusBanner = message) }
        },
        postActionDelayMsProvider = { postActionDelayMsForTest ?: 450L },
        projectIdProvider = { vm._uiState.value.activeProjectId.takeIf { it.isNotBlank() } }
    )

    val state: StateFlow<ArtemisSessionState> = engine.state
    val missionPresets: List<ArtemisMissionPreset> = ArtemisTraceToSkillCompiler.defaultMissionPresets()

    fun refreshAccessibilityStatus() {
        engine.refreshAccessibilityStatus()
    }

    fun setAutoSaveAsSkill(enabled: Boolean) {
        engine.setAutoSaveAsSkill(enabled)
    }

    fun openAccessibilitySettings(context: Context) {
        lastContext = context.applicationContext
        AccessibilityController.openAccessibilitySettings(context)
        engine.refreshAccessibilityStatus()
    }

    fun prepareContextAndNavigation(context: Context?, openArtemisScreen: Boolean) {
        if (context != null) {
            lastContext = context.applicationContext
        }
        if (openArtemisScreen) {
            vm.selectScreen(AppScreen.ARTEMIS_AGENT)
        }
    }

    fun startMission(
        goal: String,
        origin: ArtemisOriginSource = ArtemisOriginSource.ARTEMIS_SCREEN,
        context: Context? = null,
        maxSteps: Int = ArtemisSessionState.DEFAULT_MAX_STEPS,
        initialHint: String = "",
        openArtemisScreen: Boolean = false,
        onMissionFinished: ((ArtemisSessionState) -> Unit)? = null
    ) {
        prepareContextAndNavigation(context, openArtemisScreen)
        engine.startMission(
            goal = goal,
            origin = origin,
            maxSteps = maxSteps,
            initialHint = initialHint,
            onMissionFinished = { finished ->
                if (finished.phase == ArtemisSessionPhase.COMPLETED && finished.finalOutput.isNotBlank()) {
                    vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                        sourceSubsystem = "ARTEMIS",
                        title = "Artemis: ${goal.take(40)}",
                        markdownContent = "# Artemis Autonomous Mission\n\n- **Goal**: $goal\n- **Steps**: ${finished.steps.size}\n\n## Final Output\n${finished.finalOutput}",
                        tags = listOf("#deven/artemis", "#os-agent")
                    )
                }
                onMissionFinished?.invoke(finished)
            }
        )
    }

    /**
     * Unified External AI-App Control entry point used by AI Council, Steroids, Prompt/MCP & Skills.
     * 1) Executes fast-path signature / native intent dispatch through AndroidArtemisDeviceBridge.
     * 2) If fast-path Accessibility injection did not complete on-screen AND Accessibility is active,
     *    automatically launches an Artemis visual self-healing takeover mission to type, send & extract!
     */
    fun dispatchToExternalAiAppUnified(
        context: Context?,
        profile: InstalledAiAppProfile,
        promptText: String,
        protocol: AppConnectionProtocol = AppConnectionProtocol.AUTO_HYBRID,
        origin: ArtemisOriginSource = ArtemisOriginSource.STEROIDS,
        autoTakeoverIfNeeded: Boolean = true,
        onArtemisExtracted: ((String) -> Unit)? = null
    ): DirectAppInjectionLogEntry {
        if (context != null) {
            lastContext = context.applicationContext
        }
        engine.incrementUnifiedDispatchCount()

        val (logEntry, needsTakeover) = AndroidArtemisDeviceBridge.dispatchAiAppThroughUnifiedBridge(
            context = context,
            profile = profile,
            promptText = promptText,
            protocol = protocol
        )

        val controller = deviceControllerOverrideForTest ?: liveDeviceBridge
        if (autoTakeoverIfNeeded && needsTakeover && controller.isAccessibilityConnected()) {
            val isFa = vm._uiState.value.isPersian
            val aiGoal = if (isFa) {
                "در اپلیکیشن ${profile.name} (${profile.packageName})، متن پرامپت زیر را در فیلد گفتگو وارد کن، دکمه ارسال را بزن، صبر کن پاسخ کامل شود و متن پاسخ نهایی را استخراج کن:\n${promptText.take(650)}"
            } else {
                "Inside ${profile.name} (${profile.packageName}), enter the following prompt into the chat input, tap Send, wait until the reply finishes, and extract the final response:\n${promptText.take(650)}"
            }
            val fromAgent = when (origin) {
                ArtemisOriginSource.AI_COUNCIL -> "council"
                ArtemisOriginSource.PROMPT_MCP -> "forge"
                else -> origin.name.lowercase()
            }
            UnifiedAgentRuntime.sendAgentMessage(
                correlationId = "handoff_${System.currentTimeMillis()}",
                projectId = vm._uiState.value.activeProjectId.takeIf { it.isNotBlank() },
                fromAgentId = fromAgent,
                toAgentId = "artemis",
                subject = "External AI app takeover: ${profile.name}",
                body = promptText.take(200)
            )
            prepareContextAndNavigation(context, openArtemisScreen = false)
            MainUnifiedRuntimeBinder.dispatchArtemis(
                vm = vm,
                goal = aiGoal,
                origin = origin,
                maxSteps = 10,
                initialHint = "Target AI app package: ${profile.packageName}. Input selector hint: ${profile.inputFieldSelector}. Send button hint: ${profile.sendButtonSelector}.",
                onMissionFinished = { finished ->
                    if (finished.phase == ArtemisSessionPhase.COMPLETED && finished.finalOutput.isNotBlank()) {
                        onArtemisExtracted?.invoke(finished.finalOutput)
                    }
                }
            )
            return logEntry.copy(
                statusBadge = "ARTEMIS_AUTONOMOUS_TAKEOVER",
                detailFa = "${logEntry.detailFa} • ایجنت آرتمیس به‌صورت خودکار کنترل صفحه را برای تکمیل ارسال و خواندن پاسخ در دست گرفت.",
                detailEn = "${logEntry.detailEn} • Artemis Agent automatically took over visual UI control to complete send & response capture."
            )
        }

        return logEntry
    }

    fun pauseMission() = engine.pauseMission()

    fun resumeMission() = engine.resumeMission()

    fun stopMission() = engine.stopMission()

    fun approvePendingAction() = engine.resolvePendingApproval(ArtemisApprovalDecision.APPROVE_ONCE)

    fun rejectPendingAction(reason: String = "") =
        engine.resolvePendingApproval(ArtemisApprovalDecision.REJECT_AND_REPLAN, reason)

    fun abortPendingAction() = engine.resolvePendingApproval(ArtemisApprovalDecision.ABORT_MISSION)

    fun saveCurrentSessionAsSkill(): RecordedSkill? = engine.saveCurrentSessionAsSkill()

    fun cancelJobs() = engine.cancelAll()
}
