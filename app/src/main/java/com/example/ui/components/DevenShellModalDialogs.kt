package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.AppConnectionProtocol
import com.example.models.AppScreen
import com.example.models.MainUiState
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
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

data class SubsystemLauncherItem(
    val screen: AppScreen,
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val subtitleEn: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun SystemHubDialog(
    state: MainUiState,
    subsystems: List<SubsystemLauncherItem>,
    onDismiss: () -> Unit,
    onSelectScreen: (AppScreen) -> Unit,
    onToggleProMode: () -> Unit = { L.isAdvancedProMode = !L.isAdvancedProMode }
) {
    val isPersian = state.isPersian
    var searchQuery by remember { mutableStateOf("") }
    val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
        ?: state.projects.firstOrNull()

    val filteredSubsystems = remember(searchQuery, subsystems) {
        if (searchQuery.isBlank()) subsystems
        else subsystems.filter {
            it.titleFa.contains(searchQuery, ignoreCase = true) ||
                it.titleEn.contains(searchQuery, ignoreCase = true) ||
                it.subtitleFa.contains(searchQuery, ignoreCase = true) ||
                it.subtitleEn.contains(searchQuery, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("system_hub_modal"),
            color = VoidemSurface,
            border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (state.isDarkTheme) 0.dp else 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(VoidemPrimaryAccent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isPersian) "فهرست جامع زیرسیستم‌های DEVEN" else "DEVEN Subsystem Navigation Hub",
                                color = VoidemPrimaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) "انتخاب سریع فضای کاری یا ابزار تخصصی" else "Jump to any workspace or specialized engine",
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن فهرست" else "Close Hub",
                            tint = VoidemMutedText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = if (isPersian) "جستجوی سریع بخش یا ابزار..." else "Search tools or workspaces...",
                            fontSize = 12.sp,
                            color = VoidemMutedText,
                            fontFamily = AppFontFamily
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VoidemPrimaryAccent,
                        unfocusedBorderColor = VoidemBorderSubtle,
                        focusedContainerColor = VoidemBackground,
                        unfocusedContainerColor = VoidemBackground
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoidemStatCard(
                        title = if (isPersian) "پروژه فعال" else "Active Project",
                        value = activeProject?.name ?: "DEVEN",
                        icon = Icons.Default.Layers,
                        accentColor = VoidemWarning,
                        modifier = Modifier.weight(1f)
                    )
                    VoidemStatCard(
                        title = if (isPersian) "نمای فعلی" else "Display Mode",
                        value = if (L.isAdvancedProMode) {
                            if (isPersian) "پیشرفته (Pro)" else "Pro Mode"
                        } else {
                            if (isPersian) "ساده و شفاف" else "Simple Mode"
                        },
                        icon = Icons.Default.Tune,
                        accentColor = VoidemSecondaryAccent,
                        onClick = onToggleProMode,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(350.dp)
                ) {
                    items(filteredSubsystems, key = { it.screen.name }) { item ->
                        val isCurrent = state.currentScreen == item.screen
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectScreen(item.screen) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isCurrent) item.accent.copy(alpha = 0.18f) else VoidemSurfaceElevated,
                            border = if (state.isDarkTheme && !isCurrent) null else BorderStroke(
                                if (isCurrent) 1.dp else 0.5.dp,
                                if (isCurrent) item.accent.copy(alpha = 0.6f) else VoidemBorderSubtle
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(item.accent.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = item.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    if (isCurrent) {
                                        VoidemBadge(
                                            text = if (isPersian) "فعال" else "ACTIVE",
                                            color = item.accent
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isPersian) item.titleFa else item.titleEn,
                                    color = VoidemPrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isPersian) item.subtitleFa else item.subtitleEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 2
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
fun MobileAppControlDockDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onSelectProtocol: (AppConnectionProtocol) -> Unit,
    onDispatchApp: (String, String) -> Unit,
    onRunDaisyChain: (String) -> Unit,
    onIngestReturnBridge: () -> Unit,
    onOpenFullControlStudio: () -> Unit
) {
    val isPersian = state.isPersian
    var quickPrompt by remember { mutableStateOf(state.councilTopic) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("mobile_app_control_dock_modal"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (state.isDarkTheme) 0.dp else 10.dp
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
                            text = if (isPersian) {
                                "کنترل سریع اپ‌های موبایل"
                            } else {
                                "Direct Mobile App Control Dock"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "ارسال مستقیم، اشتراک‌گذاری، دیپ‌لینک و اجرای زنجیره‌ای"
                            } else {
                                "UI Tree Inject • Share Intent • DeepLink • Chain Relay"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن" else "Close Dock",
                            tint = VoidemPrimaryText
                        )
                    }
                }

                // Protocol Selector Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AppConnectionProtocol.entries.forEach { proto ->
                        val selected = state.activeAppConnectionProtocol == proto
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectProtocol(proto) }
                                .testTag("dock_protocol_${proto.name.lowercase()}"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) VoidemPrimaryAccent.copy(alpha = 0.22f) else VoidemSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) VoidemPrimaryAccent else VoidemBorderSubtle
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = proto.badge,
                                    color = if (selected) VoidemPrimaryAccent else VoidemSecondaryText,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = MonoFontFamily,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = quickPrompt,
                    onValueChange = { quickPrompt = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dock_prompt_input"),
                    placeholder = {
                        Text(
                            text = if (isPersian) "دستور ارسالی به اپ موبایل یا زنجیره چنداپلیکیشنی..." else "Prompt to inject into target mobile app or daisy-chain...",
                            color = VoidemMutedText,
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VoidemPrimaryAccent,
                        unfocusedBorderColor = VoidemBorderSubtle,
                        focusedContainerColor = VoidemSurface,
                        unfocusedContainerColor = VoidemSurface
                    )
                )

                // Quick App Launcher & Direct Control Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(175.dp)
                ) {
                    items(state.installedAiApps, key = { it.id }) { app ->
                        val inChain = state.selectedDaisyChainAppIds.contains(app.id)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onDispatchApp(app.id, quickPrompt) }
                                .testTag("dock_app_${app.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (inChain) VoidemSuccess.copy(alpha = 0.14f) else VoidemSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (inChain) VoidemSuccess.copy(alpha = 0.6f) else VoidemBorderSubtle
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = app.name,
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                    VoidemBadge(
                                        text = "${app.selectorConfidence}%",
                                        color = VoidemPrimaryAccent
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = app.inputFieldSelector.substringAfterLast("/"),
                                    color = VoidemNeonCyan,
                                    fontSize = 8.sp,
                                    fontFamily = MonoFontFamily,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isPersian) "لمس: پرتاب و تزریق فوری" else "Tap: Direct Inject & Launch",
                                    color = VoidemSecondaryText,
                                    fontSize = 8.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Multi-App Daisy-Chain Relay + Bi-Directional Return Bridge Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onRunDaisyChain(quickPrompt) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dock_run_daisy_chain_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSecondaryAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (isPersian) {
                                "اجرای زنجیره‌ای (${state.selectedDaisyChainAppIds.size} اپ)"
                            } else {
                                "Daisy-Chain (${state.selectedDaisyChainAppIds.size} Apps)"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                    }

                    Button(
                        onClick = onIngestReturnBridge,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dock_ingest_return_bridge_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSuccess,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Text(
                            text = if (isPersian) "جذب خودکار پاسخ" else "Ingest Return",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                // Latest Injection Log Strip + Full Studio Button
                state.directAppInjectionLogs.firstOrNull()?.let { latestLog ->
                    Text(
                        text = "[${latestLog.timestamp}] ${latestLog.appName} • ${latestLog.protocolUsed} • ${latestLog.statusBadge} (${latestLog.latencyMs}ms)",
                        color = VoidemNeonCyan,
                        fontSize = 10.sp,
                        fontFamily = MonoFontFamily,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onOpenFullControlStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("dock_open_full_control_studio_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Text(
                        text = if (isPersian) {
                            "باز کردن استودیوی کامل کنترل اپ‌ها، ضبط ماکرو و کالیبراسیون درخت UI"
                        } else {
                            "Open Full Mobile App Control Studio, Macro Recorder & UI Tree Calibrator"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }
    }
}
