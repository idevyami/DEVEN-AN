package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Stream
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Token
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.models.ConcurrentTaskStream
import com.example.models.GeminiSpecialty
import com.example.models.OrchestrationLog
import com.example.models.OrchestrationPhase
import com.example.models.TaskStreamStatus
import com.example.ui.components.AutoPipelineStatusStrip
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.LiveGeminiBadge
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemScreenGuideBanner
import com.example.ui.components.VoidemSectionHeader
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemInfo
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemWarning
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.MainViewModel
import com.example.models.DevenDateFormats
import java.util.Date

@Composable
fun OrchestrationProcessScreen(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    val state = uiState.orchestrationState
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val timeFormatter = DevenDateFormats.timeMillis

    var inputPrompt by remember { mutableStateOf("") }
    var selectedLogFilter by remember { mutableStateOf("ALL") }
    var showSynthesisModal by remember { mutableStateOf(false) }

    val isPersian = LocalStrings.current.langName == "فارسی"

    val activeStreamsCount = remember(state.taskStreams) {
        state.taskStreams.count {
            it.status == TaskStreamStatus.RUNNING || it.status == TaskStreamStatus.STREAMING
        }
    }
    val completedStreamsCount = remember(state.taskStreams) {
        state.taskStreams.count { it.status == TaskStreamStatus.COMPLETED }
    }
    val failedStreamsCount = remember(state.taskStreams) {
        state.taskStreams.count { it.status == TaskStreamStatus.FAILED }
    }
    val overallProgress = remember(state.taskStreams) {
        if (state.taskStreams.isEmpty()) 0f
        else state.taskStreams.map { it.progress }.average().toFloat()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("orchestration_screen_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                VoidemScreenGuideBanner(
                    titleFa = "پردازش موازی ۶ دستیار",
                    titleEn = "6-Agent Parallel Execution",
                    subtitleFa = "۶ دستیار تخصصی همزمان روی معماری، کد، امنیت و مستندات کار کرده و نتیجه واحد می‌سازند.",
                    subtitleEn = "6 specialized AI streams work in parallel and synthesize one unified result.",
                    isPersian = isPersian,
                    accentColor = VoidemNeonCyan,
                    icon = Icons.Default.Hub
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiveGeminiBadge(
                        isPersian = isPersian,
                        isStreaming = state.isExecutingBatch,
                        usedFallback = livePipelineState.lastAiUsedFallback,
                        testTag = "orchestration_live_gemini_badge"
                    )
                    Text(
                        text = if (isPersian) "اجرای موازی زنده با حافظه مشترک" else "Live Parallel • Shared Vault",
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            item {
                AutoPipelineStatusStrip(
                    pipelineState = livePipelineState,
                    isPersian = isPersian,
                    onToggleAutoSync = { viewModel.toggleAutoPipelineSync(it) }
                )
            }
            livePipelineState.orchestrationLiveError?.let { errMsg ->
                item {
                    LiveErrorStrip(
                        message = errMsg,
                        testTag = "orchestration_live_error_banner"
                    )
                }
            }
            item {
                OrchestrationHeroHud(
                    currentPhase = state.currentPhase,
                    isBatchRunning = state.isExecutingBatch,
                    overallProgress = overallProgress,
                    activeCount = activeStreamsCount,
                    completedCount = completedStreamsCount,
                    failedCount = failedStreamsCount,
                    totalStreams = state.taskStreams.size,
                    totalTokens = state.totalTokensDispatched,
                    avgLatencyMs = state.averageLatencyMs,
                    activeDirective = state.activeDirective,
                    isPersian = isPersian,
                    isDarkTheme = uiState.isDarkTheme
                )
            }
            item {
                OrchestrationPipelineStepper(
                    currentPhase = state.currentPhase,
                    isPersian = isPersian
                )
            }
            item {
                DispatchTestControlsPanel(
                    inputPrompt = inputPrompt,
                    onPromptChange = { inputPrompt = it },
                    isExecuting = state.isExecutingBatch,
                    onDispatch = { promptToRun ->
                        viewModel.triggerOrchestrationTest(promptToRun)
                        inputPrompt = ""
                    },
                    onPauseAll = { viewModel.pauseAllStreams() },
                    onResumeAll = { viewModel.resumeAllStreams() },
                    onCancelAll = { viewModel.cancelAllStreams() },
                    onResetMatrix = { viewModel.resetOrchestrationMatrix() },
                    isPersian = isPersian
                )
            }
            item {
                VoidemSectionHeader(
                    title = "${L.concurrentStreamsTitle} (${state.taskStreams.size} NODES)",
                    icon = Icons.Default.Hub
                )
            }
            items(
                items = state.taskStreams,
                key = { it.id }
            ) { stream ->
                AsyncStreamNodeCard(
                    stream = stream,
                    onPause = { viewModel.pauseTaskStream(stream.id) },
                    onResume = { viewModel.resumeTaskStream(stream.id) },
                    onRetry = { viewModel.retryTaskStream(stream.id) },
                    onCancel = { viewModel.cancelTaskStream(stream.id) },
                    onCopy = {
                        if (stream.liveOutput.isNotBlank()) {
                            clipboardManager.setText(AnnotatedString(stream.liveOutput))
                            viewModel.notifyBanner(
                                if (isPersian) "خروجی جریان در حافظه کپی شد." else "Stream output copied to clipboard."
                            )
                        } else {
                            viewModel.notifyBanner(
                                if (isPersian) "هنوز خروجی برای کپی وجود ندارد." else "No output available to copy yet."
                            )
                        }
                    },
                    isPersian = isPersian
                )
            }
            if (state.unifiedSynthesis.isNotBlank()) {
                item {
                    UnifiedSynthesisResultCard(
                        synthesisText = state.unifiedSynthesis,
                        onOpenModal = { showSynthesisModal = true },
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(state.unifiedSynthesis))
                            viewModel.notifyBanner(
                                if (isPersian) "جمع‌بندی نهایی در حافظه کپی شد." else "Unified synthesis copied to clipboard."
                            )
                        },
                        isPersian = isPersian
                    )
                }
            }
            item {
                VoidemExpandableProSection(
                    titleFa = "گزارش فنی و رویدادهای زنده سیستم (${state.eventLogs.size})",
                    titleEn = "Live System Telemetry & Event Log (${state.eventLogs.size})",
                    subtitleFa = "مشاهده لاگ‌های فنی، زمان‌بندی‌ها و پیام‌های سطح سیستم",
                    subtitleEn = "View raw system logs, timestamps, and internal telemetry",
                    isPersian = isPersian
                ) {
                    AsyncLiveEventLogPanel(
                        logs = state.eventLogs,
                        selectedFilter = selectedLogFilter,
                        onFilterSelect = { selectedLogFilter = it },
                        onClear = { viewModel.clearOrchestrationLogs() },
                        timeFormatter = timeFormatter,
                        isPersian = isPersian
                    )
                }
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        if (showSynthesisModal && state.unifiedSynthesis.isNotBlank()) {
            Dialog(onDismissRequest = { showSynthesisModal = false }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 580.dp)
                        .border(1.dp, VoidemPrimaryAccent, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = VoidemSurfaceElevated)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = L.unifiedSynthesis,
                                    color = VoidemPrimaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                            IconButton(
                                onClick = { showSynthesisModal = false },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (isPersian) "بستن" else "Close",
                                    tint = VoidemMutedText
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = VoidemBorderSubtle)
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .background(VoidemSurfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(10.dp))
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = state.unifiedSynthesis,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(state.unifiedSynthesis))
                                },
                                border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = L.copyResult,
                                    color = VoidemPrimaryAccent,
                                    fontSize = 12.sp,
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

@Composable
private fun OrchestrationHeroHud(
    currentPhase: OrchestrationPhase,
    isBatchRunning: Boolean,
    overallProgress: Float,
    activeCount: Int,
    completedCount: Int,
    failedCount: Int,
    totalStreams: Int,
    totalTokens: Int,
    avgLatencyMs: Long,
    activeDirective: String,
    isPersian: Boolean,
    isDarkTheme: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "hudPulse")
    val pulseAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAngle"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = overallProgress.coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "overallProgress"
    )

    val phaseColor = when (currentPhase) {
        OrchestrationPhase.IDLE -> VoidemMutedText
        OrchestrationPhase.GATEWAY_CHECK -> VoidemWarning
        OrchestrationPhase.DECOMPOSITION -> VoidemInfo
        OrchestrationPhase.ASYNC_DISPATCH -> VoidemSecondaryAccent
        OrchestrationPhase.STREAMING -> VoidemPrimaryAccent
        OrchestrationPhase.COUNCIL_SYNTHESIS -> VoidemNeonCyan
        OrchestrationPhase.COMPLETED -> VoidemSuccess
        OrchestrationPhase.ERROR -> VoidemDanger
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = VoidemSurfaceElevated,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            phaseColor.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (isBatchRunning) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            phaseColor.copy(alpha = 0.8f)
                                        )
                                    ),
                                    startAngle = pulseAngle,
                                    sweepAngle = 180f,
                                    useCenter = false,
                                    style = Stroke(
                                        width = 3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                )
                            }
                            drawCircle(
                                color = phaseColor.copy(alpha = if (isBatchRunning) pulseAlpha else 0.5f),
                                radius = 6.dp.toPx()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = L.orchestrationTitle,
                            color = VoidemPrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = L.orchestrationSubtitle,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = phaseColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isBatchRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                color = phaseColor,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = when {
                                isBatchRunning -> "PROCESSING"
                                completedCount > 0 -> "RESOLVED"
                                else -> "IDLE"
                            },
                            color = phaseColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }

            if (activeDirective.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = activeDirective,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = MonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) "پیشرفت کلی پردازش تیمی" else "Overall Team Progress",
                        color = VoidemMutedText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = "${(animatedProgress * 100f).toInt()}%",
                        color = phaseColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = phaseColor,
                    trackColor = VoidemBorderSubtle.copy(alpha = 0.55f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMetricPill(
                    label = if (isPersian) "در حال اجرا" else L.activeStreams,
                    value = "$activeCount/$totalStreams",
                    icon = Icons.Default.Stream,
                    color = if (activeCount > 0) VoidemPrimaryAccent else VoidemMutedText,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricPill(
                    label = if (isPersian) "تکمیل‌شده" else "COMPLETED",
                    value = "$completedCount",
                    icon = Icons.Default.CheckCircle,
                    color = if (completedCount > 0) VoidemSuccess else VoidemMutedText,
                    modifier = Modifier.weight(1f)
                )
                if (L.isAdvancedProMode) {
                    TelemetryMetricPill(
                        label = L.totalTokensLabel,
                        value = "$totalTokens",
                        icon = Icons.Default.Token,
                        color = VoidemSecondaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMetricPill(
                        label = L.avgLatencyLabel,
                        value = "${avgLatencyMs}ms",
                        icon = Icons.Default.Timer,
                        color = if (failedCount > 0) VoidemDanger else VoidemNeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricPill(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = VoidemSurfaceElevated,
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    color = VoidemMutedText,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = MonoFontFamily
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = VoidemPrimaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = MonoFontFamily
            )
        }
    }
}

@Composable
private fun OrchestrationPipelineStepper(
    currentPhase: OrchestrationPhase,
    isPersian: Boolean
) {
    val stages = remember(isPersian) {
        listOf(
            Triple(OrchestrationPhase.GATEWAY_CHECK, if (isPersian) "۱. بررسی" else "1. Check", Icons.Default.VpnKey),
            Triple(OrchestrationPhase.DECOMPOSITION, if (isPersian) "۲. تقسیم کار" else "2. Split", Icons.Default.AccountTree),
            Triple(OrchestrationPhase.ASYNC_DISPATCH, if (isPersian) "۳. توزیع" else "3. Assign", Icons.Default.CloudSync),
            Triple(OrchestrationPhase.STREAMING, if (isPersian) "۴. پردازش" else "4. Process", Icons.Default.Stream),
            Triple(OrchestrationPhase.COUNCIL_SYNTHESIS, if (isPersian) "۵. جمع‌بندی" else "5. Combine", Icons.Default.AutoAwesome)
        )
    }

    VoidemPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (isPersian) "مراحل گام‌به‌گام پردازش تیمی" else "STEP-BY-STEP TEAM PIPELINE",
                color = VoidemMutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                stages.forEachIndexed { index, (phase, title, icon) ->
                    val isCompleted = currentPhase.ordinal > phase.ordinal || currentPhase == OrchestrationPhase.COMPLETED
                    val isActive = currentPhase == phase
                    val nodeColor = when {
                        currentPhase == OrchestrationPhase.ERROR && isActive -> VoidemDanger
                        isActive -> VoidemPrimaryAccent
                        isCompleted -> VoidemSuccess
                        else -> VoidemMutedText.copy(alpha = 0.45f)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(nodeColor.copy(alpha = if (isActive || isCompleted) 0.16f else 0.06f))
                                .border(1.dp, nodeColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCompleted) Icons.Default.Check else icon,
                                contentDescription = title,
                                tint = nodeColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = title,
                            color = if (isActive || isCompleted) VoidemPrimaryText else VoidemMutedText,
                            fontSize = 9.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = MonoFontFamily,
                            maxLines = 1
                        )
                    }

                    if (index < stages.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(1.dp)
                                .background(
                                    if (isCompleted) VoidemSuccess.copy(alpha = 0.6f)
                                    else VoidemBorderSubtle
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DispatchTestControlsPanel(
    inputPrompt: String,
    onPromptChange: (String) -> Unit,
    isExecuting: Boolean,
    onDispatch: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onCancelAll: () -> Unit,
    onResetMatrix: () -> Unit,
    isPersian: Boolean
) {
    val presets = remember(isPersian) {
        if (isPersian) {
            listOf(
                "معماری میکروسرویس امن با کش توزیع‌شده",
                "ممیزی امنیتی و بهینه‌سازی کوئری‌های پایگاه داده",
                "طراحی سیستم چندعامله همزمان با بازیابی خطا"
            )
        } else {
            listOf(
                "Design a zero-trust distributed event mesh with automatic failover",
                "Audit multi-agent consensus latency and synthesize optimization vector",
                "Generate full-stack telemetry schema with real-time anomaly detection"
            )
        }
    }

    VoidemPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (isPersian) "کنترل‌های اعزام و تست ماتریس" else "MATRIX DISPATCH & TELEMETRY CONTROLS",
                color = VoidemPrimaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(presets, key = { it }) { preset ->
                    AssistChip(
                        onClick = { onPromptChange(preset) },
                        label = {
                            Text(
                                text = preset,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontFamily = AppFontFamily
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = VoidemSurfaceElevated,
                            labelColor = VoidemSecondaryText
                        ),
                        border = BorderStroke(1.dp, VoidemBorderSubtle)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = inputPrompt,
                onValueChange = onPromptChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("orchestration_prompt_input"),
                placeholder = {
                    Text(
                        text = if (isPersian) "دستور ارکستراسیون چندعامله را وارد کنید..." else "Enter multi-agent orchestration directive...",
                        color = VoidemMutedText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                },
                textStyle = TextStyle(
                    color = VoidemPrimaryText,
                    fontSize = 12.sp,
                    fontFamily = MonoFontFamily
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VoidemPrimaryAccent,
                    unfocusedBorderColor = VoidemBorderSubtle,
                    focusedContainerColor = VoidemSurfaceElevated,
                    unfocusedContainerColor = VoidemSurfaceElevated
                ),
                shape = RoundedCornerShape(10.dp),
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val targetPrompt = inputPrompt.ifBlank { presets.firstOrNull().orEmpty() }
                        if (targetPrompt.isNotBlank()) {
                            onDispatch(targetPrompt)
                        }
                    },
                    enabled = !isExecuting,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("dispatch_orchestration_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "شروع پردازش همزمان" else "Start 6-Agent Run",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onPauseAll,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidemWarning.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = if (isPersian) "توقف همه" else "Pause All",
                        tint = VoidemWarning,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onResumeAll,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidemSuccess.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = if (isPersian) "ادامه همه" else "Resume All",
                        tint = VoidemSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onCancelAll,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidemDanger.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = if (isPersian) "لغو همه" else "Cancel All",
                        tint = VoidemDanger,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onResetMatrix,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidemSecondaryAccent.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = if (isPersian) "بازنشانی" else "Reset Matrix",
                        tint = VoidemSecondaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AsyncStreamNodeCard(
    stream: ConcurrentTaskStream,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onCopy: () -> Unit,
    isPersian: Boolean
) {
    val statusColor = when (stream.status) {
        TaskStreamStatus.IDLE, TaskStreamStatus.QUEUED -> VoidemMutedText
        TaskStreamStatus.RUNNING, TaskStreamStatus.STREAMING -> VoidemPrimaryAccent
        TaskStreamStatus.PAUSED -> VoidemWarning
        TaskStreamStatus.COMPLETED -> VoidemSuccess
        TaskStreamStatus.FAILED, TaskStreamStatus.CANCELLED -> VoidemDanger
    }

    val specialtyIcon = when (stream.specialty) {
        GeminiSpecialty.THINKING -> Icons.Default.Psychology
        GeminiSpecialty.SEARCH -> Icons.Default.Search
        GeminiSpecialty.IMAGING -> Icons.Default.Palette
        GeminiSpecialty.CHAT -> Icons.AutoMirrored.Filled.Chat
        GeminiSpecialty.CODING -> Icons.Default.Terminal
        GeminiSpecialty.ORCHESTRATOR -> Icons.Default.SmartToy
    }

    VoidemPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = specialtyIcon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stream.title,
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "${stream.modelName} • ${stream.specialty.name}",
                            color = VoidemMutedText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = stream.status.name,
                        color = statusColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { stream.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = statusColor,
                trackColor = VoidemBorderSubtle
            )

            if (stream.liveOutput.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                        .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = stream.liveOutput,
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (L.isAdvancedProMode) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TOK: ${stream.tokensGenerated}",
                            color = VoidemMutedText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily,
                            maxLines = 1
                        )
                        Text(
                            text = "LAT: ${stream.latencyMs}ms",
                            color = VoidemMutedText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = if (isPersian) "پیشرفت: ${(stream.progress * 100).toInt()}٪" else "Progress: ${(stream.progress * 100).toInt()}%",
                        color = VoidemMutedText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    if (stream.status == TaskStreamStatus.RUNNING || stream.status == TaskStreamStatus.STREAMING) {
                        IconButton(onClick = onPause) {
                            Icon(
                                imageVector = Icons.Default.Pause,
                                contentDescription = if (isPersian) "توقف موقت" else "Pause",
                                tint = VoidemWarning,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (stream.status == TaskStreamStatus.PAUSED) {
                        IconButton(onClick = onResume) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = if (isPersian) "ادامه" else "Resume",
                                tint = VoidemSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (isPersian) "تلاش مجدد" else "Retry",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "لغو" else "Cancel",
                            tint = VoidemDanger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = if (isPersian) "کپی" else "Copy",
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedSynthesisResultCard(
    synthesisText: String,
    onOpenModal: () -> Unit,
    onCopy: () -> Unit,
    isPersian: Boolean
) {
    VoidemPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = VoidemNeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = L.unifiedSynthesis,
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = if (isPersian) "کپی جمع‌بندی" else "Copy Synthesis",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onOpenModal) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = if (isPersian) "بزرگ‌نمایی جمع‌بندی" else "Expand Synthesis",
                            tint = VoidemNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = synthesisText,
                color = VoidemSecondaryText,
                fontSize = 11.sp,
                lineHeight = 17.sp,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                fontFamily = MonoFontFamily
            )
        }
    }
}

@Composable
private fun AsyncLiveEventLogPanel(
    logs: List<OrchestrationLog>,
    selectedFilter: String,
    onFilterSelect: (String) -> Unit,
    onClear: () -> Unit,
    timeFormatter: com.example.models.ThreadSafeDateFormat,
    isPersian: Boolean
) {
    val filters = remember { listOf("ALL", "GATEWAY", "DISPATCH", "STREAM", "SYNTHESIS", "ERROR") }
    val filteredLogs = remember(logs, selectedFilter) {
        when (selectedFilter) {
            "ALL" -> logs
            "ERROR" -> logs.filter { it.isError }
            else -> logs.filter { it.tag.contains(selectedFilter, ignoreCase = true) }
        }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    VoidemPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPersian) "رویدادنگار زنده ارکستراسیون" else "LIVE TELEMETRY EVENT LOG",
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = if (isPersian) "پاکسازی گزارش‌ها" else "Clear Logs",
                        tint = VoidemMutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filters, key = { it }) { filter ->
                    val selected = selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterSelect(filter) },
                        label = {
                            Text(
                                text = filter,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoidemPrimaryAccent.copy(alpha = 0.2f),
                            selectedLabelColor = VoidemPrimaryAccent,
                            containerColor = VoidemSurfaceElevated,
                            labelColor = VoidemMutedText
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                if (filteredLogs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isPersian) "هیچ رویدادی ثبت نشده است" else "No telemetry events recorded.",
                            color = VoidemMutedText,
                            fontSize = 11.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredLogs, key = { it.id }) { log ->
                            val logColor = if (log.isError) VoidemDanger else VoidemSecondaryText
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "[${timeFormatter.format(Date(log.timestamp))}]",
                                    color = VoidemMutedText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "[${log.tag}]",
                                    color = if (log.isError) VoidemDanger else VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = log.message,
                                    color = logColor,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

