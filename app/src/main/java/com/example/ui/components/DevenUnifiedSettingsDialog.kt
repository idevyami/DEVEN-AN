package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloud.CloudSyncStateSnapshot
import com.example.models.AiResponseStyle
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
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

/**
 * Wave 17 Unified Settings & Personalization Panel (modularized in Wave 57).
 * Centralizes Theme, Language, Pro Mode, persistent Gemini 4 AI Response Style,
 * Cloud Sync status/trigger, and delegates storage/diagnostics to [DevenSettingsStorageSection].
 */
@Composable
fun DevenUnifiedSettingsDialog(
    isPersian: Boolean,
    isDarkTheme: Boolean,
    isProMode: Boolean,
    isDeveloperDiagnosticsEnabled: Boolean = false,
    aiResponseStyle: AiResponseStyle,
    cloudSyncState: CloudSyncStateSnapshot,
    storageStats: LocalStorageStats,
    persistenceHealth: PersistenceHealthSnapshot = PersistenceHealthSnapshot(),
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleProMode: () -> Unit,
    onToggleDeveloperDiagnostics: () -> Unit = {},
    onSelectAiResponseStyle: (AiResponseStyle) -> Unit,
    onTriggerCloudSync: () -> Unit,
    onOpenCloudStatusCenter: () -> Unit,
    onFlushWrites: () -> Unit,
    onRetryFailedWrites: (() -> Unit)? = null,
    onClearTempCache: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("unified_settings_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemBorderSubtle),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoidemPrimaryAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = if (isPersian) "تنظیمات یکپارچه" else "Unified Settings",
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isPersian) "تنظیمات یکپارچه DEVEN" else "DEVEN Unified Settings",
                                color = VoidemPrimaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) "ظاهر، لحن هوش مصنوعی، همگام‌سازی و حافظه" else "Theme, AI tone, cloud sync & storage",
                                color = VoidemSecondaryText,
                                fontSize = 11.5.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("unified_settings_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن تنظیمات" else "Close settings",
                            tint = VoidemSecondaryText
                        )
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                SettingsSectionLabel(
                    title = if (isPersian) "ظاهر، زبان و سطح جزئیات" else "Appearance, Language & Mode"
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSwitchRow(
                            icon = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                            iconTint = VoidemPrimaryAccent,
                            title = if (isPersian) "تم تیره زغالی مات" else "Matte Charcoal Dark Theme",
                            subtitle = if (isPersian) {
                                if (isDarkTheme) "فعال • مناسب کار طولانی" else "غیرفعال • تم روشن تمیز"
                            } else {
                                if (isDarkTheme) "On • Low-glare dark workspace" else "Off • Clean Paper Light"
                            },
                            checked = isDarkTheme,
                            testTag = "settings_toggle_theme_row",
                            onToggle = onToggleTheme
                        )
                        HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.6f))
                        SettingsSwitchRow(
                            icon = Icons.Default.Language,
                            iconTint = VoidemNeonCyan,
                            title = if (isPersian) "زبان رابط فارسی (RTL)" else "Persian Language (RTL)",
                            subtitle = if (isPersian) "فارسی • فونت Vazirmatn" else "English • Plus Jakarta Sans",
                            checked = isPersian,
                            testTag = "settings_toggle_language_row",
                            onToggle = onToggleLanguage
                        )
                        HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.6f))
                        SettingsSwitchRow(
                            icon = Icons.Default.Tune,
                            iconTint = VoidemSecondaryAccent,
                            title = if (isPersian) "حالت پیشرفته (Pro Mode)" else "Advanced Pro Mode",
                            subtitle = if (isPersian) {
                                "نمایش جزئیات فنی YAML، مسیرها و ابزارهای عمیق"
                            } else {
                                "Reveal YAML frontmatter, raw diagnostics & pro panels"
                            },
                            checked = isProMode,
                            testTag = "settings_toggle_pro_mode_row",
                            onToggle = onToggleProMode
                        )
                        HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.6f))
                        SettingsSwitchRow(
                            icon = Icons.Default.Tune,
                            iconTint = VoidemSecondaryText,
                            title = if (isPersian) "ابزارهای تشخیصی توسعه‌دهنده" else "Developer Diagnostics Tools",
                            subtitle = if (isPersian) {
                                "نمایش پنل‌های تست دستی و شبیه‌سازهای داخلی (پیش‌فرض خاموش)"
                            } else {
                                "Show manual test fixtures & internal simulators (off by default)"
                            },
                            checked = isDeveloperDiagnosticsEnabled,
                            testTag = "settings_toggle_dev_diagnostics_row",
                            onToggle = onToggleDeveloperDiagnostics
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsSectionLabel(
                        title = if (isPersian) "لحن و سبک پاسخ Gemini 4" else "Gemini 4 Response Style"
                    )
                    VoidemBadge(
                        text = if (isPersian) aiResponseStyle.titleFa else aiResponseStyle.titleEn,
                        color = VoidemPrimaryAccent
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiResponseStyle.entries.forEach { style ->
                        val selected = style == aiResponseStyle
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectAiResponseStyle(style) }
                                .testTag("settings_ai_style_${style.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) VoidemPrimaryAccent.copy(alpha = 0.16f) else VoidemSurfaceElevated,
                            border = BorderStroke(
                                width = if (selected) 1.25.dp else 0.5.dp,
                                color = if (selected) VoidemPrimaryAccent else VoidemBorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
                                    contentDescription = if (isPersian) style.titleFa else style.titleEn,
                                    tint = if (selected) VoidemPrimaryAccent else VoidemSecondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) style.titleFa else style.titleEn,
                                        color = if (selected) VoidemPrimaryAccent else VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) style.subtitleFa else style.subtitleEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 11.sp,
                                        fontFamily = AppFontFamily,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsSectionLabel(
                    title = if (isPersian) "همگام‌سازی ابری حساب گوگل" else "Google Cloud Sync"
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isCloudSignedIn = !cloudSyncState.signedInUid.isNullOrBlank() || !cloudSyncState.signedInEmail.isNullOrBlank()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isCloudSignedIn) VoidemSuccess.copy(alpha = 0.16f)
                                        else VoidemWarning.copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCloudSignedIn) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = if (isCloudSignedIn) VoidemSuccess else VoidemWarning,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isCloudSignedIn) {
                                        cloudSyncState.signedInEmail?.takeIf { it.isNotBlank() }
                                            ?: cloudSyncState.signedInDisplayName?.takeIf { it.isNotBlank() }
                                            ?: if (isPersian) "متصل به حساب گوگل" else "Connected to Google"
                                    } else {
                                        if (isPersian) "ذخیره‌سازی محلی فعال (ورود گوگل اختیاری)" else "Local-only mode (Google Sign-In available)"
                                    },
                                    color = VoidemPrimaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPersian) cloudSyncState.statusMessageFa else cloudSyncState.statusMessageEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (isCloudSignedIn) onTriggerCloudSync()
                                    else onOpenCloudStatusCenter()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_cloud_sync_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (isCloudSignedIn) {
                                        if (isPersian) "همگام‌سازی فوری" else "Sync Now"
                                    } else {
                                        if (isPersian) "مدیریت حساب گوگل" else "Manage Google Sync"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }

                DevenSettingsStorageSection(
                    isPersian = isPersian,
                    isDarkTheme = isDarkTheme,
                    isProMode = isProMode,
                    storageStats = storageStats,
                    persistenceHealth = persistenceHealth,
                    onFlushWrites = onFlushWrites,
                    onRetryFailedWrites = onRetryFailedWrites,
                    onClearTempCache = onClearTempCache
                )
            }
        }
    }
}
