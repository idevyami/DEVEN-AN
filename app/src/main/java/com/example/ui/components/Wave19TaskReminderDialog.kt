package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.models.ProjectTask
import com.example.models.TaskReminderEntry
import com.example.models.TaskReminderRepeat
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.models.DevenDateFormats
import java.util.Date

private data class ReminderPreset(
    val id: String,
    val labelFa: String,
    val labelEn: String,
    val delayMinutes: Long,
    val repeat: TaskReminderRepeat
)

/**
 * Play-Policy-compliant smart task reminder dialog using standard WorkManager scheduling
 * with graceful Android 13+ POST_NOTIFICATIONS runtime permission handling.
 */
@Composable
fun Wave19TaskReminderDialog(
    task: ProjectTask,
    existingReminder: TaskReminderEntry?,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSchedule: (delayMinutes: Long, repeat: TaskReminderRepeat) -> Unit,
    onCancelReminder: () -> Unit
) {
    val context = LocalContext.current
    var pendingPreset by remember { mutableStateOf<ReminderPreset?>(null) }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val preset = pendingPreset
        pendingPreset = null
        if (granted && preset != null) {
            onSchedule(preset.delayMinutes, preset.repeat)
            onDismiss()
        } else if (preset != null) {
            permissionDeniedNote = true
            onSchedule(preset.delayMinutes, preset.repeat)
        }
    }

    val presets = remember {
        listOf(
            ReminderPreset("1h", "۱ ساعت دیگر", "In 1 hour", 60L, TaskReminderRepeat.NONE),
            ReminderPreset("4h", "۴ ساعت دیگر", "In 4 hours", 240L, TaskReminderRepeat.NONE),
            ReminderPreset("tomorrow", "فردا صبح (۱۴ ساعت دیگر)", "Tomorrow morning (+14h)", 840L, TaskReminderRepeat.NONE),
            ReminderPreset("daily", "یادآور روزانه", "Repeat daily (24h)", 1440L, TaskReminderRepeat.DAILY)
        )
    }

    fun triggerPreset(preset: ReminderPreset) {
        val needsPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPerm) {
            pendingPreset = preset
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onSchedule(preset.delayMinutes, preset.repeat)
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("wave19_task_reminder_dialog"),
            shape = RoundedCornerShape(24.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = VoidemPrimaryAccent
                        )
                        Text(
                            text = if (isPersian) "یادآور هوشمند وظیفه" else "Smart Task Reminder",
                            color = VoidemPrimaryText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_task_reminder_dialog")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = if (isPersian) "بستن" else "Close", tint = VoidemSecondaryText)
                    }
                }

                Text(
                    text = task.title,
                    color = VoidemPrimaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily
                )

                if (existingReminder != null) {
                    val formatted = remember(existingReminder.triggerAtMillis) {
                        DevenDateFormats.dateTimeMinute.formatMillis(existingReminder.triggerAtMillis)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "یادآور فعال: $formatted (${existingReminder.repeat.labelFa})"
                                } else {
                                    "Active: $formatted (${existingReminder.repeat.labelEn})"
                                },
                                color = VoidemWarning,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                            OutlinedButton(
                                onClick = {
                                    onCancelReminder()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("cancel_task_reminder_button"),
                                border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.65f))
                            ) {
                                Icon(Icons.Outlined.NotificationsOff, contentDescription = null, tint = VoidemDanger, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "لغو یادآور فعال" else "Cancel Active Reminder",
                                    color = VoidemDanger,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                if (permissionDeniedNote) {
                    Text(
                        text = if (isPersian) {
                            "اجازه اعلان صادر نشد؛ زمان‌بندی در پس‌زمینه ذخیره شد."
                        } else {
                            "Notification permission denied; schedule saved in WorkManager."
                        },
                        color = VoidemWarning,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }

                presets.forEach { preset ->
                    Button(
                        onClick = { triggerPreset(preset) },
                        colors = ButtonDefaults.buttonColors(containerColor = VoidemSurfaceElevated),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reminder_preset_${preset.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isPersian) preset.labelFa else preset.labelEn,
                            color = VoidemPrimaryText,
                            fontSize = 12.5.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}
