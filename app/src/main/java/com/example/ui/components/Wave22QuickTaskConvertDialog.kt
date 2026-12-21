package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.QuickTaskConversionRequest
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.WorkspaceProject
import com.example.ui.theme.AppFontFamily

/**
 * Wave 22 shared one-tap converter modal turning any Chat message, Vault note,
 * or Global Search hit into a scheduled Task + optional Reminder.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Wave22QuickTaskConvertDialog(
    request: QuickTaskConversionRequest,
    projects: List<WorkspaceProject>,
    activeProjectId: String,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        projectId: String,
        priority: TaskPriority,
        stage: TaskKanbanStage,
        reminderDelayMinutes: Long?
    ) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var title by remember(request) { mutableStateOf(request.initialTitle) }
    var selectedProjectId by remember(request, activeProjectId) {
        mutableStateOf(
            if (projects.any { it.id == activeProjectId }) activeProjectId
            else projects.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedPriority by remember(request) { mutableStateOf(TaskPriority.MEDIUM) }
    var selectedStage by remember(request) { mutableStateOf(TaskKanbanStage.TODO) }
    var selectedReminderMins by remember(request) { mutableStateOf<Long?>(null) }

    val reminderOptions = remember(isPersian) {
        listOf(
            null to (if (isPersian) "بدون یادآور" else "None"),
            15L to (if (isPersian) "۱۵ دقیقه" else "15m"),
            30L to (if (isPersian) "۳۰ دقیقه" else "30m"),
            60L to (if (isPersian) "۱ ساعت" else "1h"),
            1440L to (if (isPersian) "فردا" else "Tomorrow")
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceContainerHigh,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 700.dp)
                .testTag("wave22_quick_convert_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddTask,
                        contentDescription = if (isPersian) "تبدیل به تسک" else "Convert to task",
                        tint = colors.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "تبدیل سریع به تسک و یادآور" else "Convert to Task & Reminder",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (isPersian) {
                                "مبدا: ${request.sourceType.labelFa}"
                            } else {
                                "Source: ${request.sourceType.labelEn}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = AppFontFamily,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                if (request.sourceExcerpt.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = request.sourceExcerpt,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = AppFontFamily,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            text = if (isPersian) "عنوان تسک" else "Task title",
                            fontFamily = AppFontFamily
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wave22_quick_convert_title_input")
                )

                // Target Project selector
                if (projects.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isPersian) "پروژه مقصد" else "Target Project",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            projects.forEach { proj ->
                                FilterChip(
                                    selected = selectedProjectId == proj.id,
                                    onClick = { selectedProjectId = proj.id },
                                    label = {
                                        Text(
                                            text = proj.name,
                                            fontFamily = AppFontFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                // Priority selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isPersian) "اولویت" else "Priority",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        color = colors.onSurface
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TaskPriority.entries.forEach { pri ->
                            val label = when (pri) {
                                TaskPriority.HIGH -> if (isPersian) "بالا" else "High"
                                TaskPriority.MEDIUM -> if (isPersian) "متوسط" else "Medium"
                                TaskPriority.LOW -> if (isPersian) "پایین" else "Low"
                            }
                            FilterChip(
                                selected = selectedPriority == pri,
                                onClick = { selectedPriority = pri },
                                label = { Text(label, fontFamily = AppFontFamily) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("wave22_quick_convert_priority_${pri.name.lowercase()}")
                            )
                        }
                    }
                }

                // Stage selector (TODO vs IN_PROGRESS)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TaskKanbanStage.TODO to (if (isPersian) "در صف انجام" else "To Do"),
                        TaskKanbanStage.IN_PROGRESS to (if (isPersian) "در حال انجام" else "In Progress")
                    ).forEach { (stage, label) ->
                        FilterChip(
                            selected = selectedStage == stage,
                            onClick = { selectedStage = stage },
                            label = { Text(label, fontFamily = AppFontFamily) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // Reminder delay chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = if (isPersian) "زمان یادآور" else "Reminder delay",
                            tint = colors.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPersian) "یادآور خودکار (اختیاری)" else "Optional Reminder",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        reminderOptions.forEach { (mins, label) ->
                            FilterChip(
                                selected = selectedReminderMins == mins,
                                onClick = { selectedReminderMins = mins },
                                label = { Text(label, fontFamily = AppFontFamily) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("wave22_quick_convert_reminder_${mins ?: "none"}")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wave22_quick_convert_cancel_btn")
                    ) {
                        Text(
                            text = if (isPersian) "انصراف" else "Cancel",
                            fontFamily = AppFontFamily
                        )
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onConfirm(
                                    title.trim(),
                                    selectedProjectId,
                                    selectedPriority,
                                    selectedStage,
                                    selectedReminderMins
                                )
                            }
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("wave22_quick_convert_submit_btn")
                    ) {
                        Text(
                            text = if (isPersian) "ثبت تسک" else "Create Task",
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}
