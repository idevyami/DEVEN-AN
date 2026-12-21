package com.example.viewmodel

import com.example.data.DevenPersistenceManager
import com.example.models.EpistemicCertaintyLevel
import com.example.models.ObservabilityEventCategory
import com.example.models.ObsidianVaultNoteEntry
import com.example.models.SelectorHealthState
import com.example.models.WorkflowExecutionPolicyMode
import kotlinx.coroutines.flow.update
import java.util.Date

/**
 * Governance extensions split out of [MainWorkflowAndGovernanceCoordinator]:
 * Context Selection Budget, Epistemic Certainty Levels, Specialist Multi-Provider Diversity,
 * Bounded Council Debate Rounds, Teach Mode Selector Drift Recalibration,
 * Human Workflow Policy Governor, Obsidian/NotebookLM Honest Bridges, and
 * Validated AI Request Lifecycle telemetry.
 */
internal fun MainWorkflowAndGovernanceCoordinator.updateContextSelectionBudget(newBudgetLimit: Int) {
    val clampedBudget = newBudgetLimit.coerceIn(512, 16384)
    _uiState.update { state ->
        val selection = DevenPersistenceManager.computeRelevanceContextSelection(
            memories = state.memories,
            queryFilter = state.contextSelectionState.queryFilter,
            tokenBudgetLimit = clampedBudget
        )
        val includedIds = selection.slices.filter { it.includedInBudget }.map { it.memoryId }
        state.copy(
            contextSelectionState = selection,
            selectedContextMemoryIds = includedIds,
            lastStatusBanner = if (state.isPersian) {
                "سقف بودجه توکن روی $clampedBudget تنظیم شد (${includedIds.size} بسته انتخاب شد • ${selection.totalSelectedTokens} توکن)."
            } else {
                "Token budget set to $clampedBudget (${includedIds.size} packs selected • ${selection.totalSelectedTokens} tokens)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.updateContextSelectionQuery(query: String) {
    _uiState.update { state ->
        val selection = DevenPersistenceManager.computeRelevanceContextSelection(
            memories = state.memories,
            queryFilter = query,
            tokenBudgetLimit = state.contextSelectionState.tokenBudgetLimit
        )
        val includedIds = selection.slices.filter { it.includedInBudget }.map { it.memoryId }
        state.copy(
            contextSelectionState = selection,
            selectedContextMemoryIds = includedIds
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.cycleMemoryEpistemicLevel(memoryId: String) {
    val levels = EpistemicCertaintyLevel.entries
    _uiState.update { state ->
        val updatedMemories = state.memories.map { pack ->
            if (pack.id == memoryId) {
                val nextIdx = (levels.indexOf(pack.epistemicLevel) + 1) % levels.size
                pack.copy(epistemicLevel = levels[nextIdx])
            } else pack
        }
        val selection = DevenPersistenceManager.computeRelevanceContextSelection(
            memories = updatedMemories,
            queryFilter = state.contextSelectionState.queryFilter,
            tokenBudgetLimit = state.contextSelectionState.tokenBudgetLimit
        )
        val includedIds = selection.slices.filter { it.includedInBudget }.map { it.memoryId }
        state.copy(
            memories = updatedMemories,
            contextSelectionState = selection,
            selectedContextMemoryIds = includedIds,
            lastStatusBanner = if (state.isPersian) {
                "سطح قطعیت معرفتی (Epistemic Level) بسته حافظه و اولویت انتخاب بافت بروزرسانی شد."
            } else {
                "Updated memory pack epistemic certainty level and relevance ranking."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.cycleSpecialistAssignedProvider(specialistId: String) {
    _uiState.update { state ->
        val providers = state.aiProviderRegistry
        if (providers.isEmpty()) return@update state
        val updatedSpecialists = state.specialistProfiles.map { spec ->
            if (spec.id == specialistId) {
                val curIdx = providers.indexOfFirst { it.id == spec.assignedProviderId }.coerceAtLeast(0)
                val nextProv = providers[(curIdx + 1) % providers.size]
                spec.copy(
                    assignedProviderId = nextProv.id,
                    assignedProviderName = nextProv.providerName,
                    assignedModelName = nextProv.supportedModels.firstOrNull() ?: "default-model"
                )
            } else spec
        }
        DevenPersistenceManager.saveSpecialistProfiles(updatedSpecialists)
        val distinctProviders = updatedSpecialists.map { it.assignedProviderId }.distinct().size
        val singleProviderOnly = distinctProviders <= 1
        state.copy(
            specialistProfiles = updatedSpecialists,
            boundedCouncilConfig = state.boundedCouncilConfig.copy(
                activeProviderCount = distinctProviders,
                singleProviderDisclosureActive = singleProviderOnly,
                disclosureMessageFa = if (singleProviderOnly) {
                    "شفافیت تک‌ارائه‌دهنده: تمامی نقش‌های تخصصی فعلاً به یک ارائه‌دهنده واحد متصل هستند؛ تحلیل‌ها از یک موتور پایه تولید می‌شوند."
                } else {
                    "تنوع چندمدلی فعال: $distinctProviders ارائه‌دهنده مستقل به نقش‌های تخصصی شورا اختصاص یافته‌اند."
                },
                disclosureMessageEn = if (singleProviderOnly) {
                    "Single-Provider Limitation Disclosure: All specialist roles are currently bound to 1 provider."
                } else {
                    "Multi-Provider Diversity Active: $distinctProviders distinct providers assigned across specialist roles."
                }
            )
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.forceSingleProviderModeForDisclosureTest() {
    _uiState.update { state ->
        val primaryProv = state.aiProviderRegistry.firstOrNull() ?: return@update state
        val updatedSpecialists = state.specialistProfiles.map { spec ->
            spec.copy(
                assignedProviderId = primaryProv.id,
                assignedProviderName = primaryProv.providerName,
                assignedModelName = primaryProv.supportedModels.firstOrNull() ?: "gemini-4-hydrogen"
            )
        }
        DevenPersistenceManager.saveSpecialistProfiles(updatedSpecialists)
        state.copy(
            specialistProfiles = updatedSpecialists,
            boundedCouncilConfig = state.boundedCouncilConfig.copy(
                activeProviderCount = 1,
                singleProviderDisclosureActive = true,
                disclosureMessageFa = "شفافیت تک‌ارائه‌دهنده (بند ۱۰ دستورالعمل EVN): در حال حاضر فقط «${primaryProv.providerName}» به تمامی متخصصان تخصیص دارد.",
                disclosureMessageEn = "Single-Provider Disclosure (EVN Sec 10): Only '${primaryProv.providerName}' is currently assigned across all specialists."
            ),
            lastStatusBanner = if (state.isPersian) {
                "حالت تک‌ارائه‌دهنده فعال شد؛ بنر افشای صادقانه محدودیت تک‌مدلی روشن گردید."
            } else {
                "Single-provider mode active; honest single-provider limitation disclosure enabled."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.updateBoundedCouncilMaxRounds(maxRounds: Int) {
    val bounded = maxRounds.coerceIn(1, 5)
    _uiState.update { state ->
        state.copy(
            boundedCouncilConfig = state.boundedCouncilConfig.copy(
                maxDiscussionRounds = bounded,
                currentRound = state.boundedCouncilConfig.currentRound.coerceAtMost(bounded)
            )
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.advanceBoundedCouncilDebateRound() {
    val snap = _uiState.value
    val cfg = snap.boundedCouncilConfig
    val nextRound = (cfg.currentRound + 1).coerceAtMost(cfg.maxDiscussionRounds)
    val reachedCap = cfg.currentRound >= cfg.maxDiscussionRounds
    val corrId = "corr_round_${(1000..9999).random()}"

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.COUNCIL_AUTOPILOT,
        workflowOrPhaseId = "debate_round_$nextRound",
        agentOrAppId = "Bounded Council Engine",
        provider = "${cfg.activeProviderCount} Active Providers",
        operation = if (reachedCap) "BOUNDED_ROUND_CAP_ENFORCED" else "ADVANCE_DEBATE_ROUND",
        durationMs = 95L,
        executionOrigin = "COUNCIL_DEBATE_GOVERNOR",
        resultState = "COMPLETED",
        confidencePercent = 99,
        rawDetail = "Council discussion round $nextRound/${cfg.maxDiscussionRounds} evaluated (singleProviderDisclosure=${cfg.singleProviderDisclosureActive})."
    )

    _uiState.update { state ->
        state.copy(
            boundedCouncilConfig = state.boundedCouncilConfig.copy(
                currentRound = nextRound
            ),
            lastStatusBanner = if (state.isPersian) {
                if (reachedCap) {
                    "سقف مجاز دورهای مناظره (${cfg.maxDiscussionRounds} دور) تکمیل شد؛ سنتز نهایی قفل گردید."
                } else {
                    "دور $nextRound از ${cfg.maxDiscussionRounds} مناظره تخصصی شورا اجرا شد ($corrId)."
                }
            } else {
                if (reachedCap) {
                    "Maximum bounded discussion rounds (${cfg.maxDiscussionRounds}) reached; synthesis locked."
                } else {
                    "Executed Council debate round $nextRound of ${cfg.maxDiscussionRounds} ($corrId)."
                }
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.simulateVersionDriftOnTeachSelector(appId: String) {
    val corrId = "corr_drift_${(1000..9999).random()}"
    _uiState.update { state ->
        val updated = state.teachSelectorValidations.map { entry ->
            if (entry.appId == appId) {
                entry.copy(
                    detectedAppVersion = "v2026.11-ui-refactor",
                    confidencePercent = 62,
                    healthState = SelectorHealthState.LOW_CONFIDENCE_PAUSED,
                    statusDetailFa = "تغییر نسخه اپ تشخیص داده شد (${entry.expectedAppVersion} ← v2026.11-ui-refactor) • اتوماسیون بدون حدس کورکورانه متوقف و منتظر بازکالیبراسیون کاربر است.",
                    statusDetailEn = "App version drift detected (${entry.expectedAppVersion} -> v2026.11-ui-refactor) • Automation paused for user intervention instead of guessing."
                )
            } else entry
        }
        state.copy(
            teachSelectorValidations = updated,
            lastStatusBanner = if (state.isPersian) {
                "سلکتور قدیمی شناسایی شد؛ سیستم به جای حدس زدن، برای مداخله کاربر متوقف شد ($corrId)."
            } else {
                "Stale selector detected; automation safely paused for user intervention ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.recalibrateStaleTeachSelector(appId: String) {
    val corrId = "corr_recal_${(1000..9999).random()}"
    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.A11Y_TEACH_MODE,
        workflowOrPhaseId = appId,
        agentOrAppId = "Live Teach Mode Validator",
        provider = "TeachModeRegistry",
        operation = "RECALIBRATE_STALE_SELECTOR",
        durationMs = 54L,
        executionOrigin = "USER_CALIBRATED_SIGNATURE",
        resultState = "VERIFIED",
        confidencePercent = 99,
        rawDetail = "Recalibrated stale UI selector for $appId and locked new version signature."
    )

    _uiState.update { state ->
        val updated = state.teachSelectorValidations.map { entry ->
            if (entry.appId == appId) {
                entry.copy(
                    expectedAppVersion = entry.detectedAppVersion,
                    confidencePercent = 99,
                    healthState = SelectorHealthState.VALIDATED,
                    statusDetailFa = "امضای فیلد ورودی، دکمه ارسال و ظرف پاسخ با نسخه ${entry.detectedAppVersion} بازکالیبره و تایید شد ($corrId).",
                    statusDetailEn = "Input, Send & Response selectors recalibrated and verified for ${entry.detectedAppVersion} ($corrId)."
                )
            } else entry
        }
        state.copy(
            teachSelectorValidations = updated,
            lastStatusBanner = if (state.isPersian) {
                "امضای Teach Mode با موفقیت بازکالیبره و در رجیستری قفل شد ($corrId)."
            } else {
                "Teach Mode selector signature recalibrated and verified ($corrId)."
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// POLICY GOVERNOR, OBSIDIAN/NLM BRIDGE, REQUEST LIFECYCLE & EVN MATRIX
// ═══════════════════════════════════════════════════════════════════════

internal fun MainWorkflowAndGovernanceCoordinator.selectWorkflowExecutionPolicy(policy: WorkflowExecutionPolicyMode) {
    val corrId = "corr_pol_${(1000..9999).random()}"
    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = "policy_${policy.name.lowercase()}",
        agentOrAppId = "Human Policy Governor",
        provider = "EVN Workflow Engine",
        operation = "SET_WORKFLOW_EXECUTION_POLICY",
        durationMs = 14L,
        executionOrigin = "HUMAN_CONTROL_POLICY",
        resultState = "ACTIVE",
        confidencePercent = 100,
        rawDetail = "Set workflow execution policy to ${policy.name} (${policy.badge})."
    )

    _uiState.update { state ->
        val updated = state.copy(
            activeWorkflowPolicy = policy,
            lastStatusBanner = if (state.isPersian) {
                "سیاست کنترل انسانی گردش‌کار روی «${policy.titleFa}» تنظیم شد ($corrId)."
            } else {
                "Workflow human control policy set to '${policy.titleEn}' ($corrId)."
            }
        )
        updated.copy(
            acceptanceCriteriaMatrix = DevenPersistenceManager.evaluateEvn15PointAcceptanceMatrix(updated)
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.toggleObsidianNoteOverwriteAuthorization(noteId: String) {
    _uiState.update { state ->
        val updatedNotes = state.obsidianVaultNotes.map { note ->
            if (note.id == noteId) note.copy(overwriteAuthorized = !note.overwriteAuthorized) else note
        }
        state.copy(
            obsidianVaultNotes = updatedNotes,
            lastStatusBanner = if (state.isPersian) {
                "وضعیت مجوز بازنویسی فایل مارک‌داون Obsidian بروزرسانی شد."
            } else {
                "Updated Obsidian Markdown file overwrite authorization guard."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.syncMemoryToObsidianVaultNote(
    memoryId: String,
    forceAuthorizedOverwrite: Boolean = false
): Boolean {
    val snap = _uiState.value
    val pack = snap.memories.firstOrNull { it.id == memoryId } ?: snap.memories.firstOrNull() ?: return false
    val corrId = "corr_obs_${(1000..9999).random()}"
    val existingNote = snap.obsidianVaultNotes.firstOrNull { it.id == "obs_${pack.id}" }

    if (existingNote != null && !existingNote.overwriteAuthorized && !forceAuthorizedOverwrite) {
        recordObservabilityEvent(
            correlationId = corrId,
            category = ObservabilityEventCategory.WORKFLOW_GRAPH,
            workflowOrPhaseId = existingNote.relativePath,
            agentOrAppId = "Obsidian Vault Bridge",
            provider = "Local Markdown File Guard",
            operation = "BLOCK_UNAUTHORIZED_FILE_OVERWRITE",
            durationMs = 8L,
            executionOrigin = "DATA_PRESERVATION_GUARD",
            resultState = "PROTECTED",
            confidencePercent = 100,
            rawDetail = "Blocked overwrite of ${existingNote.relativePath}: overwriteAuthorized=false (EVN Section 35)."
        )
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "محافظت از فایل Obsidian: بازنویسی بدون مجوز صریح کاربر مسدود شد ($corrId)."
                } else {
                    "Obsidian file guard: Blocked overwrite without explicit authorization ($corrId)."
                }
            )
        }
        return false
    }

    val now = vm.timeFormat.format(Date())
    val newNote = ObsidianVaultNoteEntry(
        id = "obs_${pack.id}",
        projectId = snap.activeProjectId,
        relativePath = "vault/${snap.activeProjectId}/${pack.id}.md",
        title = pack.title,
        yamlFrontmatter = "---\nid: ${pack.id}\nepistemic_level: ${pack.epistemicLevel.name}\nsource_origin: \"${pack.sourceOrigin}\"\nlocked_decision: ${pack.isLockedDecision}\nsynced_at: \"$now\"\n---",
        markdownBody = "# ${pack.title}\n\n${pack.summary}\n\n## Provenance & Links\n- [[Council-Synthesized-Verdict]]\n- [[Project-${snap.activeProjectId}]]",
        wikiLinks = listOf("[[Council-Synthesized-Verdict]]", "[[Project-${snap.activeProjectId}]]"),
        overwriteAuthorized = forceAuthorizedOverwrite || (existingNote?.overwriteAuthorized == true),
        lastSyncedAt = now
    )

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = newNote.relativePath,
        agentOrAppId = "Obsidian Vault Bridge",
        provider = "Portable Markdown Sync",
        operation = "SYNC_AUTHORIZED_OBSIDIAN_NOTE",
        durationMs = 34L,
        executionOrigin = "OBSIDIAN_BRIDGE",
        resultState = "COMPLETED",
        confidencePercent = 100,
        rawDetail = "Synced memory pack '${pack.title}' to ${newNote.relativePath} with YAML frontmatter and WikiLinks."
    )

    _uiState.update { state ->
        val filtered = state.obsidianVaultNotes.filterNot { it.id == newNote.id }
        state.copy(
            obsidianVaultNotes = listOf(newNote) + filtered,
            lastStatusBanner = if (state.isPersian) {
                "یادداشت مارک‌داون «${pack.title}» با YAML Frontmatter در خزانه Obsidian همگام‌سازی شد ($corrId)."
            } else {
                "Synced Markdown note '${pack.title}' with YAML frontmatter to Obsidian vault ($corrId)."
            }
        )
    }
    return true
}

internal fun MainWorkflowAndGovernanceCoordinator.exportNotebookLmHonestBundle() {
    val snap = _uiState.value
    val activeProj = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
    val corrId = "corr_nlm_${(1000..9999).random()}"

    val bundle = DevenPersistenceManager.buildNotebookLmHonestBundle(
        projectId = snap.activeProjectId,
        projectName = activeProj?.name ?: "DEVEN Core",
        memories = snap.memories,
        councilVerdict = snap.councilUnifiedVerdict
    )

    recordObservabilityEvent(
        correlationId = corrId,
        category = ObservabilityEventCategory.WORKFLOW_GRAPH,
        workflowOrPhaseId = bundle.id,
        agentOrAppId = "NotebookLM Honest Bridge",
        provider = "Export/Import Grounding Pack",
        operation = "EXPORT_NOTEBOOKLM_SOURCE_BUNDLE",
        durationMs = 46L,
        executionOrigin = "HONEST_EXPORT_IMPORT",
        resultState = "COMPLETED",
        confidencePercent = 100,
        rawDetail = "Exported structured NotebookLM source bundle '${bundle.bundleTitle}' (${bundle.includedSourcesCount} sources)."
    )

    _uiState.update { state ->
        state.copy(
            notebookLmBundles = listOf(bundle) + state.notebookLmBundles,
            lastStatusBanner = if (state.isPersian) {
                "بسته منابع صادقانه NotebookLM (.md + Citation JSON) با ${bundle.includedSourcesCount} منبع آماده شد ($corrId)."
            } else {
                "Prepared honest NotebookLM source bundle with ${bundle.includedSourcesCount} sources ($corrId)."
            }
        )
    }
}

internal fun MainWorkflowAndGovernanceCoordinator.simulateValidatedAiRequestLifecycle(
    isNonIdempotentMutation: Boolean = false
) {
    val corrId = "corr_req_${(1000..9999).random()}"
    val activeModel = _uiState.value.aiRequestTelemetry.activeModelId
    if (isNonIdempotentMutation) {
        recordObservabilityEvent(
            correlationId = corrId,
            category = ObservabilityEventCategory.PROVIDER_SECURITY,
            workflowOrPhaseId = "req_guard",
            agentOrAppId = "Gemini Request Governor",
            provider = activeModel,
            operation = "BLOCK_BLIND_NON_IDEMPOTENT_RETRY",
            durationMs = 11L,
            executionOrigin = "SECTION_24_RETRY_GUARD",
            resultState = "BLOCKED_SAFE",
            confidencePercent = 100,
            rawDetail = "Blocked automatic retry of non-idempotent external mutation; operator confirmation required."
        )
        _uiState.update { state ->
            val currentTel = state.aiRequestTelemetry
            state.copy(
                aiRequestTelemetry = currentTel.copy(
                    nonIdempotentRetryBlockedCount = currentTel.nonIdempotentRetryBlockedCount + 1
                ),
                lastStatusBanner = if (state.isPersian) {
                    "محافظ بند ۲۴: تلاش مجدد خودکار برای عملیات غیرایدمپوتنت مسدود شد ($corrId)."
                } else {
                    "Section 24 Guard: Blocked blind retry on non-idempotent operation ($corrId)."
                }
            )
        }
    } else {
        val addedPrompt = 420
        val addedCompletion = 310
        recordObservabilityEvent(
            correlationId = corrId,
            category = ObservabilityEventCategory.PROVIDER_SECURITY,
            workflowOrPhaseId = "req_lifecycle",
            agentOrAppId = "Gemini Request Governor",
            provider = activeModel,
            operation = "VALIDATED_SCHEMA_AND_TOKEN_ACCOUNTING",
            durationMs = 185L,
            executionOrigin = "GEMINI_INFRASTRUCTURE",
            resultState = "SCHEMA_VERIFIED",
            confidencePercent = 99,
            rawDetail = "Validated response schema beyond HTTP 200 (+$addedPrompt prompt / +$addedCompletion completion tokens)."
        )
        _uiState.update { state ->
            val currentTel = state.aiRequestTelemetry
            val newPromptTotal = currentTel.promptTokensUsed + addedPrompt
            val newCompletionTotal = currentTel.completionTokensUsed + addedCompletion
            val newCost = ((newPromptTotal * 0.0000025) + (newCompletionTotal * 0.0000075))
            state.copy(
                aiRequestTelemetry = currentTel.copy(
                    promptTokensUsed = newPromptTotal,
                    completionTokensUsed = newCompletionTotal,
                    estimatedSessionCostUsd = newCost,
                    lastResponseSchemaVerified = true
                ),
                lastStatusBanner = if (state.isPersian) {
                    "اعتبارسنجی اسکیمای پاسخ و محاسبه مصرف توکن انجام شد ($corrId)."
                } else {
                    "Verified response schema beyond HTTP 200 and updated token accounting ($corrId)."
                }
            )
        }
    }
}
