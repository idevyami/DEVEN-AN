package com.example.ui.screens

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.ObsidianVaultNote
import com.example.models.VaultNoteVersionSnapshot
import com.example.ui.components.DevenMinimalPillTabBar
import com.example.ui.components.DevenRichMarkdownText
import com.example.ui.components.InteractiveZoomableKnowledgeGraphCard
import com.example.ui.components.LiveNotebookLmAiCard
import com.example.ui.components.MinimalPillTabItem
import com.example.ui.components.NativeAndroidSurfacesAndBackupCard
import com.example.ui.components.VaultRagAndEnrichCard
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemScreenGuideBanner
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel
import kotlin.math.hypot

@Composable
fun ArchiveKnowledgeVaultScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    val zipBackupReport by viewModel.zipBackupReport.collectAsStateWithLifecycle()
    val nightlyState by viewModel.nightlyMaintenanceState.collectAsStateWithLifecycle()
    val graphAutoLinkState by viewModel.knowledgeGraphAutoLinkState.collectAsStateWithLifecycle()
    val vaultEnrichmentState by viewModel.vaultEnrichmentState.collectAsStateWithLifecycle()
    val activeDualDiff by viewModel.activeDualDiff.collectAsStateWithLifecycle()
    val isCombinedReportOpen by viewModel.isCombinedReportDialogOpen.collectAsStateWithLifecycle()
    val displayDensityMode by viewModel.displayDensityMode.collectAsStateWithLifecycle()
    val spacing = com.example.ui.theme.rememberDevenSpacingTokens(displayDensityMode)
    val isPersian = state.isPersian
    val isPro = L.isAdvancedProMode
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var selectedVaultTab by remember { mutableIntStateOf(0) }
    var selectedVaultFolderFilter by remember { mutableStateOf("ALL") }
    var isMarkdownPreviewMode by remember { mutableStateOf(true) }
    var newNoteTitle by remember { mutableStateOf("") }
    var newNoteBody by remember { mutableStateOf("") }
    var newNoteTags by remember { mutableStateOf("#deven/vault #architecture") }
    var diffRestoreTargetSnapshot by remember { mutableStateOf<VaultNoteVersionSnapshot?>(null) }

    var isSpeakingPodcast by remember { mutableStateOf(false) }
    var ttsSpeechRate by remember { mutableFloatStateOf(1.0f) }
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }
    var ttsInitFailed by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    DisposableEffect(selectedVaultTab, context) {
        if (!shouldInitializeVaultTts(selectedVaultTab)) {
            isSpeakingPodcast = false
            isTtsReady = false
            ttsInitFailed = false
            ttsInstance = null
            onDispose { }
        } else {
            var disposed = false
            var engine: TextToSpeech? = null
            try {
                engine = TextToSpeech(context) { status ->
                    mainHandler.post {
                        if (disposed || ttsInstance !== engine) return@post
                        if (status == TextToSpeech.SUCCESS) {
                            isTtsReady = true
                            ttsInitFailed = false
                            engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {
                                    mainHandler.post {
                                        if (!disposed && ttsInstance === engine) {
                                            isSpeakingPodcast = true
                                        }
                                    }
                                }

                                override fun onDone(utteranceId: String?) {
                                    mainHandler.post {
                                        if (!disposed && ttsInstance === engine) {
                                            isSpeakingPodcast = false
                                        }
                                    }
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    mainHandler.post {
                                        if (!disposed && ttsInstance === engine) {
                                            isSpeakingPodcast = false
                                            viewModel.notifyBanner(
                                                if (viewModel.uiState.value.isPersian) {
                                                    "خطا در پخش صوتی پادکست."
                                                } else {
                                                    "Podcast audio playback failed."
                                                }
                                            )
                                        }
                                    }
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    mainHandler.post {
                                        if (!disposed && ttsInstance === engine) {
                                            isSpeakingPodcast = false
                                            viewModel.notifyBanner(
                                                if (viewModel.uiState.value.isPersian) {
                                                    "خطا در پخش صوتی پادکست (کد $errorCode)."
                                                } else {
                                                    "Podcast audio playback failed (code $errorCode)."
                                                }
                                            )
                                        }
                                    }
                                }
                            })
                        } else {
                            isTtsReady = false
                            ttsInitFailed = true
                            isSpeakingPodcast = false
                        }
                    }
                }
                ttsInstance = engine
            } catch (e: Exception) {
                Log.w("ArchiveVaultTts", "Failed to initialize TextToSpeech engine", e)
                ttsInstance = null
                isTtsReady = false
                ttsInitFailed = true
                isSpeakingPodcast = false
                viewModel.notifyBanner(
                    if (isPersian) "موتور خوانش صوتی (TTS) روی این دستگاه در دسترس نیست."
                    else "Text-to-Speech engine is unavailable on this device."
                )
            }
            onDispose {
                disposed = true
                isSpeakingPodcast = false
                isTtsReady = false
                ttsInitFailed = false
                if (ttsInstance === engine) {
                    ttsInstance = null
                }
                try {
                    engine?.stop()
                    engine?.shutdown()
                } catch (e: Exception) {
                    Log.w("ArchiveVaultTts", "Failed to shut down TTS engine", e)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, ttsInstance) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && isSpeakingPodcast) {
                try {
                    ttsInstance?.stop()
                } catch (e: Exception) {
                    Log.w("ArchiveVaultTts", "Failed to stop TTS on lifecycle stop", e)
                } finally {
                    isSpeakingPodcast = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activeNote = remember(state.obsidianNotes, state.activeObsidianNoteId) {
        state.obsidianNotes.firstOrNull { it.id == state.activeObsidianNoteId }
            ?: state.obsidianNotes.firstOrNull()
    }

    val activeBundle = remember(state.notebookBundles, state.activeNotebookBundleId) {
        state.notebookBundles.firstOrNull { it.id == state.activeNotebookBundleId }
            ?: state.notebookBundles.firstOrNull()
    }

    activeDualDiff?.let { diff ->
        val restoreTarget = diffRestoreTargetSnapshot
        com.example.ui.components.Wave20DualDiffDialog(
            diff = diff,
            isPersian = isPersian,
            onDismiss = {
                diffRestoreTargetSnapshot = null
                viewModel.closeDualDiff()
            },
            onRestoreLeftVersion = restoreTarget?.let { snap ->
                {
                    viewModel.restoreVaultNoteFromSnapshot(snap)
                    diffRestoreTargetSnapshot = null
                    viewModel.closeDualDiff()
                }
            }
        )
    }

    if (isCombinedReportOpen) {
        com.example.ui.components.Wave20CombinedReportDialog(
            vaultNotes = state.obsidianNotes,
            isPersian = isPersian,
            buildPreviewMarkdown = { cfg -> viewModel.buildCombinedReportMarkdown(cfg) },
            onExport = { cfg, asPdf -> viewModel.exportCombinedReport(context, cfg, asPdf) },
            onShareFile = { file, isPdf -> viewModel.shareExportedFile(context, file, isPdf) },
            onSaveToVault = { cfg -> viewModel.saveCombinedReportToVault(cfg) },
            onDismiss = { viewModel.closeCombinedReportDialog() }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("archive_knowledge_vault_list"),
        contentPadding = PaddingValues(spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap)
    ) {
        item {
            VoidemScreenGuideBanner(
                titleFa = "خزانه دانش و یادداشت",
                titleEn = "Knowledge Vault & Notes",
                subtitleFa = "یادداشت‌ها و مستندات پروژه را در گراف دانش مرور کنید و بسته‌های مطالعه بسازید.",
                subtitleEn = "Browse connected project notes and export structured research bundles.",
                isPersian = isPersian,
                accentColor = VoidemWarning,
                icon = Icons.AutoMirrored.Filled.LibraryBooks
            )
        }

        item {
            val vaultPillTabs = remember(isPersian) {
                listOf(
                    MinimalPillTabItem(
                        id = "vault_0",
                        label = if (isPersian) "یادداشت‌ها و گراف" else "Notes & Graph",
                        icon = Icons.Default.Hub,
                        testTag = "vault_subtab_0"
                    ),
                    MinimalPillTabItem(
                        id = "vault_1",
                        label = if (isPersian) "خلاصه‌ساز و پادکست" else "Study Studio",
                        icon = Icons.Default.RecordVoiceOver,
                        testTag = "vault_subtab_1"
                    )
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    DevenMinimalPillTabBar(
                        tabs = vaultPillTabs,
                        selectedIndex = selectedVaultTab,
                        isDarkTheme = state.isDarkTheme,
                        onSelectIndex = { selectedVaultTab = it }
                    )
                }
                androidx.compose.material3.FilterChip(
                    selected = spacing.isCompact,
                    onClick = { viewModel.toggleDisplayDensityMode() },
                    label = {
                        Text(
                            text = if (isPersian) "فشرده" else "Compact",
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("vault_compact_density_toggle")
                )
            }
        }

        if (selectedVaultTab == 0) {
            item {
                VaultRagAndEnrichCard(
                    viewModel = viewModel,
                    pipelineState = livePipelineState,
                    isPersian = isPersian,
                    onSelectNoteByTitle = { title ->
                        val matched = state.obsidianNotes.firstOrNull {
                            it.title.equals(title, ignoreCase = true) ||
                                it.title.contains(title, ignoreCase = true)
                        }
                        if (matched != null) {
                            viewModel.selectObsidianNote(matched.id)
                        }
                    }
                )
            }
            item {
                InteractiveZoomableKnowledgeGraphCard(
                    state = state,
                    onNavigateToScreen = { targetScreen -> viewModel.selectScreen(targetScreen) },
                    autoLinkState = graphAutoLinkState,
                    onRunAiAutoLink = { viewModel.runKnowledgeGraphAiAutoLink() },
                    onSelectNoteById = { noteId -> viewModel.selectObsidianNote(noteId) }
                )
            }

            item {
                NativeAndroidSurfacesAndBackupCard(
                    state = state,
                    zipReport = zipBackupReport,
                    nightlyState = nightlyState,
                    onExportZipToUri = { uri -> viewModel.exportVaultToZipUri(context, uri) },
                    onImportZipFromUri = { uri -> viewModel.importVaultFromZipUri(context, uri) },
                    onToggleNightlySchedule = { enabled -> viewModel.toggleNightlyWorkManager(context, enabled) },
                    onRunNightlyNow = { viewModel.runNightlyWorkManagerNow(context) },
                    onRefreshAndroidWidget = { viewModel.refreshAndroidHomeWidget(context) },
                    onShareQuickSummary = {
                        val markdown = viewModel.buildShareableWorkspaceMarkdown()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                if (isPersian) "گزارش فضای کار DEVEN" else "DEVEN Workspace Summary"
                            )
                            putExtra(Intent.EXTRA_TEXT, markdown)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    intent,
                                    if (isPersian) "اشتراک‌گذاری گزارش فضای کار" else "Share Workspace Summary"
                                )
                            )
                        }.onFailure {
                            viewModel.notifyBanner(
                                if (isPersian) "اشتراک‌گذاری روی این دستگاه در دسترس نیست." else "Share sheet is unavailable on this device."
                            )
                        }
                    }
                )
            }

            archiveObsidianSearchAndDiagnosticsItems(
                state = state,
                viewModel = viewModel,
                isPersian = isPersian,
                clipboard = clipboard
            )

            archiveObsidianEditorAndBackupItems(
                state = state,
                viewModel = viewModel,
                activeNote = activeNote,
                isPersian = isPersian,
                isPro = isPro,
                context = context,
                clipboard = clipboard,
                haptic = haptic,
                selectedVaultFolderFilter = selectedVaultFolderFilter,
                onSelectVaultFolderFilter = { selectedVaultFolderFilter = it },
                isMarkdownPreviewMode = isMarkdownPreviewMode,
                onToggleMarkdownPreviewMode = { isMarkdownPreviewMode = !isMarkdownPreviewMode },
                newNoteTitle = newNoteTitle,
                onNewNoteTitleChange = { newNoteTitle = it },
                newNoteBody = newNoteBody,
                onNewNoteBodyChange = { newNoteBody = it },
                newNoteTags = newNoteTags,
                onNewNoteTagsChange = { newNoteTags = it },
                vaultEnrichmentState = vaultEnrichmentState,
                onCompareSnapshotWithRestore = { note, snap ->
                    diffRestoreTargetSnapshot = snap
                    viewModel.openDualDiff(
                        leftTitle = "${snap.title} (${snap.savedAtLabel})",
                        leftText = snap.markdownBody,
                        rightTitle = "${note.title} (Current)",
                        rightText = note.markdownBody
                    )
                },
                isCompactDensity = spacing.isCompact
            )
        } else {
            item {
                LiveNotebookLmAiCard(
                    viewModel = viewModel,
                    pipelineState = livePipelineState,
                    isPersian = isPersian
                )
            }
            archiveNotebookLmStudyItems(
                activeBundle = activeBundle,
                viewModel = viewModel,
                isPersian = isPersian,
                context = context,
                clipboard = clipboard,
                haptic = haptic,
                ttsInstance = ttsInstance,
                isTtsReady = isTtsReady,
                ttsInitFailed = ttsInitFailed,
                isSpeakingPodcast = isSpeakingPodcast,
                onSpeakingPodcastChange = { isSpeakingPodcast = it },
                ttsSpeechRate = ttsSpeechRate,
                onSpeechRateChange = { ttsSpeechRate = it }
            )
        }

        archiveHybridStorageTiersItem(
            state = state,
            viewModel = viewModel,
            isPersian = isPersian,
            context = context,
            haptic = haptic
        )
    }
}

internal fun shouldInitializeVaultTts(selectedVaultTab: Int): Boolean = selectedVaultTab == 1

internal enum class VaultPodcastStartOutcome {
    STARTED,
    INIT_FAILED,
    NOT_READY,
    LANGUAGE_UNAVAILABLE,
    SPEAK_FAILED
}

internal fun resolveVaultPodcastStartOutcome(
    engineAvailable: Boolean,
    isEngineReady: Boolean,
    initFailed: Boolean,
    languageResult: Int = TextToSpeech.LANG_AVAILABLE,
    speakResult: Int = TextToSpeech.SUCCESS
): VaultPodcastStartOutcome = when {
    !engineAvailable || initFailed -> VaultPodcastStartOutcome.INIT_FAILED
    !isEngineReady -> VaultPodcastStartOutcome.NOT_READY
    languageResult == TextToSpeech.LANG_MISSING_DATA ||
        languageResult == TextToSpeech.LANG_NOT_SUPPORTED -> VaultPodcastStartOutcome.LANGUAGE_UNAVAILABLE
    speakResult != TextToSpeech.SUCCESS -> VaultPodcastStartOutcome.SPEAK_FAILED
    else -> VaultPodcastStartOutcome.STARTED
}

@Composable
internal fun ObsidianConstellationGraphCard(
    notes: List<ObsidianVaultNote>,
    activeNoteId: String,
    isPersian: Boolean,
    onSelectNote: (String) -> Unit,
    onConnectBidirectionalWikiLink: (String, String) -> Unit
) {
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    val activeNote = remember(notes, activeNoteId) {
        notes.firstOrNull { it.id == activeNoteId } ?: notes.firstOrNull()
    }
    val candidateTargetNote = remember(notes, activeNote) {
        notes.firstOrNull {
            it.id != activeNote?.id && !(activeNote?.wikiLinks?.contains(it.title) ?: false)
        } ?: notes.firstOrNull { it.id != activeNote?.id }
    }

    VoidemPanel(
        modifier = Modifier.fillMaxWidth(),
        accentColor = VoidemSecondaryAccent
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPersian) {
                        "گراف تعاملی Obsidian (بزرگ‌نمایی و پیوند دوطرفه [[WikiLink]]):"
                    } else {
                        "Interactive Obsidian Graph (Zoom & Bidirectional [[WikiLink]]):"
                    },
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1.0f to "1x", 1.35f to "1.4x", 1.7f to "1.7x").forEach { (scaleVal, label) ->
                        val activeZoom = zoomScale == scaleVal
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { zoomScale = scaleVal },
                            shape = RoundedCornerShape(6.dp),
                            color = if (activeZoom) VoidemPrimaryAccent.copy(alpha = 0.22f) else VoidemSurfaceElevated,
                            border = BorderStroke(1.dp, if (activeZoom) VoidemPrimaryAccent else VoidemBorderSubtle)
                        ) {
                            Text(
                                text = label,
                                color = if (activeZoom) VoidemPrimaryAccent else VoidemMutedText,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(185.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VoidemSurfaceElevated)
                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(12.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(notes, zoomScale) {
                            detectTapGestures { tapOffset ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val cx = w * 0.5f
                                val cy = h * 0.5f
                                val tapped = notes.minByOrNull { n ->
                                    val sx = cx + (n.graphX * w - cx) * zoomScale
                                    val sy = cy + (n.graphY * h - cy) * zoomScale
                                    hypot(sx - tapOffset.x, sy - tapOffset.y)
                                }
                                if (tapped != null) {
                                    val sx = cx + (tapped.graphX * w - cx) * zoomScale
                                    val sy = cy + (tapped.graphY * h - cy) * zoomScale
                                    val dist = hypot(sx - tapOffset.x, sy - tapOffset.y)
                                    if (dist < 72.dp.toPx()) {
                                        onSelectNote(tapped.id)
                                    }
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas
                    val cx = w * 0.5f
                    val cy = h * 0.5f

                    val coords = notes.map { n ->
                        val sx = (cx + (n.graphX * w - cx) * zoomScale).coerceIn(18f, w - 18f)
                        val sy = (cy + (n.graphY * h - cy) * zoomScale).coerceIn(18f, h - 28f)
                        n to Offset(sx, sy)
                    }

                    for (i in coords.indices) {
                        for (j in i + 1 until coords.size) {
                            val n1 = coords[i].first
                            val n2 = coords[j].first
                            val p1 = coords[i].second
                            val p2 = coords[j].second
                            val hasExplicitWikiLink = n1.wikiLinks.contains(n2.title) || n2.wikiLinks.contains(n1.title)
                            val isSelectedEdge = n1.id == activeNoteId || n2.id == activeNoteId
                            drawLine(
                                color = when {
                                    hasExplicitWikiLink && isSelectedEdge -> VoidemNeonCyan.copy(alpha = 0.85f)
                                    isSelectedEdge -> VoidemPrimaryAccent.copy(alpha = 0.55f)
                                    hasExplicitWikiLink -> VoidemSuccess.copy(alpha = 0.45f)
                                    else -> VoidemSecondaryAccent.copy(alpha = 0.20f)
                                },
                                start = p1,
                                end = p2,
                                strokeWidth = if (hasExplicitWikiLink || isSelectedEdge) 2.dp.toPx() else 1.dp.toPx()
                            )
                        }
                    }

                    coords.forEach { (note, center) ->
                        val isSelected = note.id == activeNoteId
                        val degreeBoost = (note.wikiLinks.size.coerceAtMost(6)) * 1.2f
                        val nodeColor = if (isSelected) VoidemPrimaryAccent else VoidemSecondaryAccent
                        drawCircle(
                            color = nodeColor.copy(alpha = 0.22f),
                            radius = ((if (isSelected) 18f else 12f) + degreeBoost).dp.toPx(),
                            center = center
                        )
                        drawCircle(
                            color = nodeColor,
                            radius = (if (isSelected) 7.5f else 5.5f).dp.toPx(),
                            center = center
                        )
                        if (isSelected) {
                            drawCircle(
                                color = VoidemPrimaryText,
                                radius = 12.dp.toPx(),
                                center = center,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(VoidemSurface.copy(alpha = 0.92f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val selectedTitle = activeNote?.title ?: ""
                    val linksCount = activeNote?.wikiLinks?.size ?: 0
                    Text(
                        text = "Active: [[$selectedTitle]] ($linksCount Links)",
                        color = VoidemPrimaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                    Text(
                        text = "${notes.size} Nodes • Zoom ${zoomScale}x",
                        color = VoidemMutedText,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            if (activeNote != null && candidateTargetNote != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onConnectBidirectionalWikiLink(activeNote.id, candidateTargetNote.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("connect_wikilink_button"),
                    border = BorderStroke(1.dp, VoidemNeonCyan),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isPersian) {
                            "ایجاد پیوند دوطرفه [[${activeNote.title}]] ⇄ [[${candidateTargetNote.title}]]"
                        } else {
                            "Link Bidirectionally: [[${activeNote.title}]] ⇄ [[${candidateTargetNote.title}]]"
                        },
                        color = VoidemNeonCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun DevenMarkdownPreviewBlock(
    markdown: String,
    isDarkTheme: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_markdown_preview_block"),
        shape = RoundedCornerShape(12.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        DevenRichMarkdownText(
            markdown = markdown,
            isPersian = L.isPersian,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        )
    }
}
