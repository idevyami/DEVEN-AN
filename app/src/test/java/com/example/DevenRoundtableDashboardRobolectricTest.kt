package com.example

import com.example.models.AppScreen
import com.example.models.RoundtableAgreementDelta
import com.example.models.RoundtableContribution
import com.example.models.RoundtablePhaseInferencePayload
import com.example.models.RoundtablePhaseStatus
import com.example.models.RoundtablePhaseType
import com.example.models.RoundtableRunState
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenRoundtableDashboardRobolectricTest {

    private fun waitUntil(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(15L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun buildDeterministicPayload(
        phase: RoundtablePhaseType,
        agentIds: List<String>
    ): RoundtablePhaseInferencePayload {
        val contributions = agentIds.mapIndexed { idx, id ->
            val targetId = if (phase == RoundtablePhaseType.CROSS_CRITIQUE || phase == RoundtablePhaseType.RESOLUTION) {
                agentIds[(idx + 1) % agentIds.size]
            } else null
            RoundtableContribution(
                id = "test_${phase.code}_$id",
                agentId = id,
                agentName = id.removePrefix("agent_").replaceFirstChar { it.uppercase() },
                roleBadge = "AGT",
                phase = phase,
                headline = "${phase.titleEn} position from $id",
                argumentBody = "Structured analysis for ${phase.titleEn} by $id.",
                targetAgentId = targetId,
                targetAgentName = targetId?.removePrefix("agent_")?.replaceFirstChar { it.uppercase() },
                agreementDelta = when (phase) {
                    RoundtablePhaseType.PROPOSAL -> RoundtableAgreementDelta.NEUTRAL
                    RoundtablePhaseType.CROSS_CRITIQUE -> RoundtableAgreementDelta.CHALLENGE
                    RoundtablePhaseType.RESOLUTION -> RoundtableAgreementDelta.SYNTHESIZE
                    RoundtablePhaseType.FINAL_CONSENSUS -> RoundtableAgreementDelta.ALIGN
                },
                confidencePercent = 84 + idx,
                timestamp = "12:00:00"
            )
        }
        return RoundtablePhaseInferencePayload(
            phaseSummary = "Completed ${phase.titleEn} across ${agentIds.size} agents.",
            consensusScorePercent = phase.phaseNumber * 23,
            contributions = contributions,
            finalVerdict = if (phase == RoundtablePhaseType.FINAL_CONSENSUS) {
                "Unified consensus: adopt encrypted offline-first sync with human approval gates."
            } else "",
            dissentNotes = if (phase == RoundtablePhaseType.FINAL_CONSENSUS) {
                listOf("Monitor local storage growth under high telemetry volume.")
            } else emptyList(),
            actionableNextSteps = if (phase == RoundtablePhaseType.FINAL_CONSENSUS) {
                listOf(
                    "Implement encrypted local write-ahead cache",
                    "Add human confirmation dialog before destructive actions",
                    "Verify consensus metrics with Robolectric suite"
                )
            } else emptyList(),
            durationMs = 45L
        )
    }

    @Test
    fun roundtableInitialState_hasFourOrderedPhasesAndEnforcesMinimumTwoAgents() {
        val vm = MainViewModel()
        val initial = vm.roundtableState.value

        assertEquals(4, initial.phases.size)
        assertEquals(
            listOf(
                RoundtablePhaseType.PROPOSAL,
                RoundtablePhaseType.CROSS_CRITIQUE,
                RoundtablePhaseType.RESOLUTION,
                RoundtablePhaseType.FINAL_CONSENSUS
            ),
            initial.phases.map { it.phase }
        )
        assertEquals(RoundtableRunState.IDLE, initial.runState)
        assertEquals(6, initial.enabledAgents.size)

        // Disable 4 of 6 agents -> 2 remain seated
        initial.agents.take(4).forEach { vm.toggleRoundtableAgentSeat(it.id) }
        assertEquals(2, vm.roundtableState.value.enabledAgents.size)

        // Attempting to disable a 5th agent must be blocked by the min-2 guard
        val remainingEnabled = vm.roundtableState.value.enabledAgents.first()
        vm.toggleRoundtableAgentSeat(remainingEnabled.id)
        assertEquals(2, vm.roundtableState.value.enabledAgents.size)
    }

    @Test
    fun stepNextRoundtablePhase_progressesAllFourPhasesAndExportsToVaultAndTasks() {
        val vm = MainViewModel()
        vm.setRoundtablePhaseExecutorForTest { _, phase, seated, _, _ ->
            Result.success(buildDeterministicPayload(phase, seated.map { it.id }))
        }
        vm.updateRoundtableTopic("Offline-first encrypted mobile sync architecture")

        // Step 1: Proposal
        vm.stepNextRoundtablePhase()
        waitUntil { vm.roundtableState.value.phases[0].status == RoundtablePhaseStatus.COMPLETED }
        assertEquals(RoundtablePhaseStatus.COMPLETED, vm.roundtableState.value.phases[0].status)
        assertEquals(RoundtableRunState.PAUSED, vm.roundtableState.value.runState)
        assertEquals(1, vm.roundtableState.value.currentPhaseIndex)
        assertEquals(0.25f, vm.roundtableState.value.overallProgress, 0.01f)

        // Step 2: Cross-Critique (must link peer targetAgentId)
        vm.stepNextRoundtablePhase()
        waitUntil { vm.roundtableState.value.phases[1].status == RoundtablePhaseStatus.COMPLETED }
        assertTrue(
            "Cross-critique contributions must target peer agents",
            vm.roundtableState.value.phases[1].contributions.all { it.targetAgentId != null }
        )
        assertEquals(0.50f, vm.roundtableState.value.overallProgress, 0.01f)

        // Step 3: Resolution
        vm.stepNextRoundtablePhase()
        waitUntil { vm.roundtableState.value.phases[2].status == RoundtablePhaseStatus.COMPLETED }
        assertEquals(0.75f, vm.roundtableState.value.overallProgress, 0.01f)

        // Step 4: Final Consensus
        vm.stepNextRoundtablePhase()
        waitUntil { vm.roundtableState.value.runState == RoundtableRunState.COMPLETED }
        val completed = vm.roundtableState.value
        assertEquals(RoundtableRunState.COMPLETED, completed.runState)
        assertEquals(1.0f, completed.overallProgress, 0.01f)
        assertEquals(92, completed.consensusScorePercent)
        assertTrue(completed.finalVerdict.contains("Unified consensus"))
        assertEquals(3, completed.actionableNextSteps.size)

        // Agent seat filter toggles on and off cleanly
        val firstAgentId = completed.enabledAgents.first().id
        vm.selectRoundtableAgentFilter(firstAgentId)
        assertEquals(firstAgentId, vm.roundtableState.value.selectedAgentId)
        vm.selectRoundtableAgentFilter(firstAgentId)
        assertNull(vm.roundtableState.value.selectedAgentId)

        // Save Consensus to Obsidian Vault & Convert Actionable Next Steps to Active Project Tasks
        val notesBefore = vm.uiState.value.obsidianNotes.size
        vm.saveRoundtableConsensusToVault()
        assertEquals(notesBefore + 1, vm.uiState.value.obsidianNotes.size)

        val activeProjId = vm.uiState.value.activeProjectId
        val tasksBefore = vm.uiState.value.projects.first { it.id == activeProjId }.tasks.size
        vm.convertRoundtableNextStepsToTasks()
        val tasksAfter = vm.uiState.value.projects.first { it.id == activeProjId }.tasks.size
        assertEquals(tasksBefore + 3, tasksAfter)
    }

    @Test
    fun roundtableErrorAndRetry_preservesPriorPhasesAndRecoversCleanly() {
        val vm = MainViewModel()
        var shouldFailPhase2 = true
        vm.setRoundtablePhaseExecutorForTest { _, phase, seated, _, _ ->
            if (phase == RoundtablePhaseType.CROSS_CRITIQUE && shouldFailPhase2) {
                Result.failure(IllegalStateException("Simulated AI timeout on Cross-Critique"))
            } else {
                Result.success(buildDeterministicPayload(phase, seated.map { it.id }))
            }
        }
        vm.updateRoundtableTopic("Multi-agent approval gate protocol")

        // Auto-run executes Phase 1 then hits error on Phase 2
        vm.startOrResumeRoundtable()
        waitUntil { vm.roundtableState.value.runState == RoundtableRunState.ERROR }

        val errored = vm.roundtableState.value
        assertEquals(RoundtableRunState.ERROR, errored.runState)
        assertEquals(RoundtablePhaseStatus.COMPLETED, errored.phases[0].status)
        assertEquals(RoundtablePhaseStatus.ERROR, errored.phases[1].status)
        assertTrue(errored.errorMessage.orEmpty().contains("Cross-Critique"))

        // Retry recovers Phase 2 without losing Phase 1
        shouldFailPhase2 = false
        vm.retryCurrentRoundtablePhase()
        waitUntil { vm.roundtableState.value.phases[1].status == RoundtablePhaseStatus.COMPLETED }

        val recovered = vm.roundtableState.value
        assertEquals(RoundtablePhaseStatus.COMPLETED, recovered.phases[0].status)
        assertEquals(RoundtablePhaseStatus.COMPLETED, recovered.phases[1].status)
        assertNull(recovered.errorMessage)
    }

    @Test
    fun pauseAndReset_handlesInFlightDeliberationAndNavigationCleanly() {
        val vm = MainViewModel()
        vm.setRoundtablePhaseExecutorForTest { _, phase, seated, _, _ ->
            delay(250L)
            Result.success(buildDeterministicPayload(phase, seated.map { it.id }))
        }
        vm.updateRoundtableTopic("Test pause and reset lifecycle")
        vm.startOrResumeRoundtable()
        waitUntil { vm.roundtableState.value.runState == RoundtableRunState.RUNNING }

        vm.pauseRoundtable()
        assertEquals(RoundtableRunState.PAUSED, vm.roundtableState.value.runState)
        assertEquals(RoundtablePhaseStatus.PAUSED, vm.roundtableState.value.phases[0].status)

        vm.resetRoundtableSession()
        assertEquals(RoundtableRunState.IDLE, vm.roundtableState.value.runState)
        assertEquals(0f, vm.roundtableState.value.overallProgress, 0.001f)
        assertEquals("Test pause and reset lifecycle", vm.roundtableState.value.topic)

        // Verify navigation to ROUNDTABLE_DASHBOARD and Activity host launch
        vm.selectScreen(AppScreen.ROUNDTABLE_DASHBOARD)
        assertEquals(AppScreen.ROUNDTABLE_DASHBOARD, vm.uiState.value.currentScreen)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
    }
}
