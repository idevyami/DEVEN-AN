package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.BackgroundThinkingStage
import com.example.models.TaskPriority
import com.example.ui.components.DevenMinimalPillTabBar
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.MinimalPillTabItem
import com.example.ui.components.ProjectAiDecomposerCard
import com.example.ui.components.ProjectKanbanBoardView
import com.example.ui.components.ProjectStarterTemplatesStrip
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemEmptyState
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemScreenGuideBanner
import com.example.ui.components.VoidemSectionHeader
import com.example.ui.components.VoidemStatCard
import com.example.models.DisplayDensityMode
import com.example.models.FocusTelemetryCalculator
import com.example.models.ProjectTask
import com.example.ui.components.Wave17AiSprintPlannerCard
import com.example.ui.components.Wave19TaskReminderDialog
import com.example.ui.components.Wave20CombinedReportDialog
import com.example.ui.components.Wave20FocusTimerDialog
import com.example.ui.components.Wave21DailyBriefingCard
import com.example.ui.components.Wave22FocusAnalyticsCard
import androidx.compose.material.icons.filled.Summarize
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

@Composable
fun ProjectsWorkspaceScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    val aiSprintPlannerState by viewModel.aiSprintPlannerState.collectAsStateWithLifecycle()
    val weeklyProductivityState by viewModel.weeklyProductivityState.collectAsStateWithLifecycle()
    val taskReminders by viewModel.taskReminders.collectAsStateWithLifecycle()
    val displayDensityMode by viewModel.displayDensityMode.collectAsStateWithLifecycle()
    val focusSession by viewModel.focusSession.collectAsStateWithLifecycle()
    val completedFocusHistory by viewModel.completedFocusHistory.collectAsStateWithLifecycle()
    val dailyBriefingState by viewModel.dailyBriefingState.collectAsStateWithLifecycle()
    val isCombinedReportOpen by viewModel.isCombinedReportDialogOpen.collectAsStateWithLifecycle()
    val focusMinutesByTask = remember(completedFocusHistory) {
        FocusTelemetryCalculator.focusMinutesByTaskMap(completedFocusHistory)
    }
    val totalFocusMins = remember(completedFocusHistory) {
        FocusTelemetryCalculator.totalFocusMinutes(completedFocusHistory)
    }
    val isPersian = state.isPersian
    var reminderTargetTask by remember { mutableStateOf<ProjectTask?>(null) }
    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var taskSearchQuery by remember { mutableStateOf("") }
    var editingTaskId by remember { mutableStateOf<String?>(null) }
    var editTaskTitle by remember { mutableStateOf("") }
    var editTaskCategory by remember { mutableStateOf("ARCH") }
    var editTaskPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var newProjName by remember { mutableStateOf("") }
    var newProjDesc by remember { mutableStateOf("") }
    var showNewProjCreator by remember { mutableStateOf(false) }
    var editingProjectId by remember { mutableStateOf<String?>(null) }
    var editProjName by remember { mutableStateOf("") }
    var editProjDesc by remember { mutableStateOf("") }
    var projectPendingDeleteId by remember { mutableStateOf<String?>(null) }
    var taskFilter by remember { mutableStateOf("ALL") }
    var priorityFilter by remember { mutableStateOf<TaskPriority?>(null) }
    var isKanbanView by remember { mutableStateOf(false) }
    var sectionView by remember { mutableIntStateOf(0) } // 0 = All, 1 = Tasks Only, 2 = Background Thinking Only
    val activeProject = remember(state.projects, state.activeProjectId) {
        state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
    }
    if (activeProject == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            VoidemEmptyState(
                icon = Icons.Default.CheckCircle,
                title = if (isPersian) "هنوز پروژه‌ای ثبت نشده است" else "No projects yet",
                subtitle = if (isPersian) {
                    "برای مدیریت تسک‌ها، یک پروژه جدید ایجاد کنید."
                } else {
                    "Create a project to start tracking tasks and focus sessions."
                }
            )
        }
        return
    }
    val cleanTaskQuery = remember(taskSearchQuery) { taskSearchQuery.trim() }
    val filteredTasks = remember(activeProject.tasks, taskFilter, priorityFilter, cleanTaskQuery) {
        activeProject.tasks.filter { task ->
            val matchesStatus = when (taskFilter) {
                "PENDING" -> !task.isCompleted
                "COMPLETED" -> task.isCompleted
                else -> true
            }
            val matchesPriority = priorityFilter == null || task.priority == priorityFilter
            val matchesQuery = cleanTaskQuery.isEmpty() ||
                task.title.contains(cleanTaskQuery, ignoreCase = true) ||
                task.category.contains(cleanTaskQuery, ignoreCase = true)
            matchesStatus && matchesPriority && matchesQuery
        }
    }
    val reminderTaskIds = remember(taskReminders) {
        taskReminders.filter { it.isActive }.map { it.taskId }.toSet()
    }

    val reminderContext = androidx.compose.ui.platform.LocalContext.current
    reminderTargetTask?.let { targetTask ->
        val existingRem = taskReminders.firstOrNull { it.taskId == targetTask.id && it.isActive }
        Wave19TaskReminderDialog(
            task = targetTask,
            existingReminder = existingRem,
            isPersian = isPersian,
            isDarkTheme = state.isDarkTheme,
            onDismiss = { reminderTargetTask = null },
            onSchedule = { delayMinutes, repeat ->
                viewModel.scheduleTaskReminder(
                    context = reminderContext,
                    projectId = activeProject.id,
                    taskId = targetTask.id,
                    taskTitle = targetTask.title,
                    delayMinutes = delayMinutes,
                    repeat = repeat
                )
            },
            onCancelReminder = {
                viewModel.cancelTaskReminder(reminderContext, targetTask.id)
            }
        )
    }

    if (focusSession.isDialogOpen) {
        Wave20FocusTimerDialog(
            session = focusSession,
            completedHistory = completedFocusHistory,
            isPersian = isPersian,
            onDismiss = { viewModel.closeFocusTimer() },
            onSelectPreset = { mins, mode -> viewModel.setFocusDuration(mins, mode) },
            onToggleCompletionAlert = { viewModel.setFocusCompletionAlertEnabled(it) },
            onStartOrResume = { viewModel.startOrResumeFocus(reminderContext) },
            onPause = { viewModel.pauseFocus(reminderContext) },
            onReset = { viewModel.resetFocus(reminderContext) },
            onCompleteNow = { viewModel.completeFocusSessionNow(reminderContext) },
            onChangeDailyGoal = { goal -> viewModel.setFocusDailyGoal(goal) },
            onToggleAutoCycle = { enabled -> viewModel.setFocusAutoCycleEnabled(enabled) },
            onConfirmPendingCycle = { viewModel.confirmPendingFocusCycle(reminderContext) },
            onDismissPendingCycle = { viewModel.dismissPendingFocusCycle() }
        )
    }

    if (isCombinedReportOpen) {
        Wave20CombinedReportDialog(
            vaultNotes = state.obsidianNotes,
            isPersian = isPersian,
            buildPreviewMarkdown = { cfg -> viewModel.buildCombinedReportMarkdown(cfg) },
            onExport = { cfg, asPdf -> viewModel.exportCombinedReport(reminderContext, cfg, asPdf) },
            onShareFile = { file, isPdf -> viewModel.shareExportedFile(reminderContext, file, isPdf) },
            onSaveToVault = { cfg -> viewModel.saveCombinedReportToVault(cfg) },
            onDismiss = { viewModel.closeCombinedReportDialog() }
        )
    }

    if (editingTaskId != null) {
        EditProjectTaskDialog(
            isPersian = isPersian,
            title = editTaskTitle,
            category = editTaskCategory,
            priority = editTaskPriority,
            onTitleChange = { editTaskTitle = it },
            onCategoryChange = { editTaskCategory = it },
            onPriorityChange = { editTaskPriority = it },
            onSave = {
                val tid = editingTaskId
                if (tid != null && editTaskTitle.isNotBlank()) {
                    viewModel.updateTaskInActiveProject(
                        taskId = tid,
                        newTitle = editTaskTitle,
                        newPriority = editTaskPriority,
                        newCategory = editTaskCategory
                    )
                    editingTaskId = null
                }
            },
            onDismiss = { editingTaskId = null }
        )
    }

    if (editingProjectId != null) {
        EditProjectWorkspaceDialog(
            isPersian = isPersian,
            name = editProjName,
            description = editProjDesc,
            onNameChange = { editProjName = it },
            onDescriptionChange = { editProjDesc = it },
            onSave = {
                val targetId = editingProjectId
                if (targetId != null && editProjName.isNotBlank()) {
                    viewModel.updateProject(targetId, editProjName, editProjDesc)
                    editingProjectId = null
                }
            },
            onDismiss = { editingProjectId = null }
        )
    }

    val deleteCandidate = state.projects.firstOrNull { it.id == projectPendingDeleteId }
    if (deleteCandidate != null) {
        DeleteProjectConfirmDialog(
            project = deleteCandidate,
            isPersian = isPersian,
            onConfirm = {
                viewModel.deleteProject(deleteCandidate.id)
                projectPendingDeleteId = null
            },
            onDismiss = { projectPendingDeleteId = null }
        )
    }

    val spacing = com.example.ui.theme.rememberDevenSpacingTokens(displayDensityMode)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("projects_workspace_list"),
        contentPadding = PaddingValues(spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap)
    ) {
        item {
            VoidemScreenGuideBanner(
                titleFa = "پروژه‌ها، چک‌لیست وظایف و استدلال پس‌زمینه",
                titleEn = "Projects, Task Checklist & Background Reasoning",
                subtitleFa = "پروژه فعال خود را مدیریت، ویرایش یا جابه‌جا کنید، وظایف را جستجو و فیلتر نمایید یا تحلیل پس‌زمینه اجرا کنید.",
                subtitleEn = "Create, edit, or switch projects, search & filter tasks, or run deep background analysis.",
                isPersian = isPersian,
                accentColor = VoidemWarning,
                icon = Icons.Default.Folder
            )
        }

        item {
            ProjectAiDecomposerCard(
                viewModel = viewModel,
                pipelineState = livePipelineState,
                activeProjectName = activeProject.name,
                isPersian = isPersian
            )
        }

        item {
            Wave17AiSprintPlannerCard(
                plannerState = aiSprintPlannerState,
                activeProjectName = activeProject.name,
                isPersian = isPersian,
                onGoalChange = { viewModel.updateSprintGoalInput(it) },
                onGeneratePlan = { viewModel.generateAiSprintPlan() },
                onApplyTasksToKanban = {
                    viewModel.applyPlannedSprintTasksToActiveProject()
                    isKanbanView = true
                },
                onClearDraft = { viewModel.clearSprintPlanDraft() }
            )
        }

        item {
            com.example.ui.components.Wave18WeeklyProductivityCard(
                projects = state.projects,
                uiState = weeklyProductivityState,
                isPersian = isPersian,
                isDarkTheme = state.isDarkTheme,
                onToggleExpanded = { exp -> viewModel.setWeeklyProductivityExpanded(exp) },
                onGenerateDigest = { viewModel.generateWeeklyProductivityDigest() }
            )
        }

        item {
            ProjectStarterTemplatesStrip(
                isPersian = isPersian,
                onCreateFromTemplate = { template ->
                    viewModel.createProjectFromTemplate(template)
                    isKanbanView = true
                }
            )
        }

        // Compact Horizontal Project Switcher + Section Filter Bar
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) "انتخاب پروژه فعال:" else "Active Project:",
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                editingProjectId = activeProject.id
                                editProjName = activeProject.name
                                editProjDesc = activeProject.description
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_project_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = if (isPersian) "ویرایش پروژه فعال" else "Edit active project",
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (state.projects.size > 1) {
                            IconButton(
                                onClick = { projectPendingDeleteId = activeProject.id },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = if (isPersian) "حذف پروژه فعال" else "Delete active project",
                                    tint = VoidemDanger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showNewProjCreator = !showNewProjCreator },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toggle_new_project_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VoidemPrimaryAccent),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = if (isPersian) "پروژه جدید" else "New Project",
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "پروژه جدید" else "New",
                                color = VoidemPrimaryAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                        IconButton(
                            onClick = { viewModel.openCombinedReportDialog() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_combined_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Summarize,
                                contentDescription = if (isPersian) "گزارش ترکیبی پروژه و خزانه" else "Combined report",
                                tint = VoidemNeonCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                if (showNewProjCreator) {
                    VoidemPanel(
                        modifier = Modifier.fillMaxWidth(),
                        accentColor = VoidemPrimaryAccent
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newProjName,
                                onValueChange = { newProjName = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_project_name_input"),
                                placeholder = {
                                    Text(
                                        text = if (isPersian) "نام پروژه جدید..." else "New project name...",
                                        fontSize = 12.sp,
                                        color = VoidemMutedText,
                                        fontFamily = AppFontFamily
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )
                            OutlinedTextField(
                                value = newProjDesc,
                                onValueChange = { newProjDesc = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        text = if (isPersian) "توضیح کوتاه هدف پروژه..." else "Short project description...",
                                        fontSize = 12.sp,
                                        color = VoidemMutedText,
                                        fontFamily = AppFontFamily
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )
                            Button(
                                onClick = {
                                    if (newProjName.isNotBlank()) {
                                        viewModel.addProject(newProjName, newProjDesc)
                                        newProjName = ""
                                        newProjDesc = ""
                                        showNewProjCreator = false
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("create_project_submit_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Text(
                                    text = if (isPersian) "ایجاد فضای کاری پروژه" else "Create Project Workspace",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.projects, key = { it.id }) { project ->
                        val selected = project.id == state.activeProjectId
                        Surface(
                            modifier = Modifier
                                .width(236.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { viewModel.selectProject(project.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) VoidemPrimaryAccent.copy(alpha = 0.14f) else VoidemSurface,
                            border = if (selected) {
                                BorderStroke(1.dp, VoidemPrimaryAccent)
                            } else if (state.isDarkTheme) {
                                null
                            } else {
                                BorderStroke(0.5.dp, VoidemBorderSubtle)
                            }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = project.name,
                                        color = VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    VoidemBadge(
                                        text = if (selected) {
                                            if (isPersian) "فعال" else "ACTIVE"
                                        } else {
                                            "${project.tasks.count { it.isCompleted }}/${project.tasks.size}"
                                        },
                                        color = if (selected) VoidemSuccess else VoidemMutedText
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = project.description,
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                val projectSectionTabs = remember(isPersian, activeProject.tasks.size, state.backgroundThinkingJobs.size) {
                    listOf(
                        MinimalPillTabItem(
                            id = "proj_all",
                            label = if (isPersian) "نمای کامل" else "All",
                            icon = Icons.Default.Layers,
                            testTag = "projects_section_tab_0"
                        ),
                        MinimalPillTabItem(
                            id = "proj_tasks",
                            label = if (isPersian) "وظایف (${activeProject.tasks.size})" else "Tasks (${activeProject.tasks.size})",
                            icon = Icons.Default.CheckCircle,
                            testTag = "projects_section_tab_1"
                        ),
                        MinimalPillTabItem(
                            id = "proj_bg",
                            label = if (isPersian) "پس‌زمینه (${state.backgroundThinkingJobs.size})" else "Background (${state.backgroundThinkingJobs.size})",
                            icon = Icons.Default.Psychology,
                            testTag = "projects_section_tab_2"
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        DevenMinimalPillTabBar(
                            tabs = projectSectionTabs,
                            selectedIndex = sectionView,
                            isDarkTheme = state.isDarkTheme,
                            onSelectIndex = { sectionView = it }
                        )
                    }
                    FilterChip(
                        selected = spacing.isCompact,
                        onClick = { viewModel.toggleDisplayDensityMode() },
                        label = {
                            Text(
                                text = if (isPersian) "فشرده" else "Compact",
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("projects_compact_density_toggle")
                    )
                }
            }
        }

        item(key = "wave21_daily_briefing_item") {
            Wave21DailyBriefingCard(
                briefingState = dailyBriefingState,
                totalFocusMinutes = totalFocusMins,
                dailyGoalMinutes = focusSession.dailyGoalMinutes,
                isPersian = isPersian,
                onGenerate = { viewModel.generateDailyBriefing() },
                onSaveToVault = { viewModel.saveDailyBriefingToVault() }
            )
        }

        item(key = "wave22_focus_analytics_item") {
            Wave22FocusAnalyticsCard(
                records = completedFocusHistory,
                projects = state.projects,
                dailyGoalMinutes = focusSession.dailyGoalMinutes,
                isPersian = isPersian,
                onOpenFocusTimer = {
                    viewModel.openFocusTimer(
                        projectId = activeProject.id,
                        taskId = null,
                        taskTitle = activeProject.name
                    )
                }
            )
        }

        if (sectionView == 0 || sectionView == 1) {
            item {
                val completedCount = activeProject.tasks.count { it.isCompleted }
                val totalCount = activeProject.tasks.size
                val highCount = activeProject.tasks.count { it.priority == TaskPriority.HIGH }
                val progressPercent = if (totalCount > 0) (completedCount * 100 / totalCount) else 0

                VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) "کارهای پروژه: ${activeProject.name}" else "Tasks: ${activeProject.name}",
                                color = VoidemPrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            VoidemBadge(
                                text = "$progressPercent% DONE",
                                color = if (progressPercent == 100) VoidemSuccess else VoidemPrimaryAccent
                            )
                        }

                        LinearProgressIndicator(
                            progress = { if (totalCount == 0) 0f else completedCount.toFloat() / totalCount },
                            color = VoidemSuccess,
                            trackColor = VoidemSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoidemStatCard(
                                label = if (isPersian) "انجام شده" else "Completed",
                                value = "$completedCount / $totalCount",
                                subtext = "$progressPercent%",
                                icon = Icons.Default.CheckCircle,
                                accentColor = VoidemSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            VoidemStatCard(
                                label = if (isPersian) "فوری و مهم" else "High Priority",
                                value = "$highCount",
                                subtext = if (isPersian) "اولویت بالا" else "Urgent",
                                icon = Icons.Default.Bolt,
                                accentColor = VoidemDanger,
                                modifier = Modifier.weight(1f)
                            )
                            if (L.isAdvancedProMode) {
                                VoidemStatCard(
                                    label = if (isPersian) "حافظه فعال" else "Context",
                                    value = "${state.contextSelectionState.totalSelectedTokens}",
                                    subtext = "/ ${state.contextSelectionState.tokenBudgetLimit}",
                                    icon = Icons.Default.Memory,
                                    accentColor = VoidemNeonCyan,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newTaskTitle,
                                onValueChange = { newTaskTitle = it },
                                modifier = Modifier.weight(1f),
                                placeholder = {
                                    Text(
                                        text = if (isPersian) "افزودن کار جدید به این پروژه..." else "Add a new task to this project...",
                                        fontSize = 12.sp,
                                        color = VoidemMutedText,
                                        fontFamily = AppFontFamily
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VoidemPrimaryAccent,
                                    unfocusedBorderColor = VoidemBorderSubtle
                                )
                            )
                            Button(
                                onClick = {
                                    if (newTaskTitle.isNotBlank()) {
                                        viewModel.addTaskToActiveProject(newTaskTitle, newTaskPriority)
                                        newTaskTitle = ""
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("projects_add_task_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = if (isPersian) "افزودن وظیفه" else "Add Task")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) "اولویت:" else "Priority:",
                                color = VoidemSecondaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                            TaskPriority.entries.forEach { prio ->
                                val prioColor = when (prio) {
                                    TaskPriority.HIGH -> VoidemDanger
                                    TaskPriority.MEDIUM -> VoidemWarning
                                    TaskPriority.LOW -> VoidemNeonCyan
                                }
                                val prioLabel = if (isPersian) {
                                    when (prio) {
                                        TaskPriority.HIGH -> "فوری"
                                        TaskPriority.MEDIUM -> "متوسط"
                                        TaskPriority.LOW -> "کم"
                                    }
                                } else prio.name
                                FilterChip(
                                    selected = newTaskPriority == prio,
                                    onClick = { newTaskPriority = prio },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("new_task_prio_${prio.name.lowercase()}"),
                                    label = { Text(prioLabel, fontSize = 11.sp, fontFamily = AppFontFamily) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = prioColor.copy(alpha = 0.22f),
                                        selectedLabelColor = prioColor
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = taskSearchQuery,
                            onValueChange = { taskSearchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("projects_task_search_input"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = if (isPersian) "جستجوی وظایف" else "Search tasks",
                                    tint = VoidemMutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (taskSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { taskSearchQuery = "" },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = if (isPersian) "پاک کردن جستجو" else "Clear search",
                                            tint = VoidemMutedText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            placeholder = {
                                Text(
                                    text = if (isPersian) "جستجوی زنده در وظایف این پروژه..." else "Live search tasks in this project...",
                                    fontSize = 12.sp,
                                    color = VoidemMutedText,
                                    fontFamily = AppFontFamily
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VoidemPrimaryAccent,
                                unfocusedBorderColor = VoidemBorderSubtle
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = taskFilter == "ALL",
                                onClick = { taskFilter = "ALL" },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("projects_filter_all"),
                                label = { Text(if (isPersian) "همه ($totalCount)" else "All ($totalCount)", fontSize = 11.sp, fontFamily = AppFontFamily) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = VoidemPrimaryAccent.copy(alpha = 0.22f), selectedLabelColor = VoidemPrimaryAccent)
                            )
                            FilterChip(
                                selected = taskFilter == "PENDING",
                                onClick = { taskFilter = "PENDING" },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("projects_filter_open"),
                                label = { Text(if (isPersian) "باز (${totalCount - completedCount})" else "Open (${totalCount - completedCount})", fontSize = 11.sp, fontFamily = AppFontFamily) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = VoidemWarning.copy(alpha = 0.22f), selectedLabelColor = VoidemWarning)
                            )
                            FilterChip(
                                selected = taskFilter == "COMPLETED",
                                onClick = { taskFilter = "COMPLETED" },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("projects_filter_done"),
                                label = { Text(if (isPersian) "انجام‌شده ($completedCount)" else "Done ($completedCount)", fontSize = 11.sp, fontFamily = AppFontFamily) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = VoidemSuccess.copy(alpha = 0.22f), selectedLabelColor = VoidemSuccess)
                            )
                        }

                        // Wave 16: Priority Filter Chips (applies to both List and Kanban)
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("projects_prio_filter_row"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = priorityFilter == null,
                                    onClick = { priorityFilter = null },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("projects_prio_filter_all"),
                                    label = {
                                        Text(
                                            text = if (isPersian) "همه اولویت‌ها" else "All Priorities",
                                            fontSize = 11.sp,
                                            fontFamily = AppFontFamily
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VoidemPrimaryAccent.copy(alpha = 0.2f),
                                        selectedLabelColor = VoidemPrimaryAccent
                                    )
                                )
                            }
                            items(TaskPriority.entries, key = { it.name }) { prio ->
                                val prioColor = when (prio) {
                                    TaskPriority.HIGH -> VoidemDanger
                                    TaskPriority.MEDIUM -> VoidemWarning
                                    TaskPriority.LOW -> VoidemNeonCyan
                                }
                                val label = if (isPersian) {
                                    when (prio) {
                                        TaskPriority.HIGH -> "فوری"
                                        TaskPriority.MEDIUM -> "متوسط"
                                        TaskPriority.LOW -> "کم"
                                    }
                                } else prio.name
                                FilterChip(
                                    selected = priorityFilter == prio,
                                    onClick = {
                                        priorityFilter = if (priorityFilter == prio) null else prio
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("projects_prio_filter_${prio.name.lowercase()}"),
                                    label = { Text(label, fontSize = 11.sp, fontFamily = AppFontFamily) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = prioColor.copy(alpha = 0.22f),
                                        selectedLabelColor = prioColor
                                    )
                                )
                            }
                        }

                        // Wave 15: List | Kanban Board View Switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !isKanbanView,
                                onClick = { isKanbanView = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("projects_view_list_toggle"),
                                label = {
                                    Text(
                                        text = if (isPersian) "نمای لیست" else "List View",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VoidemPrimaryAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = VoidemPrimaryAccent
                                )
                            )
                            FilterChip(
                                selected = isKanbanView,
                                onClick = { isKanbanView = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("projects_view_kanban_toggle"),
                                label = {
                                    Text(
                                        text = if (isPersian) "تابلوی کانبان (۳ ستون)" else "Kanban Board (3 Cols)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VoidemWarning.copy(alpha = 0.22f),
                                    selectedLabelColor = VoidemWarning
                                )
                            )
                        }

                        if (completedCount > 0) {
                            OutlinedButton(
                                onClick = { viewModel.clearCompletedTasksInActiveProject() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("projects_clear_completed_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CleaningServices,
                                    contentDescription = if (isPersian) "پاک‌سازی وظایف انجام‌شده" else "Clear completed tasks",
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "پاک‌سازی $completedCount وظیفه انجام‌شده" else "Clear $completedCount Completed Tasks",
                                    color = VoidemSuccess,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }

            if (isKanbanView) {
                item(key = "project_kanban_board_item") {
                    ProjectKanbanBoardView(
                        tasks = filteredTasks,
                        isPersian = isPersian,
                        onMoveTaskStage = { taskId, stage ->
                            viewModel.moveTaskToKanbanStage(taskId, stage)
                        },
                        onEditTask = { task ->
                            editingTaskId = task.id
                            editTaskTitle = task.title
                            editTaskCategory = task.category
                            editTaskPriority = task.priority
                        },
                        onDeleteTask = { taskId ->
                            viewModel.deleteTaskFromActiveProject(taskId)
                        },
                        reminderTaskIds = reminderTaskIds,
                        isCompactDensity = displayDensityMode == DisplayDensityMode.COMPACT,
                        onToggleCompactDensity = { viewModel.toggleDisplayDensityMode() },
                        onOpenTaskReminder = { task -> reminderTargetTask = task },
                        onOpenTaskFocus = { task ->
                            viewModel.openFocusTimer(activeProject.id, task.id, task.title)
                        },
                        focusMinutesByTask = focusMinutesByTask
                    )
                }
            } else if (filteredTasks.isEmpty()) {
                item {
                    VoidemEmptyState(
                        icon = if (cleanTaskQuery.isNotEmpty()) Icons.Default.Search else Icons.Default.CheckCircle,
                        title = if (cleanTaskQuery.isNotEmpty()) {
                            if (isPersian) "وظیفه‌ای مطابق جستجو یافت نشد" else "No matching tasks found"
                        } else {
                            if (isPersian) "موردی در این بخش وجود ندارد" else "No tasks in this view"
                        },
                        subtitle = if (cleanTaskQuery.isNotEmpty()) {
                            if (isPersian) "عبارت جستجو را تغییر دهید یا فیلتر را روی «همه» قرار دهید." else "Try another keyword or reset the status filter to All."
                        } else {
                            if (isPersian) "همه کارهای این فیلتر انجام شده است" else "All tasks under this filter are complete"
                        },
                        actionButtonText = if (cleanTaskQuery.isNotEmpty() || taskFilter != "ALL" || priorityFilter != null) {
                            if (isPersian) "پاک‌سازی فیلترها" else "Reset filters"
                        } else null,
                        onActionClick = {
                            taskSearchQuery = ""
                            taskFilter = "ALL"
                            priorityFilter = null
                        }
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    val priorityColor = when (task.priority) {
                        TaskPriority.HIGH -> VoidemDanger
                        TaskPriority.MEDIUM -> VoidemWarning
                        TaskPriority.LOW -> VoidemNeonCyan
                    }

                    VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.isCompleted,
                                    onCheckedChange = { viewModel.toggleTaskCompletion(task.id) },
                                    colors = CheckboxDefaults.colors(checkedColor = VoidemSuccess)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = task.title,
                                        color = if (task.isCompleted) VoidemMutedText else VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = AppFontFamily,
                                        style = if (task.isCompleted) TextStyle(textDecoration = TextDecoration.LineThrough) else TextStyle()
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = task.category,
                                            color = VoidemSecondaryText,
                                            fontSize = 10.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                        VoidemBadge(
                                            text = task.priority.name,
                                            color = priorityColor
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingTaskId = task.id
                                        editTaskTitle = task.title
                                        editTaskCategory = task.category
                                        editTaskPriority = task.priority
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("edit_task_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = if (isPersian) "ویرایش وظیفه" else "Edit task",
                                        tint = VoidemPrimaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteTaskFromActiveProject(task.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_task_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = if (isPersian) "حذف کار" else "Delete Task",
                                        tint = VoidemMutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (sectionView == 0 || sectionView == 2) {
            item {
                var newThinkingObjective by remember { mutableStateOf("") }
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("background_thinking_panel")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoidemSectionHeader(
                            title = if (isPersian) "تفکر و پیشنهاد هوشمند در پس‌زمینه" else "Background Reasoning & Proposals",
                            icon = Icons.Default.Psychology,
                            badgeText = "${state.backgroundThinkingJobs.size} JOBS"
                        )
                        Text(
                            text = if (isPersian)
                                "دستیار ابتدا در پس‌زمینه موضوع را بررسی می‌کند و پیش از هرگونه تغییر، پیشنهاد خود را برای تایید شما آماده می‌سازد."
                            else
                                "The assistant analyzes topics in the background and prepares safe action proposals for your approval.",
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newThinkingObjective,
                                onValueChange = { newThinkingObjective = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("thinking_objective_input"),
                                placeholder = {
                                    Text(
                                        text = if (isPersian) "موضوعی که می‌خواهید بررسی و تحلیل شود..." else "Topic for background analysis...",
                                        fontSize = 12.sp,
                                        color = VoidemMutedText,
                                        fontFamily = AppFontFamily
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VoidemNeonCyan,
                                    unfocusedBorderColor = VoidemBorderSubtle
                                )
                            )
                            Button(
                                onClick = {
                                    viewModel.startBackgroundThinkingJob(newThinkingObjective)
                                    newThinkingObjective = ""
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("start_thinking_job_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemNeonCyan,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Text(
                                    text = if (isPersian) "تحلیل کن" else "Analyze",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }

                        livePipelineState.backgroundThinkingError?.let { errMsg ->
                            LiveErrorStrip(
                                message = errMsg,
                                testTag = "background_thinking_error_banner"
                            )
                        }

                        state.backgroundThinkingJobs.forEach { job ->
                            val stageColor = when (job.stage) {
                                BackgroundThinkingStage.THINKING_PREPARATION -> VoidemNeonCyan
                                BackgroundThinkingStage.PROPOSED_ACTIONS -> VoidemWarning
                                BackgroundThinkingStage.APPROVED_EXECUTION -> VoidemPrimaryAccent
                                BackgroundThinkingStage.COMPLETED_RESULTS -> VoidemSuccess
                                BackgroundThinkingStage.CANCELLED -> VoidemDanger
                            }
                            Surface(
                                color = VoidemSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, stageColor.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = job.objective,
                                            color = VoidemPrimaryText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily,
                                            modifier = Modifier.weight(1f)
                                        )
                                        VoidemBadge(
                                            text = if (isPersian) job.stage.titleFa else job.stage.titleEn,
                                            color = stageColor
                                        )
                                    }

                                    if (L.isAdvancedProMode) {
                                        Text(
                                            text = "${job.assignedSpecialist} • ${job.timestamp}",
                                            color = VoidemNeonCyan,
                                            fontSize = 10.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }

                                    Text(
                                        text = if (isPersian) job.reasoningTraceFa else job.reasoningTraceEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 12.sp,
                                        fontFamily = AppFontFamily
                                    )

                                    Surface(
                                        color = VoidemWarning.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isPersian) "پیشنهاد آماده تایید: ${job.proposedActionSummaryFa}" else "Proposed Action: ${job.proposedActionSummaryEn}",
                                            color = VoidemWarning,
                                            fontSize = 11.sp,
                                            fontFamily = AppFontFamily,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }

                                    if (job.stage == BackgroundThinkingStage.PROPOSED_ACTIONS) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { viewModel.approveBackgroundThinkingProposal(job.id) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("approve_thinking_${job.id}"),
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = VoidemSuccess,
                                                    contentColor = VoidemOnAccent
                                                )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = if (isPersian) "تایید" else "Approve",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isPersian) "تایید و اجرا" else "Approve & Run",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = AppFontFamily
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.cancelBackgroundThinkingJob(job.id) },
                                                modifier = Modifier.testTag("cancel_thinking_${job.id}"),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.6f))
                                            ) {
                                                Text(
                                                    text = if (isPersian) "لغو" else "Dismiss",
                                                    color = VoidemDanger,
                                                    fontSize = 12.sp,
                                                    fontFamily = AppFontFamily
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
