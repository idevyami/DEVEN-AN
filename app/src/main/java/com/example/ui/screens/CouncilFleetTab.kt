package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.automation.TeachModeRegistry
import com.example.models.InstalledAiAppProfile
import com.example.models.MainUiState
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
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

internal enum class FleetFilterMode {
    ALL,
    INSTALLED,
    ACTIVE_IN_COUNCIL,
    UNCALIBRATED
}

internal fun filterInstalledAiApps(
    apps: List<InstalledAiAppProfile>,
    query: String,
    filterMode: FleetFilterMode
): List<InstalledAiAppProfile> {
    val cleanQuery = query.trim().lowercase()
    return apps.filter { app ->
        val matchesFilter = when (filterMode) {
            FleetFilterMode.ALL -> true
            FleetFilterMode.INSTALLED -> app.isInstalledOnDevice
            FleetFilterMode.ACTIVE_IN_COUNCIL -> app.isEnabledInCouncil
            FleetFilterMode.UNCALIBRATED -> !TeachModeRegistry.getSignatureForApp(app).isUserCalibrated
        }
        val matchesQuery = cleanQuery.isEmpty() ||
            app.name.lowercase().contains(cleanQuery) ||
            app.providerCompany.lowercase().contains(cleanQuery) ||
            app.packageName.lowercase().contains(cleanQuery) ||
            app.defaultRole.titleEn.lowercase().contains(cleanQuery) ||
            app.defaultRole.titleFa.lowercase().contains(cleanQuery)
        matchesFilter && matchesQuery
    }
}

@Composable
internal fun CouncilFleetTab(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    onOpenTeachModeTab: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(FleetFilterMode.ALL) }
    var customAppName by remember { mutableStateOf("") }
    var customPackageName by remember { mutableStateOf("") }
    var customWebUrl by remember { mutableStateOf("") }

    val filteredApps = remember(state.installedAiApps, searchQuery, filterMode) {
        filterInstalledAiApps(state.installedAiApps, searchQuery, filterMode)
    }
    val installedCount = remember(state.installedAiApps) {
        state.installedAiApps.count { it.isInstalledOnDevice }
    }
    val activeCount = remember(state.installedAiApps) {
        state.installedAiApps.count { it.isEnabledInCouncil }
    }
    val calibratedCount = remember(state.installedAiApps) {
        state.installedAiApps.count { TeachModeRegistry.getSignatureForApp(it).isUserCalibrated }
    }
    val uncalibratedCount = (state.installedAiApps.size - calibratedCount).coerceAtLeast(0)
    val calibrationProgress = if (state.installedAiApps.isEmpty()) 0f else {
        calibratedCount.toFloat() / state.installedAiApps.size.toFloat()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("installed_ai_apps_fleet_list"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val progressAccent = if (uncalibratedCount == 0 && state.installedAiApps.isNotEmpty()) {
                VoidemSuccess
            } else {
                VoidemWarning
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoidemSectionHeader(
                    title = if (isPersian) {
                        "ناوگان اپ‌های هوش مصنوعی گوشی (${state.installedAiApps.size} اپ فعال + سفارشی)"
                    } else {
                        "INSTALLED AI APPLICATIONS FLEET (${state.installedAiApps.size} PROFILES)"
                    },
                    icon = Icons.Default.SmartToy,
                    badgeText = "${filteredApps.size}/${state.installedAiApps.size}",
                    accentColor = VoidemSecondaryAccent
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("fleet_calibration_progress_card"),
                    shape = RoundedCornerShape(10.dp),
                    color = progressAccent.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, progressAccent.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "پیشرفت کالیبراسیون"
                                } else {
                                    "Selector Calibration"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isPersian) {
                                    "$calibratedCount از ${state.installedAiApps.size} کالیبره‌شده"
                                } else {
                                    "$calibratedCount / ${state.installedAiApps.size} calibrated"
                                },
                                color = progressAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.testTag("fleet_calibration_counter_text")
                            )
                        }
                        LinearProgressIndicator(
                            progress = { calibrationProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = progressAccent,
                            trackColor = VoidemBorderSubtle
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fleet_search_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = if (isPersian) "جستجو در ناوگان اپ‌ها" else "Search fleet apps",
                            tint = VoidemMutedText
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("fleet_search_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (isPersian) "پاک کردن جستجو" else "Clear search",
                                    tint = VoidemSecondaryText
                                )
                            }
                        }
                    } else null,
                    placeholder = {
                        Text(
                            text = if (isPersian) {
                                "جستجو بر اساس نام، شرکت یا پکیج..."
                            } else {
                                "Search by name, provider, or package..."
                            },
                            fontSize = 12.sp,
                            color = VoidemMutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterMode == FleetFilterMode.ALL,
                            onClick = { filterMode = FleetFilterMode.ALL },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("fleet_filter_all"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoidemPrimaryAccent.copy(alpha = 0.2f),
                                selectedLabelColor = VoidemPrimaryAccent
                            ),
                            label = {
                                Text(
                                    text = if (isPersian) "همه (${state.installedAiApps.size})" else "All (${state.installedAiApps.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        FilterChip(
                            selected = filterMode == FleetFilterMode.INSTALLED,
                            onClick = { filterMode = FleetFilterMode.INSTALLED },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("fleet_filter_installed"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoidemSuccess.copy(alpha = 0.2f),
                                selectedLabelColor = VoidemSuccess
                            ),
                            label = {
                                Text(
                                    text = if (isPersian) "نصب‌شده ($installedCount)" else "Installed ($installedCount)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterMode == FleetFilterMode.ACTIVE_IN_COUNCIL,
                            onClick = { filterMode = FleetFilterMode.ACTIVE_IN_COUNCIL },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("fleet_filter_active"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoidemSecondaryAccent.copy(alpha = 0.2f),
                                selectedLabelColor = VoidemSecondaryAccent
                            ),
                            label = {
                                Text(
                                    text = if (isPersian) "فعال ($activeCount)" else "Active ($activeCount)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        FilterChip(
                            selected = filterMode == FleetFilterMode.UNCALIBRATED,
                            onClick = { filterMode = FleetFilterMode.UNCALIBRATED },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("fleet_filter_uncalibrated"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoidemWarning.copy(alpha = 0.2f),
                                selectedLabelColor = VoidemWarning
                            ),
                            label = {
                                Text(
                                    text = if (isPersian) "کالیبره‌نشده ($uncalibratedCount)" else "Uncalibrated ($uncalibratedCount)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
                if (searchQuery.isNotBlank() || filterMode != FleetFilterMode.ALL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                filterMode = FleetFilterMode.ALL
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fleet_reset_filters_inline_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isPersian) "پاک کردن همه فیلترها" else "Reset all filters",
                                tint = VoidemNeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "بازنشانی فیلترها" else "Reset Fleet Filters",
                                color = VoidemNeonCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fleet_empty_filter_state"),
                    accentColor = VoidemBorderSubtle
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isPersian) {
                                "اپی با فیلتر یا جستجوی فعلی پیدا نشد."
                            } else {
                                "No apps match the current search or filter."
                            },
                            color = VoidemSecondaryText,
                            fontSize = 12.sp
                        )
                        OutlinedButton(
                            onClick = {
                                searchQuery = ""
                                filterMode = FleetFilterMode.ALL
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fleet_reset_filters_button")
                        ) {
                            Text(
                                text = if (isPersian) "پاک کردن فیلترها" else "Reset filters",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            items(filteredApps, key = { it.id }) { app ->
                InstalledAiAppCard(
                    app = app,
                    isPersian = isPersian,
                    onToggleInCouncil = { viewModel.toggleAiAppInCouncil(app.id) },
                    onCycleRole = { viewModel.cycleAiAppSpecialistRole(app.id) },
                    onLaunchApp = {
                        viewModel.launchSingleAiAppFromFleet(context, app.id)
                    },
                    onOpenInTeachMode = {
                        viewModel.selectAppForTeachMode(app.id)
                        onOpenTeachModeTab()
                    },
                    onSelectKimiDomain = if (app.id == "app_kimi") {
                        { useIntl -> viewModel.setKimiUseInternationalDomain(useIntl) }
                    } else null
                )
            }
        }

        item {
            VoidemExpandableProSection(
                titleFa = "افزودن اپلیکیشن هوش مصنوعی دلخواه دیگر (Poe، Mistral، Pi...)",
                titleEn = "Register Custom AI Application",
                isPersian = isPersian,
                badgeText = "+ CUSTOM APP",
                accentColor = VoidemPrimaryAccent
            ) {
                VoidemPanel(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = VoidemPrimaryAccent
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isPersian) {
                                "افزودن اپلیکیشن هوش مصنوعی دلخواه دیگر (مانند Poe، Mistral، Pi و...)"
                            } else {
                                "Register Additional Installed AI App (e.g. Poe, Mistral, Pi)"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customAppName,
                            onValueChange = { customAppName = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = if (isPersian) "نام اپلیکیشن (مثلاً Poe یا Mistral Le Chat)" else "App Name (e.g. Poe or Mistral)",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customPackageName,
                            onValueChange = { customPackageName = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = "Package Name (e.g. com.quora.poe or ai.mistral.chat)",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customWebUrl,
                            onValueChange = { customWebUrl = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = "Web Fallback URL (e.g. https://poe.com)",
                                    fontSize = 11.sp,
                                    color = VoidemMutedText
                                )
                            },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.registerCustomInstalledAiApp(
                                        name = customAppName,
                                        packageName = customPackageName,
                                        webUrl = customWebUrl
                                    )
                                    customAppName = ""
                                    customPackageName = ""
                                    customWebUrl = ""
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSecondaryAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "افزودن اپ" else "Add App",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.scanLiveUiTreeAndRegisterCustomApp(
                                        name = customAppName.ifBlank { "Scanned Mobile AI" },
                                        packageName = customPackageName,
                                        webUrl = customWebUrl
                                    )
                                    customAppName = ""
                                    customPackageName = ""
                                    customWebUrl = ""
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("scan_and_register_custom_app_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemNeonCyan,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "اسکن درخت UI و ثبت" else "Scan UI Tree & Add",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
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
internal fun InstalledAiAppCard(
    app: InstalledAiAppProfile,
    isPersian: Boolean,
    onToggleInCouncil: () -> Unit,
    onCycleRole: () -> Unit,
    onLaunchApp: () -> Unit,
    onOpenInTeachMode: () -> Unit,
    onSelectKimiDomain: ((useInternational: Boolean) -> Unit)? = null
) {
    VoidemPanel(
        modifier = Modifier.fillMaxWidth(),
        accentColor = if (app.isEnabledInCouncil) VoidemPrimaryAccent else VoidemBorderSubtle
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (app.isEnabledInCouncil) VoidemSuccess else VoidemMutedText)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${app.name} • ${app.providerCompany}",
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (L.isAdvancedProMode) {
                            Text(
                                text = app.packageName,
                                color = VoidemPrimaryAccent,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleInCouncil() }
                        .testTag("toggle_council_${app.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (app.isEnabledInCouncil) VoidemSuccess.copy(alpha = 0.16f) else VoidemBorderSubtle,
                        border = BorderStroke(1.dp, if (app.isEnabledInCouncil) VoidemSuccess else VoidemBorderSubtle)
                    ) {
                        Text(
                            text = if (app.isEnabledInCouncil) {
                                if (isPersian) "عضو فعال شورا" else "IN COUNCIL"
                            } else {
                                if (isPersian) "غیرفعال" else "DISABLED"
                            },
                            color = if (app.isEnabledInCouncil) VoidemSuccess else VoidemMutedText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isPersian) app.specialtySummaryFa else app.specialtySummaryEn,
                color = VoidemSecondaryText,
                fontSize = 11.sp
            )

            val selectorSignature = remember(app.id, app.selectorConfidence) {
                TeachModeRegistry.getSignatureForApp(app)
            }
            val isUnverifiedEstimate = !selectorSignature.isUserCalibrated &&
                (selectorSignature.confidencePercent < 80 ||
                    app.selectorConfidence < 80 ||
                    selectorSignature.lastVerifiedTimestamp.contains("Unverified", ignoreCase = true))

            if (isUnverifiedEstimate) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag("unverified_selector_badge_${app.id}"),
                    shape = RoundedCornerShape(8.dp),
                    color = VoidemWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = if (isPersian) "سلکتور تأییدنشده" else "Unverified selector",
                            tint = VoidemWarning,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isPersian) {
                                "تأییدنشده • اطمینان ${selectorSignature.confidencePercent}٪ (نیازمند Teach Mode روی گوشی واقعی)"
                            } else {
                                "UNVERIFIED • ${selectorSignature.confidencePercent}% conf (calibrate on device)"
                            },
                            color = VoidemWarning,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }

            if (app.id == "app_kimi") {
                val useIntlDomain = app.webFallbackUrl.contains("kimi.ai", ignoreCase = true)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) "دامنه وب:" else "Web domain:",
                        color = VoidemSecondaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilterChip(
                        selected = !useIntlDomain,
                        onClick = { onSelectKimiDomain?.invoke(false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("kimi_domain_com_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemNeonCyan.copy(alpha = 0.2f),
                            selectedLabelColor = VoidemNeonCyan
                        ),
                        label = {
                            Text(
                                text = "kimi.com",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily
                            )
                        }
                    )
                    FilterChip(
                        selected = useIntlDomain,
                        onClick = { onSelectKimiDomain?.invoke(true) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("kimi_domain_ai_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemNeonCyan.copy(alpha = 0.2f),
                            selectedLabelColor = VoidemNeonCyan
                        ),
                        label = {
                            Text(
                                text = "kimi.ai",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily
                            )
                        }
                    )
                }
            }

            if (!selectorSignature.isUserCalibrated) {
                Spacer(modifier = Modifier.height(6.dp))
                val calibrateTag = if (app.id == "app_kimi") {
                    "kimi_calibrate_teach_button"
                } else {
                    "calibrate_teach_button_${app.id}"
                }
                OutlinedButton(
                    onClick = onOpenInTeachMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(calibrateTag),
                    border = BorderStroke(1.dp, VoidemWarning),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = if (isPersian) "کالیبراسیون ${app.name}" else "Calibrate ${app.name}",
                        tint = VoidemWarning,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) {
                            "کالیبراسیون سریع Teach Mode برای ${app.name}"
                        } else {
                            "Calibrate ${app.name} selectors in Teach Mode"
                        },
                        color = VoidemWarning,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (L.isAdvancedProMode) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Input: ${app.inputFieldSelector.substringAfterLast("/")} • Conf: ${app.selectorConfidence}%",
                        color = if (app.selectorConfidence < 80) VoidemWarning else VoidemMutedText,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )
                    Text(
                        text = if (app.isInstalledOnDevice) "INSTALLED APK" else "BRIDGE / WEB READY",
                        color = if (app.isInstalledOnDevice) VoidemSuccess else VoidemNeonCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onCycleRole,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    border = BorderStroke(1.dp, VoidemSecondaryAccent),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isPersian) "نقش: ${app.defaultRole.titleFa} ↻" else "Role: ${app.defaultRole.badge} ↻",
                        color = VoidemSecondaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (selectorSignature.isUserCalibrated) {
                    OutlinedButton(
                        onClick = onOpenInTeachMode,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("teach_app_button_${app.id}"),
                        border = BorderStroke(1.dp, VoidemWarning),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = if (isPersian) "آموزش" else "Teach",
                            tint = VoidemWarning,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPersian) "آموزش" else "Teach",
                            color = VoidemWarning,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = onLaunchApp,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = if (isPersian) "اجرای اپ" else "Launch app",
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "اجرای اپ" else "Launch",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
