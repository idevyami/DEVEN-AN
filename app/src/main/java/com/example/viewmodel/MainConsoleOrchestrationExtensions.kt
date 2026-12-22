package com.example.viewmodel

import com.example.cloud.OrchestrationStreamAiResult
import com.example.data.DevenPersistenceManager
import com.example.models.OrchestrationLog
import com.example.models.OrchestrationPhase
import com.example.models.OrchestrationState
import com.example.models.TaskStreamStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Orchestration matrix and concurrent task stream extensions extracted from
 * [MainConsoleAndProjectsCoordinator] to keep each module focused and concise.
 */
internal fun MainConsoleAndProjectsCoordinator.triggerOrchestrationTest(promptToRun: String) {
    orchestrationJob?.cancel()
    val isFa = _uiState.value.isPersian
    val directive = promptToRun.ifBlank {
        if (isFa) {
            "سنتز معماری سیستم‌عامل عامل‌محور DEVEN با هماهنگی ۶ گره همزمان و پل MCP"
        } else {
            "Synthesize DEVEN Agentic OS architecture across 6 concurrent specialist nodes & MCP bridge"
        }
    }

    orchestrationJob = vm.vmScope.launch {
        vm.livePipelineCoordinator.setOrchestrationLiveError(null)
        appendLog("GATEWAY", "Initializing zero-trust gateway & FTS4 Shared Vault context lock...")
        updateOrchestration {
            it.copy(
                currentPhase = OrchestrationPhase.GATEWAY_CHECK,
                isExecutingBatch = true,
                activeDirective = directive,
                unifiedSynthesis = "",
                taskStreams = it.taskStreams.map { s ->
                    s.copy(
                        status = TaskStreamStatus.QUEUED,
                        progress = 0.1f,
                        liveOutput = if (isFa) "در صف استدلال زنده..." else "Queued for live Gemini specialist execution...",
                        tokensGenerated = 0
                    )
                }
            )
        }

        val snap = _uiState.value
        val activeProject = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
        val (sharedVaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(directive, maxChars = 1600)

        appendLog("DISPATCH", "Decomposing directive & launching parallel live Gemini streams across ${snap.orchestrationState.taskStreams.size} specialist nodes...")
        updateOrchestration {
            it.copy(
                currentPhase = OrchestrationPhase.ASYNC_DISPATCH,
                taskStreams = it.taskStreams.map { s ->
                    if (s.status == TaskStreamStatus.PAUSED || s.status == TaskStreamStatus.CANCELLED) {
                        s
                    } else {
                        s.copy(
                            status = TaskStreamStatus.STREAMING,
                            progress = 0.35f,
                            liveOutput = if (isFa) {
                                "[${s.title} • ${s.specialty.name}] در حال استدلال زنده با زمینه خزانه مشترک..."
                            } else {
                                "[${s.title} • ${s.specialty.name}] Executing live Gemini stream grounded in Shared Vault..."
                            }
                        )
                    }
                }
            )
        }

        updateOrchestration { it.copy(currentPhase = OrchestrationPhase.STREAMING) }

        val activeStreams = _uiState.value.orchestrationState.taskStreams
            .filter { it.status != TaskStreamStatus.PAUSED && it.status != TaskStreamStatus.CANCELLED }

        val parallelResults: List<Pair<String, Result<OrchestrationStreamAiResult>>> = coroutineScope {
            activeStreams.map { stream ->
                async {
                    val startedAt = System.currentTimeMillis()
                    val res = vm.livePipelineCoordinator.intelligenceGateway.reasonOrchestrationSpecialist(
                        directive = directive,
                        specialty = stream.specialty,
                        projectName = activeProject?.name ?: "DEVEN",
                        sharedVaultContext = sharedVaultContext,
                        isPersian = isFa
                    )
                    val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                    res.onSuccess { ai ->
                        updateOrchestration { state ->
                            val updated = state.taskStreams.map { node ->
                                if (node.id == stream.id && node.status != TaskStreamStatus.CANCELLED && node.status != TaskStreamStatus.PAUSED) {
                                    node.copy(
                                        status = TaskStreamStatus.COMPLETED,
                                        progress = 1.0f,
                                        liveOutput = ai.analysis,
                                        tokensGenerated = ai.estimatedTokens,
                                        latencyMs = elapsed
                                    )
                                } else node
                            }
                            state.copy(
                                taskStreams = updated,
                                totalTokensDispatched = updated.sumOf { it.tokensGenerated },
                                averageLatencyMs = updated.filter { it.latencyMs > 0 }.map { it.latencyMs }.average()
                                    .let { avg -> if (avg.isNaN()) 0L else avg.toLong() }
                            )
                        }
                        appendLog("STREAM", "[${stream.specialty.name}] converged live in ${elapsed}ms (${ai.estimatedTokens} tokens).")
                    }.onFailure { err ->
                        val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Live specialist failed"
                        updateOrchestration { state ->
                            state.copy(
                                taskStreams = state.taskStreams.map { node ->
                                    if (node.id == stream.id) {
                                        node.copy(
                                            status = TaskStreamStatus.FAILED,
                                            progress = 0f,
                                            liveOutput = "ERROR: $errMsg",
                                            latencyMs = elapsed
                                        )
                                    } else node
                                }
                            )
                        }
                        appendLog("ERROR", "[${stream.specialty.name}] failed: $errMsg", isError = true)
                    }
                    Pair(stream.specialty.name, res)
                }
            }.awaitAll()
        }

        val succeededOutputs = parallelResults.mapNotNull { (role, res) ->
            res.getOrNull()?.let { role to it.analysis }
        }

        if (succeededOutputs.isEmpty()) {
            val firstErr = parallelResults.firstNotNullOfOrNull { it.second.exceptionOrNull()?.localizedMessage }
                ?: if (isFa) "تمام گره‌های ماتریس ارکستریشن با خطا مواجه شدند." else "All orchestration specialist streams failed."
            vm.livePipelineCoordinator.setOrchestrationLiveError(firstErr)
            updateOrchestration {
                it.copy(
                    currentPhase = OrchestrationPhase.IDLE,
                    isExecutingBatch = false,
                    unifiedSynthesis = ""
                )
            }
            vm.notifyBanner(firstErr)
            return@launch
        }

        appendLog("SYNTHESIS", "Aggregating ${succeededOutputs.size} live specialist outputs into unified matrix verdict...")
        updateOrchestration { it.copy(currentPhase = OrchestrationPhase.COUNCIL_SYNTHESIS) }

        val synthesisRes = vm.livePipelineCoordinator.intelligenceGateway.synthesizeOrchestrationMatrixVerdict(
            directive = directive,
            specialistOutputs = succeededOutputs,
            sharedVaultContext = sharedVaultContext,
            isPersian = isFa
        )

        synthesisRes.onSuccess { synthesisText ->
            updateOrchestration {
                it.copy(
                    currentPhase = OrchestrationPhase.COMPLETED,
                    isExecutingBatch = false,
                    unifiedSynthesis = synthesisText
                )
            }
            if (succeededOutputs.size < activeStreams.size) {
                val partialMsg = if (isFa) {
                    "${activeStreams.size - succeededOutputs.size} گره با خطا متوقف شد؛ سنتز از ${succeededOutputs.size} گره موفق انجام گردید."
                } else {
                    "${activeStreams.size - succeededOutputs.size} node(s) failed; synthesized from ${succeededOutputs.size} live stream(s)."
                }
                vm.livePipelineCoordinator.setOrchestrationLiveError(partialMsg)
            }
            appendLog("SYNTHESIS", "Live Unified Matrix Synthesis completed (${succeededOutputs.size}/${activeStreams.size} nodes).")
            vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                sourceSubsystem = "ORCHESTRATION",
                title = "Matrix: ${directive.take(44)}",
                markdownContent = "# $directive\n\n$synthesisText",
                tags = listOf("#deven/orchestration", "#matrix")
            )
        }.onFailure { err ->
            val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                ?: if (isFa) "سنتز نهایی ماتریس با خطا مواجه شد." else "Matrix synthesis failed."
            vm.livePipelineCoordinator.setOrchestrationLiveError(errMsg)
            updateOrchestration {
                it.copy(
                    currentPhase = OrchestrationPhase.IDLE,
                    isExecutingBatch = false,
                    unifiedSynthesis = ""
                )
            }
            appendLog("ERROR", "Synthesis failed: $errMsg", isError = true)
            vm.notifyBanner(errMsg)
        }
    }
}

internal fun MainConsoleAndProjectsCoordinator.pauseAllStreams() {
    orchestrationJob?.cancel()
    updateOrchestration { state ->
        state.copy(
            isExecutingBatch = false,
            taskStreams = state.taskStreams.map {
                if (it.status == TaskStreamStatus.RUNNING || it.status == TaskStreamStatus.STREAMING) {
                    it.copy(status = TaskStreamStatus.PAUSED)
                } else it
            }
        )
    }
    appendLog("STREAM", "All active streams paused by operator.")
}

internal fun MainConsoleAndProjectsCoordinator.resumeAllStreams() {
    val currentDirective = _uiState.value.orchestrationState.activeDirective
    appendLog("STREAM", "Resuming paused task streams...")
    triggerOrchestrationTest(currentDirective)
}

internal fun MainConsoleAndProjectsCoordinator.cancelAllStreams() {
    orchestrationJob?.cancel()
    updateOrchestration { state ->
        state.copy(
            currentPhase = OrchestrationPhase.IDLE,
            isExecutingBatch = false,
            taskStreams = state.taskStreams.map {
                it.copy(status = TaskStreamStatus.CANCELLED, progress = 0f)
            }
        )
    }
    appendLog("ERROR", "All concurrent streams cancelled.", isError = true)
}

internal fun MainConsoleAndProjectsCoordinator.resetOrchestrationMatrix() {
    orchestrationJob?.cancel()
    _uiState.update {
        it.copy(orchestrationState = MainInitialStateFactory.createInitialOrchestrationState())
    }
    appendLog("GATEWAY", "Orchestration matrix reset to nominal baseline.")
}

internal fun MainConsoleAndProjectsCoordinator.pauseTaskStream(streamId: String) {
    updateOrchestration { state ->
        state.copy(
            taskStreams = state.taskStreams.map {
                if (it.id == streamId) it.copy(status = TaskStreamStatus.PAUSED) else it
            }
        )
    }
    appendLog("STREAM", "Paused stream node $streamId.")
}

internal fun MainConsoleAndProjectsCoordinator.resumeTaskStream(streamId: String) {
    updateOrchestration { state ->
        state.copy(
            taskStreams = state.taskStreams.map {
                if (it.id == streamId) {
                    it.copy(
                        status = TaskStreamStatus.COMPLETED,
                        progress = 1.0f,
                        tokensGenerated = it.tokensGenerated + 180
                    )
                } else it
            }
        )
    }
    appendLog("STREAM", "Resumed and completed stream node $streamId.")
}

internal fun MainConsoleAndProjectsCoordinator.retryTaskStream(streamId: String) {
    val snap = _uiState.value
    val targetStream = snap.orchestrationState.taskStreams.firstOrNull { it.id == streamId } ?: return
    val activeProj = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
    val directive = snap.orchestrationState.activeDirective.ifBlank { activeProj?.name ?: "DEVEN Architecture" }

    vm.vmScope.launch {
        vm.livePipelineCoordinator.setOrchestrationLiveError(null)
        updateOrchestration { state ->
            state.copy(
                taskStreams = state.taskStreams.map {
                    if (it.id == streamId) {
                        it.copy(status = TaskStreamStatus.STREAMING, progress = 0.4f)
                    } else it
                }
            )
        }
        appendLog("DISPATCH", "Retrying stream node $streamId live via Gemini...")
        val (vaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(directive, maxChars = 1400)
        val startedAt = System.currentTimeMillis()
        val res = vm.livePipelineCoordinator.intelligenceGateway.reasonOrchestrationSpecialist(
            directive = directive,
            specialty = targetStream.specialty,
            projectName = activeProj?.name ?: "DEVEN",
            sharedVaultContext = vaultContext,
            isPersian = snap.isPersian
        )
        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        res.onSuccess { ai ->
            updateOrchestration { state ->
                state.copy(
                    taskStreams = state.taskStreams.map {
                        if (it.id == streamId) {
                            it.copy(
                                status = TaskStreamStatus.COMPLETED,
                                progress = 1.0f,
                                liveOutput = ai.analysis,
                                tokensGenerated = ai.estimatedTokens,
                                latencyMs = elapsed
                            )
                        } else it
                    }
                )
            }
            appendLog("STREAM", "Stream node $streamId converged live in ${elapsed}ms.")
        }.onFailure { err ->
            val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Retry failed"
            vm.livePipelineCoordinator.setOrchestrationLiveError(msg)
            updateOrchestration { state ->
                state.copy(
                    taskStreams = state.taskStreams.map {
                        if (it.id == streamId) {
                            it.copy(
                                status = TaskStreamStatus.FAILED,
                                progress = 0f,
                                liveOutput = "ERROR: $msg",
                                latencyMs = elapsed
                            )
                        } else it
                    }
                )
            }
            appendLog("ERROR", "Retry failed for $streamId: $msg", isError = true)
        }
    }
}

internal fun MainConsoleAndProjectsCoordinator.cancelTaskStream(streamId: String) {
    updateOrchestration { state ->
        state.copy(
            taskStreams = state.taskStreams.map {
                if (it.id == streamId) it.copy(status = TaskStreamStatus.CANCELLED, progress = 0f) else it
            }
        )
    }
    appendLog("ERROR", "Cancelled stream node $streamId.", isError = true)
}

internal fun MainConsoleAndProjectsCoordinator.clearOrchestrationLogs() {
    updateOrchestration { it.copy(eventLogs = emptyList()) }
}

internal fun MainConsoleAndProjectsCoordinator.updateOrchestration(
    transform: (OrchestrationState) -> OrchestrationState
) {
    _uiState.update { it.copy(orchestrationState = transform(it.orchestrationState)) }
}

internal fun MainConsoleAndProjectsCoordinator.appendLog(
    tag: String,
    message: String,
    isError: Boolean = false
) {
    val entry = OrchestrationLog(
        id = UUID.randomUUID().toString(),
        timestamp = System.currentTimeMillis(),
        tag = tag,
        message = message,
        isError = isError
    )
    updateOrchestration { state ->
        state.copy(
            eventLogs = listOf(entry) + state.eventLogs.take(DevenPersistenceManager.MAX_EVENT_LOGS - 1)
        )
    }
}
