package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloud.CloudSyncStateSnapshot
import com.example.models.AiResponseStyle
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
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
import androidx.compose.material.icons.filled.Warning

/**
 * Wave 17 Unified Settings & Personalization Panel.
 * Centralizes Theme, Language, Pro Mode, persistent Gemini 4 AI Response Style,
 * Cloud Sync status/trigger, and local storage & transient cache maintenance.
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
                // Header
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

                // ─── 1. APPEARANCE & LANGUAGE ───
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

                // ─── 2. AI RESPONSE STYLE / TONE ───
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

                // ─── 3. CLOUD SYNC STATUS ───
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

                // ─── 4. LOCAL STORAGE & CACHE MANAGEMENT ───
                SettingsSectionLabel(
                    title = if (isPersian) "حافظه محلی و پاک‌سازی کش" else "Local Storage & Cache"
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StorageStatChip(
                                label = if (isPersian) "گفتگو" else "Threads",
                                value = "${storageStats.chatThreadsCount}",
                                accent = VoidemPrimaryAccent,
                                modifier = Modifier.weight(1f)
                            )
                            StorageStatChip(
                                label = if (isPersian) "یادداشت" else "Notes",
                                value = "${storageStats.vaultNotesCount}",
                                accent = VoidemNeonCyan,
                                modifier = Modifier.weight(1f)
                            )
                            StorageStatChip(
                                label = if (isPersian) "پروژه/تسک" else "Proj/Tasks",
                                value = "${storageStats.projectsCount}/${storageStats.totalTasksCount}",
                                accent = VoidemWarning,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storage,
                                    contentDescription = null,
                                    tint = VoidemSecondaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isPersian) {
                                        "کش موقت: ${storageStats.cacheSizeKb} KB • صف ذخیره: ${storageStats.pendingWritesCount}"
                                    } else {
                                        "Temp Cache: ${storageStats.cacheSizeKb} KB • Pending I/O: ${storageStats.pendingWritesCount}"
                                    },
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }

                        val flushTimestampLabel = remember(persistenceHealth.lastSuccessfulFlushAtMs, isPersian) {
                            if (persistenceHealth.lastSuccessfulFlushAtMs <= 0L) {
                                if (isPersian) "آخرین ذخیره موفق: هنوز ثبت نشده" else "Last successful flush: Not flushed yet"
                            } else {
                                val fmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                                val timeStr = fmt.format(java.util.Date(persistenceHealth.lastSuccessfulFlushAtMs))
                                if (isPersian) "آخرین ذخیره موفق: $timeStr" else "Last successful flush: $timeStr"
                            }
                        }
                        Text(
                            text = flushTimestampLabel,
                            color = if (persistenceHealth.lastSuccessfulFlushAtMs > 0L) VoidemSuccess else VoidemSecondaryText,
                            fontSize = 10.5.sp,
                            fontFamily = MonoFontFamily,
                            modifier = Modifier.testTag("settings_last_flush_text")
                        )

                        if (persistenceHealth.hasAnyIssue) {
                            val hasError = persistenceHealth.failedKeys.isNotEmpty() ||
                                !persistenceHealth.lastSnapshotError.isNullOrBlank() ||
                                !persistenceHealth.vaultWriteWarning.isNullOrBlank() ||
                                !persistenceHealth.notebookLmWriteWarning.isNullOrBlank()
                            val alertTint = if (hasError) VoidemDanger else VoidemWarning
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = alertTint.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, alertTint.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_persistence_warning_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = if (isPersian) "هشدار ذخیره محلی" else "Local save warning",
                                            tint = alertTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isPersian) {
                                                if (hasError) "هشدار پایداری ذخیره محلی" else "اسنپ‌شات در صف ذخیره است"
                                            } else {
                                                if (hasError) "Local persistence warning" else "Snapshot pending flush"
                                            },
                                            color = alertTint,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                    if (persistenceHealth.hasPendingSnapshot) {
                                        Text(
                                            text = if (isPersian) {
                                                "• اسنپ‌شات وضعیت عامل‌ها هنوز روی حافظه تثبیت نشده است."
                                            } else {
                                                "• Agent runtime snapshot has pending changes not yet flushed."
                                            },
                                            color = VoidemPrimaryText,
                                            fontSize = 10.5.sp,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                    persistenceHealth.lastSnapshotError?.let { err ->
                                        Text(
                                            text = if (isPersian) {
                                                "• خطای اسنپ‌شات: $err"
                                            } else {
                                                "• Snapshot error: $err"
                                            },
                                            color = VoidemPrimaryText,
                                            fontSize = 10.5.sp,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                    persistenceHealth.vaultWriteWarning?.let { warn ->
                                        Text(
                                            text = "• $warn",
                                            color = VoidemPrimaryText,
                                            fontSize = 10.5.sp,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                    persistenceHealth.notebookLmWriteWarning?.let { warn ->
                                        Text(
                                            text = "• $warn",
                                            color = VoidemPrimaryText,
                                            fontSize = 10.5.sp,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                    persistenceHealth.failedKeyDetails.take(3).forEach { detail ->
                                        Text(
                                            text = "• $detail",
                                            color = VoidemPrimaryText,
                                            fontSize = 10.5.sp,
                                            fontFamily = AppFontFamily,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (onRetryFailedWrites != null && persistenceHealth.canRetryDiskWrites) {
                                        OutlinedButton(
                                            onClick = onRetryFailedWrites,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("settings_retry_failed_writes_button"),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, alertTint.copy(alpha = 0.75f))
                                        ) {
                                            Text(
                                                text = if (isPersian) "تلاش مجدد برای ذخیره ناموفق" else "Retry Failed Writes",
                                                color = alertTint,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = AppFontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onFlushWrites,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_flush_writes_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = if (isPersian) "ذخیره فوری" else "Flush writes",
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "ذخیره فوری" else "Flush Disk",
                                    color = VoidemSuccess,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onClearTempCache,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_clear_cache_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.65f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CleaningServices,
                                    contentDescription = if (isPersian) "پاک‌سازی کش موقت" else "Clear temp cache",
                                    tint = VoidemWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "پاک‌سازی کش" else "Clear Cache",
                                    color = VoidemWarning,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        color = VoidemSecondaryText,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = AppFontFamily
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = VoidemPrimaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFontFamily
            )
            Text(
                text = subtitle,
                color = VoidemSecondaryText,
                fontSize = 11.sp,
                fontFamily = AppFontFamily
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidemOnAccent,
                checkedTrackColor = VoidemPrimaryAccent
            )
        )
    }
}

@Composable
private fun StorageStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = VoidemBackground.copy(alpha = 0.55f),
        border = BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = MonoFontFamily
            )
            Text(
                text = label,
                color = VoidemSecondaryText,
                fontSize = 10.5.sp,
                fontFamily = AppFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
