package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloud.CloudSyncStateSnapshot
import com.example.models.MainUiState
import com.example.nativeops.NightlyMaintenanceUiState
import com.example.nativeops.VaultZipOperationReport
import com.example.ui.theme.AppFontFamily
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
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.UnifiedHealthSummary

/**
 * Clean Minimalist Status & Sync Center (Linear / Apple iOS style) consolidating:
 * Appearance (Light/Dark Theme), Language, Simple/Pro mode, Firestore Cloud Sync,
 * 10-Subsystem Omni-Sync + SQLite WAL/VACUUM, WorkManager Triggers, Obsidian Digest, and SAF ZIP Backup.
 */
@Composable
fun UnifiedSyncAndStatusCenterModal(
    state: MainUiState,
    health: UnifiedHealthSummary,
    cloudState: CloudSyncStateSnapshot,
    zipReport: VaultZipOperationReport,
    nightlyState: NightlyMaintenanceUiState,
    onDismiss: () -> Unit,
    onRunMasterHarmonizeVacuum: () -> Unit,
    onRunTenSubsystemOmniSync: () -> Unit,
    onAuthUserChanged: (uid: String?, email: String?, displayName: String?) -> Unit,
    onPushWorkspaceToCloud: () -> Unit,
    onAuthError: (String) -> Unit,
    onStopCloudListeners: () -> Unit,
    onExportZipToUri: (Uri) -> Unit,
    onImportZipFromUri: (Uri) -> Unit,
    onToggleNightlySchedule: (Boolean) -> Unit,
    onRunNightlyNow: () -> Unit,
    onRefreshAndroidWidget: () -> Unit,
    onOpenSkillSchedules: () -> Unit,
    onOpenTodayDigest: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleProMode: () -> Unit = { L.isAdvancedProMode = !L.isAdvancedProMode },
    onShareQuickSummary: (() -> Unit)? = null
) {
    val isPersian = state.isPersian
    val isPro = L.isAdvancedProMode
    val isDark = state.isDarkTheme
    var showTechDetails by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("deven_detail_bottom_sheet_modal"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (isDark) 0.dp else 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .testTag("unified_sync_status_center_modal"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(VoidemBorderSubtle)
                    )
                }

                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isPersian) "مرکز وضعیت، ظاهر و همگام‌سازی" else "Status, Appearance & Sync Center",
                            color = VoidemPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "تم روشن/تیره، همگام‌سازی ابری، سلامت هسته و زمان‌بندها"
                            } else {
                                "Light/Dark theme, Cloud Sync, System Health & Triggers"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_detail_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن" else "Close Status & Sync Center",
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                // Scrollable Consolidated Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 0. Appearance & Preferences Quick Bar (Theme + Language + Simple/Pro)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_center_theme_toggle_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSurfaceElevated,
                                contentColor = VoidemPrimaryText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = null,
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDark) {
                                    if (isPersian) "تم روشن" else "Light Mode"
                                } else {
                                    if (isPersian) "تم تیره" else "Dark Mode"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = onToggleLanguage,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_center_language_toggle_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSurfaceElevated,
                                contentColor = VoidemPrimaryText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = VoidemSecondaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "English" else "فارسی",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily,
                                maxLines = 1
                            )
                        }
                    }

                    Button(
                        onClick = onToggleProMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("pro_mode_toggle_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPro) VoidemSecondaryAccent.copy(alpha = 0.16f) else VoidemSurfaceElevated,
                            contentColor = if (isPro) VoidemSecondaryAccent else VoidemPrimaryText
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = if (isPersian) "تغییر حالت ساده یا پیشرفته" else "Toggle Simple/Pro Mode",
                            tint = if (isPro) VoidemSecondaryAccent else VoidemSecondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPro) {
                                if (isPersian) "حالت نمایش: پیشرفته" else "Display Mode: Pro"
                            } else {
                                if (isPersian) "حالت نمایش: ساده و خلوت" else "Display Mode: Clean & Simple"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }

                    // 1. Live System Coherence & Metrics Summary Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VoidemStatCard(
                            title = if (isPersian) "هماهنگی هسته" else "Core Coherence",
                            value = if (isPersian) "${health.coherencePercent}٪" else "${health.coherencePercent}%",
                            subtext = if (isPersian) {
                                "${health.alignedSubsystems} از ${health.totalSubsystems} بخش همگام"
                            } else {
                                "${health.alignedSubsystems}/${health.totalSubsystems} Aligned"
                            },
                            icon = Icons.Default.CheckCircle,
                            accentColor = VoidemSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        VoidemStatCard(
                            title = if (isPersian) "عملکرد پایگاه داده" else "Database Speed",
                            value = if (isPersian) "${health.sqliteLatencyMicros} میکروثانیه" else "${health.sqliteLatencyMicros}μs",
                            subtext = if (isPersian) {
                                "کش ${health.cacheHitRatioPercent}٪ • باتری ${health.batteryPercent}٪"
                            } else {
                                "Cache ${health.cacheHitRatioPercent}% • ${health.batteryPercent}% Bat"
                            },
                            icon = Icons.Default.Bolt,
                            accentColor = VoidemPrimaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VoidemStatCard(
                            title = if (isPersian) "همگام‌سازی ابر" else "Cloud Status",
                            value = if (isPersian) health.cloudStatusLabelFa else health.cloudStatusLabelEn,
                            subtext = if (isPersian) {
                                if (health.isCloudSignedIn) "متصل به ابر" else "ذخیره محلی فعال"
                            } else {
                                health.cloudStatusBadge
                            },
                            icon = Icons.Default.CloudDone,
                            accentColor = if (health.isCloudSignedIn) VoidemSuccess else VoidemWarning,
                            modifier = Modifier.weight(1f)
                        )
                        VoidemStatCard(
                            title = if (isPersian) "مهارت و زمان‌بند" else "Skills & Workers",
                            value = if (isPersian) {
                                "${health.recordedSkillsCount} مهارت • ${health.activeSchedulesCount} فعال"
                            } else {
                                "${health.recordedSkillsCount} • ${health.activeSchedulesCount} Active"
                            },
                            subtext = if (isPersian) {
                                if (health.todayDigestExists) "گزارش امروز آماده" else "${health.obsidianNotesCount} یادداشت"
                            } else {
                                if (health.todayDigestExists) "Digest Ready" else "${health.obsidianNotesCount} Notes"
                            },
                            icon = Icons.Default.Schedule,
                            accentColor = VoidemNeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 2. Primary One-Tap Global Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRunTenSubsystemOmniSync,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_center_omni_sync_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "همگام‌سازی کامل" else "Full Omni-Sync",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Button(
                            onClick = onRunMasterHarmonizeVacuum,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_center_harmonize_vacuum_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSurfaceElevated,
                                contentColor = VoidemPrimaryText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VoidemSuccess, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "بهینه‌سازی حافظه" else "Optimize Storage",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    // 3. WorkManager Triggers & Daily Digest Shortcuts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenSkillSchedules,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_center_open_triggers_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSurfaceElevated,
                                contentColor = VoidemPrimaryText
                            )
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = VoidemPrimaryAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "زمان‌بندها (${health.activeSchedulesCount})" else "Triggers (${health.activeSchedulesCount})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Button(
                            onClick = onOpenTodayDigest,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_center_open_digest_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSurfaceElevated,
                                contentColor = VoidemPrimaryText
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null, tint = VoidemSuccess, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "گزارش روزانه" else "Daily Digest",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    // 4. Consolidated Cloud Sync + Google Sign-In Hub
                    CloudSyncAndAuthHubCard(
                        state = state,
                        cloudState = cloudState,
                        onAuthUserChanged = onAuthUserChanged,
                        onPushWorkspaceToCloud = onPushWorkspaceToCloud,
                        onAuthError = onAuthError,
                        onStopCloudListeners = onStopCloudListeners
                    )

                    // 5. Consolidated SAF ZIP Backup + Nightly WorkManager + Widget Sync
                    NativeAndroidSurfacesAndBackupCard(
                        state = state,
                        zipReport = zipReport,
                        nightlyState = nightlyState,
                        onExportZipToUri = onExportZipToUri,
                        onImportZipFromUri = onImportZipFromUri,
                        onToggleNightlySchedule = onToggleNightlySchedule,
                        onRunNightlyNow = onRunNightlyNow,
                        onRefreshAndroidWidget = onRefreshAndroidWidget,
                        onShareQuickSummary = onShareQuickSummary
                    )

                    // Collapsible Technical Integrity Details (SHA-256)
                    Surface(
                        onClick = { showTechDetails = !showTechDetails },
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isPersian) {
                                    if (showTechDetails) "بستن جزئیات فنی یکپارچگی" else "نمایش جزئیات فنی یکپارچگی"
                                } else {
                                    if (showTechDetails) "Hide Technical Digest" else "Show Technical Digest"
                                },
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                            AnimatedVisibility(visible = showTechDetails) {
                                Text(
                                    text = "SHA-256: ${health.sha256ShortHex} • ${state.workspaceIntegrityManifest.verifiedSubsystemsDigestSummary}",
                                    color = VoidemMutedText,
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
