package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.automation.AccessibilityController
import com.example.models.AppConnectionProtocol
import com.example.models.MainUiState
import com.example.models.SelectorHealthState
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.SimulationNoticeBanner
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.TeachModeRegistryComponent
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemSectionHeader
import com.example.ui.theme.AppFontFamily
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
import com.example.viewmodel.MainViewModel

@Composable
internal fun CouncilTeachAndAutopilotTab(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    topicInput: String
) {
    val context = LocalContext.current
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    var newMacroNameInput by remember { mutableStateOf("") }
    var showA11yDisclosureDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("teach_mode_accessibility_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoidemSectionHeader(
                title = if (isPersian) {
                    "سرویس دسترسی‌پذیری اندروید و آموزش تعاملی (Teach Mode)"
                } else {
                    "ANDROID ACCESSIBILITY AUTOMATION & TEACH MODE"
                },
                icon = Icons.Default.AccessibilityNew,
                badgeText = if (state.accessibilityTelemetry.isServiceEnabled) "A11Y CONNECTED" else "BRIDGE READY",
                accentColor = VoidemSuccess
            )
        }

        // Live Accessibility Service Control & 6-Stage Automation Pipeline Card
        item {
            VoidemPanel(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (state.accessibilityTelemetry.isServiceEnabled) VoidemSuccess else VoidemWarning
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPersian) {
                                    "وضعیت WorkflowAccessibilityService:"
                                } else {
                                    "WorkflowAccessibilityService Status:"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (state.accessibilityTelemetry.isServiceEnabled) {
                                    if (isPersian) "متصل به درخت UI اندروید (تزریق خودکار و استخراج پاسخ فعال)" else "Connected to Android UI Tree (Auto-Inject & Extract Active)"
                                } else {
                                    if (isPersian) "حالت پل هوشمند فعال است • برای کنترل ۱۰۰٪ خودکار، سرویس را در تنظیمات روشن کنید" else "Assisted Bridge Active • Enable service in Android Settings for 100% UI automation"
                                },
                                color = VoidemSecondaryText,
                                fontSize = 11.sp
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (state.accessibilityTelemetry.isServiceEnabled) VoidemSuccess.copy(alpha = 0.18f) else VoidemWarning.copy(alpha = 0.18f),
                            border = BorderStroke(
                                1.dp,
                                if (state.accessibilityTelemetry.isServiceEnabled) VoidemSuccess else VoidemWarning
                            )
                        ) {
                            Text(
                                text = if (state.accessibilityTelemetry.isServiceEnabled) "SERVICE ON" else "ASSISTED MODE",
                                color = if (state.accessibilityTelemetry.isServiceEnabled) VoidemSuccess else VoidemWarning,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isPersian) {
                            "مرحله فعلی ماشین وضعیت: ${state.accessibilityTelemetry.currentStage.labelFa}"
                        } else {
                            "Active Pipeline Stage: ${state.accessibilityTelemetry.currentStage.labelEn}"
                        },
                        color = VoidemPrimaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { state.accessibilityTelemetry.stabilityWindowProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = VoidemSuccess,
                        trackColor = VoidemBorderSubtle
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    if (state.isDeveloperDiagnosticsEnabled) {
                        SimulationNoticeBanner(
                            isPersian = isPersian,
                            detailFa = "دکمه «تست چرخه ۶ مرحله‌ای» صرفاً یک شبیه‌سازی تشخیصی داخلی برای بررسی ماشین وضعیت است و تعامل زنده روی اپ‌های دیگر انجام نمی‌دهد.",
                            detailEn = "The 'Test 6-Stage Flow' trigger runs an internal diagnostic simulation of the state machine without touching external apps.",
                            testTag = "sim_banner_six_stage_sim"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showA11yDisclosureDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("council_open_a11y_settings_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemWarning,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "تنظیمات Accessibility گوشی" else "Android A11Y Settings",
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }

                        if (state.isDeveloperDiagnosticsEnabled) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.runSixStageAutomationSimulationTest()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("run_six_stage_sim_button"),
                                border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "تست چرخه ۶ مرحله‌ای (شبیه‌ساز)" else "Test 6-Stage Flow (Sim)",
                                    color = VoidemPrimaryAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    if (state.isDeveloperDiagnosticsEnabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        SimulationOriginBadge(
                            isPersian = isPersian,
                            labelOverride = if (isPersian) "تست شبیه‌ساز ۶ مرحله‌ای • DEMO" else "6-STAGE SIM • DEMO",
                            testTag = "sim_badge_six_stage_sim"
                        )
                    }
                }
            }
        }

        // 4-Tier Direct Connection Protocol & Multi-App Daisy-Chain Relay
        item {
            VoidemPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("multi_app_daisy_chain_panel"),
                accentColor = VoidemPrimaryAccent
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPersian) {
                                    "🔗 موتور اتصال مستقیم ۴ لایه‌ای و اجرای زنجیره‌ای اپ‌ها (Daisy-Chain Relay)"
                                } else {
                                    "🔗 4-Tier Direct App Bridge & Multi-App Daisy-Chain Relay"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) {
                                    state.activeAppConnectionProtocol.descriptionFa
                                } else {
                                    state.activeAppConnectionProtocol.descriptionEn
                                },
                                color = VoidemSecondaryText,
                                fontSize = 9.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                        VoidemBadge(
                            text = state.activeAppConnectionProtocol.badge,
                            color = VoidemPrimaryAccent
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AppConnectionProtocol.entries, key = { it.name }) { proto ->
                            val selected = state.activeAppConnectionProtocol == proto
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.selectActiveAppConnectionProtocol(proto) }
                                    .testTag("select_protocol_${proto.name.lowercase()}"),
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) VoidemPrimaryAccent.copy(alpha = 0.22f) else VoidemSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) VoidemPrimaryAccent else VoidemBorderSubtle
                                )
                            ) {
                                Text(
                                    text = "${proto.badge} • ${if (isPersian) proto.titleFa.take(18) else proto.titleEn.take(18)}",
                                    color = if (selected) VoidemPrimaryAccent else VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isPersian) {
                            "انتخاب اپ‌های زنجیره خودکار (${state.selectedDaisyChainAppIds.size} اپ در صف):"
                        } else {
                            "Select Mobile Apps in Daisy-Chain Relay (${state.selectedDaisyChainAppIds.size} queued):"
                        },
                        color = VoidemNeonCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.installedAiApps, key = { it.id }) { app ->
                            val inChain = state.selectedDaisyChainAppIds.contains(app.id)
                            val orderIdx = state.selectedDaisyChainAppIds.indexOf(app.id) + 1
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.toggleDaisyChainAppSelection(app.id) }
                                    .testTag("chain_toggle_${app.id}"),
                                shape = RoundedCornerShape(8.dp),
                                color = if (inChain) VoidemSuccess.copy(alpha = 0.2f) else VoidemSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (inChain) VoidemSuccess else VoidemBorderSubtle
                                )
                            ) {
                                Text(
                                    text = if (inChain) "#$orderIdx ${app.name}" else app.name,
                                    color = if (inChain) VoidemSuccess else VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.runMultiAppDaisyChainRelayWithLiveGemini(
                                promptText = topicInput,
                                customAppIds = state.selectedDaisyChainAppIds,
                                context = context
                            )
                        },
                        enabled = !livePipelineState.daisyChainLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("run_multi_app_daisy_chain_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        if (livePipelineState.daisyChainLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = VoidemOnAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(imageVector = Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (livePipelineState.daisyChainLoading) {
                                if (isPersian) "در حال سنتز رله چنداپلیکیشنی با Gemini 4..." else "Synthesizing Multi-App Relay via Gemini 4..."
                            } else {
                                if (isPersian) {
                                    "اجرای رله زنده Gemini 4 بین ${state.selectedDaisyChainAppIds.size} اپ موبایل"
                                } else {
                                    "Run Live Gemini 4 ${state.selectedDaisyChainAppIds.size}-App Daisy-Chain Relay"
                                }
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    livePipelineState.daisyChainError?.let { errMsg ->
                        LiveErrorStrip(
                            message = errMsg,
                            testTag = "daisy_chain_error_banner",
                            onRetry = {
                                viewModel.runMultiAppDaisyChainRelayWithLiveGemini(
                                    promptText = topicInput,
                                    customAppIds = state.selectedDaisyChainAppIds,
                                    context = context
                                )
                            },
                            retryLabel = if (isPersian) "تلاش مجدد" else "Retry",
                            retryTestTag = "daisy_chain_retry_button"
                        )
                    }

                    if (state.latestMultiAppChainRun.hops.isNotEmpty()) {
                        state.latestMultiAppChainRun.hops.forEach { hop ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidemPrimaryAccent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Hop #${hop.hopOrder}: ${hop.appName} (${hop.roleBadge})",
                                        color = VoidemNeonCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${hop.protocolUsed} • ${hop.latencyMs}ms",
                                        color = VoidemSuccess,
                                        fontSize = 8.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Text(
                                    text = "Selector: ${hop.matchedSelector}",
                                    color = VoidemMutedText,
                                    fontSize = 8.sp,
                                    fontFamily = MonoFontFamily
                                )
                                Text(
                                    text = hop.capturedOutputExcerpt,
                                    color = VoidemPrimaryText,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Step-by-Step Mobile App Control Macro Recorder & Player Studio
        item {
            VoidemPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mobile_app_macro_studio_panel"),
                accentColor = VoidemSecondaryAccent
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) {
                                "🎬 استودیوی ضبط و اجرای ماکروهای مرحله‌به‌مرحله کنترل اپ‌ها"
                            } else {
                                "🎬 Step-by-Step Mobile App Control Macro Recorder & Player"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        VoidemBadge(
                            text = "${state.appControlMacros.size} MACROS",
                            color = VoidemSecondaryAccent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newMacroNameInput,
                            onValueChange = { newMacroNameInput = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_macro_name_input"),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "نام ماکروی جدید (مثلاً: ممیزی خودکار جمنای)..." else "New macro title...",
                                    fontSize = 10.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                viewModel.recordAndCreateAppControlMacro(
                                    name = newMacroNameInput.ifBlank { "ماکروی ۶ مرحله‌ای سفارشی" },
                                    targetAppId = state.selectedTeachAppId,
                                    protocol = state.activeAppConnectionProtocol
                                )
                                newMacroNameInput = ""
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("record_new_app_macro_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSecondaryAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = if (isPersian) "ضبط ماکرو" else "Record Macro",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    state.appControlMacros.take(4).forEachIndexed { idx, macro ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(VoidemSurfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, VoidemSecondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) macro.nameFa else macro.nameEn,
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${macro.targetAppName} (${macro.targetPackageName}) • ${macro.steps.size} Steps • Runs: ${macro.runsCount}",
                                        color = VoidemNeonCyan,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.executeAppControlMacro(
                                            macroId = macro.id,
                                            promptOverride = topicInput,
                                            context = context
                                        )
                                    },
                                    modifier = if (idx == 0) {
                                        Modifier.testTag("run_app_control_macro_button")
                                    } else {
                                        Modifier.testTag("run_app_control_macro_${macro.id}")
                                    },
                                    border = BorderStroke(1.dp, VoidemSuccess),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = VoidemSuccess,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = if (isPersian) "اجرای ماکرو" else "Run",
                                        color = VoidemSuccess,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = macro.steps.joinToString(" ➔ ") { it.actionType },
                                color = VoidemSecondaryText,
                                fontSize = 8.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                }
            }
        }

        // Bi-Directional Return Bridge & Live Injection Console
        item {
            VoidemPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bidirectional_return_and_injection_log_panel"),
                accentColor = VoidemSuccess
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) {
                                "🔄 پل دوطرفه بازگشت پاسخ (Share Sheet + Clipboard) و لاگ زنده تزریق"
                            } else {
                                "🔄 Bi-Directional Return Bridge (Share Sheet + Clipboard) & Live Injection Log"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f)
                        )
                        VoidemBadge(
                            text = "${state.directAppInjectionLogs.size} LOGS",
                            color = VoidemSuccess
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.ingestBiDirectionalReturnPayload(
                                    sourceChannel = "AUTO_CLIPBOARD_BRIDGE"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ingest_return_bridge_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) "جذب خودکار از کلیپ‌بورد" else "Auto-Ingest Clipboard",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        if (state.isDeveloperDiagnosticsEnabled) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.ingestBiDirectionalReturnPayload(
                                        sourceChannel = "ANDROID_SHARE_INTENT",
                                        rawText = "Shared from Claude Android App: Clean Architecture state reducer verified with zero race conditions."
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("simulate_share_sheet_return_button"),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, VoidemNeonCyan)
                            ) {
                                Text(
                                    text = if (isPersian) "تست دریافت Share Sheet (آزمایشی)" else "Test Share Sheet (Sim)",
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (state.isDeveloperDiagnosticsEnabled) {
                        SimulationOriginBadge(
                            isPersian = isPersian,
                            labelOverride = if (isPersian) "تست Share Sheet آزمایشی • DEMO" else "SHARE SHEET SIM • DEMO",
                            testTag = "sim_badge_share_sheet_sim"
                        )
                    }

                    state.biDirectionalReturnHistory.take(2).forEach { ret ->
                        Text(
                            text = "📥 [${ret.timestamp}] ${ret.detectedAppName} via ${ret.sourceChannel} (${ret.wordCount}w) ➔ ${ret.routedToSubsystem}",
                            color = VoidemSuccess,
                            fontSize = 9.sp,
                            fontFamily = MonoFontFamily
                        )
                    }

                    state.directAppInjectionLogs.take(4).forEach { log ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${log.appName} • ${log.protocolUsed}",
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${log.statusBadge} (${log.latencyMs}ms)",
                                    color = VoidemSuccess,
                                    fontSize = 8.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Text(
                                text = "Input: ${log.matchedInputSelector} | Send: ${log.matchedSendSelector}",
                                color = VoidemMutedText,
                                fontSize = 8.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = if (isPersian) log.detailFa else log.detailEn,
                                color = VoidemSecondaryText,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }

        // TeachModeRegistry Interactive Selector & Send Button Mapper Component
        item {
            TeachModeRegistryComponent(
                installedApps = state.installedAiApps,
                selectedAppId = state.selectedTeachAppId,
                isPersian = isPersian,
                onSelectApp = { appId -> viewModel.selectAppForTeachMode(appId) },
                onCommitSignature = { signature ->
                    viewModel.commitTeachModeRegistrySignature(signature)
                },
                onResetSignature = { appId ->
                    viewModel.resetTeachModeRegistrySignature(appId)
                },
                onResetAllSignatures = {
                    viewModel.resetAllTeachModeRegistrySignatures()
                },
                onNotify = { msg -> viewModel.notifyBanner(msg) }
            )
        }

        // Live Teach Mode Stale Selector Validator & UI Hierarchy Inspector
        item {
            VoidemExpandableProSection(
                titleFa = "بازرس سلکتورهای Teach Mode و درخت زنده پنجره اندروید",
                titleEn = "Stale Selector Validator & Live UI Hierarchy Inspector",
                isPersian = isPersian,
                badgeText = "${state.teachSelectorValidations.size} SELECTORS",
                accentColor = VoidemWarning
            ) {
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teach_selector_validator_panel"),
                    accentColor = VoidemWarning
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "بازرس اعتبار سلکتورهای Teach Mode و تشخیص تغییر نسخه اپ (Stale Validator)"
                                } else {
                                    "Live Teach Mode Stale Selector Validator (Zero Blind Guessing)"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.isDeveloperDiagnosticsEnabled) {
                                SimulationOriginBadge(
                                    isPersian = isPersian,
                                    labelOverride = if (isPersian) "شبیه‌ساز تغییر نسخه" else "DRIFT SIM",
                                    testTag = "sim_badge_version_drift_sim"
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        state.teachSelectorValidations.forEach { entry ->
                            val isPaused = entry.healthState != SelectorHealthState.VALIDATED
                            val badgeColor = if (isPaused) VoidemWarning else VoidemSuccess
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${entry.appName} • Conf: ${entry.confidencePercent}%",
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = entry.healthState.badge,
                                        color = badgeColor,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Text(
                                    text = "Expected: ${entry.expectedAppVersion} | Detected: ${entry.detectedAppVersion}",
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (isPersian) entry.statusDetailFa else entry.statusDetailEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (state.isDeveloperDiagnosticsEnabled) {
                                        OutlinedButton(
                                            onClick = { viewModel.simulateVersionDriftOnTeachSelector(entry.appId) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("simulate_drift_${entry.appId}"),
                                            border = BorderStroke(1.dp, VoidemWarning),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (isPersian) "شبیه‌سازی تغییر نسخه" else "Simulate Drift",
                                                color = VoidemWarning,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.recalibrateStaleTeachSelector(entry.appId) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("recalibrate_selector_${entry.appId}"),
                                        border = BorderStroke(1.dp, VoidemSuccess),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) "بازکالیبراسیون و قفل" else "Recalibrate & Lock",
                                            color = VoidemSuccess,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                VoidemPanel(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = VoidemNeonCyan
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "بازرس زنده درخت پنجره (Live UI Hierarchy Inspector)"
                                } else {
                                    "Live Window Hierarchy Inspector & Telemetry"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            OutlinedButton(
                                onClick = { viewModel.captureLiveWindowInspectorDump() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, VoidemNeonCyan)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = VoidemNeonCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "اسکن درخت UI" else "Inspect Tree",
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(VoidemSurfaceElevated)
                                .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = state.accessibilityTelemetry.lastInspectorDump,
                                color = VoidemNeonCyan,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily,
                                lineHeight = 15.sp
                            )
                        }

                        if (state.accessibilityTelemetry.automationLogs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = VoidemBorderSubtle)
                            Spacer(modifier = Modifier.height(6.dp))
                            state.accessibilityTelemetry.automationLogs.take(6).forEach { logLine ->
                                Text(
                                    text = logLine,
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Zero-Permission Android Deep-Link & Intent Automation Studio
                var deepLinkUriInput by remember { mutableStateOf("obsidian://open?vault=DEVEN") }
                val presetDeepLinks = remember {
                    listOf(
                        "obsidian://open?vault=DEVEN" to "Obsidian Vault",
                        "https://notebooklm.google.com" to "NotebookLM Web",
                        "https://github.com/google/gson" to "GitHub Repo",
                        "intent://share" to "Android Share Sheet"
                    )
                }
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("android_deeplink_intent_studio_panel"),
                    accentColor = VoidemPrimaryAccent
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isPersian) {
                                "استودیو دیپ‌لینک و Intent سیستمی اندروید (Zero-Permission Bridge)"
                            } else {
                                "Android Deep-Link & System Intent Automation Studio"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(presetDeepLinks, key = { it.first }) { (uriVal, label) ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { deepLinkUriInput = uriVal },
                                    shape = RoundedCornerShape(6.dp),
                                    color = VoidemPrimaryAccent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = label,
                                        color = VoidemPrimaryAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = deepLinkUriInput,
                            onValueChange = { deepLinkUriInput = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("deeplink_uri_input"),
                            placeholder = { Text("obsidian://open?vault=DEVEN or https://...", fontSize = 10.sp) },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = {
                                viewModel.dispatchCustomDeepLinkIntent(
                                    context = context,
                                    uriString = deepLinkUriInput,
                                    sharePayload = state.councilUnifiedVerdict
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("launch_deeplink_intent_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Launch,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "ارسال Intent / دیپ‌لینک در سیستم اندروید" else "DISPATCH ANDROID DEEP-LINK / INTENT",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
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
                AccessibilityController.openAccessibilitySettings(context)
            },
            onDismiss = { showA11yDisclosureDialog = false }
        )
    }
}
