package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.skills.RecordedSkill
import com.example.skills.SkillCategory
import com.example.skills.SkillExecutionRunReport
import com.example.skills.SkillStepActionType
import com.example.ui.components.VoidemBadge
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

fun categoryAccentColor(category: SkillCategory): Color = when (category) {
    SkillCategory.APP_CONNECT -> VoidemPrimaryAccent
    SkillCategory.PHONE_CONTROL -> VoidemSuccess
    SkillCategory.AI_WORKFLOW -> VoidemSecondaryAccent
    SkillCategory.HYBRID_OMNI -> VoidemNeonCyan
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillLibraryCard(
    skill: RecordedSkill,
    isPersian: Boolean,
    onRunClicked: () -> Unit,
    onExportToObsidian: () -> Unit,
    onSyncToCloud: () -> Unit,
    onTogglePinWidget: () -> Unit,
    onToggleSchedule: () -> Unit,
    onEditInDraft: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showMarkdown by remember(skill.id) { mutableStateOf(false) }
    val accent = categoryAccentColor(skill.category)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_card_${skill.slug}"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoidemBadge(text = skill.category.badge, color = accent)
                        VoidemBadge(
                            text = "${skill.steps.size} ${if (isPersian) "گام" else "STEPS"}",
                            color = VoidemSecondaryText
                        )
                        if (skill.syncedToCloud) {
                            VoidemBadge(text = "CLOUD", color = VoidemSuccess)
                        }
                        if (skill.pinnedToWidget) {
                            VoidemBadge(text = "WIDGET", color = VoidemWarning)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isPersian) skill.titleFa else skill.titleEn,
                        color = VoidemPrimaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) skill.descriptionFa else skill.descriptionEn,
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontFamily = AppFontFamily
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_skill_${skill.slug}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = if (isPersian) "حذف مهارت" else "Delete Skill",
                        tint = VoidemDanger.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Metadata & Voice Trigger
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoidemBadge(
                    text = "SKILL.md: ${skill.slug}",
                    color = VoidemNeonCyan
                )
                VoidemBadge(
                    text = "🎤 ${skill.voiceTriggerPhrase}",
                    color = VoidemSecondaryAccent
                )
                VoidemBadge(
                    text = "${if (isPersian) "اجراها:" else "RUNS:"} ${skill.runsCount}",
                    color = VoidemMutedText
                )
                skill.parameters.forEach { param ->
                    VoidemBadge(
                        text = "{{${param.key}}}",
                        color = VoidemWarning
                    )
                }
            }

            // Step preview chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VoidemBackground.copy(alpha = 0.72f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val sortedPreviewSteps = remember(skill.steps) { skill.steps.sortedBy { it.orderIndex } }
                sortedPreviewSteps.forEachIndexed { idx, step ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                        VoidemBadge(text = step.actionType.badge, color = accent)
                        Text(
                            text = if (isPersian) step.titleFa else step.titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 1
                        )
                    }
                }
            }

            // Primary Run + Secondary Utility Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRunClicked,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("run_skill_${skill.slug}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "اجرای مهارت" else "Run Skill",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        fontFamily = AppFontFamily
                    )
                }

                OutlinedButton(
                    onClick = { showMarkdown = !showMarkdown },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_md_${skill.slug}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemBorderSubtle)
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = if (isPersian) "نمایش یا پنهان کردن SKILL.md" else "Toggle SKILL.md",
                        tint = VoidemNeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SKILL.md",
                        color = VoidemNeonCyan,
                        fontSize = 11.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            // Action strip: Obsidian / Cloud / Pin Widget / Schedule / Edit / Copy
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SkillActionChip(
                    label = if (isPersian) "ذخیره Obsidian" else "Save Vault",
                    icon = Icons.AutoMirrored.Filled.LibraryBooks,
                    tint = VoidemNeonCyan,
                    testTag = "export_obsidian_${skill.slug}",
                    onClick = onExportToObsidian
                )
                SkillActionChip(
                    label = if (skill.syncedToCloud) {
                        if (isPersian) "همگام با ابر" else "Cloud Synced"
                    } else {
                        if (isPersian) "ارسال به ابر" else "Sync Cloud"
                    },
                    icon = if (skill.syncedToCloud) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                    tint = if (skill.syncedToCloud) VoidemSuccess else VoidemPrimaryAccent,
                    testTag = "sync_cloud_${skill.slug}",
                    onClick = onSyncToCloud
                )
                SkillActionChip(
                    label = if (skill.pinnedToWidget) {
                        if (isPersian) "سنجاق ویجت ✓" else "Pinned Widget ✓"
                    } else {
                        if (isPersian) "سنجاق به ویجت" else "Pin Widget"
                    },
                    icon = Icons.Default.PushPin,
                    tint = if (skill.pinnedToWidget) VoidemWarning else VoidemSecondaryText,
                    testTag = "pin_widget_${skill.slug}",
                    onClick = onTogglePinWidget
                )
                SkillActionChip(
                    label = if (skill.scheduledEnabled) {
                        if (isPersian) "زمان‌بندی فعال" else "Scheduled ON"
                    } else {
                        if (isPersian) "زمان‌بندی شبانه" else "Schedule"
                    },
                    icon = Icons.Default.Schedule,
                    tint = if (skill.scheduledEnabled) VoidemSuccess else VoidemSecondaryText,
                    testTag = "schedule_skill_${skill.slug}",
                    onClick = onToggleSchedule
                )
                SkillActionChip(
                    label = if (isPersian) "ویرایش گام‌ها" else "Edit Steps",
                    icon = Icons.Default.Edit,
                    tint = VoidemSecondaryAccent,
                    testTag = "edit_skill_${skill.slug}",
                    onClick = onEditInDraft
                )
                SkillActionChip(
                    label = if (isPersian) "کپی SKILL.md" else "Copy MD",
                    icon = Icons.Default.ContentCopy,
                    tint = VoidemPrimaryText,
                    testTag = "copy_md_${skill.slug}",
                    onClick = {
                        com.example.nativeops.DevenSafeExternalActions.copyToClipboardSafely(
                            context = context,
                            label = "SKILL.md",
                            text = skill.compiledSkillMarkdown,
                            isPersian = isPersian
                        )
                    }
                )
            }

            if (showMarkdown) {
                HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.5f))
                SkillMarkdownPreviewBox(
                    markdown = skill.compiledSkillMarkdown,
                    isPersian = isPersian
                )
            }
        }
    }
}

@Composable
private fun SkillActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = VoidemSurfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFontFamily
            )
        }
    }
}

@Composable
fun SkillMarkdownPreviewBox(
    markdown: String,
    isPersian: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = VoidemBackground,
        border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = if (isPersian) "بسته استاندارد SKILL.md (آماده اجرا و خروجی)" else "Standard SKILL.md Blueprint",
                color = VoidemNeonCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = markdown,
                color = VoidemPrimaryText,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontFamily = MonoFontFamily
            )
        }
    }
}

@Composable
fun SkillExecutionTraceCard(
    report: SkillExecutionRunReport,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onSaveTraceToObsidian: ((String, String) -> Unit)? = null,
    onPromoteTraceToTask: ((String) -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_execution_trace_card"),
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurfaceElevated,
        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "گزارش زنده اجرای مهارت" else "Live Skill Execution Trace",
                        color = VoidemSuccess,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) report.summaryFa else report.summaryEn,
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Text(
                        text = if (isPersian) "بستن" else "Close",
                        fontSize = 11.sp,
                        color = VoidemSecondaryText
                    )
                }
            }

            report.traces.forEach { trace ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VoidemBackground.copy(alpha = 0.78f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoidemBadge(text = "#${trace.stepIndex}", color = VoidemSuccess)
                        VoidemBadge(text = trace.actionBadge, color = VoidemPrimaryAccent)
                        Text(
                            text = trace.title,
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                    Text(
                        text = if (isPersian) trace.outcomeFa else trace.outcomeEn,
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }

            if (onSaveTraceToObsidian != null || onPromoteTraceToTask != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onSaveTraceToObsidian != null) {
                        OutlinedButton(
                            onClick = {
                                val title = if (isPersian) report.skillTitleFa else report.skillTitleEn
                                val body = buildString {
                                    appendLine(if (isPersian) report.summaryFa else report.summaryEn)
                                    appendLine()
                                    report.traces.forEach { t ->
                                        appendLine("- [${t.actionBadge}] ${t.title}: ${if (isPersian) t.outcomeFa else t.outcomeEn}")
                                    }
                                }
                                onSaveTraceToObsidian(title, body)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("trace_save_obsidian_button"),
                            border = BorderStroke(1.dp, VoidemNeonCyan)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "ذخیره در Obsidian" else "To Obsidian",
                                color = VoidemNeonCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                    if (onPromoteTraceToTask != null) {
                        OutlinedButton(
                            onClick = {
                                val title = if (isPersian) report.skillTitleFa else report.skillTitleEn
                                onPromoteTraceToTask("Skill Follow-up: $title")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("trace_promote_task_button"),
                            border = BorderStroke(1.dp, VoidemSuccess)
                        ) {
                            Text(
                                text = if (isPersian) "افزودن به تسک" else "To Project Task",
                                color = VoidemSuccess,
                                fontSize = 11.sp,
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

@Composable
fun SkillParameterFillDialog(
    skill: RecordedSkill,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onConfirmRun: (Map<String, String>, Uri?) -> Unit
) {
    val paramValues = remember(skill.id) {
        mutableStateMapOf<String, String>().apply {
            skill.parameters.forEach { p -> put(p.key, p.defaultValue) }
        }
    }
    var attachedImageUri by remember(skill.id) { mutableStateOf<Uri?>(null) }
    val needsVisionImage = remember(skill.id) {
        skill.steps.any { it.actionType == SkillStepActionType.GEMINI_VISION_ANALYZE }
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) attachedImageUri = uri
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("skill_parameter_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isPersian) "تکمیل متغیرهای مهارت پیش از اجرا" else "Fill Skill Variables Before Run",
                    color = VoidemPrimaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = AppFontFamily
                )
                Text(
                    text = if (isPersian) skill.titleFa else skill.titleEn,
                    color = VoidemPrimaryAccent,
                    fontSize = 13.sp,
                    fontFamily = AppFontFamily
                )

                if (needsVisionImage) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dialog_pick_vision_image_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (attachedImageUri != null) {
                                if (isPersian) "اسکرین‌شات / تصویر ضمیمه شد ✓" else "Screenshot / Photo Attached ✓"
                            } else {
                                if (isPersian) "انتخاب تصویر برای Gemini Vision" else "Attach Image for Gemini Vision"
                            },
                            color = VoidemNeonCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                skill.parameters.forEach { spec ->
                    OutlinedTextField(
                        value = paramValues[spec.key].orEmpty(),
                        onValueChange = { paramValues[spec.key] = it },
                        label = {
                            Text(
                                text = "${if (isPersian) spec.labelFa else spec.labelEn} ({{${spec.key}}})",
                                fontSize = 12.sp,
                                fontFamily = AppFontFamily
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("param_input_${spec.key}"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VoidemPrimaryAccent,
                            unfocusedBorderColor = VoidemBorderSubtle,
                            focusedTextColor = VoidemPrimaryText,
                            unfocusedTextColor = VoidemPrimaryText
                        )
                    )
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
                    ) {
                        Text(text = if (isPersian) "انصراف" else "Cancel", color = VoidemSecondaryText)
                    }
                    Button(
                        onClick = { onConfirmRun(paramValues.toMap(), attachedImageUri) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("confirm_run_skill_dialog_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Text(
                            text = if (isPersian) "اجرای زنده" else "Execute Now",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
