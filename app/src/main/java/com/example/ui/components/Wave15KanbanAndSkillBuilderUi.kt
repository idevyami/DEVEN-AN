package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DensitySmall
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.ProjectTask
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.TextToSkillBuilderState
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemWarning

/**
 * Horizontal 3-column Kanban Board (TODO / IN_PROGRESS / DONE) with 1-tap stage moves.
 */
@Composable
fun ProjectKanbanBoardView(
    tasks: List<ProjectTask>,
    isPersian: Boolean,
    onMoveTaskStage: (String, TaskKanbanStage) -> Unit,
    onEditTask: (ProjectTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    modifier: Modifier = Modifier,
    reminderTaskIds: Set<String> = emptySet(),
    isCompactDensity: Boolean = false,
    onToggleCompactDensity: (() -> Unit)? = null,
    onOpenTaskReminder: ((ProjectTask) -> Unit)? = null,
    onOpenTaskFocus: ((ProjectTask) -> Unit)? = null,
    focusMinutesByTask: Map<String, Int> = emptyMap()
) {
    val cs = MaterialTheme.colorScheme
    val columns = listOf(
        Triple(TaskKanbanStage.TODO, VoidemPrimaryAccent, "kanban_col_todo"),
        Triple(TaskKanbanStage.IN_PROGRESS, VoidemWarning, "kanban_col_in_progress"),
        Triple(TaskKanbanStage.DONE, VoidemSuccess, "kanban_col_done")
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("project_kanban_board"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onToggleCompactDensity != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilterChip(
                    selected = isCompactDensity,
                    onClick = onToggleCompactDensity,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("kanban_compact_density_chip"),
                    leadingIcon = {
                        Icon(Icons.Outlined.DensitySmall, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = if (isPersian) "نمای فشرده" else "Compact View",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWideTablet = maxWidth >= 600.dp
            val spacing = if (isCompactDensity) 8.dp else 12.dp
            val rowModifier = if (isWideTablet) {
                Modifier
                    .fillMaxWidth()
                    .testTag("kanban_multi_column_tablet")
            } else {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            }

            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                columns.forEach { (stage, accent, colTag) ->
                    val stageTasks = tasks.filter { it.kanbanStage == stage }
                    val colModifier = if (isWideTablet) {
                        Modifier
                            .weight(1f)
                            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                            .testTag(colTag)
                    } else {
                        Modifier
                            .width(268.dp)
                            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                            .testTag(colTag)
                    }
                    Surface(
                        modifier = colModifier,
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(if (isCompactDensity) 8.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isCompactDensity) 6.dp else 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) stage.titleFa else stage.titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${stageTasks.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (stageTasks.isEmpty()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = cs.surfaceVariant.copy(alpha = 0.35f)
                                ) {
                                    Text(
                                        text = if (isPersian) "کاری در این ستون نیست" else "No tasks in this column",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                stageTasks.forEach { task ->
                                    KanbanTaskCard(
                                        task = task,
                                        isPersian = isPersian,
                                        accent = accent,
                                        isCompactDensity = isCompactDensity,
                                        hasReminder = task.id in reminderTaskIds,
                                        onMoveStage = { target -> onMoveTaskStage(task.id, target) },
                                        onEdit = { onEditTask(task) },
                                        onDelete = { onDeleteTask(task.id) },
                                        onOpenReminder = onOpenTaskReminder?.let { cb -> { cb(task) } },
                                        onOpenFocus = onOpenTaskFocus?.let { cb -> { cb(task) } },
                                        loggedFocusMinutes = focusMinutesByTask[task.id] ?: 0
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

@Composable
private fun KanbanTaskCard(
    task: ProjectTask,
    isPersian: Boolean,
    accent: Color,
    isCompactDensity: Boolean,
    hasReminder: Boolean,
    onMoveStage: (TaskKanbanStage) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenReminder: (() -> Unit)?,
    onOpenFocus: (() -> Unit)? = null,
    loggedFocusMinutes: Int = 0
) {
    val cs = MaterialTheme.colorScheme
    val prioColor = when (task.priority) {
        TaskPriority.HIGH -> VoidemDanger
        TaskPriority.MEDIUM -> VoidemWarning
        TaskPriority.LOW -> VoidemSuccess
    }
    val prevStage = when (task.kanbanStage) {
        TaskKanbanStage.TODO -> null
        TaskKanbanStage.IN_PROGRESS -> TaskKanbanStage.TODO
        TaskKanbanStage.DONE -> TaskKanbanStage.IN_PROGRESS
    }
    val nextStage = when (task.kanbanStage) {
        TaskKanbanStage.TODO -> TaskKanbanStage.IN_PROGRESS
        TaskKanbanStage.IN_PROGRESS -> TaskKanbanStage.DONE
        TaskKanbanStage.DONE -> null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kanban_task_card_${task.id}"),
        shape = RoundedCornerShape(12.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(if (isCompactDensity) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactDensity) 4.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = prioColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${task.category} • ${task.priority.name}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = prioColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenFocus != null) {
                        IconButton(
                            onClick = onOpenFocus,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("kanban_task_focus_${task.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = if (isPersian) "تایمر تمرکز" else "Focus timer",
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (onOpenReminder != null) {
                        IconButton(
                            onClick = onOpenReminder,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("kanban_task_reminder_${task.id}")
                        ) {
                            Icon(
                                imageVector = if (hasReminder) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                                contentDescription = if (isPersian) "یادآور وظیفه" else "Task reminder",
                                tint = if (hasReminder) VoidemWarning else cs.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = if (isPersian) "ویرایش وظیفه" else "Edit task",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = if (isPersian) "حذف وظیفه" else "Delete task",
                            tint = VoidemDanger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (loggedFocusMinutes > 0) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = cs.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.testTag("kanban_task_focus_badge_${task.id}")
                ) {
                    Text(
                        text = if (isPersian) "⏱ $loggedFocusMinutes دقیقه تمرکز" else "⏱ ${loggedFocusMinutes}m focused",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (prevStage != null) {
                    OutlinedButton(
                        onClick = { onMoveStage(prevStage) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("kanban_move_prev_${task.id}"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPersian) prevStage.titleFa else prevStage.badge,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (nextStage != null) {
                    Button(
                        onClick = { onMoveStage(nextStage) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("kanban_move_next_${task.id}"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isPersian) nextStage.titleFa else nextStage.badge,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Persian / English Natural-Language Text-to-Skill AI Builder card powered by Gemini 4 Structured JSON.
 */
@Composable
fun Wave15TextToSkillAiBuilderCard(
    builderState: TextToSkillBuilderState,
    isPersian: Boolean,
    onPromptChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onSaveOnly: () -> Unit,
    onSaveAndRun: () -> Unit,
    onClearDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val samplePrompts = if (isPersian) {
        listOf(
            "هر روز صبح پیام‌های جدید را خلاصه کن، کارهای فوری را جدا کن و در خزانه Obsidian ذخیره کن",
            "کد پیوست‌شده را از نظر امنیت بررسی کن، پرامپت اصلاحی بساز و گزارش را در خزانه ثبت کن"
        )
    } else {
        listOf(
            "Summarize active project blockers with Gemini 4 and archive a daily digest note in Obsidian",
            "Audit repository code for security issues, compile a fix prompt, and save findings to Vault"
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wave15_text_to_skill_card"),
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = VoidemPrimaryAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "ساخت خودکار مهارت از روی توضیح فارسی با Gemini 4" else "AI Text-to-Skill Builder (Gemini 4)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Text(
                        text = if (isPersian) {
                            "به زبان ساده بگویید مهارت چه کاری انجام دهد تا مراحل و پارامترهای اجرایی خودکار ساخته شود."
                        } else {
                            "Describe any automation workflow in plain language to compile executable steps & parameters."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = builderState.promptText,
                onValueChange = onPromptChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_to_skill_prompt_input"),
                minLines = 2,
                maxLines = 4,
                label = {
                    Text(
                        if (isPersian) "توضیح مهارت به فارسی یا انگلیسی..."
                        else "Describe your skill workflow..."
                    )
                },
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                samplePrompts.forEachIndexed { idx, sample ->
                    Surface(
                        onClick = { onPromptChange(sample) },
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("text_to_skill_sample_$idx")
                    ) {
                        Text(
                            text = sample.take(48) + "…",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onGenerate,
                enabled = !builderState.isGenerating && builderState.promptText.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = VoidemPrimaryAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("text_to_skill_generate_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (builderState.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = cs.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPersian) "در حال کامپایل مهارت با Gemini 4..." else "Compiling Skill with Gemini 4...")
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPersian) "تولید هوشمند مهارت" else "Build Executable Skill")
                }
            }

            if (!builderState.errorMessage.isNullOrBlank()) {
                Text(
                    text = builderState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = VoidemDanger
                )
            }

            if (builderState.lastSavedTitle.isNotBlank() && builderState.generatedSkill == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = VoidemSuccess, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isPersian) "مهارت «${builderState.lastSavedTitle}» ذخیره شد." else "Saved '${builderState.lastSavedTitle}' to library.",
                        style = MaterialTheme.typography.labelMedium,
                        color = VoidemSuccess
                    )
                }
            }

            val draft = builderState.generatedSkill
            if (draft != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_to_skill_preview_card"),
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) draft.titleFa else draft.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VoidemSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${draft.category.badge} • ${draft.steps.size} steps",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = VoidemSecondaryAccent
                            )
                        }
                        Text(
                            text = if (isPersian) draft.descriptionFa else draft.descriptionEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        draft.steps.forEach { step ->
                            Text(
                                text = "${step.orderIndex}. [${step.actionType.badge}] ${if (isPersian) step.titleFa else step.titleEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurface
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSaveOnly,
                                colors = ButtonDefaults.buttonColors(containerColor = VoidemSuccess),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("text_to_skill_save_button")
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPersian) "ذخیره مهارت" else "Save Skill", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = onSaveAndRun,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("text_to_skill_save_run_button")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPersian) "ذخیره و اجرا" else "Save & Run", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        OutlinedButton(
                            onClick = onClearDraft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Text(if (isPersian) "پاک کردن پیش‌نمایش" else "Discard Preview", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
