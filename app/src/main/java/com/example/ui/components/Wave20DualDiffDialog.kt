package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.DiffLineKind
import com.example.models.DualDiffLine
import com.example.models.DualDiffResult

@Composable
fun Wave20DualDiffDialog(
    diff: DualDiffResult,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onRestoreLeftVersion: (() -> Unit)? = null
) {
    val addedBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
    val removedBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
    val neutralBg = MaterialTheme.colorScheme.surface
    val dir = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides dir) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 20.dp)
                    .widthIn(max = 980.dp)
                    .testTag("wave20_dual_diff_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                                contentDescription = if (isPersian) "مقایسه دوتایی" else "Dual Diff",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isPersian) "مقایسه هم‌زمان دو نسخه" else "Side-by-Side Dual Diff",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("dual_diff_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isPersian) "بستن" else "Close"
                            )
                        }
                    }

                    // Summary pills + optional 1-tap restore
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiffStatPill(
                                label = "+${diff.addedCount}",
                                container = addedBg,
                                content = MaterialTheme.colorScheme.onTertiaryContainer,
                                tag = "dual_diff_added_pill"
                            )
                            DiffStatPill(
                                label = "-${diff.removedCount}",
                                container = removedBg,
                                content = MaterialTheme.colorScheme.onErrorContainer,
                                tag = "dual_diff_removed_pill"
                            )
                            DiffStatPill(
                                label = "=${diff.unchangedCount}",
                                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                                content = MaterialTheme.colorScheme.onSurfaceVariant,
                                tag = "dual_diff_same_pill"
                            )
                        }
                        if (onRestoreLeftVersion != null) {
                            OutlinedButton(
                                onClick = onRestoreLeftVersion,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dual_diff_restore_left_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Restore,
                                    contentDescription = if (isPersian) "بازیابی نسخه چپ" else "Restore snapshot"
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPersian) "بازیابی" else "Restore")
                            }
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isSplitTablet = maxWidth >= 600.dp
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            if (isSplitTablet) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dual_diff_split_pane")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                                RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = diff.leftTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = diff.rightTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    HorizontalDivider()
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 180.dp, max = 460.dp)
                                    ) {
                                        itemsIndexed(diff.lines) { _, line ->
                                            SplitDiffRow(
                                                line = line,
                                                addedBg = addedBg,
                                                removedBg = removedBg,
                                                neutralBg = neutralBg
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dual_diff_unified_pane")
                                ) {
                                    Text(
                                        text = "${diff.leftTitle}  ↔  ${diff.rightTitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 180.dp, max = 440.dp)
                                    ) {
                                        itemsIndexed(diff.lines) { _, line ->
                                            UnifiedDiffRow(
                                                line = line,
                                                addedBg = addedBg,
                                                removedBg = removedBg,
                                                neutralBg = neutralBg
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
private fun DiffStatPill(
    label: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container,
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            ),
            color = content,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SplitDiffRow(
    line: DualDiffLine,
    addedBg: androidx.compose.ui.graphics.Color,
    removedBg: androidx.compose.ui.graphics.Color,
    neutralBg: androidx.compose.ui.graphics.Color
) {
    val leftBg = if (line.kind == DiffLineKind.REMOVED) removedBg else neutralBg
    val rightBg = if (line.kind == DiffLineKind.ADDED) addedBg else neutralBg
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .background(leftBg)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = line.leftLineNumber?.toString() ?: "",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(26.dp)
            )
            Text(
                text = if (line.kind == DiffLineKind.ADDED) "" else line.content,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
            )
        }
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .background(rightBg)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = line.rightLineNumber?.toString() ?: "",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(26.dp)
            )
            Text(
                text = if (line.kind == DiffLineKind.REMOVED) "" else line.content,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
            )
        }
    }
}

@Composable
private fun UnifiedDiffRow(
    line: DualDiffLine,
    addedBg: androidx.compose.ui.graphics.Color,
    removedBg: androidx.compose.ui.graphics.Color,
    neutralBg: androidx.compose.ui.graphics.Color
) {
    val bg = when (line.kind) {
        DiffLineKind.ADDED -> addedBg
        DiffLineKind.REMOVED -> removedBg
        DiffLineKind.UNCHANGED -> neutralBg
    }
    val prefix = when (line.kind) {
        DiffLineKind.ADDED -> "+"
        DiffLineKind.REMOVED -> "-"
        DiffLineKind.UNCHANGED -> " "
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = prefix,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.width(16.dp)
        )
        Text(
            text = line.content,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        )
    }
}
