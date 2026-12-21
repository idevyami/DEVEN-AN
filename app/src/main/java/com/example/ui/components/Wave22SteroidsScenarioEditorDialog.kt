package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.models.SteroidsAppControlScenario
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily

/**
 * Wave 22 inline preview & editor dialog for multi-stage Steroids automation scenarios.
 * Allows editing title, toggling split-screen launch, adding/removing/reordering steps,
 * saving edits, or immediately running the updated scenario.
 */
@Composable
fun Wave22SteroidsScenarioEditorDialog(
    scenario: SteroidsAppControlScenario,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, useSplitScreen: Boolean, steps: List<String>) -> Unit,
    onSaveAndRun: (title: String, useSplitScreen: Boolean, steps: List<String>) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var title by remember(scenario) {
        mutableStateOf(if (isPersian) scenario.titleFa else scenario.titleEn)
    }
    var useSplitScreen by remember(scenario) { mutableStateOf(scenario.useSplitScreenLaunch) }
    val steps = remember(scenario) {
        mutableStateListOf<String>().apply { addAll(scenario.actionSequenceBadges) }
    }
    var newStepText by remember { mutableStateOf("") }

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
                .heightIn(max = 720.dp)
                .testTag("wave22_scenario_editor_dialog")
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
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = if (isPersian) "ویرایش سناریو" else "Edit scenario",
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "پیش‌نمایش و ویرایش سناریو" else "Preview & Edit Scenario",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface
                        )
                        Text(
                            text = "${scenario.targetAppName} • ${steps.size} ${if (isPersian) "مرحله" else "steps"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = AppFontFamily,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            text = if (isPersian) "عنوان سناریو" else "Scenario Title",
                            fontFamily = AppFontFamily
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wave22_scenario_title_input")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPersian) "اجرا در حالت دوپنجره (Split-Screen)" else "Split-Screen Launch",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (isPersian) {
                                    "اپ هدف کنار کنسول باز می‌شود"
                                } else {
                                    "Open target app alongside the console"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = AppFontFamily,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = useSplitScreen,
                            onCheckedChange = { useSplitScreen = it },
                            modifier = Modifier.testTag("wave22_scenario_split_switch")
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                Text(
                    text = if (isPersian) "مراحل اجرا (قابل جابه‌جایی و حذف)" else "Execution Steps",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily,
                    color = colors.onSurface
                )

                if (steps.isEmpty()) {
                    Text(
                        text = if (isPersian) "حداقل یک مرحله اضافه کنید." else "Add at least one step.",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = AppFontFamily,
                        color = colors.error
                    )
                }

                steps.forEachIndexed { idx, step ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = MonoFontFamily,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val tmp = steps[idx - 1]
                                        steps[idx - 1] = steps[idx]
                                        steps[idx] = tmp
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.testTag("wave22_scenario_step_up_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = if (isPersian) "انتقال به بالا" else "Move up",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (idx < steps.lastIndex) {
                                        val tmp = steps[idx + 1]
                                        steps[idx + 1] = steps[idx]
                                        steps[idx] = tmp
                                    }
                                },
                                enabled = idx < steps.lastIndex,
                                modifier = Modifier.testTag("wave22_scenario_step_down_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = if (isPersian) "انتقال به پایین" else "Move down",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { if (steps.size > 1) steps.removeAt(idx) },
                                enabled = steps.size > 1,
                                modifier = Modifier.testTag("wave22_scenario_step_delete_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = if (isPersian) "حذف مرحله" else "Remove step",
                                    tint = if (steps.size > 1) colors.error else colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Add step row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newStepText,
                        onValueChange = { newStepText = it },
                        placeholder = {
                            Text(
                                text = if (isPersian) "افزودن مرحله جدید..." else "ADD_STEP_BADGE",
                                fontFamily = AppFontFamily
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wave22_scenario_new_step_input")
                    )
                    IconButton(
                        onClick = {
                            val clean = newStepText.trim().uppercase().replace(" ", "_")
                            if (clean.isNotEmpty()) {
                                steps.add(clean)
                                newStepText = ""
                            }
                        },
                        enabled = newStepText.isNotBlank(),
                        modifier = Modifier.testTag("wave22_scenario_add_step_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (isPersian) "افزودن مرحله" else "Add step",
                            tint = colors.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("wave22_scenario_cancel_btn")
                    ) {
                        Text(
                            text = if (isPersian) "بستن" else "Close",
                            fontFamily = AppFontFamily
                        )
                    }
                    OutlinedButton(
                        onClick = { onSave(title.trim(), useSplitScreen, steps.toList()) },
                        enabled = title.isNotBlank() && steps.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wave22_scenario_save_btn")
                    ) {
                        Text(
                            text = if (isPersian) "ذخیره" else "Save",
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                    Button(
                        onClick = { onSaveAndRun(title.trim(), useSplitScreen, steps.toList()) },
                        enabled = title.isNotBlank() && steps.isNotEmpty(),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("wave22_scenario_save_run_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPersian) "اجرا" else "Save & Run",
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
