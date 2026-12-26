package com.example.ui.screens

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DevenPersistenceManager
import com.example.data.PersistenceWriteStatus
import com.example.models.MainUiState
import com.example.models.NotebookLmSourceBundle
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel
import java.util.Locale

internal fun LazyListScope.archiveNotebookLmStudyItems(
    activeBundle: NotebookLmSourceBundle?,
    viewModel: MainViewModel,
    isPersian: Boolean,
    context: Context,
    clipboard: ClipboardManager,
    haptic: HapticFeedback,
    ttsInstance: TextToSpeech?,
    isTtsReady: Boolean,
    ttsInitFailed: Boolean,
    isSpeakingPodcast: Boolean,
    onSpeakingPodcastChange: (Boolean) -> Unit,
    ttsSpeechRate: Float,
    onSpeechRateChange: (Float) -> Unit
) {
    item {
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.compileFreshNotebookLmBundle()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("compile_notebooklm_bundle_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = VoidemNeonCyan,
                contentColor = VoidemOnAccent
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isPersian) {
                    "ساخت بسته خلاصه و پادکست جدید از پروژه"
                } else {
                    "Compile NotebookLM Bundle"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                fontFamily = AppFontFamily
            )
        }
    }

    activeBundle?.let { bundle ->
        item {
            val healthRevision by DevenPersistenceManager.healthRevision.collectAsStateWithLifecycle()
            val nlmWriteResult = remember(healthRevision) {
                DevenPersistenceManager.lastNotebookLmWriteResult
            }
            val badgeLabel = when {
                nlmWriteResult == null -> if (isPersian) "آماده" else "Ready"
                nlmWriteResult.isFullySucceeded -> if (isPersian) "ذخیره‌شده" else "Saved"
                nlmWriteResult.status == PersistenceWriteStatus.QUEUED -> if (isPersian) "در صف" else "Queued"
                nlmWriteResult.status == PersistenceWriteStatus.PARTIAL -> if (isPersian) "ذخیره ناقص" else "Partial"
                nlmWriteResult.status == PersistenceWriteStatus.FAILED -> if (isPersian) "خطای ذخیره" else "Failed"
                nlmWriteResult.metadataRequired && !nlmWriteResult.metadataSucceeded ->
                    if (isPersian) "خطای فهرست" else "Meta Warn"
                else -> if (isPersian) "آماده" else "Ready"
            }
            val badgeColor = when {
                nlmWriteResult == null || nlmWriteResult.isFullySucceeded -> VoidemSuccess
                nlmWriteResult.status == PersistenceWriteStatus.FAILED -> VoidemDanger
                else -> VoidemWarning
            }
            VoidemPanel(
                modifier = Modifier.fillMaxWidth(),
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
                                text = bundle.title,
                                color = VoidemPrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) {
                                    "${bundle.sourceCount} منبع • ${bundle.totalWords} کلمه • ${bundle.createdAt}"
                                } else {
                                    "${bundle.sourceCount} sources • ${bundle.totalWords} words • ${bundle.createdAt}"
                                },
                                color = VoidemNeonCyan,
                                fontSize = 10.5.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, badgeColor),
                            modifier = Modifier.testTag("notebooklm_write_status_badge")
                        ) {
                            Text(
                                text = badgeLabel,
                                color = badgeColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (nlmWriteResult != null && !nlmWriteResult.isFullySucceeded && nlmWriteResult.status != PersistenceWriteStatus.QUEUED) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "ذخیره دیسک کامل نشد (${nlmWriteResult.succeededCount}/${nlmWriteResult.requestedCount} فایل)."
                                } else {
                                    "Disk save incomplete (${nlmWriteResult.succeededCount}/${nlmWriteResult.requestedCount} files)."
                                },
                                color = badgeColor,
                                fontSize = 10.5.sp,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { viewModel.retryFailedPersistenceWrites() },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("notebooklm_retry_write_button"),
                                border = BorderStroke(1.dp, badgeColor),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "تلاش مجدد" else "Retry",
                                    color = badgeColor,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = VoidemWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) {
                                "سناریوی پادکست صوتی (Audio Overview):"
                            } else {
                                "Audio Overview Podcast Prompt:"
                            },
                            color = VoidemWarning,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(VoidemSurfaceElevated)
                            .border(1.dp, VoidemWarning.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = bundle.podcastBriefingPrompt,
                            color = VoidemPrimaryText,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(VoidemSurfaceElevated)
                            .border(
                                1.dp,
                                if (isSpeakingPodcast) VoidemSuccess else VoidemWarning.copy(alpha = 0.4f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (isSpeakingPodcast) {
                                    val stopFailed = try {
                                        ttsInstance?.stop() == TextToSpeech.ERROR
                                    } catch (e: Exception) {
                                        Log.w("ArchiveNlmTts", "Failed to stop TTS playback", e)
                                        true
                                    }
                                    onSpeakingPodcastChange(false)
                                    viewModel.notifyBanner(
                                        if (stopFailed) {
                                            if (isPersian) "پخش متوقف شد (موتور صوتی پاسخ نداد)." else "Playback reset (TTS engine did not confirm stop)."
                                        } else {
                                            if (isPersian) "پخش صوتی پادکست متوقف شد." else "Podcast audio playback stopped."
                                        }
                                    )
                                } else {
                                    val engine = ttsInstance
                                    val outcome = try {
                                        if (engine == null || !isTtsReady || ttsInitFailed) {
                                            resolveVaultPodcastStartOutcome(
                                                engineAvailable = engine != null,
                                                isEngineReady = isTtsReady,
                                                initFailed = ttsInitFailed
                                            )
                                        } else {
                                            val targetLocale = if (isPersian) Locale.forLanguageTag("fa-IR") else Locale.US
                                            val langResult = engine.setLanguage(targetLocale)
                                            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                                                resolveVaultPodcastStartOutcome(
                                                    engineAvailable = true,
                                                    isEngineReady = true,
                                                    initFailed = false,
                                                    languageResult = langResult
                                                )
                                            } else {
                                                engine.setSpeechRate(ttsSpeechRate)
                                                val speakResult = engine.speak(
                                                    "${bundle.title}. ${bundle.podcastBriefingPrompt}",
                                                    TextToSpeech.QUEUE_FLUSH,
                                                    null,
                                                    "nlm_podcast_${bundle.id}"
                                                )
                                                resolveVaultPodcastStartOutcome(
                                                    engineAvailable = true,
                                                    isEngineReady = true,
                                                    initFailed = false,
                                                    languageResult = langResult,
                                                    speakResult = speakResult
                                                )
                                            }
                                        }
                                    } catch (e: Exception) {
                                        Log.w("ArchiveNlmTts", "Failed to start TTS podcast", e)
                                        VaultPodcastStartOutcome.SPEAK_FAILED
                                    }

                                    when (outcome) {
                                        VaultPodcastStartOutcome.STARTED -> {
                                            onSpeakingPodcastChange(true)
                                            viewModel.notifyBanner(
                                                if (isPersian) "در حال پخش صوتی خلاصه پادکست (${ttsSpeechRate}x)..." else "Playing Podcast Audio Overview (${ttsSpeechRate}x)..."
                                            )
                                        }
                                        VaultPodcastStartOutcome.NOT_READY -> {
                                            onSpeakingPodcastChange(false)
                                            viewModel.notifyBanner(
                                                if (isPersian) "موتور صوتی هنوز در حال آماده‌سازی است؛ لحظه‌ای دیگر دوباره تلاش کنید." else "Text-to-speech engine is still initializing; please try again shortly."
                                            )
                                        }
                                        VaultPodcastStartOutcome.INIT_FAILED -> {
                                            onSpeakingPodcastChange(false)
                                            viewModel.notifyBanner(
                                                if (isPersian) "موتور صوتی دستگاه در دسترس نیست." else "Device text-to-speech engine is unavailable."
                                            )
                                        }
                                        VaultPodcastStartOutcome.LANGUAGE_UNAVAILABLE -> {
                                            onSpeakingPodcastChange(false)
                                            viewModel.notifyBanner(
                                                if (isPersian) "بسته صوتی فارسی روی این دستگاه نصب نیست." else "Selected voice language pack is not installed on this device."
                                            )
                                        }
                                        VaultPodcastStartOutcome.SPEAK_FAILED -> {
                                            onSpeakingPodcastChange(false)
                                            viewModel.notifyBanner(
                                                if (isPersian) "شروع پخش صوتی پادکست ناموفق بود." else "Failed to start podcast audio playback."
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("play_podcast_tts_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSpeakingPodcast) VoidemSuccess else VoidemWarning,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeakingPodcast) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = if (isPersian) "پخش یا توقف پادکست" else "Play or Stop Podcast Audio",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSpeakingPodcast) {
                                    if (isPersian) "توقف پخش صوتی" else "Stop Audio"
                                } else {
                                    if (isPersian) "پخش صوتی پادکست" else "Listen Now (TTS)"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(1.0f, 1.25f, 1.5f).forEach { speed ->
                                val sel = ttsSpeechRate == speed
                                FilterChip(
                                    selected = sel,
                                    onClick = {
                                        onSpeechRateChange(speed)
                                        if (isTtsReady && ttsInstance != null) {
                                            val rateFailed = try {
                                                ttsInstance.setSpeechRate(speed) == TextToSpeech.ERROR
                                            } catch (e: Exception) {
                                                Log.w("ArchiveNlmTts", "Failed to set TTS speech rate", e)
                                                true
                                            }
                                            if (rateFailed) {
                                                viewModel.notifyBanner(
                                                    if (isPersian) "تغییر سرعت پخش روی موتور صوتی انجام نشد." else "Could not update speech rate on TTS engine."
                                                )
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = "${speed}x",
                                            fontSize = 10.sp,
                                            fontFamily = MonoFontFamily,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VoidemWarning.copy(alpha = 0.25f),
                                        selectedLabelColor = VoidemWarning
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = VoidemBorderSubtle)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isPersian) {
                            "سند تجمیع‌شده آماده بارگذاری در NotebookLM:"
                        } else {
                            "Compiled Grounding Document:"
                        },
                        color = VoidemNeonCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(VoidemSurfaceElevated)
                            .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = bundle.compiledDocument,
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily,
                            lineHeight = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(bundle.compiledDocument))
                                viewModel.notifyBanner(
                                    if (isPersian) "بسته منبع NotebookLM کپی شد." else "NotebookLM source bundle copied."
                                )
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, VoidemNeonCyan)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = VoidemNeonCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "کپی سند مرجع" else "Copy Source",
                                color = VoidemNeonCyan,
                                fontSize = 11.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(bundle.podcastBriefingPrompt))
                                viewModel.notifyBanner(
                                    if (isPersian) "پرامپت پادکست کپی شد." else "Audio Overview prompt copied."
                                )
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, VoidemWarning)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = VoidemWarning,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPersian) "کپی پرامپت پادکست" else "Copy Podcast",
                                color = VoidemWarning,
                                fontSize = 11.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                DevenPersistenceManager.shareTextArtifact(
                                    context = context,
                                    title = bundle.title,
                                    content = "${bundle.podcastBriefingPrompt}\n\n${bundle.compiledDocument}"
                                )
                            },
                            border = BorderStroke(1.dp, VoidemPrimaryAccent)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = if (isPersian) "اشتراک‌گذاری در NotebookLM" else "Share to NotebookLM",
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.archiveHybridStorageTiersItem(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    context: Context,
    haptic: HapticFeedback
) {
    item {
        VoidemExpandableProSection(
            titleFa = "همگام‌سازی ۳ لایه حافظه و پشتیبان‌گیری چک‌پوینت‌ها",
            titleEn = "3-Tier Hybrid Storage Sync & Checkpoint Snapshots",
            isPersian = isPersian,
            accentColor = VoidemWarning,
            badgeText = "3 TIERS • ${state.checkpointSnapshots.size} CKPT"
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VoidemPanel(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = VoidemWarning
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        state.storageTiers.forEach { tier ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VoidemSurfaceElevated)
                                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPersian) tier.nameFa else tier.nameEn,
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (isPersian) tier.detailsFa else tier.detailsEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp
                                    )
                                }
                                val tierColor = when {
                                    tier.status.contains("ERROR", ignoreCase = true) ||
                                        tier.status.contains("FAIL", ignoreCase = true) -> VoidemDanger
                                    tier.status.contains("PARTIAL", ignoreCase = true) ||
                                        tier.status.contains("SYNCING", ignoreCase = true) ||
                                        tier.status.contains("در حال") -> VoidemWarning
                                    else -> VoidemSuccess
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = tierColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, tierColor)
                                ) {
                                    Text(
                                        text = tier.status,
                                        color = tierColor,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.syncAllHybridStorageTiers()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sync_hybrid_tiers_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemWarning,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Sync, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) {
                                    "همگام‌سازی هر ۳ لایه حافظه"
                                } else {
                                    "Sync All 3 Storage Tiers"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }

                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("codebase_checkpoint_snapshot_panel"),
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
                                    "ثبت اسنپ‌شات وضعیت پیشرفت پروژه و تست‌ها"
                                } else {
                                    "Persisted phase checkpoints & verified test status"
                                },
                                color = VoidemSecondaryText,
                                fontSize = 10.5.sp,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { viewModel.captureExecutionCheckpointSnapshot() },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("capture_checkpoint_snapshot_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSuccess,
                                    contentColor = VoidemOnAccent
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "ثبت چک‌پوینت جدید" else "Capture Checkpoint",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        state.checkpointSnapshots.take(3).forEach { ckpt ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VoidemSurfaceElevated)
                                    .border(1.dp, VoidemSuccess.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                                    .padding(9.dp)
                            ) {
                                Text(
                                    text = if (isPersian) ckpt.phaseTitleFa else ckpt.phaseTitleEn,
                                    color = VoidemPrimaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${ckpt.buildStatusBadge} • ${ckpt.timestamp}",
                                    color = VoidemSuccess,
                                    fontSize = 9.5.sp,
                                    fontFamily = MonoFontFamily
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = {
                                        DevenPersistenceManager.shareTextArtifact(
                                            context = context,
                                            title = ckpt.phaseTitleEn,
                                            content = ckpt.markdownReport
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("share_checkpoint_${ckpt.id}"),
                                    border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "اشتراک‌گذاری گزارش مارک‌داون" else "Export Markdown Report",
                                        color = VoidemPrimaryAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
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
