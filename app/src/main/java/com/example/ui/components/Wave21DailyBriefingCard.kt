package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.DailyBriefingUiState

/**
 * Compact collapsible AI-assisted Daily Briefing card across active project tasks,
 * Vault notes, and Focus telemetry. Strictly uses Material 3 colorScheme tokens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Wave21DailyBriefingCard(
    briefingState: DailyBriefingUiState,
    totalFocusMinutes: Int,
    dailyGoalMinutes: Int,
    isPersian: Boolean,
    onGenerate: () -> Unit,
    onSaveToVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val result = briefingState.result

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("wave21_daily_briefing_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
                    .testTag("daily_briefing_header_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = if (isPersian) "گزارش روزانه هوشمند" else "AI Daily Briefing",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isPersian) "گزارش روزانه هوشمند" else "AI Daily Briefing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = result?.headline ?: if (isPersian) {
                                "تمرکز امروز: $totalFocusMinutes / $dailyGoalMinutes د • آماده تحلیل"
                            } else {
                                "Focus: $totalFocusMinutes / $dailyGoalMinutes min • Ready to brief"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (expanded) {
                Spacer(Modifier.height(8.dp))

                briefingState.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (result != null) {
                    Text(
                        text = result.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    if (result.topPriorities.isNotEmpty()) {
                        Text(
                            text = if (isPersian) "اولویت‌های اصلی:" else "Top priorities:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        result.topPriorities.forEach { p ->
                            Text(
                                text = "• $p",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (result.suggestedFirstStep.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "قدم اول: ${result.suggestedFirstStep}"
                                } else {
                                    "First step: ${result.suggestedFirstStep}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (result.riskWatch.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = if (isPersian) "پایش ریسک" else "Risk watch",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = result.riskWatch,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (result.noteConnections.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            result.noteConnections.forEach { n ->
                                AssistChip(
                                    onClick = {},
                                    label = { Text(n, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !briefingState.isGenerating,
                        onClick = onGenerate,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("daily_briefing_generate_btn")
                    ) {
                        if (briefingState.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = if (result == null) Icons.Rounded.AutoAwesome else Icons.Rounded.Refresh,
                                contentDescription = if (isPersian) "تولید گزارش روزانه" else "Generate briefing"
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (result == null) {
                                if (isPersian) "تولید گزارش" else "Generate Briefing"
                            } else {
                                if (isPersian) "بروزرسانی" else "Refresh"
                            }
                        )
                    }
                    if (result != null) {
                        OutlinedButton(
                            onClick = onSaveToVault,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("daily_briefing_save_vault_btn")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = if (isPersian) "ذخیره در خزانه" else "Save to Vault")
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPersian) "ذخیره در خزانه" else "Save")
                        }
                    }
                }
            }
        }
    }
}
