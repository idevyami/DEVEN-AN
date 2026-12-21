package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.CompletedFocusRecord
import com.example.models.FocusSessionMode
import com.example.models.FocusSessionState
import com.example.models.FocusTelemetryCalculator
import com.example.models.FocusTimerCodec
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Wave20FocusTimerDialog(
    session: FocusSessionState,
    completedHistory: List<CompletedFocusRecord>,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onSelectPreset: (minutes: Int, mode: FocusSessionMode) -> Unit,
    onToggleCompletionAlert: (Boolean) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onCompleteNow: () -> Unit,
    onChangeDailyGoal: (Int) -> Unit = {},
    onToggleAutoCycle: (Boolean) -> Unit = {},
    onConfirmPendingCycle: () -> Unit = {},
    onDismissPendingCycle: () -> Unit = {}
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.isRunning, session.isPaused, session.targetEndTimeMillis) {
        nowMillis = System.currentTimeMillis()
        while (session.isRunning && !session.isPaused) {
            delay(500L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val remainingMs = session.computeRemainingMillis(nowMillis)
    val progress = session.progressFraction(nowMillis)
    val totalFocusMins = remember(completedHistory) {
        FocusTelemetryCalculator.totalFocusMinutes(completedHistory)
    }
    val dailyGoalFraction = remember(totalFocusMins, session.dailyGoalMinutes) {
        FocusTelemetryCalculator.goalProgressFraction(totalFocusMins, session.dailyGoalMinutes)
    }

    val dir = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val ringColor = if (session.mode == FocusSessionMode.FOCUS) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.tertiary
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides dir) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .widthIn(max = 460.dp)
                    .heightIn(max = 760.dp)
                    .testTag("wave20_focus_timer_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = if (isPersian) "تایمر تمرکز" else "Focus Timer",
                                tint = ringColor
                            )
                            Column {
                                Text(
                                    text = if (isPersian) "حالت تمرکز و پومودورو" else "Focus Mode & Pomodoro",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = session.taskTitle.ifBlank {
                                        if (isPersian) "جلسه تمرکز آزاد" else "General Focus Session"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("focus_timer_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isPersian) "بستن" else "Close"
                            )
                        }
                    }

                    // Circular progress gauge
                    Box(
                        modifier = Modifier.size(188.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(188.dp)) {
                            val strokePx = 12.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = (360f * progress).coerceIn(2f, 360f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isPersian) session.mode.labelFa else session.mode.labelEn,
                                style = MaterialTheme.typography.labelLarge,
                                color = ringColor,
                                fontWeight = FontWeight.SemiBold
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = FocusTimerCodec.formatMmSs(remainingMs),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.testTag("focus_timer_countdown_text")
                                )
                            }
                            Text(
                                text = if (isPersian) "${session.durationMinutes} دقیقه" else "${session.durationMinutes} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Duration presets
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val presets = listOf(
                            Triple(25, FocusSessionMode.FOCUS, "25m"),
                            Triple(50, FocusSessionMode.FOCUS, "50m"),
                            Triple(15, FocusSessionMode.FOCUS, "15m"),
                            Triple(5, FocusSessionMode.BREAK, if (isPersian) "۵ استراحت" else "5m Break"),
                            Triple(10, FocusSessionMode.BREAK, if (isPersian) "۱۰ استراحت" else "10m Break")
                        )
                        presets.forEach { (mins, mode, label) ->
                            val selected = session.durationMinutes == mins && session.mode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPreset(mins, mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("focus_preset_${mode.name.lowercase()}_$mins")
                            )
                        }
                    }

                    // Completion alert switch
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = if (isPersian) "اعلان پایان" else "Completion alert",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isPersian) "هشدار پایان با WorkManager" else "Completion alert (WorkManager)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Switch(
                                checked = session.scheduleCompletionAlert,
                                onCheckedChange = onToggleCompletionAlert,
                                modifier = Modifier.testTag("focus_alert_switch")
                            )
                        }
                    }

                    // Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReset,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("focus_reset_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = if (isPersian) "بازنشانی" else "Reset"
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(if (isPersian) "بازنشانی" else "Reset")
                        }
                        Button(
                            onClick = { if (session.isRunning && !session.isPaused) onPause() else onStartOrResume() },
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("focus_start_pause_btn")
                        ) {
                            val active = session.isRunning && !session.isPaused
                            Icon(
                                imageVector = if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (active) "Pause" else "Start"
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(
                                text = when {
                                    active && isPersian -> "توقف موقت"
                                    active -> "Pause"
                                    session.isPaused && isPersian -> "ادامه"
                                    session.isPaused -> "Resume"
                                    isPersian -> "شروع تمرکز"
                                    else -> "Start Focus"
                                }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onCompleteNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("focus_complete_now_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = if (isPersian) "ثبت پایان جلسه" else "Complete session"
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(if (isPersian) "ثبت تکمیل جلسه همین الان" else "Log Session Complete Now")
                    }

                    // Auto-cycle Focus <-> Break toggle
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isPersian) "پیشنهاد خودکار استراحت / تمرکز بعدی" else "Auto-suggest next Focus / Break cycle",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = session.autoCycleEnabled,
                                onCheckedChange = onToggleAutoCycle,
                                modifier = Modifier.testTag("focus_autocycle_switch")
                            )
                        }
                    }

                    // Manual-confirmation transition banner
                    session.pendingNextMode?.let { nextMode ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("focus_pending_cycle_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "شروع ${nextMode.labelFa} (${session.pendingNextDurationMinutes} د)؟"
                                    } else {
                                        "Start ${nextMode.labelEn} (${session.pendingNextDurationMinutes}m)?"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = onDismissPendingCycle,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("focus_dismiss_cycle_btn")
                                ) {
                                    Text(if (isPersian) "رد" else "Skip")
                                }
                                Button(
                                    onClick = onConfirmPendingCycle,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("focus_confirm_cycle_btn")
                                ) {
                                    Text(if (isPersian) "شروع" else "Start")
                                }
                            }
                        }
                    }

                    // Daily goal ring + completed summary strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("focus_daily_goal_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val goalTrack = MaterialTheme.colorScheme.surfaceContainerHighest
                                    val goalFill = MaterialTheme.colorScheme.secondary
                                    Canvas(modifier = Modifier.size(44.dp)) {
                                        val s = 5.dp.toPx()
                                        val inset = s / 2f
                                        val sz = Size(size.width - s, size.height - s)
                                        drawArc(goalTrack, -90f, 360f, false, Offset(inset, inset), sz, style = Stroke(s, cap = StrokeCap.Round))
                                        drawArc(goalFill, -90f, (360f * dailyGoalFraction).coerceAtLeast(4f), false, Offset(inset, inset), sz, style = Stroke(s, cap = StrokeCap.Round))
                                    }
                                    Text(
                                        text = "${(dailyGoalFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) {
                                            "هدف روزانه: $totalFocusMins / ${session.dailyGoalMinutes} دقیقه"
                                        } else {
                                            "Daily goal: $totalFocusMins / ${session.dailyGoalMinutes} min"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = if (isPersian) {
                                            "جلسات ثبت‌شده: ${completedHistory.size}"
                                        } else {
                                            "Logged sessions: ${completedHistory.size}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FocusTelemetryCalculator.DAILY_GOAL_PRESETS.forEach { preset ->
                                    FilterChip(
                                        selected = session.dailyGoalMinutes == preset,
                                        onClick = { onChangeDailyGoal(preset) },
                                        label = { Text("${preset}m") },
                                        modifier = Modifier.testTag("focus_goal_preset_$preset")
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
