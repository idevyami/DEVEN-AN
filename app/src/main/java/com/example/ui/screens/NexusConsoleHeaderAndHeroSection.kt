package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.VoidemBadge
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated

/**
 * Compact header bar and welcome hero section extracted from NexusConsoleScreen.
 */
@Composable
internal fun NexusConsoleCompactHeaderBar(
    activeProjectName: String,
    recordedSkillsCount: Int,
    isQuickHubExpanded: Boolean,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onToggleQuickHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("console_compact_header_bar"),
        shape = RoundedCornerShape(14.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(VoidemPrimaryAccent)
                )
                Text(
                    text = activeProjectName,
                    color = VoidemPrimaryText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                VoidemBadge(
                    text = if (isPersian) "$recordedSkillsCount مهارت" else "$recordedSkillsCount Skills",
                    color = VoidemSuccess
                )
            }
            Surface(
                onClick = onToggleQuickHub,
                shape = RoundedCornerShape(10.dp),
                color = if (isQuickHubExpanded) VoidemPrimaryAccent.copy(alpha = 0.16f) else VoidemSurfaceElevated,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("console_toggle_quick_hub_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isPersian) {
                            if (isQuickHubExpanded) "بستن ابزارها" else "ابزارهای سریع"
                        } else {
                            if (isQuickHubExpanded) "Hide Hub" else "Quick Hub"
                        },
                        color = if (isQuickHubExpanded) VoidemPrimaryAccent else VoidemSecondaryText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily
                    )
                    Icon(
                        imageVector = if (isQuickHubExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isPersian) "باز یا بسته کردن ابزارهای سریع" else "Toggle Quick Hub",
                        tint = if (isQuickHubExpanded) VoidemPrimaryAccent else VoidemSecondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun NexusConsoleHeroSection(
    activeProjectName: String,
    recordedSkillsCount: Int,
    activeHomeMode: Int,
    isPersian: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = VoidemPrimaryAccent.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(VoidemPrimaryAccent)
                    )
                    Text(
                        text = if (isPersian) "پروژه فعال" else activeProjectName,
                        color = VoidemPrimaryAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            VoidemBadge(
                text = if (isPersian) "$recordedSkillsCount مهارت آماده" else "$recordedSkillsCount Skills Ready",
                color = VoidemSuccess
            )
        }

        Text(
            text = when (activeHomeMode) {
                0 -> if (isPersian) "آماده پیشبرد پروژه شما" else "Ready to advance your workspace"
                1 -> if (isPersian) "پالت فرمان و اقدامات سریع" else "Fast Command Deck"
                else -> if (isPersian) "استودیوی هدایت‌شده ۳ مرحله‌ای" else "Guided 3-Step Studio"
            },
            color = VoidemPrimaryText,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFontFamily
        )
        Text(
            text = when (activeHomeMode) {
                0 -> if (isPersian) {
                    "مهارت‌ها، استروئید هوشمند، شورا یا گزارش روزانه را با یک لمس اجرا کنید."
                } else {
                    "Launch skills, Steroids AI, AI Council, or your Daily Digest in one tap."
                }
                1 -> if (isPersian) {
                    "هر ابزاری را جستجو کنید یا مستقیماً با یک لمس اجرا نمایید."
                } else {
                    "Filter commands instantly or trigger any multi-agent action in one tap."
                }
                else -> if (isPersian) {
                    "هدف خود را در ۳ گام ساده انتخاب کنید تا بهترین تیم هوش مصنوعی هماهنگ شود."
                } else {
                    "Follow 3 simple steps to configure and launch your AI specialist team."
                }
            },
            color = VoidemSecondaryText,
            fontSize = 13.5.sp,
            lineHeight = 21.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontFamily = AppFontFamily
        )
    }
}
