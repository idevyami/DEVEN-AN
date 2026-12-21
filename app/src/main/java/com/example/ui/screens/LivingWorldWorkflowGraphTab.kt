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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.ExecutableWorkflowNode
import com.example.models.MainUiState
import com.example.models.WorkflowExecutionPolicyMode
import com.example.models.WorkflowNodeCategory
import com.example.models.WorkflowNodeExecutionStatus
import com.example.ui.components.AutoPipelineStatusStrip
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.SimulationNoticeBanner
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemSectionHeader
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
internal fun ExecutableWorkflowGraphTab(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val isPersian = state.isPersian
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    val debuggerState by viewModel.workflowDebuggerState.collectAsStateWithLifecycle()
    val historyArchive by viewModel.historyArchive.collectAsStateWithLifecycle()
    val activeDualDiff by viewModel.activeDualDiff.collectAsStateWithLifecycle()
    val workflowPriorityRules by viewModel.workflowPriorityRules.collectAsStateWithLifecycle()
    val safetyCheckpoints by viewModel.safetyCheckpoints.collectAsStateWithLifecycle()
    var newNodeTitle by remember { mutableStateOf("") }
    var newNodeTarget by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(WorkflowNodeCategory.MULTI_APP_COUNCIL) }
    var requiresHumanGate by remember { mutableStateOf(true) }

    activeDualDiff?.let { diff ->
        com.example.ui.components.Wave20DualDiffDialog(
            diff = diff,
            isPersian = isPersian,
            onDismiss = { viewModel.closeDualDiff() }
        )
    }

    if (debuggerState.isOpen) {
        com.example.ui.components.Wave18WorkflowNodeDebuggerDialog(
            nodes = state.executableWorkflowNodes,
            debuggerState = debuggerState,
            isPersian = isPersian,
            isDarkTheme = state.isDarkTheme,
            onDismiss = { viewModel.closeNodeDebugger() },
            onSelectNode = { id -> viewModel.selectDebugNode(id) },
            onToggleDryRun = { dry -> viewModel.toggleDebuggerDryRun(dry) },
            onToggleBreakpoint = { id -> viewModel.toggleNodeBreakpoint(id) },
            onRunSingleNode = { id -> viewModel.runSingleNodeDebug(id) },
            historyEntries = historyArchive,
            onTogglePinHistory = { id -> viewModel.togglePinHistoryEntry(id) },
            onDeleteHistory = { id -> viewModel.deleteHistoryEntry(id) },
            onSaveHistoryToVault = { id -> viewModel.saveHistoryEntryToVault(id) },
            onClearUnpinnedHistory = { viewModel.clearUnpinnedHistory() },
            onCompareHistoryEntries = { left, right ->
                viewModel.openDualDiff(
                    leftTitle = "${left.category.badge} • ${left.title}",
                    leftText = left.fullContent,
                    rightTitle = "${right.category.badge} • ${right.title}",
                    rightText = right.fullContent
                )
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            VoidemSectionHeader(
                title = if (isPersian) "موتور گراف گردش‌کار و دروازه تایید انسانی (Human Approval Gate)" else "EXECUTABLE WORKFLOW GRAPH & HUMAN APPROVAL GATE",
                icon = Icons.Default.AccountTree,
                badgeText = "${state.executableWorkflowNodes.size} NODES"
            )
        }

        item {
            AutoPipelineStatusStrip(
                pipelineState = livePipelineState,
                isPersian = isPersian,
                onToggleAutoSync = { viewModel.toggleAutoPipelineSync(it) }
            )
        }

        livePipelineState.workflowLiveError?.let { wfErr ->
            item {
                LiveErrorStrip(
                    message = wfErr,
                    testTag = "workflow_live_error_banner"
                )
            }
        }

        item {
            VoidemPanel(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (state.awaitingApprovalNodeId != null) VoidemWarning else VoidemPrimaryAccent
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isPersian) "خط لوله خودکار: شورای ۹ اپ ⟵ MCP ⟵ تایید انسانی ⟵ خزانه" else "Pipeline: 9-App Council ⟵ MCP ⟵ Human Gate ⟵ Vault",
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (isPersian) {
                            "اجرای مرحله‌به‌مرحله گره‌ها با توقف خودکار در ایستگاه بازبینی انسانی، امکان جابجایی نوبت گره‌ها و قابلیت تلاش مجدد (Bounded Retry)"
                        } else {
                            "Step-by-step execution with automatic pause at Human Approval Checkpoints, live node reordering, and bounded retries"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_human_policy_governor_panel")
                            .background(VoidemSurfaceElevated, RoundedCornerShape(10.dp))
                            .border(1.dp, VoidemSecondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = if (isPersian) {
                                "سطح نظارت و تایید انسانی: ${state.activeWorkflowPolicy.titleFa}"
                            } else {
                                "Human Approval Policy: ${state.activeWorkflowPolicy.titleEn}"
                            },
                            color = VoidemSecondaryAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isPersian) state.activeWorkflowPolicy.descriptionFa else state.activeWorkflowPolicy.descriptionEn,
                            color = VoidemSecondaryText,
                            fontSize = 10.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(WorkflowExecutionPolicyMode.entries, key = { it.name }) { policy ->
                                val selected = state.activeWorkflowPolicy == policy
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectWorkflowExecutionPolicy(policy) },
                                    modifier = Modifier.testTag("policy_chip_${policy.name.lowercase()}"),
                                    label = {
                                        Text(
                                            text = policy.badge,
                                            fontSize = 10.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VoidemSecondaryAccent.copy(alpha = 0.25f),
                                        selectedLabelColor = VoidemSecondaryAccent
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { viewModel.startExecutableNodeGraph() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_node_graph_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "اجرای کامل گراف گردش‌کار از گره اول" else "Run Full Executable Workflow Graph",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { viewModel.openNodeDebugger() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_workflow_debugger_button"),
                        border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isPersian) {
                                "دیباگر زنده گره‌ها (${debuggerState.breakpointNodeIds.size} نقطه شکست)"
                            } else {
                                "Live Node Debugger (${debuggerState.breakpointNodeIds.size} BPs)"
                            },
                            color = VoidemNeonCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }

        items(state.executableWorkflowNodes, key = { it.id }) { node ->
            WorkflowNodeCard(
                node = node,
                isPersian = isPersian,
                canDelete = state.executableWorkflowNodes.size > 2,
                onApprove = { viewModel.approveHumanGateAndContinue(node.id) },
                onRejectRetry = { viewModel.rejectHumanGateAndRetry(node.id) },
                onMoveUp = { viewModel.moveWorkflowNodeOrder(node.id, true) },
                onMoveDown = { viewModel.moveWorkflowNodeOrder(node.id, false) },
                onToggleHumanGate = { viewModel.toggleWorkflowNodeHumanGate(node.id) },
                onRemove = { viewModel.removeWorkflowNode(node.id) },
                onSaveToVault = { viewModel.saveWorkflowNodeOutputToVault(node.id) },
                onOpenDebugger = { viewModel.openNodeDebugger(node.id) },
                hasBreakpoint = node.id in debuggerState.breakpointNodeIds,
                onUpdateDetails = { newTitle, newTarget, newCondition ->
                    viewModel.updateWorkflowNodeDetails(
                        nodeId = node.id,
                        newTitle = newTitle,
                        newTarget = newTarget,
                        newCondition = newCondition
                    )
                }
            )
        }

        item {
            VoidemExpandableProSection(
                titleFa = "افزودن مرحله جدید به خط اتوماسیون",
                titleEn = "Add Custom Workflow Step",
                isPersian = isPersian,
                badgeText = "+ NEW STEP",
                accentColor = VoidemSecondaryAccent
            ) {
                VoidemPanel(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = VoidemSecondaryAccent
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isPersian) "افزودن گره جدید به گراف گردش‌کار" else "ADD CUSTOM NODE TO WORKFLOW GRAPH",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(WorkflowNodeCategory.entries, key = { it.name }) { cat ->
                                val selected = cat == selectedCategory
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCategory = cat },
                                    label = {
                                        Text(
                                            text = if (isPersian) cat.titleFa else cat.titleEn,
                                            fontSize = 10.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(cat.colorHex).copy(alpha = 0.22f),
                                        selectedLabelColor = Color(cat.colorHex)
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = newNodeTitle,
                            onValueChange = { newNodeTitle = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_node_title_input"),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "عنوان گره (مثلاً: ممیزی کد توسط DeepSeek و Claude)..." else "Node title (e.g., Code Audit by DeepSeek & Claude)...",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = newNodeTarget,
                            onValueChange = { newNodeTarget = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_node_target_input"),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "ایجنت‌ها یا اپ‌های مسئول (مثلاً: Claude + Grok + MCP)..." else "Assigned agents/apps (e.g., Claude + Grok + MCP)...",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = requiresHumanGate,
                                    onCheckedChange = { requiresHumanGate = it },
                                    colors = CheckboxDefaults.colors(checkedColor = VoidemWarning)
                                )
                                Text(
                                    text = if (isPersian) "نیازمند ایستگاه تایید انسانی (Human Approval Gate)" else "Require Human Approval Checkpoint",
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp
                                )
                            }

                            Button(
                                onClick = {
                                    val fallbackTitle = if (isPersian) "گره ممیزی و سنتز سفارشی" else "Custom Audit & Synthesis Node"
                                    viewModel.addCustomWorkflowNode(
                                        title = newNodeTitle.ifBlank { fallbackTitle },
                                        target = newNodeTarget,
                                        category = selectedCategory,
                                        requiresApproval = requiresHumanGate
                                    )
                                    newNodeTitle = ""
                                    newNodeTarget = ""
                                },
                                modifier = Modifier.testTag("add_custom_node_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSecondaryAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = if (isPersian) "افزودن گره" else "Add Node", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Scheduled Background Automation, Self-Healing, Stress Simulator, CPM, Sync Bus & Monte Carlo
        item {
            var customJobTitle by remember { mutableStateOf("") }
            var customJobCron by remember { mutableStateOf("*/15 * * * *") }

            VoidemPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scheduled_automation_watcher_panel"),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPersian) {
                                    "اتوماسیون زمان‌بندی‌شده پس‌زمینه و پایش خودکار مخازن کد (Cron Watcher)"
                                } else {
                                    "Scheduled Background Automation & Automated Repo Watcher"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) {
                                    "اجرای دوره‌ای پایش GitHub، بازسازی ایندکس SQLite FTS4 و پشتیبان‌گیری رمزنگاری‌شده AES-256-GCM"
                                } else {
                                    "Periodic GitHub repo drift inspection, SQLite FTS4 re-indexing & AES-256-GCM auto-backup"
                                },
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                        VoidemBadge(
                            text = "${state.scheduledAutomationJobs.count { it.isEnabled }} ACTIVE",
                            color = VoidemSuccess
                        )
                    }

                    state.scheduledAutomationJobs.forEachIndexed { idx, job ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = VoidemSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (job.isEnabled) VoidemNeonCyan.copy(alpha = 0.5f) else VoidemBorderSubtle
                            )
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
                                            text = if (isPersian) job.titleFa else job.titleEn,
                                            color = VoidemPrimaryText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily
                                        )
                                        Text(
                                            text = "${job.targetSubsystem} • Cron: ${job.cronExpression} (${job.intervalLabel}) • Runs: ${job.runsCompleted}",
                                            color = VoidemNeonCyan,
                                            fontSize = 9.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                    VoidemBadge(
                                        text = if (job.isEnabled) "ENABLED" else "PAUSED",
                                        color = if (job.isEnabled) VoidemSuccess else VoidemWarning
                                    )
                                }

                                Text(
                                    text = if (isPersian) job.lastResultSummaryFa else job.lastResultSummaryEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = AppFontFamily
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { viewModel.triggerScheduledAutomationJobNow(job.id) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag(if (idx == 0) "trigger_scheduled_job_button" else "trigger_scheduled_job_${job.id}"),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VoidemNeonCyan,
                                            contentColor = VoidemOnAccent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isPersian) "اجرای فوری پایش" else "Run Watcher Now",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = AppFontFamily
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.toggleScheduledAutomationJob(job.id) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag(if (idx == 0) "toggle_scheduled_job_button" else "toggle_scheduled_job_${job.id}"),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (job.isEnabled) {
                                                if (isPersian) "توقف زمان‌بندی" else "Pause Schedule"
                                            } else {
                                                if (isPersian) "فعال‌سازی زمان‌بندی" else "Resume Schedule"
                                            },
                                            color = VoidemPrimaryAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily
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
                            value = customJobTitle,
                            onValueChange = { customJobTitle = it },
                            modifier = Modifier.weight(1.4f),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = if (isPersian) "عنوان پایش جدید..." else "New watcher title...",
                                    fontSize = 10.sp,
                                    color = VoidemMutedText
                                )
                            }
                        )
                        OutlinedTextField(
                            value = customJobCron,
                            onValueChange = { customJobCron = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "*/15 * * * *",
                                    fontSize = 10.sp,
                                    color = VoidemMutedText
                                )
                            }
                        )
                        Button(
                            onClick = {
                                viewModel.addScheduledAutomationJob(
                                    title = customJobTitle,
                                    cronExpression = customJobCron,
                                    targetSubsystem = "GITHUB_WATCHER"
                                )
                                customJobTitle = ""
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSecondaryAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    }

                    // SELF-HEALING ENGINE & ATOMIC ROLLBACK CHECKPOINT PANEL
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("self_healing_rollback_panel"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val heal = state.selfHealingReport
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) {
                                            "موتور خودترمیم‌گر خطا، تراکنش اتمیک و بازگشت به نقطه امن"
                                        } else {
                                            "Self-Healing Diagnostic Engine & Atomic Safe Rollback"
                                        },
                                        color = VoidemSuccess,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) heal.summaryFa else heal.summaryEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                VoidemBadge(
                                    text = "${heal.integrityScorePercent}% HEALTH",
                                    color = VoidemSuccess
                                )
                            }

                            val repairList = if (isPersian) heal.repairedItemsFa else heal.repairedItemsEn
                            repairList.forEach { itemText ->
                                Text(
                                    text = "✓ $itemText",
                                    color = VoidemPrimaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.runSelfHealingAndOptimizeWal() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("run_self_healing_button"),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VoidemSuccess,
                                        contentColor = VoidemOnAccent
                                    )
                                ) {
                                    Text(
                                        text = if (isPersian) "ترمیم خودکار و بهینه‌سازی WAL" else "Self-Heal & Optimize WAL",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                }

                                OutlinedButton(
                                    onClick = { viewModel.rollbackToSafeRestorePoint() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("atomic_rollback_button"),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, VoidemWarning)
                                ) {
                                    Text(
                                        text = if (isPersian) "بازگشت اتمیک به نقطه امن" else "Atomic Safe Rollback",
                                        color = VoidemWarning,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }
                    }

                    com.example.ui.components.Wave22SafetyCheckpointsCard(
                        checkpoints = safetyCheckpoints,
                        isPersian = isPersian,
                        onRestoreCheckpoint = { id -> viewModel.restoreSafetyCheckpoint(id) },
                        onDeleteCheckpoint = { id -> viewModel.deleteSafetyCheckpoint(id) }
                    )

                    // MULTI-AGENT & MCP STRESS SIMULATOR + LIVE RED-TEAM SECURITY AUDITOR
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stress_and_security_audit_panel"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val stress = state.latestStressSimulationReport
                            val sec = state.latestSecurityAuditReport

                            if (state.isDeveloperDiagnosticsEnabled) {
                                SimulationNoticeBanner(
                                    isPersian = isPersian,
                                    detailFa = "بخش تست استرس ترافیکی یک شبیه‌ساز آزمایشی محلی است؛ ممیزی امنیتی روی پیکربندی فعلی اجرا می‌شود.",
                                    detailEn = "The traffic stress test runs a local diagnostic simulation; the security scan audits local workspace state.",
                                    testTag = "sim_banner_stress_simulator"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) {
                                            "شبیه‌ساز بار ترافیکی ایجنت‌ها و MCP + ممیزی امنیتی زنده"
                                        } else {
                                            "Multi-Agent & MCP Stress Simulator + Live Security Auditor"
                                        },
                                        color = VoidemNeonCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) stress.summaryFa else stress.summaryEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                VoidemBadge(
                                    text = "${sec.postureBadge} (${sec.overallSecurityScore}%)",
                                    color = VoidemSuccess
                                )
                            }

                            if (state.isDeveloperDiagnosticsEnabled) {
                                stress.endpointMetrics.take(3).forEach { ep ->
                                    Text(
                                        text = "⚡ [SIM] ${ep.targetName} [${ep.targetCategory}] -> p50=${ep.p50LatencyMs}ms, p95=${ep.p95LatencyMs}ms, p99=${ep.p99LatencyMs}ms (${ep.circuitBreakerState})",
                                        color = VoidemPrimaryText,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }

                            Text(
                                text = if (isPersian) sec.summaryFa else sec.summaryEn,
                                color = VoidemSuccess,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )

                            sec.findings.forEach { finding ->
                                Text(
                                    text = "🛡️ [${finding.cweCode} • ${finding.severityBadge}] ${if (isPersian) finding.titleFa else finding.titleEn}",
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }

                            if (state.isDeveloperDiagnosticsEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SimulationOriginBadge(
                                        isPersian = isPersian,
                                        testTag = "sim_badge_stress_simulator"
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.isDeveloperDiagnosticsEnabled) {
                                    Button(
                                        onClick = { viewModel.runMcpAndCouncilStressSimulation(48, 240) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("run_stress_simulation_button"),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VoidemNeonCyan,
                                            contentColor = VoidemOnAccent
                                        )
                                    ) {
                                        Text(
                                            text = if (isPersian) "تست استرس آزمایشی (۲۴۰)" else "Run Stress Sim (240 Reqs)",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                }

                                Button(
                                    onClick = { viewModel.runLiveSecurityAndPrivacyAudit(true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("run_live_security_audit_button"),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VoidemSecondaryAccent,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(
                                        text = if (isPersian) "اسکن امنیتی و ماسک کلیدها" else "Security Scan & Redact",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }
                    }

                    // CROSS-PROJECT CRITICAL PATH METHOD (CPM) & WORKLOAD BALANCER
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("critical_path_cpm_panel"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val cpm = state.criticalPathReport
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) {
                                            "تحلیلگر مسیر بحرانی پروژه‌ها (CPM) و توازن خودکار بار متخصصین"
                                        } else {
                                            "Cross-Project Critical Path Method (CPM) & Specialist Balancer"
                                        },
                                        color = VoidemWarning,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) cpm.summaryFa else cpm.summaryEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                VoidemBadge(
                                    text = "BALANCE ${cpm.workloadBalanceScorePercent}%",
                                    color = VoidemSuccess
                                )
                            }

                            Text(
                                text = "Distribution: ${cpm.specialistDistributionSummary}",
                                color = VoidemNeonCyan,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )

                            cpm.criticalNodes.take(4).forEach { node ->
                                Text(
                                    text = "${if (node.isOnCriticalPath) "🔥 [CRITICAL]" else "◦ [SLACK ${node.slackMinutes}m]"} ${node.taskTitle} (${node.assignedSpecialty.name} • ${node.estimatedMinutes}m)",
                                    color = if (node.isOnCriticalPath) VoidemWarning else VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }

                            Button(
                                onClick = { viewModel.runCriticalPathAnalysisAndBalanceTasks() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_cpm_workload_balancer_button"),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemWarning,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "محاسبه مسیر بحرانی (CPM) و توزیع متوازن تسک‌ها بین متخصصین"
                                    } else {
                                        "Recompute Critical Path (CPM) & Auto-Balance Specialist Workload"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }

                    // GLOBAL REACTIVE CROSS-SUBSYSTEM SYNC BUS LEDGER
                    val pulses = state.globalSyncPulses
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_sync_bus_ledger_panel"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.55f))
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
                                            "🔄 گذرگاه رویداد و همگام‌سازی خودکار سراسری زیرسیستم‌ها"
                                        } else {
                                            "🔄 Global Reactive Cross-Subsystem Sync Bus Ledger"
                                        },
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) {
                                            "زنجیره بلادرنگ: شورا ⬅ پرامپت ⬅ خزانه ⬅ SQLite FTS4 ⬅ پروژه‌ها"
                                        } else {
                                            "Live Propagation: COUNCIL ➔ FORGE ➔ VAULT ➔ SQLITE_FTS4 ➔ PROJECTS_CPM"
                                        },
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                VoidemBadge(
                                    text = "${pulses.size} PULSES",
                                    color = VoidemNeonCyan
                                )
                            }

                            pulses.take(3).forEach { pulse ->
                                Text(
                                    text = "⚡ [${pulse.sourceSubsystem}] -> ${pulse.targetSubsystemsChain} (${pulse.latencyMs}ms)",
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                    }

                    // MONTE CARLO PROJECT RISK & SCHEDULE SIMULATOR (1,000 TRIALS)
                    if (state.isDeveloperDiagnosticsEnabled) {
                    val mc = state.monteCarloRiskReport
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("monte_carlo_risk_simulator_panel"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimulationNoticeBanner(
                                isPersian = isPersian,
                                detailFa = "تحلیل ریسک مونت‌کارلو یک شبیه‌ساز آماری آزمایشی (۱۰۰۰ تکرار) برای برآورد بازه زمانی است.",
                                detailEn = "Monte Carlo risk forecast runs a 1,000-trial statistical simulation for schedule estimation only.",
                                testTag = "sim_banner_monte_carlo"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) {
                                            "🎲 موتور شبیه‌ساز تصمیم‌گیری و پیش‌بینی ریسک پروژه‌ها (Monte Carlo)"
                                        } else {
                                            "🎲 Monte Carlo Project Risk & Delivery Simulator (1,000 Trials)"
                                        },
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) mc.summaryFa else mc.summaryEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                                SimulationOriginBadge(
                                    isPersian = isPersian,
                                    labelOverride = "SIM • ${mc.deliveryConfidencePercent}%",
                                    testTag = "sim_badge_monte_carlo"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VoidemBadge(
                                    text = "P50: ${mc.p50MedianDurationMinutes}m",
                                    color = VoidemNeonCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                VoidemBadge(
                                    text = "P90: ${mc.p90HighConfidenceMinutes}m",
                                    color = VoidemWarning,
                                    modifier = Modifier.weight(1f)
                                )
                                VoidemBadge(
                                    text = "P99: ${mc.p99StressCaseMinutes}m",
                                    color = VoidemSecondaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            mc.topRiskFactors.take(3).forEach { rf ->
                                Text(
                                    text = "⚠️ ${rf.taskTitle} [Opt:${rf.optimisticMinutes}m | Likely:${rf.mostLikelyMinutes}m | Pess:${rf.pessimisticMinutes}m • Var:${rf.riskVariancePercent}%]",
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }

                            Button(
                                onClick = { viewModel.runMonteCarloProjectRiskSimulator(1000) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_monte_carlo_risk_sim_button"),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSecondaryAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "اجرای شبیه‌سازی ۱۰۰۰ دوره‌ای مونت‌کارلو (آزمایشی)"
                                    } else {
                                        "Run 1,000-Trial Monte Carlo Risk Simulation (Demo)"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                    }
                }
            }
        }

        item(key = "wave20_workflow_priority_rules") {
            com.example.ui.components.Wave20WorkflowPriorityRulesCard(
                rules = workflowPriorityRules,
                isPersian = isPersian,
                workflowNodes = state.executableWorkflowNodes,
                onAddRule = { name, trigger, prio, action, targetNodeId ->
                    viewModel.addWorkflowPriorityRule(name, trigger, prio, action, targetNodeId)
                },
                onUpdateRule = { ruleId, name, trigger, prio, action, targetNodeId ->
                    viewModel.updateWorkflowPriorityRule(ruleId, name, trigger, prio, action, targetNodeId)
                },
                onToggleRule = { viewModel.toggleWorkflowPriorityRule(it) },
                onDeleteRule = { viewModel.deleteWorkflowPriorityRule(it) },
                onTestRule = { viewModel.testWorkflowPriorityRule(it) }
            )
        }
    }
}

