package com.example.viewmodel

import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import kotlinx.coroutines.flow.update

/**
 * Diagnostics, sandbox, semantic clustering, stress simulation, security audit,
 * SQLite studio, refactor patches, CPM, SHA-256 integrity, Monte Carlo risk,
 * MCP JSON Schema validation, semantic prompt compression, and Time-Travel extensions
 * extracted from [MainAdvancedEnginesCoordinator].
 */
internal fun MainAdvancedEnginesCoordinator.toggleExecutiveReportPreview() {
    val snap = _uiState.value
    val existingReport = snap.latestExecutiveReport
        ?: DevenAdvancedSystemsEngine.generateExecutivePdfAndHtmlReport(snap)
    val nextVisible = !snap.isExecutiveReportPreviewVisible
    _uiState.update { state ->
        state.copy(
            latestExecutiveReport = existingReport,
            isExecutiveReportPreviewVisible = nextVisible,
            lastStatusBanner = if (state.isPersian) {
                if (nextVisible) "پیش‌نمایش تعاملی گزارش اجرایی فعال شد." else "پیش‌نمایش گزارش بسته شد."
            } else {
                if (nextVisible) "Interactive Executive Report preview opened." else "Executive Report preview closed."
            }
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.updateCommandInput(input: String) {
    _uiState.update { it.copy(commandInput = input) }
}

internal fun MainAdvancedEnginesCoordinator.updateSandboxScriptInput(script: String) {
    _uiState.update { it.copy(sandboxScriptInput = script) }
}

internal fun MainAdvancedEnginesCoordinator.runInAppCodeAndUnitTestSandbox(scriptOverride: String = "") {
    val snap = _uiState.value
    val effectiveScript = scriptOverride.trim().ifBlank { snap.sandboxScriptInput }
    val result = DevenAdvancedSystemsEngine.executeHybridScriptAndUnitTestSandbox(
        scriptSource = effectiveScript,
        state = snap
    )
    val bottleneck = DevenAdvancedSystemsEngine.analyzeSystemBottlenecks(snap)

    _uiState.update { state ->
        state.copy(
            sandboxScriptInput = effectiveScript,
            latestSandboxResult = result,
            bottleneckDiagnostic = bottleneck,
            lastStatusBanner = if (state.isPersian) result.summaryFa else result.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.runHybridSemanticSearchAndClustering(queryOverride: String = "") {
    val snap = _uiState.value
    val effectiveQuery = queryOverride.trim().ifBlank {
        snap.semanticSearchQuery.ifBlank { snap.ftsSearchQuery }
    }
    val (hits, clusters) = DevenAdvancedSystemsEngine.executeHybridSemanticSearchAndClustering(
        query = effectiveQuery,
        state = snap
    )
    val perf = DevenAdvancedSystemsEngine.collectPerformanceTelemetry()

    _uiState.update { state ->
        state.copy(
            semanticSearchQuery = effectiveQuery,
            hybridSemanticHits = hits,
            semanticKnowledgeClusters = clusters,
            performanceTelemetry = perf,
            lastStatusBanner = if (state.isPersian) {
                "جستجوی معنایی هیبریدی و خوشه‌بندی گراف دانش انجام شد: ${hits.size} نتیجه معنایی + ${clusters.size} خوشه موضوعی."
            } else {
                "Hybrid semantic search & clustering completed: ${hits.size} semantic hits + ${clusters.size} knowledge clusters."
            }
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.runMcpAndCouncilStressSimulation(
    concurrency: Int = 36,
    totalRequests: Int = 180
) {
    val snap = _uiState.value
    val report = DevenAdvancedSystemsEngine.runNetworkStressAndChaosSimulation(
        concurrencyLevel = concurrency,
        totalRequests = totalRequests,
        state = snap
    )
    val bottleneck = DevenAdvancedSystemsEngine.analyzeSystemBottlenecks(snap)

    _uiState.update { state ->
        state.copy(
            latestStressSimulationReport = report,
            bottleneckDiagnostic = bottleneck,
            lastStatusBanner = if (state.isPersian) report.summaryFa else report.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.runLiveSecurityAndPrivacyAudit(autoSanitize: Boolean = true) {
    val snap = _uiState.value
    if (autoSanitize) {
        DevenAdvancedSystemsEngine.createSafeRestorePoint(snap)
    }
    val report = DevenAdvancedSystemsEngine.runLiveSecurityAuditAndPrivacyScan(
        state = snap,
        autoSanitize = autoSanitize
    )
    val secretRegex = Regex("(sk-[a-zA-Z0-9]{16,}|ghp_[a-zA-Z0-9]{16,}|AIza[0-9A-Za-z\\-_]{20,})")

    _uiState.update { state ->
        val sanitizedCmd = if (autoSanitize) {
            state.commandInput.replace(secretRegex, "[REDACTED_SECRET]")
        } else {
            state.commandInput
        }
        val sanitizedForge = if (autoSanitize) {
            state.forgeDirectiveInput.replace(secretRegex, "[REDACTED_SECRET]")
        } else {
            state.forgeDirectiveInput
        }
        state.copy(
            commandInput = sanitizedCmd,
            forgeDirectiveInput = sanitizedForge,
            latestSecurityAuditReport = report,
            lastStatusBanner = if (state.isPersian) report.summaryFa else report.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.refreshSystemBottleneckAnalyzer() {
    val snap = _uiState.value
    val bottleneck = DevenAdvancedSystemsEngine.analyzeSystemBottlenecks(snap)
    val perf = DevenAdvancedSystemsEngine.collectPerformanceTelemetry()
    _uiState.update { state ->
        state.copy(
            bottleneckDiagnostic = bottleneck,
            performanceTelemetry = perf,
            lastStatusBanner = if (state.isPersian) bottleneck.activeHotspotFa else bottleneck.activeHotspotEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.toggleFloatingCommandHud() {
    _uiState.update { state ->
        state.copy(isFloatingHudExpanded = !state.isFloatingHudExpanded)
    }
}

internal fun MainAdvancedEnginesCoordinator.runSqliteDatabaseStudioAndExport() {
    val snap = _uiState.value
    val studio = DevenAdvancedSystemsEngine.inspectSqliteDatabaseAndExportCsvJson(
        state = snap,
        exportFiles = true
    )
    val perf = DevenAdvancedSystemsEngine.collectPerformanceTelemetry()
    _uiState.update { state ->
        state.copy(
            sqliteStudioSnapshot = studio,
            performanceTelemetry = perf,
            lastStatusBanner = if (state.isPersian) studio.summaryFa else studio.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.applyAutomatedRefactorPatch(patchId: String) {
    val snap = _uiState.value
    DevenAdvancedSystemsEngine.createSafeRestorePoint(snap)
    val target = snap.codeRefactorPatches.find { it.id == patchId }
        ?: snap.codeRefactorPatches.firstOrNull()
        ?: return

    val diff = DevenAdvancedSystemsEngine.computeLiveDiffComparison(
        leftTitle = "${target.targetFileOrModule} (Before)",
        leftContent = target.beforeSnippet,
        rightTitle = "${target.targetFileOrModule} (Patched -${target.complexityReductionPercent}% Complexity)",
        rightContent = target.afterSnippet
    )

    _uiState.update { state ->
        val updatedPatches = state.codeRefactorPatches.map { p ->
            if (p.id == target.id) p.copy(isAppliedToWorkspace = true) else p
        }
        state.copy(
            codeRefactorPatches = updatedPatches,
            liveDiffComparison = diff,
            lastStatusBanner = if (state.isPersian) {
                "پچ معماری «${target.titleFa}» اعمال شد (کاهش پیچیدگی: ${target.complexityReductionPercent}٪)."
            } else {
                "Applied architectural patch '${target.titleEn}' (-${target.complexityReductionPercent}% complexity)."
            }
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.runCriticalPathAnalysisAndBalanceTasks() {
    val snap = _uiState.value
    val (cpmReport, balancedProjects) = DevenAdvancedSystemsEngine.analyzeProjectCriticalPathAndBalance(
        projects = snap.projects
    )
    _uiState.update { state ->
        state.copy(
            projects = balancedProjects,
            criticalPathReport = cpmReport,
            lastStatusBanner = if (state.isPersian) cpmReport.summaryFa else cpmReport.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.runWorkspaceSha256IntegrityAndOrphanResolver(autoResolve: Boolean = true) {
    val snap = _uiState.value
    val (manifestReport, resolvedState) = DevenAdvancedSystemsEngine.computeWorkspaceIntegrityManifestAndResolveOrphans(
        state = snap,
        autoResolveOrphans = autoResolve
    )
    if (manifestReport.orphanWikiLinksAutoResolvedCount > 0) {
        DevenPersistenceManager.writeObsidianVaultFiles(resolvedState.obsidianNotes)
    }
    val syncPulse = DevenAdvancedSystemsEngine.emitGlobalSyncPulse(
        sourceSubsystem = "SHA256_INTEGRITY_RESOLVER",
        state = resolvedState
    )
    val coherenceReport = DevenAdvancedSystemsEngine.computeMasterSystemCoherenceReport(
        state = resolvedState,
        compaction = resolvedState.storageCompactionReport,
        latestPulse = syncPulse
    )

    _uiState.update { state ->
        val updatedPulses = (listOf(syncPulse) + state.globalSyncPulses).take(12)
        state.copy(
            obsidianNotes = resolvedState.obsidianNotes,
            workspaceIntegrityManifest = manifestReport,
            globalSyncPulses = updatedPulses,
            masterCoherenceReport = coherenceReport,
            lastStatusBanner = if (state.isPersian) manifestReport.summaryFa else manifestReport.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.setWorkspaceModuleCategoryFilter(category: String) {
    val clean = category.trim().ifBlank { "ALL" }
    _uiState.update { state ->
        val updatedCoherence = state.masterCoherenceReport.copy(activeCategoryFilter = clean)
        state.copy(
            workspaceCategoryFilter = clean,
            masterCoherenceReport = updatedCoherence,
            lastStatusBanner = if (state.isPersian) {
                "فیلتر دسته‌بندی بخش‌های سیستم روی «$clean» تنظیم شد."
            } else {
                "Set workspace module category filter to '$clean'."
            }
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.toggleModuleSectionCollapsed(sectionId: String) {
    val cleanId = sectionId.trim()
    if (cleanId.isBlank()) return
    _uiState.update { state ->
        val nextSet = state.collapsedModuleIds.toMutableSet()
        if (!nextSet.add(cleanId)) {
            nextSet.remove(cleanId)
        }
        state.copy(collapsedModuleIds = nextSet)
    }
}

internal fun MainAdvancedEnginesCoordinator.expandOrCollapseAllModules(collapseAll: Boolean) {
    val allSectionIds = setOf(
        "sec_executive_reports",
        "sec_wal_profiler",
        "sec_floating_hud",
        "sec_forge_debugger",
        "sec_vault_semantic",
        "sec_workflows_resilience"
    )
    _uiState.update { state ->
        state.copy(
            collapsedModuleIds = if (collapseAll) allSectionIds else emptySet(),
            lastStatusBanner = if (state.isPersian) {
                if (collapseAll) "تمامی کارت‌های ماژولار برای نمای خلاصه جمع شدند." else "تمامی کارت‌های ماژولار باز شدند."
            } else {
                if (collapseAll) "Collapsed all modular sections into compact view." else "Expanded all modular sections."
            }
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.runMonteCarloProjectRiskSimulator(trials: Int = 1000) {
    val snap = _uiState.value
    val mcReport = DevenAdvancedSystemsEngine.runMonteCarloProjectRiskSimulation(
        projects = snap.projects,
        trials = trials
    )
    val syncPulse = DevenAdvancedSystemsEngine.emitGlobalSyncPulse(
        sourceSubsystem = "MONTE_CARLO_RISK_SIM",
        state = snap
    )
    _uiState.update { state ->
        state.copy(
            monteCarloRiskReport = mcReport,
            globalSyncPulses = (listOf(syncPulse) + state.globalSyncPulses).take(12),
            lastStatusBanner = if (state.isPersian) mcReport.summaryFa else mcReport.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.validateMcpJsonSchemaContract(
    serverId: String = "mcp_obsidian",
    toolName: String = "upsert_obsidian_note",
    rawJsonPayload: String = """{"title": "Architecture Spec", "folder": "01_Graph", "tags": ["#deven", "#verified"]}"""
) {
    val result = DevenAdvancedSystemsEngine.validateMcpPayloadAgainstJsonSchema(
        serverId = serverId,
        toolName = toolName,
        rawJsonPayload = rawJsonPayload
    )
    _uiState.update { state ->
        state.copy(
            mcpSchemaValidationResult = result,
            lastStatusBanner = if (state.isPersian) result.summaryFa else result.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.compressActivePromptWithSemanticPreservation() {
    val snap = _uiState.value
    val activePrompt = snap.compiledPrompts.firstOrNull { it.id == snap.activePromptArtifactId }
        ?: snap.compiledPrompts.firstOrNull()
        ?: return

    val (compReport, compressedPrompt) = DevenAdvancedSystemsEngine.compressPromptWithSemanticLockPreservation(
        prompt = activePrompt,
        memories = snap.memories
    )
    val diff = DevenAdvancedSystemsEngine.computeLiveDiffComparison(
        leftTitle = "${activePrompt.title} (Original ${compReport.originalTokensCount} tok)",
        leftContent = activePrompt.compiledContent,
        rightTitle = "${activePrompt.title} (Compressed ${compReport.compressedTokensCount} tok)",
        rightContent = compressedPrompt.compiledContent
    )

    _uiState.update { state ->
        val updatedPrompts = state.compiledPrompts.map {
            if (it.id == compressedPrompt.id) compressedPrompt else it
        }
        DevenPersistenceManager.saveCompiledPrompts(updatedPrompts)
        state.copy(
            compiledPrompts = updatedPrompts,
            promptCompressionReport = compReport,
            liveDiffComparison = diff,
            lastStatusBanner = if (state.isPersian) compReport.summaryFa else compReport.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.captureTimeTravelCheckpoint(
    eventLabelFa: String = "ثبت دستی نقطه زمانی تصمیم و وضعیت سیستم",
    eventLabelEn: String = "Manual Decision & Workspace State Time-Point"
) {
    val snap = _uiState.value
    val snapshot = DevenAdvancedSystemsEngine.captureTimeTravelDecisionSnapshot(
        state = snap,
        eventLabelFa = eventLabelFa,
        eventLabelEn = eventLabelEn,
        triggerSubsystem = "TIME_TRAVEL_RECORDER"
    )
    _uiState.update { state ->
        val updatedTimeline = (listOf(snapshot) + state.timeTravelTimeline).take(16)
        state.copy(
            timeTravelTimeline = updatedTimeline,
            activeTimeTravelSnapshotId = snapshot.id,
            lastStatusBanner = if (state.isPersian) snapshot.summaryFa else snapshot.summaryEn
        )
    }
}

internal fun MainAdvancedEnginesCoordinator.replayAndRestoreTimeTravelSnapshot(snapshotId: String): Boolean {
    val snap = _uiState.value
    val targetMeta = snap.timeTravelTimeline.firstOrNull { it.id == snapshotId } ?: return false
    val (restoredOk, restoredState) = DevenAdvancedSystemsEngine.restoreTimeTravelSnapshotById(
        snapshotId = snapshotId,
        currentState = snap
    )
    if (!restoredOk) return false

    val diff = DevenAdvancedSystemsEngine.computeLiveDiffComparison(
        leftTitle = "Current State (${snap.obsidianNotes.size} notes, ${snap.projects.sumOf { it.tasks.size }} tasks)",
        leftContent = snap.compiledPrompts.firstOrNull()?.compiledContent ?: "",
        rightTitle = "Time-Travel #${targetMeta.sequenceOrder} (${targetMeta.eventLabelEn})",
        rightContent = restoredState.compiledPrompts.firstOrNull()?.compiledContent ?: ""
    )

    _uiState.update {
        restoredState.copy(
            liveDiffComparison = diff,
            lastStatusBanner = if (restoredState.isPersian) {
                "بازپخش و بازگشت زمانی به «${targetMeta.eventLabelFa}» [SHA256: ${targetMeta.sha256StateDigest.take(8)}] انجام شد."
            } else {
                "Replayed & restored Time-Travel snapshot '${targetMeta.eventLabelEn}' [SHA256: ${targetMeta.sha256StateDigest.take(8)}]."
            }
        )
    }
    return true
}
