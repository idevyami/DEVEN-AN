package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.MainUiState
import com.example.ui.components.SimulationNoticeBanner
import com.example.ui.components.SimulationOriginBadge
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
import com.example.viewmodel.MainViewModel

/**
 * Extracted Tab 2 (Scoped Folder Grants, Developer MCP Tool Parser, Diff Preview Gate)
 * and Unified Omni-Sync Dashboard card from MobileAiOnSteroidsScreen.
 */
internal fun LazyListScope.mobileAiOnSteroidsTab2BridgeItems(
    state: MainUiState,
    isPersian: Boolean,
    context: Context,
    viewModel: MainViewModel,
    simulatedToolCallInput: String,
    onSimulatedToolCallInputChange: (String) -> Unit,
    selectedToolOriginAppId: String
) {
    // Section A: Scoped Workspace Folder Grants
    item {
        SteroidsVoidemCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("steroids_folder_permissions_panel")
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
                            "🛡️ مجوز پوشه‌های مجاز پروژه (Scoped Folder Grants & Diff Gate)"
                        } else {
                            "🛡️ Scoped Workspace Folder Grants & Write Diff Gate"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    VoidemBadge(
                        text = "${state.steroidsFolderGrants.count { it.isEnabled }}/${state.steroidsFolderGrants.size} ACTIVE",
                        color = VoidemSuccess
                    )
                }

                state.steroidsFolderGrants.forEach { grant ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemBackground,
                        border = BorderStroke(
                            1.dp,
                            if (grant.isEnabled) VoidemPrimaryAccent.copy(alpha = 0.45f) else VoidemBorderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("steroids_folder_row_${grant.id}")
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
                                        text = grant.folderPath,
                                        color = VoidemPrimaryAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) grant.descriptionFa else grant.descriptionEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                Switch(
                                    checked = grant.isEnabled,
                                    onCheckedChange = {
                                        viewModel.toggleSteroidsFolderGrantEnabled(grant.id)
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) grant.permissionLevel.titleFa else grant.permissionLevel.titleEn,
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.cycleSteroidsFolderPermissionLevel(grant.id)
                                        }
                                        .testTag("cycle_folder_perm_${grant.id}"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = VoidemSecondaryAccent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, VoidemSecondaryAccent)
                                ) {
                                    Text(
                                        text = grant.permissionLevel.badge,
                                        color = VoidemSecondaryAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = MonoFontFamily,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Section B: Live MCP Tool Call Parser & Auto-Return Simulator (Developer Diagnostics)
    if (state.isDeveloperDiagnosticsEnabled) {
        item {
            SteroidsVoidemCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("steroids_mcp_tool_parser_panel")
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
                                "🔧 پارسر خودکار بلوک <mcp_tool_call> از پاسخ اپ‌های موبایل و بازگشت نتیجه"
                            } else {
                                "🔧 Live <mcp_tool_call> Parser & Auto-Return <mcp_tool_result> Bridge"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.weight(1f)
                        )
                        SimulationOriginBadge(
                            isPersian = isPersian,
                            labelOverride = if (isPersian) "ورودی تست دستی" else "MANUAL TEST FIXTURE",
                            testTag = "sim_badge_steroids_manual_fixture"
                        )
                    }

                    SimulationNoticeBanner(
                        isPersian = isPersian,
                        detailFa = "کادر زیر صرفاً ابزار تست دستی برای ارزیابی پارسر <mcp_tool_call> است و داده‌های واقعی اپ‌های خارجی تنها از طریق Accessibility زنده دریافت می‌شوند.",
                        detailEn = "The input below is a manual test fixture for verifying the <mcp_tool_call> parser; live external app outputs are captured strictly via real Accessibility.",
                        testTag = "sim_banner_steroids_manual_fixture"
                    )

                    OutlinedTextField(
                        value = simulatedToolCallInput,
                        onValueChange = onSimulatedToolCallInputChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("steroids_tool_call_input"),
                        label = {
                            Text(
                                text = if (isPersian) "خروجی دریافتی از اپ موبایل حاوی فراخوانی ابزار MCP" else "Captured Mobile App Output Containing <mcp_tool_call>",
                                fontSize = 10.sp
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
                            onClick = {
                                viewModel.parseAndRunSteroidsMcpToolCallFromAppResponse(
                                    rawAppOutput = """<mcp_tool_call>{"tool":"fs.read_file","path":"/workspace/src/main/kotlin/MainViewModel.kt"}</mcp_tool_call>""",
                                    originAppId = selectedToolOriginAppId,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("trigger_auto_read_tool_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemNeonCyan,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) "تست خواندن خودکار (Auto-Read)" else "Test Auto-Read Tool",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.parseAndRunSteroidsMcpToolCallFromAppResponse(
                                    rawAppOutput = simulatedToolCallInput,
                                    originAppId = selectedToolOriginAppId,
                                    context = context
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("parse_and_execute_mcp_tool_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) "پارس و اجرای ابزار + بازگشت نتیجه" else "Parse & Execute Tool Call",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    state.steroidsMcpToolCallHistory.take(4).forEach { call ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VoidemBackground,
                            border = BorderStroke(1.dp, VoidemBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${call.originAppName} ➔ ${call.toolName} (${call.targetPathOrQuery.take(28)})",
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                    VoidemBadge(
                                        text = call.executionStatusBadge,
                                        color = if (call.isWriteOperation) VoidemWarning else VoidemSuccess
                                    )
                                }
                                Text(
                                    text = call.synthesizedToolResultBlock,
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Section C: Unified Diff Preview Gate Cards
    items(state.steroidsDiffProposals, key = { it.id }) { proposal ->
        SteroidsVoidemCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("steroids_diff_proposal_${proposal.id}")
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
                                "📝 پیش‌نمایش تغییرات فایل (Diff Gate) • ${proposal.originAppName}"
                            } else {
                                "📝 Unified Diff Preview Gate • ${proposal.originAppName}"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "${proposal.targetFilePath} (+${proposal.addedLines} / -${proposal.removedLines})",
                            color = VoidemPrimaryAccent,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                    VoidemBadge(
                        text = proposal.statusBadge,
                        color = when (proposal.statusBadge) {
                            "APPROVED_APPLIED" -> VoidemSuccess
                            "REJECTED" -> VoidemDanger
                            else -> VoidemWarning
                        }
                    )
                }

                Text(
                    text = if (isPersian) proposal.summaryFa else proposal.summaryEn,
                    color = VoidemSecondaryText,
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
                        text = proposal.unifiedDiffPreview,
                        color = VoidemSuccess,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (proposal.statusBadge == "PENDING_DIFF_APPROVAL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.approveOrRejectSteroidsDiffProposal(
                                    proposalId = proposal.id,
                                    approve = true
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("approve_steroids_diff_${proposal.id}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "تایید و اعمال Diff در پروژه" else "Approve & Apply Diff",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.approveOrRejectSteroidsDiffProposal(
                                    proposalId = proposal.id,
                                    approve = false
                                )
                            },
                            modifier = Modifier
                                .weight(0.75f)
                                .heightIn(min = 48.dp)
                                .testTag("reject_steroids_diff_${proposal.id}"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemDanger)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = VoidemDanger,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "رد تغییر" else "Reject",
                                color = VoidemDanger,
                                fontSize = 10.sp,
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
fun UnifiedOmniSyncDashboardCard(
    state: MainUiState,
    onRunOmniSync: () -> Unit
) {
    val isPersian = state.isPersian
    val report = state.unifiedOmniSyncReport
    var isStepsExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .testTag("unified_omni_sync_dashboard_card"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
        shadowElevation = if (state.isDarkTheme) 0.dp else 1.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) {
                            "هماهنگی و بهینه‌سازی زیرسیستم‌ها"
                        } else {
                            "System Sync & Optimization"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isPersian) {
                            "${report.alignedSubsystemsCount} از ${report.totalSubsystemsCount} بخش کاملاً هماهنگ است"
                        } else {
                            "${report.alignedSubsystemsCount} of ${report.totalSubsystemsCount} subsystems aligned"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                VoidemBadge(
                    text = if (isPersian) "${report.overallHarmonyScorePercent}٪ هماهنگ" else "${report.overallHarmonyScorePercent}%",
                    color = VoidemSuccess
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunOmniSync,
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("run_unified_omni_sync_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "هماهنگ‌سازی کامل" else "Sync & Optimize",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { isStepsExpanded = !isStepsExpanded }
                        .testTag("toggle_omni_sync_trace_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isStepsExpanded) {
                                if (isPersian) "بستن جزئیات" else "Hide Details"
                            } else {
                                if (isPersian) "جزئیات فنی" else "Tech Details"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }

            if (isStepsExpanded) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "SHA-256: ${report.globalSha256DigestHex.take(12)}… • ${report.totalSyncDurationMs}ms • VACUUM ${report.sqliteBytesReclaimed / 1024}KB • FTS4:${report.mcpAndDiffsIndexedInFts4Count}",
                            color = VoidemSecondaryText,
                            fontSize = 10.5.sp,
                            fontFamily = MonoFontFamily
                        )
                        HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.5f))
                        report.steps.forEach { step ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) step.titleFa else step.titleEn,
                                        color = VoidemPrimaryText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) step.bridgeDetailFa else step.bridgeDetailEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.5.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                Text(
                                    text = "${step.latencyMs}ms",
                                    color = VoidemSuccess,
                                    fontSize = 10.5.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SteroidsVoidemCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
        shadowElevation = if (com.example.ui.theme.L.isDarkTheme) 0.dp else 1.5.dp
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}
