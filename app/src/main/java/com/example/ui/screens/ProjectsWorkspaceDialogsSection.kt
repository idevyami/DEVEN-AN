package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.WorkspaceProject
import com.example.models.TaskPriority
import com.example.ui.theme.AppFontFamily

/**
 * Extracted edit/delete dialogs for ProjectsWorkspaceScreen, strictly styled with
 * Material 3 colorScheme tokens to keep screen files modular and maintainable.
 */
@Composable
internal fun EditProjectTaskDialog(
    isPersian: Boolean,
    title: String,
    category: String,
    priority: TaskPriority,
    onTitleChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPriorityChange: (TaskPriority) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        title = {
            Text(
                text = if (isPersian) "ویرایش وظیفه" else "Edit Task",
                color = cs.onSurface,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_task_title_input"),
                    label = {
                        Text(
                            text = if (isPersian) "عنوان وظیفه" else "Task Title",
                            fontFamily = AppFontFamily
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = onCategoryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_task_category_input"),
                    label = {
                        Text(
                            text = if (isPersian) "دسته‌بندی (مثلاً ARCH / UI / SEC)" else "Category (e.g. ARCH / UI / SEC)",
                            fontFamily = AppFontFamily
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Text(
                    text = if (isPersian) "اولویت وظیفه:" else "Priority:",
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskPriority.entries.forEach { prio ->
                        val prioContainer = when (prio) {
                            TaskPriority.HIGH -> cs.errorContainer
                            TaskPriority.MEDIUM -> cs.tertiaryContainer
                            TaskPriority.LOW -> cs.secondaryContainer
                        }
                        val prioLabelColor = when (prio) {
                            TaskPriority.HIGH -> cs.onErrorContainer
                            TaskPriority.MEDIUM -> cs.onTertiaryContainer
                            TaskPriority.LOW -> cs.onSecondaryContainer
                        }
                        val prioLabel = if (isPersian) {
                            when (prio) {
                                TaskPriority.HIGH -> "فوری"
                                TaskPriority.MEDIUM -> "متوسط"
                                TaskPriority.LOW -> "کم"
                            }
                        } else prio.name
                        FilterChip(
                            selected = priority == prio,
                            onClick = { onPriorityChange(prio) },
                            modifier = Modifier.testTag("edit_task_prio_${prio.name.lowercase()}"),
                            label = { Text(prioLabel, style = MaterialTheme.typography.labelSmall, fontFamily = AppFontFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = prioContainer,
                                selectedLabelColor = prioLabelColor
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("edit_task_save_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                )
            ) {
                Text(if (isPersian) "ذخیره تغییرات" else "Save Changes", fontFamily = AppFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPersian) "انصراف" else "Cancel", color = cs.onSurfaceVariant, fontFamily = AppFontFamily)
            }
        }
    )
}

@Composable
internal fun EditProjectWorkspaceDialog(
    isPersian: Boolean,
    name: String,
    description: String,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        title = {
            Text(
                text = if (isPersian) "ویرایش مشخصات پروژه" else "Edit Project Workspace",
                color = cs.onSurface,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_project_name_input"),
                    label = { Text(if (isPersian) "نام پروژه" else "Project Name", fontFamily = AppFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = onDescriptionChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_project_desc_input"),
                    label = { Text(if (isPersian) "توضیحات پروژه" else "Description", fontFamily = AppFontFamily) },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("edit_project_save_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                )
            ) {
                Text(if (isPersian) "ذخیره تغییرات" else "Save", fontFamily = AppFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPersian) "انصراف" else "Cancel", color = cs.onSurfaceVariant, fontFamily = AppFontFamily)
            }
        }
    )
}

@Composable
internal fun DeleteProjectConfirmDialog(
    project: WorkspaceProject,
    isPersian: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        title = {
            Text(
                text = if (isPersian) "حذف پروژه" else "Delete Project",
                color = cs.error,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )
        },
        text = {
            Text(
                text = if (isPersian) {
                    "آیا از حذف پروژه «${project.name}» و ${project.tasks.size} وظیفه آن مطمئن هستید؟"
                } else {
                    "Delete project '${project.name}' along with its ${project.tasks.size} tasks?"
                },
                color = cs.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = AppFontFamily
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_delete_project_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.error,
                    contentColor = cs.onError
                )
            ) {
                Text(if (isPersian) "بله، حذف شود" else "Delete", fontFamily = AppFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPersian) "انصراف" else "Cancel", color = cs.onSurfaceVariant, fontFamily = AppFontFamily)
            }
        }
    )
}
