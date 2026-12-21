package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mcp.RealMcpHttpJsonRpcClient
import com.example.models.McpServerNode
import com.example.models.UnifiedLivePipelineState
import com.example.models.VaultRagUiState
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
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

@Composable
fun AutoPipelineStatusStrip(
    pipelineState: UnifiedLivePipelineState,
    isPersian: Boolean,
    onToggleAutoSync: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = pipelineState.pipelineFeed.firstOrNull()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("auto_pipeline_status_strip"),
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (pipelineState.autoPipelineEnabled) VoidemSuccess.copy(alpha = 0.45f) else VoidemBorderSubtle
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = null,
                        tint = if (pipelineState.autoPipelineEnabled) VoidemSuccess else VoidemMutedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isPersian) "خط لوله خودکار حافظه مشترک" else "Shared Vault Auto-Pipeline",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "${pipelineState.autoSyncedNotesCount} همگام‌سازی خزانه • ${pipelineState.contextInjectionsCount} تزریق زمینه FTS4"
                            } else {
                                "${pipelineState.autoSyncedNotesCount} vault syncs • ${pipelineState.contextInjectionsCount} FTS4 injections"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
                Switch(
                    checked = pipelineState.autoPipelineEnabled,
                    onCheckedChange = onToggleAutoSync,
                    modifier = Modifier.testTag("auto_pipeline_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidemOnAccent,
                        checkedTrackColor = VoidemSuccess
                    )
                )
            }
            if (latest != null) {
                Text(
                    text = "[${latest.sourceSubsystem} -> ${latest.targetSubsystem}] ${if (isPersian) latest.summaryFa else latest.summaryEn}",
                    color = VoidemNeonCyan,
                    fontSize = 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = AppFontFamily
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultRagAndEnrichCard(
    viewModel: MainViewModel,
    pipelineState: UnifiedLivePipelineState,
    isPersian: Boolean,
    onSelectNoteByTitle: (String) -> Unit
) {
    var ragQuestion by rememberSaveable { mutableStateOf("") }

    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_rag_enrich_card"),
        accentColor = VoidemNeonCyan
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = VoidemNeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isPersian) "پرسش‌وپاسخ زنده RAG و غنی‌سازی خزانه" else "Live Gemini Vault RAG & Note Enrichment",
                        color = VoidemPrimaryText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
                VoidemBadge(text = "FTS4 + GEMINI 4", color = VoidemNeonCyan)
            }

            OutlinedTextField(
                value = ragQuestion,
                onValueChange = { ragQuestion = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_rag_question_input"),
                label = {
                    Text(
                        text = if (isPersian) "پرسش از تمام یادداشت‌ها و حافظه خزانه..." else "Ask across all Vault notes & FTS4 index...",
                        fontFamily = AppFontFamily
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.askVaultRagQuestion(ragQuestion) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_rag_ask_btn"),
                    enabled = pipelineState.vaultRagState !is VaultRagUiState.Loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemNeonCyan,
                        contentColor = VoidemOnAccent
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "تحلیل RAG زنده" else "Ask Vault RAG",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                OutlinedButton(
                    onClick = { viewModel.enrichActiveObsidianNoteWithGemini() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_enrich_active_note_btn"),
                    enabled = !pipelineState.noteEnrichmentLoading,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "غنی‌سازی یادداشت فعال" else "Enrich Active Note",
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }

            pipelineState.noteEnrichmentError?.let { enrichErr ->
                LiveErrorStrip(message = enrichErr, testTag = "vault_enrich_error_banner")
            }

            when (val rag = pipelineState.vaultRagState) {
                is VaultRagUiState.Idle -> Unit
                is VaultRagUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VoidemNeonCyan)
                        Text(
                            text = if (isPersian) "بازیابی FTS4 و استنتاج Gemini برای «${rag.question}»..." else "Retrieving FTS4 context & reasoning on '${rag.question}'...",
                            color = VoidemSecondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
                is VaultRagUiState.Error -> {
                    LiveErrorStrip(message = rag.message, testTag = "vault_rag_error_banner")
                }
                is VaultRagUiState.Success -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_rag_answer_card"),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${rag.confidencePercent}% • ${rag.retrievedSourcesCount} sources • ${rag.latencyMs}ms",
                                    color = VoidemSuccess,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                                OutlinedButton(
                                    onClick = { viewModel.saveVaultRagAnswerAsNote() },
                                    modifier = Modifier.testTag("vault_rag_save_note_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isPersian) "ذخیره در خزانه" else "Save as Note",
                                        fontSize = 10.5.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                            Text(
                                text = rag.answerMarkdown,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                fontFamily = AppFontFamily
                            )
                            if (rag.citedNoteTitles.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rag.citedNoteTitles.forEach { cited ->
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onSelectNoteByTitle(cited) },
                                            color = VoidemPrimaryAccent.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "[[$cited]]",
                                                color = VoidemPrimaryAccent,
                                                fontSize = 10.5.sp,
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
        }
    }
}

@Composable
fun LiveNotebookLmAiCard(
    viewModel: MainViewModel,
    pipelineState: UnifiedLivePipelineState,
    isPersian: Boolean
) {
    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_notebooklm_ai_card"),
        accentColor = VoidemSecondaryAccent
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPersian) "تولید زنده راهنمای مطالعه و اسکریپت پادکست NotebookLM" else "Live Gemini NotebookLM Study Guide & Audio Script",
                    color = VoidemPrimaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.weight(1f)
                )
                VoidemBadge(text = "GEMINI 4", color = VoidemSecondaryAccent)
            }
            pipelineState.notebookLmAiError?.let { err ->
                LiveErrorStrip(message = err, testTag = "notebooklm_ai_error_banner")
            }
            Button(
                onClick = { viewModel.synthesizeLiveNotebookLmStudyGuide() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("synthesize_live_notebooklm_btn"),
                enabled = !pipelineState.notebookLmAiLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidemSecondaryAccent,
                    contentColor = VoidemOnAccent
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (pipelineState.notebookLmAiLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VoidemOnAccent)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = if (isPersian) "ساخت بسته مطالعه زنده از یادداشت‌های خزانه" else "Synthesize Live Study Guide from Vault",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }
        }
    }
}

@Composable
fun ForgeLiveGeminiEngineerCard(
    viewModel: MainViewModel,
    pipelineState: UnifiedLivePipelineState,
    currentDirective: String,
    isPersian: Boolean
) {
    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("forge_live_gemini_card"),
        accentColor = VoidemNeonCyan
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPersian) "مهندسی و ممیزی ۴محوره پرامپت با Gemini زنده" else "Live Gemini Prompt Engineer & 4-Axis Audit",
                    color = VoidemPrimaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.weight(1f)
                )
                VoidemBadge(text = "4-AXIS AUDIT", color = VoidemNeonCyan)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.engineerPromptWithLiveGemini(currentDirective) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("forge_live_engineer_btn"),
                    enabled = !pipelineState.forgeAiLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemNeonCyan,
                        contentColor = VoidemOnAccent
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "ساخت پرامپت زنده" else "Live Engineer",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                OutlinedButton(
                    onClick = { viewModel.refineActivePromptWithLiveGemini("Maximize precision, vault context grounding & safety constraints") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("forge_live_refine_btn"),
                    enabled = !pipelineState.forgeAiLoading,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "بهینه‌سازی نسخه فعال" else "Refine Active",
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }

            pipelineState.forgeAiError?.let { err ->
                LiveErrorStrip(message = err, testTag = "forge_ai_error_banner")
            }

            pipelineState.lastPromptScoreBreakdown?.let { score ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forge_score_breakdown_card"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoidemBadge(text = "OVERALL ${score.overallScore}/100", color = VoidemSuccess)
                            VoidemBadge(text = "Clarity ${score.clarityScore}", color = VoidemNeonCyan)
                            VoidemBadge(text = "Structure ${score.structureScore}", color = VoidemPrimaryAccent)
                            VoidemBadge(text = "Safety ${score.safetyScore}", color = VoidemSecondaryAccent)
                            VoidemBadge(text = "Context ${score.contextScore}", color = VoidemWarning)
                        }
                        Text(
                            text = score.auditNote,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveMcpHttpDiscoveryCard(
    viewModel: MainViewModel,
    pipelineState: UnifiedLivePipelineState,
    activeServer: McpServerNode?,
    isPersian: Boolean
) {
    var sessionAuthHeader by rememberSaveable { mutableStateOf("") }
    val isRemoteHttp = activeServer != null && RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint(activeServer.endpoint)

    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_mcp_http_discovery_card"),
        accentColor = if (isRemoteHttp) VoidemSuccess else VoidemWarning
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = null,
                        tint = if (isRemoteHttp) VoidemSuccess else VoidemWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isPersian) "کشف زنده ابزارهای MCP روی شبکه (HTTP JSON-RPC 2.0)" else "Live MCP HTTP JSON-RPC 2.0 Discovery",
                        color = VoidemPrimaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
                VoidemBadge(
                    text = if (isRemoteHttp) "STREAMABLE HTTP" else "LOCAL IPC",
                    color = if (isRemoteHttp) VoidemSuccess else VoidemWarning
                )
            }

            if (activeServer != null) {
                Text(
                    text = "${activeServer.name} • ${activeServer.endpoint}",
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontFamily = MonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                OutlinedTextField(
                    value = sessionAuthHeader,
                    onValueChange = { sessionAuthHeader = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mcp_auth_header_input"),
                    label = {
                        Text(
                            text = if (isPersian) "توکن احراز هویت (اختیاری • فقط در نشست فعلی)" else "Optional Bearer Token (in-memory only)",
                            fontFamily = AppFontFamily
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        viewModel.discoverLiveMcpServerTools(
                            serverId = activeServer.id,
                            authHeader = sessionAuthHeader.takeIf { it.isNotBlank() }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mcp_live_discover_btn"),
                    enabled = !pipelineState.mcpLiveLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (pipelineState.mcpLiveLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VoidemOnAccent)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isPersian) "اتصال و کشف زنده ابزارها (initialize + tools/list)" else "Initialize & Discover Tools (JSON-RPC 2.0)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            if (pipelineState.mcpLastDiscoverySummary.isNotBlank()) {
                Text(
                    text = pipelineState.mcpLastDiscoverySummary,
                    color = VoidemSuccess,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily
                )
            }

            pipelineState.mcpLiveError?.let { err ->
                LiveErrorStrip(message = err, testTag = "mcp_live_error_banner")
            }
        }
    }
}

@Composable
fun ProjectAiDecomposerCard(
    viewModel: MainViewModel,
    pipelineState: UnifiedLivePipelineState,
    activeProjectName: String,
    isPersian: Boolean
) {
    var goalInput by rememberSaveable { mutableStateOf("") }

    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_ai_decompose_card"),
        accentColor = VoidemPrimaryAccent
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPersian) "تجزیه هوشمند هدف پروژه «$activeProjectName» به وظایف" else "Live Gemini Goal-to-Tasks Decomposer",
                    color = VoidemPrimaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.weight(1f)
                )
                VoidemBadge(text = "GEMINI 4", color = VoidemPrimaryAccent)
            }

            OutlinedTextField(
                value = goalInput,
                onValueChange = { goalInput = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_ai_goal_input"),
                label = {
                    Text(
                        text = if (isPersian) "هدف یا قابلیت جدید را بنویسید تا به وظایف اولویت‌بندی‌شده تبدیل شود..." else "Describe a goal to decompose into prioritized tasks...",
                        fontFamily = AppFontFamily
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Button(
                onClick = {
                    viewModel.decomposeActiveProjectGoalWithGemini(goalInput)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_ai_decompose_btn"),
                enabled = !pipelineState.projectDecompositionLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidemPrimaryAccent,
                    contentColor = VoidemOnAccent
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (pipelineState.projectDecompositionLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VoidemOnAccent)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = if (isPersian) "تجزیه و افزودن وظایف با Gemini زنده" else "Decompose Goal into Tasks (Live AI)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }

            pipelineState.projectDecompositionError?.let { err ->
                LiveErrorStrip(message = err, testTag = "project_ai_error_banner")
            }
        }
    }
}

@Composable
fun LiveErrorStrip(
    message: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "Retry",
    retryTestTag: String? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = VoidemDanger.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = VoidemDanger,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = message,
                color = VoidemDanger,
                fontSize = 11.5.sp,
                fontFamily = AppFontFamily,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .let { base -> if (retryTestTag != null) base.testTag(retryTestTag) else base },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, VoidemDanger)
                ) {
                    Text(
                        text = retryLabel,
                        color = VoidemDanger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }
    }
}
