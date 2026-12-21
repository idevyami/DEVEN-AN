package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.models.SafetyCheckpointRecord
import com.example.ui.theme.AppFontFamily

/**
 * Wave 22 collapsible strip displaying automatic safety checkpoints captured
 * before destructive operations, with 1-tap reversible restore and delete.
 */
@Composable
fun Wave22SafetyCheckpointsCard(
    checkpoints: List<SafetyCheckpointRecord>,
    isPersian: Boolean,
    initiallyExpanded: Boolean = false,
    onRestoreCheckpoint: (String) -> Unit,
    onDeleteCheckpoint: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val colors = MaterialTheme.colorScheme

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("wave22_safety_checkpoints_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .testTag("wave22_safety_checkpoints_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = if (isPersian) "نقاط بازگشت امن" else "Safety checkpoints",
                            tint = colors.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) {
                                "نقاط بازگشت امن خودکار (${checkpoints.size}/8)"
                            } else {
                                "Auto Safety Checkpoints (${checkpoints.size}/8)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = run {
                                val latest = checkpoints.firstOrNull()
                                if (latest == null) {
                                    if (isPersian) "پیش از حذف یا پاک‌سازی ذخیره می‌شوند" else "Captured before destructive edits"
                                } else {
                                    if (isPersian) "آخرین: ${latest.labelFa}" else "Latest: ${latest.labelEn}"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = AppFontFamily,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) {
                        if (isPersian) "بستن نقاط بازگشت" else "Collapse checkpoints"
                    } else {
                        if (isPersian) "باز کردن نقاط بازگشت" else "Expand checkpoints"
                    },
                    tint = colors.onSurfaceVariant
                )
            }

            if (expanded) {
                if (checkpoints.isEmpty()) {
                    Text(
                        text = if (isPersian) {
                            "هنوز نقطه بازگشتی ثبت نشده است. هنگام پاک‌سازی چت، حذف پروژه، حذف یادداشت یا بایگانی گروهی به‌صورت خودکار ایجاد می‌شود."
                        } else {
                            "No checkpoints yet. They are captured automatically before clearing chats, deleting projects/notes, or bulk archiving threads."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = AppFontFamily,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    checkpoints.forEach { cp ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceContainer,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wave22_checkpoint_item_${cp.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) cp.labelFa else cp.labelEn,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isPersian) {
                                            "${cp.createdAtLabel} • ${cp.projectsCount} پروژه • ${cp.tasksCount} تسک • ${cp.notesCount} یادداشت"
                                        } else {
                                            "${cp.createdAtLabel} • ${cp.projectsCount}p • ${cp.tasksCount}t • ${cp.notesCount}n"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = AppFontFamily,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = { onRestoreCheckpoint(cp.id) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("wave22_checkpoint_restore_${cp.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isPersian) "بازیابی" else "Restore",
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCheckpoint(cp.id) },
                                    modifier = Modifier.testTag("wave22_checkpoint_delete_${cp.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = if (isPersian) "حذف نقطه بازگشت" else "Delete checkpoint",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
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
