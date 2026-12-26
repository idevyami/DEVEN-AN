package com.example.viewmodel

import com.example.cloud.GeminiSprintPlannerGateway
import com.example.cloud.GeminiWave17SprintPlannerService
import com.example.data.DevenPersistenceManager
import com.example.models.AiSprintPlannerUiState
import com.example.models.DevenDateFormats
import com.example.models.GeminiSpecialty
import com.example.models.LocalStorageStats
import com.example.models.ObsidianVaultNote
import com.example.models.ProjectStarterTemplate
import com.example.models.ProjectTask
import com.example.models.TaskKanbanStage
import com.example.models.WorkspaceProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Wave 17 Coordinator for daily productivity tools:
 * - Idempotent Today's Daily Vault Note (`YYYY-MM-DD`)
 * - 1-Tap Project Starter Templates
 * - Live Gemini 4 AI Sprint Planner onto the active project's Kanban board
 * - Local Storage Telemetry, Instant Flush & Transient Cache Cleanup
 */
internal class MainWave17ProductivityCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    private val defaultSprintPlannerService: GeminiSprintPlannerGateway by lazy {
        GeminiWave17SprintPlannerService()
    }
    internal var sprintPlannerOverrideForTest: GeminiSprintPlannerGateway? = null

    private val _aiSprintPlannerState = MutableStateFlow(AiSprintPlannerUiState())
    val aiSprintPlannerState: StateFlow<AiSprintPlannerUiState> = _aiSprintPlannerState.asStateFlow()

    private var sprintPlanJob: Job? = null

    fun cancelAll() {
        sprintPlanJob?.cancel()
    }

    /**
     * Opens today's ISO Daily Journal note (`obs_daily_YYYY-MM-DD`) if it already exists,
     * or creates a structured Daily Journal note linked to the active project without duplicating.
     */
    fun openOrCreateTodayDailyNote(dateOverrideIso: String? = null): ObsidianVaultNote {
        val state = _uiState.value
        val isFa = state.isPersian
        val isoDate = dateOverrideIso?.trim().takeUnless { it.isNullOrBlank() }
            ?: DevenDateFormats.todayDayKey()
        val expectedId = "obs_daily_$isoDate"

        val existing = state.obsidianNotes.firstOrNull { note ->
            note.id == expectedId ||
                (note.folder == "00-Daily" && note.title.contains(isoDate)) ||
                (note.tags.any { it.equals("#daily", ignoreCase = true) } && note.title.contains(isoDate))
        }
        if (existing != null) {
            _uiState.update { current ->
                current.copy(
                    activeObsidianNoteId = existing.id,
                    lastStatusBanner = if (current.isPersian) {
                        "یادداشت روزانه امروز ($isoDate) باز شد."
                    } else {
                        "Opened today's daily journal ($isoDate)."
                    }
                )
            }
            return existing
        }

        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        val projectName = activeProject?.name ?: "DEVEN"
        val topOpenTasks = activeProject?.tasks?.filterNot { it.isCompleted }?.take(3).orEmpty()
        val timeStamp = DevenDateFormats.nowDateTimeMinute()

        val title = if (isFa) "یادداشت روزانه • $isoDate" else "Daily Note • $isoDate"
        val taskChecklistBlock = if (topOpenTasks.isNotEmpty()) {
            topOpenTasks.joinToString("\n") { "- [ ] ${it.title} (${it.priority.name})" }
        } else {
            if (isFa) {
                "- [ ] تعیین ۳ اولویت اصلی امروز برای پروژه **$projectName**\n- [ ] مرور پیام‌های مهم کنسول و خروجی‌های Gemini 4"
            } else {
                "- [ ] Define top 3 priorities today for **$projectName**\n- [ ] Review pinned Console takeaways & Gemini 4 outputs"
            }
        }

        val body = if (isFa) {
            """
# $title

## اولویت‌های اصلی امروز ($projectName)
$taskChecklistBlock

## یادداشت‌های سریع و ایده‌ها
- 

## بازتاب پایان روز
> مهم‌ترین دستاورد امروز و پیوند به [[DEVEN-Core-Architecture]]
            """.trimIndent()
        } else {
            """
# $title

## Today's Priorities ($projectName)
$taskChecklistBlock

## Quick Capture & Ideas
- 

## End-of-Day Reflection
> Key win today & reference to [[DEVEN-Core-Architecture]]
            """.trimIndent()
        }

        val dailyNote = ObsidianVaultNote(
            id = expectedId,
            title = title,
            folder = "00-Daily",
            tags = listOf("#daily", "#deven/journal"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[$projectName]]"),
            yamlFrontmatter = "---\ntype: daily-journal\ndate: $isoDate\nproject: $projectName\ncreated: $timeStamp\n---",
            markdownBody = body,
            syncTier = "Tier 1 • Local-First Vault",
            updatedAt = timeStamp
        )

        _uiState.update { current ->
            val updatedNotes = listOf(dailyNote) + current.obsidianNotes
            vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes) }
            current.copy(
                obsidianNotes = updatedNotes,
                activeObsidianNoteId = dailyNote.id,
                lastStatusBanner = if (current.isPersian) {
                    "یادداشت روزانه امروز ($isoDate) ساخته و آماده ویرایش شد."
                } else {
                    "Created today's daily journal ($isoDate)."
                }
            )
        }
        return dailyNote
    }

    /**
     * Creates and activates a new WorkspaceProject pre-populated from a ready-made starter template.
     */
    fun createProjectFromTemplate(template: ProjectStarterTemplate): WorkspaceProject {
        val isFa = _uiState.value.isPersian
        val ts = System.currentTimeMillis()
        val projectName = if (isFa) template.nameFa else template.nameEn
        val projectDesc = if (isFa) template.descriptionFa else template.descriptionEn
        val createdTasks = template.tasks.mapIndexed { idx, seed ->
            ProjectTask(
                id = "task_tpl_${ts}_$idx",
                title = if (isFa) seed.titleFa else seed.titleEn,
                category = seed.category,
                priority = seed.priority,
                isCompleted = seed.stage == TaskKanbanStage.DONE,
                assignedSpecialty = GeminiSpecialty.ORCHESTRATOR,
                kanbanStage = seed.stage
            )
        }
        val newProject = WorkspaceProject(
            id = "proj_${template.id}_$ts",
            name = projectName,
            description = projectDesc,
            isActive = true,
            memoryCount = 2,
            tasks = createdTasks
        )

        _uiState.update { state ->
            val updatedProjects = state.projects.map { it.copy(isActive = false) } + newProject
            DevenPersistenceManager.saveProjects(updatedProjects)
            val updatedState = state.copy(
                projects = updatedProjects,
                activeProjectId = newProject.id,
                lastStatusBanner = if (state.isPersian) {
                    "پروژه «$projectName» با ${createdTasks.size} وظیفه آماده از قالب ساخته شد."
                } else {
                    "Created project '$projectName' from template with ${createdTasks.size} starter tasks."
                }
            )
            vm.persistCurrentUserPreferences(updatedState)
            updatedState
        }
        return newProject
    }

    fun updateSprintGoalInput(text: String) {
        _aiSprintPlannerState.update { it.copy(goalInput = text, errorMessage = null) }
    }

    fun clearSprintPlanDraft() {
        sprintPlanJob?.cancel()
        _aiSprintPlannerState.update {
            it.copy(
                isGenerating = false,
                sprintSummary = "",
                plannedTasks = emptyList(),
                errorMessage = null
            )
        }
    }

    fun generateAiSprintPlan(goalOverride: String? = null) {
        val state = _uiState.value
        val isFa = state.isPersian
        val goal = (goalOverride ?: _aiSprintPlannerState.value.goalInput).trim()
        if (goal.length < 4) {
            _aiSprintPlannerState.update {
                it.copy(
                    errorMessage = if (isFa) {
                        "هدف اسپرینت را بنویسید (مثلاً: آماده‌سازی نسخه بتا و بهینه‌سازی عملکرد)."
                    } else {
                        "Enter a sprint goal (e.g., Prepare beta release and optimize performance)."
                    }
                )
            }
            return
        }

        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        val projectName = activeProject?.name ?: "DEVEN"
        val existingTitles = activeProject?.tasks?.map { it.title }.orEmpty()

        sprintPlanJob?.cancel()
        _aiSprintPlannerState.update {
            it.copy(
                goalInput = goal,
                isGenerating = true,
                errorMessage = null
            )
        }

        val gateway = sprintPlannerOverrideForTest ?: defaultSprintPlannerService
        sprintPlanJob = vm.vmScope.launch {
            try {
                val result = gateway.generateKanbanSprintPlan(
                    sprintGoal = goal,
                    projectName = projectName,
                    existingTaskTitles = existingTitles,
                    isPersian = isFa
                )
                result.fold(
                    onSuccess = { plan ->
                        _aiSprintPlannerState.update {
                            it.copy(
                                isGenerating = false,
                                sprintSummary = plan.sprintSummary,
                                plannedTasks = plan.tasks,
                                modelUsed = plan.modelUsed,
                                latencyMs = plan.latencyMs,
                                usedFallback = plan.usedFallback,
                                errorMessage = null
                            )
                        }
                        _uiState.update { cur ->
                            cur.copy(
                                lastStatusBanner = if (cur.isPersian) {
                                    "برنامه اسپرینت با ${plan.tasks.size} وظیفه توسط ${plan.modelUsed} آماده شد."
                                } else {
                                    "AI Sprint Plan ready (${plan.tasks.size} tasks via ${plan.modelUsed})."
                                }
                            )
                        }
                    },
                    onFailure = { err ->
                        val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: if (isFa) "تولید برنامه اسپرینت با Gemini 4 ناموفق بود." else "Gemini 4 sprint planning failed."
                        _aiSprintPlannerState.update {
                            it.copy(
                                isGenerating = false,
                                errorMessage = msg
                            )
                        }
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _aiSprintPlannerState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: if (isFa) "خطای غیرمنتظره در برنامه‌ریز اسپرینت." else "Unexpected sprint planner error."
                    )
                }
            }
        }
    }

    /**
     * Applies all planned Kanban sprint tasks into the active project preserving priority and column stage.
     */
    fun applyPlannedSprintTasksToActiveProject(): Int {
        val planned = _aiSprintPlannerState.value.plannedTasks
        if (planned.isEmpty()) return 0

        val ts = System.currentTimeMillis()
        var addedCount = 0
        _uiState.update { state ->
            val updatedProjects = state.projects.map { proj ->
                if (proj.id == state.activeProjectId) {
                    val existingLower = proj.tasks.map { it.title.trim().lowercase() }.toSet()
                    val newTasks = planned.mapIndexedNotNull { idx, item ->
                        if (item.title.trim().lowercase() in existingLower) {
                            null
                        } else {
                            ProjectTask(
                                id = "task_sprint_${ts}_$idx",
                                title = item.title.trim(),
                                category = item.category.ifBlank { "SPRINT" },
                                priority = item.priority,
                                isCompleted = item.kanbanStage == TaskKanbanStage.DONE,
                                assignedSpecialty = GeminiSpecialty.ORCHESTRATOR,
                                kanbanStage = item.kanbanStage
                            )
                        }
                    }
                    addedCount = newTasks.size
                    proj.copy(tasks = newTasks + proj.tasks)
                } else {
                    proj
                }
            }
            DevenPersistenceManager.saveProjects(updatedProjects)
            state.copy(
                projects = updatedProjects,
                lastStatusBanner = if (state.isPersian) {
                    "$addedCount وظیفه اسپرینت هوشمند به بورد کانبان پروژه فعال اضافه شد."
                } else {
                    "Applied $addedCount AI sprint tasks to the active project's Kanban board."
                }
            )
        }
        _aiSprintPlannerState.update {
            it.copy(plannedTasks = emptyList(), sprintSummary = "")
        }
        return addedCount
    }

    fun getLocalStorageStats(): LocalStorageStats =
        DevenPersistenceManager.estimateLocalStorageStats(
            state = _uiState.value,
            recordedSkillsCount = vm.recordedSkills.value.size
        )

    fun getPersistenceHealthSnapshot(): com.example.models.PersistenceHealthSnapshot {
        val isFa = _uiState.value.isPersian
        val failedKeys = DevenPersistenceManager.lastFailedWriteKeys().sorted()
        val failedDetails = failedKeys.map { key ->
            val label = formatPersistenceKeyLabel(key, isFa)
            val err = DevenPersistenceManager.lastWriteErrorForKey(key)
                ?.trim()
                ?.take(72)
            if (!err.isNullOrEmpty()) "$label: $err" else label
        }
        val vaultRes = DevenPersistenceManager.lastObsidianVaultWriteResult
        val vaultWarning = formatDiskWriteWarning(
            label = if (isFa) "خزانه یادداشت‌ها" else "Obsidian vault",
            result = vaultRes,
            isPersian = isFa
        )
        val notebookRes = DevenPersistenceManager.lastNotebookLmWriteResult
        val notebookWarning = formatDiskWriteWarning(
            label = if (isFa) "بسته NotebookLM" else "NotebookLM bundle",
            result = notebookRes,
            isPersian = isFa
        )
        return com.example.models.PersistenceHealthSnapshot(
            failedKeys = failedKeys,
            failedKeyDetails = failedDetails,
            hasPendingSnapshot = com.example.core.UnifiedAgentRuntime.hasPendingSnapshot(),
            lastSnapshotError = com.example.core.UnifiedAgentRuntime.lastSnapshotError?.trim()?.takeIf { it.isNotEmpty() },
            vaultWriteWarning = vaultWarning,
            notebookLmWriteWarning = notebookWarning,
            lastSuccessfulFlushAtMs = maxOf(
                DevenPersistenceManager.lastSuccessfulFlushAtMs,
                DevenPersistenceManager.loadLastSuccessfulFlushAtMs()
            ),
            lastSuccessfulSnapshotPersistAtMs = maxOf(
                com.example.core.UnifiedAgentRuntime.lastSuccessfulSnapshotPersistAtMs,
                DevenPersistenceManager.loadLastSuccessfulSnapshotPersistAtMs()
            ),
            pendingDebouncedWritesCount = DevenPersistenceManager.pendingWriteCount(),
            lastFlushTimestampStatus = DevenPersistenceManager.lastFlushTimestampStatus,
            lastFlushAttemptAtMs = DevenPersistenceManager.lastFlushAttemptAtMs
        )
    }

    fun flushPendingPersistenceNow() {
        val snapshotWasDirty = com.example.core.UnifiedAgentRuntime.hasPendingSnapshot()
        val snapshotFlushed = if (snapshotWasDirty) {
            com.example.core.UnifiedAgentRuntime.flushSnapshot()
        } else {
            false
        }
        val flushOutcome = DevenPersistenceManager.flushPendingWritesDetailed()
        val health = getPersistenceHealthSnapshot()
        vm._persistenceHealth.value = health
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = when {
                    health.hasAnyIssue || flushOutcome.failedCount > 0 || (snapshotWasDirty && !snapshotFlushed) -> {
                        if (state.isPersian) {
                            "هشدار: برخی عملیات ذخیره هنوز تکمیل نشده یا با خطا مواجه شدند؛ جزئیات در تنظیمات قابل مشاهده است."
                        } else {
                            "Warning: some writes are still pending or failed; check Settings for details."
                        }
                    }
                    flushOutcome.remainingPendingCount > 0 -> {
                        if (state.isPersian) {
                            "تغییرات قبلی ذخیره شدند، اما ${flushOutcome.remainingPendingCount} عملیات جدیدتر هنوز در صف ذخیره است."
                        } else {
                            "Earlier writes flushed, but ${flushOutcome.remainingPendingCount} newer write(s) remain pending."
                        }
                    }
                    flushOutcome.isNoOp && !snapshotWasDirty -> {
                        if (state.isPersian) {
                            "تغییر معلقی در صف ذخیره وجود نداشت."
                        } else {
                            "No pending writes to flush."
                        }
                    }
                    else -> {
                        if (state.isPersian) {
                            "تمام تغییرات معلق با موفقیت روی حافظه ذخیره شدند."
                        } else {
                            "All pending workspace changes flushed to storage."
                        }
                    }
                }
            )
        }
    }

    fun retryFailedPersistenceWrites() {
        val vaultNeedsRetry = DevenPersistenceManager.lastObsidianVaultWriteResult?.let {
            !it.isFullySucceeded && it.status != com.example.data.PersistenceWriteStatus.QUEUED
        } == true
        val vaultRetry = if (vaultNeedsRetry) {
            DevenPersistenceManager.retryLastFailedVaultWrite()
        } else {
            null
        }
        val notebookNeedsRetry = DevenPersistenceManager.lastNotebookLmWriteResult?.let {
            !it.isFullySucceeded && it.status != com.example.data.PersistenceWriteStatus.QUEUED
        } == true
        val notebookRetry = if (notebookNeedsRetry) {
            DevenPersistenceManager.retryLastFailedNotebookLmWrite()
        } else {
            null
        }
        val snapshotNeedsRetry = com.example.core.UnifiedAgentRuntime.hasPendingSnapshot() ||
            !com.example.core.UnifiedAgentRuntime.lastSnapshotError.isNullOrBlank()
        val snapshotFlushed = if (snapshotNeedsRetry) {
            com.example.core.UnifiedAgentRuntime.flushSnapshot()
        } else {
            false
        }
        DevenPersistenceManager.flushPendingWritesNow()
        val health = getPersistenceHealthSnapshot()
        vm._persistenceHealth.value = health
        val retriedAny = (vaultRetry != null) || (notebookRetry != null) || snapshotFlushed
        val remainingCount = health.failedKeys.size +
            (if (!health.lastSnapshotError.isNullOrBlank()) 1 else 0)
        _uiState.update { state ->
            val msg = when {
                !health.hasAnyIssue -> if (state.isPersian) {
                    "تلاش مجدد ذخیره موفق بود؛ خطای فعالی باقی نمانده است."
                } else {
                    "Retry succeeded; no active persistence errors remain."
                }
                vaultRetry?.isFullySucceeded == false || notebookRetry?.isFullySucceeded == false -> if (state.isPersian) {
                    "تلاش مجدد انجام شد اما ذخیره فایل هنوز ناموفق یا ناقص است ($remainingCount مورد فعال)."
                } else {
                    "Retry ran, but file persistence is still failing or partial ($remainingCount active issue(s))."
                }
                retriedAny -> if (state.isPersian) {
                    "بخشی از موارد مجدداً ذخیره شدند، اما $remainingCount مورد دیگر نیاز به بررسی یا ذخیره مجدد دارد."
                } else {
                    "Some items retried, but $remainingCount issue(s) still require attention or re-saving."
                }
                else -> if (state.isPersian) {
                    "خطای ذخیره‌ای برای تلاش مجدد خودکار در حافظه موجود نیست؛ لطفاً بخش مربوطه را دوباره ذخیره کنید."
                } else {
                    "No retryable payload remains in memory; please re-save the affected section."
                }
            }
            state.copy(lastStatusBanner = msg)
        }
    }

    private fun formatDiskWriteWarning(
        label: String,
        result: com.example.data.PersistenceWriteResult?,
        isPersian: Boolean
    ): String? {
        if (result == null) return null
        if (result.isFullySucceeded) return null
        val metadataIssue = result.metadataRequired && !result.metadataSucceeded
        return when {
            result.status == com.example.data.PersistenceWriteStatus.QUEUED -> null
            result.status == com.example.data.PersistenceWriteStatus.PARTIAL -> if (isPersian) {
                "$label: ذخیره ناقص (${result.succeededCount}/${result.requestedCount} فایل)"
            } else {
                "$label: partial write (${result.succeededCount}/${result.requestedCount} files)"
            }
            result.status == com.example.data.PersistenceWriteStatus.FAILED -> if (isPersian) {
                "$label: خطای ذخیره (${result.failedCount} ناموفق)"
            } else {
                "$label: write failed (${result.failedCount} failed)"
            }
            metadataIssue -> if (isPersian) {
                "$label: فایل‌ها ذخیره شدند اما ثبت فهرست (متادیتا) ناموفق بود"
            } else {
                "$label: files saved, but index metadata commit failed"
            }
            else -> null
        }
    }

    fun clearTransientCacheAndNotify(): Int {
        val cleared = DevenPersistenceManager.clearTransientAppCache() + com.example.models.PrDiffParser.clearCache()
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "کش موقت پاک‌سازی شد ($cleared مورد) و داده‌های اصلی شما ایمن باقی ماندند."
                } else {
                    "Cleared transient cache ($cleared entries); all saved user data preserved."
                }
            )
        }
        return cleared
    }
}
