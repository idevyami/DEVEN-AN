package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Memory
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
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.viewmodel.MainViewModel

/**
 * Root shell for Living World: Executable Workflows, Shared Multi-Agent Channels,
 * Semantic Memory & OS Kernel Diagnostics.
 *
 * Modularized across:
 * - [LivingWorldWorkflowGraphTab.kt]
 * - [LivingWorldChannelsTab.kt]
 * - [LivingWorldMemoryKernelTab.kt]
 */
@Composable
fun LivingWorldAndWorkflowsScreen(
    viewModel: MainViewModel,
    initialTab: Int = 0
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isPersian = state.isPersian
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        VoidemScreenGuideBanner(
            titleFa = "اتوماسیون، کانال‌ها و حافظه",
            titleEn = "Automation, Channels & Memory",
            subtitleFa = "مراحل اجرای خودکار را مدیریت کنید، کانال‌های تخصصی را ببینید و حافظه سیستم را مرور کنید.",
            subtitleEn = "Manage automated workflows, team channels, and semantic memory.",
            isPersian = isPersian,
            accentColor = VoidemPrimaryAccent,
            icon = Icons.Default.AccountTree
        )
        Spacer(modifier = Modifier.height(8.dp))
        val hubTabs = remember(
            isPersian,
            state.executableWorkflowNodes.size,
            state.channels.size,
            state.memories.size
        ) {
            listOf(
                MinimalPillTabItem(
                    id = "workflow_graph",
                    label = if (isPersian) "گردش‌کار (${state.executableWorkflowNodes.size})" else "Workflow (${state.executableWorkflowNodes.size})",
                    icon = Icons.Default.AccountTree,
                    testTag = "tab_workflow_graph"
                ),
                MinimalPillTabItem(
                    id = "shared_channels",
                    label = if (isPersian) "کانال‌ها (${state.channels.size})" else "Channels (${state.channels.size})",
                    icon = Icons.Default.Forum,
                    testTag = "tab_shared_channels"
                ),
                MinimalPillTabItem(
                    id = "memory_os",
                    label = if (isPersian) "حافظه و هسته (${state.memories.size})" else "Memory & OS (${state.memories.size})",
                    icon = Icons.Default.Memory,
                    testTag = "tab_memory_os"
                )
            )
        }
        DevenMinimalPillTabBar(
            tabs = hubTabs,
            selectedIndex = selectedTab,
            isDarkTheme = state.isDarkTheme,
            onSelectIndex = { selectedTab = it }
        )

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> ExecutableWorkflowGraphTab(state = state, viewModel = viewModel)
            1 -> SharedMultiAgentChannelsTab(state = state, viewModel = viewModel)
            else -> SemanticMemoryAndOsKernelTab(state = state, viewModel = viewModel)
        }
    }
}
