package com.example.viewmodel

import android.content.Context
import android.net.Uri
import com.example.cloud.CloudChatThread
import com.example.cloud.CloudObsidianNote
import com.example.cloud.CloudRecordedSkill
import com.example.cloud.CloudSharedSkill
import com.example.cloud.CloudSteroidsSession
import com.example.cloud.CloudSyncStateSnapshot
import com.example.cloud.CloudWorkspaceProject
import com.example.cloud.CloudWorkspaceSnapshot
import com.example.cloud.DevenCloudSyncRepository
import com.example.cloud.GeminiInferenceUiState
import com.example.cloud.GeminiLiveAiService
import com.example.cloud.GeminiReasoningMode
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.data.DevenPersistenceManager
import com.example.data.UserAppPreferences
import com.example.models.AppScreen
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.MainUiState
import com.example.models.ObsidianVaultNote
import com.example.models.ProjectTask
import com.example.models.TaskPriority
import com.example.models.WorkspaceProject
import com.example.nativeops.DevenCommandWidgetProvider
import com.example.nativeops.NightlyMaintenanceUiState
import com.example.nativeops.NightlyWorkScheduler
import com.example.nativeops.VaultZipBackupManager
import com.example.nativeops.VaultZipOperationReport
import com.example.nativeops.VoiceCommandIntentType
import com.example.nativeops.VoiceCommandRouter
import com.example.nativeops.VoiceCopilotUiState
import com.example.skills.SkillAppEventType
import com.example.ui.components.TelemetryHistorySample
import com.example.ui.theme.L
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale

/**
 * Coordinates Phase 23: Real Gemini AI (Firebase AI Logic), Auth-Gated Firestore Cloud Sync,
 * Bilingual Voice Copilot, SAF ZIP Backup/Import, Nightly WorkManager, Android Home Widget,
 * and Telemetry History Sparklines.
 */
internal class MainCloudAndBackupCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    internal val geminiLiveAiService = GeminiLiveAiService()
    private var geminiJob: Job? = null
    private var cloudObserverJob: Job? = null

    private val _geminiState = MutableStateFlow<GeminiInferenceUiState>(GeminiInferenceUiState.Idle)
    val geminiState: StateFlow<GeminiInferenceUiState> = _geminiState.asStateFlow()

    internal val _cloudSyncState = MutableStateFlow(CloudSyncStateSnapshot())
    val cloudSyncState: StateFlow<CloudSyncStateSnapshot> = _cloudSyncState.asStateFlow()

    private val _voiceCopilotState = MutableStateFlow(VoiceCopilotUiState())
    val voiceCopilotState: StateFlow<VoiceCopilotUiState> = _voiceCopilotState.asStateFlow()

    private val _zipBackupReport = MutableStateFlow(VaultZipOperationReport())
    val zipBackupReport: StateFlow<VaultZipOperationReport> = _zipBackupReport.asStateFlow()

    private val _nightlyMaintenanceState = MutableStateFlow(NightlyMaintenanceUiState())
    val nightlyMaintenanceState: StateFlow<NightlyMaintenanceUiState> = _nightlyMaintenanceState.asStateFlow()

    private val _telemetryHistory = MutableStateFlow<List<TelemetryHistorySample>>(emptyList())
    val telemetryHistory: StateFlow<List<TelemetryHistorySample>> = _telemetryHistory.asStateFlow()

    fun cancelJobs() {
        stopCloudSyncListeners()
        geminiJob?.cancel()
    }

    private fun buildWorkspaceContextForGemini(): String {
        val snap = _uiState.value
        val activeProject = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
        val scopedSnapshot = activeProject?.let {
            com.example.core.ProjectContextEngine.buildSnapshot(snap, projectId = it.id)
        }
        val recentNotes = (scopedSnapshot?.relatedVaultNotes ?: emptyList()).take(4).joinToString("\n") { "- ${it.title} (${it.folder})" }
        val recentMcp = snap.steroidsMcpToolCallHistory.take(4).joinToString("\n") { "- ${it.toolName}: ${it.targetPathOrQuery}" }
        return buildString {
            appendLine("Active Project: ${activeProject?.name ?: "DEVEN"} (${activeProject?.tasks?.size ?: 0} tasks)")
            appendLine("Steroids Master Goal (FA): ${snap.steroidsGoalSession.masterGoalTitleFa}")
            appendLine("Steroids Master Goal (EN): ${snap.steroidsGoalSession.masterGoalTitleEn}")
            appendLine("Council Verdict Snapshot: ${snap.councilUnifiedVerdict.take(450)}")
            appendLine("Harmony Score: ${snap.unifiedOmniSyncReport.overallHarmonyScorePercent}% (${snap.unifiedOmniSyncReport.alignedSubsystemsCount}/10)")
            appendLine("Power Profile: ${snap.steroidsPowerProfile.name} | Battery: ${snap.deviceHardwareTelemetry.batteryPercent}%")
            appendLine("Recent Obsidian Notes:\n$recentNotes")
            appendLine("Recent Local MCP Tool Calls:\n$recentMcp")
        }
    }

    fun runLiveGeminiStream(mode: GeminiReasoningMode, directive: String) {
        geminiJob?.cancel()
        val isFa = _uiState.value.isPersian
        val contextStr = buildWorkspaceContextForGemini()
        geminiJob = vm.vmScope.launch {
            geminiLiveAiService.streamReasoning(
                mode = mode,
                userPrompt = directive,
                workspaceContext = contextStr,
                isPersian = isFa
            ).collect { state ->
                _geminiState.value = state
            }
        }
    }

    fun runLiveGeminiStructuredPlan(mode: GeminiReasoningMode, directive: String) {
        geminiJob?.cancel()
        val isFa = _uiState.value.isPersian
        val contextStr = buildWorkspaceContextForGemini()
        geminiJob = vm.vmScope.launch {
            val started = System.currentTimeMillis()
            _geminiState.value = GeminiInferenceUiState.Loading(mode)
            val result = geminiLiveAiService.generateStructuredPlan(
                mode = mode,
                userPrompt = directive,
                workspaceContext = contextStr,
                isPersian = isFa
            )
            result.fold(
                onSuccess = { plan ->
                    _geminiState.value = GeminiInferenceUiState.Success(
                        mode = mode,
                        fullText = plan.executiveSummary,
                        structuredPlan = plan,
                        latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                    )
                },
                onFailure = { err ->
                    _geminiState.value = GeminiInferenceUiState.Error(
                        mode = mode,
                        message = err.localizedMessage ?: "Gemini structured plan failed."
                    )
                }
            )
        }
    }

    fun saveGeminiOutputToObsidian(title: String, markdownContent: String) {
        val now = vm.timeFormat.format(Date())
        val newNote = ObsidianVaultNote(
            id = "obs_gemini_${System.currentTimeMillis()}",
            title = title.trim().ifBlank { "Gemini Synthesis" },
            folder = "02_Gemini_AI_Insights",
            yamlFrontmatter = "---\nsource: firebase_ai_logic\nmodel: gemini-4-hydrogen\ncreated_at: $now\n---",
            markdownBody = markdownContent,
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[Steroids-Master-Goal]]"),
            tags = listOf("#deven/gemini", "#firebase-ai-logic"),
            syncTier = "TIER-1 HOT + GEMINI LIVE",
            updatedAt = now
        )
        _uiState.update { state ->
            val updated = listOf(newNote) + state.obsidianNotes
            DevenPersistenceManager.writeObsidianVaultFiles(updated)
            state.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = newNote.id,
                lastStatusBanner = if (state.isPersian) {
                    "خروجی زنده Gemini در خزانه Obsidian ذخیره شد: ${newNote.title}"
                } else {
                    "Saved live Gemini output to Obsidian Vault: ${newNote.title}"
                }
            )
        }
        vm.dispatchSkillAppEvent(null, SkillAppEventType.ON_OBSIDIAN_NOTE_SAVED, newNote.title)
    }

    fun promoteGeminiTaskToActiveProject(taskTitle: String) {
        val clean = taskTitle.trim()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            val targetProjId = state.activeProjectId
            val updatedProjects = state.projects.map { proj ->
                if (proj.id == targetProjId) {
                    val task = ProjectTask(
                        id = "task_gemini_${System.currentTimeMillis()}",
                        title = clean,
                        category = "GEMINI_AI_PLAN",
                        priority = TaskPriority.HIGH,
                        isCompleted = false
                    )
                    proj.copy(tasks = listOf(task) + proj.tasks)
                } else proj
            }
            state.copy(
                projects = updatedProjects,
                lastStatusBanner = if (state.isPersian) {
                    "تسک پیشنهادی Gemini به پروژه فعال اضافه شد: $clean"
                } else {
                    "Added Gemini recommended task to active project: $clean"
                }
            )
        }
    }

    fun stopCloudSyncListeners() {
        cloudObserverJob?.cancel()
        cloudObserverJob = null
    }

    fun onGoogleAuthUserChanged(
        context: Context,
        uid: String?,
        email: String?,
        displayName: String?
    ) {
        if (uid.isNullOrBlank()) {
            stopCloudSyncListeners()
            _cloudSyncState.value = CloudSyncStateSnapshot()
            vm.skillStudioCoordinator._cloudSharedSkills.value = emptyList()
            return
        }
        if (_cloudSyncState.value.signedInUid == uid && cloudObserverJob?.isActive == true) {
            return
        }
        stopCloudSyncListeners()
        _cloudSyncState.value = _cloudSyncState.value.copy(
            signedInUid = uid,
            signedInEmail = email,
            signedInDisplayName = displayName,
            errorMessage = null,
            statusMessageFa = "حساب گوگل متصل شد؛ در حال شنود زنده کلکسیون‌های ابری کاربر...",
            statusMessageEn = "Google account connected; listening to user-scoped Firestore collections..."
        )

        val repo = runCatching { DevenCloudSyncRepository(context) }.getOrElse { err ->
            android.util.Log.w("DevenCloudSync", "Failed to initialize Firestore repository", err)
            DevenSystemEventBus.emit(
                type = DevenSystemEventType.SYNC_FAILED,
                severity = DevenEventSeverity.ERROR,
                source = "DevenCloudSync",
                projectId = _uiState.value.activeProjectId,
                messageFa = "راه‌اندازی همگام‌سازی ابری Firestore ناموفق بود.",
                messageEn = "Failed to initialize Firestore cloud sync."
            )
            _cloudSyncState.value = _cloudSyncState.value.copy(
                errorMessage = "Firestore named database ID unavailable.",
                statusMessageFa = "خطا: پایگاه داده ابری Firestore در دسترس نیست.",
                statusMessageEn = "Error: Firestore cloud database is unavailable."
            )
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "هشدار: اتصال به همگام‌سازی ابری Firestore ناموفق بود."
                    } else {
                        "Warning: failed to initialize Firestore cloud sync."
                    }
                )
            }
            return
        }

        cloudObserverJob = vm.vmScope.launch {
            val coreFlow = combine(
                repo.observeObsidianNotes(uid),
                repo.observeWorkspaceSnapshots(uid),
                repo.observeSteroidsSessions(uid),
                repo.observeRecordedSkills(uid),
                repo.observeSharedSkills()
            ) { notes, snapshots, sessions, skills, sharedSkills ->
                listOf(notes, snapshots, sessions, skills, sharedSkills)
            }
            val wave14Flow = combine(
                repo.observeChatThreads(uid),
                repo.observeProjects(uid)
            ) { threads, projects ->
                threads to projects
            }
            combine(coreFlow, wave14Flow) { core, extra -> core to extra }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                val errDetail = root.localizedMessage ?: "Firestore listener error"
                android.util.Log.w("DevenCloudSync", "Firestore listener error: $errDetail", root)
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.SYNC_FAILED,
                    severity = DevenEventSeverity.ERROR,
                    source = "DevenCloudSync",
                    projectId = _uiState.value.activeProjectId,
                    messageFa = "خطا در دریافت به‌روزرسانی‌های ابری: $errDetail",
                    messageEn = "Cloud sync listener error: $errDetail"
                )
                _cloudSyncState.update { cur ->
                    cur.copy(
                        isSyncing = false,
                        errorMessage = errDetail
                    )
                }
                _uiState.update { state ->
                    state.copy(
                        lastStatusBanner = if (state.isPersian) {
                            "هشدار همگام‌سازی ابری: $errDetail"
                        } else {
                            "Cloud sync warning: $errDetail"
                        }
                    )
                }
            }.collect { (combined, extraPair) ->
                @Suppress("UNCHECKED_CAST")
                val cloudNotes = combined[0] as List<CloudObsidianNote>
                @Suppress("UNCHECKED_CAST")
                val cloudSnapshots = combined[1] as List<CloudWorkspaceSnapshot>
                @Suppress("UNCHECKED_CAST")
                val cloudSessions = combined[2] as List<CloudSteroidsSession>
                @Suppress("UNCHECKED_CAST")
                val cloudSkills = combined[3] as List<CloudRecordedSkill>
                @Suppress("UNCHECKED_CAST")
                val sharedGallery = combined[4] as List<CloudSharedSkill>
                val (cloudThreads, cloudProjects) = extraPair
                vm.skillStudioCoordinator._cloudSharedSkills.value = sharedGallery
                val latestSha = cloudSnapshots.firstOrNull()?.sha256DigestHex?.take(10) ?: "—"
                val cloudSkillIds = cloudSkills.map { it.id }.toSet()
                if (cloudSkillIds.isNotEmpty()) {
                    vm.skillStudioCoordinator._recordedSkills.update { existing ->
                        existing.map { s ->
                            if (s.id in cloudSkillIds || s.slug in cloudSkills.map { it.slug }) {
                                s.copy(syncedToCloud = true)
                            } else s
                        }
                    }
                }
                _cloudSyncState.update { cur ->
                    cur.copy(
                        isSyncing = false,
                        syncedNotesCount = cloudNotes.size,
                        syncedSnapshotsCount = cloudSnapshots.size,
                        syncedSessionsCount = cloudSessions.size,
                        syncedSkillsCount = cloudSkills.size,
                        syncedChatThreadsCount = cloudThreads.size,
                        syncedProjectsCount = cloudProjects.size,
                        sharedSkillsCount = sharedGallery.size,
                        lastSyncedSha256Short = latestSha,
                        errorMessage = null,
                        statusMessageFa = "همگام‌سازی ابری فعال • ${cloudThreads.size} رشته چت، ${cloudProjects.size} پروژه، ${cloudNotes.size} یادداشت و ${cloudSkills.size} مهارت.",
                        statusMessageEn = "Live Firestore sync active • ${cloudThreads.size} chat threads, ${cloudProjects.size} projects, ${cloudNotes.size} notes & ${cloudSkills.size} skills."
                    )
                }
            }
        }
    }

    fun onCloudAuthError(message: String) {
        _cloudSyncState.update { it.copy(errorMessage = message) }
    }

    fun pushWorkspaceToFirestoreCloud(context: Context) {
        val uid = _cloudSyncState.value.signedInUid
        if (uid.isNullOrBlank()) {
            _cloudSyncState.update {
                it.copy(
                    errorMessage = if (_uiState.value.isPersian) {
                        "ابتدا با حساب گوگل وارد شوید."
                    } else {
                        "Please sign in with Google first."
                    }
                )
            }
            return
        }
        vm.vmScope.launch {
            _cloudSyncState.update { it.copy(isSyncing = true, errorMessage = null) }
            val repo = runCatching { DevenCloudSyncRepository(context) }.getOrElse { e ->
                _cloudSyncState.update { it.copy(isSyncing = false, errorMessage = e.localizedMessage) }
                return@launch
            }
            val snap = _uiState.value
            val snapResult = repo.pushWorkspaceSnapshot(
                snapshotId = "latest_omni_snapshot",
                harmonyScorePercent = snap.unifiedOmniSyncReport.overallHarmonyScorePercent,
                alignedSubsystemsCount = snap.unifiedOmniSyncReport.alignedSubsystemsCount,
                sha256DigestHex = snap.workspaceIntegrityManifest.sha256DigestHex,
                powerProfileName = snap.steroidsPowerProfile.name,
                summaryFa = snap.unifiedOmniSyncReport.summaryFa,
                summaryEn = snap.unifiedOmniSyncReport.summaryEn
            )

            var firstErr: Throwable? = snapResult.exceptionOrNull()
            snap.obsidianNotes.take(6).forEach { note ->
                val res = repo.pushObsidianNote(
                    noteId = note.id,
                    title = note.title,
                    folder = note.folder,
                    markdownBody = note.markdownBody,
                    wikiLinks = note.wikiLinks,
                    tags = note.tags
                )
                if (firstErr == null && res.isFailure) firstErr = res.exceptionOrNull()
            }

            val latestCapsule = snap.steroidsCompactedCapsules.firstOrNull()?.compiledResumePrompt
                ?: "Goal Active: ${snap.steroidsGoalSession.masterGoalTitleEn}"
            val sessionResult = repo.pushSteroidsSession(
                sessionId = "active_steroids_session",
                masterGoalTitleFa = snap.steroidsGoalSession.masterGoalTitleFa,
                masterGoalTitleEn = snap.steroidsGoalSession.masterGoalTitleEn,
                compactCapsuleDigest = latestCapsule,
                activeAppChain = snap.steroidsSwarmRelayReport.participatingAppsChain,
                completedStepsCount = snap.steroidsCurrentStepStageIndex
            )
            if (firstErr == null && sessionResult.isFailure) {
                firstErr = sessionResult.exceptionOrNull()
            }

            vm.skillStudioCoordinator._recordedSkills.value.take(12).forEach { skill ->
                val skillRes = repo.pushRecordedSkill(
                    skillId = skill.id,
                    slug = skill.slug,
                    titleFa = skill.titleFa,
                    titleEn = skill.titleEn,
                    descriptionFa = skill.descriptionFa,
                    descriptionEn = skill.descriptionEn,
                    category = skill.category.name,
                    voiceTriggerPhrase = skill.voiceTriggerPhrase,
                    skillMarkdown = skill.compiledSkillMarkdown,
                    stepsCount = skill.steps.size,
                    runsCount = skill.runsCount,
                    pinnedToWidget = skill.pinnedToWidget,
                    scheduledEnabled = skill.scheduledEnabled
                )
                if (firstErr == null && skillRes.isFailure) {
                    firstErr = skillRes.exceptionOrNull()
                }
            }

            snap.chatThreads.take(10).forEach { thread ->
                val recentList = thread.messages.takeLast(30).map { msg ->
                    val role = if (msg.isUser) "U" else "A"
                    "$role|${msg.timestamp}|${msg.content.replace("\n", " ").take(420)}"
                }
                val preview = thread.messages.lastOrNull()?.content?.replace("\n", " ")?.take(280).orEmpty()
                val threadRes = repo.pushChatThread(
                    threadId = thread.id,
                    title = thread.title,
                    summaryPreview = preview,
                    recentMessages = recentList,
                    messageCount = thread.messages.size,
                    pinnedCount = thread.messages.count { it.isPinned },
                    activeThread = thread.id == snap.activeChatThreadId
                )
                if (firstErr == null && threadRes.isFailure) {
                    firstErr = threadRes.exceptionOrNull()
                }
            }

            snap.projects.take(10).forEach { proj ->
                val doneCount = proj.tasks.count { it.isCompleted }
                val totalCount = proj.tasks.size
                val pct = if (totalCount == 0) 0 else ((doneCount * 100) / totalCount).coerceIn(0, 100)
                val taskList = proj.tasks.take(50).map { t ->
                    val stateTag = if (t.isCompleted) "DONE" else "OPEN"
                    "$stateTag|${t.priority.name}|${t.title.take(180)}"
                }
                val projStatus = when {
                    totalCount > 0 && doneCount == totalCount -> "COMPLETED"
                    proj.id == snap.activeProjectId -> "ACTIVE"
                    else -> "PLANNING"
                }
                val projRes = repo.pushProject(
                    projectId = proj.id,
                    name = proj.name,
                    description = proj.description,
                    status = projStatus,
                    taskSummaries = taskList,
                    completedTasksCount = doneCount,
                    totalTasksCount = totalCount,
                    progressPercent = pct
                )
                if (firstErr == null && projRes.isFailure) {
                    firstErr = projRes.exceptionOrNull()
                }
            }

            if (firstErr != null) {
                _cloudSyncState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = firstErr?.localizedMessage ?: "Cloud sync failed"
                    )
                }
            } else {
                vm.skillStudioCoordinator._recordedSkills.update { list -> list.map { it.copy(syncedToCloud = true) } }
                _cloudSyncState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = null,
                        statusMessageFa = "تمامی رشته‌های چت، پروژه‌ها، یادداشت‌ها، مهارت‌ها و وضعیت استروئید با موفقیت در Firestore همگام‌سازی شدند.",
                        statusMessageEn = "Chat threads, projects, Obsidian notes, skills & workspace snapshot synced to Firestore."
                    )
                }
                vm.dispatchSkillAppEvent(context, SkillAppEventType.ON_CLOUD_SYNC_SUCCESS, "Firestore sync OK")
            }
        }
    }

    fun updateVoiceCopilotState(next: VoiceCopilotUiState) {
        _voiceCopilotState.value = next
    }

    fun handleVoiceTranscriptCommand(transcript: String, context: Context? = null): String {
        val parsed = VoiceCommandRouter.parseTranscript(transcript)
        val isFa = _uiState.value.isPersian
        val reply = when (parsed.intentType) {
            VoiceCommandIntentType.RUN_OMNI_SYNC -> {
                val report = vm.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
                if (isFa) {
                    "همگام‌سازی کامل ۱۰ زیرسیستم انجام شد. امتیاز هماهنگی ${report.overallHarmonyScorePercent} درصد است."
                } else {
                    "10-Subsystem Omni-Sync completed with ${report.overallHarmonyScorePercent}% harmony."
                }
            }

            VoiceCommandIntentType.EMERGENCY_KILL_SWITCH -> {
                vm.triggerSteroidsEmergencyKillSwitch()
                if (isFa) {
                    "توقف اضطراری فعال شد و تمامی صف‌های اجرای اپ‌های موبایل متوقف شدند."
                } else {
                    "Emergency Kill-Switch activated. All mobile app automation queues halted."
                }
            }

            VoiceCommandIntentType.SET_STEROIDS_GOAL -> {
                vm.updateSteroidsMasterGoal(parsed.extractedPayload)
                if (isFa) {
                    "هدف کلان جدید استروئید ثبت شد: ${parsed.extractedPayload}"
                } else {
                    "New Steroids master goal saved: ${parsed.extractedPayload}"
                }
            }

            VoiceCommandIntentType.OPEN_OBSIDIAN_VAULT -> {
                vm.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                if (isFa) "خزانه دانش Obsidian و نقشه گراف باز شد." else "Opened Obsidian Knowledge Vault and graph."
            }

            VoiceCommandIntentType.TOGGLE_LANGUAGE -> {
                vm.toggleLanguage()
                if (_uiState.value.isPersian) "زبان سیستم به فارسی راست‌به‌چپ تغییر یافت." else "Switched system language to English LTR."
            }

            VoiceCommandIntentType.START_RECORD_SKILL -> {
                vm.toggleSkillRecordingMode(forceActive = true, openStudio = true)
                if (isFa) {
                    "حالت ضبط مهارت جدید (Record Skill) فعال شد و استودیوی مهارت باز گردید."
                } else {
                    "Record Skill mode activated and Skill Studio opened."
                }
            }

            VoiceCommandIntentType.RUN_RECORDED_SKILL -> {
                val query = parsed.extractedPayload.trim().lowercase(Locale.ROOT)
                val allSkills = vm.skillStudioCoordinator._recordedSkills.value
                val targetSkill = allSkills.firstOrNull { skill ->
                    query.isNotBlank() && (
                        skill.voiceTriggerPhrase.lowercase(Locale.ROOT).contains(query) ||
                            query.contains(skill.voiceTriggerPhrase.lowercase(Locale.ROOT)) ||
                            skill.titleFa.lowercase(Locale.ROOT).contains(query) ||
                            skill.titleEn.lowercase(Locale.ROOT).contains(query) ||
                            skill.slug.lowercase(Locale.ROOT).contains(query)
                        )
                } ?: allSkills.firstOrNull { it.pinnedToWidget }
                    ?: allSkills.firstOrNull()

                if (targetSkill != null) {
                    val runReport = vm.executeRecordedSkill(
                        skillId = targetSkill.id,
                        paramValues = targetSkill.parameters.associate { it.key to it.defaultValue },
                        context = context
                    )
                    if (isFa) {
                        runReport?.summaryFa ?: "مهارت «${targetSkill.titleFa}» اجرا شد."
                    } else {
                        runReport?.summaryEn ?: "Executed skill '${targetSkill.titleEn}'."
                    }
                } else {
                    if (isFa) "هیچ مهارت ضبط‌شده‌ای برای اجرا یافت نشد." else "No recorded skill found to run."
                }
            }

            VoiceCommandIntentType.ASK_GEMINI_COUNCIL -> {
                runLiveGeminiStream(GeminiReasoningMode.COUNCIL_SYNTHESIS, parsed.extractedPayload)
                if (isFa) {
                    "فرمان شما به موتور زنده Gemini 4 و شورا ارسال شد."
                } else {
                    "Dispatched your voice query to live Gemini 4 Council."
                }
            }
        }
        _voiceCopilotState.update {
            it.copy(
                lastFinalTranscript = transcript,
                lastDetectedCommand = parsed,
                lastSpokenReply = reply,
                errorMessage = null
            )
        }
        return reply
    }

    fun buildShareableWorkspaceMarkdown(): String {
        return VaultZipBackupManager.buildQuickWorkspaceMarkdownSummary(
            state = _uiState.value,
            recordedSkills = vm.skillStudioCoordinator._recordedSkills.value,
            skillChains = vm.skillStudioCoordinator._skillChains.value
        )
    }

    fun exportVaultToZipUri(context: Context, uri: Uri) {
        vm.vmScope.launch {
            val currentState = _uiState.value
            val currentPrefs = UserAppPreferences(
                isDarkTheme = currentState.isDarkTheme,
                isPersian = currentState.isPersian,
                isAdvancedProMode = L.isAdvancedProMode,
                activeCommandRouteName = currentState.activeCommandRoute.name,
                activeProjectId = currentState.activeProjectId,
                hasCompletedOnboarding = vm._hasCompletedOnboarding.value,
                aiResponseStyleName = currentState.aiResponseStyle.name,
                isDeveloperDiagnosticsEnabled = currentState.isDeveloperDiagnosticsEnabled,
                accessibilityDisclosureAccepted = currentState.accessibilityDisclosureAccepted
            )
            val report = withContext(Dispatchers.IO) {
                VaultZipBackupManager.exportToUri(
                    context = context,
                    uri = uri,
                    state = currentState,
                    recordedSkills = vm.skillStudioCoordinator._recordedSkills.value,
                    skillChains = vm.skillStudioCoordinator._skillChains.value,
                    roundtableHistory = vm.roundtableState.value.savedHistory,
                    preferences = currentPrefs
                )
            }
            _zipBackupReport.value = report
            _uiState.update {
                it.copy(lastStatusBanner = if (it.isPersian) report.summaryFa else report.summaryEn)
            }
        }
    }

    fun importVaultFromZipUri(context: Context, uri: Uri) {
        vm.vmScope.launch {
            val imported = withContext(Dispatchers.IO) {
                VaultZipBackupManager.importFromUri(context, uri)
            }
            _zipBackupReport.value = imported.report
            if (imported.report.success) {
                if (imported.restoredSkills.isNotEmpty()) {
                    val existingIds = vm.skillStudioCoordinator._recordedSkills.value.map { it.id }.toSet()
                    val freshSkills = imported.restoredSkills.filterNot { it.id in existingIds }
                    val mergedSkills = freshSkills + vm.skillStudioCoordinator._recordedSkills.value
                    vm.skillStudioCoordinator._recordedSkills.value = mergedSkills
                    vm.persistOnIo { DevenPersistenceManager.saveRecordedSkills(mergedSkills) }
                }
                if (imported.restoredSkillChains.isNotEmpty()) {
                    val existingIds = vm.skillStudioCoordinator._skillChains.value.map { it.id }.toSet()
                    val freshChains = imported.restoredSkillChains.filterNot { it.id in existingIds }
                    val mergedChains = freshChains + vm.skillStudioCoordinator._skillChains.value
                    vm.skillStudioCoordinator._skillChains.value = mergedChains
                    vm.persistOnIo { DevenPersistenceManager.saveSkillChains(mergedChains) }
                }
                if (imported.restoredRoundtableHistory.isNotEmpty()) {
                    vm.roundtableCoordinator.mergeImportedHistory(imported.restoredRoundtableHistory)
                }
                imported.restoredPreferences?.let { prefs ->
                    L.isDarkTheme = prefs.isDarkTheme
                    L.isPersian = prefs.isPersian
                    L.isAdvancedProMode = prefs.isAdvancedProMode
                    vm._hasCompletedOnboarding.value = prefs.hasCompletedOnboarding
                    vm.persistOnIo { DevenPersistenceManager.saveUserPreferences(prefs) }
                }
                var mergedNotesToSave: List<ObsidianVaultNote>? = null
                var mergedMessagesToSave: List<ConsoleMessage>? = null
                var mergedThreadsToSave: List<ConsoleChatThread>? = null
                var mergedProjectsToSave: List<WorkspaceProject>? = null
                _uiState.update { state ->
                    val mergedNotes = if (imported.restoredNotes.isNotEmpty()) {
                        val existingTitles = state.obsidianNotes.map { it.title.lowercase() }.toSet()
                        val freshNotes = imported.restoredNotes.filterNot { it.title.lowercase() in existingTitles }
                        (freshNotes + state.obsidianNotes).also { mergedNotesToSave = it }
                    } else state.obsidianNotes

                    val mergedMessages = if (imported.restoredConsoleMessages.isNotEmpty()) {
                        val existingIds = state.consoleMessages.map { it.id }.toSet()
                        val freshMsgs = imported.restoredConsoleMessages.filterNot { it.id in existingIds }
                        (state.consoleMessages + freshMsgs)
                            .takeLast(DevenPersistenceManager.MAX_CONSOLE_MESSAGES)
                            .also { mergedMessagesToSave = it }
                    } else state.consoleMessages

                    val mergedThreads = if (imported.restoredChatThreads.isNotEmpty()) {
                        val existingThreadIds = state.chatThreads.map { it.id }.toSet()
                        val freshThreads = imported.restoredChatThreads.filterNot { it.id in existingThreadIds }
                        (freshThreads + state.chatThreads)
                            .take(DevenPersistenceManager.MAX_CHAT_THREADS)
                            .also { mergedThreadsToSave = it }
                    } else {
                        vm.syncMessagesIntoThreads(
                            threads = state.chatThreads,
                            activeThreadId = state.activeChatThreadId,
                            messages = mergedMessages,
                            isPersian = state.isPersian
                        ).first.also {
                            if (mergedMessagesToSave != null) mergedThreadsToSave = it
                        }
                    }

                    val mergedProjects = if (imported.restoredProjects.isNotEmpty()) {
                        val existingIds = state.projects.map { it.id }.toSet()
                        val freshProjects = imported.restoredProjects.filterNot { it.id in existingIds }
                        (freshProjects + state.projects).also { mergedProjectsToSave = it }
                    } else state.projects

                    val prefs = imported.restoredPreferences
                    state.copy(
                        isDarkTheme = prefs?.isDarkTheme ?: state.isDarkTheme,
                        isPersian = prefs?.isPersian ?: state.isPersian,
                        isDeveloperDiagnosticsEnabled = prefs?.isDeveloperDiagnosticsEnabled ?: state.isDeveloperDiagnosticsEnabled,
                        accessibilityDisclosureAccepted = prefs?.accessibilityDisclosureAccepted ?: state.accessibilityDisclosureAccepted,
                        obsidianNotes = mergedNotes,
                        consoleMessages = mergedMessages,
                        chatThreads = mergedThreads,
                        projects = mergedProjects,
                        steroidsGoalSession = if (!imported.restoredMasterGoalFa.isNullOrBlank()) {
                            state.steroidsGoalSession.copy(
                                masterGoalTitleFa = imported.restoredMasterGoalFa,
                                masterGoalTitleEn = imported.restoredMasterGoalEn ?: state.steroidsGoalSession.masterGoalTitleEn
                            )
                        } else state.steroidsGoalSession,
                        lastStatusBanner = if (state.isPersian) imported.report.summaryFa else imported.report.summaryEn
                    )
                }
                vm.persistOnIo {
                    mergedNotesToSave?.let { DevenPersistenceManager.writeObsidianVaultFiles(it) }
                    mergedMessagesToSave?.let { DevenPersistenceManager.saveConsoleMessages(it) }
                    mergedThreadsToSave?.let { DevenPersistenceManager.saveChatThreads(it) }
                    mergedProjectsToSave?.let { DevenPersistenceManager.saveProjects(it) }
                }
            } else {
                _uiState.update {
                    it.copy(lastStatusBanner = if (it.isPersian) imported.report.summaryFa else imported.report.summaryEn)
                }
            }
        }
    }

    fun loadNightlyWorkManagerState(context: Context) {
        _nightlyMaintenanceState.value = NightlyWorkScheduler.loadState(context)
    }

    fun toggleNightlyWorkManager(context: Context, enabled: Boolean) {
        _nightlyMaintenanceState.value = NightlyWorkScheduler.setNightlyScheduleEnabled(context, enabled)
        _uiState.update {
            it.copy(
                lastStatusBanner = if (it.isPersian) {
                    _nightlyMaintenanceState.value.lastRunSummaryFa
                } else {
                    _nightlyMaintenanceState.value.lastRunSummaryEn
                }
            )
        }
    }

    fun runNightlyWorkManagerNow(context: Context) {
        _nightlyMaintenanceState.value = NightlyWorkScheduler.triggerImmediateMaintenanceTest(context)
        vm.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
    }

    fun refreshAndroidHomeWidget(context: Context) {
        val snap = _uiState.value
        DevenCommandWidgetProvider.refreshAllWidgets(
            context = context,
            harmonyScore = snap.unifiedOmniSyncReport.overallHarmonyScorePercent,
            goalTitle = snap.steroidsGoalSession.masterGoalTitleFa
        )
        _uiState.update {
            it.copy(
                lastStatusBanner = if (it.isPersian) {
                    "ویجت صفحه اصلی و تایل Quick Settings با آخرین وضعیت همگام‌سازی شدند."
                } else {
                    "Android Home Screen Widget & Quick Settings Tile synchronized."
                }
            )
        }
    }

    fun recordTelemetrySampleSnapshot(state: MainUiState) {
        val runtime = Runtime.getRuntime()
        val usedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(32)
        val sample = TelemetryHistorySample(
            label = vm.timeFormat.format(Date()),
            batteryPercent = state.deviceHardwareTelemetry.batteryPercent.coerceIn(5, 100),
            memoryUsedMb = usedMb,
            sqliteIndexedRows = state.sqliteStudioSnapshot.totalIndexedRows,
            avgAppLatencyMs = (state.performanceTelemetry.avgQueryLatencyUs / 10L).toInt().coerceIn(45, 900)
        )
        _telemetryHistory.update { list -> (list + sample).takeLast(12) }
    }
}
