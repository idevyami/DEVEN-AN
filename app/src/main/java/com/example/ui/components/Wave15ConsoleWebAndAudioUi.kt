package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.AudioRecorderState
import com.example.models.PendingConsoleAudio
import com.example.models.WebCitationSource
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemWarning

/**
 * Clickable Google Search Grounding web citation chips rendered underneath a Console reply.
 */
@Composable
fun ConsoleWebCitationsStrip(
    citations: List<WebCitationSource>,
    queries: List<String>,
    isPersian: Boolean,
    modifier: Modifier = Modifier
) {
    if (citations.isEmpty() && queries.isEmpty()) return
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("console_web_citations_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = if (isPersian) "منابع وب زنده" else "Live web sources",
                tint = VoidemSecondaryAccent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (isPersian) {
                    "منابع جستجوی زنده وب (${citations.size})"
                } else {
                    "Live Web Sources (${citations.size})"
                },
                style = MaterialTheme.typography.labelSmall,
                color = VoidemSecondaryAccent,
                fontWeight = FontWeight.Bold
            )
        }

        if (queries.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                queries.take(4).forEach { q ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "🔍 $q",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (citations.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                citations.forEachIndexed { idx, source ->
                    Surface(
                        onClick = {
                            com.example.nativeops.DevenSafeExternalActions.openWebUrlSafely(
                                context = context,
                                rawUrl = source.uri,
                                isPersian = isPersian
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("web_citation_chip_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = VoidemSecondaryAccent
                            )
                            Column(modifier = Modifier.width(148.dp)) {
                                Text(
                                    text = source.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (source.domain.isNotBlank()) {
                                    Text(
                                        text = source.domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = if (isPersian) "باز کردن منبع" else "Open source",
                                tint = VoidemSecondaryAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Action banner displayed under a Gemini 4 Audio Meeting Analysis reply allowing 1-tap
 * import of all extracted tasks into the active project or saving the summary to Obsidian Vault.
 */
@Composable
fun ConsoleExtractedTasksBanner(
    actionItems: List<String>,
    isPersian: Boolean,
    onAddAllTasksToProject: () -> Unit,
    onSaveSummaryToVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (actionItems.isEmpty()) return
    val cs = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("console_extracted_tasks_banner"),
        shape = RoundedCornerShape(12.dp),
        color = VoidemSuccess.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.PlaylistAddCheck,
                    contentDescription = if (isPersian) "کارهای استخراج‌شده از صوت" else "Extracted audio tasks",
                    tint = VoidemSuccess,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isPersian) {
                        "${actionItems.size} کار اجرایی از فایل صوتی استخراج شد"
                    } else {
                        "${actionItems.size} actionable tasks extracted from audio"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddAllTasksToProject,
                    colors = ButtonDefaults.buttonColors(containerColor = VoidemSuccess),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("audio_add_all_tasks_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "افزودن همه به پروژه" else "Add All Tasks",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onSaveSummaryToVault,
                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audio_save_vault_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkAdd,
                        contentDescription = null,
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "ذخیره در خزانه" else "Save Vault",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoidemPrimaryAccent
                    )
                }
            }
        }
    }
}

/**
 * Strip shown above the Nexus Console composer when recording a voice memo or when an
 * audio clip/file is attached and ready to send to Gemini 4.
 */
@Composable
fun ConsolePendingAudioAndRecorderStrip(
    recorderState: AudioRecorderState,
    pendingAudio: PendingConsoleAudio?,
    isPersian: Boolean,
    onStopRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onClearPendingAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme

    if (recorderState.isRecording) {
        val mins = recorderState.elapsedSec / 60
        val secs = recorderState.elapsedSec % 60
        val clock = "%02d:%02d".format(mins, secs)

        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("console_audio_recording_strip"),
            shape = RoundedCornerShape(12.dp),
            color = cs.errorContainer.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, cs.error.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(cs.error)
                    )
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = null,
                        tint = cs.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isPersian) "در حال ضبط یادداشت صوتی جلسه..." else "Recording voice memo...",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onErrorContainer
                        )
                        Text(
                            text = clock,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = cs.onErrorContainer.copy(alpha = 0.85f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onCancelRecording,
                        modifier = Modifier.testTag("audio_cancel_record_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (isPersian) "لغو ضبط" else "Cancel recording",
                            tint = cs.onErrorContainer
                        )
                    }
                    Button(
                        onClick = onStopRecording,
                        colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("audio_stop_record_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPersian) "پایان ضبط" else "Stop",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
        return
    }

    if (pendingAudio != null) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("console_pending_audio_strip"),
            shape = RoundedCornerShape(12.dp),
            color = VoidemWarning.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AudioFile,
                        contentDescription = null,
                        tint = VoidemWarning,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = pendingAudio.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val durText = if (pendingAudio.durationSec > 0) " • ${pendingAudio.durationSec}s" else ""
                        Text(
                            text = if (isPersian) {
                                "${pendingAudio.sizeKb}KB$durText • آماده خلاصه‌سازی و استخراج کار با Gemini 4"
                            } else {
                                "${pendingAudio.sizeKb}KB$durText • Ready for Gemini 4 summary & tasks"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onClearPendingAudio,
                    modifier = Modifier.testTag("clear_pending_audio_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = if (isPersian) "حذف فایل صوتی" else "Remove audio",
                        tint = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}
