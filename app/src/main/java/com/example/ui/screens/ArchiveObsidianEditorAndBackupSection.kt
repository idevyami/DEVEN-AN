package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DevenPersistenceManager
import com.example.data.PersistenceWriteStatus
import com.example.models.MainUiState
import com.example.models.ObsidianVaultNote
import com.example.models.VaultEnrichmentUiState
import com.example.models.VaultNoteVersionSnapshot
import com.example.ui.components.Wave19VaultEnrichmentCard
import com.example.ui.components.Wave21VaultVersionStrip
import com.example.models.TaskPriority
import com.example.models.VaultNoteTemplateType
import com.example.ui.components.MarkdownQuickFormatToolbar
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemExpandableProSection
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
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

internal fun LazyListScope.archiveObsidianEditorAndBackupItems(
    state: MainUiState,
    viewModel: MainViewModel,
    activeNote: ObsidianVaultNote?,
    isPersian: Boolean,
    isPro: Boolean,
    context: Context,
    clipboard: ClipboardManager,
    haptic: HapticFeedback,
    selectedVaultFolderFilter: String,
    onSelectVaultFolderFilter: (String) -> Unit,
    isMarkdownPreviewMode: Boolean,
    onToggleMarkdownPreviewMode: () -> Unit,
    newNoteTitle: String,
    onNewNoteTitleChange: (String) -> Unit,
    newNoteBody: String,
    onNewNoteBodyChange: (String) -> Unit,
    newNoteTags: String,
    onNewNoteTagsChange: (String) -> Unit,
    vaultEnrichmentState: VaultEnrichmentUiState = VaultEnrichmentUiState(),
    onCompareSnapshotWithRestore: ((ObsidianVaultNote, VaultNoteVersionSnapshot) -> Unit)? = null,
    isCompactDensity: Boolean = false
) {
    // Quick Note Templates + Folder Filter Strip
    item {
        val availableFolders = remember(state.obsidianNotes) {
            listOf("ALL") + state.obsidianNotes.map { it.folder }.distinct()
        }
        val filteredVaultNotes = remember(state.obsidianNotes, selectedVaultFolderFilter) {
            if (selectedVaultFolderFilter == "ALL") state.obsidianNotes
            else state.obsidianNotes.filter { it.folder == selectedVaultFolderFilter }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val healthRevision by DevenPersistenceManager.healthRevision.collectAsStateWithLifecycle()
            val vaultWriteResult = remember(healthRevision) {
                DevenPersistenceManager.lastObsidianVaultWriteResult
            }
            if (vaultWriteResult != null &&
                !vaultWriteResult.isFullySucceeded &&
                vaultWriteResult.status != PersistenceWriteStatus.QUEUED
            ) {
                val warnColor = if (vaultWriteResult.status == PersistenceWriteStatus.FAILED) VoidemDanger else VoidemWarning
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = warnColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, warnColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_write_warning_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) {
                                "هشدار ذخیره خزانه: ${vaultWriteResult.succeededCount}/${vaultWriteResult.requestedCount} فایل ذخیره شد."
                            } else {
                                "Vault save warning: ${vaultWriteResult.succeededCount}/${vaultWriteResult.requestedCount} files written."
                            },
                            color = warnColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { viewModel.retryFailedPersistenceWrites() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vault_retry_write_button"),
                            border = BorderStroke(1.dp, warnColor),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isPersian) "تلاش مجدد" else "Retry",
                                color = warnColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_quick_templates_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "today_daily_note") {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectVaultFolderFilter("ALL")
                                viewModel.openOrCreateTodayDailyNote()
                            }
                            .testTag("vault_today_daily_note_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSuccess.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = if (isPersian) "یادداشت روزانه امروز" else "Today's Daily Note",
                                tint = VoidemSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPersian) "یادداشت امروز" else "Today's Daily Note",
                                color = VoidemSuccess,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
                items(VaultNoteTemplateType.entries, key = { it.name }) { tpl ->
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectVaultFolderFilter("ALL")
                                viewModel.createObsidianNoteFromTemplate(tpl)
                            }
                            .testTag("vault_template_${tpl.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemPrimaryAccent.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = if (isPersian) "قالب آماده ${tpl.titleFa}" else "Create ${tpl.titleEn} template",
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isPersian) "قالب: ${tpl.titleFa}" else "Template: ${tpl.titleEn}",
                                color = VoidemPrimaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_folder_filter_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(availableFolders, key = { it }) { folder ->
                    val selected = selectedVaultFolderFilter == folder
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectVaultFolderFilter(folder) },
                        modifier = Modifier.testTag("vault_folder_chip_$folder"),
                        label = {
                            Text(
                                text = if (folder == "ALL") {
                                    if (isPersian) "همه پوشه‌ها (${state.obsidianNotes.size})" else "All Folders (${state.obsidianNotes.size})"
                                } else {
                                    folder
                                },
                                fontSize = 10.5.sp,
                                fontFamily = AppFontFamily
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemSecondaryAccent.copy(alpha = 0.22f),
                            selectedLabelColor = VoidemSecondaryAccent
                        )
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredVaultNotes, key = { it.id }) { note ->
                    val isCurrent = note.id == activeNote?.id
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.selectObsidianNote(note.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) VoidemSecondaryAccent.copy(alpha = 0.22f) else VoidemSurfaceElevated,
                        border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, if (isCurrent) VoidemSecondaryAccent else VoidemBorderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                text = note.title,
                                color = VoidemPrimaryText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) {
                                    "${note.wikiLinks.size} پیوند • ${note.updatedAt}"
                                } else {
                                    "${note.folder} • ${note.wikiLinks.size} [[Links]]"
                                },
                                color = VoidemPrimaryAccent,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }
    }

    // Active Obsidian Note Reader & Live Inline Editor
    activeNote?.let { note ->
        item {
            var isEditingNote by remember(note.id) { mutableStateOf(false) }
            var editTitle by remember(note.id, note.title) { mutableStateOf(note.title) }
            var editTags by remember(note.id, note.tags) { mutableStateOf(note.tags.joinToString(" ")) }
            var editBody by remember(note.id, note.markdownBody) { mutableStateOf(note.markdownBody) }

            VoidemPanel(
                modifier = Modifier.fillMaxWidth(),
                accentColor = VoidemSecondaryAccent
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPro) "${note.folder} / ${note.title}.md" else note.title,
                                color = VoidemPrimaryText,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = "${note.tags.joinToString("  ")} • ${note.updatedAt}",
                                color = VoidemSecondaryAccent,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.shareTextToSystemApps(
                                            context = context,
                                            title = note.title,
                                            content = "${note.title}\n\n${note.markdownBody}"
                                        )
                                    }
                                    .testTag("share_obsidian_note_button"),
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemSuccess.copy(alpha = 0.16f),
                                border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemSuccess.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = if (isPersian) "اشتراک" else "Share",
                                    color = VoidemSuccess,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        editTitle = note.title
                                        editTags = note.tags.joinToString(" ")
                                        editBody = note.markdownBody
                                        isEditingNote = !isEditingNote
                                    }
                                    .testTag("toggle_edit_obsidian_note"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isEditingNote) VoidemWarning.copy(alpha = 0.2f) else VoidemSecondaryAccent.copy(alpha = 0.16f),
                                border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, if (isEditingNote) VoidemWarning else VoidemSecondaryAccent)
                            ) {
                                Text(
                                    text = if (isEditingNote) {
                                        if (isPersian) "بستن" else "CANCEL"
                                    } else {
                                        if (isPersian) "ویرایش" else "EDIT"
                                    },
                                    color = if (isEditingNote) VoidemWarning else VoidemSecondaryAccent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    if (isEditingNote) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_obsidian_title_input"),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = if (isPersian) "عنوان یادداشت..." else "Note title...",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = editTags,
                            onValueChange = { editTags = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_obsidian_tags_input"),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "#deven/vault #obsidian",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        MarkdownQuickFormatToolbar(
                            currentText = editBody,
                            onTextUpdated = { editBody = it },
                            isPersian = isPersian,
                            testTagPrefix = "edit_md_fmt"
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = editBody,
                            onValueChange = { editBody = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_obsidian_body_input"),
                            maxLines = 6,
                            placeholder = {
                                Text(
                                    text = if (isPersian) "متن مارک‌داون همراه با [[WikiLinks]]..." else "Markdown body with [[WikiLinks]]...",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                viewModel.updateObsidianNote(
                                    noteId = note.id,
                                    newTitle = editTitle,
                                    newBody = editBody,
                                    rawTags = editTags
                                )
                                isEditingNote = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_edited_obsidian_note"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) "ذخیره تغییرات در فایل محلی (.md) و بروزرسانی پیوندها" else "Save Changes to Local .md & Re-Index WikiLinks",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        if (isPro) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "YAML Frontmatter:",
                                color = VoidemWarning,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VoidemSurfaceElevated)
                                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = note.yamlFrontmatter,
                                    color = VoidemWarning,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isMarkdownPreviewMode) {
                                    if (isPersian) "نمای خوانش مارک‌داون" else "Markdown Reader Preview"
                                } else {
                                    if (isPersian) "متن خام مارک‌داون" else "Raw Markdown Source"
                                },
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleMarkdownPreviewMode() }
                                    .testTag("toggle_markdown_preview_mode"),
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemPrimaryAccent.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isMarkdownPreviewMode) Icons.Default.Code else Icons.Default.Visibility,
                                        contentDescription = if (isPersian) "تغییر نمای پیش‌نمایش و خام" else "Toggle Markdown preview and raw source",
                                        tint = VoidemPrimaryAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isMarkdownPreviewMode) {
                                            if (isPersian) "نمایش خام" else "Raw"
                                        } else {
                                            if (isPersian) "پیش‌نمایش" else "Preview"
                                        },
                                        color = VoidemPrimaryAccent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VoidemSurfaceElevated)
                                .then(
                                    if (state.isDarkTheme) Modifier
                                    else Modifier.border(0.75.dp, VoidemBorderSubtle, RoundedCornerShape(10.dp))
                                )
                                .padding(12.dp)
                        ) {
                            if (isMarkdownPreviewMode) {
                                DevenMarkdownPreviewBlock(
                                    markdown = note.markdownBody,
                                    isDarkTheme = state.isDarkTheme
                                )
                            } else {
                                Text(
                                    text = note.markdownBody,
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontFamily = MonoFontFamily,
                                    lineHeight = 19.sp
                                )
                            }
                        }

                        if (note.wikiLinks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(
                                    items = note.wikiLinks,
                                    key = { idx, link -> "${note.id}_wl_${idx}_$link" }
                                ) { _, link ->
                                    val cleanLinkTarget = link.removePrefix("[[").removeSuffix("]]").trim()
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val matched = state.obsidianNotes.firstOrNull {
                                                    it.title.equals(cleanLinkTarget, ignoreCase = true) ||
                                                        it.title.contains(cleanLinkTarget, ignoreCase = true)
                                                }
                                                if (matched != null) {
                                                    viewModel.selectObsidianNote(matched.id)
                                                } else {
                                                    viewModel.notifyBanner(
                                                        if (isPersian) "پیوند $link فعال است." else "WikiLink $link verified."
                                                    )
                                                }
                                            },
                                        shape = RoundedCornerShape(8.dp),
                                        color = VoidemNeonCyan.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = link,
                                            color = VoidemNeonCyan,
                                            fontSize = 9.sp,
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Wave19VaultEnrichmentCard(
                        note = note,
                        enrichmentState = vaultEnrichmentState,
                        isPersian = isPersian,
                        onGenerate = { viewModel.generateVaultNoteEnrichment(note) },
                        onToggleWikiLink = { link -> viewModel.toggleSuggestedWikiLink(link) },
                        onToggleTag = { tag -> viewModel.toggleSuggestedTag(tag) },
                        onApply = { viewModel.applyVaultNoteEnrichment(note.id) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Wave21VaultVersionStrip(
                        versions = viewModel.versionsForNote(note.id),
                        isPersian = isPersian,
                        onCompareSnapshot = { snap ->
                            if (onCompareSnapshotWithRestore != null) {
                                onCompareSnapshotWithRestore(note, snap)
                            } else {
                                viewModel.openDualDiff(
                                    leftTitle = "${snap.title} (${snap.savedAtLabel})",
                                    leftText = snap.markdownBody,
                                    rightTitle = "${note.title} (Current)",
                                    rightText = note.markdownBody
                                )
                            }
                        },
                        onRestoreSnapshot = { snap ->
                            viewModel.restoreVaultNoteFromSnapshot(snap)
                        }
                    )

                    Spacer(modifier = Modifier.height(if (isCompactDensity) 6.dp else 10.dp))
                    val fullObsidianMd = "${note.yamlFrontmatter}\n\n${note.markdownBody}"
                    var isNoteMoreMenuOpen by remember(note.id) { mutableStateOf(false) }

                    // Clean single-row Vault note actions: 2 primary buttons + overflow menu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.openQuickTaskConverter(
                                    sourceType = com.example.models.QuickTaskConversionSource.VAULT_NOTE,
                                    initialTitle = note.title,
                                    sourceExcerpt = note.markdownBody.replace("\n", " ").take(140)
                                )
                            },
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_note_to_task_button"),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddTask,
                                contentDescription = if (isPersian) "تبدیل یادداشت به وظیفه پروژه" else "Create project task from note",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "ساخت وظیفه" else "Add Task",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                DevenPersistenceManager.shareTextArtifact(
                                    context = context,
                                    title = "${note.title}.md",
                                    content = fullObsidianMd
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_note_share_button"),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = if (isPersian) "اشتراک‌گذاری یادداشت" else "Share note",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "اشتراک" else "Share",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                maxLines = 1
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { isNoteMoreMenuOpen = true },
                                modifier = Modifier.testTag("vault_note_more_actions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = if (isPersian) "اقدامات بیشتر یادداشت" else "More note actions",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = isNoteMoreMenuOpen,
                                onDismissRequest = { isNoteMoreMenuOpen = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isPersian) "کپی متن Markdown" else "Copy .md",
                                            fontFamily = AppFontFamily
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    modifier = Modifier.testTag("vault_copy_md_button"),
                                    onClick = {
                                        isNoteMoreMenuOpen = false
                                        clipboard.setText(AnnotatedString(fullObsidianMd))
                                        viewModel.notifyBanner(
                                            if (isPersian) "یادداشت کامل Obsidian کپی شد." else "Obsidian note copied."
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isPersian) "مقایسه نسخه‌ها" else "Compare Versions",
                                            fontFamily = AppFontFamily
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                            contentDescription = null,
                                            tint = VoidemNeonCyan
                                        )
                                    },
                                    modifier = Modifier.testTag("vault_compare_versions_button"),
                                    onClick = {
                                        isNoteMoreMenuOpen = false
                                        val versions = viewModel.versionsForNote(note.id)
                                        val previous = versions.firstOrNull()
                                        if (previous != null) {
                                            viewModel.openDualDiff(
                                                leftTitle = "${previous.title} (${previous.savedAtLabel})",
                                                leftText = previous.markdownBody,
                                                rightTitle = "${note.title} (Current)",
                                                rightText = note.markdownBody
                                            )
                                        } else {
                                            val other = state.obsidianNotes.firstOrNull { it.id != note.id }
                                            if (other != null) {
                                                viewModel.openDualDiff(
                                                    leftTitle = other.title,
                                                    leftText = other.markdownBody,
                                                    rightTitle = note.title,
                                                    rightText = note.markdownBody
                                                )
                                            } else {
                                                viewModel.openDualDiff(
                                                    leftTitle = "${note.title} (v1)",
                                                    leftText = note.markdownBody,
                                                    rightTitle = "${note.title} (Current)",
                                                    rightText = note.markdownBody
                                                )
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isPersian) "گزارش ترکیبی" else "Combined Report",
                                            fontFamily = AppFontFamily
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Summarize,
                                            contentDescription = null,
                                            tint = VoidemSuccess
                                        )
                                    },
                                    modifier = Modifier.testTag("vault_open_combined_report_button"),
                                    onClick = {
                                        isNoteMoreMenuOpen = false
                                        viewModel.openCombinedReportDialog()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isPersian) "ارسال به میزگرد" else "To Roundtable",
                                            fontFamily = AppFontFamily
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Group,
                                            contentDescription = null,
                                            tint = VoidemSecondaryAccent
                                        )
                                    },
                                    modifier = Modifier.testTag("vault_note_to_roundtable_button"),
                                    onClick = {
                                        isNoteMoreMenuOpen = false
                                        viewModel.launchRoundtableWithTopic(
                                            "${note.title}: ${note.markdownBody.take(120)}"
                                        )
                                    }
                                )
                                if (state.obsidianNotes.size > 1) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isPersian) "حذف یادداشت" else "Delete Note",
                                                color = MaterialTheme.colorScheme.error,
                                                fontFamily = AppFontFamily
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        modifier = Modifier.testTag("delete_obsidian_note_${note.id}"),
                                        onClick = {
                                            isNoteMoreMenuOpen = false
                                            viewModel.deleteObsidianNote(note.id)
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

    item {
        ObsidianConstellationGraphCard(
            notes = state.obsidianNotes,
            activeNoteId = activeNote?.id.orEmpty(),
            isPersian = isPersian,
            onSelectNote = { id ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.selectObsidianNote(id)
            },
            onConnectBidirectionalWikiLink = { srcId, dstId ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.linkTwoObsidianNotesBidirectionally(srcId, dstId)
            }
        )
    }

    // AES-256-GCM Encrypted Workspace Backup, Cross-Device Sync & Restore Vault
    item {
        var backupPassphrase by remember { mutableStateOf(state.backupPassphraseInput) }
        var backupLabel by remember { mutableStateOf("AES-256-GCM Cross-Device Vault Snapshot") }

        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("encrypted_backup_vault_panel"),
            accentColor = VoidemSuccess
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
                                "خزانه پشتیبان‌گیری رمزنگاری‌شده AES-256-GCM و انتقال بین دستگاه‌ها"
                            } else {
                                "AES-256-GCM Encrypted Backup & Cross-Device Restore Vault"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "مشتق‌سازی کلید PBKDF2-HMAC-SHA256، تگ احراز هویت ۱۲۸ بیتی GCM و صحت‌سنجی SHA-256"
                            } else {
                                "PBKDF2-HMAC-SHA256 key derivation + 128-bit GCM auth tag + SHA-256 integrity verification"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    VoidemBadge(
                        text = "AES-256-GCM",
                        color = VoidemSuccess
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("backup_passphrase_input"),
                        singleLine = true,
                        label = {
                            Text(
                                text = if (isPersian) "گذرواژه رمزنگاری خزانه (Passphrase)" else "Vault Encryption Passphrase",
                                fontSize = 10.sp
                            )
                        }
                    )
                    OutlinedTextField(
                        value = backupLabel,
                        onValueChange = { backupLabel = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = {
                            Text(
                                text = if (isPersian) "برچسب نسخه پشتیبان" else "Snapshot Label",
                                fontSize = 10.sp
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.createEncryptedWorkspaceBackup(
                                passphrase = backupPassphrase,
                                label = backupLabel
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("create_encrypted_backup_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSuccess,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Text(
                            text = if (isPersian) "ایجاد پشتیبان AES-256" else "Create Encrypted Backup",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val firstId = state.encryptedBackups.firstOrNull()?.id.orEmpty()
                            viewModel.verifyAndRestoreEncryptedBackup(
                                backupId = firstId,
                                passphrase = backupPassphrase
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("verify_restore_backup_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VoidemNeonCyan)
                    ) {
                        Text(
                            text = if (isPersian) "تایید اصالت و بازیابی" else "Verify & Restore",
                            color = VoidemNeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                state.encryptedBackups.take(4).forEach { bak ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${bak.label} (${bak.itemsCount} items • ${bak.encryptedBytes} B)",
                                    color = VoidemPrimaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                VoidemBadge(
                                    text = bak.syncStatusBadge,
                                    color = VoidemSuccess
                                )
                            }
                            Text(
                                text = "Cipher: ${bak.cipherAlgorithm} | SHA-256: ${bak.sha256Checksum}...",
                                color = VoidemNeonCyan,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = if (isPersian) bak.lastVerifiedStatusFa else bak.lastVerifiedStatusEn,
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }
    }

    // Create New Obsidian Linked Note
    item {
        VoidemExpandableProSection(
            titleFa = "افزودن یادداشت جدید به گراف دانش (+)",
            titleEn = "Create New Linked Knowledge Note (+)",
            isPersian = isPersian,
            accentColor = VoidemSecondaryAccent,
            badgeText = "NEW .MD"
        ) {
            VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = newNoteTitle,
                        onValueChange = onNewNoteTitleChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = if (isPersian) "عنوان یادداشت (مثلاً Architecture-Decision-04)..." else "Note title...",
                                fontSize = 11.sp,
                                color = VoidemMutedText
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newNoteTags,
                        onValueChange = onNewNoteTagsChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "#deven/vault #mcp #notebooklm",
                                fontSize = 11.sp,
                                color = VoidemMutedText
                            )
                        },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MarkdownQuickFormatToolbar(
                        currentText = newNoteBody,
                        onTextUpdated = onNewNoteBodyChange,
                        isPersian = isPersian,
                        testTagPrefix = "new_md_fmt"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newNoteBody,
                        onValueChange = onNewNoteBodyChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = if (isPersian) {
                                    "متن یادداشت همراه با پیوندهای [[DEVEN-Core-Architecture]]..."
                                } else {
                                    "Markdown content with [[WikiLinks]]..."
                                },
                                fontSize = 11.sp,
                                color = VoidemMutedText
                            )
                        },
                        maxLines = 3
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.addCustomObsidianNote(newNoteTitle, newNoteBody, newNoteTags)
                            onNewNoteTitleChange("")
                            onNewNoteBodyChange("")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSecondaryAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "ذخیره در یادداشت‌ها و گراف دانش" else "Save to Knowledge Graph",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
