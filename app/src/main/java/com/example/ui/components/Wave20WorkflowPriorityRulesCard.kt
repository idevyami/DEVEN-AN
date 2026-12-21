package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.ExecutableWorkflowNode
import com.example.models.TaskPriority
import com.example.models.WorkflowPriorityRule
import com.example.models.WorkflowRuleAction
import com.example.models.WorkflowRuleTrigger

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Wave20WorkflowPriorityRulesCard(
    rules: List<WorkflowPriorityRule>,
    isPersian: Boolean,
    onAddRule: (name: String, trigger: WorkflowRuleTrigger, priority: TaskPriority, action: WorkflowRuleAction, targetNodeId: String) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onTestRule: (String) -> Unit,
    modifier: Modifier = Modifier,
    workflowNodes: List<ExecutableWorkflowNode> = emptyList(),
    onUpdateRule: ((ruleId: String, name: String, trigger: WorkflowRuleTrigger, priority: TaskPriority, action: WorkflowRuleAction, targetNodeId: String) -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var editingRuleId by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf("") }
    var draftTrigger by remember { mutableStateOf(WorkflowRuleTrigger.TASK_CREATED) }
    var draftPriority by remember { mutableStateOf(TaskPriority.HIGH) }
    var draftAction by remember { mutableStateOf(WorkflowRuleAction.FLAG_HUMAN_GATE) }
    var draftTargetNodeId by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("wave20_workflow_rules_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
                    .testTag("workflow_rules_header_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoMode,
                        contentDescription = if (isPersian) "قوانین خودکار" else "Automation rules",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isPersian) "قوانین هوشمند اولویت تسک" else "Priority Workflow Rules",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isPersian) {
                                "${rules.count { it.isEnabled }} قانون فعال از ${rules.size}"
                            } else {
                                "${rules.count { it.isEnabled }} active of ${rules.size} rules"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }

            if (expanded) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))

                // Existing rules
                if (rules.isEmpty()) {
                    Text(
                        text = if (isPersian) "هنوز قانونی تعریف نشده است." else "No automation rules configured yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rules.forEach { rule ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("workflow_rule_item_${rule.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${rule.requiredPriority.name} • ${if (isPersian) rule.trigger.labelFa else rule.trigger.labelEn} → ${if (isPersian) rule.action.labelFa else rule.action.labelEn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val targetLabel = workflowNodes.firstOrNull { it.id == rule.targetNodeId }
                                            ?.let { if (isPersian) it.titleFa else it.titleEn }
                                        if (!targetLabel.isNullOrBlank()) {
                                            Text(
                                                text = "→ $targetLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        if (rule.fireCount > 0) {
                                            Text(
                                                text = if (isPersian) "اجرا: ${rule.fireCount} بار • ${rule.lastTriggeredLabel}"
                                                else "Fired ${rule.fireCount}× • ${rule.lastTriggeredLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = rule.isEnabled,
                                        onCheckedChange = { onToggleRule(rule.id) },
                                        modifier = Modifier.testTag("workflow_rule_switch_${rule.id}")
                                    )
                                    if (onUpdateRule != null) {
                                        IconButton(
                                            onClick = {
                                                editingRuleId = rule.id
                                                draftName = rule.name
                                                draftTrigger = rule.trigger
                                                draftPriority = rule.requiredPriority
                                                draftAction = rule.action
                                                draftTargetNodeId = rule.targetNodeId
                                            },
                                            modifier = Modifier.testTag("workflow_rule_edit_${rule.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = if (isPersian) "ویرایش قانون" else "Edit rule",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onTestRule(rule.id) },
                                        modifier = Modifier.testTag("workflow_rule_test_${rule.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPersian) "آزمایش قانون" else "Test rule",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (editingRuleId == rule.id) editingRuleId = null
                                            onDeleteRule(rule.id)
                                        },
                                        modifier = Modifier.testTag("workflow_rule_delete_${rule.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = if (isPersian) "حذف قانون" else "Delete rule",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))

                // Compact inline rule creator / editor
                Text(
                    text = if (editingRuleId != null) {
                        if (isPersian) "ویرایش قانون انتخاب‌شده" else "Edit Selected Rule"
                    } else {
                        if (isPersian) "افزودن قانون جدید" else "New Priority Rule"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    placeholder = { Text(if (isPersian) "نام قانون (مثلاً بررسی تسک فوری)" else "Rule name (e.g. Gate High Tasks)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_rule_name_input")
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WorkflowRuleTrigger.entries.forEach { trigger ->
                        FilterChip(
                            selected = draftTrigger == trigger,
                            onClick = { draftTrigger = trigger },
                            label = { Text(if (isPersian) trigger.labelFa else trigger.labelEn) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaskPriority.entries.forEach { prio ->
                        FilterChip(
                            selected = draftPriority == prio,
                            onClick = { draftPriority = prio },
                            label = { Text(prio.name) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WorkflowRuleAction.entries.forEach { act ->
                        FilterChip(
                            selected = draftAction == act,
                            onClick = { draftAction = act },
                            label = { Text(if (isPersian) act.labelFa else act.labelEn) }
                        )
                    }
                }
                if (workflowNodes.isNotEmpty() && draftAction != WorkflowRuleAction.ARCHIVE_AUDIT_LOG) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isPersian) "گره هدف:" else "Target node:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = draftTargetNodeId.isBlank(),
                            onClick = { draftTargetNodeId = "" },
                            label = { Text(if (isPersian) "گره اول" else "First node") }
                        )
                        workflowNodes.take(6).forEach { node ->
                            FilterChip(
                                selected = draftTargetNodeId == node.id,
                                onClick = { draftTargetNodeId = node.id },
                                label = { Text("${node.orderIndex}. ${(if (isPersian) node.titleFa else node.titleEn).take(16)}") },
                                modifier = Modifier.testTag("workflow_rule_target_${node.id}")
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (editingRuleId != null) {
                        OutlinedButton(
                            onClick = {
                                editingRuleId = null
                                draftName = ""
                                draftTargetNodeId = ""
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("workflow_rule_cancel_edit_btn")
                        ) {
                            Text(if (isPersian) "انصراف" else "Cancel")
                        }
                    }
                    Button(
                        onClick = {
                            val eid = editingRuleId
                            if (eid != null && onUpdateRule != null) {
                                onUpdateRule(eid, draftName, draftTrigger, draftPriority, draftAction, draftTargetNodeId)
                            } else {
                                onAddRule(draftName, draftTrigger, draftPriority, draftAction, draftTargetNodeId)
                            }
                            editingRuleId = null
                            draftName = ""
                            draftTargetNodeId = ""
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp)
                            .testTag("workflow_rule_add_btn")
                    ) {
                        Icon(if (editingRuleId != null) Icons.Rounded.Edit else Icons.Rounded.Add, contentDescription = if (isPersian) "ذخیره قانون" else "Save rule")
                        Spacer(Modifier.size(4.dp))
                        Text(
                            if (editingRuleId != null) {
                                if (isPersian) "بروزرسانی قانون" else "Update Rule"
                            } else {
                                if (isPersian) "ذخیره قانون خودکار" else "Save Automation Rule"
                            }
                        )
                    }
                }
            }
        }
    }
}
