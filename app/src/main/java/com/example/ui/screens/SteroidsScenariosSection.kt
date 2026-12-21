package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.SteroidsAppControlScenario
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily

/**
 * Extracted from MobileAiOnSteroidsScreen.kt (Wave 22 modularization & M3 token pass).
 * Displays the smart command queue trigger and editable multi-stage control scenarios.
 */
@Composable
internal fun SteroidsScenariosSection(
    queueCount: Int,
    scenarios: List<SteroidsAppControlScenario>,
    isPersian: Boolean,
    onRunNextInQueue: () -> Unit,
    onPreviewAndEditScenario: (SteroidsAppControlScenario) -> Unit,
    onRunScenario: (SteroidsAppControlScenario) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isPersian) {
                    "صف دستورات ($queueCount) و سناریوهای چندمرحله‌ای (${scenarios.size})"
                } else {
                    "Command Queue ($queueCount) & Scenarios (${scenarios.size})"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onRunNextInQueue,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("steroids_execute_next_queued_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.primary),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isPersian) "اجرای صف" else "Run Queue",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily,
                    color = colors.primary
                )
            }
        }

        scenarios.take(3).forEach { scenario ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("steroids_scenario_card_${scenario.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPersian) scenario.titleFa else scenario.titleEn,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(scenario.targetAppName)
                                    append(" • ")
                                    append(
                                        if (scenario.useSplitScreenLaunch) {
                                            if (isPersian) "دوپنجره" else "Split"
                                        } else {
                                            if (isPersian) "تمام‌صفحه" else "Full"
                                        }
                                    )
                                    append(" • ")
                                    append("${scenario.actionSequenceBadges.size} ")
                                    append(if (isPersian) "مرحله" else "steps")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = AppFontFamily,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = scenario.actionSequenceBadges.joinToString(" → "),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPreviewAndEditScenario(scenario) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("steroids_edit_scenario_${scenario.id}"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.outline),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = if (isPersian) "پیش‌نمایش و ویرایش سناریو" else "Preview and edit scenario",
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPersian) "ویرایش" else "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                        }
                        Button(
                            onClick = { onRunScenario(scenario) },
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("steroids_run_scenario_${scenario.id}"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPersian) "اجرای سناریو" else "Run",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}
