package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.automation.DiscoveredUiNodeCandidate
import com.example.automation.PromptInjectionStrategy
import com.example.automation.SendButtonAnchorStrategy
import com.example.automation.TeachModeAppSignature
import com.example.automation.TeachModeRegistry
import com.example.automation.TeachSignatureVerificationReport
import com.example.automation.TeachWizardStep
import com.example.automation.WorkflowAccessibilityService
import com.example.models.DevenDateFormats
import com.example.models.InstalledAiAppProfile
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

private enum class TeachModeStatusFilter {
    ALL,
    IMPORTED,
    UNCALIBRATED,
    CALIBRATED
}

@Composable
fun TeachModeRegistryComponent(
    installedApps: List<InstalledAiAppProfile>,
    selectedAppId: String,
    isPersian: Boolean,
    onSelectApp: (String) -> Unit,
    onCommitSignature: (TeachModeAppSignature) -> Unit,
    onResetSignature: (String) -> Unit,
    onResetAllSignatures: (() -> Unit)? = null,
    onNotify: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    var showImportDialog by remember { mutableStateOf(false) }
    var showConfirmOnDeviceDialog by remember { mutableStateOf(false) }
    var showResetAllConfirm by remember { mutableStateOf(false) }
    var activeStatusFilter by remember { mutableStateOf(TeachModeStatusFilter.ALL) }

    val selectedProfile = installedApps.firstOrNull { it.id == selectedAppId }
        ?: installedApps.firstOrNull()
        ?: return

    val activeSignature = remember(selectedProfile) {
        TeachModeRegistry.getSignatureForApp(selectedProfile)
    }

    val signaturesByAppId = remember(installedApps, activeSignature) {
        installedApps.associate { app ->
            app.id to TeachModeRegistry.getSignatureForApp(app)
        }
    }
    val importedCount = signaturesByAppId.values.count { TeachModeRegistry.isImportedUnverifiedSignature(it) }
    val uncalibratedCount = signaturesByAppId.values.count { !it.isUserCalibrated }
    val calibratedCount = signaturesByAppId.values.count { it.isUserCalibrated }
    val filteredApps = remember(installedApps, signaturesByAppId, activeStatusFilter) {
        when (activeStatusFilter) {
            TeachModeStatusFilter.ALL -> installedApps
            TeachModeStatusFilter.IMPORTED -> installedApps.filter { app ->
                signaturesByAppId[app.id]?.let { TeachModeRegistry.isImportedUnverifiedSignature(it) } == true
            }
            TeachModeStatusFilter.UNCALIBRATED -> installedApps.filter { app ->
                signaturesByAppId[app.id]?.isUserCalibrated == false
            }
            TeachModeStatusFilter.CALIBRATED -> installedApps.filter { app ->
                signaturesByAppId[app.id]?.isUserCalibrated == true
            }
        }
    }

    var activeWizardStepIdx by remember { mutableIntStateOf(0) }
    val wizardSteps = TeachWizardStep.entries
    val currentStep = wizardSteps[activeWizardStepIdx.coerceIn(0, wizardSteps.lastIndex)]

    // Editable state synced with selected app's signature
    var primaryInputId by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.primaryInputSelector)
    }
    var fallbackInputsText by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.fallbackInputSelectors.joinToString(", "))
    }
    var inputHintsText by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.inputHintKeywords.joinToString(", "))
    }
    var injectionStrategy by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.injectionStrategy)
    }

    var primarySendId by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.primarySendSelector)
    }
    var fallbackSendsText by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.fallbackSendSelectors.joinToString(", "))
    }
    var sendDescriptionsText by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.sendContentDescriptions.joinToString(", "))
    }
    var sendAnchorStrategy by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.sendAnchorStrategy)
    }

    var primaryResponseId by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.primaryResponseSelector)
    }
    var busyIndicatorsText by remember(selectedProfile.id, activeSignature) {
        mutableStateOf(activeSignature.generatingBusyIndicators.joinToString(", "))
    }
    var stabilityWindowMs by remember(selectedProfile.id, activeSignature) {
        mutableLongStateOf(activeSignature.stabilityWindowMs)
    }

    var verificationReport by remember(selectedProfile.id) {
        mutableStateOf<TeachSignatureVerificationReport?>(null)
    }

    val liveSnapshot = WorkflowAccessibilityService.latestSnapshot.value
    val discoveredCandidates = remember(selectedProfile.id, liveSnapshot) {
        TeachModeRegistry.buildCandidateNodesForApp(selectedProfile, liveSnapshot)
    }

    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teach_mode_registry_component"),
        accentColor = VoidemSecondaryAccent
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) {
                            "نگاشت هوشمند اپلیکیشن‌ها"
                        } else {
                            "TeachModeRegistry • Input Field & Send Button Mapper"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) {
                            "شناسایی خودکار فیلد ورودی، دکمه ارسال و کادر پاسخ در اپ‌های هوش مصنوعی"
                        } else {
                            "Multi-strategy View ID, ContentDescription & relative sibling mapping for AI apps"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }

                val isUnverified = !activeSignature.isUserCalibrated &&
                    (activeSignature.confidencePercent < 80 ||
                        activeSignature.lastVerifiedTimestamp.contains("Unverified", ignoreCase = true))
                val badgeAccent = when {
                    activeSignature.isUserCalibrated -> VoidemSuccess
                    isUnverified -> VoidemWarning
                    else -> VoidemPrimaryAccent
                }
                Surface(
                    modifier = Modifier.testTag("teach_registry_status_badge"),
                    shape = RoundedCornerShape(10.dp),
                    color = badgeAccent.copy(alpha = 0.16f),
                    border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, badgeAccent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = when {
                            activeSignature.isUserCalibrated -> {
                                if (isPersian) "کالیبره • ${activeSignature.confidencePercent}٪" else "CALIBRATED • ${activeSignature.confidencePercent}%"
                            }
                            isUnverified -> {
                                if (isPersian) "تأییدنشده • ${activeSignature.confidencePercent}٪" else "UNVERIFIED • ${activeSignature.confidencePercent}%"
                            }
                            else -> {
                                if (isPersian) "تاییدشده • ${activeSignature.confidencePercent}٪" else "VERIFIED • ${activeSignature.confidencePercent}%"
                            }
                        },
                        color = badgeAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 0. Status filter row (All / Imported / Uncalibrated / Calibrated)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "filter_all") {
                    FilterChip(
                        selected = activeStatusFilter == TeachModeStatusFilter.ALL,
                        onClick = { activeStatusFilter = TeachModeStatusFilter.ALL },
                        label = {
                            Text(
                                text = if (isPersian) "همه (${installedApps.size})" else "All (${installedApps.size})",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("teach_filter_all")
                    )
                }
                item(key = "filter_imported") {
                    FilterChip(
                        selected = activeStatusFilter == TeachModeStatusFilter.IMPORTED,
                        onClick = { activeStatusFilter = TeachModeStatusFilter.IMPORTED },
                        label = {
                            Text(
                                text = if (isPersian) "واردشده ($importedCount)" else "Imported ($importedCount)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemWarning.copy(alpha = 0.22f),
                            selectedLabelColor = VoidemWarning
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("teach_filter_imported")
                    )
                }
                item(key = "filter_uncalibrated") {
                    FilterChip(
                        selected = activeStatusFilter == TeachModeStatusFilter.UNCALIBRATED,
                        onClick = { activeStatusFilter = TeachModeStatusFilter.UNCALIBRATED },
                        label = {
                            Text(
                                text = if (isPersian) "تأییدنشده ($uncalibratedCount)" else "Uncalibrated ($uncalibratedCount)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("teach_filter_uncalibrated")
                    )
                }
                item(key = "filter_calibrated") {
                    FilterChip(
                        selected = activeStatusFilter == TeachModeStatusFilter.CALIBRATED,
                        onClick = { activeStatusFilter = TeachModeStatusFilter.CALIBRATED },
                        label = {
                            Text(
                                text = if (isPersian) "کالیبره ($calibratedCount)" else "Calibrated ($calibratedCount)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemSuccess.copy(alpha = 0.22f),
                            selectedLabelColor = VoidemSuccess
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("teach_filter_calibrated")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 1. Target AI App Selector Row
            if (filteredApps.isEmpty()) {
                Text(
                    text = if (isPersian) {
                        "هیچ اپلیکیشنی با این فیلتر یافت نشد."
                    } else {
                        "No apps match the selected calibration filter."
                    },
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .testTag("teach_filter_empty_text")
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredApps, key = { it.id }) { app ->
                        val isSelected = app.id == selectedProfile.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectApp(app.id)
                            },
                            label = {
                                Text(
                                    text = "${app.name} (${app.selectorConfidence}%)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoidemSecondaryAccent.copy(alpha = 0.26f),
                                selectedLabelColor = VoidemPrimaryText
                            ),
                            modifier = Modifier.testTag("teach_registry_app_${app.id}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Active App Summary Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VoidemSurfaceElevated,
                border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedProfile.name} • ${selectedProfile.packageName}",
                            color = VoidemPrimaryAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "روش تزریق: ${injectionStrategy.titleFa} • پایداری: ${stabilityWindowMs}ms"
                            } else {
                                "Strategy: [${injectionStrategy.badge}] -> [${sendAnchorStrategy.badge}] • Stability: ${stabilityWindowMs}ms"
                            },
                            color = VoidemMutedText,
                            fontSize = 10.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    val isTimestampUnverified = !activeSignature.isUserCalibrated &&
                        (activeSignature.confidencePercent < 80 ||
                            activeSignature.lastVerifiedTimestamp.contains("Unverified", ignoreCase = true))
                    Text(
                        text = activeSignature.lastVerifiedTimestamp,
                        color = if (isTimestampUnverified) VoidemWarning else VoidemSuccess,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. 4-Step Interactive Teach Wizard Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                wizardSteps.forEachIndexed { idx, step ->
                    val selected = idx == activeWizardStepIdx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeWizardStepIdx = idx
                            }
                            .testTag("teach_wizard_step_${idx + 1}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) VoidemPrimaryAccent.copy(alpha = 0.16f) else VoidemSurfaceElevated,
                        border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, if (selected) VoidemPrimaryAccent else VoidemBorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (isPersian) "گام ${step.stepIndex}" else "STEP ${step.stepIndex}",
                                color = if (selected) VoidemPrimaryAccent else VoidemMutedText,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = when (idx) {
                                    0 -> if (isPersian) "فیلد ورودی" else "Input Field"
                                    1 -> if (isPersian) "دکمه ارسال" else "Send Btn"
                                    2 -> if (isPersian) "باکس پاسخ" else "Response"
                                    else -> if (isPersian) "تست و ثبت" else "Verify"
                                },
                                color = if (selected) VoidemPrimaryText else VoidemSecondaryText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isPersian) currentStep.instructionFa else currentStep.instructionEn,
                color = VoidemSecondaryText,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 3. Step-Specific Interactive Mapper Body
            when (currentStep) {
                TeachWizardStep.MAP_INPUT_FIELD -> {
                    val inputCandidates = discoveredCandidates.filter { it.nodeRole == "INPUT" }
                    Text(
                        text = if (isPersian) {
                            "کاندیداهای شناسایی‌شده فیلد ورودی (با لمس هر نود، شناسه آن جایگزین می‌شود):"
                        } else {
                            "Discovered Input Field Candidates (Tap a node to bind its View ID):"
                        },
                        color = VoidemPrimaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    inputCandidates.forEach { cand ->
                        CandidateNodePickerRow(
                            candidate = cand,
                            isBound = primaryInputId == cand.viewIdResourceName,
                            isPersian = isPersian,
                            onBind = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                primaryInputId = cand.viewIdResourceName
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    OutlinedTextField(
                        value = primaryInputId,
                        onValueChange = { primaryInputId = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teach_primary_input_field"),
                        label = {
                            Text(
                                text = if (isPersian) "شناسه اصلی فیلد ورودی (Primary Input View ID)" else "Primary Input View ID",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = fallbackInputsText,
                        onValueChange = { fallbackInputsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                text = if (isPersian) "شناسه‌های جایگزین (Fallback View IDs - جداشده با کاما)" else "Fallback Input View IDs (comma-separated)",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = inputHintsText,
                        onValueChange = { inputHintsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                text = if (isPersian) "کلیدواژه‌های Hint / Placeholder فیلد ورودی" else "Input Hint / Placeholder Keywords",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isPersian) "استراتژی تزریق پرامپت:" else "Prompt Injection Strategy:",
                        color = VoidemPrimaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PromptInjectionStrategy.entries, key = { it.name }) { strat ->
                            FilterChip(
                                selected = injectionStrategy == strat,
                                onClick = { injectionStrategy = strat },
                                label = {
                                    Text(
                                        text = if (isPersian) strat.titleFa else strat.titleEn,
                                        fontSize = 10.sp
                                    )
                                }
                            )
                        }
                    }
                }

                TeachWizardStep.MAP_SEND_BUTTON -> {
                    val sendCandidates = discoveredCandidates.filter { it.nodeRole == "SEND" }
                    Text(
                        text = if (isPersian) {
                            "کاندیداهای دکمه ارسال (Send Button Nodes):"
                        } else {
                            "Discovered Send Button Candidates (Tap to bind):"
                        },
                        color = VoidemPrimaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    sendCandidates.forEach { cand ->
                        CandidateNodePickerRow(
                            candidate = cand,
                            isBound = primarySendId == cand.viewIdResourceName,
                            isPersian = isPersian,
                            onBind = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                primarySendId = cand.viewIdResourceName
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    OutlinedTextField(
                        value = primarySendId,
                        onValueChange = { primarySendId = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teach_primary_send_field"),
                        label = {
                            Text(
                                text = if (isPersian) "شناسه اصلی دکمه ارسال (Primary Send Button View ID)" else "Primary Send Button View ID",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = fallbackSendsText,
                        onValueChange = { fallbackSendsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                text = if (isPersian) "شناسه‌های جایگزین دکمه ارسال (Fallback Send IDs)" else "Fallback Send Button View IDs",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = sendDescriptionsText,
                        onValueChange = { sendDescriptionsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                text = if (isPersian) "برچسب‌های ContentDescription دکمه ارسال (Send, Submit, ارسال)" else "Send Button ContentDescriptions (comma-separated)",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isPersian) "الگوی مکان‌یابی نسبی دکمه ارسال:" else "Send Button Relative Anchor Strategy:",
                        color = VoidemPrimaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SendButtonAnchorStrategy.entries, key = { it.name }) { strat ->
                            FilterChip(
                                selected = sendAnchorStrategy == strat,
                                onClick = { sendAnchorStrategy = strat },
                                label = {
                                    Text(
                                        text = if (isPersian) strat.titleFa else strat.titleEn,
                                        fontSize = 10.sp
                                    )
                                }
                            )
                        }
                    }
                }

                TeachWizardStep.MAP_RESPONSE_AND_STABILITY -> {
                    val respCandidates = discoveredCandidates.filter { it.nodeRole == "RESPONSE" }
                    respCandidates.forEach { cand ->
                        CandidateNodePickerRow(
                            candidate = cand,
                            isBound = primaryResponseId == cand.viewIdResourceName,
                            isPersian = isPersian,
                            onBind = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                primaryResponseId = cand.viewIdResourceName
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    OutlinedTextField(
                        value = primaryResponseId,
                        onValueChange = { primaryResponseId = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teach_primary_response_field"),
                        label = {
                            Text(
                                text = if (isPersian) "شناسه باکس پیام دستیار (Response Container View ID)" else "Response Container View ID",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = busyIndicatorsText,
                        onValueChange = { busyIndicatorsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                text = if (isPersian) "نشانگرهای در حال تولید پاسخ (Stop generating, Thinking...)" else "Busy / Generating Indicators (comma-separated)",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isPersian) {
                            "پنجره پایداری پایان پاسخ (Stability Window): ${stabilityWindowMs}ms"
                        } else {
                            "Response Stability Window: ${stabilityWindowMs}ms"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1500L, 1800L, 2100L, 2500L).forEach { windowMs ->
                            FilterChip(
                                selected = stabilityWindowMs == windowMs,
                                onClick = { stabilityWindowMs = windowMs },
                                label = {
                                    Text(
                                        text = "${windowMs}ms",
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            )
                        }
                    }
                }

                TeachWizardStep.VERIFY_AND_COMMIT -> {
                    val liveRoot = WorkflowAccessibilityService.instance?.rootInActiveWindow
                    val report = verificationReport ?: TeachModeRegistry.verifySignature(selectedProfile, liveRoot)

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated,
                        border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemSuccess.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isPersian) {
                                    "گزارش راستی‌آزمایی نگاشت TeachModeRegistry (${report.overallConfidence}%)"
                                } else {
                                    "TeachModeRegistry Verification Report (${report.overallConfidence}%)"
                                },
                                color = VoidemSuccess,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "• Input Resolver: ${if (report.inputResolutionPassed) "PASS" else "WARN"} -> ${report.matchedInputCriterion}",
                                color = VoidemPrimaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = "• Send Resolver: ${if (report.sendResolutionPassed) "PASS" else "WARN"} -> ${report.matchedSendCriterion}",
                                color = VoidemPrimaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = "• Stability Gate: ${stabilityWindowMs}ms quiet window (${busyIndicatorsText.take(40)})",
                                color = VoidemPrimaryAccent,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isPersian) report.diagnosticSummaryFa else report.diagnosticSummaryEn,
                                color = VoidemSecondaryText,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = VoidemBorderSubtle)
            Spacer(modifier = Modifier.height(10.dp))

            // 4. Primary Action Row: Dry-Run Verify | Save & Commit to TeachModeRegistry | Export JSON | Reset
            val buildUpdatedSignature = {
                val nowStr = DevenDateFormats.nowTime()
                activeSignature.copy(
                    primaryInputSelector = primaryInputId.trim().ifEmpty { activeSignature.primaryInputSelector },
                    fallbackInputSelectors = fallbackInputsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    inputHintKeywords = inputHintsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    injectionStrategy = injectionStrategy,
                    primarySendSelector = primarySendId.trim().ifEmpty { activeSignature.primarySendSelector },
                    fallbackSendSelectors = fallbackSendsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    sendContentDescriptions = sendDescriptionsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    sendAnchorStrategy = sendAnchorStrategy,
                    primaryResponseSelector = primaryResponseId.trim().ifEmpty { activeSignature.primaryResponseSelector },
                    generatingBusyIndicators = busyIndicatorsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    stabilityWindowMs = stabilityWindowMs,
                    confidencePercent = 99,
                    isUserCalibrated = true,
                    lastVerifiedTimestamp = "Calibrated $nowStr"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val updated = buildUpdatedSignature()
                        TeachModeRegistry.saveSignature(updated)
                        val liveRoot = WorkflowAccessibilityService.instance?.rootInActiveWindow
                        verificationReport = TeachModeRegistry.verifySignature(selectedProfile, liveRoot)
                        activeWizardStepIdx = 3
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("verify_teach_signature_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = if (L.isDarkTheme) BorderStroke(0.5.dp, VoidemPrimaryAccent.copy(alpha = 0.45f)) else BorderStroke(1.dp, VoidemPrimaryAccent)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = if (isPersian) "اجرای تست نگاشت" else "Run verify test",
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "تست نگاشت" else "Dry-Run Verify",
                        color = VoidemPrimaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val updated = buildUpdatedSignature()
                        onCommitSignature(updated)
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("save_teach_mode_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = if (isPersian) "ذخیره نگاشت" else "Save mapping",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) {
                            "ذخیره در رجیستری"
                        } else {
                            "Commit to Registry"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val json = TeachModeRegistry.exportSignatureAsJson(buildUpdatedSignature())
                        clipboard.setText(AnnotatedString(json))
                        onNotify(
                            if (isPersian) {
                                "طرحواره JSON امضای نگاشت برای ${selectedProfile.name} کپی شد."
                            } else {
                                "Exported TeachModeRegistry JSON schema for ${selectedProfile.name}."
                            }
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = if (L.isDarkTheme) BorderStroke(0.5.dp, VoidemNeonCyan.copy(alpha = 0.45f)) else BorderStroke(1.dp, VoidemNeonCyan)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = if (isPersian) "کپی خروجی JSON" else "Copy JSON export",
                        tint = VoidemNeonCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "خروجی JSON" else "Export JSON",
                        color = VoidemNeonCyan,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetSignature(selectedProfile.id)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("teach_reset_calibration_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = if (L.isDarkTheme) BorderStroke(0.5.dp, VoidemWarning.copy(alpha = 0.45f)) else BorderStroke(1.dp, VoidemWarning)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = if (isPersian) "بازنشانی به پیش‌فرض" else "Reset default",
                        tint = VoidemWarning,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val resetLabel = when {
                        selectedProfile.id == "app_kimi" && activeSignature.isUserCalibrated -> {
                            if (isPersian) "بازنشانی کالیبراسیون Kimi" else "Reset Kimi Calibration"
                        }
                        else -> if (isPersian) "بازنشانی" else "Reset Default"
                    }
                    Text(
                        text = resetLabel,
                        color = VoidemWarning,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showImportDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("teach_import_json_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = if (L.isDarkTheme) BorderStroke(0.5.dp, VoidemPrimaryAccent.copy(alpha = 0.55f)) else BorderStroke(1.dp, VoidemPrimaryAccent)
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = if (isPersian) "ورود JSON" else "Import JSON",
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "ورود JSON" else "Import JSON",
                        color = VoidemPrimaryAccent,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!activeSignature.isUserCalibrated) {
                    val isImported = TeachModeRegistry.isImportedUnverifiedSignature(activeSignature)
                    val confirmAccent = if (isImported) VoidemSuccess else VoidemNeonCyan
                    OutlinedButton(
                        onClick = { showConfirmOnDeviceDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("teach_confirm_on_device_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, confirmAccent.copy(alpha = if (L.isDarkTheme) 0.7f else 1f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = if (isPersian) "تأیید روی دستگاه" else "Confirm on device",
                            tint = confirmAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPersian) "تأیید روی دستگاه" else "Confirm On Device",
                            color = confirmAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val bundleJson = TeachModeRegistry.exportAllSignaturesAsJsonBundle(installedApps)
                        clipboard.setText(AnnotatedString(bundleJson))
                        onNotify(
                            if (isPersian) {
                                "نسخه پشتیبان JSON همه ${installedApps.size} اپلیکیشن کپی شد."
                            } else {
                                "Copied JSON backup bundle for all ${installedApps.size} apps."
                            }
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("teach_export_all_json_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = if (L.isDarkTheme) BorderStroke(0.5.dp, VoidemNeonCyan.copy(alpha = 0.5f)) else BorderStroke(1.dp, VoidemNeonCyan)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = if (isPersian) "خروجی JSON همه برنامه‌ها" else "Export all JSON",
                        tint = VoidemNeonCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "خروجی JSON همه" else "Export All JSON",
                        color = VoidemNeonCyan,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { showResetAllConfirm = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("teach_reset_all_calibrations_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = if (L.isDarkTheme) BorderStroke(0.5.dp, VoidemWarning.copy(alpha = 0.5f)) else BorderStroke(1.dp, VoidemWarning)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = if (isPersian) "بازنشانی همه" else "Reset all calibrations",
                        tint = VoidemWarning,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "بازنشانی همه" else "Reset All",
                        color = VoidemWarning,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showConfirmOnDeviceDialog) {
        TeachModeConfirmOnDeviceDialog(
            signature = activeSignature,
            isPersian = isPersian,
            onConfirmCalibrated = { confirmed ->
                showConfirmOnDeviceDialog = false
                onCommitSignature(confirmed)
                onNotify(
                    if (isPersian) {
                        "امضای «${confirmed.appName}» روی این دستگاه تأیید و کالیبره شد (۹۶٪)."
                    } else {
                        "Confirmed ${confirmed.appName} selectors on this device (CALIBRATED • 96%)."
                    }
                )
            },
            onDismiss = { showConfirmOnDeviceDialog = false }
        )
    }

    if (showImportDialog) {
        TeachModeImportJsonDialog(
            selectedAppId = selectedProfile.id,
            selectedAppName = selectedProfile.name,
            selectedPackageName = selectedProfile.packageName,
            isPersian = isPersian,
            onImportValidatedSignature = { imported ->
                onCommitSignature(imported)
                showImportDialog = false
                onNotify(
                    if (isPersian) {
                        "امضای «${imported.appName}» به‌عنوان برآورد تأییدنشده (۴۵٪) وارد شد. پیش از استفاده روی دستگاه تأیید کنید."
                    } else {
                        "Imported ${imported.appName} selectors as Unverified Estimate (45%). Confirm on device before calibrating."
                    }
                )
            },
            onDismiss = { showImportDialog = false }
        )
    }

    if (showResetAllConfirm) {
        AlertDialog(
            onDismissRequest = { showResetAllConfirm = false },
            title = {
                Text(
                    text = if (isPersian) "بازنشانی همه کالیبراسیون‌ها؟" else "Reset All Calibrations?",
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isPersian) {
                        "همه تنظیمات Teach Mode به برآورد تأییدنشده (۴۵٪) بازنشانی می‌شوند."
                    } else {
                        "All saved Teach Mode overrides will revert to Unverified Estimate (45%)."
                    },
                    fontFamily = AppFontFamily,
                    fontSize = 12.5.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetAllConfirm = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (onResetAllSignatures != null) {
                            onResetAllSignatures()
                        } else {
                            TeachModeRegistry.resetAllSignaturesToDefault()
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("teach_reset_all_confirm_button")
                ) {
                    Text(
                        text = if (isPersian) "تأیید بازنشانی" else "Reset All",
                        color = VoidemWarning,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetAllConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(text = if (isPersian) "انصراف" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun CandidateNodePickerRow(
    candidate: DiscoveredUiNodeCandidate,
    isBound: Boolean,
    isPersian: Boolean,
    onBind: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onBind() },
        shape = RoundedCornerShape(10.dp),
        color = if (isBound) VoidemSuccess.copy(alpha = 0.14f) else VoidemSurfaceElevated,
        border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, if (isBound) VoidemSuccess else VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.viewIdResourceName,
                    color = if (isBound) VoidemSuccess else VoidemPrimaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoFontFamily
                )
                Text(
                    text = "${candidate.className.substringAfterLast(".")} • ${candidate.contentDescription} • ${candidate.boundsSummary}",
                    color = VoidemMutedText,
                    fontSize = 9.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isBound) Icons.Default.CheckCircle else Icons.Default.TouchApp,
                    contentDescription = if (isBound) {
                        if (isPersian) "نود متصل شده" else "Node bound"
                    } else {
                        if (isPersian) "انتخاب نود" else "Select node"
                    },
                    tint = if (isBound) VoidemSuccess else VoidemPrimaryAccent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isBound) {
                        if (isPersian) "متصل" else "BOUND"
                    } else {
                        if (isPersian) "انتخاب" else "BIND"
                    },
                    color = if (isBound) VoidemSuccess else VoidemPrimaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }
        }
    }
}
