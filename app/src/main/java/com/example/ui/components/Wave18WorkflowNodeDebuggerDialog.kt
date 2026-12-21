package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.ExecutableWorkflowNode
import com.example.models.HistoryArchiveEntry
import com.example.models.WorkflowDebuggerUiState
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Wave 18 Live Workflow Node Debugger & Payload Inspector modal.
 * Allows selecting any node, toggling Breakpoints, switching Dry-Run vs Live Commit,
 * stepping/running a single node, and inspecting input/output JSON traces & step logs.
 */
@Composable
fun Wave18WorkflowNodeDebuggerDialog(
    nodes: List<ExecutableWorkflowNode>,
    debuggerState: WorkflowDebuggerUiState,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelectNode: (String) -> Unit,
    onToggleDryRun: (Boolean) -> Unit,
    onToggleBreakpoint: (String) -> Unit,
    onRunSingleNode: (String) -> Unit,
    historyEntries: List<HistoryArchiveEntry> = emptyList(),
    onTogglePinHistory: (String) -> Unit = {},
    onDeleteHistory: (String) -> Unit = {},
    onSaveHistoryToVault: (String) -> Unit = {},
    onClearUnpinnedHistory: () -> Unit = {},
    onCompareHistoryEntries: ((HistoryArchiveEntry, HistoryArchiveEntry) -> Unit)? = null
) {
    val activeNode = nodes.firstOrNull { it.id == debuggerState.activeNodeId } ?: nodes.firstOrNull()
    val trace = activeNode?.let { debuggerState.tracesByNodeId[it.id] }
    val hasBreakpoint = activeNode?.id?.let { it in debuggerState.breakpointNodeIds } == true
    var activeTab by remember { mutableStateOf("DEBUG") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("wave18_workflow_debugger_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            imageVector = Icons.Outlined.BugReport,
                            contentDescription = null,
                            tint = VoidemNeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = if (isPersian) "دیباگر زنده گره‌های گردش‌کار" else "Live Workflow Node Debugger",
                                color = VoidemPrimaryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) {
                                    "${debuggerState.breakpointNodeIds.size} نقطه شکست فعال"
                                } else {
                                    "${debuggerState.breakpointNodeIds.size} active breakpoints"
                                },
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_workflow_debugger_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (isPersian) "بستن دیباگر" else "Close debugger",
                            tint = VoidemSecondaryText
                        )
                    }
                }

                // Tab strip: Debugger vs Searchable History Archive
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == "DEBUG",
                        onClick = { activeTab = "DEBUG" },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("debugger_tab_live"),
                        label = {
                            Text(
                                text = if (isPersian) "دیباگر زنده" else "Live Debugger",
                                fontSize = 11.5.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    )
                    FilterChip(
                        selected = activeTab == "HISTORY",
                        onClick = { activeTab = "HISTORY" },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("debugger_tab_history"),
                        label = {
                            Text(
                                text = if (isPersian) "تاریخچه (${historyEntries.size})" else "History (${historyEntries.size})",
                                fontSize = 11.5.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    )
                }

                if (activeTab == "HISTORY") {
                    Wave19HistoryArchiveSection(
                        entries = historyEntries,
                        isPersian = isPersian,
                        onTogglePin = onTogglePinHistory,
                        onDelete = onDeleteHistory,
                        onSaveToVault = onSaveHistoryToVault,
                        onClearUnpinned = onClearUnpinnedHistory,
                        onCompareEntries = onCompareHistoryEntries
                    )
                } else {
                // Node selector strip
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(nodes, key = { it.id }) { node ->
                        val isSelected = node.id == activeNode?.id
                        val isBp = node.id in debuggerState.breakpointNodeIds
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectNode(node.id) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("debug_node_chip_${node.id}"),
                            label = {
                                Text(
                                    text = "${if (isBp) "● " else ""}${node.orderIndex}. ${(if (isPersian) node.titleFa else node.titleEn).take(16)}",
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                        )
                    }
                }

                if (activeNode != null) {
                    AnimatedContent(
                        targetState = activeNode.id,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "debug_node_transition"
                    ) { _ ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VoidemSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (hasBreakpoint) VoidemWarning.copy(alpha = 0.65f) else VoidemBorderSubtle
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) activeNode.titleFa else activeNode.titleEn,
                                        color = VoidemPrimaryText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = "ID: ${activeNode.id} • ${activeNode.category.badge} • STATUS: ${activeNode.status.name}",
                                        color = VoidemNeonCyan,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = "IF (${activeNode.conditionExpression})",
                                        color = VoidemSecondaryText,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }

                            // Dry-Run toggle
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VoidemSurfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isPersian) "حالت آزمایشی (Dry-Run)" else "Dry-Run Mode",
                                            color = VoidemPrimaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = AppFontFamily
                                        )
                                        Text(
                                            text = if (isPersian) "بدون تغییر وضعیت اصلی گراف" else "Inspect trace without mutating live graph",
                                            color = VoidemSecondaryText,
                                            fontSize = 10.5.sp,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                    Switch(
                                        checked = debuggerState.dryRunMode,
                                        onCheckedChange = onToggleDryRun,
                                        modifier = Modifier.testTag("debugger_dry_run_switch")
                                    )
                                }
                            }

                            // Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleBreakpoint(activeNode.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("debugger_toggle_breakpoint_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (hasBreakpoint) VoidemWarning else VoidemBorderSubtle
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PauseCircle,
                                        contentDescription = null,
                                        tint = if (hasBreakpoint) VoidemWarning else VoidemSecondaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (hasBreakpoint) {
                                            if (isPersian) "حذف شکست" else "Clear BP"
                                        } else {
                                            if (isPersian) "نقطه شکست" else "Breakpoint"
                                        },
                                        fontSize = 11.5.sp,
                                        color = if (hasBreakpoint) VoidemWarning else VoidemPrimaryText
                                    )
                                }

                                Button(
                                    onClick = { onRunSingleNode(activeNode.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = VoidemPrimaryAccent),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .heightIn(min = 48.dp)
                                        .testTag("debugger_step_run_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isPersian) "اجرای تکی (Step)" else "Step Node",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (trace != null) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = VoidemSurfaceElevated,
                                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("debugger_trace_output_panel")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .padding(12.dp)
                                                .horizontalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "TRACE • ${trace.lastStatus.name} • ${trace.lastDurationMs}ms • ~${trace.estimatedTokens} tok • ${trace.updatedAtLabel}",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (trace.errorMessage != null) VoidemDanger else VoidemSuccess
                                            )
                                            trace.errorMessage?.let { err ->
                                                Text(
                                                    text = "ERROR: $err",
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 10.5.sp,
                                                    color = VoidemDanger
                                                )
                                            }
                                            Text(
                                                text = "── LOGS ──\n${trace.logs.joinToString("\n")}",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                color = VoidemPrimaryText
                                            )
                                            Text(
                                                text = "── INPUT ──\n${trace.inputPayloadJson}",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                color = VoidemSecondaryText
                                            )
                                            Text(
                                                text = "── OUTPUT ──\n${trace.outputPayloadJson}",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                color = VoidemNeonCyan
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = if (isPersian) {
                                        "برای مشاهده لاگ اجرا و JSON ورودی/خروجی، روی «اجرای تکی (Step)» بزنید."
                                    } else {
                                        "Tap 'Step Node' to inspect live trace logs and input/output JSON."
                                    },
                                    color = VoidemSecondaryText,
                                    fontSize = 11.5.sp,
                                    fontFamily = AppFontFamily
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
