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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.IntegrationAvailabilityState
import com.example.models.MainUiState
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.LiveMcpHttpDiscoveryCard
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemSectionHeader
import com.example.ui.components.Wave13GitHubCodeExplorerSection
import com.example.ui.components.Wave14GitHubLiveWriteOpsSection
import com.example.ui.components.Wave15GitHubPrAndIssueInboxSection
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

@Composable
internal fun ConduitMcpBridgeTab(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    isPro: Boolean
) {
    val haptic = LocalHapticFeedback.current
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    val githubWriteOpsState by viewModel.githubWriteOpsState.collectAsStateWithLifecycle()
    val githubExplorerState by viewModel.githubExplorerState.collectAsStateWithLifecycle()
    val githubInboxState by viewModel.githubInboxState.collectAsStateWithLifecycle()
    var conduitFilter by remember { mutableIntStateOf(0) }
    var customMcpName by remember { mutableStateOf("") }
    var customMcpEndpoint by remember { mutableStateOf("") }

    val activeMcpServer = state.mcpServers.firstOrNull { it.id == state.activeMcpServerId }
        ?: state.mcpServers.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("conduit_mcp_bridge_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val filterLabels = listOf(
                if (isPersian) "همه ابزارها" else "All Tools",
                if (isPersian) "سرورهای MCP" else "MCP Servers",
                if (isPersian) "سرویس‌ها و گیت‌هاب" else "Cloud & GitHub"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterLabels.indices.toList(), key = { it }) { idx ->
                    val selected = conduitFilter == idx
                    FilterChip(
                        selected = selected,
                        onClick = { conduitFilter = idx },
                        label = {
                            Text(
                                text = filterLabels[idx],
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemSuccess.copy(alpha = 0.22f),
                            selectedLabelColor = VoidemSuccess
                        )
                    )
                }
            }
        }

        if (conduitFilter == 0 || conduitFilter == 1) {
            item {
                VoidemSectionHeader(
                    title = if (isPersian) "سرورهای متصل MCP و ابزارهای کدنویسی" else "MODEL CONTEXT PROTOCOL (MCP) SERVERS",
                    icon = Icons.Default.Hub,
                    badgeText = "${state.mcpServers.count { it.isConnected }}/${state.mcpServers.size} ONLINE",
                    accentColor = VoidemSuccess
                )
            }

            item {
                LiveMcpHttpDiscoveryCard(
                    viewModel = viewModel,
                    pipelineState = livePipelineState,
                    activeServer = activeMcpServer,
                    isPersian = isPersian
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.mcpServers, key = { it.id }) { server ->
                        val isSelected = server.id == activeMcpServer?.id
                        VoidemPanel(
                            modifier = Modifier
                                .width(245.dp)
                                .clickable { viewModel.selectMcpServer(server.id) }
                                .testTag("mcp_server_card_${server.id}"),
                            accentColor = if (isSelected) VoidemSuccess else VoidemBorderSubtle
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (server.isConnected) VoidemSuccess else VoidemWarning)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = server.name,
                                            color = VoidemPrimaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    if (isPro) {
                                        Text(
                                            text = server.transportType,
                                            color = VoidemPrimaryAccent,
                                            fontSize = 9.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                }
                                if (isPro) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = server.endpoint,
                                        color = VoidemMutedText,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isPro) {
                                            "${server.tools.size} Tools • ${server.latencyMs}ms"
                                        } else {
                                            if (isPersian) "${server.tools.size} ابزار آماده" else "${server.tools.size} Tools"
                                        },
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.toggleMcpServerConnection(server.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (server.isConnected) VoidemSuccess.copy(alpha = 0.18f) else VoidemWarning.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = if (server.isConnected) {
                                                if (isPersian) "متصل" else "ONLINE"
                                            } else {
                                                if (isPersian) "آماده‌باش" else "STANDBY"
                                            },
                                            color = if (server.isConnected) VoidemSuccess else VoidemWarning,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active MCP Server Tool Inspector & Live Invoker
            activeMcpServer?.let { server ->
                item {
                    VoidemPanel(
                        modifier = Modifier.fillMaxWidth(),
                        accentColor = VoidemSuccess
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isPersian) {
                                    "ابزارهای قابل اجرای ${server.name}"
                                } else {
                                    "Executable Tools on ${server.name}"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (isPro) {
                                Text(
                                    text = "Resources: ${server.resources.joinToString(", ")}",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            server.tools.forEach { tool ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(VoidemSurfaceElevated)
                                        .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isPro) "tools/call → ${tool.name}" else tool.name,
                                                color = VoidemSuccess,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = MonoFontFamily
                                            )
                                            Text(
                                                text = tool.description,
                                                color = VoidemSecondaryText,
                                                fontSize = 11.sp
                                            )
                                            if (isPro) {
                                                Text(
                                                    text = "Schema: ${tool.inputSchemaSummary}",
                                                    color = VoidemMutedText,
                                                    fontSize = 9.sp,
                                                    fontFamily = MonoFontFamily
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.invokeMcpToolRpc(server.id, tool.name, tool.samplePayload)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = VoidemSuccess,
                                                contentColor = VoidemOnAccent
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("invoke_mcp_${tool.name}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isPersian) "اجرا" else "Run",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (server.lastRpcOutput.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = VoidemBorderSubtle)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isPersian) "نتیجه اجرای ابزار:" else "Tool Output:",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(VoidemSurfaceElevated)
                                        .border(1.dp, VoidemSuccess.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = server.lastRpcOutput,
                                        color = VoidemSuccess,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (conduitFilter == 0 || conduitFilter == 2) {
            item {
                VoidemSectionHeader(
                    title = if (isPersian) "اتصال به سرویس‌ها و گیت‌هاب" else "UNIFIED INTEGRATION REGISTRY",
                    icon = Icons.Default.CheckCircle,
                    badgeText = "${state.integrationRegistry.size} CONNECTORS",
                    accentColor = VoidemPrimaryAccent
                )
            }

            item {
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("integration_registry_panel"),
                    accentColor = VoidemPrimaryAccent
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        state.integrationRegistry.forEach { connector ->
                            val statusColor = when (connector.availability) {
                                IntegrationAvailabilityState.CONNECTED -> VoidemSuccess
                                IntegrationAvailabilityState.EXPORT_BRIDGE_READY -> VoidemNeonCyan
                                IntegrationAvailabilityState.CONFIGURED_STANDBY -> VoidemPrimaryAccent
                                IntegrationAvailabilityState.REQUIRES_AUTHORIZATION -> VoidemWarning
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(VoidemSurfaceElevated)
                                    .border(1.dp, statusColor.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isPersian) connector.nameFa else connector.nameEn,
                                            color = VoidemPrimaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        if (isPro) {
                                            Text(
                                                text = "${connector.categoryBadge} • SCOPE: ${connector.permissionScope}",
                                                color = statusColor,
                                                fontSize = 9.sp,
                                                fontFamily = MonoFontFamily
                                            )
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.cycleIntegrationConnectorState(connector.id) }
                                            .testTag("cycle_integration_${connector.id}"),
                                        shape = RoundedCornerShape(8.dp),
                                        color = statusColor.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = connector.availability.badge,
                                            color = statusColor,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = if (isPersian) connector.capabilitiesSummaryFa else connector.capabilitiesSummaryEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp
                                )
                                if (isPro) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isPersian) connector.lastExecutionSummaryFa else connector.lastExecutionSummaryEn,
                                        color = VoidemMutedText,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { viewModel.executeIntegrationConnectorAction(connector.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exec_integration_${connector.id}"),
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isPersian) "تست و اجرای اتصال" else "Test & Run Connector",
                                        color = statusColor,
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

        // Progressive Disclosure for Custom MCP Registration & Scoped Read/Write Approval Boundaries
        item {
            VoidemExpandableProSection(
                titleFa = "تنظیمات پیشرفته MCP و مجوزهای خواندن/نوشتن GitHub",
                titleEn = "Custom MCP Endpoint & Scoped Read/Write Approvals",
                isPersian = isPersian,
                accentColor = VoidemWarning,
                badgeText = "${state.scopedProductivityOps.size} OPS"
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isPersian) "افزودن سرور MCP جدید به پل ارتباطی" else "Register Custom MCP Server Endpoint",
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customMcpName,
                                    onValueChange = { customMcpName = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = {
                                        Text(
                                            text = if (isPersian) "نام سرور (مثلاً GitHub MCP)" else "Server Name",
                                            fontSize = 11.sp,
                                            color = VoidemMutedText
                                        )
                                    },
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = customMcpEndpoint,
                                    onValueChange = { customMcpEndpoint = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = {
                                        Text(
                                            text = "sse://localhost:8090/mcp",
                                            fontSize = 11.sp,
                                            color = VoidemMutedText
                                        )
                                    },
                                    singleLine = true
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    viewModel.registerCustomMcpServer(customMcpName, customMcpEndpoint)
                                    customMcpName = ""
                                    customMcpEndpoint = ""
                                },
                                border = BorderStroke(1.dp, VoidemSuccess),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "اتصال سرور به شبکه MCP" else "Bind MCP Server to Conduit",
                                    color = VoidemSuccess,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Scoped GitHub & Google Workspace Read/Write Approval Boundary
                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_workspace_scoped_ops_panel"),
                        accentColor = VoidemWarning
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isPersian) {
                                    "مرز تفکیک خواندن/نوشتن GitHub و Google Workspace"
                                } else {
                                    "GitHub & Workspace Read/Write Approval Boundary"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            state.scopedProductivityOps.forEach { op ->
                                val opColor = if (!op.requiresWriteApproval || op.isWriteApproved) VoidemSuccess else VoidemWarning
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(VoidemSurfaceElevated)
                                        .border(1.dp, opColor.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                                        .padding(9.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isPersian) op.operationNameFa else op.operationNameEn,
                                                color = VoidemPrimaryText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${op.serviceBadge} • ${op.accessLevelBadge}",
                                                color = opColor,
                                                fontSize = 9.sp,
                                                fontFamily = MonoFontFamily
                                            )
                                        }
                                        if (op.requiresWriteApproval) {
                                            OutlinedButton(
                                                onClick = { viewModel.toggleProductivityOpWriteApproval(op.id) },
                                                modifier = Modifier.testTag("toggle_write_approval_${op.id}"),
                                                border = BorderStroke(1.dp, opColor),
                                                shape = RoundedCornerShape(6.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = if (op.isWriteApproved) {
                                                        if (isPersian) "مجوز نوشتن: تاییدشده" else "WRITE: APPROVED"
                                                    } else {
                                                        if (isPersian) "نیازمند تایید نوشتن" else "APPROVE WRITE"
                                                    },
                                                    color = opColor,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isPersian) op.lastExecutionSummaryFa else op.lastExecutionSummaryEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = { viewModel.executeScopedProductivityOperation(op.id) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("exec_scoped_op_${op.id}"),
                                        border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) "اجرای عملیات در محدوده مجوز" else "Execute Scoped Operation",
                                            color = VoidemPrimaryAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live GitHub REST API v3 Repository Explorer, Codebase AST Analyzer & PR Studio
                    val gh = state.githubRepoInspection
                    var repoSlugInput by remember(gh.repoSlug) { mutableStateOf(gh.repoSlug) }
                    var branchInput by remember(gh.branch) { mutableStateOf(gh.branch) }
                    var prTitleInput by remember { mutableStateOf("feat(deven): integrate multi-agent workflow & SQLite FTS4") }
                    val commitMsgInput = "chore(core): sync synthesized architecture & prompt specs"

                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_live_api_and_ast_panel"),
                        accentColor = VoidemNeonCyan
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
                                            "تحلیلگر زنده مخزن GitHub REST API v3 و استودیو Branch / PR"
                                        } else {
                                            "Live GitHub REST API v3 Codebase Analyzer & Branch/PR Studio"
                                        },
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${gh.connectionModeBadge} • SHA: ${gh.lastCommitSha} • HEALTH: ${gh.architectureHealthScore}%",
                                        color = VoidemNeonCyan,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = repoSlugInput,
                                    onValueChange = { repoSlugInput = it },
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .testTag("github_repo_slug_input"),
                                    placeholder = { Text("owner/repo (e.g., google/gson)", fontSize = 10.sp) },
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = branchInput,
                                    onValueChange = { branchInput = it },
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .testTag("github_branch_input"),
                                    placeholder = { Text("main", fontSize = 10.sp) },
                                    singleLine = true
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = { viewModel.inspectGitHubRepositoryLive(repoSlugInput, branchInput) },
                                enabled = !livePipelineState.githubInspectLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("inspect_github_repo_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemNeonCyan,
                                    contentColor = VoidemOnAccent
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                if (livePipelineState.githubInspectLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = VoidemOnAccent
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = if (livePipelineState.githubInspectLoading) {
                                        if (isPersian) "در حال واکشی زنده از GitHub REST API v3..." else "FETCHING LIVE GITHUB REST API v3..."
                                    } else {
                                        if (isPersian) {
                                            "واکشی زنده مخزن از GitHub REST API v3"
                                        } else {
                                            "INSPECT LIVE GITHUB REPO (REST API v3)"
                                        }
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
                                )
                            }

                            livePipelineState.githubInspectError?.let { ghErr ->
                                Spacer(modifier = Modifier.height(6.dp))
                                LiveErrorStrip(
                                    message = ghErr,
                                    testTag = "github_inspect_error_banner",
                                    onRetry = { viewModel.inspectGitHubRepositoryLive(repoSlugInput, branchInput) },
                                    retryLabel = if (isPersian) "تلاش مجدد" else "Retry",
                                    retryTestTag = "github_inspect_retry_button"
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Column {
                                    val isLiveGitHubMetrics = gh.connectionModeBadge.contains("GITHUB", ignoreCase = true)
                                    Text(
                                        text = if (isLiveGitHubMetrics) {
                                            "SIZE(KB): ${gh.totalLinesAnalyzed} • SOURCE FILES: ${gh.kotlinClassesCount} • ROOT ENTRIES: ${gh.filesInspected.size}"
                                        } else {
                                            "LINES: ${gh.totalLinesAnalyzed} • CLASSES: ${gh.kotlinClassesCount} • COMPOSABLES: ${gh.composableFunctionsCount}"
                                        },
                                        color = VoidemPrimaryAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (isPersian) gh.findingsSummaryFa else gh.findingsSummaryEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "FILES: ${gh.filesInspected.joinToString(", ").ifBlank { "—" }}",
                                        color = VoidemMutedText,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Wave13GitHubCodeExplorerSection(
                                viewModel = viewModel,
                                repoSlugInput = repoSlugInput,
                                branchInput = branchInput,
                                isPersian = isPersian
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Wave14GitHubLiveWriteOpsSection(
                                writeState = githubWriteOpsState,
                                repoSlug = repoSlugInput,
                                defaultBranch = branchInput,
                                isPersian = isPersian,
                                onLoadBranches = { repo -> viewModel.loadGitHubBranches(repo) },
                                onCreateIssue = { repo, title, body, labelsCsv ->
                                    viewModel.createLiveGitHubIssue(
                                        repoSlug = repo,
                                        title = title,
                                        body = body,
                                        labelsCsv = labelsCsv
                                    )
                                },
                                onCreatePullRequest = { repo, title, body, head, base, isDraft ->
                                    viewModel.createLiveGitHubPullRequest(
                                        repoSlug = repo,
                                        title = title,
                                        body = body,
                                        headBranch = head,
                                        baseBranch = base,
                                        isDraft = isDraft
                                    )
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            val prFileQaState by viewModel.prFileAiQaState.collectAsStateWithLifecycle()
                            val prEngineeringState by viewModel.prEngineeringState.collectAsStateWithLifecycle()
                            val displayDensity by viewModel.displayDensityMode.collectAsStateWithLifecycle()
                            Wave15GitHubPrAndIssueInboxSection(
                                inboxState = githubInboxState,
                                defaultRepoSlug = repoSlugInput,
                                hasSessionPat = githubExplorerState.hasSessionPat,
                                isPersian = isPersian,
                                onLoadInbox = { slug -> viewModel.loadGitHubOpenInbox(slug) },
                                onFilterChange = { mode -> viewModel.setGitHubInboxFilter(mode) },
                                onSelectItem = { item -> viewModel.selectGitHubInboxItem(item) },
                                onRunAiDiffReview = { viewModel.reviewSelectedGitHubItemWithGemini() },
                                onCommentDraftChange = { draft -> viewModel.updateGitHubCommentDraft(draft) },
                                onUseAiReviewAsComment = { viewModel.applyAiReviewAsGitHubCommentDraft() },
                                onPostLiveComment = { viewModel.postLiveGitHubComment() },
                                fileQaState = prFileQaState,
                                onSelectFileForQa = { name -> viewModel.selectPrFileForAiQa(name) },
                                onUpdateFileQuestion = { q -> viewModel.updatePrFileQuestion(q) },
                                onAskGeminiAboutFile = { file -> viewModel.askGeminiAboutPrFile(file) },
                                engineeringState = prEngineeringState,
                                isCompactDensity = displayDensity == com.example.models.DisplayDensityMode.COMPACT,
                                onToggleCompactDensity = { viewModel.toggleDisplayDensityMode() },
                                onGenerateUnitTests = { file -> viewModel.generatePrTestsForFile(file) },
                                onRunSecurityAudit = { file -> viewModel.runPrSecurityAuditForFile(file) },
                                onSaveArtifactToVault = { title, md -> viewModel.savePrArtifactToVault(title, md) }
                            )
                        }
                    }
                }
            }
        }
    }
}
