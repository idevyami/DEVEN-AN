package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skills.PhoneSystemControlTarget
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillCategory
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
import com.example.skills.SkillSynthesisUiState
import com.example.ui.components.VoidemBadge
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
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

@Composable
internal fun skillStudioFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VoidemPrimaryAccent,
    unfocusedBorderColor = VoidemBorderSubtle,
    focusedTextColor = VoidemPrimaryText,
    unfocusedTextColor = VoidemPrimaryText,
    focusedLabelColor = VoidemPrimaryAccent,
    unfocusedLabelColor = VoidemSecondaryText
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StepBuilderModeSection(
    isPersian: Boolean,
    draftSteps: List<RecordedSkillStep>,
    draftParams: List<SkillParameterSpec>,
    draftTitle: String,
    onDraftTitleChange: (String) -> Unit,
    draftDescription: String,
    onDraftDescriptionChange: (String) -> Unit,
    draftVoiceTrigger: String,
    onDraftVoiceTriggerChange: (String) -> Unit,
    draftCategory: SkillCategory,
    onDraftCategoryChange: (SkillCategory) -> Unit,
    onAddStep: (SkillStepActionType, String, String, String, String, Boolean) -> Unit,
    onMoveStep: (String, Boolean) -> Unit,
    onRemoveStep: (String) -> Unit,
    onAddParam: (String, String, String, String) -> Unit,
    onRemoveParam: (String) -> Unit,
    onSaveSkill: () -> Unit
) {
    var selectedActionType by remember { mutableStateOf(SkillStepActionType.SPLIT_SCREEN_CONNECT) }
    var stepTargetInput by remember { mutableStateOf("com.anthropic.claude") }
    var stepPayloadInput by remember { mutableStateOf("{{topic}}") }
    var stepTitleInput by remember { mutableStateOf("") }
    var newParamKey by remember { mutableStateOf("") }
    var newParamDefault by remember { mutableStateOf("") }
    var showAdvancedAuthoringOptions by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_studio_step_builder_section"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Step Action Palette (Clean Borderless Card + Compact Horizontal Pill Selector)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = VoidemSurface,
            border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isPersian) "انتخاب نوع گام" else "Step Action Type",
                    color = VoidemPrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SkillStepActionType.entries, key = { it.name }) { actionType ->
                        val chosen = selectedActionType == actionType
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedActionType = actionType
                                    stepTargetInput = when (actionType) {
                                        SkillStepActionType.PHONE_SYSTEM_CONTROL -> PhoneSystemControlTarget.WIFI_SETTINGS.code
                                        SkillStepActionType.SPLIT_SCREEN_CONNECT -> "com.anthropic.claude"
                                        SkillStepActionType.LAUNCH_APP_OR_DEEPLINK -> "com.deepseek.chat"
                                        SkillStepActionType.CLIPBOARD_SHARE_BRIDGE -> "CLIPBOARD"
                                        SkillStepActionType.MCP_TOOL_CALL -> "fs.read_file"
                                        SkillStepActionType.GEMINI_AI_REASON -> "gemini-4-hydrogen"
                                        SkillStepActionType.GEMINI_VISION_ANALYZE -> "gemini-4-vision"
                                        SkillStepActionType.OBSIDIAN_SAVE_NOTE -> "02_Recorded_Skills"
                                        else -> "DEVEN_RUNTIME"
                                    }
                                }
                                .testTag("step_type_${actionType.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (chosen) VoidemPrimaryAccent else VoidemSurfaceElevated
                        ) {
                            Text(
                                text = if (isPersian) actionType.titleFa else actionType.titleEn,
                                color = if (chosen) VoidemOnAccent else VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                if (selectedActionType == SkillStepActionType.PHONE_SYSTEM_CONTROL) {
                    Text(
                        text = if (isPersian) "انتخاب سریع کنترل بومی گوشی:" else "Quick Native Phone Control Target:",
                        color = VoidemSuccess,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PhoneSystemControlTarget.entries.forEach { target ->
                            val isTarget = stepTargetInput == target.code
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { stepTargetInput = target.code }
                                    .testTag("phone_target_${target.code.lowercase()}"),
                                shape = RoundedCornerShape(9.dp),
                                color = if (isTarget) VoidemSuccess.copy(alpha = 0.22f) else VoidemBackground,
                                border = BorderStroke(1.dp, if (isTarget) VoidemSuccess else VoidemBorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhoneAndroid,
                                        contentDescription = null,
                                        tint = if (isTarget) VoidemSuccess else VoidemSecondaryText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isPersian) target.titleFa else target.titleEn,
                                        color = if (isTarget) VoidemSuccess else VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = stepTitleInput,
                    onValueChange = { stepTitleInput = it },
                    label = { Text(if (isPersian) "عنوان گام (اختیاری)" else "Step Title (optional)", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("draft_step_title_input"),
                    singleLine = true,
                    colors = skillStudioFieldColors()
                )

                OutlinedTextField(
                    value = stepTargetInput,
                    onValueChange = { stepTargetInput = it },
                    label = { Text(if (isPersian) "اپ مقصد، لینک یا کنترل گوشی" else "Target App Package, DeepLink or Control", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("draft_step_target_input"),
                    singleLine = true,
                    colors = skillStudioFieldColors()
                )

                OutlinedTextField(
                    value = stepPayloadInput,
                    onValueChange = { stepPayloadInput = it },
                    label = { Text(if (isPersian) "پرامپت / محتوا (پشتیبانی از متغیر {{topic}})" else "Payload Template (supports {{topic}} variables)", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("draft_step_payload_input"),
                    colors = skillStudioFieldColors()
                )

                Button(
                    onClick = {
                        onAddStep(
                            selectedActionType,
                            stepTitleInput.ifBlank { selectedActionType.titleFa },
                            stepTitleInput.ifBlank { selectedActionType.titleEn },
                            stepTargetInput,
                            stepPayloadInput,
                            selectedActionType == SkillStepActionType.WAIT_OR_APPROVAL_GATE
                        )
                        stepTitleInput = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_draft_step_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "افزودن گام به تایم‌لاین مهارت" else "Append Step to Blueprint",
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        // 2. Recorded Timeline + Variables + Metadata & Save
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isPersian) "۲. تایم‌لاین گام‌های ساخته‌شده (${draftSteps.size})" else "2. Blueprint Step Timeline (${draftSteps.size})",
                    color = VoidemSecondaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = AppFontFamily
                )

                if (draftSteps.isEmpty()) {
                    Text(
                        text = if (isPersian) {
                            "هنوز گامی اضافه نشده است. از پالت بالا گام‌های اتصال اپ، کنترل گوشی یا Gemini را اضافه کنید."
                        } else {
                            "No steps added yet. Use the palette above to append app-connect, phone-control, or Gemini steps."
                        },
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                } else {
                    draftSteps.forEachIndexed { idx, step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoidemBackground)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VoidemBadge(text = "#${idx + 1}", color = VoidemPrimaryAccent)
                                    VoidemBadge(text = step.actionType.badge, color = VoidemNeonCyan)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isPersian) step.titleFa else step.titleEn,
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${step.targetAppOrControl} → ${step.payloadTemplate}",
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            IconButton(
                                onClick = { onMoveStep(step.id, true) }
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = if (isPersian) "انتقال به بالا" else "Move Up", tint = VoidemSecondaryText, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onMoveStep(step.id, false) }
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = if (isPersian) "انتقال به پایین" else "Move Down", tint = VoidemSecondaryText, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onRemoveStep(step.id) }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = if (isPersian) "حذف مرحله" else "Remove Step", tint = VoidemDanger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Core Skill Name & Category always visible
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = onDraftTitleChange,
                    label = { Text(if (isPersian) "نام مهارت (مثلاً گزارش روزانه اپ‌ها)" else "Skill Name", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("draft_skill_title_input"),
                    singleLine = true,
                    colors = skillStudioFieldColors()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SkillCategory.entries.forEach { cat ->
                        val selected = draftCategory == cat
                        val color = categoryAccentColor(cat)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onDraftCategoryChange(cat) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) color.copy(alpha = 0.24f) else VoidemBackground,
                            border = BorderStroke(1.dp, if (selected) color else VoidemBorderSubtle)
                        ) {
                            Text(
                                text = if (isPersian) cat.titleFa else cat.titleEn,
                                color = if (selected) color else VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                // Collapsible Advanced Tuning: Dynamic Variables, Voice Trigger, Description & SKILL.md Preview
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showAdvancedAuthoringOptions = !showAdvancedAuthoringOptions }
                        .testTag("step_builder_advanced_toggle"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemBackground.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = VoidemWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPersian) {
                                    "تنظیمات پیشرفته: متغیرها (${draftParams.size})، فرمان صوتی و SKILL.md"
                                } else {
                                    "Advanced Options: Variables (${draftParams.size}), Voice Trigger & SKILL.md"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                        Icon(
                            imageVector = if (showAdvancedAuthoringOptions) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showAdvancedAuthoringOptions) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isPersian) "متغیرهای ورودی مهارت ({{param}}):" else "Dynamic Skill Variables ({{param}}):",
                            color = VoidemWarning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            draftParams.forEach { param ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = VoidemWarning.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "{{${param.key}}}",
                                            color = VoidemWarning,
                                            fontSize = 11.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                        IconButton(
                                            onClick = { onRemoveParam(param.key) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = if (isPersian) "حذف پارامتر" else "Remove Param",
                                                tint = VoidemWarning,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newParamKey,
                                onValueChange = { newParamKey = it },
                                label = { Text(if (isPersian) "نام متغیر (مثلاً repo)" else "Var Key (e.g. repo)", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                colors = skillStudioFieldColors()
                            )
                            OutlinedTextField(
                                value = newParamDefault,
                                onValueChange = { newParamDefault = it },
                                label = { Text(if (isPersian) "پیش‌فرض" else "Default", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                colors = skillStudioFieldColors()
                            )
                            Button(
                                onClick = {
                                    onAddParam(newParamKey, newParamKey, newParamKey, newParamDefault)
                                    newParamKey = ""
                                    newParamDefault = ""
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_skill_param_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = VoidemWarning, contentColor = VoidemOnAccent)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = if (isPersian) "افزودن متغیر" else "Add Variable")
                            }
                        }

                        OutlinedTextField(
                            value = draftVoiceTrigger,
                            onValueChange = onDraftVoiceTriggerChange,
                            label = { Text(if (isPersian) "عبارت فرمان صوتی (مثلاً حالت کار عمیق)" else "Voice Trigger Phrase", fontSize = 12.sp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("draft_skill_voice_input"),
                            singleLine = true,
                            colors = skillStudioFieldColors()
                        )
                        OutlinedTextField(
                            value = draftDescription,
                            onValueChange = onDraftDescriptionChange,
                            label = { Text(if (isPersian) "توضیح کوتاه مهارت" else "Short Description", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = skillStudioFieldColors()
                        )

                        if (draftSteps.isNotEmpty()) {
                            val previewMd = SkillRecorderEngine.compileSkillMarkdown(
                                slug = SkillRecorderEngine.slugify(draftTitle.ifBlank { "new-skill" }),
                                titleFa = draftTitle.ifBlank { "مهارت جدید" },
                                titleEn = draftTitle.ifBlank { "New Recorded Skill" },
                                descriptionFa = draftDescription.ifBlank { "مهارت خودکار ضبط‌شده" },
                                descriptionEn = draftDescription.ifBlank { "Recorded DEVEN Skill" },
                                category = draftCategory,
                                voiceTriggerPhrase = draftVoiceTrigger.ifBlank { draftTitle.ifBlank { "اجرای مهارت" } },
                                parameters = draftParams,
                                steps = draftSteps
                            )
                            SkillMarkdownPreviewBox(markdown = previewMd, isPersian = isPersian)
                        }
                    }
                }

                Button(
                    onClick = onSaveSkill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("save_recorded_skill_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "ذخیره مهارت در قالب SKILL.md" else "Save SKILL.md Blueprint",
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiCompilerModeSection(
    isPersian: Boolean,
    synthesisState: SkillSynthesisUiState,
    onSynthesizeSkill: (String) -> Unit,
    onSynthesizeVisionSkill: (Uri, String) -> Unit,
    onOpenLibrary: () -> Unit
) {
    var geminiSkillPrompt by remember { mutableStateOf("") }
    var pickedImageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedImageUri = uri
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_studio_gemini_compiler_section"),
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurface,
        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VoidemBadge(text = "GEMINI 4 LIVE", color = VoidemSecondaryAccent)
                VoidemBadge(text = "GEMINI 4 VISION", color = VoidemNeonCyan)
            }
            Text(
                text = if (isPersian) "کامپایلر هوشمند Gemini 4 (متن و تصویر → مهارت)" else "Gemini 4 Skill Compiler (Prompt or Screenshot → SKILL.md)",
                color = VoidemSecondaryAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = AppFontFamily
            )
            Text(
                text = if (isPersian) {
                    "به فارسی یا انگلیسی توضیح بده یا یک اسکرین‌شات/عکس انتخاب کن؛ Gemini 4 گام‌ها، تحلیل بصری، پارامترها و بسته استاندارد SKILL.md را کامپایل می‌کند."
                } else {
                    "Describe a workflow or pick a screenshot/photo via the zero-permission Android Photo Picker; Gemini 4 compiles a multimodal SKILL.md."
                },
                color = VoidemSecondaryText,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontFamily = AppFontFamily
            )

            val quickPrompts = if (isPersian) {
                listOf(
                    "اپ Claude و ChatGPT را دوپنجره‌ای باز کن، ایده {{topic}} را مقایسه کن و در Obsidian ذخیره کن",
                    "حالت تمرکز شبانه: تنظیمات صدا و باتری را باز کن و همگام‌سازی ۱۰ زیرسیستم را اجرا کن",
                    "یک ماژول کد را با MCP بخوان، با Gemini ممیزی امنیتی کن و با تایید انسانی گزارش بساز"
                )
            } else {
                listOf(
                    "Open Claude and ChatGPT in Split-Screen, compare {{topic}}, and archive to Obsidian",
                    "Night Focus Mode: open Sound & Battery controls and trigger 10-subsystem Omni-Sync",
                    "Read a codebase module via MCP, audit with Gemini 4, and archive after approval"
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickPrompts.forEachIndexed { idx, preset ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { geminiSkillPrompt = preset }
                            .testTag("gemini_skill_preset_$idx"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = preset,
                            color = VoidemPrimaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Multimodal Android Photo Picker Bar (Zero-Permission)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("gemini_pick_screenshot_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.7f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = if (isPersian) "انتخاب اسکرین‌شات یا عکس" else "Pick Screenshot",
                        tint = VoidemNeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (pickedImageUri != null) {
                            if (isPersian) "تصویر انتخاب شد ✓ (تغییر)" else "Image Attached ✓ (Change)"
                        } else {
                            if (isPersian) "افزودن اسکرین‌شات / عکس" else "Attach Screenshot / Photo"
                        },
                        color = VoidemNeonCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                if (pickedImageUri != null) {
                    IconButton(
                        onClick = { pickedImageUri = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = if (isPersian) "پاک کردن تصویر" else "Clear Image", tint = VoidemDanger)
                    }
                }
            }

            OutlinedTextField(
                value = geminiSkillPrompt,
                onValueChange = { geminiSkillPrompt = it },
                label = {
                    Text(
                        text = if (isPersian) "توضیح مهارت دلخواه شما (یا راهنمای تحلیل تصویر)..." else "Describe your skill (or vision inspection goal)...",
                        fontSize = 12.sp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 108.dp)
                    .testTag("gemini_skill_prompt_input"),
                colors = skillStudioFieldColors()
            )

            Button(
                onClick = {
                    val img = pickedImageUri
                    if (img != null) {
                        onSynthesizeVisionSkill(img, geminiSkillPrompt)
                    } else {
                        onSynthesizeSkill(geminiSkillPrompt)
                    }
                },
                enabled = (geminiSkillPrompt.isNotBlank() || pickedImageUri != null) && synthesisState !is SkillSynthesisUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("gemini_synthesize_skill_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (pickedImageUri != null) VoidemNeonCyan else VoidemSecondaryAccent,
                    contentColor = VoidemOnAccent
                )
            ) {
                if (synthesisState is SkillSynthesisUiState.Loading) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPersian) "در حال کامپایل SKILL.md با Gemini 4..." else "Compiling SKILL.md with Gemini 4...",
                        fontWeight = FontWeight.ExtraBold
                    )
                } else {
                    Icon(
                        imageVector = if (pickedImageUri != null) Icons.Default.Image else Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (pickedImageUri != null) {
                            if (isPersian) "ساخت مهارت از تصویر با Gemini 4 Vision" else "Synthesize Skill from Image (Vision)"
                        } else {
                            if (isPersian) "کامپایل مهارت با Gemini 4 زنده" else "Compile Skill with Live Gemini 4"
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            when (synthesisState) {
                is SkillSynthesisUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemDanger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = synthesisState.message,
                            color = VoidemDanger,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is SkillSynthesisUiState.Success -> {
                    SkillMarkdownPreviewBox(
                        markdown = synthesisState.synthesizedSkill.compiledSkillMarkdown,
                        isPersian = isPersian
                    )
                    Button(
                        onClick = onOpenLibrary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(if (isPersian) "مشاهده و اجرا در کتابخانه مهارت‌ها" else "Open Compiled Skill in Library")
                    }
                }

                else -> Unit
            }
        }
    }
}
