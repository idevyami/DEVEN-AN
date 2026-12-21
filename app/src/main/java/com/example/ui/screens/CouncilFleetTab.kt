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
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@Composable
internal fun CouncilFleetTab(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    onOpenTeachModeTab: () -> Unit
) {
    val context = LocalContext.current
    var customAppName by remember { mutableStateOf("") }
    var customPackageName by remember { mutableStateOf("") }
    var customWebUrl by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("installed_ai_apps_fleet_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoidemSectionHeader(
                title = if (isPersian) {
                    "ناوگان اپ‌های هوش مصنوعی گوشی (۹ اپ اصلی + اپ سفارشی)"
                } else {
                    "INSTALLED AI APPLICATIONS FLEET (9 CORE + CUSTOM)"
                },
                icon = Icons.Default.SmartToy,
                badgeText = "${state.installedAiApps.size} PROFILES",
                accentColor = VoidemSecondaryAccent
            )
        }

        items(state.installedAiApps, key = { it.id }) { app ->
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
                }
            )
        }

        item {
            VoidemExpandableProSection(
                titleFa = "افزودن اپلیکیشن هوش مصنوعی دلخواه دیگر (Poe، Kimi، Mistral...)",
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
                                "افزودن اپلیکیشن هوش مصنوعی دلخواه دیگر (مانند Poe، Kimi، Mistral، Pi و...)"
                            } else {
                                "Register Additional Installed AI App (e.g. Poe, Kimi, Mistral, Pi)"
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
                                    text = if (isPersian) "نام اپلیکیشن (مثلاً Poe یا Mistral Le Chat)" else "App Name (e.g. Poe or Kimi)",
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
                                    text = "Package Name (e.g. com.quora.poe or ai.moonshot.kimi)",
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
    onOpenInTeachMode: () -> Unit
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

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleInCouncil() },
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

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isPersian) app.specialtySummaryFa else app.specialtySummaryEn,
                color = VoidemSecondaryText,
                fontSize = 11.sp
            )

            if (L.isAdvancedProMode) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Input: ${app.inputFieldSelector.substringAfterLast("/")} • Conf: ${app.selectorConfidence}%",
                        color = VoidemMutedText,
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
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, VoidemSecondaryAccent),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isPersian) "نقش: ${app.defaultRole.titleFa} ↻" else "Role: ${app.defaultRole.badge} ↻",
                        color = VoidemSecondaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onOpenInTeachMode,
                    border = BorderStroke(1.dp, VoidemWarning),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = VoidemWarning,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Teach",
                        color = VoidemWarning,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onLaunchApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = null,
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
