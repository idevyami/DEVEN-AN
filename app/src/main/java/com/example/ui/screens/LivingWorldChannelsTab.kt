package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.MainUiState
import com.example.ui.components.AutoPipelineStatusStrip
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemSectionHeader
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
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

@Composable
internal fun SharedMultiAgentChannelsTab(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val isPersian = state.isPersian
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    var channelInput by remember { mutableStateOf("") }
    val activeChannel = state.channels.firstOrNull { it.id == state.activeChannelId }
        ?: state.channels.firstOrNull()
        ?: return

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("shared_channels_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            VoidemSectionHeader(
                title = if (isPersian) "کانال‌های ارتباطی مشترک ایجنت‌ها (Shared Agent Channels)" else "SHARED MULTI-AGENT COMMUNICATION CHANNELS",
                icon = Icons.Default.Forum,
                badgeText = "${state.channels.size} CHANNELS",
                accentColor = VoidemSecondaryAccent
            )
        }

        item {
            AutoPipelineStatusStrip(
                pipelineState = livePipelineState,
                isPersian = isPersian,
                onToggleAutoSync = { viewModel.toggleAutoPipelineSync(it) }
            )
        }

        livePipelineState.channelsLiveError?.let { errMsg ->
            item {
                LiveErrorStrip(
                    message = errMsg,
                    testTag = "channels_live_error_banner"
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.channels, key = { it.id }) { ch ->
                    val selected = ch.id == activeChannel.id
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectChannel(ch.id) },
                        label = {
                            Text(
                                text = ch.name,
                                fontSize = 11.sp
                            )
                        }
                    )
                }
            }
        }

        item {
            VoidemPanel(
                modifier = Modifier.fillMaxWidth(),
                accentColor = VoidemSecondaryAccent
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = activeChannel.name,
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = activeChannel.description,
                        color = VoidemSecondaryText,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "PARTICIPANTS: ${activeChannel.participants.joinToString(" • ")}",
                        color = VoidemPrimaryAccent,
                        fontSize = 10.sp,
                        fontFamily = MonoFontFamily
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    activeChannel.messages.forEach { msg ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${msg.senderName} • ${msg.senderRole}",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                                Text(
                                    text = msg.timestamp,
                                    color = VoidemMutedText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.content,
                                color = VoidemSecondaryText,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = channelInput,
                            onValueChange = { channelInput = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "ارسال پیام یا دستور هماهنگی به کانال..." else "Post directive to shared channel...",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                val msg = channelInput.ifBlank {
                                    if (isPersian) "بررسی وضعیت همگام‌سازی شورا و دروازه تایید انسانی" else "Verify Council sync & Human Approval Gate"
                                }
                                viewModel.sendChannelMessage(activeChannel.id, msg)
                                channelInput = ""
                            },
                            modifier = Modifier.testTag("channels_send_msg_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSecondaryAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Text(text = if (isPersian) "ارسال" else "Send", fontSize = 11.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val topic = channelInput.ifBlank { activeChannel.description }
                            viewModel.runRoundtableDeliberation(activeChannel.id, topic)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("channels_live_roundtable_btn"),
                        border = BorderStroke(1.dp, VoidemNeonCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isPersian) "شروع میزگرد زنده ایجنت‌ها با Gemini" else "Run Live Gemini Channel Roundtable",
                            color = VoidemNeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Scoped External Agent Token Manager & Workflow Presets
        item {
            VoidemExpandableProSection(
                titleFa = "مدیریت مجوز ایجنت‌های خارجی و کتابخانه الگوهای گردش‌کار",
                titleEn = "External Agent Token Grants & Saved Workflow Presets",
                isPersian = isPersian,
                badgeText = "${state.scopedAgentGrants.size} GRANTS • ${state.savedWorkflowGraphSnapshots.size} PRESETS",
                accentColor = VoidemPrimaryAccent
            ) {
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scoped_channel_grants_panel"),
                    accentColor = VoidemPrimaryAccent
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
                                        "توکن‌های محدود ایجنت‌های خارجی و ایزولاسیون کانال (Scoped Grants)"
                                    } else {
                                        "Scoped External Agent Channel Grants (Zero Admin Token)"
                                    },
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activeChannel.isolationScope} • Project: ${activeChannel.projectId}",
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Button(
                                onClick = {
                                    viewModel.issueScopedAgentToken("Codex / GLM Agent", activeChannel.id)
                                },
                                modifier = Modifier.testTag("issue_scoped_token_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "+ صدور توکن محدود" else "+ Issue Scoped Token",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        state.scopedAgentGrants.forEach { grant ->
                            val statusColor = if (grant.isRevoked) VoidemDanger else VoidemSuccess
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${grant.agentName} • ${grant.transportMode}",
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (grant.isRevoked) "REVOKED" else "ACTIVE GRANT",
                                        color = statusColor,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Scopes: ${grant.allowedOperations.joinToString(", ")}",
                                    color = VoidemSecondaryText,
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
                                            viewModel.postScopedExternalAgentMessage(
                                                grantId = grant.id,
                                                content = "",
                                                idempotencyKey = "idem_${grant.id}_${activeChannel.messages.size}"
                                            )
                                        },
                                        enabled = !grant.isRevoked,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("post_scoped_${grant.id}"),
                                        border = BorderStroke(1.dp, VoidemSuccess),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) "ثبت گزارش با Idempotency" else "Post Deliverable (Idempotent)",
                                            color = VoidemSuccess,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (!grant.isRevoked) {
                                        OutlinedButton(
                                            onClick = { viewModel.revokeScopedAgentToken(grant.id) },
                                            modifier = Modifier.testTag("revoke_grant_${grant.id}"),
                                            border = BorderStroke(1.dp, VoidemDanger),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (isPersian) "لغو مجوز" else "Revoke",
                                                color = VoidemDanger,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_presets_and_retry_recovery_panel"),
                    accentColor = VoidemWarning
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        var presetNameInput by remember { mutableStateOf("") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = presetNameInput,
                                onValueChange = { presetNameInput = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("workflow_preset_name_input"),
                                singleLine = true,
                                label = {
                                    Text(
                                        text = if (isPersian) "نام الگوی گراف گردش‌کار برای ذخیره" else "Workflow Preset Title",
                                        fontSize = 10.sp
                                    )
                                }
                            )
                            Button(
                                onClick = {
                                    viewModel.saveCurrentNodeGraphAsPreset(presetNameInput)
                                    presetNameInput = ""
                                },
                                modifier = Modifier.testTag("save_workflow_preset_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "ذخیره گراف" else "Save Preset",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (state.isDeveloperDiagnosticsEnabled) {
                            Spacer(modifier = Modifier.height(8.dp))

                            SimulationOriginBadge(
                                isPersian = isPersian,
                                testTag = "sim_badge_bounded_retry"
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedButton(
                                onClick = { viewModel.simulateWorkflowNodeTransientFailureAndBoundedRetry() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("simulate_bounded_retry_recovery_button"),
                                border = BorderStroke(1.dp, VoidemWarning),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = VoidemWarning, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) {
                                        "تست آزمایشی خطای گذرا و بازیابی خودکار (Bounded Retry)"
                                    } else {
                                        "Test Transient Node Failure & Bounded Retry (Demo)"
                                    },
                                    color = VoidemWarning,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isPersian) "الگوهای ذخیره‌شده قابل بارگذاری:" else "Saved Executable Graph Presets:",
                            color = VoidemPrimaryAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        state.savedWorkflowGraphSnapshots.take(3).forEach { snap ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) snap.titleFa else snap.titleEn,
                                        color = VoidemPrimaryText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${snap.nodesCount} NODES • ${snap.policyBadge} • ${snap.savedAt}",
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.loadSavedWorkflowGraphPreset(snap.id) },
                                    modifier = Modifier.testTag("load_workflow_preset_${snap.id}"),
                                    border = BorderStroke(1.dp, VoidemSuccess),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "بارگذاری" else "Load",
                                        color = VoidemSuccess,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (state.workflowExecutionHistory.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isPersian) "تاریخچه اجرای گردش‌کار و بازیابی‌ها:" else "Workflow Execution & Recovery History:",
                                color = VoidemSecondaryAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            state.workflowExecutionHistory.take(3).forEach { run ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                        .border(1.dp, VoidemSecondaryAccent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "${run.resultStateBadge} • ${run.durationMs}ms • ${run.timestamp}",
                                        color = VoidemSuccess,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) run.summaryFa else run.summaryEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
