package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.WeeklyProductivityCalculator
import com.example.models.WeeklyProductivityUiState
import com.example.models.WorkspaceProject
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Collapsible Wave 18 Weekly Productivity Analyzer & 7-Day Canvas Chart Card.
 * Lives cleanly inside Projects Workspace without cluttering the Kanban board or Home console.
 */
@Composable
fun Wave18WeeklyProductivityCard(
    projects: List<WorkspaceProject>,
    uiState: WeeklyProductivityUiState,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onGenerateDigest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = remember(projects, isPersian) {
        WeeklyProductivityCalculator.buildSnapshot(projects, isPersian)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wave18_weekly_productivity_card"),
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurface,
        border = BorderStroke(
            width = if (isDarkTheme) 0.8.dp else 0.5.dp,
            color = VoidemNeonCyan.copy(alpha = 0.4f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { onToggleExpanded(!uiState.isExpanded) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("weekly_productivity_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = null,
                    tint = VoidemNeonCyan,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "تحلیلگر بهره‌وری و خلاصه هفتگی پروژه‌ها" else "Weekly Productivity & AI Digest",
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) {
                            "${snapshot.completedTasks}/${snapshot.totalTasks} تکمیل‌شده (${snapshot.completionPercent}%) • ${snapshot.highPriorityOpenTasks} فوری باز"
                        } else {
                            "${snapshot.completedTasks}/${snapshot.totalTasks} done (${snapshot.completionPercent}%) • ${snapshot.highPriorityOpenTasks} urgent open"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }
                Icon(
                    imageVector = if (uiState.isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (uiState.isExpanded) "Collapse analytics" else "Expand analytics",
                    tint = VoidemSecondaryText
                )
            }

            AnimatedVisibility(
                visible = uiState.isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Metric strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniMetricTile(
                            label = if (isPersian) "تکمیل" else "Done",
                            value = "${snapshot.completedTasks}",
                            accent = VoidemSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricTile(
                            label = if (isPersian) "در حال انجام" else "Active",
                            value = "${snapshot.inProgressTasks}",
                            accent = VoidemNeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricTile(
                            label = if (isPersian) "در صف" else "Queued",
                            value = "${snapshot.todoTasks}",
                            accent = VoidemWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Custom Compose Canvas 7-Bucket Chart
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(0.5.dp, VoidemBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "توزیع کارهای تکمیل‌شده (سبز) و باز (کهربایی)"
                                } else {
                                    "Task Distribution — Done (Green) vs Open (Amber)"
                                },
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                            val maxVal = (snapshot.dailyPoints.maxOfOrNull { it.completedCount + it.openCount } ?: 1).coerceAtLeast(1)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .testTag("weekly_productivity_canvas_chart")
                            ) {
                                val count = snapshot.dailyPoints.size.coerceAtLeast(1)
                                val slotW = size.width / count
                                val barW = (slotW * 0.42f).coerceAtLeast(8f)
                                val maxBarH = size.height - 8f

                                snapshot.dailyPoints.forEachIndexed { i, point ->
                                    val total = point.completedCount + point.openCount
                                    val x = i * slotW + (slotW - barW) / 2f
                                    if (total == 0) {
                                        drawRoundRect(
                                            color = VoidemBorderSubtle.copy(alpha = 0.45f),
                                            topLeft = Offset(x, size.height - 6f),
                                            size = Size(barW, 4f),
                                            cornerRadius = CornerRadius(3f, 3f)
                                        )
                                    } else {
                                        val doneH = (point.completedCount.toFloat() / maxVal) * maxBarH
                                        val openH = (point.openCount.toFloat() / maxVal) * maxBarH
                                        if (doneH > 0f) {
                                            drawRoundRect(
                                                color = VoidemSuccess,
                                                topLeft = Offset(x, size.height - doneH),
                                                size = Size(barW, doneH),
                                                cornerRadius = CornerRadius(4f, 4f)
                                            )
                                        }
                                        if (openH > 0f) {
                                            drawRoundRect(
                                                color = VoidemWarning.copy(alpha = 0.85f),
                                                topLeft = Offset(x, size.height - doneH - openH - 2f),
                                                size = Size(barW, openH),
                                                cornerRadius = CornerRadius(4f, 4f)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                snapshot.dailyPoints.forEach { pt ->
                                    Text(
                                        text = pt.dayLabel,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onGenerateDigest,
                        enabled = !uiState.isAnalyzing,
                        colors = ButtonDefaults.buttonColors(containerColor = VoidemPrimaryAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("weekly_productivity_generate_digest_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (uiState.isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isPersian) "در حال تحلیل با Gemini 4..." else "Analyzing with Gemini 4...")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isPersian) "تولید خلاصه هوشمند هفته" else "Generate AI Weekly Digest")
                        }
                    }

                    uiState.errorMessage?.let { err ->
                        Text(err, color = VoidemDanger, fontSize = 11.5.sp, fontFamily = AppFontFamily)
                    }

                    uiState.digest?.let { digest ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VoidemSurfaceElevated,
                            border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weekly_productivity_digest_result")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${digest.modelUsed} • ${digest.latencyMs}ms",
                                    color = VoidemSuccess,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = digest.weeklySummary,
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontFamily = AppFontFamily
                                )
                                if (digest.completionForecast.isNotBlank()) {
                                    Text(
                                        text = if (isPersian) "پیش‌بینی: ${digest.completionForecast}" else "Forecast: ${digest.completionForecast}",
                                        color = VoidemNeonCyan,
                                        fontSize = 11.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                if (digest.bottlenecks.isNotEmpty()) {
                                    Text(
                                        text = if (isPersian) "گلوگاه‌ها:" else "Bottlenecks:",
                                        color = VoidemWarning,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                    digest.bottlenecks.forEach { b ->
                                        Text("• $b", color = VoidemSecondaryText, fontSize = 11.sp, fontFamily = AppFontFamily)
                                    }
                                }
                                if (digest.priorityActions.isNotEmpty()) {
                                    Text(
                                        text = if (isPersian) "اقدام‌های اولویت‌دار هفته:" else "Top Next Actions:",
                                        color = VoidemSuccess,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                    digest.priorityActions.forEachIndexed { idx, act ->
                                        Text("${idx + 1}. $act", color = VoidemPrimaryText, fontSize = 11.sp, fontFamily = AppFontFamily)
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

@Composable
private fun MiniMetricTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = VoidemSurfaceElevated,
        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = accent,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp
            )
            Text(
                text = label,
                color = VoidemSecondaryText,
                fontSize = 10.sp,
                fontFamily = AppFontFamily
            )
        }
    }
}
