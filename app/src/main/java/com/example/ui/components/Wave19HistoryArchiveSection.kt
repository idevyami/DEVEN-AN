package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.HistoryArchiveCategory
import com.example.models.HistoryArchiveEntry
import com.example.models.HistoryArchiveManager
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Searchable, filterable, pinnable Wave 19 archive of Debug traces and Gemini 4 AI outputs.
 */
@Composable
fun Wave19HistoryArchiveSection(
    entries: List<HistoryArchiveEntry>,
    isPersian: Boolean,
    onTogglePin: (String) -> Unit,
    onDelete: (String) -> Unit,
    onSaveToVault: (String) -> Unit,
    onClearUnpinned: () -> Unit,
    modifier: Modifier = Modifier,
    onCompareEntries: ((HistoryArchiveEntry, HistoryArchiveEntry) -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(HistoryArchiveCategory.ALL) }
    var pinnedOnly by remember { mutableStateOf(false) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var compareSelection by remember { mutableStateOf<List<String>>(emptyList()) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val filtered by remember(entries, query, selectedCategory, pinnedOnly) {
        derivedStateOf {
            HistoryArchiveManager.filterEntries(entries, selectedCategory, query, pinnedOnly)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wave19_history_archive_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_archive_search_input"),
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            placeholder = {
                Text(
                    text = if (isPersian) "جستجو در تاریخچه دیباگ و خروجی‌های AI..." else "Search debug traces & AI outputs...",
                    fontSize = 11.5.sp,
                    fontFamily = AppFontFamily
                )
            },
            shape = RoundedCornerShape(12.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = pinnedOnly,
                onClick = { pinnedOnly = !pinnedOnly },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("history_filter_pinned"),
                label = {
                    Text(
                        text = if (isPersian) "پین‌شده" else "Pinned",
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }
            )
            HistoryArchiveCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("history_filter_${cat.name.lowercase()}"),
                    label = {
                        Text(
                            text = if (isPersian) cat.labelFa else cat.labelEn,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isPersian) {
                    "${filtered.size} مورد از ${entries.size} (سقف FIFO: ${HistoryArchiveManager.MAX_ENTRIES})"
                } else {
                    "${filtered.size} of ${entries.size} entries (FIFO cap: ${HistoryArchiveManager.MAX_ENTRIES})"
                },
                style = MaterialTheme.typography.labelSmall,
                color = VoidemSecondaryText,
                fontFamily = AppFontFamily
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onCompareEntries != null && compareSelection.size == 2) {
                    TextButton(
                        onClick = {
                            val left = entries.firstOrNull { it.id == compareSelection[0] }
                            val right = entries.firstOrNull { it.id == compareSelection[1] }
                            if (left != null && right != null) {
                                onCompareEntries(left, right)
                            }
                            compareSelection = emptyList()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_open_dual_diff_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                            contentDescription = if (isPersian) "مقایسه موارد انتخاب‌شده" else "Compare selected",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPersian) "مقایسه (۲)" else "Compare (2)", fontSize = 11.sp)
                    }
                }
                if (entries.any { !it.isPinned }) {
                    TextButton(
                        onClick = onClearUnpinned,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_clear_unpinned_button")
                    ) {
                        Text(
                            text = if (isPersian) "پاکسازی غیرپین" else "Clear Unpinned",
                            fontSize = 11.sp,
                            color = VoidemDanger
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VoidemSurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isPersian) {
                        "هنوز رکوردی با این فیلتر ذخیره نشده است. با اجرای Step Node یا ابزارهای PR و خزانه، تاریخچه خودکار ثبت می‌شود."
                    } else {
                        "No matching history records yet. Run Step Node, PR tools, or Vault AI to populate this archive automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = VoidemSecondaryText,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            filtered.forEach { entry ->
                val isExpanded = expandedId == entry.id
                val badgeColor = when (entry.category) {
                    HistoryArchiveCategory.DEBUG_TRACE -> VoidemNeonCyan
                    HistoryArchiveCategory.PR_SECURITY -> VoidemDanger
                    HistoryArchiveCategory.PR_TESTS -> VoidemSuccess
                    HistoryArchiveCategory.PR_REVIEW -> VoidemPrimaryAccent
                    HistoryArchiveCategory.VAULT_SUMMARY -> VoidemWarning
                    HistoryArchiveCategory.VISION -> VoidemPrimaryAccent
                    HistoryArchiveCategory.WEEKLY_DIGEST -> VoidemSuccess
                    HistoryArchiveCategory.ALL -> VoidemSecondaryText
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (entry.isPinned) VoidemWarning.copy(alpha = 0.65f) else VoidemBorderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                        .testTag("history_entry_card_${entry.id}")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { expandedId = if (isExpanded) null else entry.id },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = badgeColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = entry.category.badge,
                                    color = badgeColor,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    color = VoidemPrimaryText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${entry.timestampLabel}${if (entry.modelUsed.isNotBlank()) " • ${entry.modelUsed}" else ""}",
                                    color = VoidemSecondaryText,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 9.5.sp
                                )
                            }
                            if (onCompareEntries != null) {
                                val isPicked = entry.id in compareSelection
                                IconButton(
                                    onClick = {
                                        compareSelection = when {
                                            isPicked -> compareSelection - entry.id
                                            compareSelection.size >= 2 -> listOf(compareSelection.last(), entry.id)
                                            else -> compareSelection + entry.id
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("history_compare_pick_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                                        contentDescription = if (isPersian) "انتخاب برای مقایسه" else "Select for diff",
                                        tint = if (isPicked) VoidemPrimaryAccent else VoidemSecondaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onTogglePin(entry.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("history_pin_button_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = if (entry.isPinned) {
                                        if (isPersian) "برداشتن سنجاق" else "Unpin entry"
                                    } else {
                                        if (isPersian) "سنجاق کردن" else "Pin entry"
                                    },
                                    tint = if (entry.isPinned) VoidemWarning else VoidemSecondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                tint = VoidemSecondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Text(
                            text = entry.summary,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            maxLines = if (isExpanded) 10 else 2,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = AppFontFamily
                        )

                        if (isExpanded) {
                            DevenRichMarkdownText(
                                markdown = entry.fullContent.take(3500),
                                isPersian = isPersian
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { clipboard.setText(AnnotatedString(entry.fullContent)) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_copy_button_${entry.id}")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPersian) "کپی" else "Copy", fontSize = 11.sp)
                                }
                                TextButton(
                                    onClick = { onSaveToVault(entry.id) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_save_vault_button_${entry.id}")
                                ) {
                                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, tint = VoidemSuccess, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPersian) "خزانه" else "Vault", fontSize = 11.sp, color = VoidemSuccess)
                                }
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick = { onDelete(entry.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("history_delete_button_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = if (isPersian) "حذف رکورد" else "Delete entry",
                                        tint = VoidemDanger,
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
