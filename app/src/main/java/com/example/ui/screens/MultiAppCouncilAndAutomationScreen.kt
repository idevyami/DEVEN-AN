package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.AppScreen
import com.example.ui.components.DevenMinimalPillTabBar
import com.example.ui.components.MinimalPillTabItem
import com.example.ui.components.VoidemScreenGuideBanner
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.viewmodel.MainViewModel

@Composable
fun MultiAppCouncilAndAutomationScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isPersian = state.isPersian
    val haptic = LocalHapticFeedback.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var topicInput by remember { mutableStateOf(state.councilTopic) }

    LaunchedEffect(Unit) {
        viewModel.refreshAccessibilityAndInstalledAppsStatus()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            VoidemScreenGuideBanner(
                titleFa = "شورای ۹ هوش مصنوعی",
                titleEn = "9-App AI Council",
                subtitleFa = "یک پرسش مطرح کنید تا مدل‌های هوش مصنوعی با هم هم‌فکری کرده و بهترین پاسخ واحد را بسازند.",
                subtitleEn = "Ask a question and let AI models debate, critique, and synthesize one best answer.",
                isPersian = isPersian,
                accentColor = VoidemSuccess,
                icon = Icons.Default.Group
            )
        }

        // Quick-Launch Shortcut to Dedicated 4-Phase AI Roundtable Dashboard
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectScreen(AppScreen.ROUNDTABLE_DASHBOARD)
                }
                .testTag("open_roundtable_dashboard_shortcut"),
            shape = RoundedCornerShape(16.dp),
            color = VoidemPrimaryAccent.copy(alpha = if (state.isDarkTheme) 0.14f else 0.10f),
            border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VoidemPrimaryAccent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = if (isPersian) "میزگرد ۴ مرحله‌ای" else "4-Phase Roundtable",
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "داشبورد میزگرد ۴ مرحله‌ای عامل‌ها" else "4-Phase AI Roundtable Dashboard",
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPersian) "پیشنهاد ← نقد متقابل ← حل اختلاف ← اجماع نهایی" else "Proposal -> Cross-Critique -> Resolution -> Consensus",
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = if (isPersian) "باز کردن داشبورد میزگرد" else "Open Roundtable Dashboard",
                    tint = VoidemPrimaryAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Unified Artemis OS-Control Engine indicator for all 9 AI Apps
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectScreen(AppScreen.ARTEMIS_AGENT)
                }
                .testTag("council_powered_by_artemis_banner"),
            shape = RoundedCornerShape(14.dp),
            color = VoidemNeonCyan.copy(alpha = if (state.isDarkTheme) 0.12f else 0.08f),
            border = BorderStroke(0.75.dp, VoidemNeonCyan.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isPersian) {
                        "کنترل ۹ اپ AI توسط موتور یکپارچه آرتمیس (درک صفحه + خودترمیمی)"
                    } else {
                        "9-App AI Control powered by Unified Artemis Engine"
                    },
                    color = VoidemNeonCyan,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = if (isPersian) "باز کردن آرتمیس" else "Open Artemis",
                    tint = VoidemNeonCyan,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Unified Minimalist Pill 3-Tab Switcher
        val councilPillTabs = remember(isPersian) {
            listOf(
                MinimalPillTabItem(
                    id = "council_0",
                    label = if (isPersian) "هم‌فکری شورا" else "Council",
                    icon = Icons.Default.Group,
                    testTag = "council_automation_tab_0"
                ),
                MinimalPillTabItem(
                    id = "council_1",
                    label = if (isPersian) "اپ‌های هوش" else "AI Apps",
                    icon = Icons.Default.SmartToy,
                    testTag = "council_automation_tab_1"
                ),
                MinimalPillTabItem(
                    id = "council_2",
                    label = if (isPersian) "اتصال خودکار" else "Auto-Control",
                    icon = Icons.Default.Bolt,
                    testTag = "council_automation_tab_2"
                )
            )
        }
        DevenMinimalPillTabBar(
            tabs = councilPillTabs,
            selectedIndex = selectedTab,
            isDarkTheme = state.isDarkTheme,
            onSelectIndex = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        when (selectedTab) {
            0 -> CouncilDeliberationTab(
                state = state,
                viewModel = viewModel,
                isPersian = isPersian,
                topicInput = topicInput,
                onTopicInputChange = { topicInput = it }
            )
            1 -> CouncilFleetTab(
                state = state,
                viewModel = viewModel,
                isPersian = isPersian,
                onOpenTeachModeTab = { selectedTab = 2 }
            )
            else -> CouncilTeachAndAutopilotTab(
                state = state,
                viewModel = viewModel,
                isPersian = isPersian,
                topicInput = topicInput
            )
        }
    }
}
