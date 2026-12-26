package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DevenPersistenceManager
import com.example.models.MainUiState
import com.example.models.ObservabilityEventCategory
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemSectionHeader
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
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
import java.util.Locale

@Composable
internal fun SemanticMemoryAndOsKernelTab(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val isPersian = state.isPersian
    var memTitle by remember { mutableStateOf("") }
    var memSummary by remember { mutableStateOf("") }
    var selectedSectionFilter by remember { mutableIntStateOf(0) }

    val filteredObservabilityEvents = remember(state.observabilityEvents, state.activeObservabilityFilter) {
        val filter = state.activeObservabilityFilter
        if (filter == ObservabilityEventCategory.ALL) state.observabilityEvents
        else state.observabilityEvents.filter { it.category == filter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            val sectionFilters = listOf(
                0 to (if (isPersian) "همه بخش‌ها" else "All Sections"),
                1 to (if (isPersian) "حافظه پروژه (${state.memories.size})" else "Memory (${state.memories.size})"),
                2 to (if (isPersian) "مدل‌های هوش مصنوعی (${state.aiProviderRegistry.size})" else "AI Providers (${state.aiProviderRegistry.size})"),
                3 to (if (isPersian) "سلامت، لاگ‌ها و ممیزی" else "Diagnostics & Logs")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sectionFilters, key = { it.first }) { (idx, label) ->
                    FilterChip(
                        selected = selectedSectionFilter == idx,
                        onClick = { selectedSectionFilter = idx },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemPrimaryAccent.copy(alpha = 0.22f),
                            selectedLabelColor = VoidemPrimaryAccent
                        )
                    )
                }
            }
        }

        // 1. PROJECT SEMANTIC MEMORY PACKS
        if (selectedSectionFilter == 0 || selectedSectionFilter == 1) {
            item {
                VoidemSectionHeader(
                    title = if (isPersian) "بسته‌های حافظه معنایی پروژه (Semantic Memory Packs)" else "PROJECT SEMANTIC MEMORY PACKS",
                    icon = Icons.Default.Memory,
                    badgeText = "${state.memories.size} PACKS",
                    accentColor = VoidemNeonCyan
                )
            }

            item {
                VoidemPanel(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = VoidemNeonCyan
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = memTitle,
                            onValueChange = { memTitle = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "عنوان بسته دانش یا تصمیم معماری..." else "Knowledge pack title...",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = memSummary,
                            onValueChange = { memSummary = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "خلاصه زمینه، قرارداد داده یا قوانین پروژه..." else "Summary or architectural invariant...",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val t = memTitle.ifBlank {
                                    if (isPersian) "بسته زمینه جدید پروژه" else "New Project Context Pack"
                                }
                                val s = memSummary.ifBlank {
                                    if (isPersian) "همگام‌سازی خودکار با کامپایلر پرامپت و شورای ۹ اپ" else "Auto-injected into Prompt Studio & 9-App Council"
                                }
                                viewModel.addMemoryPack(t, s, "PROJECT MEMORY")
                                memTitle = ""
                                memSummary = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemNeonCyan,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isPersian) "ذخیره در حافظه معنایی پایدار" else "Persist to Semantic Memory",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            items(state.memories, key = { it.id }) { pack ->
                VoidemPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = pack.title,
                                color = VoidemPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${pack.category} • ${pack.tokenSize}",
                                color = VoidemNeonCyan,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${pack.provenanceBadge} • ${pack.sourceOrigin}",
                                color = VoidemPrimaryAccent,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                            OutlinedButton(
                                onClick = { viewModel.cycleMemoryEpistemicLevel(pack.id) },
                                modifier = Modifier.testTag("epistemic_cycle_${pack.id}"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                border = BorderStroke(1.dp, VoidemSecondaryAccent)
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "${pack.epistemicLevel.titleFa} ↻"
                                    } else {
                                        "${pack.epistemicLevel.badge} ↻"
                                    },
                                    color = VoidemSecondaryAccent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = pack.summary,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            item {
                val ctxSel = state.contextSelectionState
                VoidemExpandableProSection(
                    titleFa = "تنظیم سقف توکن و انتخابگر هوشمند بافت پروژه",
                    titleEn = "Relevance Context Selector & Token Budget Cap",
                    isPersian = isPersian,
                    badgeText = "${ctxSel.totalSelectedTokens}/${ctxSel.tokenBudgetLimit} TOK",
                    accentColor = VoidemPrimaryAccent
                ) {
                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("relevance_context_selector_panel"),
                        accentColor = VoidemPrimaryAccent
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) {
                                            "موتور انتخاب هوشمند بافت پروژه و سقف توکن (Relevance Context Selector)"
                                        } else {
                                            "Relevance-Based Context Selector & Token Budget Cap"
                                        },
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Selected: ${ctxSel.totalSelectedTokens} / ${ctxSel.tokenBudgetLimit} tokens • ${ctxSel.slices.count { it.includedInBudget }}/${ctxSel.slices.size} Packs",
                                        color = VoidemNeonCyan,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(2048, 3500, 4096, 8192), key = { it }) { budget ->
                                    val selected = ctxSel.tokenBudgetLimit == budget
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.updateContextSelectionBudget(budget) },
                                        label = {
                                            Text(
                                                text = "Cap: $budget tok",
                                                fontSize = 10.sp,
                                                fontFamily = MonoFontFamily
                                            )
                                        },
                                        modifier = Modifier.testTag("budget_chip_$budget")
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            ctxSel.slices.forEach { slice ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .background(VoidemSurfaceElevated, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${slice.title} (${slice.epistemicLevel.badge})",
                                        color = if (slice.includedInBudget) VoidemPrimaryText else VoidemMutedText,
                                        fontSize = 10.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Rel: ${(slice.relevanceScore * 100).toInt()}% • ${slice.estimatedTokens}t • ${if (slice.includedInBudget) "INCLUDED" else "CAPPED"}",
                                        color = if (slice.includedInBudget) VoidemSuccess else VoidemWarning,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. AI PROVIDER REGISTRY & HYBRID EXECUTION CONTRACT MATRIX
        if (selectedSectionFilter == 0 || selectedSectionFilter == 2) {
            item {
                VoidemSectionHeader(
                    title = if (isPersian) "رجیستری ارائه‌دهندگان هوش مصنوعی و قراردادهای اجرایی (AI Provider Registry)" else "AI PROVIDER REGISTRY & HYBRID EXECUTION CONTRACTS",
                    icon = Icons.Default.VerifiedUser,
                    badgeText = "${state.aiProviderRegistry.size} PROVIDERS",
                    accentColor = VoidemPrimaryAccent
                )
            }

            item {
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_provider_registry_panel"),
                    accentColor = VoidemPrimaryAccent
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) "مدیریت یکپارچه کلیدهای API و پل اتوماسیون اپ‌های گوشی" else "Unified BuildConfig API Vault & Device-App Automation Bridge",
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isPersian) {
                                        "تغییر آنی قرارداد اجرایی هر مدل بین: ۱) فراخوانی مستقیم API ۲) اتوماسیون Accessibility اپ گوشی ۳) حالت ترکیبی خودکار"
                                    } else {
                                        "Switch each provider between Direct Cloud API, Device App Accessibility Automation, or Hybrid Auto-Fallback"
                                    },
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { viewModel.probeAllAiProviders() },
                                modifier = Modifier.testTag("probe_all_providers_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "تست سلامت همه" else "Probe All",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        state.aiProviderRegistry.forEach { provider ->
                            val providerColor = if (provider.isHealthy) VoidemPrimaryAccent else VoidemWarning
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(10.dp))
                                    .border(1.dp, providerColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${provider.providerName} • ${provider.company}",
                                            color = VoidemPrimaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${provider.supportedModels.joinToString(", ")} • ${provider.successRatePercent}% SLA",
                                            color = providerColor,
                                            fontSize = 9.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (provider.isHealthy) VoidemSuccess.copy(alpha = 0.16f) else VoidemWarning.copy(alpha = 0.16f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (provider.isHealthy) VoidemSuccess.copy(alpha = 0.5f) else VoidemWarning.copy(alpha = 0.5f)
                                        )
                                    ) {
                                        Text(
                                            text = provider.statusBadge,
                                            color = if (provider.isHealthy) VoidemSuccess else VoidemWarning,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = if (isPersian) provider.lastProbeMessageFa else provider.lastProbeMessageEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.cycleProviderExecutionContract(provider.id) },
                                        modifier = Modifier.testTag("cycle_contract_${provider.id}"),
                                        border = BorderStroke(1.dp, providerColor.copy(alpha = 0.6f)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) {
                                                "قرارداد: ${provider.executionContract.titleFa}"
                                            } else {
                                                "Contract: ${provider.executionContract.titleEn}"
                                            },
                                            color = providerColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.probeAiProviderHealth(provider.id) },
                                        modifier = Modifier.testTag("probe_provider_${provider.id}"),
                                        border = BorderStroke(1.dp, VoidemBorderSubtle),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) {
                                                "پینگ (${provider.avgLatencyMs}ms)"
                                            } else {
                                                "Probe (${provider.avgLatencyMs}ms)"
                                            },
                                            color = VoidemPrimaryText,
                                            fontSize = 10.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. DIAGNOSTICS, SUBSYSTEMS, OBSERVABILITY & AUDIT
        if (selectedSectionFilter == 0 || selectedSectionFilter == 3) {
            item {
                VoidemSectionHeader(
                    title = if (isPersian) "وضعیت هسته سیستم‌عامل و زیرسیستم‌ها" else "OS KERNEL & SUBSYSTEM TELEMETRY",
                    icon = Icons.Default.Security,
                    badgeText = "${state.subsystems.size} SUBSYSTEMS",
                    accentColor = VoidemSuccess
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
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPersian) "اجرای عیب‌یابی سراسری زیرسیستم‌های هسته" else "RUN FULL KERNEL DIAGNOSTICS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            if (state.isDeveloperDiagnosticsEnabled) {
                item(key = "capability_truth_matrix_item") {
                    val systemEvents by com.example.core.DevenSystemEventBus.events.collectAsStateWithLifecycle()
                    val contextSnapshot = remember(
                        state.activeProjectId,
                        state.projects,
                        state.memories,
                        state.obsidianNotes,
                        state.channels
                    ) {
                        com.example.core.ProjectContextEngine.buildSnapshot(state)
                    }
                    com.example.ui.components.CapabilityTruthMatrixCard(
                        isPersian = isPersian,
                        isDarkTheme = state.isDarkTheme,
                        contextSnapshot = contextSnapshot,
                        recentEvents = systemEvents
                    )
                }
            }

            // LIVE ANDROID HARDWARE RESOURCE TELEMETRY & WORKSPACE ZIP EXPORTER
            item {
                val hw = state.deviceHardwareTelemetry
                val zipPkg = state.latestZipExport
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hardware_telemetry_and_zip_panel"),
                    accentColor = VoidemNeonCyan
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "مانیتورینگ زنده منابع سخت‌افزاری اندروید و خروجی واقعی ZIP پروژه"
                                    } else {
                                        "Live Android Hardware Telemetry & Workspace ZIP Exporter"
                                    },
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "UPDATED: ${hw.lastUpdated} • CPU CORES: ${hw.cpuCores} • VAULT: ${hw.vaultFilesCount} FILES (${hw.vaultTotalBytes} B)",
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.refreshDeviceHardwareTelemetry() },
                                modifier = Modifier.testTag("refresh_hardware_telemetry_button"),
                                border = BorderStroke(1.dp, VoidemNeonCyan),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "بروزرسانی سنسورها" else "Refresh HW",
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text("JVM HEAP & SYSTEM RAM", color = VoidemMutedText, fontSize = 8.sp, fontFamily = MonoFontFamily)
                                Text(
                                    text = "Heap: ${hw.jvmUsedMb} / ${hw.jvmMaxMb} MB",
                                    color = VoidemPrimaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                                Text(
                                    text = "RAM Free: ${hw.systemAvailRamMb} / ${hw.systemTotalRamMb} MB",
                                    color = VoidemSuccess,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text("BATTERY & INTERNAL DISK", color = VoidemMutedText, fontSize = 8.sp, fontFamily = MonoFontFamily)
                                Text(
                                    text = "Bat: ${hw.batteryPercent}% (${hw.batteryTempCelsius}°C • ${hw.voltageMv}mV)",
                                    color = VoidemPrimaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                                Text(
                                    text = "Disk Free: ${hw.freeDiskMb} / ${hw.totalDiskMb} MB",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.exportFullWorkspaceZipAndReport() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_workspace_zip_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "تولید بسته واقعی ZIP پروژه (یادداشت‌ها + پرامپت‌ها + گراف گردش‌کار)"
                                } else {
                                    "EXPORT REAL WORKSPACE .ZIP ARCHIVE (VAULT + PROMPTS + WORKFLOW)"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            )
                        }

                        if (zipPkg != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidemSuccess.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "ZIP ARCHIVE READY: ${zipPkg.entriesCount} files • ${zipPkg.totalBytes} bytes • ${zipPkg.createdAt}",
                                        color = VoidemSuccess,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                    Text(
                                        text = zipPkg.zipFilePath,
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // INTERACTIVE WORKSPACE TERMINAL & LOCAL FILE / SQLITE FTS4 / HTTP SHELL
            item {
                var terminalCmdInput by remember { mutableStateOf("") }
                val quickCommands = remember {
                    listOf(
                        "sysinfo",
                        "ls vault",
                        "sql SELECT category, count(*) AS docs FROM deven_fts_index GROUP BY category",
                        "grep DEVEN",
                        "zip-export",
                        "http https://api.github.com/rate_limit"
                    )
                }
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspace_terminal_shell_panel"),
                    accentColor = VoidemPrimaryAccent
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isPersian) {
                                "ترمینال تعاملی فضای کاری (فایل‌های محلی، SQLite FTS4 و کاوشگر HTTP)"
                            } else {
                                "Interactive Workspace Terminal (Local File I/O, SQLite FTS4 & HTTP Shell)"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickCommands, key = { it }) { qCmd ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            terminalCmdInput = qCmd
                                            viewModel.executeWorkspaceTerminalCommand(qCmd)
                                        },
                                    shape = RoundedCornerShape(6.dp),
                                    color = VoidemPrimaryAccent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$ ${qCmd.take(32)}",
                                            color = VoidemPrimaryAccent,
                                            fontSize = 9.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = terminalCmdInput,
                                onValueChange = { terminalCmdInput = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("terminal_command_input"),
                                placeholder = {
                                    Text(
                                        text = "ls vault | cat <file> | write note.md <text> | sql SELECT ...",
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily,
                                        color = VoidemMutedText
                                    )
                                },
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    val toRun = terminalCmdInput.ifBlank { "help" }
                                    viewModel.executeWorkspaceTerminalCommand(toRun)
                                    terminalCmdInput = ""
                                },
                                modifier = Modifier.testTag("run_terminal_command_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "اجرا" else "RUN",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        state.terminalHistory.take(5).forEach { entry ->
                            val exitColor = if (entry.exitCode == 0) VoidemSuccess else VoidemWarning
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, exitColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$ ${entry.command}",
                                        color = VoidemNeonCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                    Text(
                                        text = "exit=${entry.exitCode} • ${entry.durationMs}ms • ${entry.timestamp}",
                                        color = exitColor,
                                        fontSize = 8.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.output,
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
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
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${sub.code} • LATENCY: ${sub.latencyMs}ms",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VoidemSuccess.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = sub.status,
                                    color = VoidemSuccess,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = sub.description,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp
                        )
                        if (L.isAdvancedProMode) {
                            Spacer(modifier = Modifier.height(3.dp))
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

            // Advanced Observability, Obsidian Bridge, Request Governor & 15-Point Matrix
            item {
                val verifiedCount = state.acceptanceCriteriaMatrix.count { it.isVerifiedLive }
                VoidemExpandableProSection(
                    titleFa = "لاگ‌های امنیتی، پل Obsidian و ممیزی ۱۵گانه سیستم",
                    titleEn = "Security Logs, Obsidian Bridge & 15-Point Audit Matrix",
                    isPersian = isPersian,
                    badgeText = "$verifiedCount/${state.acceptanceCriteriaMatrix.size} VERIFIED",
                    accentColor = VoidemWarning
                ) {
                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("observability_dashboard_panel"),
                        accentColor = VoidemWarning
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) "ممیزی Zero-Leakage و ردیابی Correlation-ID" else "Zero-Leakage Sanitizer & Correlation-ID Trace Stream",
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isPersian) {
                                            "تمام کلیدهای حساس (Bearer / sk- / AIza) پیش از ثبت در حافظه به‌صورت خودکار سانسور می‌شوند."
                                        } else {
                                            "All sensitive tokens (Bearer / sk- / AIza) are automatically redacted before persistence."
                                        },
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        val reportMd = DevenPersistenceManager.exportObservabilityReportMarkdown(
                                            events = state.observabilityEvents,
                                            providers = state.aiProviderRegistry,
                                            isPersian = isPersian
                                        )
                                        DevenPersistenceManager.shareTextArtifact(
                                            context = context,
                                            title = "DEVEN Observability & Security Audit Report",
                                            content = reportMd
                                        )
                                        Toast.makeText(
                                            context,
                                            if (isPersian) "گزارش ممیزی آماده اشتراک‌گذاری شد (${reportMd.length} کاراکتر)" else "Audit report exported (${reportMd.length} chars)",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.testTag("export_observability_report_button"),
                                    border = BorderStroke(1.dp, VoidemWarning),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "خروجی گزارش" else "Export Audit",
                                        color = VoidemWarning,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ObservabilityEventCategory.entries, key = { it.name }) { category ->
                                    val selected = state.activeObservabilityFilter == category
                                    val catColor = when (category) {
                                        ObservabilityEventCategory.ALL -> VoidemPrimaryAccent
                                        ObservabilityEventCategory.COUNCIL_AUTOPILOT -> VoidemSuccess
                                        ObservabilityEventCategory.WORKFLOW_GRAPH -> VoidemSecondaryAccent
                                        ObservabilityEventCategory.A11Y_TEACH_MODE -> VoidemNeonCyan
                                        ObservabilityEventCategory.PROVIDER_SECURITY -> VoidemWarning
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.setObservabilityFilter(category) },
                                        label = {
                                            Text(
                                                text = if (isPersian) category.titleFa else category.badge,
                                                fontSize = 10.sp
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = catColor.copy(alpha = 0.22f),
                                            selectedLabelColor = catColor
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            filteredObservabilityEvents.take(10).forEach { ev ->
                                val catColor = when (ev.category) {
                                    ObservabilityEventCategory.ALL -> VoidemPrimaryAccent
                                    ObservabilityEventCategory.COUNCIL_AUTOPILOT -> VoidemSuccess
                                    ObservabilityEventCategory.WORKFLOW_GRAPH -> VoidemSecondaryAccent
                                    ObservabilityEventCategory.A11Y_TEACH_MODE -> VoidemNeonCyan
                                    ObservabilityEventCategory.PROVIDER_SECURITY -> VoidemWarning
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                        .border(1.dp, catColor.copy(alpha = 0.38f), RoundedCornerShape(8.dp))
                                        .padding(9.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${ev.correlationId} • ${ev.category.badge}",
                                            color = catColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily
                                        )
                                        Text(
                                            text = "${ev.resultState} • ${ev.durationMs}ms • ${ev.timestamp}",
                                            color = VoidemMutedText,
                                            fontSize = 9.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${ev.agentOrAppId} • ${ev.operation}",
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "ORIGIN: ${ev.executionOrigin} • CONFIDENCE: ${ev.confidencePercent}%",
                                        color = VoidemPrimaryAccent,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = ev.sanitizedDetail,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // OBSIDIAN OVERWRITE-PROTECTED BRIDGE & HONEST NOTEBOOKLM BUNDLE EXPORTER
                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("obsidian_notebooklm_bridge_panel"),
                        accentColor = VoidemSecondaryAccent
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isPersian) {
                                    "محافظت از فایل‌های Obsidian و خروجی استاندارد منابع NotebookLM"
                                } else {
                                    "Obsidian Overwrite Guard & Honest NotebookLM Bundle Exporter"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isPersian) {
                                    "هیچ فایل مارک‌داون در خزانه بدون تیک مجوز صریح بازنویسی نمی‌شود؛ بسته NotebookLM نیز به‌صورت صادقانه (.md + Citation JSON) آماده تحویل می‌شود."
                                } else {
                                    "No Markdown file is overwritten without explicit authorization; NotebookLM bundles use honest export/import."
                                },
                                color = VoidemSecondaryText,
                                fontSize = 10.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val firstId = state.memories.firstOrNull()?.id ?: ""
                                        viewModel.syncMemoryToObsidianVaultNote(firstId)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sync_obsidian_note_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VoidemSecondaryAccent,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "همگام‌سازی Obsidian" else "Sync Obsidian MD",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.exportNotebookLmHonestBundle() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_notebooklm_bundle_button"),
                                    border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "ساخت بسته NotebookLM" else "Export NotebookLM Pack",
                                        color = VoidemPrimaryAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            state.obsidianVaultNotes.take(3).forEach { note ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                        .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${note.title} (${note.relativePath})",
                                            color = VoidemPrimaryText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = note.wikiLinks.joinToString(" • "),
                                            color = VoidemPrimaryAccent,
                                            fontSize = 9.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.toggleObsidianNoteOverwriteAuthorization(note.id) },
                                        modifier = Modifier.testTag("toggle_obsidian_overwrite_${note.id}"),
                                        border = BorderStroke(1.dp, if (note.overwriteAuthorized) VoidemWarning else VoidemSuccess),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (note.overwriteAuthorized) {
                                                if (isPersian) "مجوز بازنویسی: باز" else "OVERWRITE: ON"
                                            } else {
                                                if (isPersian) "محافظت‌شده (قفل)" else "GUARDED (LOCKED)"
                                            },
                                            color = if (note.overwriteAuthorized) VoidemWarning else VoidemSuccess,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // GEMINI & MULTI-PROVIDER REQUEST LIFECYCLE GOVERNOR
                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_request_lifecycle_governor_panel"),
                        accentColor = VoidemPrimaryAccent
                    ) {
                        val tel = state.aiRequestTelemetry
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "مدیریت چرخه حیات درخواست‌های Gemini و ارائه‌دهندگان"
                                    } else {
                                        "Gemini & AI Request Lifecycle Governor"
                                    },
                                    color = VoidemPrimaryAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.isDeveloperDiagnosticsEnabled) {
                                    SimulationOriginBadge(
                                        isPersian = isPersian,
                                        testTag = "sim_badge_ai_lifecycle"
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "MODEL: ${tel.activeModelId} • PROMPT: ${tel.promptTokensUsed} TOK • COMPLETION: ${tel.completionTokensUsed} TOK • EST COST: $${String.format(Locale.US, "%.4f", tel.estimatedSessionCostUsd)}",
                                color = VoidemPrimaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = "RATE-LIMIT: ${tel.rateLimitStateBadge} • NON-IDEMPOTENT RETRIES BLOCKED: ${tel.nonIdempotentRetryBlockedCount}",
                                color = VoidemSuccess,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                            if (state.isDeveloperDiagnosticsEnabled) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.simulateValidatedAiRequestLifecycle(isNonIdempotentMutation = false) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("verify_ai_schema_request_button"),
                                        border = BorderStroke(1.dp, VoidemSuccess),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) "تست آزمایشی اسکیما" else "Verify Schema (Demo)",
                                            color = VoidemSuccess,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.simulateValidatedAiRequestLifecycle(isNonIdempotentMutation = true) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("test_non_idempotent_retry_guard_button"),
                                        border = BorderStroke(1.dp, VoidemWarning),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) "تست آزمایشی محافظ Retry" else "Test Retry Guard (Demo)",
                                            color = VoidemWarning,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 15-POINT EVN FINAL PRODUCT ACCEPTANCE MATRIX
                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("evn_15_point_acceptance_matrix_panel"),
                        accentColor = VoidemSuccess
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) {
                                        "ممیزی زنده تمامی ۱۵ قابلیت کلیدی سیستم روی وضعیت واقعی اجرا"
                                    } else {
                                        "Live verification of all 15 core capabilities against runtime state"
                                    },
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.refreshEvn15PointAcceptanceMatrix() },
                                    modifier = Modifier.testTag("refresh_acceptance_matrix_button"),
                                    border = BorderStroke(1.dp, VoidemSuccess),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "بروزرسانی ممیزی" else "Re-Audit",
                                        color = VoidemSuccess,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            state.acceptanceCriteriaMatrix.forEach { item ->
                                val statusColor = if (item.isVerifiedLive) VoidemSuccess else VoidemWarning
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                        .border(1.dp, statusColor.copy(alpha = 0.38f), RoundedCornerShape(8.dp))
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isPersian) item.titleFa else item.titleEn,
                                            color = VoidemPrimaryText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isPersian) item.liveEvidenceFa else item.liveEvidenceEn,
                                            color = VoidemSecondaryText,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = statusColor.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = if (item.isVerifiedLive) "VERIFIED" else "PENDING",
                                            color = statusColor,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
