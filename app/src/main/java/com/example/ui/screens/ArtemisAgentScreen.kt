package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.artemis.ArtemisMissionPreset
import com.example.artemis.ArtemisOriginSource
import com.example.artemis.ArtemisPendingApproval
import com.example.artemis.ArtemisRiskLevel
import com.example.artemis.ArtemisSessionPhase
import com.example.artemis.ArtemisSessionState
import com.example.artemis.ArtemisStepRecord
import com.example.models.AppScreen
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.VoidemBadge
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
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
import com.example.viewmodel.MainViewModel

@Composable
fun ArtemisAgentScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val artemis by viewModel.artemisState.collectAsStateWithLifecycle()
    val presets = viewModel.artemisMissionPresets
    val context = LocalContext.current
    val isPersian = state.isPersian

    var goalInput by rememberSaveable { mutableStateOf(artemis.goal) }
    var showA11yDisclosureDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshArtemisAccessibilityStatus()
    }
    val reversedSteps = remember(artemis.steps) { artemis.steps.reversed() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("artemis_agent_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Tactical Hero & Accessibility + Hybrid Vision Perception Status Card
        item(key = "artemis_hero_status") {
            ArtemisHeroStatusCard(
                artemis = artemis,
                isPersian = isPersian,
                onRefreshStatus = { viewModel.refreshArtemisAccessibilityStatus() },
                onOpenA11ySettings = { showA11yDisclosureDialog = true },
                onToggleAutoSave = { enabled -> viewModel.setArtemisAutoSaveAsSkill(enabled) }
            )
        }

        // 2. Mission Goal Composer + Presets
        item(key = "artemis_goal_composer") {
            ArtemisMissionComposerCard(
                goalInput = goalInput,
                onGoalChange = { goalInput = it },
                artemis = artemis,
                presets = presets,
                isPersian = isPersian,
                onLaunchMission = {
                    val trimmed = goalInput.trim()
                    if (trimmed.isNotEmpty()) {
                        viewModel.startArtemisMission(
                            goal = trimmed,
                            origin = ArtemisOriginSource.ARTEMIS_SCREEN,
                            context = context
                        )
                    }
                },
                onPause = { viewModel.pauseArtemisMission() },
                onResume = { viewModel.resumeArtemisMission() },
                onStop = { viewModel.stopArtemisMission() }
            )
        }

        // 3. Prominent Sensitive Action Approval Gate (when paused on sensitive action)
        item(key = "artemis_approval_gate") {
            AnimatedVisibility(
                visible = artemis.phase == ArtemisSessionPhase.AWAITING_APPROVAL && artemis.pendingApproval != null,
                enter = fadeIn(spring()) + expandVertically(spring()),
                exit = fadeOut() + shrinkVertically()
            ) {
                artemis.pendingApproval?.let { pending ->
                    ArtemisSensitiveApprovalCard(
                        pending = pending,
                        isPersian = isPersian,
                        onApprove = { viewModel.approvePendingArtemisAction() },
                        onRejectReplan = {
                            viewModel.rejectPendingArtemisAction(
                                if (isPersian) "کاربر اقدام حساس را رد کرد." else "User rejected sensitive step."
                            )
                        },
                        onAbort = { viewModel.abortPendingArtemisAction() }
                    )
                }
            }
        }

        // 4. Transparent Real Error Banner
        item(key = "artemis_error_section") {
            AnimatedVisibility(
                visible = !artemis.errorMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                ArtemisErrorBannerCard(
                    errorMessage = artemis.errorMessage.orEmpty(),
                    accessibilityConnected = artemis.accessibilityConnected,
                    isPersian = isPersian,
                    onOpenSettings = { showA11yDisclosureDialog = true },
                    onRetry = {
                        val targetGoal = goalInput.trim().ifBlank { artemis.goal }
                        if (targetGoal.isNotBlank()) {
                            viewModel.startArtemisMission(
                                goal = targetGoal,
                                origin = ArtemisOriginSource.ARTEMIS_SCREEN,
                                context = context
                            )
                        }
                    }
                )
            }
        }

        // 5. Completion Summary + Auto/1-Tap Promote to Reusable Skill
        item(key = "artemis_completion_section") {
            AnimatedVisibility(
                visible = artemis.phase == ArtemisSessionPhase.COMPLETED || artemis.finalOutput.isNotBlank(),
                enter = fadeIn(spring()) + expandVertically(spring()),
                exit = fadeOut() + shrinkVertically()
            ) {
                ArtemisCompletionCard(
                    artemis = artemis,
                    isPersian = isPersian,
                    onSaveAsSkill = { viewModel.saveCurrentArtemisTraceAsSkill() },
                    onOpenSkillStudio = { viewModel.selectScreen(AppScreen.SKILL_RECORDER) }
                )
            }
        }

        // 6. Live ReAct Step-by-Step Timeline Header
        item(key = "artemis_timeline_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPersian) "خط زمانی زنده گام‌های آرتمیس" else "Live Artemis ReAct Trace",
                    color = VoidemPrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                VoidemBadge(
                    text = if (isPersian) {
                        "${artemis.steps.size}/${artemis.maxSteps} گام"
                    } else {
                        "${artemis.steps.size}/${artemis.maxSteps} STEPS"
                    },
                    color = if (artemis.phase.isActive) VoidemNeonCyan else VoidemPrimaryAccent
                )
            }
        }

        if (artemis.steps.isEmpty()) {
            item(key = "artemis_empty_trace") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VoidemSurface,
                    border = BorderStroke(0.5.dp, VoidemBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("artemis_empty_trace_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = if (isPersian) {
                                "آرتمیس آماده کنترل کامل گوشی و اپ‌های هوش مصنوعی است"
                            } else {
                                "Artemis is ready to control your phone & AI apps"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "هدفی بنویسید یا از کنسول اصلی دستور /artemis را بزنید. آرتمیس در هر گام درخت صفحه + اسکرین‌شات را با Gemini 4 تحلیل کرده، کارهای عادی را خودکار انجام می‌دهد و فقط برای کارهای حساس از شما تأیید می‌گیرد."
                            } else {
                                "Enter a goal above or use /artemis from the main console. Artemis perceives both the live UI tree and screenshot via Gemini 4, executes safe actions autonomously, and pauses only for sensitive actions."
                            },
                            color = VoidemSecondaryText,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        } else {
            items(
                items = reversedSteps,
                key = { "artemis_step_${artemis.sessionId}_${it.stepNumber}" }
            ) { step ->
                ArtemisStepTimelineCard(step = step, isPersian = isPersian)
            }
        }
    }

    if (showA11yDisclosureDialog) {
        AccessibilityDisclosureDialog(
            isPersian = isPersian,
            initiallyAccepted = state.accessibilityDisclosureAccepted,
            onAcceptAndContinue = {
                showA11yDisclosureDialog = false
                viewModel.markAccessibilityDisclosureAccepted()
                viewModel.openAccessibilitySettingsForArtemis(context)
            },
            onDismiss = { showA11yDisclosureDialog = false }
        )
    }
}

@Composable
private fun ArtemisHeroStatusCard(
    artemis: ArtemisSessionState,
    isPersian: Boolean,
    onRefreshStatus: () -> Unit,
    onOpenA11ySettings: () -> Unit,
    onToggleAutoSave: (Boolean) -> Unit
) {
    val phaseAccent = when (artemis.phase) {
        ArtemisSessionPhase.AWAITING_APPROVAL -> VoidemWarning
        ArtemisSessionPhase.ERROR -> VoidemDanger
        ArtemisSessionPhase.COMPLETED -> VoidemSuccess
        ArtemisSessionPhase.STOPPED -> VoidemSecondaryText
        ArtemisSessionPhase.PERCEIVING,
        ArtemisSessionPhase.REASONING,
        ArtemisSessionPhase.ACTING -> VoidemNeonCyan
        ArtemisSessionPhase.PAUSED -> VoidemWarning
        ArtemisSessionPhase.IDLE -> VoidemPrimaryAccent
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VoidemSurface,
        border = BorderStroke(1.dp, phaseAccent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artemis_a11y_status_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            phaseAccent.copy(alpha = 0.14f),
                            VoidemSurface,
                            VoidemPrimaryAccent.copy(alpha = 0.06f)
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(phaseAccent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = if (isPersian) "ایجنت آرتمیس" else "Artemis Agent",
                            tint = phaseAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isPersian) "ایجنت آرتمیس • کنترل سراسری گوشی" else "Artemis • OS-Control Agent",
                            color = VoidemPrimaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPersian) artemis.phase.titleFa else artemis.phase.titleEn,
                            color = phaseAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                IconButton(
                    onClick = onRefreshStatus,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("artemis_refresh_status_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = if (isPersian) "بروزرسانی وضعیت" else "Refresh Status",
                        tint = VoidemSecondaryText
                    )
                }
            }

            // Perception + Safety Badges Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    VoidemBadge(
                        text = if (artemis.accessibilityConnected) {
                            if (isPersian) "دسترسی‌پذیری متصل" else "A11Y LIVE"
                        } else {
                            if (isPersian) "دسترسی‌پذیری غیرفعال" else "A11Y OFF"
                        },
                        color = if (artemis.accessibilityConnected) VoidemSuccess else VoidemDanger
                    )
                }
                item {
                    VoidemBadge(
                        text = if (artemis.hybridVisionAvailable) {
                            "VISION + UI TREE • GEMINI 4"
                        } else {
                            "UI TREE • GEMINI 4"
                        },
                        color = VoidemNeonCyan
                    )
                }
                item {
                    VoidemBadge(
                        text = if (isPersian) "ایمنی: تأیید فقط کارهای حساس" else "GUARD: SENSITIVE ONLY",
                        color = VoidemWarning
                    )
                }
                if (artemis.unifiedDispatchCount > 0) {
                    item {
                        VoidemBadge(
                            text = if (isPersian) {
                                "${artemis.unifiedDispatchCount} عملیات یکپارچه"
                            } else {
                                "${artemis.unifiedDispatchCount} UNIFIED RUNS"
                            },
                            color = VoidemPrimaryAccent
                        )
                    }
                }
            }

            // Live perception readout when active or after observing a screen
            if (artemis.lastObservedPackage.isNotBlank() || artemis.phase.isActive) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            tint = VoidemNeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = buildString {
                                append(artemis.lastObservedPackage.ifBlank { "Scanning..." })
                                append(" • ")
                                append("${artemis.lastObservedElementCount} nodes")
                                if (artemis.lastHadScreenshot) append(" • Screenshot OK")
                            },
                            color = VoidemSecondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = MonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Accessibility Enable CTA when disabled
            if (!artemis.accessibilityConnected) {
                Button(
                    onClick = onOpenA11ySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("artemis_open_a11y_settings_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessibilityNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPersian) {
                            "فعال‌سازی سرویس دسترسی‌پذیری DEVEN در تنظیمات گوشی"
                        } else {
                            "Enable DEVEN Accessibility Service in Android Settings"
                        },
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }

            // Auto-save successful mission as reusable skill toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "ذخیره خودکار مأموریت موفق به‌عنوان مهارت" else "Auto-save successful runs as Skill",
                        color = VoidemPrimaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) "تبدیل خودکار مسیر آرتمیس به SKILL.md قابل تکرار" else "Compiles trace into parameterized SKILL.md",
                        color = VoidemMutedText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }
                Switch(
                    checked = artemis.autoSaveAsSkill,
                    onCheckedChange = onToggleAutoSave,
                    modifier = Modifier.testTag("artemis_autosave_skill_toggle"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidemOnAccent,
                        checkedTrackColor = VoidemSuccess
                    )
                )
            }
        }
    }
}

@Composable
private fun ArtemisMissionComposerCard(
    goalInput: String,
    onGoalChange: (String) -> Unit,
    artemis: ArtemisSessionState,
    presets: List<ArtemisMissionPreset>,
    isPersian: Boolean,
    onLaunchMission: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = BorderStroke(0.5.dp, VoidemBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isPersian) "فرمان کنترل گوشی و اپلیکیشن‌ها" else "Phone & AI App Mission Directive",
                color = VoidemPrimaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )

            OutlinedTextField(
                value = goalInput,
                onValueChange = onGoalChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("artemis_goal_input"),
                placeholder = {
                    Text(
                        text = if (isPersian) {
                            "مثلاً: ChatGPT را باز کن و درباره بهترین معماری Compose بپرس و جواب را بیار..."
                        } else {
                            "e.g. Open ChatGPT, ask for Jetpack Compose best practices, and extract the reply..."
                        },
                        color = VoidemMutedText,
                        fontSize = 12.5.sp,
                        fontFamily = AppFontFamily
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VoidemPrimaryAccent,
                    unfocusedBorderColor = VoidemBorderSubtle,
                    focusedTextColor = VoidemPrimaryText,
                    unfocusedTextColor = VoidemPrimaryText
                )
            )

            // Quick Mission Presets
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets, key = { it.id }) { preset ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(0.5.dp, VoidemBorderSubtle),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onGoalChange(if (isPersian) preset.goalFa else preset.goalEn)
                            }
                            .testTag("artemis_preset_chip_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isPersian) preset.titleFa else preset.titleEn,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            // Primary Launch + Live Pause / Stop Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onLaunchMission,
                    enabled = goalInput.isNotBlank() && !artemis.phase.isActive,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("artemis_launch_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    if (artemis.phase.isActive && artemis.phase != ArtemisSessionPhase.PAUSED) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = VoidemOnAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (artemis.phase.isActive) {
                            if (isPersian) "در حال اجرا..." else "Running..."
                        } else {
                            if (isPersian) "اجرای آرتمیس" else "Launch Artemis"
                        },
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                }

                if (artemis.phase.isActive) {
                    OutlinedButton(
                        onClick = {
                            if (artemis.phase == ArtemisSessionPhase.PAUSED) onResume() else onPause()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("artemis_pause_resume_btn"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VoidemWarning)
                    ) {
                        Icon(
                            imageVector = if (artemis.phase == ArtemisSessionPhase.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (artemis.phase == ArtemisSessionPhase.PAUSED) "Resume" else "Pause",
                            tint = VoidemWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (artemis.phase == ArtemisSessionPhase.PAUSED) {
                                if (isPersian) "ادامه" else "Resume"
                            } else {
                                if (isPersian) "مکث" else "Pause"
                            },
                            color = VoidemWarning,
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        )
                    }

                    Button(
                        onClick = onStop,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("artemis_stop_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemDanger,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = if (isPersian) "توقف فوری" else "Emergency Stop",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPersian) "توقف" else "Stop",
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtemisSensitiveApprovalCard(
    pending: ArtemisPendingApproval,
    isPersian: Boolean,
    onApprove: () -> Unit,
    onRejectReplan: () -> Unit,
    onAbort: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = VoidemDanger.copy(alpha = 0.10f),
        border = BorderStroke(1.5.dp, VoidemWarning),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artemis_approval_gate_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = VoidemWarning,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (isPersian) {
                        "تأیید اقدام حساس • گام ${pending.stepNumber}"
                    } else {
                        "Confirm Sensitive Action • Step ${pending.stepNumber}"
                    },
                    color = VoidemWarning,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }

            Text(
                text = if (isPersian) {
                    "${pending.actionPlan.actionType.titleFa} — ${pending.targetSummary}"
                } else {
                    "${pending.actionPlan.actionType.titleEn} — ${pending.targetSummary}"
                },
                color = VoidemPrimaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFontFamily
            )

            Text(
                text = if (isPersian) pending.riskReasonFa else pending.riskReasonEn,
                color = VoidemSecondaryText,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                fontFamily = AppFontFamily
            )

            if (pending.actionPlan.thought.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurface
                ) {
                    Text(
                        text = pending.actionPlan.thought,
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApprove,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("artemis_approve_action_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "تأیید همین گام" else "Approve Once",
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onRejectReplan,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("artemis_reject_action_btn"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemWarning)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = VoidemWarning, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "رد و بازبرنامه‌ریزی" else "Reject & Replan",
                        color = VoidemWarning,
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onAbort,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("artemis_abort_action_btn"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.7f))
            ) {
                Icon(Icons.Default.Close, contentDescription = null, tint = VoidemDanger, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPersian) "لغو مأموریت" else "Abort Mission",
                    color = VoidemDanger,
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArtemisErrorBannerCard(
    errorMessage: String,
    accessibilityConnected: Boolean,
    isPersian: Boolean,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VoidemDanger.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artemis_error_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = VoidemDanger,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isPersian) "گزارش خطای زنده آرتمیس" else "Artemis Live Execution Error",
                    color = VoidemDanger,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }
            Text(
                text = errorMessage,
                color = VoidemPrimaryText,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                fontFamily = AppFontFamily
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!accessibilityConnected) {
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPersian) "تنظیمات دسترسی‌پذیری" else "Accessibility Settings", fontFamily = AppFontFamily)
                    }
                }
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("artemis_retry_btn"),
                    border = BorderStroke(1.dp, VoidemDanger)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = VoidemDanger, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPersian) "تلاش مجدد" else "Retry", color = VoidemDanger, fontFamily = AppFontFamily)
                }
            }
        }
    }
}

@Composable
private fun ArtemisCompletionCard(
    artemis: ArtemisSessionState,
    isPersian: Boolean,
    onSaveAsSkill: () -> Unit,
    onOpenSkillStudio: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VoidemSuccess.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artemis_completion_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = VoidemSuccess,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isPersian) "نتیجه مأموریت آرتمیس" else "Artemis Mission Result",
                    color = VoidemSuccess,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }

            if (artemis.finalOutput.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurface
                ) {
                    Text(
                        text = artemis.finalOutput,
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (artemis.savedSkillId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) {
                            "به‌عنوان مهارت ذخیره شد: ${artemis.savedSkillTitle.orEmpty()}"
                        } else {
                            "Saved as reusable skill: ${artemis.savedSkillTitle.orEmpty()}"
                        },
                        color = VoidemSuccess,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenSkillStudio,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("artemis_open_saved_skill_btn"),
                        border = BorderStroke(1.dp, VoidemSuccess)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VoidemSuccess, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPersian) "مشاهده مهارت" else "Open Skill", color = VoidemSuccess, fontFamily = AppFontFamily)
                    }
                }
            } else {
                Button(
                    onClick = onSaveAsSkill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("artemis_save_skill_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPersian) "ذخیره این مسیر به‌عنوان مهارت قابل تکرار" else "Save Trace as Reusable Skill",
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtemisStepTimelineCard(
    step: ArtemisStepRecord,
    isPersian: Boolean
) {
    val accentColor = when {
        !step.executionSuccess -> VoidemDanger
        step.riskLevel == ArtemisRiskLevel.SENSITIVE -> VoidemWarning
        else -> VoidemNeonCyan
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurface,
        border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artemis_step_card_${step.stepNumber}")
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${step.stepNumber}",
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                    }
                    VoidemBadge(text = step.actionType.badge, color = accentColor)
                    if (step.riskLevel == ArtemisRiskLevel.SENSITIVE) {
                        VoidemBadge(
                            text = if (isPersian) "حساس" else "SENSITIVE",
                            color = VoidemWarning
                        )
                    }
                }
                Text(
                    text = "${step.timestamp} • ${step.latencyMs}ms",
                    color = VoidemMutedText,
                    fontSize = 11.sp,
                    fontFamily = MonoFontFamily
                )
            }

            Text(
                text = step.thought,
                color = VoidemPrimaryText,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontFamily = AppFontFamily
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${step.activePackage.ifBlank { "android" }} • ${step.observedElementsCount} nodes" +
                        if (step.hadScreenshot) " • Vision" else " • Tree",
                    color = VoidemMutedText,
                    fontSize = 11.sp,
                    fontFamily = MonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (step.approvalOutcome.isNotBlank()) {
                    VoidemBadge(text = step.approvalOutcome, color = VoidemSecondaryAccent)
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = VoidemSurfaceElevated
            ) {
                Text(
                    text = step.executionDetail.ifBlank { step.actionTargetLabel },
                    color = if (step.executionSuccess) VoidemSecondaryText else VoidemDanger,
                    fontSize = 12.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}
