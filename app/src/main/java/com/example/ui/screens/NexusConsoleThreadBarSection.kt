package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.resolveThreadColorToken
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.ConsoleChatThread
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Modularized Console multi-thread switcher strip extracted from NexusConsoleScreen.
 * Includes a compact Wave 20 Folders chip to open thread folders & advanced filtering
 * without cluttering the Home console.
 */
@Composable
internal fun NexusConsoleThreadBarSection(
    threads: List<ConsoleChatThread>,
    activeThreadId: String,
    pinnedMessagesCount: Int,
    pinnedOnlyFilter: Boolean,
    selectedFolderFilter: String,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onCreateThread: () -> Unit,
    onSelectThread: (String) -> Unit,
    onTogglePinnedFilter: () -> Unit,
    onOpenFoldersDialog: () -> Unit,
    onRenameActiveThread: (ConsoleChatThread) -> Unit,
    onDeleteActiveThread: (ConsoleChatThread) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeThread = threads.firstOrNull { it.id == activeThreadId }
    val visibleThreads = remember(threads) { threads.filterNot { it.isArchived } }
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_threads_switcher_row"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "new_thread_chip") {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCreateThread)
                    .testTag("create_chat_thread_button"),
                shape = RoundedCornerShape(12.dp),
                color = VoidemPrimaryAccent.copy(alpha = 0.16f),
                border = BorderStroke(0.75.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (isPersian) "رشته گفتگوی جدید" else "New chat thread",
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isPersian) "رشته جدید" else "New Thread",
                        color = VoidemPrimaryAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        item(key = "thread_folders_chip") {
            val isFiltered = selectedFolderFilter != "ALL"
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenFoldersDialog)
                    .testTag("open_chat_folders_chip"),
                shape = RoundedCornerShape(12.dp),
                color = if (isFiltered) VoidemPrimaryAccent.copy(alpha = 0.18f) else VoidemSurface,
                border = if (isFiltered) {
                    BorderStroke(1.dp, VoidemPrimaryAccent)
                } else if (isDarkTheme) {
                    null
                } else {
                    BorderStroke(0.5.dp, VoidemBorderSubtle)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = if (isPersian) "پوشه‌های چت" else "Chat folders",
                        tint = if (isFiltered) VoidemPrimaryAccent else VoidemSecondaryText,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isFiltered) selectedFolderFilter else if (isPersian) "پوشه‌ها" else "Folders",
                        color = if (isFiltered) VoidemPrimaryAccent else VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        items(visibleThreads, key = { it.id }) { thread ->
            val isSelected = thread.id == activeThreadId
            val hasColorLabel = thread.colorTag != "DEFAULT" && thread.colorTag.isNotBlank()
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (!isSelected) {
                            onSelectThread(thread.id)
                        }
                    }
                    .testTag("chat_thread_chip_${thread.id}"),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) VoidemSurfaceElevated else VoidemSurface,
                border = if (isSelected) {
                    BorderStroke(1.dp, VoidemPrimaryAccent)
                } else if (isDarkTheme) {
                    null
                } else {
                    BorderStroke(0.5.dp, VoidemBorderSubtle)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (hasColorLabel) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(resolveThreadColorToken(thread.colorTag))
                        )
                    }
                    if (thread.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = if (isPersian) "رشته سنجاق‌شده" else "Pinned thread",
                            tint = VoidemWarning,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = thread.title,
                        color = if (isSelected) VoidemPrimaryText else VoidemSecondaryText,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${thread.messages.size}",
                        color = if (isSelected) VoidemPrimaryAccent else VoidemMutedText,
                        fontSize = 10.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }
        }

        item(key = "pinned_filter_chip") {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onTogglePinnedFilter)
                    .testTag("chat_pinned_filter_chip"),
                shape = RoundedCornerShape(12.dp),
                color = if (pinnedOnlyFilter) VoidemWarning.copy(alpha = 0.2f) else VoidemSurface,
                border = if (pinnedOnlyFilter) {
                    BorderStroke(1.dp, VoidemWarning)
                } else if (isDarkTheme) {
                    null
                } else {
                    BorderStroke(0.5.dp, VoidemBorderSubtle)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = if (isPersian) "فیلتر پیام‌های پین‌شده" else "Filter pinned messages",
                        tint = if (pinnedOnlyFilter) VoidemWarning else VoidemSecondaryText,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isPersian) "پین ($pinnedMessagesCount)" else "Pinned ($pinnedMessagesCount)",
                        color = if (pinnedOnlyFilter) VoidemWarning else VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        if (activeThread != null) {
            item(key = "rename_active_thread_chip") {
                IconButton(
                    onClick = { onRenameActiveThread(activeThread) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rename_active_thread_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = if (isPersian) "تغییر نام رشته فعال" else "Rename active thread",
                        tint = VoidemSecondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (threads.size > 1) {
                item(key = "delete_active_thread_chip") {
                    IconButton(
                        onClick = { onDeleteActiveThread(activeThread) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_active_thread_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = if (isPersian) "حذف رشته فعال" else "Delete active thread",
                            tint = VoidemDanger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
