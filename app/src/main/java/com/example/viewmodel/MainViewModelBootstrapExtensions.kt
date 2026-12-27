package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.example.core.UnifiedAgentRuntime
import com.example.data.DevenPersistenceManager
import com.example.data.PersistenceWriteStatus
import com.example.data.UserAppPreferences
import com.example.models.AiResponseStyle
import com.example.models.CommandDispatchRoute
import com.example.models.CompiledPromptArtifact
import com.example.models.ConsoleChatThread
import com.example.models.ExecutableWorkflowNode
import com.example.models.KnowledgePack
import com.example.models.ObsidianVaultNote
import com.example.models.SharedChannel
import com.example.models.WorkspaceProject
import com.example.ui.theme.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * Cohesive startup hydration and reactive observer module extracted from MainViewModel
 * to keep ViewModel orchestration concise and readable.
 */
private const val BOOTSTRAP_TAG = "DevenBootstrap"

internal fun formatPersistenceKeyLabel(key: String, isPersian: Boolean): String = when {
    key == DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP_ROLLBACK ->
        if (isPersian) "بازگردانی زمان آخرین ذخیره" else "Flush timestamp rollback"
    key == DevenPersistenceManager.KEY_LAST_FLUSH_TIMESTAMP ->
        if (isPersian) "زمان آخرین ذخیره موفق" else "Last successful flush timestamp"
    key == DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON ->
        if (isPersian) "اسنپ‌شات وضعیت عامل‌ها" else "Agent runtime snapshot"
    key.contains("projects", ignoreCase = true) ->
        if (isPersian) "پروژه‌ها و وظایف" else "Projects & tasks"
    key.contains("memories", ignoreCase = true) ->
        if (isPersian) "حافظه معنایی" else "Semantic memories"
    key.contains("prompts", ignoreCase = true) ->
        if (isPersian) "پرامپت‌های کامپایل‌شده" else "Compiled prompts"
    key.contains("chat_threads", ignoreCase = true) ->
        if (isPersian) "رشته‌های گفتگو" else "Chat threads"
    key.contains("console_messages", ignoreCase = true) ->
        if (isPersian) "پیام‌های کنسول" else "Console messages"
    key.contains("obsidian", ignoreCase = true) || key.contains("vault", ignoreCase = true) ->
        if (isPersian) "خزانه یادداشت‌ها" else "Obsidian vault"
    key.contains("notebook", ignoreCase = true) ->
        if (isPersian) "بسته NotebookLM" else "NotebookLM bundle"
    key.contains("skills", ignoreCase = true) || key.contains("skill_chains", ignoreCase = true) ->
        if (isPersian) "مهارت‌ها و زنجیره‌ها" else "Skills & chains"
    key.contains("channel", ignoreCase = true) ->
        if (isPersian) "کانال‌های مشترک" else "Shared channels"
    else ->
        if (isPersian) "داده‌های محلی ($key)" else "Local data ($key)"
}

internal fun formatPersistenceErrorBanner(
    key: String,
    errorDetail: String?,
    isPersian: Boolean
): String {
    val label = formatPersistenceKeyLabel(key, isPersian)
    val cleanDetail = errorDetail
        ?.trim()
        ?.replace('\n', ' ')
        ?.take(88)
        ?.takeIf { it.isNotEmpty() }
    return if (isPersian) {
        if (cleanDetail != null) {
            "هشدار ذخیره محلی ($label): $cleanDetail"
        } else {
            "هشدار: ذخیره محلی ($label) با خطا مواجه شد."
        }
    } else {
        if (cleanDetail != null) {
            "Save warning ($label): $cleanDetail"
        } else {
            "Warning: local save failed for $label."
        }
    }
}

internal fun MainViewModel.bootstrapInitialStateAndObservers() {
    DevenPersistenceManager.onPersistenceError = { key ->
        val rawDetail = DevenPersistenceManager.lastWriteErrorForKey(key)
            ?: if (key == DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON) {
                UnifiedAgentRuntime.lastSnapshotError
            } else {
                null
            }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = formatPersistenceErrorBanner(
                    key = key,
                    errorDetail = rawDetail,
                    isPersian = state.isPersian
                )
            )
        }
    }
    restoreLightweightPreferencesAndHistory()
    launchAsyncWorkspaceHydration()
    launchReactivePersistenceAndSummaryObservers()
}

private fun MainViewModel.restoreLightweightPreferencesAndHistory() {
    runCatching {
        val savedPrefs = DevenPersistenceManager.loadUserPreferences()
        if (L.isDarkTheme != savedPrefs.isDarkTheme) L.isDarkTheme = savedPrefs.isDarkTheme
        if (L.isPersian != savedPrefs.isPersian) L.isPersian = savedPrefs.isPersian
        if (L.isAdvancedProMode != savedPrefs.isAdvancedProMode) L.isAdvancedProMode = savedPrefs.isAdvancedProMode
        _hasCompletedOnboarding.value = savedPrefs.hasCompletedOnboarding
        val restoredRoute = CommandDispatchRoute.entries.firstOrNull {
            it.name == savedPrefs.activeCommandRouteName
        }
        val savedConsole = DevenPersistenceManager.loadSavedConsoleMessages(_uiState.value.consoleMessages)
        val defaultThreads = _uiState.value.chatThreads.ifEmpty {
            listOf(
                ConsoleChatThread(
                    id = "thread_main",
                    title = if (savedPrefs.isPersian) "گفتگوی اصلی" else "Main Thread",
                    updatedAt = timeFormat.format(Date()),
                    messages = savedConsole,
                    isActive = true
                )
            )
        }
        val savedThreads = DevenPersistenceManager.loadSavedChatThreads(defaultThreads)
        val activeThread = savedThreads.firstOrNull { it.isActive }
            ?: savedThreads.firstOrNull()
            ?: defaultThreads.first()
        val resolvedMessages = if (savedThreads.size > 1 || activeThread.messages.isNotEmpty()) {
            activeThread.messages
        } else {
            savedConsole
        }
        val restoredAiStyle = AiResponseStyle.fromStoredName(savedPrefs.aiResponseStyleName)
        _uiState.update { current ->
            current.copy(
                isDarkTheme = savedPrefs.isDarkTheme,
                isPersian = savedPrefs.isPersian,
                isDeveloperDiagnosticsEnabled = savedPrefs.isDeveloperDiagnosticsEnabled,
                accessibilityDisclosureAccepted = savedPrefs.accessibilityDisclosureAccepted,
                aiResponseStyle = restoredAiStyle,
                activeCommandRoute = restoredRoute ?: current.activeCommandRoute,
                consoleMessages = resolvedMessages,
                chatThreads = savedThreads,
                activeChatThreadId = activeThread.id
            )
        }
        val savedSkills = DevenPersistenceManager.loadSavedRecordedSkills(skillStudioCoordinator._recordedSkills.value)
        if (savedSkills.isNotEmpty()) {
            skillStudioCoordinator._recordedSkills.value = savedSkills
        }
        wave22Coordinator.applyPersistedSteroidsScenariosIfAny()
        val savedChains = DevenPersistenceManager.loadSavedSkillChains(skillStudioCoordinator._skillChains.value)
        if (savedChains.isNotEmpty()) {
            skillStudioCoordinator._skillChains.value = savedChains
        }
    }.onFailure { err ->
        Log.w(BOOTSTRAP_TAG, "Failed to restore initial preferences/history", err)
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "هشدار: بازیابی تنظیمات اولیه با خطا مواجه شد."
                } else {
                    "Warning: failed to restore initial preferences."
                }
            )
        }
    }
}

private fun MainViewModel.launchAsyncWorkspaceHydration() {
    viewModelScope.launch {
        runCatching {
            val snapshot = _uiState.value
            val loaded = DevenPersistenceManager.runOnIoDispatcher {
                val savedPrefs = DevenPersistenceManager.loadUserPreferences()
                val savedProjects = DevenPersistenceManager.loadSavedProjects(snapshot.projects)
                val savedMemories = DevenPersistenceManager.loadSavedMemories(snapshot.memories)
                val savedPrompts = DevenPersistenceManager.loadSavedCompiledPrompts(snapshot.compiledPrompts)
                val savedNotes = DevenPersistenceManager.loadSavedObsidianNotes(snapshot.obsidianNotes)
                val savedNodes = DevenPersistenceManager.loadSavedWorkflowGraphNodes(
                    snapshot.executableWorkflowNodes
                )
                val savedChannels = DevenPersistenceManager.loadSavedChannels(snapshot.channels)
                arrayOf(savedPrefs, savedProjects, savedMemories, savedPrompts, savedNotes, savedNodes, savedChannels)
            }
            val savedPrefs = loaded[0] as UserAppPreferences
            @Suppress("UNCHECKED_CAST")
            val savedProjects = loaded[1] as List<WorkspaceProject>
            @Suppress("UNCHECKED_CAST")
            val savedMemories = loaded[2] as List<KnowledgePack>
            @Suppress("UNCHECKED_CAST")
            val savedPrompts = loaded[3] as List<CompiledPromptArtifact>
            @Suppress("UNCHECKED_CAST")
            val savedNotes = loaded[4] as List<ObsidianVaultNote>
            @Suppress("UNCHECKED_CAST")
            val savedNodes = loaded[5] as List<ExecutableWorkflowNode>
            @Suppress("UNCHECKED_CAST")
            val savedChannels = loaded[6] as List<SharedChannel>

            val activeProjId = savedPrefs.activeProjectId
                .takeIf { id -> id.isNotBlank() && savedProjects.any { it.id == id } }
                ?: savedProjects.firstOrNull { it.isActive }?.id
                ?: savedProjects.firstOrNull()?.id
                ?: _uiState.value.activeProjectId
            _uiState.update { state ->
                val resolvedProjects = if (state.projects === snapshot.projects) savedProjects else state.projects
                val resolvedActiveProjId = if (state.projects === snapshot.projects) activeProjId else state.activeProjectId
                val resolvedNotes = if (state.obsidianNotes === snapshot.obsidianNotes) {
                    savedNotes
                } else {
                    val existingIds = state.obsidianNotes.map { it.id }.toSet()
                    state.obsidianNotes + savedNotes.filter { it.id !in existingIds }
                }
                val resolvedActiveNoteId = if (state.obsidianNotes === snapshot.obsidianNotes) {
                    savedNotes.firstOrNull()?.id ?: state.activeObsidianNoteId
                } else {
                    state.activeObsidianNoteId
                }
                val updated = state.copy(
                    projects = resolvedProjects,
                    activeProjectId = resolvedActiveProjId,
                    memories = if (state.memories === snapshot.memories) savedMemories else state.memories,
                    compiledPrompts = if (state.compiledPrompts === snapshot.compiledPrompts) savedPrompts else state.compiledPrompts,
                    activePromptArtifactId = if (state.compiledPrompts === snapshot.compiledPrompts) {
                        savedPrompts.firstOrNull()?.id ?: state.activePromptArtifactId
                    } else {
                        state.activePromptArtifactId
                    },
                    obsidianNotes = resolvedNotes,
                    activeObsidianNoteId = resolvedActiveNoteId,
                    executableWorkflowNodes = if (state.executableWorkflowNodes === snapshot.executableWorkflowNodes) savedNodes else state.executableWorkflowNodes,
                    channels = if (state.channels === snapshot.channels) savedChannels else state.channels
                )
                updated.copy(
                    subsystems = DevenPersistenceManager.collectRealSubsystemDiagnostics(updated)
                )
            }
            val hydrationWriteWarnings = DevenPersistenceManager.runOnIoDispatcher {
                val warnings = mutableListOf<String>()
                val vaultRes = DevenPersistenceManager.writeObsidianVaultFilesDetailed(_uiState.value.obsidianNotes)
                if (!vaultRes.isFullySucceeded && vaultRes.status != PersistenceWriteStatus.QUEUED) {
                    warnings += if (_uiState.value.isPersian) "خزانه یادداشت‌ها (${vaultRes.failedCount} ناموفق)" else "Obsidian vault (${vaultRes.failedCount} failed)"
                }
                val nlmRes = DevenPersistenceManager.writeNotebookLmBundleFilesDetailed(_uiState.value.notebookBundles)
                if (!nlmRes.isFullySucceeded && nlmRes.status != PersistenceWriteStatus.QUEUED) {
                    warnings += if (_uiState.value.isPersian) "بسته NotebookLM (${nlmRes.failedCount} ناموفق)" else "NotebookLM bundle (${nlmRes.failedCount} failed)"
                }
                warnings
            }
            if (hydrationWriteWarnings.isNotEmpty()) {
                val summary = hydrationWriteWarnings.joinToString(" • ")
                _uiState.update { state ->
                    state.copy(
                        lastStatusBanner = if (state.isPersian) {
                            "هشدار همگام‌سازی اولیه دیسک: $summary"
                        } else {
                            "Initial disk sync warning: $summary"
                        }
                    )
                }
            }
            refreshAccessibilityAndInstalledAppsStatus()
            refreshDerivedSummaries()
        }.onFailure { err ->
            Log.w(BOOTSTRAP_TAG, "Failed to hydrate workspace data asynchronously", err)
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "هشدار: بارگذاری بخشی از داده‌های محیط کار ناموفق بود."
                    } else {
                        "Warning: failed to load part of workspace data."
                    }
                )
            }
        }
    }
}

private fun MainViewModel.launchReactivePersistenceAndSummaryObservers() {
    viewModelScope.launch(Dispatchers.IO) {
        skillStudioCoordinator._recordedSkills.drop(1).collect { latestSkills ->
            DevenPersistenceManager.saveRecordedSkills(latestSkills)
        }
    }
    viewModelScope.launch(Dispatchers.IO) {
        skillStudioCoordinator._skillChains.drop(1).collect { latestChains ->
            DevenPersistenceManager.saveSkillChains(latestChains)
        }
    }
    viewModelScope.launch {
        combine(
            _uiState,
            skillStudioCoordinator._recordedSkills,
            skillStudioCoordinator._skillTriggerSchedules,
            cloudAndBackupCoordinator._cloudSyncState,
            skillStudioCoordinator._skillChains
        ) { state, skills, schedules, cloud, chains ->
            Pair(
                MainInitialStateFactory.buildUnifiedHealthSummary(state, skills, schedules, cloud, chains),
                MainInitialStateFactory.buildHomeQuickSummary(state, skills)
            )
        }
            .distinctUntilChanged()
            .collect { (health, homeQuick) ->
                _unifiedHealthSummary.value = health
                _homeQuickSummary.value = homeQuick
            }
    }
    viewModelScope.launch {
        combine(
            DevenPersistenceManager.healthRevision,
            UnifiedAgentRuntime.snapshotHealthRevision,
            _uiState
        ) { _, _, state ->
            state.isPersian
        }
            .collect {
                _persistenceHealth.value = wave17Coordinator.getPersistenceHealthSnapshot()
            }
    }
}
