package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AiSprintPlannerUiState
import com.example.models.ProjectStarterTemplate
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.Wave17Catalog
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * 1-Tap Project Starter Templates strip allowing instant workspace creation with pre-built Kanban tasks.
 */
@Composable
fun ProjectStarterTemplatesStrip(
    isPersian: Boolean,
    onCreateFromTemplate: (ProjectStarterTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.RocketLaunch,
                contentDescription = if (isPersian) "قالب‌های آماده پروژه" else "Project starter templates",
                tint = VoidemSecondaryAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isPersian) "قالب‌های آماده پروژه (ساخت با ۱ کلیک):" else "1-Tap Project Starter Templates:",
                color = VoidemSecondaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("project_starter_templates_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(Wave17Catalog.projectStarterTemplates, key = { it.id }) { template ->
                Surface(
                    modifier = Modifier
                        .widthIn(min = 200.dp, max = 240.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onCreateFromTemplate(template) }
                        .testTag("project_template_chip_${template.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurface,
                    border = BorderStroke(0.75.dp, VoidemSecondaryAccent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VoidemBadge(text = template.badge, color = VoidemSecondaryAccent)
                            Text(
                                text = if (isPersian) "${template.tasks.size} وظیفه" else "${template.tasks.size} tasks",
                                color = VoidemPrimaryAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily
                            )
                        }
                        Text(
                            text = if (isPersian) template.nameFa else template.nameEn,
                            color = VoidemPrimaryText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPersian) template.descriptionFa else template.descriptionEn,
                            color = VoidemMutedText,
                            fontSize = 10.5.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Live Gemini 4 AI Sprint Planner Card for generating Kanban-staged tasks from a sprint goal
 * and applying them cleanly onto the active project's board.
 */
@Composable
fun Wave17AiSprintPlannerCard(
    plannerState: AiSprintPlannerUiState,
    activeProjectName: String,
    isPersian: Boolean,
    onGoalChange: (String) -> Unit,
    onGeneratePlan: () -> Unit,
    onApplyTasksToKanban: () -> Unit,
    onClearDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    VoidemPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_sprint_planner_card"),
        accentColor = VoidemNeonCyan
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = if (isPersian) "برنامه‌ریز هوشمند اسپرینت" else "AI Sprint Planner",
                        tint = VoidemNeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (isPersian) "برنامه‌ریز هوشمند اسپرینت روی کانبان" else "AI Kanban Sprint Planner",
                            color = VoidemPrimaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "پروژه هدف: $activeProjectName"
                            } else {
                                "Target project: $activeProjectName"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 10.5.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VoidemBadge(text = "GEMINI 4", color = VoidemNeonCyan)
                    if (plannerState.plannedTasks.isNotEmpty() || plannerState.errorMessage != null) {
                        IconButton(
                            onClick = onClearDraft,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("clear_sprint_plan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isPersian) "پاک کردن پیش‌نویس اسپرینت" else "Clear sprint draft",
                                tint = VoidemSecondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = plannerState.goalInput,
                onValueChange = onGoalChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sprint_goal_input"),
                placeholder = {
                    Text(
                        text = if (isPersian) {
                            "هدف اسپرینت این هفته را بنویسید (مثلاً: تکمیل صفحه پروفایل و بهینه‌سازی کش)..."
                        } else {
                            "Describe this sprint goal (e.g., Ship offline sync & reduce startup latency)..."
                        },
                        fontSize = 11.5.sp,
                        color = VoidemMutedText,
                        fontFamily = AppFontFamily
                    )
                },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp)
            )

            Button(
                onClick = onGeneratePlan,
                enabled = !plannerState.isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("generate_sprint_plan_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidemNeonCyan,
                    contentColor = VoidemOnAccent
                )
            ) {
                if (plannerState.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = VoidemOnAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPersian) "در حال طراحی اسپرینت با Gemini 4..." else "Planning Sprint with Gemini 4...",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "طراحی هوشمند وظایف اسپرینت" else "Generate Smart Sprint Plan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            plannerState.errorMessage?.let { err ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sprint_planner_error_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemDanger.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = err,
                            color = VoidemDanger,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                        OutlinedButton(
                            onClick = onGeneratePlan,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sprint_planner_retry_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemDanger)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = if (isPersian) "تلاش مجدد" else "Retry",
                                tint = VoidemDanger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "تلاش مجدد" else "Retry",
                                color = VoidemDanger,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            if (plannerState.plannedTasks.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sprint_plan_preview_section"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(0.75.dp, VoidemBorderSubtle)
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
                                text = if (isPersian) "پیش‌نمایش اسپرینت پیشنهادی" else "Planned Sprint Preview",
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            if (plannerState.modelUsed.isNotBlank()) {
                                VoidemBadge(
                                    text = "${plannerState.modelUsed} • ${plannerState.latencyMs}ms",
                                    color = VoidemPrimaryAccent
                                )
                            }
                        }

                        if (plannerState.sprintSummary.isNotBlank()) {
                            Text(
                                text = plannerState.sprintSummary,
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily,
                                lineHeight = 16.sp
                            )
                        }

                        plannerState.plannedTasks.forEach { task ->
                            val priorityColor = when (task.priority) {
                                TaskPriority.HIGH -> VoidemDanger
                                TaskPriority.MEDIUM -> VoidemWarning
                                TaskPriority.LOW -> VoidemSuccess
                            }
                            val stageLabel = when (task.kanbanStage) {
                                TaskKanbanStage.TODO -> if (isPersian) "صف انجام" else "TO DO"
                                TaskKanbanStage.IN_PROGRESS -> if (isPersian) "در حال انجام" else "IN PROGRESS"
                                TaskKanbanStage.DONE -> if (isPersian) "انجام شده" else "DONE"
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemSurface,
                                border = BorderStroke(0.5.dp, VoidemBorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = task.title,
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        VoidemBadge(text = task.category, color = VoidemPrimaryAccent)
                                        VoidemBadge(text = task.priority.name, color = priorityColor)
                                        VoidemBadge(text = stageLabel, color = VoidemNeonCyan)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Button(
                            onClick = onApplyTasksToKanban,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("apply_sprint_tasks_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddTask,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) {
                                    "اعمال ${plannerState.plannedTasks.size} وظیفه روی بورد کانبان"
                                } else {
                                    "Apply ${plannerState.plannedTasks.size} Tasks to Kanban Board"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}
