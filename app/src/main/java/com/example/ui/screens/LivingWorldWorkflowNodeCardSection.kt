package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.ExecutableWorkflowNode
import com.example.models.WorkflowNodeExecutionStatus
import com.example.ui.components.DevenRichMarkdownText
import com.example.ui.components.VoidemPanel
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Extracted modular WorkflowNodeCard from LivingWorldWorkflowGraphTab (Wave 19 modularization),
 * upgraded with spring animateContentSize transitions and 48.dp interactive touch targets.
 */
@Composable
internal fun WorkflowNodeCard(
    node: ExecutableWorkflowNode,
    isPersian: Boolean,
    canDelete: Boolean,
    onApprove: () -> Unit,
    onRejectRetry: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleHumanGate: () -> Unit,
    onRemove: () -> Unit,
    onSaveToVault: () -> Unit = {},
    onOpenDebugger: () -> Unit = {},
    hasBreakpoint: Boolean = false,
    onUpdateDetails: (String, String, String) -> Unit
) {
    var isEditingNode by remember(node.id) { mutableStateOf(false) }
    var editedTitle by remember(node.id, node.titleFa, node.titleEn) {
        mutableStateOf(if (isPersian) node.titleFa else node.titleEn)
    }
    var editedTarget by remember(node.id, node.assignedTarget) { mutableStateOf(node.assignedTarget) }
    var editedCondition by remember(node.id, node.conditionExpression) { mutableStateOf(node.conditionExpression) }

    val categoryColor = Color(node.category.colorHex)
    val statusColor = when (node.status) {
        WorkflowNodeExecutionStatus.COMPLETED, WorkflowNodeExecutionStatus.APPROVED -> VoidemSuccess
        WorkflowNodeExecutionStatus.RUNNING -> VoidemPrimaryAccent
        WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL -> VoidemWarning
        WorkflowNodeExecutionStatus.REJECTED_RETRYING, WorkflowNodeExecutionStatus.FAILED -> VoidemDanger
        WorkflowNodeExecutionStatus.IDLE -> VoidemMutedText
    }

    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("workflow_node_card_${node.id}"),
        accentColor = if (node.status == WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL) VoidemWarning else categoryColor
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(categoryColor.copy(alpha = 0.2f))
                            .border(1.dp, categoryColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${node.orderIndex}",
                            color = categoryColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = MonoFontFamily
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isPersian) node.titleFa else node.titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "${node.category.badge} • ${node.assignedTarget}",
                            color = categoryColor,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = node.status.name,
                        color = statusColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val nodeOutputText = if (isPersian) node.outputSummaryFa else node.outputSummaryEn
            DevenRichMarkdownText(
                markdown = nodeOutputText,
                isPersian = isPersian,
                textColor = VoidemSecondaryText
            )

            if (node.status == WorkflowNodeExecutionStatus.COMPLETED && nodeOutputText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onSaveToVault,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("workflow_node_save_vault_${node.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = if (isPersian) "ذخیره خروجی گره در خزانه Obsidian" else "Save Node Output to Vault",
                        color = VoidemSuccess,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleHumanGate() }
                        .testTag("toggle_gate_${node.id}"),
                    shape = RoundedCornerShape(8.dp),
                    color = if (node.requiresHumanApproval) VoidemWarning.copy(alpha = 0.16f) else VoidemSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (node.requiresHumanApproval) VoidemWarning.copy(alpha = 0.55f) else VoidemBorderSubtle
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (node.requiresHumanApproval) {
                                if (isPersian) "🛡 ایستگاه تایید: فعال" else "🛡 GATE: ON"
                            } else {
                                if (isPersian) "⚡ عبور خودکار" else "⚡ AUTO-PASS"
                            },
                            color = if (node.requiresHumanApproval) VoidemWarning else VoidemMutedText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("move_node_up_${node.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = if (isPersian) "انتقال گره به بالا" else "Move node up",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("move_node_down_${node.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isPersian) "انتقال گره به پایین" else "Move node down",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_node_${node.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = if (isPersian) "حذف گره از گراف" else "Delete node",
                                tint = VoidemDanger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { isEditingNode = !isEditingNode },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("toggle_edit_node_${node.id}"),
                    border = BorderStroke(1.dp, VoidemNeonCyan),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isEditingNode) {
                            if (isPersian) "بستن" else "Close"
                        } else {
                            if (isPersian) "ویرایش / شرط" else "Edit / Cond"
                        },
                        color = VoidemNeonCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onOpenDebugger,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("debug_node_${node.id}"),
                    border = BorderStroke(1.dp, if (hasBreakpoint) VoidemWarning else VoidemPrimaryAccent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (hasBreakpoint) "● DBG" else "DBG",
                        color = if (hasBreakpoint) VoidemWarning else VoidemPrimaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "IF (${node.conditionExpression}) • EVAL=${if (node.lastEvaluationPassed) "PASS" else "HOLD"}",
                color = if (node.lastEvaluationPassed) VoidemNeonCyan else VoidemWarning,
                fontSize = 9.sp,
                fontFamily = MonoFontFamily
            )

            if (isEditingNode) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                        .border(1.dp, VoidemNeonCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isPersian) "ویرایشگر مشخصات گره و شرط اجرای پویا" else "Node Specification & Dynamic Condition Editor",
                        color = VoidemNeonCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_node_title_${node.id}"),
                        placeholder = { Text(if (isPersian) "عنوان گره..." else "Node title...", fontSize = 10.sp) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editedTarget,
                        onValueChange = { editedTarget = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_node_target_${node.id}"),
                        placeholder = { Text(if (isPersian) "ایجنت‌ها یا ابزار هدف..." else "Assigned target...", fontSize = 10.sp) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editedCondition,
                        onValueChange = { editedCondition = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_node_condition_${node.id}"),
                        placeholder = { Text("confidence >= 80 && status == 200", fontSize = 10.sp) },
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            onUpdateDetails(editedTitle, editedTarget, editedCondition)
                            isEditingNode = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_node_edit_${node.id}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemNeonCyan,
                            contentColor = VoidemOnAccent
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isPersian) "ذخیره تغییرات گره و ارزیابی شرط" else "Save Node & Evaluate Condition",
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            if (node.status == WorkflowNodeExecutionStatus.AWAITING_HUMAN_APPROVAL) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VoidemSurfaceElevated, RoundedCornerShape(10.dp))
                        .border(1.dp, VoidemWarning, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = VoidemWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) {
                                    "ایستگاه تأیید انسانی"
                                } else {
                                    "Human Approval Checkpoint"
                                },
                                color = VoidemWarning,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onApprove,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("approve_gate_${node.id}"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSuccess,
                                    contentColor = VoidemOnAccent
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isPersian) "تأیید و ادامه" else "Approve & Continue",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onRejectRetry,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reject_gate_${node.id}"),
                                border = BorderStroke(1.dp, VoidemDanger),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = VoidemDanger, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isPersian) "رد و بازنگری" else "Reject & Retry",
                                    color = VoidemDanger,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
