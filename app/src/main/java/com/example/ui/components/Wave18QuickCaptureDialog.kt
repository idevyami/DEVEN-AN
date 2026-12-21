package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.QuickCaptureMode
import com.example.models.TaskPriority
import com.example.models.WorkspaceProject
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSurface

/**
 * Lightweight Quick Capture Dialog launched directly from the Android Home Screen Widget
 * or Launcher App Shortcuts (`+ Note` / `+ Task`).
 */
@Composable
fun Wave18QuickCaptureDialog(
    initialMode: QuickCaptureMode,
    projects: List<WorkspaceProject>,
    activeProjectId: String?,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSaveNote: (title: String, body: String) -> Unit,
    onSaveTask: (projectId: String?, title: String, priority: TaskPriority) -> Unit
) {
    var mode by remember(initialMode) {
        mutableStateOf(if (initialMode == QuickCaptureMode.NONE) QuickCaptureMode.NOTE else initialMode)
    }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var selectedProjectId by remember(activeProjectId, projects) {
        mutableStateOf(activeProjectId ?: projects.firstOrNull()?.id)
    }
    var selectedPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(22.dp))
                .testTag("wave18_quick_capture_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = VoidemSurface,
            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (mode == QuickCaptureMode.NOTE) {
                            if (isPersian) "ثبت سریع یادداشت" else "Quick Capture Note"
                        } else {
                            if (isPersian) "ثبت سریع تسک" else "Quick Capture Task"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_quick_capture_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (isPersian) "بستن" else "Close",
                            tint = VoidemSecondaryText
                        )
                    }
                }

                // Mode switcher
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == QuickCaptureMode.NOTE,
                        onClick = { mode = QuickCaptureMode.NOTE },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_capture_mode_note"),
                        label = { Text(if (isPersian) "یادداشت خزانه" else "Vault Note", fontFamily = AppFontFamily) }
                    )
                    FilterChip(
                        selected = mode == QuickCaptureMode.TASK,
                        onClick = { mode = QuickCaptureMode.TASK },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_capture_mode_task"),
                        label = { Text(if (isPersian) "تسک پروژه" else "Project Task", fontFamily = AppFontFamily) }
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_capture_title_input"),
                    singleLine = true,
                    label = {
                        Text(
                            if (mode == QuickCaptureMode.NOTE) {
                                if (isPersian) "عنوان یادداشت" else "Note title"
                            } else {
                                if (isPersian) "عنوان تسک" else "Task title"
                            },
                            fontFamily = AppFontFamily
                        )
                    },
                    shape = RoundedCornerShape(12.dp)
                )

                if (mode == QuickCaptureMode.NOTE) {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_capture_body_input"),
                        minLines = 3,
                        maxLines = 6,
                        label = { Text(if (isPersian) "متن مارک‌داون" else "Markdown body", fontFamily = AppFontFamily) },
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    if (projects.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(projects, key = { it.id }) { proj ->
                                FilterChip(
                                    selected = proj.id == selectedProjectId,
                                    onClick = { selectedProjectId = proj.id },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    label = { Text(proj.name.take(18), fontSize = 11.5.sp, fontFamily = AppFontFamily) }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskPriority.entries.forEach { prio ->
                            FilterChip(
                                selected = selectedPriority == prio,
                                onClick = { selectedPriority = prio },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_capture_priority_${prio.name.lowercase()}"),
                                label = { Text(prio.name, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        if (mode == QuickCaptureMode.NOTE) {
                            onSaveNote(title, body)
                        } else {
                            onSaveTask(selectedProjectId, title, selectedPriority)
                        }
                    },
                    enabled = if (mode == QuickCaptureMode.NOTE) title.isNotBlank() || body.isNotBlank() else title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VoidemPrimaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("quick_capture_save_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (mode == QuickCaptureMode.NOTE) {
                            if (isPersian) "ذخیره در خزانه" else "Save to Vault"
                        } else {
                            if (isPersian) "افزودن به پروژه" else "Add to Project"
                        },
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }
    }
}
