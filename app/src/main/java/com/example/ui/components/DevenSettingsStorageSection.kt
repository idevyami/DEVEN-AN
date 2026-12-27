package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.automation.AccessibilityController
import com.example.automation.TeachModeRegistry
import com.example.data.DevenPersistenceManager
import com.example.models.FlushTimestampStatus
import com.example.models.LocalStorageStats
import com.example.models.PersistenceHealthSnapshot
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SAFE_DIAGNOSTIC_KEY_REGEX = Regex("[^A-Za-z0-9_.-]")

internal fun sanitizeDiagnosticKeyName(rawKey: String): String {
    return rawKey.substringAfterLast('/').substringAfterLast('\\')
        .replace(SAFE_DIAGNOSTIC_KEY_REGEX, "_")
        .trim('_')
        .take(48)
        .ifBlank { "unknown_key" }
}

internal fun buildDevenDiagnosticsText(
    isPersian: Boolean,
    isDarkTheme: Boolean,
    isProMode: Boolean,
    storageStats: LocalStorageStats,
    persistenceHealth: PersistenceHealthSnapshot
): String {
    val builtInApps = AccessibilityController.createDefaultInstalledAiApps()
    val calibratedCount = builtInApps.count { profile ->
        TeachModeRegistry.getSignatureForApp(profile).isUserCalibrated
    }
    val kimiDomain = if (DevenPersistenceManager.loadKimiUseInternationalDomain()) {
        "kimi.ai"
    } else {
        "kimi.com"
    }
    val sanitizedFailedKeys = persistenceHealth.failedKeys
        .take(5)
        .map(::sanitizeDiagnosticKeyName)
        .ifEmpty { listOf("none") }
        .joinToString(",")
    return buildString {
        appendLine("DEVEN Diagnostics")
        appendLine("version=${BuildConfig.VERSION_NAME} (sdk=${Build.VERSION.SDK_INT})")
        appendLine("locale=${if (isPersian) "fa-IR (RTL)" else "en-US (LTR)"} theme=${if (isDarkTheme) "dark" else "light"} proMode=$isProMode")
        appendLine("pendingIo=${storageStats.pendingWritesCount} pendingDebounced=${persistenceHealth.pendingDebouncedWritesCount} pendingSnapshot=${persistenceHealth.hasPendingSnapshot}")
        appendLine("failedKeys=${persistenceHealth.failedKeys.size} failedKeyNames=$sanitizedFailedKeys hasAnyIssue=${persistenceHealth.hasAnyIssue}")
        appendLine("lastFlushAtMs=${persistenceHealth.lastSuccessfulFlushAtMs} lastFlushAttemptAtMs=${persistenceHealth.lastFlushAttemptAtMs} lastFlushStatus=${persistenceHealth.lastFlushTimestampStatus.diagnosticToken} rollbackFailed=${persistenceHealth.lastFlushTimestampStatus == FlushTimestampStatus.ROLLBACK_FAILED} lastSnapshotPersistAtMs=${persistenceHealth.lastSuccessfulSnapshotPersistAtMs}")
        appendLine("kimiDomain=$kimiDomain calibratedSelectors=$calibratedCount/${builtInApps.size}")
    }.trim()
}

@Composable
internal fun DevenSettingsStorageSection(
    isPersian: Boolean,
    isDarkTheme: Boolean,
    isProMode: Boolean,
    storageStats: LocalStorageStats,
    persistenceHealth: PersistenceHealthSnapshot,
    onFlushWrites: () -> Unit,
    onRetryFailedWrites: (() -> Unit)?,
    onClearTempCache: () -> Unit
) {
    val context = LocalContext.current
    var diagnosticsCopied by remember { mutableStateOf(false) }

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

            val flushTimestampLabel = remember(
                persistenceHealth.lastSuccessfulFlushAtMs,
                persistenceHealth.pendingDebouncedWritesCount,
                isPersian
            ) {
                val base = if (persistenceHealth.lastSuccessfulFlushAtMs <= 0L) {
                    if (isPersian) "آخرین ذخیره موفق: هنوز ثبت نشده" else "Last successful flush: Not flushed yet"
                } else {
                    val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
                    val timeStr = fmt.format(Date(persistenceHealth.lastSuccessfulFlushAtMs))
                    if (isPersian) "آخرین ذخیره موفق: $timeStr" else "Last successful flush: $timeStr"
                }
                if (persistenceHealth.pendingDebouncedWritesCount > 0) {
                    if (isPersian) {
                        "$base (در صف: ${persistenceHealth.pendingDebouncedWritesCount})"
                    } else {
                        "$base (pending: ${persistenceHealth.pendingDebouncedWritesCount})"
                    }
                } else {
                    base
                }
            }
            Text(
                text = flushTimestampLabel,
                color = when {
                    persistenceHealth.pendingDebouncedWritesCount > 0 -> VoidemWarning
                    persistenceHealth.lastSuccessfulFlushAtMs > 0L -> VoidemSuccess
                    else -> VoidemSecondaryText
                },
                fontSize = 10.5.sp,
                fontFamily = MonoFontFamily,
                modifier = Modifier.testTag("settings_last_flush_text")
            )

            if (persistenceHealth.lastFlushTimestampStatus.isAbortedOrFailed) {
                val abortedLabel = when (persistenceHealth.lastFlushTimestampStatus) {
                    FlushTimestampStatus.ABORTED_CONCURRENT_WRITE -> if (isPersian) {
                        "ثبت زمان آخرین ذخیره لغو شد (نوشتن جدید پیش از تأیید وارد صف شد)"
                    } else {
                        "Latest flush timestamp aborted (new write queued before commit)"
                    }
                    FlushTimestampStatus.ROLLED_BACK_CONCURRENT_WRITE -> if (isPersian) {
                        "زمان آخرین ذخیره برگردانده شد (نوشتن جدید حین ثبت وارد صف شد)"
                    } else {
                        "Latest flush timestamp rolled back (new write arrived during commit)"
                    }
                    FlushTimestampStatus.ROLLBACK_FAILED -> if (isPersian) {
                        "بازگردانی زمان آخرین ذخیره روی دیسک ناموفق بود"
                    } else {
                        "Failed to roll back flush timestamp on disk"
                    }
                    FlushTimestampStatus.COMMIT_FAILED -> if (isPersian) {
                        "ثبت زمان آخرین ذخیره ناموفق بود (زمان تأییدشده قبلی حفظ شد)"
                    } else {
                        "Latest flush timestamp commit failed (previous confirmed time kept)"
                    }
                    else -> ""
                }
                if (abortedLabel.isNotEmpty()) {
                    val statusTint = if (
                        persistenceHealth.lastFlushTimestampStatus == FlushTimestampStatus.COMMIT_FAILED ||
                        persistenceHealth.lastFlushTimestampStatus == FlushTimestampStatus.ROLLBACK_FAILED
                    ) {
                        VoidemDanger
                    } else {
                        VoidemWarning
                    }
                    Text(
                        text = abortedLabel,
                        color = statusTint,
                        fontSize = 10.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.testTag("settings_flush_aborted_status_text")
                    )
                }
            }

            val snapshotTimestampLabel = remember(persistenceHealth.lastSuccessfulSnapshotPersistAtMs, isPersian) {
                if (persistenceHealth.lastSuccessfulSnapshotPersistAtMs <= 0L) {
                    if (isPersian) "آخرین اسنپ‌شات ران‌تایم: هنوز ذخیره نشده" else "Last runtime snapshot: Not persisted yet"
                } else {
                    val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
                    val timeStr = fmt.format(Date(persistenceHealth.lastSuccessfulSnapshotPersistAtMs))
                    if (isPersian) "آخرین اسنپ‌شات ران‌تایم: $timeStr" else "Last runtime snapshot: $timeStr"
                }
            }
            Text(
                text = snapshotTimestampLabel,
                color = when {
                    persistenceHealth.hasPendingSnapshot -> VoidemWarning
                    persistenceHealth.lastSuccessfulSnapshotPersistAtMs > 0L -> VoidemSuccess
                    else -> VoidemSecondaryText
                },
                fontSize = 10.5.sp,
                fontFamily = MonoFontFamily,
                modifier = Modifier.testTag("settings_last_snapshot_persist_text")
            )

            if (persistenceHealth.hasAnyIssue) {
                PersistenceWarningCard(
                    isPersian = isPersian,
                    persistenceHealth = persistenceHealth,
                    onRetryFailedWrites = onRetryFailedWrites
                )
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

            val copyAccent = if (diagnosticsCopied) VoidemSuccess else VoidemNeonCyan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val diagnosticsText = buildDevenDiagnosticsText(
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            isProMode = isProMode,
                            storageStats = storageStats,
                            persistenceHealth = persistenceHealth
                        )
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("DEVEN Diagnostics", diagnosticsText))
                        diagnosticsCopied = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_copy_diagnostics_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, copyAccent.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (diagnosticsCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = if (isPersian) "کپی گزارش تشخیصی" else "Copy diagnostics",
                        tint = copyAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (diagnosticsCopied) {
                            if (isPersian) "کپی شد" else "Copied Diagnostics"
                        } else {
                            if (isPersian) "کپی گزارش" else "Copy Diagnostics"
                        },
                        color = copyAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        val diagnosticsText = buildDevenDiagnosticsText(
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            isProMode = isProMode,
                            storageStats = storageStats,
                            persistenceHealth = persistenceHealth
                        )
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "DEVEN Diagnostics")
                            putExtra(Intent.EXTRA_TEXT, diagnosticsText)
                        }
                        val chooser = Intent.createChooser(
                            sendIntent,
                            if (isPersian) "اشتراک‌گذاری گزارش تشخیصی DEVEN" else "Share DEVEN Diagnostics"
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chooser)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_share_diagnostics_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = if (isPersian) "اشتراک‌گذاری گزارش تشخیصی" else "Share diagnostics",
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "اشتراک‌گذاری" else "Share Report",
                        color = VoidemPrimaryAccent,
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

@Composable
private fun PersistenceWarningCard(
    isPersian: Boolean,
    persistenceHealth: PersistenceHealthSnapshot,
    onRetryFailedWrites: (() -> Unit)?
) {
    val hasError = persistenceHealth.failedKeys.isNotEmpty() ||
        !persistenceHealth.lastSnapshotError.isNullOrBlank() ||
        !persistenceHealth.vaultWriteWarning.isNullOrBlank() ||
        !persistenceHealth.notebookLmWriteWarning.isNullOrBlank() ||
        persistenceHealth.hasTimestampPersistenceFailure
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
            if (persistenceHealth.lastFlushTimestampStatus == FlushTimestampStatus.ROLLBACK_FAILED) {
                Text(
                    text = if (isPersian) {
                        "• بازگردانی زمان آخرین ذخیره روی دیسک ناموفق بود؛ لطفاً ذخیره فوری را دوباره اجرا کنید."
                    } else {
                        "• Rolling back the flush timestamp on disk failed; run a manual flush to re-confirm durability."
                    },
                    color = VoidemPrimaryText,
                    fontSize = 10.5.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.testTag("settings_warning_rollback_failed_text")
                )
            } else if (persistenceHealth.lastFlushTimestampStatus == FlushTimestampStatus.COMMIT_FAILED) {
                Text(
                    text = if (isPersian) {
                        "• ثبت زمان آخرین ذخیره ناموفق بود (زمان تأییدشده قبلی حفظ شد)."
                    } else {
                        "• Committing the flush timestamp failed (previous confirmed timestamp preserved)."
                    },
                    color = VoidemPrimaryText,
                    fontSize = 10.5.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.testTag("settings_warning_commit_failed_text")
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
