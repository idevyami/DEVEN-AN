package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.example.skills.LiveNodeStatus
import com.example.skills.RecordedSkill
import com.example.skills.SkillBranchCondition
import com.example.skills.SkillChainExecutionReport
import com.example.skills.SkillChainWorkflow
import com.example.ui.components.SkillChainInteractiveGraph
import com.example.ui.components.SkillGraphNodeItem
import com.example.ui.components.VoidemBadge
import com.example.ui.theme.AppFontFamily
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

private fun nodeStatusColor(status: LiveNodeStatus): Color = when (status) {
    LiveNodeStatus.PENDING -> VoidemSecondaryText
    LiveNodeStatus.RUNNING -> VoidemWarning
    LiveNodeStatus.SUCCEEDED -> VoidemSuccess
    LiveNodeStatus.SKIPPED -> VoidemMutedText
    LiveNodeStatus.FAILED -> VoidemDanger
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualFlowAndChainsTabSection(
    isPersian: Boolean,
    recordedSkills: List<RecordedSkill>,
    skillChains: List<SkillChainWorkflow>,
    liveChainNodeStatuses: Map<String, LiveNodeStatus>,
    liveSkillStepStatuses: Map<String, LiveNodeStatus>,
    latestChainReport: SkillChainExecutionReport?,
    onCreateChain: (
        title: String,
        firstSkillId: String,
        secondSkillId: String,
        condition: SkillBranchCondition,
        keyword: String,
        thirdSkillId: String?
    ) -> Unit,
    onRunChain: (chainId: String, initialInput: String) -> Unit,
    onRunSingleSkill: (skillId: String) -> Unit,
    onReorderChainNodes: (chainId: String, fromIndex: Int, toIndex: Int) -> Unit,
    onCycleChainNodeCondition: (chainId: String, nodeId: String) -> Unit,
    onReorderSkillSteps: (skillId: String, fromIndex: Int, toIndex: Int) -> Unit
) {
    var graphModeChain by remember { mutableStateOf(true) }
    var selectedChainId by remember(skillChains) {
        mutableStateOf(skillChains.firstOrNull()?.id.orEmpty())
    }
    var selectedSkillId by remember(recordedSkills) {
        mutableStateOf(recordedSkills.firstOrNull()?.id.orEmpty())
    }
    var chainInputTopic by remember { mutableStateOf("") }

    // Chain Builder State
    var newChainTitle by remember { mutableStateOf("") }
    var firstSkillPick by remember(recordedSkills) { mutableStateOf(recordedSkills.firstOrNull()?.id.orEmpty()) }
    var secondSkillPick by remember(recordedSkills) { mutableStateOf(recordedSkills.getOrNull(1)?.id ?: recordedSkills.firstOrNull()?.id.orEmpty()) }
    var thirdSkillPick by remember { mutableStateOf<String?>(null) }
    var pickedCondition by remember { mutableStateOf(SkillBranchCondition.IF_PREV_SUCCESS) }
    var conditionKeyword by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("visual_flow_and_chains_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Visual Flowchart Node Graph & Live Monitor
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = VoidemSurface,
            border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        VoidemBadge(text = "FLOW GRAPH", color = VoidemNeonCyan)
                        VoidemBadge(text = "DRAG & REORDER", color = VoidemSuccess)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterTogglePill(
                            label = if (isPersian) "زنجیره" else "Chains",
                            active = graphModeChain,
                            accent = VoidemNeonCyan,
                            onClick = { graphModeChain = true }
                        )
                        FilterTogglePill(
                            label = if (isPersian) "گام‌های مهارت" else "Skill Steps",
                            active = !graphModeChain,
                            accent = VoidemPrimaryAccent,
                            onClick = { graphModeChain = false }
                        )
                    }
                }

                Text(
                    text = if (isPersian) "گراف تعاملی مهارت‌ها و جابجایی گام‌ها با کشیدن" else "Interactive Skill Graph & Drag-to-Reorder Studio",
                    color = VoidemPrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = AppFontFamily
                )

                if (graphModeChain) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        skillChains.forEach { chain ->
                            val active = selectedChainId == chain.id
                            FilterTogglePill(
                                label = if (isPersian) chain.titleFa.take(32) else chain.titleEn.take(32),
                                active = active,
                                accent = VoidemSecondaryAccent,
                                onClick = { selectedChainId = chain.id }
                            )
                        }
                    }

                    val activeChain = remember(skillChains, selectedChainId) {
                        skillChains.firstOrNull { it.id == selectedChainId } ?: skillChains.firstOrNull()
                    }
                    if (activeChain != null) {
                        val sortedNodes = remember(activeChain.nodes) {
                            activeChain.nodes.sortedBy { it.orderIndex }
                        }
                        val graphItems = remember(sortedNodes, recordedSkills, liveChainNodeStatuses, isPersian) {
                            sortedNodes.mapIndexed { idx, node ->
                                val targetSkill = recordedSkills.firstOrNull { it.id == node.skillId }
                                val nodeStatus = liveChainNodeStatuses[node.id] ?: LiveNodeStatus.PENDING
                                val conditionLabel = if (node.conditionKeyword.isNotBlank()) {
                                    "${if (isPersian) node.branchCondition.titleFa else node.branchCondition.titleEn} [${node.conditionKeyword}]"
                                } else {
                                    if (isPersian) node.branchCondition.titleFa else node.branchCondition.titleEn
                                }
                                SkillGraphNodeItem(
                                    id = node.id,
                                    orderIndex = idx + 1,
                                    title = targetSkill?.let { if (isPersian) it.titleFa else it.titleEn } ?: node.skillId,
                                    subtitle = conditionLabel,
                                    badge = node.branchCondition.badge,
                                    edgeLabel = "{{prev_output}} → ${node.branchCondition.badge}",
                                    targetSummary = targetSkill?.let {
                                        "${it.slug} • ${it.steps.size} ${if (isPersian) "گام" else "steps"}"
                                    } ?: node.skillId,
                                    accentColor = if (node.branchCondition == SkillBranchCondition.FALLBACK_ON_FAIL) {
                                        VoidemDanger
                                    } else {
                                        VoidemNeonCyan
                                    },
                                    status = nodeStatus,
                                    branchLaneOffsetFraction = if (
                                        node.branchCondition == SkillBranchCondition.FALLBACK_ON_FAIL ||
                                        node.branchCondition == SkillBranchCondition.IF_OUTPUT_CONTAINS
                                    ) 1f else 0f,
                                    isFallbackEdge = node.branchCondition == SkillBranchCondition.FALLBACK_ON_FAIL,
                                    canCycleEdgeCondition = idx > 0
                                )
                            }
                        }

                        SkillChainInteractiveGraph(
                            nodes = graphItems,
                            isPersian = isPersian,
                            primaryAccent = VoidemNeonCyan,
                            onMoveNode = { fromIdx, toIdx ->
                                onReorderChainNodes(activeChain.id, fromIdx, toIdx)
                            },
                            onCycleEdgeCondition = { nodeId ->
                                onCycleChainNodeCondition(activeChain.id, nodeId)
                            },
                            onRunFromOrTriggerNode = { selected ->
                                val matchingChainNode = sortedNodes.firstOrNull { it.id == selected.id }
                                if (matchingChainNode != null) {
                                    onRunSingleSkill(matchingChainNode.skillId)
                                }
                            }
                        )

                        OutlinedTextField(
                            value = chainInputTopic,
                            onValueChange = { chainInputTopic = it },
                            label = {
                                Text(
                                    text = if (isPersian) "ورودی شروع زنجیره (اختیاری)" else "Initial Chain Input (optional)",
                                    fontSize = 12.sp
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chain_initial_input"),
                            singleLine = true,
                            colors = skillStudioFieldColors()
                        )

                        Button(
                            onClick = { onRunChain(activeChain.id, chainInputTopic) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("run_active_chain_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemNeonCyan,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "اجرای زنده زنجیره با پایش گراف" else "Run Live Chained Workflow",
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        recordedSkills.forEach { skill ->
                            FilterTogglePill(
                                label = if (isPersian) skill.titleFa.take(28) else skill.titleEn.take(28),
                                active = selectedSkillId == skill.id,
                                accent = VoidemPrimaryAccent,
                                onClick = { selectedSkillId = skill.id }
                            )
                        }
                    }
                    val activeSkill = remember(recordedSkills, selectedSkillId) {
                        recordedSkills.firstOrNull { it.id == selectedSkillId } ?: recordedSkills.firstOrNull()
                    }
                    if (activeSkill != null) {
                        val sortedSteps = remember(activeSkill.steps) {
                            activeSkill.steps.sortedBy { it.orderIndex }
                        }
                        val stepAccent = categoryAccentColor(activeSkill.category)
                        val stepGraphItems = remember(sortedSteps, liveSkillStepStatuses, isPersian, stepAccent) {
                            sortedSteps.mapIndexed { idx, step ->
                                val st = liveSkillStepStatuses[step.id] ?: LiveNodeStatus.PENDING
                                SkillGraphNodeItem(
                                    id = step.id,
                                    orderIndex = idx + 1,
                                    title = if (isPersian) step.titleFa else step.titleEn,
                                    subtitle = "${step.targetAppOrControl} → ${step.payloadTemplate.take(48)}",
                                    badge = step.actionType.badge,
                                    edgeLabel = if (idx == 0) "ENTRY" else "STEP $idx → ${idx + 1}",
                                    targetSummary = "${step.actionType.badge} • ${step.targetAppOrControl}\n${step.payloadTemplate}",
                                    accentColor = stepAccent,
                                    status = st,
                                    branchLaneOffsetFraction = if (step.requiresApproval) 0.7f else 0f,
                                    isFallbackEdge = false,
                                    canCycleEdgeCondition = false
                                )
                            }
                        }

                        SkillChainInteractiveGraph(
                            nodes = stepGraphItems,
                            isPersian = isPersian,
                            primaryAccent = stepAccent,
                            onMoveNode = { fromIdx, toIdx ->
                                onReorderSkillSteps(activeSkill.id, fromIdx, toIdx)
                            },
                            onCycleEdgeCondition = null,
                            onRunFromOrTriggerNode = { onRunSingleSkill(activeSkill.id) }
                        )

                        Button(
                            onClick = { onRunSingleSkill(activeSkill.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("run_visual_skill_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "اجرای مهارت و نمایش وضعیت گام‌ها" else "Execute Skill & Highlight Nodes",
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }

        // 2. Latest Chain Execution Trace Card
        if (latestChainReport != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chain_execution_trace_card"),
                shape = RoundedCornerShape(16.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isPersian) "گزارش اجرای زنجیره‌ای (${latestChainReport.completedAt})" else "Chain Execution Trace (${latestChainReport.completedAt})",
                        color = VoidemSuccess,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    latestChainReport.traces.forEach { trace ->
                        val color = nodeStatusColor(trace.status)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VoidemBackground.copy(alpha = 0.78f))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VoidemBadge(text = if (isPersian) trace.status.labelFa else trace.status.labelEn, color = color)
                                    VoidemBadge(text = trace.branchCondition.badge, color = VoidemNeonCyan)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = trace.skillTitle,
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = trace.outputSummary,
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. New Conditional Skill Chain Builder
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AccountTree, contentDescription = null, tint = VoidemSecondaryAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (isPersian) "ساخت زنجیره شرطی جدید بین مهارت‌ها" else "Build New Conditional Skill Chain",
                        color = VoidemSecondaryAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }

                OutlinedTextField(
                    value = newChainTitle,
                    onValueChange = { newChainTitle = it },
                    label = { Text(if (isPersian) "عنوان زنجیره مهارت" else "Chain Workflow Title", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_chain_title_input"),
                    singleLine = true,
                    colors = skillStudioFieldColors()
                )

                Text(
                    text = if (isPersian) "گره ۱ (شروع):" else "Node 1 (Entry Skill):",
                    color = VoidemPrimaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recordedSkills.forEach { s ->
                        FilterTogglePill(
                            label = if (isPersian) s.titleFa.take(26) else s.titleEn.take(26),
                            active = firstSkillPick == s.id,
                            accent = VoidemPrimaryAccent,
                            onClick = { firstSkillPick = s.id }
                        )
                    }
                }

                Text(
                    text = if (isPersian) "شرط شاخه‌بندی به گره ۲:" else "Branch Condition to Node 2:",
                    color = VoidemWarning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkillBranchCondition.entries.forEach { cond ->
                        FilterTogglePill(
                            label = if (isPersian) cond.titleFa else cond.titleEn,
                            active = pickedCondition == cond,
                            accent = VoidemWarning,
                            onClick = { pickedCondition = cond }
                        )
                    }
                }

                if (pickedCondition == SkillBranchCondition.IF_OUTPUT_CONTAINS) {
                    OutlinedTextField(
                        value = conditionKeyword,
                        onValueChange = { conditionKeyword = it },
                        label = { Text(if (isPersian) "کلمه کلیدی شرط (مثلاً OK یا Gemini)" else "Match Keyword (e.g. OK or Gemini)", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = skillStudioFieldColors()
                    )
                }

                Text(
                    text = if (isPersian) "گره ۲ (هدف شرطی):" else "Node 2 (Conditional Target):",
                    color = VoidemSuccess,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recordedSkills.forEach { s ->
                        FilterTogglePill(
                            label = if (isPersian) s.titleFa.take(26) else s.titleEn.take(26),
                            active = secondSkillPick == s.id,
                            accent = VoidemSuccess,
                            onClick = { secondSkillPick = s.id }
                        )
                    }
                }

                Text(
                    text = if (isPersian) "گره ۳ Fallback در خطا (اختیاری):" else "Optional Node 3 Fallback:",
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterTogglePill(
                        label = if (isPersian) "بدون گره ۳" else "None",
                        active = thirdSkillPick == null,
                        accent = VoidemSecondaryText,
                        onClick = { thirdSkillPick = null }
                    )
                    recordedSkills.forEach { s ->
                        FilterTogglePill(
                            label = if (isPersian) s.titleFa.take(24) else s.titleEn.take(24),
                            active = thirdSkillPick == s.id,
                            accent = VoidemDanger,
                            onClick = { thirdSkillPick = s.id }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (firstSkillPick.isNotBlank() && secondSkillPick.isNotBlank()) {
                            onCreateChain(
                                newChainTitle,
                                firstSkillPick,
                                secondSkillPick,
                                pickedCondition,
                                conditionKeyword,
                                thirdSkillPick
                            )
                            newChainTitle = ""
                            conditionKeyword = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("create_skill_chain_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemSecondaryAccent)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = VoidemSecondaryAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "ثبت زنجیره شرطی در گراف" else "Save Conditional Chain to Graph",
                        color = VoidemSecondaryAccent,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterTogglePill(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent.copy(alpha = 0.24f) else VoidemBackground,
        border = BorderStroke(1.dp, if (active) accent else VoidemBorderSubtle)
    ) {
        Text(
            text = label,
            color = if (active) accent else VoidemSecondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFontFamily,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}
