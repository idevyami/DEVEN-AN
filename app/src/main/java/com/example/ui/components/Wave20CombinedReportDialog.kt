package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.models.CombinedReportConfig
import com.example.models.ObsidianVaultNote
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Wave20CombinedReportDialog(
    vaultNotes: List<ObsidianVaultNote>,
    isPersian: Boolean,
    buildPreviewMarkdown: (CombinedReportConfig) -> String,
    onExport: suspend (CombinedReportConfig, asPdf: Boolean) -> Result<File>,
    onShareFile: (File, isPdf: Boolean) -> Boolean,
    onSaveToVault: (CombinedReportConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf(CombinedReportConfig()) }
    var isExporting by remember { mutableStateOf(false) }
    var lastExported by remember { mutableStateOf<Pair<File, Boolean>?>(null) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val previewMarkdown = remember(config, vaultNotes) {
        buildPreviewMarkdown(config)
    }
    val dir = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides dir) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 580.dp)
                    .testTag("wave20_combined_report_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Summarize,
                                contentDescription = if (isPersian) "گزارش ترکیبی" else "Combined Report",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isPersian) "گزارش ترکیبی پروژه و خزانه" else "Combined Project & Vault Report",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("combined_report_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isPersian) "بستن" else "Close"
                            )
                        }
                    }

                    ReportToggleRow(
                        checked = config.includeTasksSummary,
                        label = if (isPersian) "خلاصه پروژه و تسک‌ها" else "Project Tasks Summary",
                        tag = "report_toggle_tasks",
                        onToggle = { config = config.copy(includeTasksSummary = it) }
                    )
                    ReportToggleRow(
                        checked = config.includeFocusMetrics,
                        label = if (isPersian) "آمار جلسات تمرکز و پومودورو" else "Focus & Pomodoro Telemetry",
                        tag = "report_toggle_focus",
                        onToggle = { config = config.copy(includeFocusMetrics = it) }
                    )
                    ReportToggleRow(
                        checked = config.includeSelectedVaultNotes,
                        label = if (isPersian) "یادداشت‌های منتخب خزانه" else "Selected Vault Notes",
                        tag = "report_toggle_vault",
                        onToggle = { config = config.copy(includeSelectedVaultNotes = it) }
                    )
                    if (config.includeSelectedVaultNotes && vaultNotes.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            vaultNotes.take(6).forEach { note ->
                                val selected = note.id in config.selectedNoteIds
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) config.selectedNoteIds - note.id
                                        else config.selectedNoteIds + note.id
                                        config = config.copy(selectedNoteIds = next)
                                    },
                                    label = {
                                        Text(
                                            text = note.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("report_note_chip_${note.id}")
                                )
                            }
                        }
                    }
                    ReportToggleRow(
                        checked = config.includePinnedAiHistory,
                        label = if (isPersian) "سوابق مهم هوش مصنوعی و دیباگ" else "Pinned AI & Debug History",
                        tag = "report_toggle_history",
                        onToggle = { config = config.copy(includePinnedAiHistory = it) }
                    )

                    Text(
                        text = if (isPersian) "پیش‌نمایش Markdown" else "Markdown Preview",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 100.dp, max = 180.dp)
                    ) {
                        Text(
                            text = previewMarkdown.take(1800),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                                .testTag("combined_report_preview_text")
                        )
                    }

                    statusText?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("combined_report_status_text")
                        )
                    }

                    if (isExporting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = if (isPersian) "در حال تولید گزارش..." else "Generating report...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isExporting,
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val res = onExport(config, true)
                                    isExporting = false
                                    res.onSuccess { file ->
                                        lastExported = file to true
                                        statusText = if (isPersian) "فایل PDF ساخته شد: ${file.name}" else "PDF ready: ${file.name}"
                                    }.onFailure { err ->
                                        statusText = err.localizedMessage ?: "Export failed"
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("combined_report_export_pdf_btn")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = if (isPersian) "خروجی PDF" else "Export PDF")
                            Spacer(Modifier.size(4.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            enabled = !isExporting,
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val res = onExport(config, false)
                                    isExporting = false
                                    res.onSuccess { file ->
                                        lastExported = file to false
                                        statusText = if (isPersian) "فایل Markdown ساخته شد: ${file.name}" else "Markdown ready: ${file.name}"
                                    }.onFailure { err ->
                                        statusText = err.localizedMessage ?: if (isPersian) "خروجی ناموفق بود" else "Export failed"
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("combined_report_export_md_btn")
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = if (isPersian) "خروجی Markdown" else "Export Markdown")
                            Spacer(Modifier.size(4.dp))
                            Text("MD")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveToVault(config)
                                statusText = if (isPersian) "در خزانه دانش ذخیره شد." else "Saved to Knowledge Vault."
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("combined_report_save_vault_btn")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = if (isPersian) "ذخیره در خزانه" else "Save to Vault")
                            Spacer(Modifier.size(4.dp))
                            Text(if (isPersian) "ذخیره در خزانه" else "Save to Vault")
                        }
                        lastExported?.let { (file, isPdf) ->
                            OutlinedButton(
                                onClick = {
                                    val ok = onShareFile(file, isPdf)
                                    if (!ok) {
                                        statusText = if (isPersian) "اشتراک‌گذاری در دسترس نیست." else "Share sheet unavailable."
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("combined_report_share_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = if (isPersian) "اشتراک‌گذاری گزارش" else "Share report")
                                Spacer(Modifier.size(4.dp))
                                Text(if (isPersian) "اشتراک‌گذاری" else "Share")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportToggleRow(
    checked: Boolean,
    label: String,
    tag: String,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag(tag)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}
