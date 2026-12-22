package com.example.viewmodel

import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.ProjectContextEngine
import com.example.data.DevenPersistenceManager
import com.example.models.ChannelMessage
import com.example.models.KnowledgePack
import com.example.models.ObservabilityEventCategory
import com.example.models.ProjectTask
import com.example.models.TaskPriority
import com.example.models.WorkspaceProject
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale
import java.util.UUID

// ═══════════════════════════════════════════════════════════════════════════
// Projects, Kanban Tasks, Shared Channels, Memory Packs & Kernel Diagnostics
// Extracted from MainConsoleAndProjectsCoordinator for maintainability.
// ═══════════════════════════════════════════════════════════════════════════

internal fun MainConsoleAndProjectsCoordinator.selectProject(projectId: String) {
    _uiState.update { state ->
        val updatedProjects = state.projects.map { it.copy(isActive = it.id == projectId) }
        DevenPersistenceManager.saveProjects(updatedProjects)
        val updated = state.copy(
            activeProjectId = projectId,
            projects = updatedProjects
        )
        vm.persistCurrentUserPreferences(updated)
        updated
    }
    ProjectContextEngine.buildSnapshot(_uiState.value, projectId = projectId, emitEvent = true)
    DevenSystemEventBus.emit(
        type = DevenSystemEventType.PROJECT_SELECTED,
        source = "ProjectsCoordinator",
        projectId = projectId,
        messageFa = "پروژه فعال به «$projectId» تغییر یافت.",
        messageEn = "Active project switched to '$projectId'."
    )
}

internal fun MainConsoleAndProjectsCoordinator.addProject(name: String, description: String) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    val cleanDesc = description.trim().ifEmpty {
        if (_uiState.value.isPersian) "فضای کاری ایزوله پروژه در سیستم‌عامل DEVEN" else "Isolated project workspace in DEVEN OS"
    }
    val newProjId = "proj_${System.currentTimeMillis()}"
    val defaultTasks = listOf(
        ProjectTask(
            id = UUID.randomUUID().toString(),
            title = if (_uiState.value.isPersian) "تعریف معماری و تصمیمات قفل‌شده برای $cleanName" else "Define core architecture & locked decisions for $cleanName",
            category = "ARCH",
            priority = TaskPriority.HIGH,
            isCompleted = false
        )
    )
    val newProj = WorkspaceProject(
        id = newProjId,
        name = cleanName,
        description = cleanDesc,
        isActive = true,
        tasks = defaultTasks
    )
    _uiState.update { state ->
        val updatedProjects = listOf(newProj) + state.projects.map { it.copy(isActive = false) }
        DevenPersistenceManager.saveProjects(updatedProjects)
        state.copy(
            projects = updatedProjects,
            activeProjectId = newProjId,
            lastStatusBanner = if (state.isPersian) {
                "پروژه جدید «$cleanName» ساخته شد و در حافظه دائمی ثبت گردید."
            } else {
                "Created & persisted new project workspace '$cleanName'."
            }
        ).also { vm.persistCurrentUserPreferences(it) }
    }
    DevenSystemEventBus.emit(
        type = DevenSystemEventType.PROJECT_CREATED,
        source = "ProjectsCoordinator",
        projectId = newProjId,
        messageFa = "پروژه جدید «$cleanName» ایجاد شد.",
        messageEn = "Created project '$cleanName'."
    )
}

internal fun MainConsoleAndProjectsCoordinator.updateProject(
    projectId: String,
    newName: String,
    newDescription: String
): Boolean {
    val cleanName = newName.trim()
    if (cleanName.isEmpty()) return false
    val cleanDesc = newDescription.trim()
    var updatedFound = false
    _uiState.update { state ->
        if (state.projects.none { it.id == projectId }) return@update state
        updatedFound = true
        val updatedProjects = state.projects.map { proj ->
            if (proj.id == projectId) {
                proj.copy(
                    name = cleanName,
                    description = cleanDesc.ifEmpty { proj.description }
                )
            } else proj
        }
        DevenPersistenceManager.saveProjects(updatedProjects)
        state.copy(
            projects = updatedProjects,
            lastStatusBanner = if (state.isPersian) {
                "مشخصات پروژه «$cleanName» به‌روزرسانی شد."
            } else {
                "Updated project '$cleanName'."
            }
        )
    }
    return updatedFound
}

internal fun MainConsoleAndProjectsCoordinator.deleteProject(projectId: String): Boolean {
    val currentState = _uiState.value
    if (currentState.projects.size <= 1) {
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "حداقل یک پروژه فعال باید در فضای کار باقی بماند."
                } else {
                    "At least one active project must remain in the workspace."
                }
            )
        }
        return false
    }
    val target = currentState.projects.firstOrNull { it.id == projectId } ?: return false
    vm.wave22Coordinator.captureAutoSafetyCheckpoint(
        actionCode = "DELETE_PROJECT",
        labelFa = "پیش از حذف پروژه «${target.name}»",
        labelEn = "Before deleting project '${target.name}'"
    )
    _uiState.update { state ->
        val remaining = state.projects.filterNot { it.id == projectId }
        if (remaining.isEmpty()) return@update state
        val nextActiveId = if (state.activeProjectId == projectId) {
            remaining.firstOrNull()?.id ?: state.activeProjectId
        } else {
            state.activeProjectId
        }
        val normalized = remaining.map { it.copy(isActive = it.id == nextActiveId) }
        DevenPersistenceManager.saveProjects(normalized)
        val updated = state.copy(
            projects = normalized,
            activeProjectId = nextActiveId,
            lastStatusBanner = if (state.isPersian) {
                "پروژه «${target.name}» حذف شد."
            } else {
                "Deleted project '${target.name}'."
            }
        )
        vm.persistCurrentUserPreferences(updated)
        updated
    }
    return true
}

internal fun MainConsoleAndProjectsCoordinator.addTaskToActiveProject(
    title: String,
    priority: TaskPriority
) {
    val clean = title.trim()
    if (clean.isEmpty()) return
    _uiState.update { state ->
        val newTask = ProjectTask(
            id = UUID.randomUUID().toString(),
            title = clean,
            category = "ARCH",
            priority = priority
        )
        val updatedProjects = state.projects.map { proj ->
            if (proj.id == state.activeProjectId) {
                proj.copy(tasks = listOf(newTask) + proj.tasks)
            } else proj
        }
        DevenPersistenceManager.saveProjects(updatedProjects)
        state.copy(projects = updatedProjects)
    }
    vm.wave20Coordinator.evaluatePriorityRules(
        trigger = com.example.models.WorkflowRuleTrigger.TASK_CREATED,
        taskPriority = priority,
        taskTitle = clean
    )
}

internal fun MainConsoleAndProjectsCoordinator.toggleTaskCompletion(taskId: String) {
    var completedTask: ProjectTask? = null
    _uiState.update { state ->
        val updatedProjects = state.projects.map { proj ->
            if (proj.id == state.activeProjectId) {
                proj.copy(
                    tasks = proj.tasks.map { t ->
                        if (t.id == taskId) {
                            val nextDone = !t.isCompleted
                            val nextTask = t.copy(
                                isCompleted = nextDone,
                                kanbanStage = if (nextDone) com.example.models.TaskKanbanStage.DONE else com.example.models.TaskKanbanStage.TODO
                            )
                            if (nextDone) completedTask = nextTask
                            nextTask
                        } else t
                    }
                )
            } else proj
        }
        DevenPersistenceManager.saveProjects(updatedProjects)
        state.copy(projects = updatedProjects)
    }
    completedTask?.let { task ->
        DevenSystemEventBus.emit(
            type = DevenSystemEventType.TASK_COMPLETED,
            source = "ProjectsCoordinator",
            projectId = _uiState.value.activeProjectId,
            messageFa = "وظیفه «${task.title}» تکمیل شد.",
            messageEn = "Task '${task.title}' completed."
        )
        vm.wave20Coordinator.evaluatePriorityRules(
            trigger = com.example.models.WorkflowRuleTrigger.TASK_COMPLETED,
            taskPriority = task.priority,
            taskTitle = task.title
        )
    }
}

internal fun MainConsoleAndProjectsCoordinator.moveTaskToKanbanStage(
    taskId: String,
    targetStage: com.example.models.TaskKanbanStage
) {
    var movedTask: ProjectTask? = null
    _uiState.update { state ->
        val updatedProjects = state.projects.map { proj ->
            if (proj.id == state.activeProjectId) {
                proj.copy(
                    tasks = proj.tasks.map { t ->
                        if (t.id == taskId) {
                            val nextTask = t.copy(
                                kanbanStage = targetStage,
                                isCompleted = targetStage == com.example.models.TaskKanbanStage.DONE
                            )
                            movedTask = nextTask
                            nextTask
                        } else t
                    }
                )
            } else proj
        }
        DevenPersistenceManager.saveProjects(updatedProjects)
        state.copy(
            projects = updatedProjects,
            lastStatusBanner = if (state.isPersian) {
                "وظیفه به ستون «${targetStage.titleFa}» منتقل شد."
            } else {
                "Moved task to '${targetStage.titleEn}'."
            }
        )
    }
    movedTask?.let { task ->
        val trigger = when (targetStage) {
            com.example.models.TaskKanbanStage.IN_PROGRESS ->
                com.example.models.WorkflowRuleTrigger.TASK_MOVED_TO_IN_PROGRESS
            com.example.models.TaskKanbanStage.DONE ->
                com.example.models.WorkflowRuleTrigger.TASK_COMPLETED
            else -> null
        }
        if (trigger != null) {
            vm.wave20Coordinator.evaluatePriorityRules(
                trigger = trigger,
                taskPriority = task.priority,
                taskTitle = task.title
            )
        }
    }
}

internal fun MainConsoleAndProjectsCoordinator.updateTaskInActiveProject(
    taskId: String,
    newTitle: String,
    newPriority: TaskPriority,
    newCategory: String = "ARCH"
) {
    val cleanTitle = newTitle.trim()
    if (cleanTitle.isEmpty()) return
    val cleanCat = newCategory.trim().uppercase(Locale.US).ifBlank { "ARCH" }
    _uiState.update { state ->
        val updatedProjects = state.projects.map { proj ->
            if (proj.id == state.activeProjectId) {
                proj.copy(
                    tasks = proj.tasks.map { t ->
                        if (t.id == taskId) {
                            t.copy(
                                title = cleanTitle,
                                priority = newPriority,
                                category = cleanCat
                            )
                        } else t
                    }
                )
            } else proj
        }
        DevenPersistenceManager.saveProjects(updatedProjects)
        state.copy(
            projects = updatedProjects,
            lastStatusBanner = if (state.isPersian) {
                "وظیفه «$cleanTitle» بروزرسانی شد."
            } else {
                "Updated task '$cleanTitle'."
            }
        )
    }
}

internal fun MainConsoleAndProjectsCoordinator.clearCompletedTasksInActiveProject(): Int {
    val activeProj = _uiState.value.projects.firstOrNull { it.id == _uiState.value.activeProjectId }
    val completedCount = activeProj?.tasks?.count { it.isCompleted } ?: 0
    if (completedCount > 0) {
        vm.wave22Coordinator.captureAutoSafetyCheckpoint(
            actionCode = "CLEAR_DONE_TASKS",
            labelFa = "پیش از پاک‌سازی $completedCount تسک انجام‌شده",
            labelEn = "Before clearing $completedCount completed tasks"
        )
    }
    var removedCount = 0
    _uiState.update { state ->
        val updatedProjects = state.projects.map { proj ->
            if (proj.id == state.activeProjectId) {
                val remaining = proj.tasks.filterNot { it.isCompleted }
                removedCount = proj.tasks.size - remaining.size
                proj.copy(tasks = remaining)
            } else proj
        }
        if (removedCount > 0) {
            DevenPersistenceManager.saveProjects(updatedProjects)
        }
        state.copy(
            projects = updatedProjects,
            lastStatusBanner = if (removedCount > 0) {
                if (state.isPersian) {
                    "$removedCount وظیفه انجام‌شده پاک‌سازی شد."
                } else {
                    "Cleared $removedCount completed tasks."
                }
            } else {
                if (state.isPersian) "وظیفه انجام‌شده‌ای برای پاک‌سازی وجود ندارد." else "No completed tasks to clear."
            }
        )
    }
    return removedCount
}

internal fun MainConsoleAndProjectsCoordinator.deleteTaskFromActiveProject(taskId: String) {
    _uiState.update { state ->
        val updatedProjects = state.projects.map { proj ->
            if (proj.id == state.activeProjectId) {
                proj.copy(tasks = proj.tasks.filterNot { it.id == taskId })
            } else proj
        }
        DevenPersistenceManager.saveProjects(updatedProjects)
        state.copy(
            projects = updatedProjects,
            lastStatusBanner = if (state.isPersian) "تسک از پروژه فعال حذف شد." else "Removed task from active project."
        )
    }
}

internal fun MainConsoleAndProjectsCoordinator.sendChannelMessage(channelId: String, text: String) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    val userMsg = ChannelMessage(
        id = UUID.randomUUID().toString(),
        senderName = if (_uiState.value.isPersian) "فرمانده" else "Commander",
        senderRole = "HUMAN LEAD",
        content = clean,
        timestamp = timeFormat.format(Date()),
        isAgent = false
    )
    _uiState.update { state ->
        val updatedChannels = state.channels.map { ch ->
            if (ch.id == channelId) ch.copy(messages = ch.messages + userMsg) else ch
        }
        DevenPersistenceManager.saveChannels(updatedChannels)
        state.copy(channels = updatedChannels)
    }
    runRoundtableDeliberation(channelId, clean)
}

internal fun MainConsoleAndProjectsCoordinator.runRoundtableDeliberation(
    channelId: String,
    topic: String = ""
) {
    vm.vmScope.launch {
        vm.livePipelineCoordinator.setChannelsLiveError(null)
        val snap = _uiState.value
        val isFa = snap.isPersian
        val activeProject = snap.projects.firstOrNull { it.id == snap.activeProjectId }
            ?: snap.projects.firstOrNull()
        val channel = snap.channels.firstOrNull { it.id == channelId }
        val effectiveTopic = topic.trim().ifBlank { activeProject?.name ?: channel?.name.orEmpty() }
        val participants = channel?.participants?.ifEmpty {
            snap.specialistProfiles.take(3).map { it.role.badge }
        } ?: snap.specialistProfiles.take(3).map { it.role.badge }

        val startedMs = System.currentTimeMillis()
        val (vaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(effectiveTopic, maxChars = 1500)
        val result = vm.livePipelineCoordinator.intelligenceGateway.deliberateChannelRoundtable(
            channelName = channel?.name ?: channelId,
            topic = effectiveTopic,
            projectName = activeProject?.name ?: "DEVEN",
            participantNames = participants,
            sharedVaultContext = vaultContext,
            isPersian = isFa
        )
        val elapsedMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)

        result.onSuccess { replies ->
            val now = timeFormat.format(Date())
            val generatedMsgs = replies.map { r ->
                ChannelMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = r.senderName,
                    senderRole = r.senderRole,
                    content = r.content,
                    timestamp = now,
                    isAgent = true
                )
            }
            vm.recordObservabilityEvent(
                correlationId = "corr_rt_${(1000..9999).random()}",
                category = ObservabilityEventCategory.WORKFLOW_GRAPH,
                workflowOrPhaseId = channelId,
                agentOrAppId = generatedMsgs.firstOrNull()?.senderName ?: "Gemini Channel Roundtable",
                provider = "Firebase AI Logic + Vault FTS4",
                operation = "LIVE_CHANNEL_ROUNDTABLE_DELIBERATION",
                durationMs = elapsedMs,
                executionOrigin = "LIVE_GEMINI_CHANNEL",
                resultState = "COMPLETED",
                confidencePercent = 96,
                rawDetail = "Generated ${generatedMsgs.size} live specialist replies in $channelId for '${effectiveTopic.take(40)}'"
            )
            _uiState.update { state ->
                val updatedChannels = state.channels.map { ch ->
                    if (ch.id == channelId) ch.copy(messages = ch.messages + generatedMsgs) else ch
                }
                DevenPersistenceManager.saveChannels(updatedChannels)
                state.copy(
                    channels = updatedChannels,
                    lastStatusBanner = if (isFa) {
                        "پاسخ‌های زنده متخصصان برای «${effectiveTopic.take(35)}» در کانال ثبت و ذخیره شد."
                    } else {
                        "Recorded & persisted live specialist deliberation in channel."
                    }
                )
            }
            if (generatedMsgs.isNotEmpty()) {
                vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                    sourceSubsystem = "CHANNELS",
                    title = "Channel: ${effectiveTopic.take(40)}",
                    markdownContent = generatedMsgs.joinToString("\n\n") { "### ${it.senderName} (${it.senderRole})\n${it.content}" },
                    tags = listOf("#deven/channels", "#roundtable")
                )
            }
        }.onFailure { err ->
            val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                ?: if (isFa) "گفتگوی زنده متخصصان کانال با خطا مواجه شد." else "Live channel deliberation failed."
            vm.livePipelineCoordinator.setChannelsLiveError(msg)
            vm.notifyBanner(msg)
        }
    }
}

internal fun MainConsoleAndProjectsCoordinator.addMemoryPack(
    title: String,
    summary: String,
    category: String
) {
    if (title.isBlank() || summary.isBlank()) return
    val estTok = ((summary.trim().length / 3.5).toInt() + 180).coerceAtLeast(220)
    val activeProjectId = _uiState.value.activeProjectId.takeIf { it.isNotBlank() }
    val pack = KnowledgePack(
        id = "mem_${System.currentTimeMillis()}",
        title = title.trim(),
        summary = summary.trim(),
        category = category.ifBlank { "ARCHITECTURE" },
        tokenSize = "${String.format(Locale.US, "%.1f", estTok / 1000.0)}K tokens",
        importanceScore = 0.95f,
        projectId = activeProjectId,
        scope = com.example.models.ContextScope.PROJECT
    )
    _uiState.update { state ->
        val updatedMemories = listOf(pack) + state.memories
        DevenPersistenceManager.saveMemories(updatedMemories)
        val selection = DevenPersistenceManager.computeRelevanceContextSelection(
            memories = updatedMemories,
            queryFilter = state.contextSelectionState.queryFilter,
            tokenBudgetLimit = state.contextSelectionState.tokenBudgetLimit
        )
        state.copy(
            memories = updatedMemories,
            contextSelectionState = selection,
            selectedContextMemoryIds = state.selectedContextMemoryIds + pack.id,
            lastStatusBanner = if (state.isPersian) {
                "بسته دانشی «${pack.title}» در حافظه دائمی پروژه ثبت شد."
            } else {
                "Saved '${pack.title}' to persistent project memory."
            }
        )
    }
}

internal fun MainConsoleAndProjectsCoordinator.deleteMemoryPack(memoryId: String) {
    _uiState.update { state ->
        val target = state.memories.firstOrNull { it.id == memoryId } ?: return@update state
        if (target.isLockedDecision) {
            return@update state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "تصمیم قفل‌شده قابل حذف نیست؛ ابتدا قفل محافظتی آن را باز کنید."
                } else {
                    "Locked architectural decision cannot be deleted; unlock it first."
                }
            )
        }
        val updatedMemories = state.memories.filterNot { it.id == memoryId }
        DevenPersistenceManager.saveMemories(updatedMemories)
        state.copy(
            memories = updatedMemories,
            selectedContextMemoryIds = state.selectedContextMemoryIds - memoryId,
            lastStatusBanner = if (state.isPersian) "بسته حافظه حذف شد." else "Removed memory pack."
        )
    }
}

internal fun MainConsoleAndProjectsCoordinator.runKernelDiagnostics() {
    vm.vmScope.launch {
        val startNano = System.nanoTime()
        val diagnosedSubsystems = DevenPersistenceManager.collectRealSubsystemDiagnostics(_uiState.value)
        val totalMs = ((System.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(4L)
        vm.recordObservabilityEvent(
            correlationId = "corr_diag_${(1000..9999).random()}",
            category = ObservabilityEventCategory.WORKFLOW_GRAPH,
            workflowOrPhaseId = "kernel_diagnostics",
            agentOrAppId = "OS Telemetry Engine",
            provider = "Android Runtime + StatFs",
            operation = "COLLECT_REAL_HARDWARE_DIAGNOSTICS",
            durationMs = totalMs,
            executionOrigin = "DEVICE_KERNEL",
            resultState = "VERIFIED_LIVE",
            confidencePercent = 100,
            rawDetail = diagnosedSubsystems.joinToString(" | ") { "${it.name}: ${it.lastDiagnostic}" }
        )
        _uiState.update { state ->
            state.copy(
                subsystems = diagnosedSubsystems,
                lastStatusBanner = if (state.isPersian) {
                    "عیب‌یابی واقعی حافظه رم، دیسک، فایل‌های Obsidian و ناوگان اپ‌ها در ${totalMs}ms انجام شد."
                } else {
                    "Completed live JVM heap, storage, vault & fleet diagnostics in ${totalMs}ms."
                }
            )
        }
    }
}

internal fun MainConsoleAndProjectsCoordinator.selectChannel(channelId: String) {
    _uiState.update { it.copy(activeChannelId = channelId) }
}
