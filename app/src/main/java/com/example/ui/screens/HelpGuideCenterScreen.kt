package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.AppScreen
import com.example.models.HelpFaqItem
import com.example.models.HelpFeatureGuideItem
import com.example.models.HelpGuideCatalog
import com.example.models.HelpGuideCategory
import com.example.models.HelpQuickWorkflowItem
import com.example.ui.components.DevenMinimalPillTabBar
import com.example.ui.components.MinimalPillTabItem
import com.example.ui.components.VoidemEmptyState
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
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

@Composable
fun HelpGuideCenterScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isPersian = state.isPersian
    val isDarkTheme = state.isDarkTheme
    val haptic = LocalHapticFeedback.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(HelpGuideCategory.ALL) }
    val expandedGuideIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedFaqIds = remember { mutableStateMapOf<String, Boolean>() }

    val filteredGuides by remember(searchQuery, selectedCategory) {
        derivedStateOf { HelpGuideCatalog.filterFeatureGuides(searchQuery, selectedCategory) }
    }
    val filteredWorkflows by remember(searchQuery, selectedCategory) {
        derivedStateOf { HelpGuideCatalog.filterWorkflows(searchQuery, selectedCategory) }
    }
    val filteredFaqs by remember(searchQuery, selectedCategory) {
        derivedStateOf { HelpGuideCatalog.filterFaqs(searchQuery, selectedCategory) }
    }

    val helpTabs = remember(isPersian, filteredGuides.size, filteredWorkflows.size, filteredFaqs.size) {
        listOf(
            MinimalPillTabItem(
                id = "help_features",
                label = if (isPersian) "همه بخش‌ها (${filteredGuides.size})" else "All Sections (${filteredGuides.size})",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                testTag = "help_tab_features"
            ),
            MinimalPillTabItem(
                id = "help_workflows",
                label = if (isPersian) "مسیرهای سریع (${filteredWorkflows.size})" else "Workflows (${filteredWorkflows.size})",
                icon = Icons.Default.Route,
                testTag = "help_tab_workflows"
            ),
            MinimalPillTabItem(
                id = "help_faqs",
                label = if (isPersian) "پرسش‌های متداول (${filteredFaqs.size})" else "FAQs (${filteredFaqs.size})",
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                testTag = "help_tab_faqs"
            )
        )
    }

    val onNavigateTarget: (AppScreen) -> Unit = { target ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.selectScreen(target)
    }

    val onResetFilters: () -> Unit = {
        searchQuery = ""
        selectedCategory = HelpGuideCategory.ALL
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("help_guide_center_screen")
    ) {
        val isWideTablet = maxWidth >= 760.dp

        if (isWideTablet) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HelpEditorialHeroCard(isPersian = isPersian, isDarkTheme = isDarkTheme)
                    HelpSearchBarCard(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme
                    )
                    HelpCategoryFilterStrip(
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DevenMinimalPillTabBar(
                        tabs = helpTabs,
                        selectedIndex = selectedTab,
                        isDarkTheme = isDarkTheme,
                        onSelectIndex = { selectedTab = it }
                    )
                    HelpContentFeed(
                        selectedTab = selectedTab,
                        guides = filteredGuides,
                        workflows = filteredWorkflows,
                        faqs = filteredFaqs,
                        expandedGuideIds = expandedGuideIds,
                        expandedFaqIds = expandedFaqIds,
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme,
                        onNavigate = onNavigateTarget,
                        onResetFilters = onResetFilters,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("help_guide_center_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "help_hero") {
                    HelpEditorialHeroCard(isPersian = isPersian, isDarkTheme = isDarkTheme)
                }
                item(key = "help_search") {
                    HelpSearchBarCard(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme
                    )
                }
                item(key = "help_tabs") {
                    DevenMinimalPillTabBar(
                        tabs = helpTabs,
                        selectedIndex = selectedTab,
                        isDarkTheme = isDarkTheme,
                        onSelectIndex = { selectedTab = it }
                    )
                }
                item(key = "help_categories") {
                    HelpCategoryFilterStrip(
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme
                    )
                }

                when (selectedTab) {
                    0 -> {
                        if (filteredGuides.isEmpty()) {
                            item(key = "help_guides_empty") {
                                HelpEmptySearchState(isPersian = isPersian, onReset = onResetFilters)
                            }
                        } else {
                            items(filteredGuides, key = { it.id }) { item ->
                                val expanded = expandedGuideIds[item.id] ?: false
                                HelpFeatureGuideCard(
                                    item = item,
                                    expanded = expanded,
                                    isPersian = isPersian,
                                    isDarkTheme = isDarkTheme,
                                    onToggleExpand = { expandedGuideIds[item.id] = !expanded },
                                    onNavigate = { onNavigateTarget(item.targetScreen) }
                                )
                            }
                        }
                    }

                    1 -> {
                        if (filteredWorkflows.isEmpty()) {
                            item(key = "help_wf_empty") {
                                HelpEmptySearchState(isPersian = isPersian, onReset = onResetFilters)
                            }
                        } else {
                            items(filteredWorkflows, key = { it.id }) { wf ->
                                HelpQuickWorkflowCard(
                                    workflow = wf,
                                    isPersian = isPersian,
                                    isDarkTheme = isDarkTheme,
                                    onStart = { onNavigateTarget(wf.startScreen) }
                                )
                            }
                        }
                    }

                    else -> {
                        if (filteredFaqs.isEmpty()) {
                            item(key = "help_faq_empty") {
                                HelpEmptySearchState(isPersian = isPersian, onReset = onResetFilters)
                            }
                        } else {
                            items(filteredFaqs, key = { it.id }) { faq ->
                                val expanded = expandedFaqIds[faq.id] ?: false
                                HelpFaqAccordionCard(
                                    faq = faq,
                                    expanded = expanded,
                                    isPersian = isPersian,
                                    isDarkTheme = isDarkTheme,
                                    onToggleExpand = { expandedFaqIds[faq.id] = !expanded },
                                    onNavigateRelated = faq.relatedScreen?.let { target ->
                                        { onNavigateTarget(target) }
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
private fun HelpContentFeed(
    selectedTab: Int,
    guides: List<HelpFeatureGuideItem>,
    workflows: List<HelpQuickWorkflowItem>,
    faqs: List<HelpFaqItem>,
    expandedGuideIds: MutableMap<String, Boolean>,
    expandedFaqIds: MutableMap<String, Boolean>,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onNavigate: (AppScreen) -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (selectedTab) {
            0 -> {
                if (guides.isEmpty()) {
                    item(key = "wide_guides_empty") {
                        HelpEmptySearchState(isPersian = isPersian, onReset = onResetFilters)
                    }
                } else {
                    items(guides, key = { it.id }) { item ->
                        val expanded = expandedGuideIds[item.id] ?: false
                        HelpFeatureGuideCard(
                            item = item,
                            expanded = expanded,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onToggleExpand = { expandedGuideIds[item.id] = !expanded },
                            onNavigate = { onNavigate(item.targetScreen) }
                        )
                    }
                }
            }

            1 -> {
                if (workflows.isEmpty()) {
                    item(key = "wide_wf_empty") {
                        HelpEmptySearchState(isPersian = isPersian, onReset = onResetFilters)
                    }
                } else {
                    items(workflows, key = { it.id }) { wf ->
                        HelpQuickWorkflowCard(
                            workflow = wf,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onStart = { onNavigate(wf.startScreen) }
                        )
                    }
                }
            }

            else -> {
                if (faqs.isEmpty()) {
                    item(key = "wide_faq_empty") {
                        HelpEmptySearchState(isPersian = isPersian, onReset = onResetFilters)
                    }
                } else {
                    items(faqs, key = { it.id }) { faq ->
                        val expanded = expandedFaqIds[faq.id] ?: false
                        HelpFaqAccordionCard(
                            faq = faq,
                            expanded = expanded,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onToggleExpand = { expandedFaqIds[faq.id] = !expanded },
                            onNavigateRelated = faq.relatedScreen?.let { target ->
                                { onNavigate(target) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpEditorialHeroCard(
    isPersian: Boolean,
    isDarkTheme: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("help_editorial_hero"),
        shape = RoundedCornerShape(24.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            VoidemPrimaryAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                            VoidemSecondaryAccent.copy(alpha = if (isDarkTheme) 0.08f else 0.05f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(VoidemPrimaryAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = if (isPersian) "مرکز راهنما" else "Help Center",
                            tint = VoidemOnAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "مرکز راهنما و مستندات DEVEN" else "DEVEN Help & Documentation Hub",
                            color = VoidemPrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "آشنایی کامل با تمام بخش‌ها، مسیرهای سریع و پاسخ سوالات رایج — با ورود یک‌لمسی به هر بخش."
                            } else {
                                "Explore every workspace, step-by-step workflows, and FAQs — with one-tap jump into any tool."
                            },
                            color = VoidemSecondaryText,
                            fontSize = 12.5.sp,
                            lineHeight = 20.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                // Editorial Summary Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HelpHeroStatChip(
                        value = "${HelpGuideCatalog.featureGuides.size}",
                        label = if (isPersian) "بخش کامل" else "Workspaces",
                        accent = VoidemPrimaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    HelpHeroStatChip(
                        value = "${HelpGuideCatalog.quickWorkflows.size}",
                        label = if (isPersian) "مسیر سریع" else "Workflows",
                        accent = VoidemSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    HelpHeroStatChip(
                        value = "${HelpGuideCatalog.faqItems.size}",
                        label = if (isPersian) "پرسش متداول" else "FAQs",
                        accent = VoidemSecondaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpHeroStatChip(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = VoidemSurfaceElevated.copy(alpha = 0.85f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = MonoFontFamily
            )
            Text(
                text = label,
                color = VoidemSecondaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = AppFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HelpSearchBarCard(
    query: String,
    onQueryChange: (String) -> Unit,
    isPersian: Boolean,
    isDarkTheme: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = if (isPersian) "جستجو در راهنما" else "Search documentation",
                tint = VoidemPrimaryAccent,
                modifier = Modifier.size(20.dp)
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = VoidemPrimaryText,
                    fontSize = 14.sp,
                    fontFamily = AppFontFamily
                ),
                cursorBrush = SolidColor(VoidemPrimaryAccent),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp)
                    .testTag("help_center_search_input"),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            text = if (isPersian) {
                                "جستجو در بخش‌ها، مسیرهای سریع و سوالات (مثلاً: میزگرد، پشتیبان، مهارت)..."
                            } else {
                                "Search sections, workflows & FAQs (e.g., Roundtable, ZIP, Skill)..."
                            },
                            color = VoidemMutedText,
                            fontSize = 13.sp,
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
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("help_center_clear_search")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isPersian) "پاک کردن جستجو" else "Clear search",
                        tint = VoidemSecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpCategoryFilterStrip(
    selectedCategory: HelpGuideCategory,
    onSelectCategory: (HelpGuideCategory) -> Unit,
    isPersian: Boolean,
    isDarkTheme: Boolean
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(HelpGuideCategory.entries, key = { it.name }) { category ->
            val selected = category == selectedCategory
            val bg by animateColorAsState(
                targetValue = if (selected) VoidemPrimaryAccent else VoidemSurface,
                animationSpec = tween(180),
                label = "help_cat_bg_${category.name}"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) VoidemOnAccent else VoidemSecondaryText,
                animationSpec = tween(180),
                label = "help_cat_fg_${category.name}"
            )
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectCategory(category) }
                    .testTag("help_cat_${category.name.lowercase()}"),
                shape = RoundedCornerShape(14.dp),
                color = bg,
                border = if (!selected && !isDarkTheme) BorderStroke(0.5.dp, VoidemBorderSubtle) else null
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isPersian) category.titleFa else category.titleEn,
                        color = fg,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = AppFontFamily,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpFeatureGuideCard(
    item: HelpFeatureGuideItem,
    expanded: Boolean,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onToggleExpand: () -> Unit,
    onNavigate: () -> Unit
) {
    val accent = helpAccentColor(item.accentIndex)
    val icon = helpIconForScreen(item.targetScreen)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "guide_chevron_${item.id}"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("help_guide_card_${item.id}"),
        shape = RoundedCornerShape(22.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header (Tappable to expand/collapse deep guide)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = if (isPersian) item.titleFa else item.titleEn,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isPersian) item.titleFa else item.titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Text(
                        text = if (isPersian) item.taglineFa else item.taglineEn,
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) {
                        if (isPersian) "بستن جزئیات" else "Collapse details"
                    } else {
                        if (isPersian) "نمایش جزئیات" else "Expand details"
                    },
                    tint = VoidemMutedText,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            // Overview always visible for rich readability
            Text(
                text = if (isPersian) item.overviewFa else item.overviewEn,
                color = VoidemPrimaryText.copy(alpha = 0.92f),
                fontSize = 13.5.sp,
                lineHeight = 22.sp,
                fontFamily = AppFontFamily
            )

            // Expandable Highlights, Best-For & Pro Tip
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.55f), thickness = 0.5.dp)

                    Text(
                        text = if (isPersian) "امکانات کلیدی این بخش" else "Key Capabilities",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    val highlights = if (isPersian) item.highlightsFa else item.highlightsEn
                    highlights.forEach { bullet ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .size(15.dp)
                            )
                            Text(
                                text = bullet,
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = VoidemSurfaceElevated
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isPersian) "بهترین زمان استفاده" else "Best Used When",
                                color = VoidemSecondaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) item.bestForFa else item.bestForEn,
                                color = VoidemPrimaryText,
                                fontSize = 12.5.sp,
                                lineHeight = 20.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = VoidemWarning.copy(alpha = if (isDarkTheme) 0.12f else 0.10f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = VoidemWarning,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = if (isPersian) item.proTipFa else item.proTipEn,
                                color = VoidemPrimaryText,
                                fontSize = 12.5.sp,
                                lineHeight = 20.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            // Action Row: Details Toggle + Direct 1-Tap Jump Button (48dp target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleExpand,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VoidemBorderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (expanded) {
                            if (isPersian) "بستن راهنما" else "Less Details"
                        } else {
                            if (isPersian) "جزئیات و نکات" else "Full Guide"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily
                    )
                }

                Button(
                    onClick = onNavigate,
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 48.dp)
                        .testTag("help_jump_${item.targetScreen.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (isPersian) "ورود به بخش" else "Open Section",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpQuickWorkflowCard(
    workflow: HelpQuickWorkflowItem,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onStart: () -> Unit
) {
    val accent = helpAccentColor(workflow.accentIndex)
    val steps = if (isPersian) workflow.stepsFa else workflow.stepsEn

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("help_workflow_card_${workflow.id}"),
        shape = RoundedCornerShape(22.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isPersian) workflow.titleFa else workflow.titleEn,
                        color = VoidemPrimaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) workflow.summaryFa else workflow.summaryEn,
                        color = VoidemSecondaryText,
                        fontSize = 12.5.sp,
                        lineHeight = 20.sp,
                        fontFamily = AppFontFamily
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = if (isPersian) workflow.durationFa else workflow.durationEn,
                        color = accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEachIndexed { idx, stepText ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = VoidemSurfaceElevated.copy(alpha = 0.72f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Text(
                                text = stepText,
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("help_workflow_start_${workflow.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = VoidemOnAccent
                )
            ) {
                Text(
                    text = if (isPersian) workflow.ctaFa else workflow.ctaEn,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun HelpFaqAccordionCard(
    faq: HelpFaqItem,
    expanded: Boolean,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onToggleExpand: () -> Unit,
    onNavigateRelated: (() -> Unit)?
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "faq_chevron_${faq.id}"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("help_faq_card_${faq.id}"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(VoidemPrimaryAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = null,
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    text = if (isPersian) faq.questionFa else faq.questionEn,
                    color = VoidemPrimaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 21.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) {
                        if (isPersian) "بستن پاسخ" else "Collapse answer"
                    } else {
                        if (isPersian) "نمایش پاسخ" else "Expand answer"
                    },
                    tint = VoidemMutedText,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.55f), thickness = 0.5.dp)
                    Text(
                        text = if (isPersian) faq.answerFa else faq.answerEn,
                        color = VoidemSecondaryText,
                        fontSize = 13.5.sp,
                        lineHeight = 22.sp,
                        fontFamily = AppFontFamily
                    )
                    if (onNavigateRelated != null) {
                        OutlinedButton(
                            onClick = onNavigateRelated,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("help_faq_jump_${faq.id}"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = (if (isPersian) faq.relatedActionFa else faq.relatedActionEn)
                                    ?: if (isPersian) "رفتن به بخش مرتبط" else "Open Related Section",
                                color = VoidemPrimaryAccent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpEmptySearchState(
    isPersian: Boolean,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        VoidemEmptyState(
            icon = Icons.Default.Search,
            title = if (isPersian) "نتیجه‌ای در راهنما پیدا نشد" else "No matching documentation found",
            subtitle = if (isPersian) {
                "واژه دیگری امتحان کنید یا فیلتر دسته‌بندی را روی «همه بخش‌ها» برگردانید."
            } else {
                "Try a different keyword or reset the category filter back to All."
            }
        )
        OutlinedButton(
            onClick = onReset,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("help_reset_filters_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.5f))
        ) {
            Text(
                text = if (isPersian) "نمایش همه موارد" else "Show All Guides",
                color = VoidemPrimaryAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFontFamily
            )
        }
    }
}

private fun helpAccentColor(index: Int): Color = when (index % 6) {
    0 -> VoidemPrimaryAccent
    1 -> VoidemDanger
    2 -> VoidemSuccess
    3 -> VoidemWarning
    4 -> VoidemSecondaryAccent
    else -> VoidemNeonCyan
}

private fun helpIconForScreen(screen: AppScreen): ImageVector = when (screen) {
    AppScreen.NEXUS_CONSOLE -> Icons.Default.Home
    AppScreen.ARTEMIS_AGENT -> Icons.Default.SmartToy
    AppScreen.SKILL_RECORDER -> Icons.Default.FiberManualRecord
    AppScreen.MOBILE_AI_ON_STEROIDS -> Icons.Default.Bolt
    AppScreen.AI_COUNCIL -> Icons.Default.Group
    AppScreen.ROUNDTABLE_DASHBOARD -> Icons.Default.Groups
    AppScreen.OBSIDIAN_NOTEBOOK_VAULT -> Icons.AutoMirrored.Filled.LibraryBooks
    AppScreen.PROJECTS -> Icons.Default.Layers
    AppScreen.PROMPT_MCP_STUDIO -> Icons.Default.AutoAwesome
    AppScreen.ORCHESTRATION -> Icons.Default.Hub
    AppScreen.WORKFLOWS -> Icons.Default.Folder
    AppScreen.CHANNELS -> Icons.Default.SmartToy
    AppScreen.MEMORY -> Icons.Default.Memory
    AppScreen.SUBSYSTEMS -> Icons.Default.Security
    AppScreen.HELP_GUIDE_CENTER -> Icons.AutoMirrored.Filled.MenuBook
}
