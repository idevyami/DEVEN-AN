package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Hub
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.DevenMinimalPillTabBar
import com.example.ui.components.MinimalPillTabItem
import com.example.ui.components.VoidemScreenGuideBanner
import com.example.ui.theme.L
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.viewmodel.MainViewModel

@Composable
fun ForgeAndConduitScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isPersian = state.isPersian
    val isPro = L.isAdvancedProMode

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            VoidemScreenGuideBanner(
                titleFa = "استودیو پرامپت و ابزارها",
                titleEn = "Prompt Studio & Tool Bridge",
                subtitleFa = "ایده‌ها را به پرامپت مهندسی دقیق تبدیل کنید و به ابزارهای خارجی متصل شوید.",
                subtitleEn = "Turn ideas into structured prompts and connect with external tools.",
                isPersian = isPersian,
                accentColor = VoidemSecondaryAccent,
                icon = Icons.Default.AutoAwesome
            )
        }

        val forgeTabs = remember(isPersian) {
            listOf(
                MinimalPillTabItem(
                    id = "prompt_studio",
                    label = if (isPersian) "استودیو پرامپت" else "Prompt Studio",
                    icon = Icons.Default.AutoAwesome,
                    testTag = "forge_conduit_tab_0"
                ),
                MinimalPillTabItem(
                    id = "tool_bridge",
                    label = if (isPersian) "اتصال ابزارها و MCP" else "Tool Bridge & MCP",
                    icon = Icons.Default.Hub,
                    testTag = "forge_conduit_tab_1"
                )
            )
        }
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            DevenMinimalPillTabBar(
                tabs = forgeTabs,
                selectedIndex = selectedTab,
                isDarkTheme = state.isDarkTheme,
                onSelectIndex = { idx ->
                    selectedTab = idx
                    viewModel.setForgeOrConduitMode(isConduit = idx == 1)
                }
            )
        }

        if (selectedTab == 0) {
            ForgePromptStudioTab(
                state = state,
                viewModel = viewModel,
                isPersian = isPersian,
                isPro = isPro
            )
        } else {
            ConduitMcpBridgeTab(
                state = state,
                viewModel = viewModel,
                isPersian = isPersian,
                isPro = isPro
            )
        }
    }
}
