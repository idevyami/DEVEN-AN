package com.example.viewmodel

import com.example.models.DevenDateFormats
import com.example.models.RoundtableAgentSeat
import com.example.models.RoundtableAgentTurnStatus
import com.example.models.RoundtablePhaseInferencePayload
import com.example.models.RoundtablePhaseState
import com.example.models.RoundtablePhaseStatus
import com.example.models.RoundtablePhaseType
import com.example.models.RoundtableRunState
import com.example.models.RoundtableSavedSessionRecord
import com.example.models.RoundtableSessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

typealias RoundtablePhaseExecutor = suspend (
    topic: String,
    phase: RoundtablePhaseType,
    seatedAgents: List<RoundtableAgentSeat>,
    priorPhases: List<RoundtablePhaseState>,
    isPersian: Boolean
) -> Result<RoundtablePhaseInferencePayload>

/**
 * Self-contained 4-phase roundtable state machine coordinator.
 * Supports full auto-run, pause/resume between phases, single-phase step execution,
 * transparent error recovery, agent seat filtering, and Vault/Task handoff.
 */
class RoundtableDeliberationCoordinator(
    private val scope: CoroutineScope,
    private var phaseExecutor: RoundtablePhaseExecutor,
    private val isPersianProvider: () -> Boolean,
    private val onSaveToVault: (title: String, markdown: String) -> Unit,
    private val onAddTasks: (List<String>) -> Unit,
    private val onStatusBanner: (String) -> Unit,
    initialHistory: List<RoundtableSavedSessionRecord> = emptyList(),
    private val onHistoryChanged: (List<RoundtableSavedSessionRecord>) -> Unit = {}
) {
    private val _state = MutableStateFlow(
        RoundtableSessionState(savedHistory = initialHistory.take(MAX_SAVED_SESSIONS))
    )
    val state: StateFlow<RoundtableSessionState> = _state.asStateFlow()

    private var activeRunJob: Job? = null

    internal fun setPhaseExecutorForTest(executor: RoundtablePhaseExecutor) {
        phaseExecutor = executor
    }

    companion object {
        private const val MAX_SAVED_SESSIONS = 20
    }

    fun updateTopic(newTopic: String) {
        _state.update { it.copy(topic = newTopic, errorMessage = null) }
    }

    fun toggleAgentSeat(agentId: String) {
        val current = _state.value
        if (current.runState == RoundtableRunState.RUNNING) return
        val target = current.agents.firstOrNull { it.id == agentId } ?: return
        val enabledCount = current.agents.count { it.isEnabled }
        // Guard: a roundtable requires at least 2 seated agents.
        if (target.isEnabled && enabledCount <= 2) {
            onStatusBanner(
                if (isPersianProvider()) "حداقل ۲ عامل باید در میزگرد فعال باشند."
                else "At least 2 AI agents must remain seated at the roundtable."
            )
            return
        }
        val updatedAgents = current.agents.map { seat ->
            if (seat.id == agentId) seat.copy(isEnabled = !seat.isEnabled) else seat
        }
        val clearedFilter = if (current.selectedAgentId == agentId && target.isEnabled) null else current.selectedAgentId
        _state.update { it.copy(agents = updatedAgents, selectedAgentId = clearedFilter) }
    }

    fun selectInspectedPhase(phaseIndex: Int) {
        val clamped = phaseIndex.coerceIn(0, RoundtablePhaseType.entries.lastIndex)
        _state.update { it.copy(selectedInspectedPhaseIndex = clamped) }
    }

    fun selectAgentFilter(agentId: String?) {
        _state.update { current ->
            val next = if (current.selectedAgentId == agentId) null else agentId
            current.copy(selectedAgentId = next)
        }
    }

    fun startOrResumeAutoRun() {
        val current = _state.value
        if (current.runState == RoundtableRunState.RUNNING) {
            pause()
            return
        }
        val cleanTopic = current.topic.trim()
        if (cleanTopic.isEmpty()) {
            onStatusBanner(
                if (isPersianProvider()) "ابتدا موضوع میزگرد را وارد کنید یا یکی از پیشنهادها را انتخاب کنید."
                else "Enter a deliberation topic or pick a starter prompt first."
            )
            return
        }

        if (current.runState == RoundtableRunState.COMPLETED) {
            prepareFreshRunState(cleanTopic)
        }
        launchExecutionLoop(autoAdvanceAllRemaining = true)
    }

    fun pause() {
        val current = _state.value
        if (current.runState != RoundtableRunState.RUNNING) return
        activeRunJob?.cancel()
        activeRunJob = null
        _state.update { s ->
            val updatedPhases = s.phases.mapIndexed { idx, p ->
                if (idx == s.currentPhaseIndex && p.status == RoundtablePhaseStatus.IN_PROGRESS) {
                    p.copy(status = RoundtablePhaseStatus.PAUSED)
                } else p
            }
            val updatedAgents = s.agents.map { a ->
                if (a.turnStatus == RoundtableAgentTurnStatus.THINKING) {
                    a.copy(turnStatus = RoundtableAgentTurnStatus.IDLE)
                } else a
            }
            s.copy(
                runState = RoundtableRunState.PAUSED,
                phases = updatedPhases,
                agents = updatedAgents,
                activeSpeakerAgentId = null,
                overallProgress = computeOverallProgress(updatedPhases)
            )
        }
        onStatusBanner(
            if (isPersianProvider()) "میزگرد متوقف شد؛ هر زمان می‌توانید ادامه دهید."
            else "Roundtable paused. Resume or step to the next phase anytime."
        )
    }

    fun stepNextPhase() {
        val current = _state.value
        if (current.runState == RoundtableRunState.RUNNING) return
        val cleanTopic = current.topic.trim()
        if (cleanTopic.isEmpty()) {
            onStatusBanner(
                if (isPersianProvider()) "ابتدا موضوع میزگرد را وارد کنید."
                else "Enter a deliberation topic first."
            )
            return
        }
        if (current.runState == RoundtableRunState.COMPLETED) {
            prepareFreshRunState(cleanTopic)
        }
        launchExecutionLoop(autoAdvanceAllRemaining = false)
    }

    fun retryCurrentPhase() {
        val current = _state.value
        if (current.runState == RoundtableRunState.RUNNING) return
        if (current.topic.trim().isEmpty()) return
        launchExecutionLoop(autoAdvanceAllRemaining = false)
    }

    fun resetSession() {
        activeRunJob?.cancel()
        activeRunJob = null
        val currentTopic = _state.value.topic
        val preservedEnabled = _state.value.agents.associate { it.id to it.isEnabled }
        val preservedHistory = _state.value.savedHistory
        _state.value = RoundtableSessionState(
            topic = currentTopic,
            agents = RoundtableSessionState.defaultAgents().map { seat ->
                seat.copy(isEnabled = preservedEnabled[seat.id] ?: true)
            },
            phases = RoundtableSessionState.defaultPhases(),
            savedHistory = preservedHistory
        )
    }

    fun loadHistorySession(sessionId: String) {
        val current = _state.value
        if (current.runState == RoundtableRunState.RUNNING) {
            pause()
        }
        val record = _state.value.savedHistory.firstOrNull { it.id == sessionId } ?: return
        val enabledSet = record.enabledAgentIds.toSet()
        val restoredPhases = if (record.phases.size == RoundtablePhaseType.entries.size) {
            record.phases
        } else {
            RoundtablePhaseType.entries.map { type ->
                record.phases.firstOrNull { it.phase == type }
                    ?: RoundtablePhaseState(phase = type, status = RoundtablePhaseStatus.COMPLETED, progress = 1f)
            }
        }
        val lastConfByAgent = restoredPhases.flatMap { it.contributions }.associate { it.agentId to it.confidencePercent }
        val restoredAgents = RoundtableSessionState.defaultAgents().map { seat ->
            val enabled = if (enabledSet.isEmpty()) true else seat.id in enabledSet
            seat.copy(
                isEnabled = enabled,
                turnStatus = if (enabled) RoundtableAgentTurnStatus.SPOKE else RoundtableAgentTurnStatus.IDLE,
                latestConfidence = lastConfByAgent[seat.id] ?: if (enabled) record.consensusScorePercent else 0
            )
        }
        _state.update { s ->
            s.copy(
                topic = record.topic,
                runState = RoundtableRunState.COMPLETED,
                currentPhaseIndex = restoredPhases.lastIndex,
                selectedInspectedPhaseIndex = restoredPhases.lastIndex,
                selectedAgentId = null,
                overallProgress = 1f,
                consensusScorePercent = record.consensusScorePercent,
                finalVerdict = record.finalVerdict,
                dissentNotes = record.dissentNotes,
                actionableNextSteps = record.actionableNextSteps,
                agents = restoredAgents,
                phases = restoredPhases,
                errorMessage = null,
                activeSpeakerAgentId = null
            )
        }
        onStatusBanner(
            if (isPersianProvider()) "جلسه میزگرد «${record.topic.take(36)}» از تاریخچه بازیابی شد."
            else "Loaded roundtable session '${record.topic.take(36)}' from history."
        )
    }

    fun deleteHistorySession(sessionId: String) {
        var updatedList: List<RoundtableSavedSessionRecord>? = null
        _state.update { s ->
            val filtered = s.savedHistory.filterNot { it.id == sessionId }
            if (filtered.size == s.savedHistory.size) return@update s
            updatedList = filtered
            s.copy(savedHistory = filtered)
        }
        updatedList?.let {
            onHistoryChanged(it)
            onStatusBanner(
                if (isPersianProvider()) "جلسه از تاریخچه میزگرد حذف شد."
                else "Removed session from roundtable history."
            )
        }
    }

    fun mergeImportedHistory(imported: List<RoundtableSavedSessionRecord>) {
        if (imported.isEmpty()) return
        var mergedList: List<RoundtableSavedSessionRecord>? = null
        _state.update { s ->
            val existingIds = s.savedHistory.map { it.id }.toSet()
            val fresh = imported.filterNot { it.id in existingIds }
            if (fresh.isEmpty()) return@update s
            val merged = (fresh + s.savedHistory).take(MAX_SAVED_SESSIONS)
            mergedList = merged
            s.copy(savedHistory = merged)
        }
        mergedList?.let(onHistoryChanged)
    }

    fun buildFormattedConsensusMarkdown(isPersian: Boolean = isPersianProvider()): String {
        val s = _state.value
        return buildString {
            if (isPersian) {
                appendLine("# گزارش اجماع ۴ مرحله‌ای میزگرد هوش مصنوعی")
                appendLine()
                appendLine("- **موضوع:** ${s.topic.ifBlank { "بدون عنوان" }}")
                appendLine("- **میزان اجماع:** ${s.consensusScorePercent}٪")
                appendLine("- **عامل‌های حاضر:** ${s.enabledAgents.joinToString("، ") { it.nameFa }}")
                appendLine()
                if (s.finalVerdict.isNotBlank()) {
                    appendLine("## جمع‌بندی نهایی")
                    appendLine(s.finalVerdict)
                    appendLine()
                }
                if (s.actionableNextSteps.isNotEmpty()) {
                    appendLine("## گام‌های اجرایی پیشنهادی")
                    s.actionableNextSteps.forEachIndexed { idx, step -> appendLine("${idx + 1}. $step") }
                    appendLine()
                }
                if (s.dissentNotes.isNotEmpty()) {
                    appendLine("## نکات اختلافی و ریسک‌ها")
                    s.dissentNotes.forEach { note -> appendLine("- $note") }
                    appendLine()
                }
                s.phases.filter { it.contributions.isNotEmpty() }.forEach { phase ->
                    appendLine("### مرحله ${phase.phase.phaseNumber}: ${phase.phase.titleFa}")
                    if (phase.phaseSummary.isNotBlank()) appendLine(phase.phaseSummary)
                    phase.contributions.forEach { c ->
                        appendLine("- **${c.agentName} (${c.confidencePercent}٪):** ${c.headline} — ${c.argumentBody}")
                    }
                    appendLine()
                }
            } else {
                appendLine("# 4-Phase AI Roundtable Consensus Report")
                appendLine()
                appendLine("- **Topic:** ${s.topic.ifBlank { "Untitled" }}")
                appendLine("- **Consensus Score:** ${s.consensusScorePercent}%")
                appendLine("- **Seated Agents:** ${s.enabledAgents.joinToString(", ") { it.nameEn }}")
                appendLine()
                if (s.finalVerdict.isNotBlank()) {
                    appendLine("## Final Verdict")
                    appendLine(s.finalVerdict)
                    appendLine()
                }
                if (s.actionableNextSteps.isNotEmpty()) {
                    appendLine("## Actionable Next Steps")
                    s.actionableNextSteps.forEachIndexed { idx, step -> appendLine("${idx + 1}. $step") }
                    appendLine()
                }
                if (s.dissentNotes.isNotEmpty()) {
                    appendLine("## Dissent & Caveats")
                    s.dissentNotes.forEach { note -> appendLine("- $note") }
                    appendLine()
                }
                s.phases.filter { it.contributions.isNotEmpty() }.forEach { phase ->
                    appendLine("### Phase ${phase.phase.phaseNumber}: ${phase.phase.titleEn}")
                    if (phase.phaseSummary.isNotBlank()) appendLine(phase.phaseSummary)
                    phase.contributions.forEach { c ->
                        appendLine("- **${c.agentName} (${c.confidencePercent}%):** ${c.headline} — ${c.argumentBody}")
                    }
                    appendLine()
                }
            }
        }.trim()
    }

    fun saveConsensusToVault() {
        val s = _state.value
        val hasContent = s.finalVerdict.isNotBlank() || s.phases.any { it.contributions.isNotEmpty() }
        if (!hasContent) return
        val isFa = isPersianProvider()
        val titlePrefix = if (isFa) "اجماع میزگرد" else "Roundtable Consensus"
        val cleanTopic = s.topic.trim().take(42).ifBlank { if (isFa) "جلسه شورا" else "Session" }
        onSaveToVault("$titlePrefix — $cleanTopic", buildFormattedConsensusMarkdown(isFa))
    }

    fun convertNextStepsToTasks() {
        val steps = _state.value.actionableNextSteps
        if (steps.isEmpty()) return
        onAddTasks(steps)
    }

    fun cancel() {
        activeRunJob?.cancel()
        activeRunJob = null
    }

    private fun prepareFreshRunState(cleanTopic: String) {
        _state.update { s ->
            s.copy(
                topic = cleanTopic,
                runState = RoundtableRunState.IDLE,
                currentPhaseIndex = 0,
                selectedInspectedPhaseIndex = 0,
                overallProgress = 0f,
                consensusScorePercent = 0,
                finalVerdict = "",
                dissentNotes = emptyList(),
                actionableNextSteps = emptyList(),
                errorMessage = null,
                activeSpeakerAgentId = null,
                agents = s.agents.map {
                    it.copy(turnStatus = RoundtableAgentTurnStatus.IDLE, latestConfidence = 0)
                },
                phases = RoundtableSessionState.defaultPhases()
            )
        }
    }

    private fun launchExecutionLoop(autoAdvanceAllRemaining: Boolean) {
        activeRunJob?.cancel()
        activeRunJob = scope.launch {
            while (isActive) {
                val snapshot = _state.value
                val nextIndex = snapshot.phases.indexOfFirst { it.status != RoundtablePhaseStatus.COMPLETED }
                if (nextIndex == -1) {
                    _state.update {
                        it.copy(
                            runState = RoundtableRunState.COMPLETED,
                            overallProgress = 1f,
                            activeSpeakerAgentId = null
                        )
                    }
                    break
                }

                val succeeded = executeSinglePhase(nextIndex)
                if (!succeeded) break

                val afterPhase = _state.value
                val allDone = afterPhase.phases.all { it.status == RoundtablePhaseStatus.COMPLETED }
                if (allDone) {
                    val savedAt = DevenDateFormats.nowDateTimeMinute()
                    val newRecord = RoundtableSavedSessionRecord(
                        id = "rt_${System.currentTimeMillis()}",
                        topic = afterPhase.topic.trim(),
                        savedAt = savedAt,
                        consensusScorePercent = afterPhase.consensusScorePercent,
                        finalVerdict = afterPhase.finalVerdict.ifBlank {
                            afterPhase.phases.lastOrNull()?.phaseSummary.orEmpty()
                        },
                        dissentNotes = afterPhase.dissentNotes,
                        actionableNextSteps = afterPhase.actionableNextSteps,
                        enabledAgentIds = afterPhase.enabledAgents.map { it.id },
                        phases = afterPhase.phases
                    )
                    var updatedHistory: List<RoundtableSavedSessionRecord> = emptyList()
                    _state.update {
                        val merged = (listOf(newRecord) + it.savedHistory).take(MAX_SAVED_SESSIONS)
                        updatedHistory = merged
                        it.copy(
                            runState = RoundtableRunState.COMPLETED,
                            currentPhaseIndex = afterPhase.phases.lastIndex,
                            selectedInspectedPhaseIndex = afterPhase.phases.lastIndex,
                            overallProgress = 1f,
                            activeSpeakerAgentId = null,
                            savedHistory = merged
                        )
                    }
                    onHistoryChanged(updatedHistory)
                    onStatusBanner(
                        if (isPersianProvider()) "هر ۴ مرحله میزگرد با موفقیت به اجماع نهایی رسید و در تاریخچه ذخیره شد."
                        else "All 4 roundtable phases completed and saved to history."
                    )
                    break
                }

                val upcomingIndex = (nextIndex + 1).coerceAtMost(afterPhase.phases.lastIndex)
                if (!autoAdvanceAllRemaining) {
                    _state.update {
                        it.copy(
                            runState = RoundtableRunState.PAUSED,
                            currentPhaseIndex = upcomingIndex,
                            selectedInspectedPhaseIndex = nextIndex,
                            activeSpeakerAgentId = null
                        )
                    }
                    break
                } else {
                    _state.update { it.copy(currentPhaseIndex = upcomingIndex) }
                }
            }
        }
    }

    private suspend fun executeSinglePhase(phaseIndex: Int): Boolean {
        val currentSnapshot = _state.value
        val targetPhase = currentSnapshot.phases[phaseIndex].phase
        val seatedAgents = currentSnapshot.enabledAgents
        val priorCompleted = currentSnapshot.phases.take(phaseIndex)

        _state.update { s ->
            val updatedPhases = s.phases.mapIndexed { idx, p ->
                if (idx == phaseIndex) {
                    p.copy(
                        status = RoundtablePhaseStatus.IN_PROGRESS,
                        progress = 0.14f,
                        errorMessage = null
                    )
                } else p
            }
            val firstSpeaker = seatedAgents.firstOrNull()?.id
            val updatedAgents = s.agents.map { a ->
                when {
                    !a.isEnabled -> a.copy(turnStatus = RoundtableAgentTurnStatus.IDLE)
                    a.id == firstSpeaker -> a.copy(turnStatus = RoundtableAgentTurnStatus.THINKING)
                    else -> a.copy(turnStatus = RoundtableAgentTurnStatus.IDLE)
                }
            }
            s.copy(
                runState = RoundtableRunState.RUNNING,
                currentPhaseIndex = phaseIndex,
                selectedInspectedPhaseIndex = phaseIndex,
                errorMessage = null,
                activeSpeakerAgentId = firstSpeaker,
                phases = updatedPhases,
                agents = updatedAgents,
                overallProgress = computeOverallProgress(updatedPhases)
            )
        }

        // Smooth live progress ticker cycling active speaking seats during real AI inference
        val progressTickerJob = scope.launch {
            var tick = 0
            while (isActive) {
                delay(420L)
                tick += 1
                _state.update { s ->
                    if (s.runState != RoundtableRunState.RUNNING) return@update s
                    val currentP = s.phases[phaseIndex]
                    if (currentP.status != RoundtablePhaseStatus.IN_PROGRESS) return@update s
                    val nextProgress = (currentP.progress + 0.08f).coerceAtMost(0.88f)
                    val speakerSeat = if (seatedAgents.isNotEmpty()) {
                        seatedAgents[tick % seatedAgents.size]
                    } else null
                    val updatedPhases = s.phases.mapIndexed { idx, p ->
                        if (idx == phaseIndex) p.copy(progress = nextProgress) else p
                    }
                    val updatedAgents = s.agents.map { a ->
                        if (!a.isEnabled) a
                        else if (a.id == speakerSeat?.id) a.copy(turnStatus = RoundtableAgentTurnStatus.THINKING)
                        else a.copy(turnStatus = RoundtableAgentTurnStatus.IDLE)
                    }
                    s.copy(
                        activeSpeakerAgentId = speakerSeat?.id,
                        phases = updatedPhases,
                        agents = updatedAgents,
                        overallProgress = computeOverallProgress(updatedPhases)
                    )
                }
            }
        }

        val result = try {
            phaseExecutor(
                currentSnapshot.topic.trim(),
                targetPhase,
                seatedAgents,
                priorCompleted,
                isPersianProvider()
            )
        } catch (e: CancellationException) {
            progressTickerJob.cancel()
            throw e
        } finally {
            progressTickerJob.cancel()
        }

        return result.fold(
            onSuccess = { payload ->
                val confByAgent = payload.contributions.associate { it.agentId to it.confidencePercent }
                _state.update { s ->
                    val updatedPhases = s.phases.mapIndexed { idx, p ->
                        if (idx == phaseIndex) {
                            p.copy(
                                status = RoundtablePhaseStatus.COMPLETED,
                                progress = 1f,
                                contributions = payload.contributions,
                                phaseSummary = payload.phaseSummary,
                                durationMs = payload.durationMs,
                                errorMessage = null
                            )
                        } else p
                    }
                    val updatedAgents = s.agents.map { a ->
                        if (!a.isEnabled) {
                            a.copy(turnStatus = RoundtableAgentTurnStatus.IDLE)
                        } else {
                            a.copy(
                                turnStatus = RoundtableAgentTurnStatus.SPOKE,
                                latestConfidence = confByAgent[a.id] ?: a.latestConfidence.coerceAtLeast(80)
                            )
                        }
                    }
                    s.copy(
                        phases = updatedPhases,
                        agents = updatedAgents,
                        consensusScorePercent = payload.consensusScorePercent,
                        finalVerdict = payload.finalVerdict.ifBlank { s.finalVerdict },
                        dissentNotes = if (payload.dissentNotes.isNotEmpty()) payload.dissentNotes else s.dissentNotes,
                        actionableNextSteps = if (payload.actionableNextSteps.isNotEmpty()) payload.actionableNextSteps else s.actionableNextSteps,
                        overallProgress = computeOverallProgress(updatedPhases),
                        activeSpeakerAgentId = null,
                        errorMessage = null
                    )
                }
                true
            },
            onFailure = { err ->
                val msg = err.localizedMessage ?: if (isPersianProvider()) {
                    "خطا در دریافت پاسخ مرحله ${targetPhase.titleFa}"
                } else {
                    "Failed during ${targetPhase.titleEn} phase."
                }
                _state.update { s ->
                    val updatedPhases = s.phases.mapIndexed { idx, p ->
                        if (idx == phaseIndex) {
                            p.copy(
                                status = RoundtablePhaseStatus.ERROR,
                                errorMessage = msg
                            )
                        } else p
                    }
                    val updatedAgents = s.agents.map { a ->
                        if (a.turnStatus == RoundtableAgentTurnStatus.THINKING) {
                            a.copy(turnStatus = RoundtableAgentTurnStatus.ERROR)
                        } else a
                    }
                    s.copy(
                        runState = RoundtableRunState.ERROR,
                        currentPhaseIndex = phaseIndex,
                        selectedInspectedPhaseIndex = phaseIndex,
                        phases = updatedPhases,
                        agents = updatedAgents,
                        activeSpeakerAgentId = null,
                        errorMessage = msg,
                        overallProgress = computeOverallProgress(updatedPhases)
                    )
                }
                onStatusBanner(msg)
                false
            }
        )
    }

    private fun computeOverallProgress(phases: List<RoundtablePhaseState>): Float {
        if (phases.isEmpty()) return 0f
        return (phases.sumOf { it.progress.toDouble() } / phases.size.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
    }
}
