package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.ChatThreadFolderHelper
import com.example.models.ConsoleChatThread
import com.example.models.ThreadColorTag

@Composable
fun resolveThreadColorToken(rawTag: String): Color {
    val cs = MaterialTheme.colorScheme
    return when (ThreadColorTag.fromNameOrDefault(rawTag)) {
        ThreadColorTag.DEFAULT -> cs.outlineVariant
        ThreadColorTag.PRIMARY -> cs.primary
        ThreadColorTag.TERTIARY -> cs.tertiary
        ThreadColorTag.SECONDARY -> cs.secondary
        ThreadColorTag.ERROR -> cs.error
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Wave20ChatThreadFoldersDialog(
    threads: List<ConsoleChatThread>,
    activeThreadId: String,
    folders: List<String>,
    selectedFolder: String,
    pinnedOnly: Boolean,
    searchQuery: String,
    isPersian: Boolean,
    onSelectFolderFilter: (String) -> Unit,
    onTogglePinnedOnly: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onAssignThreadFolder: (threadId: String, folder: String) -> Unit,
    onTogglePinThread: (threadId: String) -> Unit,
    onSelectThread: (threadId: String) -> Unit,
    onDismiss: () -> Unit,
    showArchived: Boolean = false,
    onToggleShowArchived: (Boolean) -> Unit = {},
    onRenameThread: (threadId: String, newTitle: String) -> Unit = { _, _ -> },
    onSetThreadColor: (threadId: String, colorTag: ThreadColorTag) -> Unit = { _, _ -> },
    onBulkArchiveThreads: (Set<String>) -> Unit = {},
    onRestoreArchivedThread: (String) -> Unit = {}
) {
    var newFolderName by remember { mutableStateOf("") }
    var renamingThreadId by remember { mutableStateOf<String?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var selectedForBulk by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filteredThreads = remember(threads, selectedFolder, searchQuery, pinnedOnly, showArchived) {
        ChatThreadFolderHelper.filterThreads(
            threads = threads,
            selectedFolder = selectedFolder,
            query = searchQuery,
            pinnedOnly = pinnedOnly,
            includeArchived = showArchived
        )
    }
    val archivedCount = remember(threads) { threads.count { it.isArchived } }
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
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 580.dp)
                    .testTag("wave20_chat_folders_dialog")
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = if (isPersian) "پوشه‌های چت" else "Chat folders",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isPersian) "مدیریت پوشه‌ها و رشته‌های چت" else "Folders, Labels & Archive",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("chat_folders_close_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = if (isPersian) "بستن" else "Close")
                        }
                    }

                    // Search
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = if (isPersian) "جستجو" else "Search") },
                        placeholder = { Text(if (isPersian) "جستجو در عنوان یا پیام‌ها..." else "Search title or messages...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_folders_search_input")
                    )

                    // Folder chips + pinned + archived toggle
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedFolder == "ALL" && !showArchived,
                            onClick = {
                                onToggleShowArchived(false)
                                onSelectFolderFilter("ALL")
                            },
                            label = { Text(if (isPersian) "همه" else "All") },
                            modifier = Modifier.testTag("chat_folder_filter_ALL")
                        )
                        folders.forEach { folder ->
                            FilterChip(
                                selected = !showArchived && selectedFolder.equals(folder, ignoreCase = true),
                                onClick = {
                                    onToggleShowArchived(false)
                                    onSelectFolderFilter(folder)
                                },
                                label = { Text(folder) },
                                modifier = Modifier.testTag("chat_folder_filter_$folder")
                            )
                        }
                        FilterChip(
                            selected = pinnedOnly,
                            onClick = { onTogglePinnedOnly(!pinnedOnly) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = if (isPersian) "فقط سنجاق‌شده‌ها" else "Pinned only") },
                            label = { Text(if (isPersian) "سنجاق‌شده" else "Pinned") },
                            modifier = Modifier.testTag("chat_folder_pinned_filter")
                        )
                        FilterChip(
                            selected = showArchived,
                            onClick = {
                                selectedForBulk = emptySet()
                                onToggleShowArchived(!showArchived)
                            },
                            leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = if (isPersian) "گفتگوهای بایگانی‌شده" else "Archived threads") },
                            label = {
                                Text(if (isPersian) "بایگانی ($archivedCount)" else "Archived ($archivedCount)")
                            },
                            modifier = Modifier.testTag("chat_folder_archived_filter")
                        )
                    }

                    // Bulk archive action bar when threads are selected
                    if (!showArchived && selectedForBulk.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_bulk_archive_bar")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "${selectedForBulk.size} رشته انتخاب شد"
                                    } else {
                                        "${selectedForBulk.size} selected"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Button(
                                    onClick = {
                                        onBulkArchiveThreads(selectedForBulk)
                                        selectedForBulk = emptySet()
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("chat_bulk_archive_confirm_btn")
                                ) {
                                    Icon(Icons.Rounded.Archive, contentDescription = if (isPersian) "بایگانی انتخاب‌شده" else "Archive selected")
                                    Spacer(Modifier.size(4.dp))
                                    Text(if (isPersian) "بایگانی گروهی" else "Archive Selected")
                                }
                            }
                        }
                    }

                    // Inline rename bar
                    renamingThreadId?.let { targetId ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = renameDraft,
                                onValueChange = { renameDraft = it },
                                singleLine = true,
                                label = { Text(if (isPersian) "عنوان جدید رشته" else "Rename thread") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_thread_rename_input")
                            )
                            Button(
                                onClick = {
                                    if (renameDraft.isNotBlank()) {
                                        onRenameThread(targetId, renameDraft.trim())
                                    }
                                    renamingThreadId = null
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("chat_thread_rename_save_btn")
                            ) {
                                Text(if (isPersian) "ثبت" else "Save")
                            }
                        }
                    }

                    // Create new folder row
                    if (!showArchived) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                singleLine = true,
                                placeholder = { Text(if (isPersian) "نام پوشه جدید..." else "New folder name...") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_new_folder_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    if (newFolderName.isNotBlank()) {
                                        onCreateFolder(newFolderName)
                                        newFolderName = ""
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("chat_create_folder_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = if (isPersian) "ایجاد پوشه" else "Create folder")
                            }
                        }
                    }

                    // Thread list
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredThreads, key = { it.id }) { thread ->
                            var folderMenuOpen by remember { mutableStateOf(false) }
                            var colorMenuOpen by remember { mutableStateOf(false) }
                            val isActive = thread.id == activeThreadId
                            val isBulkChecked = thread.id in selectedForBulk
                            val dotColor = resolveThreadColorToken(thread.colorTag)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isActive && !showArchived) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!showArchived) {
                                            onSelectThread(thread.id)
                                            onDismiss()
                                        }
                                    }
                                    .testTag("chat_folder_thread_item_${thread.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!showArchived) {
                                        IconButton(
                                            onClick = {
                                                selectedForBulk = if (isBulkChecked) {
                                                    selectedForBulk - thread.id
                                                } else {
                                                    selectedForBulk + thread.id
                                                }
                                            },
                                            modifier = Modifier.testTag("chat_thread_bulk_select_${thread.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isBulkChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                                contentDescription = if (isPersian) "انتخاب برای بایگانی" else "Select for archive",
                                                tint = if (isBulkChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = thread.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${thread.folder} • ${thread.messages.size} ${if (isPersian) "پیام" else "msgs"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (showArchived) {
                                        IconButton(
                                            onClick = { onRestoreArchivedThread(thread.id) },
                                            modifier = Modifier.testTag("chat_thread_restore_btn_${thread.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Unarchive,
                                                contentDescription = if (isPersian) "بازیابی رشته" else "Restore thread",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                renamingThreadId = thread.id
                                                renameDraft = thread.title
                                            },
                                            modifier = Modifier.testTag("chat_thread_rename_btn_${thread.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = if (isPersian) "تغییر نام" else "Rename"
                                            )
                                        }
                                        IconButton(
                                            onClick = { colorMenuOpen = true },
                                            modifier = Modifier.testTag("chat_thread_color_btn_${thread.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Palette,
                                                contentDescription = if (isPersian) "برچسب رنگی" else "Color label",
                                                tint = dotColor
                                            )
                                            DropdownMenu(
                                                expanded = colorMenuOpen,
                                                onDismissRequest = { colorMenuOpen = false }
                                            ) {
                                                ThreadColorTag.entries.forEach { tag ->
                                                    DropdownMenuItem(
                                                        text = { Text(if (isPersian) tag.labelFa else tag.labelEn) },
                                                        leadingIcon = {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(12.dp)
                                                                    .clip(CircleShape)
                                                                    .background(resolveThreadColorToken(tag.name))
                                                            )
                                                        },
                                                        onClick = {
                                                            colorMenuOpen = false
                                                            onSetThreadColor(thread.id, tag)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { onTogglePinThread(thread.id) },
                                            modifier = Modifier.testTag("chat_thread_pin_btn_${thread.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PushPin,
                                                contentDescription = if (isPersian) "سنجاق کردن" else "Pin thread",
                                                tint = if (thread.isPinned) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        IconButton(
                                            onClick = { folderMenuOpen = true },
                                            modifier = Modifier.testTag("chat_thread_move_btn_${thread.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Folder,
                                                contentDescription = if (isPersian) "انتقال به پوشه" else "Move to folder"
                                            )
                                            DropdownMenu(
                                                expanded = folderMenuOpen,
                                                onDismissRequest = { folderMenuOpen = false }
                                            ) {
                                                folders.forEach { folder ->
                                                    DropdownMenuItem(
                                                        text = { Text(folder) },
                                                        onClick = {
                                                            folderMenuOpen = false
                                                            onAssignThreadFolder(thread.id, folder)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
