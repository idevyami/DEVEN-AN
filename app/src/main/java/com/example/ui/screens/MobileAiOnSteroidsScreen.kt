package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AppScreen
import com.example.models.SteroidsExecutionControlState
import com.example.models.SteroidsMobilePowerProfile
import com.example.models.SteroidsNativeGestureType
import com.example.models.SteroidsWorkerStatus
import com.example.ui.components.AutoPipelineStatusStrip
import com.example.ui.components.DevenMinimalPillTabBar
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.MinimalPillTabItem
import com.example.ui.components.SimulationNoticeBanner
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemStatCard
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.MainViewModel

@Composable
fun MobileAiOnSteroidsScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isPersian = state.isPersian

    var activeSubTab by remember { mutableIntStateOf(0) }
    var goalDraft by remember(state.steroidsGoalSession.masterGoalTitleFa) {
        mutableStateOf(
            if (isPersian) state.steroidsGoalSession.masterGoalTitleFa
            else state.steroidsGoalSession.masterGoalTitleEn
        )
    }
    var selectedCompactAppId by remember {
        mutableStateOf(state.installedAiApps.firstOrNull()?.id ?: "app_chatgpt")
    }
    var simulatedToolCallInput by remember {
        mutableStateOf(
            """<mcp_tool_call>{"tool":"fs.propose_diff","path":"/workspace/src/main/kotlin/MobileMcpAgent.kt","patch":"+ fun executeLocalMcp()"}</mcp_tool_call>"""
        )
    }
    var selectedToolOriginAppId by remember {
        mutableStateOf("app_claude")
    }
    var editingScenario by remember {
        mutableStateOf<com.example.models.SteroidsAppControlScenario?>(null)
    }

    editingScenario?.let { target ->
        com.example.ui.components.Wave22SteroidsScenarioEditorDialog(
            scenario = target,
            isPersian = isPersian,
            onDismiss = { editingScenario = null },
            onSave = { title, useSplit, steps ->
                viewModel.updateSteroidsScenario(target.id, title, useSplit, steps)
                editingScenario = null
            },
            onSaveAndRun = { title, useSplit, steps ->
                viewModel.updateSteroidsScenario(target.id, title, useSplit, steps)
                editingScenario = null
                viewModel.runSteroidsMobileControlScenario(
                    scenarioId = target.id,
                    context = context
                )
            }
        )
    }

    val subTabs = listOf(
        Triple(
            0,
            if (isPersian) "هدف و اجرا" else "Goal & Run",
            Icons.Default.Bolt
        ),
        Triple(
            1,
            if (isPersian) "ایجنت‌ها" else "Workers",
            Icons.Default.SmartToy
        ),
        Triple(
            2,
            if (isPersian) "ابزار و تغییرات" else "Tools & Diff",
            Icons.Default.Code
        )
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("mobile_ai_on_steroids_screen"),
        contentPadding = PaddingValues(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Clean Borderless iOS Header + Spacious 2-Column Persian KPIs + Segmented Tabs
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("steroids_hero_header_card"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isPersian) "استروئید هوشمند موبایل" else "Mobile Steroids AI",
                            color = VoidemPrimaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VoidemNeonCyan.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, VoidemNeonCyan.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.selectScreen(AppScreen.ARTEMIS_AGENT) }
                                .testTag("steroids_powered_by_artemis_chip")
                        ) {
                            Text(
                                text = if (isPersian) "موتور کنترل گوشی: ایجنت آرتمیس ↗" else "Phone Control Engine: Artemis Agent ↗",
                                color = VoidemNeonCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (isPersian) {
                                "اتصال خودکار اپلیکیشن‌های هوش مصنوعی گوشی به فایل‌ها و ابزارها"
                            } else {
                                "Connect mobile AI apps to local tools, files & auto-resume loops"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    VoidemBadge(
                        text = if (isPersian) "آماده اجرا" else "READY",
                        color = VoidemSuccess
                    )
                }

                // Spacious 2-Column Pure Persian KPI Metrics (Zero Truncation)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VoidemStatCard(
                        title = if (isPersian) "اپ‌های متصل" else "Connected Apps",
                        value = if (isPersian) "${state.steroidsSubAgentWorkers.size} اپلیکیشن" else "${state.steroidsSubAgentWorkers.size} Apps",
                        subtext = if (isPersian) "${state.steroidsFolderGrants.count { it.isEnabled }} پوشه مجاز" else "${state.steroidsFolderGrants.count { it.isEnabled }} folders",
                        icon = Icons.Default.SmartToy,
                        accentColor = VoidemPrimaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    VoidemStatCard(
                        title = if (isPersian) "ابزارها و حافظه" else "Tools & Context",
                        value = if (isPersian) "${state.steroidsGoalSession.totalToolCallsCompleted} اجرا" else "${state.steroidsGoalSession.totalToolCallsCompleted} Runs",
                        subtext = if (isPersian) "ظرفیت حافظه ${state.steroidsGoalSession.contextWindowUsagePercent}٪" else "Context ${state.steroidsGoalSession.contextWindowUsagePercent}%",
                        icon = Icons.Default.Refresh,
                        accentColor = VoidemSecondaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Unified Minimalist Pill Tab Bar (Matching Floating Bottom Dock)
                val pillTabs = remember(isPersian) {
                    subTabs.map { (idx, title, icon) ->
                        MinimalPillTabItem(
                            id = "steroids_$idx",
                            label = title,
                            icon = icon,
                            testTag = "steroids_tab_$idx"
                        )
                    }
                }
                DevenMinimalPillTabBar(
                    tabs = pillTabs,
                    selectedIndex = activeSubTab,
                    isDarkTheme = state.isDarkTheme,
                    onSelectIndex = { activeSubTab = it }
                )
            }
        }

        item {
            AutoPipelineStatusStrip(
                pipelineState = livePipelineState,
                isPersian = isPersian,
                onToggleAutoSync = { viewModel.toggleAutoPipelineSync(it) }
            )
        }

        // ═══════════════════════════════════════════════════════════════════
        // PHASE 22: UNIFIED 10-SUBSYSTEM OMNI-SYNC & MOBILE OPTIMIZER HUB
        // ═══════════════════════════════════════════════════════════════════
        item {
            UnifiedOmniSyncDashboardCard(
                state = state,
                onRunOmniSync = {
                    viewModel.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
                }
            )
        }

        // ═══════════════════════════════════════════════════════════════════
        // LIVE 6-STAGE PHONE CONTROL, 3-FACTOR STABILITY & RESPONSE EXTRACTOR HUD
        // ═══════════════════════════════════════════════════════════════════
        item {
            val autoReport = state.steroidsLiveAutomationReport
            val swarmReport = state.steroidsSwarmRelayReport
            VoidemCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("steroids_live_phone_control_panel")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPersian) {
                                    "📲 کنسول زنده ۶ مرحله‌ای کنترل خودکار گوشی و استخراج پاسخ (${autoReport.targetAppName})"
                                } else {
                                    "📲 Live 6-Stage Phone Control & Response Extraction (${autoReport.targetAppName})"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = "Protocol: ${autoReport.protocolUsedBadge} • ${autoReport.totalCycleDurationMs}ms • Input: ${autoReport.matchedInputSelector}",
                                color = VoidemPrimaryAccent,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                        VoidemBadge(
                            text = autoReport.statusBadge,
                            color = VoidemSuccess
                        )
                    }

                    // 3-Factor Hybrid Response Completion Stability Indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VoidemBadge(
                            text = if (isPersian) "✓ غیاب نشانگر تایپ" else "✓ No Typing Indicator",
                            color = if (autoReport.typingIndicatorGoneVerified) VoidemSuccess else VoidemWarning,
                            modifier = Modifier.weight(1f)
                        )
                        VoidemBadge(
                            text = if (isPersian) "✓ ثبات متن ۱۰۰٪" else "✓ Text Stable 100%",
                            color = if (autoReport.textStabilityWindowVerified) VoidemNeonCyan else VoidemWarning,
                            modifier = Modifier.weight(1f)
                        )
                        VoidemBadge(
                            text = if (isPersian) "✓ گره کپی پاسخ آماده" else "✓ Copy Node Ready",
                            color = if (autoReport.copyActionButtonDetected) VoidemPrimaryAccent else VoidemWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Action Buttons: 6-Stage Single App Cycle & Multi-App Swarm Relay
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.runSteroidsAutonomousSixStageCycle(
                                    targetAppId = selectedCompactAppId,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_steroids_six_stage_cycle_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) {
                                    "اجرای ۶ مرحله‌ای + استخراج پاسخ"
                                } else {
                                    "Run 6-Stage Control & Extract"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.runSteroidsAutonomousMultiAppSwarmRelay(
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_steroids_swarm_relay_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSecondaryAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hub,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) {
                                    "رله نوبتی چند اپ (Swarm Relay)"
                                } else {
                                    "Multi-App Swarm Relay"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    // 6-Stage Trace Rows
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemBackground,
                        border = BorderStroke(1.dp, VoidemBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            autoReport.stageTraceList.forEach { step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isPersian) step.titleFa else step.titleEn,
                                        color = VoidemPrimaryText,
                                        fontSize = 10.sp,
                                        fontFamily = AppFontFamily,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${step.latencyMs}ms • ${step.statusBadge}",
                                        color = VoidemNeonCyan,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                    }

                    // Extracted Response & Auto-Returned MCP Tool Output Preview
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "📥 پاسخ استخراج‌شده از «${autoReport.targetAppName}» (${autoReport.matchedResponseSelector}):"
                                } else {
                                    "📥 Extracted Response from '${autoReport.targetAppName}' (${autoReport.matchedResponseSelector}):"
                                },
                                color = VoidemPrimaryAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = autoReport.extractedAppResponseText,
                                color = VoidemPrimaryText,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = "🔄 Auto-Returned MCP Result (${autoReport.autoParsedMcpToolName}): ${autoReport.autoReturnedToolResultText}",
                                color = VoidemSuccess,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.relayOutputToRecordedSkill(
                                            title = "${autoReport.targetAppName} Steroids Workflow",
                                            rawOutput = autoReport.extractedAppResponseText,
                                            sourceTag = "STEROIDS"
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("steroids_relay_to_skill_button"),
                                    border = BorderStroke(1.dp, VoidemPrimaryAccent)
                                ) {
                                    Text(
                                        text = if (isPersian) "تبدیل به مهارت" else "To Skill Studio",
                                        color = VoidemPrimaryAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.relayOutputToObsidianAndTask(
                                            title = "Steroids: ${autoReport.targetAppName}",
                                            rawOutput = "${autoReport.extractedAppResponseText}\n\n${autoReport.autoReturnedToolResultText}",
                                            sourceTag = "STEROIDS"
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("steroids_relay_obsidian_task_button"),
                                    border = BorderStroke(1.dp, VoidemNeonCyan)
                                ) {
                                    Text(
                                        text = if (isPersian) "Obsidian + تسک" else "Vault + Task",
                                        color = VoidemNeonCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }
                    }

                    // Multi-App Swarm Relay Summary
                    Text(
                        text = "🔗 Swarm Relay (${swarmReport.participatingAppsChain}): ${(if (isPersian) swarmReport.hopSummariesFa else swarmReport.hopSummariesEn).firstOrNull().orEmpty()}",
                        color = VoidemSecondaryText,
                        fontSize = 10.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════
        // PHASE 21: TACTICAL MOBILE APP CONTROLLER STUDIO (PLAY/PAUSE/STEP/KILL,
        // SPLIT-SCREEN ADJACENT, SELF-HEALING SELECTORS, NATIVE GESTURES & SCENARIOS)
        // ═══════════════════════════════════════════════════════════════════
        item {
            val healReport = state.steroidsSelfHealingReport
            VoidemCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("steroids_tactical_mobile_controller_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPersian) {
                                    "🎮 دسته کنترل تاکتیکی بومی اپ‌های موبایل + Split-Screen و Self-Healing"
                                } else {
                                    "🎮 Mobile-Native Tactical App Controller + Split-Screen & Self-Healing"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = "State: ${state.steroidsControlState.badge} • Step: ${state.steroidsCurrentStepStageIndex}/6 • Power: ${state.steroidsPowerProfile.badge}",
                                color = VoidemNeonCyan,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                        VoidemBadge(
                            text = state.steroidsControlState.badge,
                            color = when (state.steroidsControlState) {
                                SteroidsExecutionControlState.PLAYING -> VoidemSuccess
                                SteroidsExecutionControlState.STEP_BY_STEP -> VoidemPrimaryAccent
                                SteroidsExecutionControlState.PAUSED -> VoidemWarning
                                SteroidsExecutionControlState.EMERGENCY_KILLED -> VoidemDanger
                            }
                        )
                    }

                    // 1. Live Step-by-Step Remote Control Row (Play / Pause / Step +1 / Emergency Kill-Switch)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.setSteroidsExecutionControlState(SteroidsExecutionControlState.PLAYING)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("steroids_play_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isPersian) "▶ پخش خودکار" else "▶ Play Auto",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.setSteroidsExecutionControlState(SteroidsExecutionControlState.PAUSED)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("steroids_pause_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemWarning),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isPersian) "⏸ توقف موقت" else "⏸ Pause",
                                color = VoidemWarning,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.stepForwardSteroidsTacticalStage(
                                    targetAppId = selectedCompactAppId,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("steroids_step_forward_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isPersian) "⏭ گام بعدی (+1)" else "⏭ Step +1",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.triggerSteroidsEmergencyKillSwitch()
                            },
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("steroids_kill_switch_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemDanger,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isPersian) "🛑 توقف اضطراری" else "🛑 KILL-SWITCH",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    // 2. Adaptive Mobile Power Profile Selector + Split-Screen Mode Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SteroidsMobilePowerProfile.entries.forEach { profile ->
                            val isSelected = state.steroidsPowerProfile == profile
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.selectSteroidsMobilePowerProfile(profile)
                                    }
                                    .testTag("steroids_power_profile_${profile.name}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) VoidemNeonCyan.copy(alpha = 0.22f) else VoidemBackground,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) VoidemNeonCyan else VoidemBorderSubtle
                                )
                            ) {
                                Text(
                                    text = profile.badge,
                                    color = if (isSelected) VoidemNeonCyan else VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    fontFamily = MonoFontFamily,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.toggleSteroidsSplitScreenMode()
                                }
                                .testTag("steroids_split_screen_toggle"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (state.steroidsSplitScreenModeEnabled) {
                                VoidemSecondaryAccent.copy(alpha = 0.22f)
                            } else VoidemBackground,
                            border = BorderStroke(
                                1.dp,
                                if (state.steroidsSplitScreenModeEnabled) VoidemSecondaryAccent else VoidemBorderSubtle
                            )
                        ) {
                            Text(
                                text = if (state.steroidsSplitScreenModeEnabled) "SPLIT-SCREEN ON" else "SPLIT-SCREEN OFF",
                                color = if (state.steroidsSplitScreenModeEnabled) VoidemSecondaryAccent else VoidemSecondaryText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            )
                        }
                    }

                    // 3. Native Android Mobile Gestures Row (Split-Screen Launch, Scroll Bottom, Click Copy, New Chat, Share Sheet)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.executeSteroidsNativeMobileGesture(
                                    targetAppId = selectedCompactAppId,
                                    gestureType = SteroidsNativeGestureType.LAUNCH_SPLIT_SCREEN,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("steroids_gesture_split_launch_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemSecondaryAccent),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isPersian) "🪟 پرتاب دوپنجره‌ای" else "🪟 Split-Screen",
                                color = VoidemSecondaryAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.executeSteroidsNativeMobileGesture(
                                    targetAppId = selectedCompactAppId,
                                    gestureType = SteroidsNativeGestureType.SCROLL_TO_BOTTOM,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("steroids_gesture_scroll_bottom_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemNeonCyan),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isPersian) "⬇ اسکرول انتهای چت" else "⬇ Scroll Bottom",
                                color = VoidemNeonCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.executeSteroidsNativeMobileGesture(
                                    targetAppId = selectedCompactAppId,
                                    gestureType = SteroidsNativeGestureType.CLICK_COPY_RESPONSE,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("steroids_gesture_click_copy_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemPrimaryAccent),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isPersian) "📋 کلیک کپی پاسخ" else "📋 Click Copy",
                                color = VoidemPrimaryAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.executeSteroidsNativeMobileGesture(
                                    targetAppId = selectedCompactAppId,
                                    gestureType = SteroidsNativeGestureType.SHARE_SHEET_DISPATCH,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("steroids_gesture_share_sheet_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemSuccess),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isPersian) "📤 Share Sheet" else "📤 Share Sheet",
                                color = VoidemSuccess,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    // 4. Self-Healing UI Selectors Studio Card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemBackground,
                        border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) {
                                            "🛠️ موتور تعمیر خودکار سلکتورها (Self-Healing UI Selectors)"
                                        } else {
                                            "🛠️ Self-Healing UI Selector Engine (${healReport.targetAppName})"
                                        },
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = "${healReport.brokenSelectorDetected} ➔ ${healReport.healedInputSelector} (${healReport.confidenceAfterPercent}%)",
                                        color = VoidemSuccess,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Button(
                                    onClick = {
                                        viewModel.runSteroidsSelfHealingSelectorRepair(selectedCompactAppId)
                                    },
                                    modifier = Modifier.testTag("steroids_self_healing_repair_button"),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VoidemPrimaryAccent,
                                        contentColor = VoidemOnAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "اسکن و تعمیر خودکار" else "Self-Heal Selectors",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                            Text(
                                text = if (isPersian) healReport.summaryFa else healReport.summaryEn,
                                color = VoidemSecondaryText,
                                fontSize = 9.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    // 5. Smart Mobile Command Queue & Editable Multi-Step Scenario Runner (Wave 22)
                    SteroidsScenariosSection(
                        queueCount = state.steroidsMobileCommandQueue.size,
                        scenarios = state.steroidsControlScenarios,
                        isPersian = isPersian,
                        onRunNextInQueue = {
                            viewModel.executeNextQueuedSteroidsCommand(context = context)
                        },
                        onPreviewAndEditScenario = { scenario ->
                            editingScenario = scenario
                        },
                        onRunScenario = { scenario ->
                            viewModel.runSteroidsMobileControlScenario(
                                scenarioId = scenario.id,
                                context = context
                            )
                        }
                    )
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════
        // TAB 0: MASTER GOAL, CONTEXT PRESSURE & COMPACT / AUTO-RESUME LOOP
        // ═══════════════════════════════════════════════════════════════════
        if (activeSubTab == 0) {
            item {
                VoidemCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("steroids_goal_and_compact_panel")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "🎯 هدف پایدار پروژه (Persistent Master Goal) و حلقه Compact & Resume"
                                } else {
                                    "🎯 Persistent Master Goal & Autonomous Compact/Resume Loop"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isPersian) "Auto-Resume" else "Auto-Resume",
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Switch(
                                    checked = state.steroidsGoalSession.autoResumeLoopEnabled,
                                    onCheckedChange = { viewModel.toggleSteroidsAutoResumeLoop() },
                                    modifier = Modifier.testTag("steroids_auto_resume_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = VoidemSuccess
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = goalDraft,
                            onValueChange = { goalDraft = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("steroids_master_goal_input"),
                            label = {
                                Text(
                                    text = if (isPersian) "هدف کلان مشترک بین تمام هوش مصنوعی‌های گوشی" else "Persistent Master Goal across all mobile AI apps",
                                    fontSize = 11.sp
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VoidemPrimaryAccent,
                                unfocusedBorderColor = VoidemBorderSubtle,
                                focusedContainerColor = VoidemBackground,
                                unfocusedContainerColor = VoidemBackground
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.updateSteroidsMasterGoal(goalDraft) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_steroids_goal_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "قفل کردن هدف کلان" else "Lock Master Goal",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.runSteroidsCompactAndAutoResumeLoop(
                                        targetAppId = selectedCompactAppId,
                                        context = context
                                    )
                                },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("run_steroids_compact_resume_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSecondaryAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) {
                                        "فشرده‌سازی و ادامه در چت جدید (Compact & Resume)"
                                    } else {
                                        "Compact Context & Auto-Resume in Fresh Chat"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.runSteroidsLiveGeminiMasterCycle(goalDraft) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("steroids_live_ai_plan_btn"),
                            enabled = !livePipelineState.steroidsAiLoading,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemNeonCyan,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            if (livePipelineState.steroidsAiLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = VoidemOnAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = if (isPersian) {
                                    "تولید و همگام‌سازی برنامه تاکتیکی زنده با Gemini"
                                } else {
                                    "Synthesize Live Gemini Tactical Swarm Plan"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        livePipelineState.steroidsLiveError?.let { errMsg ->
                            LiveErrorStrip(
                                message = errMsg,
                                testTag = "steroids_live_error_banner"
                            )
                        }

                        if (livePipelineState.steroidsLastAiSummary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemNeonCyan.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("steroids_live_ai_summary_card")
                            ) {
                                Text(
                                    text = livePipelineState.steroidsLastAiSummary,
                                    color = VoidemPrimaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // Context Window Pressure Meter
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoidemBackground)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "فشار پنجره کانتکست نشست فعلی: ${state.steroidsGoalSession.contextWindowUsagePercent}% (آستانه فشرده‌سازی خودکار: ${state.steroidsGoalSession.autoCompactThresholdPercent}%)"
                                    } else {
                                        "Active Session Context Pressure: ${state.steroidsGoalSession.contextWindowUsagePercent}% (Auto-Compact Threshold: ${state.steroidsGoalSession.autoCompactThresholdPercent}%)"
                                    },
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                                VoidemBadge(
                                    text = "${state.steroidsGoalSession.contextWindowUsagePercent}% / ${state.steroidsGoalSession.autoCompactThresholdPercent}%",
                                    color = if (state.steroidsGoalSession.contextWindowUsagePercent >= 75) VoidemWarning else VoidemNeonCyan
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (state.steroidsGoalSession.contextWindowUsagePercent / 100f).coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (state.steroidsGoalSession.contextWindowUsagePercent >= 75) VoidemWarning else VoidemPrimaryAccent,
                                trackColor = VoidemSurfaceElevated
                            )
                        }

                        // Target App Selector for Compact & Resume
                        Text(
                            text = if (isPersian) "انتخاب اپ مقصد برای تزریق کپسول Compact & Resume:" else "Target Mobile AI App for Compact & Resume Handoff:",
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.installedAiApps.take(5).forEach { app ->
                                val selected = selectedCompactAppId == app.id
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedCompactAppId = app.id },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) VoidemPrimaryAccent.copy(alpha = 0.22f) else VoidemSurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) VoidemPrimaryAccent else VoidemBorderSubtle
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = app.name.take(10),
                                            color = if (selected) VoidemPrimaryAccent else VoidemPrimaryText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Acceptance Criteria Checklist
                        HorizontalDivider(color = VoidemBorderSubtle)
                        val criteriaList = if (isPersian) {
                            state.steroidsGoalSession.acceptanceCriteriaChecklistFa
                        } else {
                            state.steroidsGoalSession.acceptanceCriteriaChecklistEn
                        }
                        criteriaList.forEach { itemText ->
                            Text(
                                text = itemText,
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            // Compacted Handoff Capsules History
            if (state.steroidsCompactedCapsules.isNotEmpty()) {
                items(state.steroidsCompactedCapsules, key = { it.id }) { capsule ->
                    VoidemCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("steroids_capsule_card_${capsule.cycleNumber}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "📦 کپسول فشرده‌سازی و ادامه خودکار #${capsule.cycleNumber} ⬅ ${capsule.targetAppName}"
                                    } else {
                                        "📦 Compact & Auto-Resume Capsule #${capsule.cycleNumber} ➔ ${capsule.targetAppName}"
                                    },
                                    color = VoidemPrimaryAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                VoidemBadge(
                                    text = "-${capsule.compressionRatioPercent}% TOKENS (${capsule.tokensBeforeCompact}➔${capsule.tokensAfterCompact})",
                                    color = VoidemSuccess
                                )
                            }
                            Text(
                                text = if (isPersian) capsule.nextImmediateActionFa else capsule.nextImmediateActionEn,
                                color = VoidemPrimaryText,
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemBackground,
                                border = BorderStroke(1.dp, VoidemBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = capsule.compiledResumePrompt,
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════
        // TAB 1: MULTI-WORKER SUB-AGENTS ACROSS ALL INSTALLED MOBILE AI APPS
        // ═══════════════════════════════════════════════════════════════════
        if (activeSubTab == 1) {
            item {
                VoidemCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("steroids_multi_worker_header_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "🤖 ارکستریشن چند ایجنت موازی روی اپ‌های گوشی (Multi-Worker Sub-Agents)"
                                    } else {
                                        "🤖 Multi-Worker Sub-Agent Orchestrator Across Mobile AI Apps"
                                    },
                                    color = VoidemPrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = if (isPersian) {
                                        "هر اپ هوش مصنوعی روی گوشی یک زیرهدف تخصصی + دسترسی به پوشه‌های مجاز MCP دریافت می‌کند"
                                    } else {
                                        "Assigns specialized sub-goals + local MCP folder tools to every installed mobile AI app"
                                    },
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                            Button(
                                onClick = { viewModel.dispatchAllSteroidsSubAgentWorkersParallel(context) },
                                modifier = Modifier.testTag("dispatch_all_steroids_workers_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSuccess,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Hub,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isPersian) "اعزام موازی همه ایجنت‌ها" else "Dispatch All Workers",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }

            items(state.steroidsSubAgentWorkers, key = { it.id }) { worker ->
                val statusColor = when (worker.status) {
                    SteroidsWorkerStatus.COMPLETED -> VoidemSuccess
                    SteroidsWorkerStatus.DISPATCHED_TO_APP -> VoidemPrimaryAccent
                    SteroidsWorkerStatus.EXECUTING_MCP_TOOL -> VoidemNeonCyan
                    SteroidsWorkerStatus.COMPACTING_CONTEXT -> VoidemWarning
                    SteroidsWorkerStatus.IDLE -> VoidemSecondaryText
                }

                VoidemCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("steroids_worker_card_${worker.appId}")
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
                                    text = "${worker.appName} • ${worker.assignedSpecialtyRole}",
                                    color = VoidemPrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${worker.packageName} • MCP Calls: ${worker.toolCallsExecutedCount} • Compacts: ${worker.compactCount}",
                                    color = VoidemMutedText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            VoidemBadge(
                                text = worker.status.badge,
                                color = statusColor
                            )
                        }

                        Text(
                            text = if (isPersian) worker.assignedSubGoalFa else worker.assignedSubGoalEn,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )

                        Text(
                            text = if (isPersian) worker.lastWorkerOutputSummaryFa else worker.lastWorkerOutputSummaryEn,
                            color = VoidemNeonCyan,
                            fontSize = 10.sp,
                            fontFamily = AppFontFamily
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.runSteroidsAutonomousSixStageCycle(
                                        targetAppId = worker.appId,
                                        context = context
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dispatch_worker_btn_${worker.appId}"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "کنترل ۶ مرحله‌ای + استخراج از ${worker.appName}" else "6-Stage Control & Extract (${worker.appName})",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.runSteroidsCompactAndAutoResumeLoop(
                                        targetAppId = worker.appId,
                                        context = context
                                    )
                                },
                                modifier = Modifier.weight(0.85f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VoidemSecondaryAccent)
                            ) {
                                Text(
                                    text = if (isPersian) "Compact & Resume" else "Compact & Resume",
                                    color = VoidemSecondaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeSubTab == 2) {
            mobileAiOnSteroidsTab2BridgeItems(
                state = state,
                isPersian = isPersian,
                context = context,
                viewModel = viewModel,
                simulatedToolCallInput = simulatedToolCallInput,
                onSimulatedToolCallInputChange = { simulatedToolCallInput = it },
                selectedToolOriginAppId = selectedToolOriginAppId
            )
        }
    }
}

@Composable
private fun VoidemCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    SteroidsVoidemCard(modifier = modifier, content = content)
}


