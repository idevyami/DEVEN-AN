package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.example.models.MainUiState
import com.example.skills.SkillStepActionType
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
fun AutoCaptureModeSection(
    state: MainUiState,
    isRecordingActive: Boolean,
    isPersian: Boolean,
    onToggleRecording: () -> Unit,
    onCaptureSteroidsAndCouncil: () -> Unit,
    onStageMcpStepToBuilder: (toolName: String, targetPath: String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_studio_auto_capture_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Session Recorder Status & Toggle
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = VoidemSurface,
            border = BorderStroke(
                1.dp,
                if (isRecordingActive) VoidemDanger.copy(alpha = 0.7f) else VoidemBorderSubtle
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoidemBadge(
                            text = if (isRecordingActive) "REC LIVE" else "STANDBY",
                            color = if (isRecordingActive) VoidemDanger else VoidemSecondaryText
                        )
                        VoidemBadge(text = "AUTO-CAPTURE", color = VoidemPrimaryAccent)
                    }
                    OutlinedButton(
                        onClick = onToggleRecording,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("auto_capture_toggle_rec_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VoidemDanger)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FiberManualRecord,
                            contentDescription = null,
                            tint = VoidemDanger,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isRecordingActive) {
                                if (isPersian) "توقف ضبط" else "Pause Capture"
                            } else {
                                if (isPersian) "شروع ضبط زنده" else "Start Live Capture"
                            },
                            color = VoidemDanger,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = if (isPersian) "ضبط خودکار از جریان‌های فعال استروئید AI و شورا" else "Auto-Capture from Active Steroids AI & 9-App Council",
                    color = VoidemPrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = AppFontFamily
                )
                Text(
                    text = if (isPersian) {
                        "هدف کلان فعلی، زنجیره اپ‌های فعال، ابزارهای MCP و جمع‌بندی شورای ۹ اپ را با یک لمس به مهارت قابل تکرار SKILL.md تبدیل کنید."
                    } else {
                        "Distill your live Steroids AI Master Goal, participating app chain, local MCP calls, and 9-App Council synthesis into a reusable SKILL.md."
                    },
                    color = VoidemSecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = AppFontFamily
                )

                // Live Snapshot Telemetry Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidemBackground)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (isPersian) {
                            "هدف فعال استروئید: ${state.steroidsGoalSession.masterGoalTitleFa}"
                        } else {
                            "Active Steroids Goal: ${state.steroidsGoalSession.masterGoalTitleEn}"
                        },
                        color = VoidemPrimaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = "MCP Calls: ${state.steroidsMcpToolCallHistory.size} • Swarm: ${state.steroidsSwarmRelayReport.participatingAppsChain.ifBlank { "9-App Council" }} • Harmony: ${state.unifiedOmniSyncReport.overallHarmonyScorePercent}%",
                        color = VoidemNeonCyan,
                        fontSize = 11.sp,
                        fontFamily = MonoFontFamily
                    )
                }

                Button(
                    onClick = onCaptureSteroidsAndCouncil,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("capture_steroids_skill_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "تقطیر و ضبط مهارت از استروئید + شورا" else "Capture Skill from Steroids & Council",
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        // 2. Recent Local MCP Tool Calls -> 1-tap append into Step Builder
        Text(
            text = if (isPersian) {
                "ضبط تک‌گام از تاریخچه ابزارهای MCP محلی (${state.steroidsMcpToolCallHistory.size})"
            } else {
                "Stage Recent Local MCP Calls into Step Builder (${state.steroidsMcpToolCallHistory.size})"
            },
            color = VoidemNeonCyan,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = AppFontFamily
        )

        if (state.steroidsMcpToolCallHistory.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VoidemSurface,
                border = BorderStroke(1.dp, VoidemBorderSubtle)
            ) {
                Text(
                    text = if (isPersian) {
                        "هنوز ابزار MCP محلی اجرا نشده است. پس از اجرای ابزارها در بخش استروئید، اینجا برای تبدیل به گام مهارت نمایش داده می‌شوند."
                    } else {
                        "No local MCP tool calls captured yet. Calls executed in Mobile AI-on-Steroids appear here for 1-tap skill staging."
                    },
                    color = VoidemSecondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            state.steroidsMcpToolCallHistory.take(5).forEach { call ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurface,
                    border = BorderStroke(1.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VoidemBadge(text = call.toolName, color = VoidemNeonCyan)
                                VoidemBadge(text = call.originAppName, color = VoidemSecondaryAccent)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = call.targetPathOrQuery,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontFamily = MonoFontFamily,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { onStageMcpStepToBuilder(call.toolName, call.targetPathOrQuery) },
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("stage_mcp_step_${call.id}"),
                            border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "افزودن گام" else "Stage",
                                color = VoidemNeonCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImporterModeSection(
    state: MainUiState,
    isPersian: Boolean,
    onImportRawSkillMarkdown: (String) -> Unit,
    onConvertObsidianNote: (String) -> Unit,
    onConvertAppControlMacro: (String) -> Unit
) {
    var rawSkillMarkdown by remember { mutableStateOf("") }
    val sampleTemplate = """
        ---
        name: daily-focus-app-relay
        title_fa: "اتصال سریع اپ و گزارش روزانه"
        title_en: "Daily Focus App Relay"
        description: "Opens Sound settings, stages {{topic}} to Clipboard, and saves summary to Obsidian."
        category: HYBRID_OMNI
        voice_trigger: "گزارش تمرکز روزانه"
        ---
        # Daily Focus App Relay
        1. [PHONE SYS] Open Sound Settings (`SOUND_SETTINGS`)
        2. [CLIP/SHARE] Stage {{topic}} prompt (`CLIPBOARD`)
        3. [OBSIDIAN] Archive run summary (`02_Recorded_Skills`)
    """.trimIndent()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_studio_importer_section"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Direct SKILL.md Blueprint Importer
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = VoidemWarning, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isPersian) "ایمپورت مستقیم سند SKILL.md" else "Import Raw SKILL.md Blueprint",
                            color = VoidemWarning,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                    }
                    OutlinedButton(
                        onClick = { rawSkillMarkdown = sampleTemplate },
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("load_sample_skill_md_button"),
                        border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = if (isPersian) "نمونه آماده" else "Sample",
                            color = VoidemWarning,
                            fontSize = 11.sp
                        )
                    }
                }

                OutlinedTextField(
                    value = rawSkillMarkdown,
                    onValueChange = { rawSkillMarkdown = it },
                    label = {
                        Text(
                            text = if (isPersian) "متن SKILL.md را اینجا جای‌گذاری کنید..." else "Paste Claude-style SKILL.md markdown here...",
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .testTag("raw_skill_md_import_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VoidemWarning,
                        unfocusedBorderColor = VoidemBorderSubtle,
                        focusedTextColor = VoidemPrimaryText,
                        unfocusedTextColor = VoidemPrimaryText
                    )
                )

                Button(
                    onClick = {
                        onImportRawSkillMarkdown(rawSkillMarkdown)
                        rawSkillMarkdown = ""
                    },
                    enabled = rawSkillMarkdown.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("import_raw_skill_md_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemWarning,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "تحلیل و ایمپورت SKILL.md به کتابخانه" else "Parse & Import SKILL.md",
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        // 2. Import Obsidian Vault Notes as Skills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(16.dp))
            Text(
                text = if (isPersian) {
                    "ایمپورت از یادداشت‌های Obsidian (${state.obsidianNotes.size})"
                } else {
                    "Import from Obsidian Vault Notes (${state.obsidianNotes.size})"
                },
                color = VoidemNeonCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = AppFontFamily
            )
        }

        state.obsidianNotes.take(6).forEach { note ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VoidemSurface,
                border = BorderStroke(1.dp, VoidemBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = note.title,
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = note.folder,
                            color = VoidemNeonCyan,
                            fontSize = 11.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                    Button(
                        onClick = { onConvertObsidianNote(note.id) },
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("import_obsidian_skill_${note.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = VoidemNeonCyan, contentColor = VoidemOnAccent)
                    ) {
                        Text(if (isPersian) "تبدیل" else "Import", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Import App Control Macros as Skills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.SmartToy, contentDescription = null, tint = VoidemSuccess, modifier = Modifier.size(16.dp))
            Text(
                text = if (isPersian) {
                    "ایمپورت از ماکروهای کنترل اپ (${state.appControlMacros.size})"
                } else {
                    "Import from App Control Macros (${state.appControlMacros.size})"
                },
                color = VoidemSuccess,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = AppFontFamily
            )
        }

        state.appControlMacros.take(6).forEach { macro ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VoidemSurface,
                border = BorderStroke(1.dp, VoidemBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) macro.nameFa else macro.nameEn,
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "${macro.targetAppName} • ${macro.steps.size} steps",
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                    Button(
                        onClick = { onConvertAppControlMacro(macro.id) },
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("import_macro_skill_${macro.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = VoidemSuccess, contentColor = VoidemOnAccent)
                    ) {
                        Text(if (isPersian) "تبدیل" else "Import", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
