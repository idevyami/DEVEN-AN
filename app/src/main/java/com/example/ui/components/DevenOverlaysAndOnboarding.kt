package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Timer
import com.example.models.CompletedFocusRecord
import com.example.models.GlobalSearchCategory
import com.example.models.GlobalSearchMessageHit
import com.example.models.GlobalSearchTaskHit
import com.example.models.HistoryArchiveEntry
import com.example.models.QuickTaskConversionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.AppScreen
import com.example.models.MainUiState
import com.example.skills.RecordedSkill
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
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

data class MinimalPillTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String? = null
)

/**
 * Unified minimalist pill sub-tab strip matching the Floating Bottom Dock visual language.
 */
@Composable
fun DevenMinimalPillTabBar(
    tabs: List<MinimalPillTabItem>,
    selectedIndex: Int,
    isDarkTheme: Boolean,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, tab ->
                val isSelected = selectedIndex == idx
                val bg by animateColorAsState(
                    targetValue = if (isSelected) {
                        VoidemPrimaryAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.14f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "pill_tab_bg_${tab.id}"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) VoidemPrimaryAccent else VoidemSecondaryText,
                    animationSpec = tween(180),
                    label = "pill_tab_fg_${tab.id}"
                )
                Row(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(bg)
                        .clickable {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectIndex(idx)
                        }
                        .then(if (tab.testTag != null) Modifier.testTag(tab.testTag) else Modifier)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tab.label,
                        color = fg,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class SpotlightActionItem(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val subtitleEn: String,
    val icon: ImageVector,
    val accent: Color
)

/**
 * Minimalist Global Spotlight Omnibar searching live across:
 * 1. Instant Quick Commands
 * 2. User's Recorded Skills
 * 3. User's Vault Notes & Projects
 * 4. All 12 App Workspaces
 */
@Composable
fun DevenSpotlightCommandDialog(
    state: MainUiState,
    workspaces: List<DrawerWorkspaceItem>,
    recordedSkills: List<RecordedSkill>,
    onDismiss: () -> Unit,
    onSelectScreen: (AppScreen) -> Unit,
    onSelectSkill: (RecordedSkill) -> Unit,
    onSelectVaultNote: (String) -> Unit,
    onSelectProject: (String) -> Unit,
    onRunQuickAction: (String) -> Unit,
    onSelectMessage: (threadId: String, messageId: String) -> Unit = { _, _ -> },
    onSelectTask: (projectId: String, taskId: String) -> Unit = { projId, _ -> onSelectProject(projId) },
    historyEntries: List<HistoryArchiveEntry> = emptyList(),
    onSelectHistoryEntry: (HistoryArchiveEntry) -> Unit = {},
    focusRecords: List<CompletedFocusRecord> = emptyList(),
    onSelectFocusRecord: (CompletedFocusRecord) -> Unit = {},
    onConvertToTask: ((QuickTaskConversionSource, String, String) -> Unit)? = null
) {
    val isPersian = state.isPersian
    val isDark = state.isDarkTheme
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(GlobalSearchCategory.ALL) }

    val quickActions = remember {
        listOf(
            SpotlightActionItem(
                id = "act_harmonize",
                titleFa = "همگام‌سازی و بهینه‌سازی کامل سیستم",
                titleEn = "Sync & Optimize All Subsystems",
                subtitleFa = "یکپارچه‌سازی حافظه، خزانه و وضعیت سلامت",
                subtitleEn = "Harmonize memory, vault & health status",
                icon = Icons.Default.CheckCircle,
                accent = VoidemPrimaryAccent
            ),
            SpotlightActionItem(
                id = "act_pipeline",
                titleFa = "اجرای زنجیره خودکار شورا به خزانه",
                titleEn = "Run Council to Vault Pipeline",
                subtitleFa = "تولید خروجی از شورا، پرامپت و ثبت وظیفه",
                subtitleEn = "Deliberate, compile prompt & log tasks",
                icon = Icons.Default.Bolt,
                accent = VoidemSecondaryAccent
            ),
            SpotlightActionItem(
                id = "act_share_summary",
                titleFa = "اشتراک‌گذاری گزارش خلاصه فضای کار",
                titleEn = "Share Workspace Markdown Summary",
                subtitleFa = "ارسال سریع خلاصه پروژه، یادداشت‌ها و مهارت‌ها",
                subtitleEn = "Quick share active project, notes & skills",
                icon = Icons.Default.Share,
                accent = VoidemSuccess
            ),
            SpotlightActionItem(
                id = "act_montecarlo",
                titleFa = "تحلیل ریسک و زمان‌بندی پروژه",
                titleEn = "Run Project Risk Simulation",
                subtitleFa = "برآورد احتمال تکمیل پروژه در سناریوهای مختلف",
                subtitleEn = "Estimate P50 / P90 delivery timelines",
                icon = Icons.Default.Timeline,
                accent = VoidemWarning
            ),
            SpotlightActionItem(
                id = "act_compress",
                titleFa = "فشرده‌سازی هوشمند پرامپت فعال",
                titleEn = "Compress Active Prompt",
                subtitleFa = "کاهش حجم متن با حفظ کامل قواعد قفل‌شده",
                subtitleEn = "Reduce token load keeping locked rules intact",
                icon = Icons.Default.Compress,
                accent = VoidemNeonCyan
            ),
            SpotlightActionItem(
                id = "act_sha256",
                titleFa = "بررسی سلامت و ترمیم پیوندهای خزانه",
                titleEn = "Verify Integrity & Fix Vault Links",
                subtitleFa = "تایید اصالت فایل‌ها و اصلاح پیوندهای ناقص",
                subtitleEn = "Check SHA-256 digest & repair orphan links",
                icon = Icons.Default.Security,
                accent = VoidemSuccess
            ),
            SpotlightActionItem(
                id = "act_open_help_guide",
                titleFa = "باز کردن مرکز جامع راهنما و آموزش",
                titleEn = "Open Full Help & Documentation Hub",
                subtitleFa = "راهنمای همه بخش‌ها، مسیرهای سریع و پرسش‌های متداول",
                subtitleEn = "Complete workspace guides, workflows & FAQs",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                accent = VoidemPrimaryAccent
            ),
            SpotlightActionItem(
                id = "act_timetravel",
                titleFa = "ثبت نقطه بازگشت سریع",
                titleEn = "Save Quick Restore Checkpoint",
                subtitleFa = "ذخیره وضعیت فعلی برای بازگشت مطمئن",
                subtitleEn = "Snapshot current workspace state",
                icon = Icons.Default.History,
                accent = VoidemSecondaryAccent
            )
        )
    }

    val filteredMessages by remember(query, state.consoleMessages, state.chatThreads, state.activeChatThreadId, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL && selectedCategory != GlobalSearchCategory.MESSAGES) {
                return@derivedStateOf emptyList()
            }
            val q = query.trim()
            val hits = mutableListOf<GlobalSearchMessageHit>()
            val seenIds = mutableSetOf<String>()

            state.consoleMessages.forEach { msg ->
                val matches = q.isEmpty() || msg.content.contains(q, ignoreCase = true) || msg.sender.contains(q, ignoreCase = true)
                if (matches && seenIds.add(msg.id)) {
                    val activeTitle = state.chatThreads.firstOrNull { it.id == state.activeChatThreadId }?.title
                        ?: if (isPersian) "گفتگوی فعال" else "Active Thread"
                    hits.add(
                        GlobalSearchMessageHit(
                            messageId = msg.id,
                            threadId = state.activeChatThreadId,
                            threadTitle = activeTitle,
                            senderLabel = msg.sender,
                            snippet = msg.content.replace("\n", " ").take(96),
                            timestamp = msg.timestamp
                        )
                    )
                }
            }
            state.chatThreads.forEach { thread ->
                val archiveTag = if (thread.isArchived) {
                    if (isPersian) " [بایگانی]" else " [Archived]"
                } else ""
                thread.messages.forEach { msg ->
                    val matches = (q.isEmpty() && thread.isArchived) ||
                        (q.isNotEmpty() && (msg.content.contains(q, ignoreCase = true) || msg.sender.contains(q, ignoreCase = true) || thread.title.contains(q, ignoreCase = true)))
                    if (matches && seenIds.add(msg.id)) {
                        hits.add(
                            GlobalSearchMessageHit(
                                messageId = msg.id,
                                threadId = thread.id,
                                threadTitle = thread.title + archiveTag,
                                senderLabel = msg.sender,
                                snippet = msg.content.replace("\n", " ").take(96),
                                timestamp = msg.timestamp
                            )
                        )
                    }
                }
            }
            if (q.isEmpty()) hits.take(3) else hits.take(8)
        }
    }

    val filteredFocusRecords by remember(query, focusRecords, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL && selectedCategory != GlobalSearchCategory.FOCUS) {
                return@derivedStateOf emptyList()
            }
            val q = query.trim().lowercase()
            val matches = focusRecords.filter { rec ->
                q.isEmpty() ||
                    rec.taskTitle.lowercase().contains(q) ||
                    rec.mode.labelFa.lowercase().contains(q) ||
                    rec.mode.labelEn.lowercase().contains(q) ||
                    rec.completedAtLabel.lowercase().contains(q)
            }
            if (q.isEmpty() && selectedCategory == GlobalSearchCategory.ALL) matches.take(3) else matches.take(8)
        }
    }

    val filteredHistory by remember(query, historyEntries, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL && selectedCategory != GlobalSearchCategory.HISTORY) {
                return@derivedStateOf emptyList()
            }
            val q = query.trim().lowercase()
            val matches = historyEntries.filter { e ->
                q.isEmpty() ||
                    e.title.lowercase().contains(q) ||
                    e.summary.lowercase().contains(q) ||
                    e.fullContent.lowercase().contains(q)
            }
            if (q.isEmpty() && selectedCategory == GlobalSearchCategory.ALL) matches.take(3) else matches.take(8)
        }
    }

    val filteredTasks by remember(query, state.projects, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL && selectedCategory != GlobalSearchCategory.TASKS) {
                return@derivedStateOf emptyList()
            }
            val q = query.trim()
            val hits = mutableListOf<GlobalSearchTaskHit>()
            state.projects.forEach { proj ->
                proj.tasks.forEach { task ->
                    val matches = q.isEmpty() ||
                        task.title.contains(q, ignoreCase = true) ||
                        task.category.contains(q, ignoreCase = true) ||
                        proj.name.contains(q, ignoreCase = true)
                    if (matches) {
                        hits.add(
                            GlobalSearchTaskHit(
                                taskId = task.id,
                                projectId = proj.id,
                                projectName = proj.name,
                                taskTitle = task.title,
                                category = task.category,
                                priority = task.priority,
                                stage = task.kanbanStage,
                                isCompleted = task.isCompleted
                            )
                        )
                    }
                }
            }
            if (q.isEmpty()) hits.take(3) else hits.take(8)
        }
    }

    val filteredActions by remember(query, quickActions, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL) return@derivedStateOf emptyList()
            val q = query.trim()
            if (q.isEmpty()) quickActions.take(4)
            else quickActions.filter {
                it.titleFa.contains(q, ignoreCase = true) ||
                    it.titleEn.contains(q, ignoreCase = true) ||
                    it.subtitleFa.contains(q, ignoreCase = true) ||
                    it.subtitleEn.contains(q, ignoreCase = true)
            }
        }
    }

    val filteredSkills by remember(query, recordedSkills, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL && selectedCategory != GlobalSearchCategory.SKILLS) {
                return@derivedStateOf emptyList()
            }
            val q = query.trim()
            if (q.isEmpty()) recordedSkills.take(3)
            else recordedSkills.filter {
                it.titleFa.contains(q, ignoreCase = true) ||
                    it.titleEn.contains(q, ignoreCase = true) ||
                    it.descriptionFa.contains(q, ignoreCase = true) ||
                    it.slug.contains(q, ignoreCase = true)
            }.take(6)
        }
    }

    val filteredNotes by remember(query, state.obsidianNotes, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL && selectedCategory != GlobalSearchCategory.NOTES) {
                return@derivedStateOf emptyList()
            }
            val q = query.trim()
            if (q.isEmpty()) state.obsidianNotes.take(3)
            else state.obsidianNotes.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.folder.contains(q, ignoreCase = true) ||
                    it.markdownBody.contains(q, ignoreCase = true) ||
                    it.tags.any { t -> t.contains(q, ignoreCase = true) }
            }.take(6)
        }
    }

    val filteredProjects by remember(query, state.projects, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL && selectedCategory != GlobalSearchCategory.PROJECTS) {
                return@derivedStateOf emptyList()
            }
            val q = query.trim()
            if (q.isEmpty() && selectedCategory == GlobalSearchCategory.ALL) emptyList()
            else if (q.isEmpty()) state.projects.take(6)
            else state.projects.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true)
            }.take(6)
        }
    }

    val filteredWorkspaces by remember(query, workspaces, selectedCategory) {
        derivedStateOf {
            if (selectedCategory != GlobalSearchCategory.ALL) return@derivedStateOf emptyList()
            val q = query.trim()
            if (q.isEmpty()) workspaces.take(5)
            else workspaces.filter {
                it.titleFa.contains(q, ignoreCase = true) ||
                    it.titleEn.contains(q, ignoreCase = true) ||
                    it.subtitleFa.contains(q, ignoreCase = true) ||
                    it.subtitleEn.contains(q, ignoreCase = true)
            }
        }
    }

    val hasAnyResults = filteredActions.isNotEmpty() ||
        filteredMessages.isNotEmpty() ||
        filteredTasks.isNotEmpty() ||
        filteredSkills.isNotEmpty() ||
        filteredNotes.isNotEmpty() ||
        filteredProjects.isNotEmpty() ||
        filteredHistory.isNotEmpty() ||
        filteredFocusRecords.isNotEmpty() ||
        filteredWorkspaces.isNotEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("spotlight_command_palette_modal"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (isDark) 0.dp else 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "جستجوی سراسری" else "Global Search",
                            color = VoidemPrimaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) "مهارت‌ها، یادداشت‌ها، پروژه‌ها و فرمان‌های سریع" else "Skills, notes, projects & quick actions",
                            color = VoidemSecondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_spotlight_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن جستجو" else "Close Search",
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Minimalist pill search field matching drawer search pill
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = if (isPersian) "جستجو" else "Search",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(19.dp)
                        )
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = VoidemPrimaryText,
                                fontSize = 13.5.sp,
                                fontFamily = AppFontFamily
                            ),
                            cursorBrush = SolidColor(VoidemPrimaryAccent),
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 12.dp)
                                .testTag("spotlight_search_input"),
                            decorationBox = { inner ->
                                if (query.isEmpty()) {
                                    Text(
                                        text = if (isPersian) "نام مهارت، یادداشت، پروژه یا فرمان را بنویسید..." else "Type a skill, note, project, or action...",
                                        color = VoidemMutedText,
                                        fontSize = 12.5.sp,
                                        fontFamily = AppFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            }
                        )
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (isPersian) "پاک کردن" else "Clear",
                                    tint = VoidemSecondaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Wave 18 Global Search Category Filter Chips (48dp touch target)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("spotlight_category_chips_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlobalSearchCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("spotlight_cat_${cat.name.lowercase()}"),
                            label = {
                                Text(
                                    text = if (isPersian) cat.titleFa else cat.titleEn,
                                    fontSize = 11.5.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                        )
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.55f), thickness = 0.5.dp)

                LazyColumn(
                    modifier = Modifier.height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    if (!hasAnyResults) {
                        item(key = "spotlight_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = VoidemMutedText,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = if (isPersian) "نتیجه‌ای با این عبارت پیدا نشد." else "No matching items found.",
                                    color = VoidemSecondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    } else {
                        if (filteredActions.isNotEmpty()) {
                            item(key = "header_actions") {
                                SpotlightSectionTitle(if (isPersian) "اقدامات سریع" else "QUICK ACTIONS")
                            }
                            items(filteredActions, key = { it.id }) { cmd ->
                                SpotlightResultRow(
                                    title = if (isPersian) cmd.titleFa else cmd.titleEn,
                                    subtitle = if (isPersian) cmd.subtitleFa else cmd.subtitleEn,
                                    icon = cmd.icon,
                                    accent = cmd.accent,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_cmd_${cmd.id}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRunQuickAction(cmd.id)
                                    }
                                )
                            }
                        }

                        if (filteredMessages.isNotEmpty()) {
                            item(key = "header_messages") {
                                SpotlightSectionTitle(if (isPersian) "پیام‌های کنسول" else "CONSOLE MESSAGES")
                            }
                            items(filteredMessages, key = { "msg_${it.threadId}_${it.messageId}" }) { hit ->
                                SpotlightResultRow(
                                    title = "${hit.senderLabel} • ${hit.threadTitle}",
                                    subtitle = hit.snippet,
                                    icon = Icons.Default.ChatBubbleOutline,
                                    accent = VoidemPrimaryAccent,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_msg_${hit.messageId}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectMessage(hit.threadId, hit.messageId)
                                    },
                                    trailingActionIcon = if (onConvertToTask != null) Icons.Default.AddTask else null,
                                    trailingActionContentDescription = if (isPersian) "تبدیل به تسک" else "Convert to task",
                                    trailingActionTestTag = "spotlight_convert_msg_${hit.messageId}",
                                    onTrailingActionClick = if (onConvertToTask != null) {
                                        {
                                            onConvertToTask(
                                                QuickTaskConversionSource.GLOBAL_SEARCH,
                                                hit.snippet.take(80),
                                                "${hit.threadTitle}: ${hit.snippet}"
                                            )
                                        }
                                    } else null
                                )
                            }
                        }

                        if (filteredTasks.isNotEmpty()) {
                            item(key = "header_tasks") {
                                SpotlightSectionTitle(if (isPersian) "تسک‌های پروژه‌ها" else "PROJECT TASKS")
                            }
                            items(filteredTasks, key = { "task_${it.projectId}_${it.taskId}" }) { taskHit ->
                                SpotlightResultRow(
                                    title = taskHit.taskTitle,
                                    subtitle = "${taskHit.projectName} • ${taskHit.priority.name} • ${taskHit.stage.name}",
                                    icon = Icons.Default.CheckBox,
                                    accent = if (taskHit.isCompleted) VoidemSuccess else VoidemWarning,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_task_${taskHit.taskId}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTask(taskHit.projectId, taskHit.taskId)
                                    }
                                )
                            }
                        }

                        if (filteredSkills.isNotEmpty()) {
                            item(key = "header_skills") {
                                SpotlightSectionTitle(if (isPersian) "مهارت‌های ضبط‌شده" else "RECORDED SKILLS")
                            }
                            items(filteredSkills, key = { "skill_${it.id}" }) { skill ->
                                SpotlightResultRow(
                                    title = if (isPersian) skill.titleFa else skill.titleEn,
                                    subtitle = if (isPersian) {
                                        "${skill.steps.size} گام • ${skill.runsCount} بار اجرا"
                                    } else {
                                        "${skill.steps.size} steps • ${skill.runsCount} runs"
                                    },
                                    icon = Icons.Default.AutoAwesome,
                                    accent = VoidemPrimaryAccent,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_skill_${skill.id}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectSkill(skill)
                                    }
                                )
                            }
                        }

                        if (filteredNotes.isNotEmpty()) {
                            item(key = "header_notes") {
                                SpotlightSectionTitle(if (isPersian) "یادداشت‌های خزانه" else "VAULT NOTES")
                            }
                            items(filteredNotes, key = { "note_${it.id}" }) { note ->
                                SpotlightResultRow(
                                    title = note.title,
                                    subtitle = note.folder,
                                    icon = Icons.AutoMirrored.Filled.LibraryBooks,
                                    accent = VoidemSuccess,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_note_${note.id}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectVaultNote(note.id)
                                    },
                                    trailingActionIcon = if (onConvertToTask != null) Icons.Default.AddTask else null,
                                    trailingActionContentDescription = if (isPersian) "تبدیل به تسک" else "Convert to task",
                                    trailingActionTestTag = "spotlight_convert_note_${note.id}",
                                    onTrailingActionClick = if (onConvertToTask != null) {
                                        {
                                            onConvertToTask(
                                                QuickTaskConversionSource.GLOBAL_SEARCH,
                                                note.title,
                                                note.markdownBody.replace("\n", " ").take(120)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }

                        if (filteredProjects.isNotEmpty()) {
                            item(key = "header_projects") {
                                SpotlightSectionTitle(if (isPersian) "پروژه‌ها" else "PROJECTS")
                            }
                            items(filteredProjects, key = { "proj_${it.id}" }) { proj ->
                                SpotlightResultRow(
                                    title = proj.name,
                                    subtitle = if (isPersian) {
                                        "${proj.tasks.count { !it.isCompleted }} وظیفه باز"
                                    } else {
                                        "${proj.tasks.count { !it.isCompleted }} open tasks"
                                    },
                                    icon = Icons.Default.Folder,
                                    accent = VoidemWarning,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_project_${proj.id}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectProject(proj.id)
                                    }
                                )
                            }
                        }

                        if (filteredHistory.isNotEmpty()) {
                            item(key = "header_history") {
                                SpotlightSectionTitle(if (isPersian) "تاریخچه دیباگ و خروجی AI" else "DEBUG & AI HISTORY")
                            }
                            items(filteredHistory, key = { "hist_${it.id}" }) { entry ->
                                SpotlightResultRow(
                                    title = entry.title,
                                    subtitle = "${entry.category.badge} • ${entry.summary.take(64)}",
                                    icon = Icons.Default.History,
                                    accent = VoidemNeonCyan,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_history_${entry.id}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectHistoryEntry(entry)
                                    }
                                )
                            }
                        }

                        if (filteredFocusRecords.isNotEmpty()) {
                            item(key = "header_focus") {
                                SpotlightSectionTitle(if (isPersian) "سوابق تمرکز پومودورو" else "FOCUS SESSIONS")
                            }
                            items(filteredFocusRecords, key = { "focus_${it.id}" }) { rec ->
                                SpotlightResultRow(
                                    title = rec.taskTitle,
                                    subtitle = if (isPersian) {
                                        "${rec.mode.labelFa} • ${rec.durationMinutes} دقیقه • ${rec.completedAtLabel}"
                                    } else {
                                        "${rec.mode.labelEn} • ${rec.durationMinutes}m • ${rec.completedAtLabel}"
                                    },
                                    icon = Icons.Default.Timer,
                                    accent = VoidemPrimaryAccent,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_focus_${rec.id}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectFocusRecord(rec)
                                    }
                                )
                            }
                        }

                        if (filteredWorkspaces.isNotEmpty()) {
                            item(key = "header_workspaces") {
                                SpotlightSectionTitle(if (isPersian) "بخش‌های برنامه" else "WORKSPACES")
                            }
                            items(filteredWorkspaces, key = { "ws_${it.screen.name}" }) { ws ->
                                SpotlightResultRow(
                                    title = if (isPersian) ws.titleFa else ws.titleEn,
                                    subtitle = if (isPersian) ws.subtitleFa else ws.subtitleEn,
                                    icon = ws.icon,
                                    accent = ws.accent,
                                    isDarkTheme = isDark,
                                    modifier = Modifier.testTag("spotlight_ws_${ws.screen.name.lowercase()}"),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectScreen(ws.screen)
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

@Composable
private fun SpotlightSectionTitle(title: String) {
    Text(
        text = title,
        color = VoidemMutedText,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = AppFontFamily,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun SpotlightResultRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    trailingActionIcon: ImageVector? = null,
    trailingActionContentDescription: String? = null,
    trailingActionTestTag: String? = null,
    onTrailingActionClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = VoidemSurfaceElevated,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = VoidemPrimaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingActionIcon != null && onTrailingActionClick != null) {
                IconButton(
                    onClick = onTrailingActionClick,
                    modifier = Modifier
                        .size(48.dp)
                        .then(if (trailingActionTestTag != null) Modifier.testTag(trailingActionTestTag) else Modifier)
                ) {
                    Icon(
                        imageVector = trailingActionIcon,
                        contentDescription = trailingActionContentDescription,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = VoidemMutedText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private data class OnboardingStepSpec(
    val icon: ImageVector,
    val accent: Color,
    val badgeFa: String,
    val badgeEn: String,
    val titleFa: String,
    val titleEn: String,
    val bodyFa: String,
    val bodyEn: String
)

/**
 * Clean 3-step interactive onboarding sheet for first launch (reopenable anytime from the drawer).
 */
@Composable
fun DevenOnboardingGuideDialog(
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onComplete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var currentStep by remember { mutableIntStateOf(0) }

    val steps = remember {
        listOf(
            OnboardingStepSpec(
                icon = Icons.Default.Home,
                accent = VoidemPrimaryAccent,
                badgeFa = "گام ۱ از ۳",
                badgeEn = "Step 1 of 3",
                titleFa = "به فضای کار هوشمند DEVEN خوش آمدید",
                titleEn = "Welcome to DEVEN Workspace",
                bodyFa = "در صفحه خانه گفتگو کنید، با دستیار صوتی فرمان بدهید و از جستجوی سراسری بالا در لحظه به هر یادداشت، مهارت یا پروژه برسید.",
                bodyEn = "Chat on Home, issue two-way voice commands, and jump straight to any note, skill, or project via Global Search."
            ),
            OnboardingStepSpec(
                icon = Icons.Default.AutoAwesome,
                accent = VoidemSecondaryAccent,
                badgeFa = "گام ۲ از ۳",
                badgeEn = "Step 2 of 3",
                titleFa = "مهارت‌ها، استروئید و شورای هوشمند",
                titleEn = "Skills, Steroids & AI Council",
                bodyFa = "کارهای تکراری را به مهارت قابل اجرا تبدیل کنید، اپلیکیشن‌های هوش مصنوعی گوشی را هماهنگ کنید و پاسخ مدل‌ها را در شورا مقایسه و جمع‌بندی کنید.",
                bodyEn = "Record repeatable skills, orchestrate mobile AI apps with Steroids, and synthesize multi-model answers in AI Council."
            ),
            OnboardingStepSpec(
                icon = Icons.AutoMirrored.Filled.LibraryBooks,
                accent = VoidemSuccess,
                badgeFa = "گام ۳ از ۳",
                badgeEn = "Step 3 of 3",
                titleFa = "خزانه دانش و پشتیبان‌گیری کامل",
                titleEn = "Knowledge Vault & Full Backup",
                bodyFa = "یادداشت‌ها، مهارت‌ها، گفتگوها و پروژه‌های شما به‌صورت خودکار ذخیره می‌شوند و هر زمان با یک لمس به‌صورت فایل ZIP کامل قابل پشتیبان‌گیری و بازیابی هستند.",
                bodyEn = "Your notes, skills, chats, and projects persist automatically and can be backed up or restored in one tap as a portable ZIP."
            )
        )
    }

    Dialog(
        onDismissRequest = onComplete,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(26.dp))
                .testTag("deven_onboarding_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = VoidemSurface,
            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (isDarkTheme) 0.dp else 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoidemBadge(
                        text = if (isPersian) steps[currentStep].badgeFa else steps[currentStep].badgeEn,
                        color = steps[currentStep].accent
                    )
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onComplete()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = if (isPersian) "رد کردن" else "Skip",
                            color = VoidemSecondaryText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "onboarding_step_content"
                ) { stepIdx ->
                    val spec = steps[stepIdx]
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(spec.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = if (isPersian) spec.titleFa else spec.titleEn,
                                tint = spec.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = if (isPersian) spec.titleFa else spec.titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            lineHeight = 25.sp
                        )
                        Text(
                            text = if (isPersian) spec.bodyFa else spec.bodyEn,
                            color = VoidemSecondaryText,
                            fontSize = 13.sp,
                            fontFamily = AppFontFamily,
                            lineHeight = 21.sp
                        )

                        if (stepIdx == 0) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleTheme()
                                        }
                                        .testTag("onboarding_theme_toggle"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = VoidemSurfaceElevated,
                                    border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                            contentDescription = null,
                                            tint = VoidemPrimaryAccent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isDarkTheme) {
                                                if (isPersian) "تم روشن" else "Light Theme"
                                            } else {
                                                if (isPersian) "تم تیره" else "Dark Theme"
                                            },
                                            color = VoidemPrimaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleLanguage()
                                        }
                                        .testTag("onboarding_language_toggle"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = VoidemSurfaceElevated,
                                    border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Language,
                                            contentDescription = null,
                                            tint = VoidemSecondaryAccent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isPersian) "English" else "فارسی",
                                            color = VoidemPrimaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Animated Step Dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { idx ->
                        val active = idx == currentStep
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 24.dp else 7.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "onboarding_dot_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .width(dotWidth)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) VoidemPrimaryAccent else VoidemBorderSubtle
                                )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentStep -= 1
                                }
                                .testTag("onboarding_back_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = VoidemSurfaceElevated,
                            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = if (isPersian) "قبلی" else "Back",
                                    tint = VoidemPrimaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isPersian) "قبلی" else "Back",
                                    color = VoidemPrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (currentStep < steps.lastIndex) {
                                currentStep += 1
                            } else {
                                onComplete()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_next_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Text(
                            text = if (currentStep < steps.lastIndex) {
                                if (isPersian) "بعدی" else "Next"
                            } else {
                                if (isPersian) "شروع کار با DEVEN" else "Get Started"
                            },
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}
