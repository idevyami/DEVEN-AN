package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import com.example.models.AppScreen
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

enum class DrawerSectionGroup(val titleFa: String, val titleEn: String) {
    CORE("بخش‌های اصلی", "CORE WORKSPACES"),
    TOOLS("ابزارها و اجرای خودکار", "TOOLS & AUTOMATION"),
    OPERATIONS("حافظه، کانال و امنیت", "MEMORY & SECURITY")
}

data class DrawerWorkspaceItem(
    val screen: AppScreen,
    val group: DrawerSectionGroup,
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val subtitleEn: String,
    val icon: ImageVector,
    val accent: Color,
    val badgeText: String? = null,
    val hasLiveDot: Boolean = false,
    val liveDotColor: Color = VoidemDanger
)

data class BottomDockTabItem(
    val screen: AppScreen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val hasLiveDot: Boolean = false,
    val liveDotColor: Color = VoidemDanger
)

@Composable
fun DevenNavigationDrawerSheet(
    currentScreen: AppScreen,
    items: List<DrawerWorkspaceItem>,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    isProMode: Boolean,
    activeProjectName: String,
    coherencePercent: Int,
    totalTrackedEntities: Int,
    isCloudSignedIn: Boolean,
    onSelectScreen: (AppScreen) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleProMode: () -> Unit,
    onOpenVoiceCopilot: () -> Unit,
    onHarmonizeSystem: () -> Unit,
    onOpenStatusCenter: () -> Unit,
    onCloseDrawer: () -> Unit,
    onOpenOnboardingGuide: (() -> Unit)? = null,
    onShareWorkspaceSummary: (() -> Unit)? = null,
    onOpenUnifiedSettings: (() -> Unit)? = null,
    hasPersistenceWarning: Boolean = false,
    isPersistenceError: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }

    val filteredGroupedItems by remember(items, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim()
            val matching = if (q.isEmpty()) {
                items
            } else {
                items.filter { item ->
                    item.titleFa.contains(q, ignoreCase = true) ||
                        item.titleEn.contains(q, ignoreCase = true) ||
                        item.subtitleFa.contains(q, ignoreCase = true) ||
                        item.subtitleEn.contains(q, ignoreCase = true)
                }
            }
            DrawerSectionGroup.entries.mapNotNull { group ->
                val groupItems = matching.filter { it.group == group }
                if (groupItems.isEmpty()) null else group to groupItems
            }
        }
    }

    ModalDrawerSheet(
        drawerContainerColor = VoidemSurface,
        drawerContentColor = VoidemPrimaryText,
        drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
        modifier = Modifier
            .width(320.dp)
            .fillMaxHeight()
            .testTag("deven_navigation_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidemSurface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ─── 1. CLEAN BRAND HEADER + CLOSE BUTTON ───
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VoidemPrimaryAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = if (isPersian) "نشان DEVEN" else "DEVEN emblem",
                            tint = VoidemOnAccent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "فضای کار DEVEN" else "DEVEN Workspace",
                            color = VoidemPrimaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeProjectName.ifBlank {
                                if (isPersian) "پروژه فعال" else "Active Project"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCloseDrawer()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_nav_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isPersian) "بستن منو" else "Close menu",
                        tint = VoidemSecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // ─── 2. INSTANT IN-DRAWER WORKSPACE SEARCH PILL ───
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = VoidemSurfaceElevated,
                border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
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
                        contentDescription = if (isPersian) "جستجو در منو" else "Search menu",
                        tint = VoidemMutedText,
                        modifier = Modifier.size(18.dp)
                    )
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontFamily = AppFontFamily
                        ),
                        cursorBrush = SolidColor(VoidemPrimaryAccent),
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 11.dp)
                            .testTag("drawer_search_input"),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = if (isPersian) "جستجوی سریع بخش‌ها..." else "Filter sections...",
                                    color = VoidemMutedText,
                                    fontSize = 12.5.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                            inner()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isPersian) "پاک کردن جستجو" else "Clear search",
                                tint = VoidemSecondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // ─── 3. BORDERLESS 3-WAY QUICK CONTROLS (THEME / LANGUAGE / PRO MODE) ───
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawerQuickControlTile(
                    icon = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    label = if (isDarkTheme) {
                        if (isPersian) "روشن" else "Light"
                    } else {
                        if (isPersian) "تیره" else "Dark"
                    },
                    accent = VoidemPrimaryAccent,
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drawer_theme_toggle_button"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTheme()
                    }
                )
                DrawerQuickControlTile(
                    icon = Icons.Default.Language,
                    label = if (isPersian) "English" else "فارسی",
                    accent = VoidemSecondaryAccent,
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("language_toggle_button"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleLanguage()
                    }
                )
                DrawerQuickControlTile(
                    icon = Icons.Default.Tune,
                    label = if (isProMode) {
                        if (isPersian) "پیشرفته" else "Pro"
                    } else {
                        if (isPersian) "ساده" else "Simple"
                    },
                    accent = if (isProMode) VoidemSuccess else VoidemMutedText,
                    isDarkTheme = isDarkTheme,
                    isHighlighted = isProMode,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drawer_pro_mode_toggle_button"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleProMode()
                    }
                )
            }

            HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.6f), thickness = 0.5.dp)

            // ─── 4. GROUPED WORKSPACE NAVIGATION LIST ───
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                if (filteredGroupedItems.isEmpty()) {
                    item(key = "drawer_empty_search") {
                        Text(
                            text = if (isPersian) "بخشی با این نام پیدا نشد." else "No matching sections found.",
                            color = VoidemMutedText,
                            fontSize = 12.5.sp,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 20.dp)
                        )
                    }
                } else {
                    filteredGroupedItems.forEachIndexed { groupIdx, (group, groupItems) ->
                        item(key = "drawer_group_header_${group.name}") {
                            Text(
                                text = if (isPersian) group.titleFa else group.titleEn,
                                color = VoidemMutedText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(
                                    start = 8.dp,
                                    end = 8.dp,
                                    top = if (groupIdx == 0) 2.dp else 10.dp,
                                    bottom = 4.dp
                                )
                            )
                        }
                        items(groupItems, key = { it.screen.name }) { item ->
                            val isSelected = currentScreen == item.screen
                            DrawerWorkspaceRow(
                                item = item,
                                isSelected = isSelected,
                                isPersian = isPersian,
                                isDarkTheme = isDarkTheme,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectScreen(item.screen)
                                    onCloseDrawer()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.6f), thickness = 0.5.dp)

            // ─── 5. PINNED DRAWER FOOTER (VOICE + SYNC + STATUS BAR) ───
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
                            onCloseDrawer()
                            onOpenVoiceCopilot()
                        }
                        .testTag("drawer_voice_copilot_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = if (isPersian) "دستیار صوتی" else "Voice Copilot",
                            tint = VoidemSecondaryAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "دستیار صوتی" else "Voice",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHarmonizeSystem()
                        onCloseDrawer()
                    },
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 48.dp)
                        .testTag("drawer_harmonize_vacuum_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = if (isPersian) "هماهنگ‌سازی سیستم" else "Harmonize system",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "همگام‌سازی" else "Optimize",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onShareWorkspaceSummary != null || onOpenOnboardingGuide != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onShareWorkspaceSummary != null) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCloseDrawer()
                                    onShareWorkspaceSummary()
                                }
                                .testTag("drawer_share_summary_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = VoidemSurfaceElevated,
                            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = if (isPersian) "خروجی متنی" else "Share summary",
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "خروجی سریع" else "Quick Share",
                                    color = VoidemPrimaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (onOpenOnboardingGuide != null) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCloseDrawer()
                                    onOpenOnboardingGuide()
                                }
                                .testTag("drawer_onboarding_guide_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = VoidemSurfaceElevated,
                            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = if (isPersian) "راهنمای شروع کار" else "Quick Guide",
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "راهنمای برنامه" else "Quick Guide",
                                    color = VoidemPrimaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (onOpenUnifiedSettings != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCloseDrawer()
                            onOpenUnifiedSettings()
                        }
                        .testTag("drawer_unified_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemPrimaryAccent.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = if (isPersian) "تنظیمات یکپارچه و لحن هوش مصنوعی" else "Unified Settings & AI Tone",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPersian) "تنظیمات یکپارچه و لحن AI" else "Unified Settings & AI Tone",
                            color = VoidemPrimaryAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasPersistenceWarning) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isPersistenceError) VoidemDanger else VoidemWarning)
                                    .testTag("settings_warning_dot")
                            )
                        }
                    }
                }
            }

            // Compact System Status Footer Strip
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCloseDrawer()
                        onOpenStatusCenter()
                    }
                    .testTag("drawer_status_center_button"),
                shape = RoundedCornerShape(14.dp),
                color = VoidemBackground.copy(alpha = if (isDarkTheme) 0.55f else 0.75f),
                border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isCloudSignedIn) VoidemSuccess else VoidemPrimaryAccent)
                        )
                        Text(
                            text = if (isPersian) {
                                val mode = if (isCloudSignedIn) "ابر متصل" else "ذخیره محلی"
                                "$mode • هماهنگی $coherencePercent٪ • $totalTrackedEntities مورد"
                            } else {
                                val mode = if (isCloudSignedIn) "Cloud" else "Local"
                                "$mode • $coherencePercent% Aligned • $totalTrackedEntities items"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = if (isPersian) "باز کردن مرکز وضعیت" else "Open status center",
                        tint = VoidemMutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerQuickControlTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    isDarkTheme: Boolean,
    isHighlighted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isHighlighted) accent.copy(alpha = 0.14f) else VoidemSurfaceElevated,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                color = if (isHighlighted) accent else VoidemPrimaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DrawerWorkspaceRow(
    item: DrawerWorkspaceItem,
    isSelected: Boolean,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) VoidemPrimaryAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.11f) else Color.Transparent,
        animationSpec = tween(180),
        label = "drawer_row_bg"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("drawer_item_${item.screen.name.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Subtle leading accent indicator bar for active workspace
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(if (isSelected) 22.dp else 0.dp)
                    .clip(CircleShape)
                    .background(VoidemPrimaryAccent)
            )
            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSelected) VoidemPrimaryAccent.copy(alpha = 0.18f)
                        else item.accent.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = if (isPersian) item.titleFa else item.titleEn,
                    tint = if (isSelected) VoidemPrimaryAccent else item.accent,
                    modifier = Modifier.size(18.dp)
                )
                if (item.hasLiveDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(item.liveDotColor)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPersian) item.titleFa else item.titleEn,
                    color = if (isSelected) VoidemPrimaryAccent else VoidemPrimaryText,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isPersian) item.subtitleFa else item.subtitleEn,
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!item.badgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) VoidemPrimaryAccent.copy(alpha = 0.2f) else VoidemSurfaceElevated
                ) {
                    Text(
                        text = item.badgeText,
                        color = if (isSelected) VoidemPrimaryAccent else VoidemSecondaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DevenMinimalBottomDockFooter(
    tabs: List<BottomDockTabItem>,
    currentScreen: AppScreen,
    isDarkTheme: Boolean,
    onSelectScreen: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(VoidemBackground)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("deven_floating_footer_dock"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            shadowElevation = if (isDarkTheme) 0.dp else 6.dp,
            border = BorderStroke(
                width = 0.5.dp,
                color = VoidemBorderSubtle.copy(alpha = if (isDarkTheme) 0.45f else 0.9f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentScreen == tab.screen
                    val activePillBg by animateColorAsState(
                        targetValue = if (selected) {
                            VoidemPrimaryAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.12f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(200),
                        label = "footer_tab_bg_${tab.screen.name}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) VoidemPrimaryAccent else VoidemMutedText,
                        animationSpec = tween(200),
                        label = "footer_tab_fg_${tab.screen.name}"
                    )
                    val topIndicatorWidth by animateDpAsState(
                        targetValue = if (selected) 20.dp else 0.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "footer_tab_indicator_${tab.screen.name}"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(activePillBg)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = VoidemPrimaryAccent),
                                onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelectScreen(tab.screen)
                                }
                            )
                            .testTag("nav_${tab.screen.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(topIndicatorWidth)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(VoidemPrimaryAccent)
                            )
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (tab.hasLiveDot) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(tab.liveDotColor)
                                    )
                                }
                            }
                            Text(
                                text = tab.label,
                                color = contentColor,
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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

@Composable
fun DevenAdaptiveNavigationRail(
    tabs: List<BottomDockTabItem>,
    currentScreen: AppScreen,
    onSelectScreen: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    NavigationRail(
        containerColor = VoidemSurface,
        modifier = modifier
            .fillMaxHeight()
            .testTag("tablet_navigation_rail")
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        tabs.forEach { tab ->
            val selected = currentScreen == tab.screen
            NavigationRailItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelectScreen(tab.screen)
                },
                icon = {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            modifier = Modifier.size(22.dp)
                        )
                        if (tab.hasLiveDot) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(tab.liveDotColor)
                            )
                        }
                    }
                },
                label = {
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        fontFamily = AppFontFamily
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = VoidemPrimaryAccent,
                    selectedTextColor = VoidemPrimaryAccent,
                    indicatorColor = VoidemPrimaryAccent.copy(alpha = 0.14f),
                    unselectedIconColor = VoidemMutedText,
                    unselectedTextColor = VoidemMutedText
                ),
                modifier = Modifier.testTag("rail_${tab.screen.name.lowercase()}")
            )
        }
    }
}
