package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.AppScreen
import com.example.ui.components.LiveGeminiBadge
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemEmptyState
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemScreenGuideBanner
import com.example.ui.components.VoidemSectionHeader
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
import com.example.viewmodel.MainViewModel

@Composable
fun AiCouncilAndChannelsScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isPersian = state.isPersian
    var channelInput by remember { mutableStateOf("") }
    val initialChannelId = remember(state.channels) { state.channels.firstOrNull()?.id.orEmpty() }
    var activeChannelId by remember { mutableStateOf(initialChannelId) }
    val activeChannel = remember(state.channels, activeChannelId) {
        state.channels.firstOrNull { it.id == activeChannelId } ?: state.channels.firstOrNull()
    }
    if (activeChannel == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            VoidemEmptyState(
                icon = Icons.Default.Group,
                title = if (isPersian) "کانالی برای هم‌اندیشی فعال نیست" else "No council channels yet",
                subtitle = if (isPersian) {
                    "پس از راه‌اندازی فضای کار، کانال‌های هم‌اندیشی در اینجا نمایش داده می‌شوند."
                } else {
                    "Council discussion channels will appear here once initialized."
                }
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoidemScreenGuideBanner(
                titleFa = "شورای متخصصان و اتاق هم‌اندیشی",
                titleEn = "AI Specialist Council & Roundtable",
                subtitleFa = "موضوع خود را در میزگرد مطرح کنید تا متخصصان هوش مصنوعی با نقش‌های متفاوت به آن پاسخ دهند، یا وارد شورای ۹ اپ شوید.",
                subtitleEn = "Start a roundtable discussion with specialized AI agents or launch the full 9-App Council.",
                isPersian = isPersian,
                accentColor = VoidemSuccess,
                icon = Icons.Default.Group
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.channels.forEach { ch ->
                    val sel = ch.id == activeChannel.id
                    FilterChip(
                        selected = sel,
                        onClick = { activeChannelId = ch.id },
                        label = {
                            Text(
                                text = ch.name,
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = AppFontFamily
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemSecondaryAccent.copy(alpha = 0.22f),
                            selectedLabelColor = VoidemPrimaryText
                        )
                    )
                }
            }
        }

        item {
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
                        Text(
                            text = activeChannel.name,
                            color = VoidemPrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        VoidemBadge(
                            text = if (L.isAdvancedProMode) activeChannel.turnPolicy else (if (isPersian) "گفتگوی فعال" else "LIVE CHAT"),
                            color = VoidemSecondaryAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    activeChannel.messages.forEach { msg ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(VoidemBackground, RoundedCornerShape(12.dp))
                                .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${msg.senderName} (${msg.senderRole})",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = msg.timestamp,
                                    color = VoidemMutedText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.content,
                                color = VoidemSecondaryText,
                                fontSize = 12.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = channelInput,
                            onValueChange = { channelInput = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "موضوع هم‌فکری شورا را بنویسید..." else "Enter deliberation topic...",
                                    fontSize = 12.sp,
                                    color = VoidemMutedText,
                                    fontFamily = AppFontFamily
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                val topic = channelInput.ifBlank {
                                    if (isPersian) "بررسی معماری امنیتی و همگام‌سازی حافظه" else "Audit security & memory sync"
                                }
                                viewModel.sendChannelMessage(activeChannel.id, topic)
                                channelInput = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSecondaryAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = if (isPersian) "ارسال" else "Send",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }

        item {
            VoidemSectionHeader(
                title = if (isPersian) "اعضای حاضر در شورای متخصصان" else "Active Council Specialists",
                icon = Icons.Default.Group,
                badgeText = "${state.adapters.size} AGENTS"
            )
        }

        items(state.adapters, key = { it.id }) { adapter ->
            VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = adapter.name,
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = adapter.roleTitle,
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                        if (L.isAdvancedProMode) {
                            Text(
                                text = "${adapter.modelId} • ${adapter.avgLatencyMs}ms",
                                color = VoidemPrimaryAccent,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                    VoidemBadge(
                        text = if (isPersian) "آماده" else "ONLINE",
                        color = VoidemSuccess
                    )
                }
            }
        }
    }
}

@Composable
fun WorkflowAndMemoryScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isPersian = state.isPersian
    var memTitle by remember { mutableStateOf("") }
    var memSummary by remember { mutableStateOf("") }
    var sectionTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Workflows, 2 = Memory

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoidemScreenGuideBanner(
                titleFa = "گردش‌کارهای خودکار و حافظه بلندمدت",
                titleEn = "Automated Workflows & Long-Term Memory",
                subtitleFa = "فرآیندهای چندمرحله‌ای را با یک لمس اجرا کنید و تصمیم‌های مهم پروژه را در حافظه ماندگار ثبت نمایید.",
                subtitleEn = "Run multi-step workflows and lock key project decisions into persistent memory.",
                isPersian = isPersian,
                accentColor = VoidemPrimaryAccent,
                icon = Icons.Default.Hub
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to (if (isPersian) "همه بخش‌ها" else "All"),
                    1 to (if (isPersian) "گردش‌کارها (${state.workflows.size})" else "Workflows (${state.workflows.size})"),
                    2 to (if (isPersian) "حافظه پروژه (${state.memories.size})" else "Memory (${state.memories.size})")
                ).forEach { (idx, label) ->
                    val sel = sectionTab == idx
                    FilterChip(
                        selected = sel,
                        onClick = { sectionTab = idx },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = AppFontFamily
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemPrimaryAccent.copy(alpha = 0.2f),
                            selectedLabelColor = VoidemPrimaryAccent
                        )
                    )
                }
            }
        }

        if (sectionTab == 0 || sectionTab == 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoidemSectionHeader(
                        title = if (isPersian) "گردش‌کارهای آماده اجرا" else "Ready-to-Run Workflows",
                        icon = Icons.Default.Hub,
                        badgeText = "EXECUTABLE"
                    )
                    LiveGeminiBadge(
                        isPersian = isPersian,
                        isStreaming = false,
                        testTag = "workflow_live_gemini_badge"
                    )
                }
            }

            items(state.workflows, key = { it.id }) { wf ->
                VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = wf.name,
                            color = VoidemPrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = wf.description,
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        wf.stages.forEachIndexed { index, stage ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${index + 1}. ${stage.title} (${stage.agentName})",
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = stage.instruction,
                                        color = VoidemMutedText,
                                        fontSize = 11.sp,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                viewModel.selectScreen(AppScreen.ORCHESTRATION)
                                viewModel.triggerOrchestrationTest(wf.name)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "اجرای آزمایشی این گردش‌کار" else "Run Workflow Simulation",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }

        if (sectionTab == 0 || sectionTab == 2) {
            item {
                VoidemSectionHeader(
                    title = if (isPersian) "حافظه معنایی و تصمیم‌های قفل‌شده" else "Semantic Memory & Locked Decisions",
                    icon = Icons.Default.Memory,
                    badgeText = "${state.memories.size} PACKS",
                    accentColor = VoidemNeonCyan
                )
            }

            item {
                VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = memTitle,
                            onValueChange = { memTitle = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "عنوان نکته یا تصمیم مهم پروژه..." else "Memory or decision title...",
                                    fontSize = 12.sp,
                                    color = VoidemMutedText,
                                    fontFamily = AppFontFamily
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = memSummary,
                            onValueChange = { memSummary = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "توضیح کوتاه یا قانون مهمی که دستیار باید به خاطر بسپارد..." else "Summary or rule to remember...",
                                    fontSize = 12.sp,
                                    color = VoidemMutedText,
                                    fontFamily = AppFontFamily
                                )
                            },
                            maxLines = 2,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.addMemoryPack(memTitle, memSummary, "PROJECT MEMORY")
                                memTitle = ""
                                memSummary = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VoidemNeonCyan),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isPersian) "ذخیره در حافظه پروژه" else "Save to Project Memory",
                                color = VoidemNeonCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            items(state.memories, key = { it.id }) { pack ->
                VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pack.title,
                                color = VoidemPrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                            if (L.isAdvancedProMode) {
                                Text(
                                    text = pack.tokenSize,
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VoidemBadge(
                                text = if (L.isAdvancedProMode) "${pack.provenanceBadge} • ${pack.sourceOrigin}" else pack.sourceOrigin,
                                color = VoidemPrimaryAccent
                            )
                            OutlinedButton(
                                onClick = { viewModel.toggleMemoryDecisionLock(pack.id) },
                                modifier = Modifier.testTag("memory_lock_${pack.id}"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (pack.isLockedDecision) VoidemSuccess else VoidemBorderSubtle
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = if (isPersian) "قفل تصمیم" else "Decision Lock",
                                    tint = if (pack.isLockedDecision) VoidemSuccess else VoidemMutedText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (pack.isLockedDecision) {
                                        if (isPersian) "تصمیم قفل‌شده" else "LOCKED"
                                    } else {
                                        if (isPersian) "قفل کردن تصمیم" else "LOCK"
                                    },
                                    color = if (pack.isLockedDecision) VoidemSuccess else VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = pack.summary,
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubsystemsHubScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isPersian = state.isPersian

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoidemScreenGuideBanner(
                titleFa = "وضعیت سلامت، امنیت و زیرسیستم‌ها",
                titleEn = "System Health, Security & Diagnostics",
                subtitleFa = "در این بخش می‌توانید از سلامت و سرعت تمام ماژول‌های داخلی برنامه اطمینان حاصل کنید.",
                subtitleEn = "Monitor health, latency, and verification checks across all internal subsystems.",
                isPersian = isPersian,
                accentColor = VoidemSecondaryAccent,
                icon = Icons.Default.Security
            )
        }

        item {
            VoidemSectionHeader(
                title = if (isPersian) "وضعیت بخش‌های اصلی سیستم" else "Core Subsystems Status",
                icon = Icons.Default.Security,
                badgeText = "NOMINAL"
            )
        }

        item {
            Button(
                onClick = { viewModel.runKernelDiagnostics() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_diagnostics_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidemPrimaryAccent,
                    contentColor = VoidemOnAccent
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPersian) "بررسی و عیب‌یابی خودکار تمام بخش‌ها" else "Run Full System Diagnostics",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    fontFamily = AppFontFamily
                )
            }
        }

        items(state.subsystems, key = { it.id }) { sub ->
            VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.name,
                                color = VoidemPrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            if (L.isAdvancedProMode) {
                                Text(
                                    text = "${sub.code} • LATENCY: ${sub.latencyMs}ms",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                        VoidemBadge(
                            text = sub.status,
                            color = VoidemSuccess
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = sub.description,
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                    if (L.isAdvancedProMode) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = sub.lastDiagnostic,
                            color = VoidemMutedText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }
        }

        item {
            VoidemSectionHeader(
                title = if (isPersian) {
                    "راهنمای بررسی و تست روی گوشی واقعی"
                } else {
                    "Real-Device Verification Checklist"
                },
                icon = Icons.Default.CheckCircle,
                badgeText = "${state.deviceVerificationRunbook.count { it.isVerified }}/${state.deviceVerificationRunbook.size} VERIFIED"
            )
        }

        item {
            VoidemPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("real_device_verification_runbook_panel")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isPersian) {
                            "چک‌لیست اطمینان از عملکرد صحیح اتوماسیون و ارتباط با سایر اپلیکیشن‌های هوش مصنوعی روی دستگاه شما:"
                        } else {
                            "Checklist verifying package launch, input injection, and response extraction on your device:"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    state.deviceVerificationRunbook.forEach { step ->
                        val stepColor = if (step.isVerified) VoidemSuccess else VoidemWarning
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .background(VoidemBackground, RoundedCornerShape(12.dp))
                                .border(1.dp, stepColor.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) step.titleFa else step.titleEn,
                                        color = VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = "${step.targetSubsystemBadge} • ${step.verificationStateBadge}",
                                        color = stepColor,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.verifyDeviceStepOrMarkManualCheck(step.id) },
                                    modifier = Modifier.testTag("verify_device_step_${step.id}"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, stepColor),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "تایید گام" else "Verify",
                                        color = stepColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isPersian) step.manualInstructionFa else step.manualInstructionEn,
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickNavTile(
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                color = VoidemPrimaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = accent,
                fontSize = 11.sp,
                fontFamily = AppFontFamily,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun OneTapHomeActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = VoidemSurface,
        border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
        shadowElevation = if (L.isDarkTheme) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = if (L.isDarkTheme) 0.16f else 0.11f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = VoidemPrimaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = VoidemSecondaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ChatMessageActionPill(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = VoidemSurfaceElevated,
        border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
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
