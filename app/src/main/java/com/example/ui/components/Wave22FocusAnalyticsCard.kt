package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.CompletedFocusRecord
import com.example.models.FocusAnalyticsCalculator
import com.example.models.FocusSessionMode
import com.example.models.WorkspaceProject
import com.example.ui.theme.AppFontFamily

/**
 * Wave 22 collapsible Pomodoro & Focus analytics card with comparative Canvas bar charts:
 * - Today vs Daily Goal summary
 * - Comparative horizontal bars per project
 * - 7-day focus trend vertical bar chart
 */
@Composable
fun Wave22FocusAnalyticsCard(
    records: List<CompletedFocusRecord>,
    projects: List<WorkspaceProject>,
    dailyGoalMinutes: Int,
    isPersian: Boolean,
    initiallyExpanded: Boolean = false,
    onOpenFocusTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val colors = MaterialTheme.colorScheme

    val focusSessions = remember(records) { records.filter { it.mode == FocusSessionMode.FOCUS } }
    val totalMinutes = remember(focusSessions) { focusSessions.sumOf { it.durationMinutes } }
    val todayMinutes = remember(records) { FocusAnalyticsCalculator.todayFocusMinutes(records) }
    val projectStats = remember(records, projects, isPersian) {
        FocusAnalyticsCalculator.computeProjectBreakdown(
            records = records,
            projects = projects,
            unassignedLabel = if (isPersian) "سایر / عمومی" else "General"
        )
    }
    val weeklyTrend = remember(records, isPersian) {
        FocusAnalyticsCalculator.computeLast7DaysTrend(records = records, isPersian = isPersian)
    }
    val goalSafe = dailyGoalMinutes.coerceAtLeast(15)
    val goalProgress = (todayMinutes.toFloat() / goalSafe.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("wave22_focus_analytics_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .testTag("wave22_focus_analytics_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = if (isPersian) "آمار تمرکز" else "Focus analytics",
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "آمار تمرکز و مقایسه پروژه‌ها" else "Focus Analytics & Trends",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPersian) {
                                "امروز $todayMinutes/$goalSafe دقیقه • مجموع ${focusSessions.size} جلسه ($totalMinutes د)"
                            } else {
                                "Today $todayMinutes/${goalSafe}m • ${focusSessions.size} sessions (${totalMinutes}m)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = AppFontFamily,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) {
                        if (isPersian) "بستن آمار تمرکز" else "Collapse focus analytics"
                    } else {
                        if (isPersian) "باز کردن آمار تمرکز" else "Expand focus analytics"
                    },
                    tint = colors.onSurfaceVariant
                )
            }

            if (expanded) {
                // Today vs Daily Goal bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) "پیشرفت هدف امروز" else "Daily Goal Progress",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = AppFontFamily,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            text = "${(goalProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.primary
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    ) {
                        drawRoundRect(
                            color = colors.surfaceContainerHighest,
                            size = size,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                        if (goalProgress > 0f) {
                            drawRoundRect(
                                color = colors.primary,
                                size = Size(size.width * goalProgress, size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                if (projectStats.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = if (isPersian) "بدون داده تمرکز" else "No focus data",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = if (isPersian) {
                                "هنوز جلسه تمرکزی ثبت نشده است. اولین تایمر پومودورو را شروع کنید تا نمودار مقایسه پروژه‌ها ساخته شود."
                            } else {
                                "No focus sessions recorded yet. Start a Pomodoro timer to build your project comparison chart."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = AppFontFamily,
                            color = colors.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.primaryContainer,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(onClick = onOpenFocusTimer)
                                .testTag("wave22_focus_analytics_start_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isPersian) "شروع تمرکز" else "Start Focus",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = AppFontFamily,
                                    color = colors.onPrimaryContainer
                                )
                            }
                        }
                    }
                } else {
                    // Comparative project breakdown
                    val maxProjectMins = projectStats.maxOf { it.minutes }.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isPersian) "مقایسه پروژه‌ها" else "By Project",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface
                        )
                        projectStats.take(5).forEachIndexed { idx, stat ->
                            val fraction = (stat.minutes.toFloat() / maxProjectMins.toFloat()).coerceIn(0.05f, 1f)
                            val barColor = when (idx % 3) {
                                0 -> colors.primary
                                1 -> colors.secondary
                                else -> colors.tertiary
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stat.projectName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = AppFontFamily,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isPersian) {
                                            "${stat.minutes} د (${stat.sessionCount})"
                                        } else {
                                            "${stat.minutes}m (${stat.sessionCount})"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                ) {
                                    drawRoundRect(
                                        color = colors.surfaceContainerHighest,
                                        size = size,
                                        cornerRadius = CornerRadius(5f, 5f)
                                    )
                                    drawRoundRect(
                                        color = barColor,
                                        size = Size(size.width * fraction, size.height),
                                        cornerRadius = CornerRadius(5f, 5f)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.outlineVariant)

                    // 7-day trend bar chart
                    val maxDayMins = weeklyTrend.maxOf { it.minutes }.coerceAtLeast(1)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wave22_focus_7day_chart"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isPersian) "روند ۷ روز اخیر" else "Last 7 Days",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                        ) {
                            val count = weeklyTrend.size.coerceAtLeast(1)
                            val slotWidth = size.width / count
                            val barWidth = (slotWidth * 0.56f).coerceAtLeast(8f)
                            val baselineY = size.height - 4f
                            val maxBarH = (size.height - 10f).coerceAtLeast(1f)

                            // Baseline rule
                            drawLine(
                                color = colors.outlineVariant,
                                start = Offset(0f, baselineY),
                                end = Offset(size.width, baselineY),
                                strokeWidth = 2f
                            )

                            weeklyTrend.forEachIndexed { i, bucket ->
                                val x = i * slotWidth + (slotWidth - barWidth) / 2f
                                val h = if (bucket.minutes <= 0) 4f else (bucket.minutes.toFloat() / maxDayMins.toFloat()) * maxBarH
                                val isToday = i == count - 1
                                drawRoundRect(
                                    color = when {
                                        bucket.minutes <= 0 -> colors.surfaceContainerHighest
                                        isToday -> colors.primary
                                        else -> colors.secondary.copy(alpha = 0.85f)
                                    },
                                    topLeft = Offset(x, baselineY - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weeklyTrend.forEach { bucket ->
                                Text(
                                    text = bucket.shortLabel,
                                    fontSize = 10.sp,
                                    fontFamily = AppFontFamily,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
