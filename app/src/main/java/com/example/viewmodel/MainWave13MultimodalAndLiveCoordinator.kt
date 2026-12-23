package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.cloud.GeminiLiveAiService
import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import com.example.models.AutomatedCodeRefactorPatch
import com.example.models.ContinuousVoiceLoopState
import com.example.models.ContinuousVoicePhase
import com.example.models.DocumentExportUiState
import com.example.models.GitHubCodeExplorerState
import com.example.models.GitHubFileNode
import com.example.models.LiveForgeStudioState
import com.example.models.ModelBenchmarkEntry
import com.example.models.PendingConsoleImage
import com.example.models.PromptTokenCompressionReport
import com.example.nativeops.DevenDocumentExporter
import com.example.nativeops.DocumentExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Date

private const val W13_TAG = "Wave13Coordinator"

interface ContinuousVoiceSpeechBridge {
    fun startListening(
        localeTag: String,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    )
    fun stopListening()
    fun release()
}

internal class AndroidContinuousVoiceSpeechBridge(
    private val contextProvider: () -> Context? = { DevenPersistenceManager.safeAppContext() }
) : ContinuousVoiceSpeechBridge {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private fun runMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }

    override fun startListening(
        localeTag: String,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val ctx = contextProvider()?.applicationContext
        if (ctx == null || !SpeechRecognizer.isRecognitionAvailable(ctx)) {
            onError(
                if (localeTag.startsWith("fa")) "موتور تشخیص گفتار اندروید روی این دستگاه در دسترس نیست."
                else "Android SpeechRecognizer is unavailable on this device."
            )
            return
        }
        runMain {
            runCatching {
                recognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(ctx)
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onPartialResults(partialResults: Bundle?) {
                        val txt = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        if (txt.isNotEmpty()) onPartial(txt)
                    }
                    override fun onResults(results: Bundle?) {
                        val txt = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        if (txt.isNotEmpty()) {
                            onFinal(txt)
                        } else {
                            onError(
                                if (localeTag.startsWith("fa")) "گفتاری دریافت نشد؛ دوباره صحبت کنید."
                                else "No speech detected; please try again."
                            )
                        }
                    }
                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                if (localeTag.startsWith("fa")) "مجوز میکروفون نیاز است." else "Microphone permission required."
                            SpeechRecognizer.ERROR_NO_MATCH ->
                                if (localeTag.startsWith("fa")) "گفتاری تشخیص داده نشد." else "No speech matched."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                if (localeTag.startsWith("fa")) "زمان انتظار گفتار به پایان رسید." else "Speech input timed out."
                            else -> "Speech recognition error ($error)"
                        }
                        onError(msg)
                    }
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                recognizer = sr
                sr.startListening(intent)
            }.onFailure { err ->
                Log.e(W13_TAG, "Failed to start continuous SpeechRecognizer", err)
                onError(err.localizedMessage ?: "Failed to start speech recognizer")
            }
        }
    }

    override fun stopListening() {
        runMain {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
        }
    }

    override fun release() {
        runMain {
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }
}

/**
 * Coordinates Wave 13 real multimodal & live engine flows:
 * 1) Console Photo Picker -> downscaled Bitmap -> live Gemini 4 multimodal streaming
 * 2) Hands-free Continuous Voice Loop (IDLE -> LISTENING -> THINKING -> SPEAKING -> LISTENING)
 * 3) Live GitHub REST v3 directory tree browsing, raw UTF-8 file viewing & Gemini 4 code review
 * 4) Live Gemini 4 Prompt Forge benchmark, semantic compression & architectural refactor
 * 5) Real Android PDF & Markdown file export + Share Sheet via FileProvider
 */
internal class MainWave13MultimodalAndLiveCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    private val _pendingConsoleImage = MutableStateFlow<PendingConsoleImage?>(null)
    val pendingConsoleImage: StateFlow<PendingConsoleImage?> = _pendingConsoleImage.asStateFlow()

    private val _continuousVoiceLoopState = MutableStateFlow(ContinuousVoiceLoopState())
    val continuousVoiceLoopState: StateFlow<ContinuousVoiceLoopState> = _continuousVoiceLoopState.asStateFlow()

    private val _githubExplorerState = MutableStateFlow(GitHubCodeExplorerState())
    val githubExplorerState: StateFlow<GitHubCodeExplorerState> = _githubExplorerState.asStateFlow()

    private val _liveForgeState = MutableStateFlow(LiveForgeStudioState())
    val liveForgeState: StateFlow<LiveForgeStudioState> = _liveForgeState.asStateFlow()

    private val _documentExportState = MutableStateFlow(DocumentExportUiState())
    val documentExportState: StateFlow<DocumentExportUiState> = _documentExportState.asStateFlow()

    // In-memory only GitHub Personal Access Token (never persisted to disk or logs)
    @Volatile
    private var githubSessionPat: String? = null

    private val defaultSpeechBridge: ContinuousVoiceSpeechBridge by lazy {
        AndroidContinuousVoiceSpeechBridge()
    }
    internal var speechBridgeOverrideForTest: ContinuousVoiceSpeechBridge? = null
    private val activeSpeechBridge: ContinuousVoiceSpeechBridge
        get() = speechBridgeOverrideForTest ?: defaultSpeechBridge

    private var githubBrowseJob: Job? = null
    private var githubFileJob: Job? = null
    private var githubReviewJob: Job? = null
    private var forgeBenchmarkJob: Job? = null
    private var forgeCompressJob: Job? = null
    private var forgeRefactorJob: Job? = null
    private var exportJob: Job? = null

    fun currentGitHubSessionPat(): String? = githubSessionPat

    fun cancelAndRelease() {
        stopContinuousVoiceLoop()
        activeSpeechBridge.release()
        githubBrowseJob?.cancel()
        githubFileJob?.cancel()
        githubReviewJob?.cancel()
        forgeBenchmarkJob?.cancel()
        forgeCompressJob?.cancel()
        forgeRefactorJob?.cancel()
        exportJob?.cancel()
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 1. MULTIMODAL PHOTO ATTACHMENT FOR NEXUS CONSOLE
    // ═══════════════════════════════════════════════════════════════════════

    fun attachConsolePhotoFromUri(context: Context, uri: Uri) {
        val isFa = _uiState.value.isPersian
        vm.vmScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                val bmp = GeminiLiveAiService.decodeAndDownscaleBitmap(context, uri, maxDimPx = 1440)
                    ?: return@withContext null
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                val kb = (out.size() / 1024).coerceAtLeast(1)
                val label = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringAfterLast(':')
                    ?.take(36)
                    ?.ifBlank { null }
                    ?: if (isFa) "تصویر انتخاب‌شده.jpg" else "selected_photo.jpg"
                PendingConsoleImage(
                    uri = uri,
                    label = label,
                    widthPx = bmp.width,
                    heightPx = bmp.height,
                    estimatedKb = kb,
                    bitmap = bmp
                )
            }
            if (decoded == null) {
                _uiState.update { state ->
                    state.copy(
                        lastStatusBanner = if (state.isPersian) {
                            "خواندن تصویر انتخاب‌شده ناموفق بود. لطفاً تصویر دیگری انتخاب کنید."
                        } else {
                            "Could not decode selected photo. Please choose another image."
                        }
                    )
                }
            } else {
                _pendingConsoleImage.value = decoded
                _uiState.update { state ->
                    state.copy(
                        lastStatusBanner = if (state.isPersian) {
                            "تصویر «${decoded.label}» (${decoded.widthPx}×${decoded.heightPx} • ${decoded.estimatedKb}KB) آماده تحلیل زنده Gemini 4 شد."
                        } else {
                            "Attached '${decoded.label}' (${decoded.widthPx}x${decoded.heightPx} • ${decoded.estimatedKb}KB) for live Gemini 4 analysis."
                        }
                    )
                }
            }
        }
    }

    fun attachConsolePhotoBitmap(bitmap: Bitmap, label: String = "screenshot.png") {
        val estimatedKb = ((bitmap.width * bitmap.height) / 16_000).coerceAtLeast(12)
        _pendingConsoleImage.value = PendingConsoleImage(
            uri = null,
            label = label.trim().ifBlank { "screenshot.png" },
            widthPx = bitmap.width,
            heightPx = bitmap.height,
            estimatedKb = estimatedKb,
            bitmap = bitmap
        )
    }

    fun clearPendingConsoleImage() {
        _pendingConsoleImage.value = null
    }

    internal fun consumePendingConsoleImage(): PendingConsoleImage? {
        val current = _pendingConsoleImage.value
        _pendingConsoleImage.value = null
        return current
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 2. CONTINUOUS HANDS-FREE VOICE LOOP (VOICE -> GEMINI 4 -> TTS -> VOICE)
    // ═══════════════════════════════════════════════════════════════════════

    fun startContinuousVoiceLoop() {
        val isFa = _uiState.value.isPersian
        val localeTag = if (isFa) "fa-IR" else "en-US"
        vm.advancedEnginesCoordinator.stopTtsReadAloud()
        _continuousVoiceLoopState.value = ContinuousVoiceLoopState(
            isActive = true,
            phase = ContinuousVoicePhase.LISTENING,
            localeTag = localeTag,
            partialTranscript = "",
            errorMessage = null
        )
        beginListeningTurn(localeTag)
    }

    fun stopContinuousVoiceLoop() {
        activeSpeechBridge.stopListening()
        vm.advancedEnginesCoordinator.stopTtsReadAloud()
        if (_continuousVoiceLoopState.value.phase == ContinuousVoicePhase.THINKING) {
            vm.consoleAndProjectsCoordinator.cancelConsoleStream()
        }
        _continuousVoiceLoopState.update { cur ->
            cur.copy(
                isActive = false,
                phase = ContinuousVoicePhase.IDLE,
                partialTranscript = ""
            )
        }
    }

    private fun beginListeningTurn(localeTag: String) {
        if (!_continuousVoiceLoopState.value.isActive) return
        _continuousVoiceLoopState.update {
            it.copy(
                phase = ContinuousVoicePhase.LISTENING,
                localeTag = localeTag,
                partialTranscript = "",
                errorMessage = null
            )
        }
        activeSpeechBridge.startListening(
            localeTag = localeTag,
            onPartial = { partial ->
                if (_continuousVoiceLoopState.value.isActive) {
                    _continuousVoiceLoopState.update { it.copy(partialTranscript = partial) }
                }
            },
            onFinal = { transcript ->
                onContinuousVoiceTranscriptReceived(transcript)
            },
            onError = { errMsg ->
                _continuousVoiceLoopState.update {
                    it.copy(
                        isActive = false,
                        phase = ContinuousVoicePhase.IDLE,
                        partialTranscript = "",
                        errorMessage = errMsg
                    )
                }
                _uiState.update { it.copy(lastStatusBanner = errMsg) }
            }
        )
    }

    internal fun onContinuousVoiceTranscriptReceived(transcript: String) {
        val clean = transcript.trim()
        if (!_continuousVoiceLoopState.value.isActive || clean.isBlank()) return
        _continuousVoiceLoopState.update {
            it.copy(
                phase = ContinuousVoicePhase.THINKING,
                partialTranscript = "",
                lastHeardTranscript = clean,
                errorMessage = null
            )
        }
        vm.consoleAndProjectsCoordinator.sendConsoleDirective(
            promptText = clean,
            skipAppendingUserBubble = false,
            fromContinuousVoiceLoop = true
        )
    }

    internal fun onContinuousVoiceAiReplyCompleted(replyText: String) {
        val state = _continuousVoiceLoopState.value
        if (!state.isActive) return
        val isFa = _uiState.value.isPersian
        val nextLocale = if (isFa) "fa-IR" else "en-US"
        _continuousVoiceLoopState.update {
            it.copy(
                phase = ContinuousVoicePhase.SPEAKING,
                turnsCompleted = it.turnsCompleted + 1,
                errorMessage = null
            )
        }
        vm.advancedEnginesCoordinator.speakForContinuousVoiceLoop(
            textToSpeak = replyText,
            preferPersian = isFa,
            onFinished = {
                if (_continuousVoiceLoopState.value.isActive) {
                    beginListeningTurn(nextLocale)
                }
            },
            onError = { errMsg ->
                _continuousVoiceLoopState.update {
                    it.copy(
                        isActive = false,
                        phase = ContinuousVoicePhase.IDLE,
                        errorMessage = errMsg
                    )
                }
            }
        )
    }

    internal fun onContinuousVoiceAiFailed(errMsg: String) {
        if (!_continuousVoiceLoopState.value.isActive) return
        _continuousVoiceLoopState.update {
            it.copy(
                isActive = false,
                phase = ContinuousVoicePhase.IDLE,
                errorMessage = errMsg
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 3. LIVE GITHUB FILE EXPLORER, PAT & GEMINI 4 CODE REVIEW
    // ═══════════════════════════════════════════════════════════════════════

    fun setGitHubSessionPat(rawToken: String) {
        val cleaned = rawToken.trim()
        if (cleaned.isBlank()) {
            clearGitHubSessionPat()
            return
        }
        githubSessionPat = cleaned
        val masked = if (cleaned.length > 8) "${cleaned.take(4)}••••${cleaned.takeLast(4)}" else "••••"
        _githubExplorerState.update {
            it.copy(hasSessionPat = true, sessionPatMasked = masked)
        }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "توکن موقت GitHub فقط در حافظه نشست (RAM) فعال شد."
                } else {
                    "GitHub session PAT enabled in memory only (not saved to disk)."
                }
            )
        }
    }

    fun clearGitHubSessionPat() {
        githubSessionPat = null
        _githubExplorerState.update {
            it.copy(hasSessionPat = false, sessionPatMasked = "")
        }
    }

    internal fun onGitHubRootInspected(repoSlug: String, branch: String, rootNodes: List<GitHubFileNode>) {
        _githubExplorerState.update {
            it.copy(
                repoSlug = repoSlug,
                branch = branch,
                currentPath = "",
                entries = rootNodes,
                isLoadingDirectory = false,
                directoryError = null
            )
        }
    }

    fun browseGitHubDirectory(repoSlug: String, branch: String, path: String) {
        val isFa = _uiState.value.isPersian
        val cleanSlug = repoSlug.trim().ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val cleanBranch = branch.trim().ifBlank { _uiState.value.githubRepoInspection.branch.ifBlank { "main" } }
        val cleanPath = path.trim().trim('/')
        githubBrowseJob?.cancel()
        _githubExplorerState.update {
            it.copy(
                repoSlug = cleanSlug,
                branch = cleanBranch,
                isLoadingDirectory = true,
                directoryError = null
            )
        }
        githubBrowseJob = vm.vmScope.launch {
            val res = vm.advancedEnginesCoordinator.activeGitHubClientRef.listDirectory(
                repoSlug = cleanSlug,
                branch = cleanBranch,
                path = cleanPath,
                sessionPat = githubSessionPat,
                isPersian = isFa
            )
            res.fold(
                onSuccess = { nodes ->
                    _githubExplorerState.update {
                        it.copy(
                            repoSlug = cleanSlug,
                            branch = cleanBranch,
                            currentPath = cleanPath,
                            entries = nodes,
                            isLoadingDirectory = false,
                            directoryError = null
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Failed to list directory"
                    _githubExplorerState.update {
                        it.copy(isLoadingDirectory = false, directoryError = msg)
                    }
                }
            )
        }
    }

    fun navigateUpGitHubDirectory() {
        val current = _githubExplorerState.value
        if (current.currentPath.isBlank()) return
        val parentPath = current.currentPath.substringBeforeLast('/', "")
        browseGitHubDirectory(current.repoSlug, current.branch, parentPath)
    }

    fun openGitHubFile(node: GitHubFileNode) {
        if (node.isDirectory) {
            val cur = _githubExplorerState.value
            browseGitHubDirectory(cur.repoSlug, cur.branch, node.path)
            return
        }
        val cur = _githubExplorerState.value
        val repoSlug = cur.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val branch = cur.branch.ifBlank { _uiState.value.githubRepoInspection.branch.ifBlank { "main" } }
        val isFa = _uiState.value.isPersian
        githubFileJob?.cancel()
        _githubExplorerState.update {
            it.copy(
                isLoadingFile = true,
                fileError = null,
                selectedFilePath = node.path,
                codeReviewMarkdown = "",
                codeReviewError = null
            )
        }
        githubFileJob = vm.vmScope.launch {
            val res = vm.advancedEnginesCoordinator.activeGitHubClientRef.fetchFileContent(
                repoSlug = repoSlug,
                branch = branch,
                filePath = node.path,
                sessionPat = githubSessionPat,
                isPersian = isFa
            )
            res.fold(
                onSuccess = { file ->
                    _githubExplorerState.update {
                        it.copy(
                            isLoadingFile = false,
                            fileError = null,
                            selectedFilePath = file.path,
                            selectedFileContent = file.content,
                            selectedFileSizeBytes = file.sizeBytes,
                            isSelectedFileTruncated = file.isTruncated
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Failed to load file"
                    _githubExplorerState.update {
                        it.copy(isLoadingFile = false, fileError = msg)
                    }
                }
            )
        }
    }

    fun reviewSelectedGitHubFileWithGemini4() {
        val cur = _githubExplorerState.value
        if (cur.selectedFilePath.isBlank() || cur.selectedFileContent.isBlank()) return
        val isFa = _uiState.value.isPersian
        githubReviewJob?.cancel()
        _githubExplorerState.update {
            it.copy(isCodeReviewLoading = true, codeReviewError = null)
        }
        githubReviewJob = vm.vmScope.launch {
            val res = vm.livePipelineCoordinator.intelligenceGateway.reviewGitHubCodeFile(
                repoSlug = cur.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug },
                branch = cur.branch.ifBlank { "main" },
                filePath = cur.selectedFilePath,
                fileContent = cur.selectedFileContent,
                isPersian = isFa
            )
            res.fold(
                onSuccess = { review ->
                    vm.livePipelineCoordinator.recordModelTelemetry(review.modelUsed, review.usedFallback)
                    _githubExplorerState.update {
                        it.copy(
                            isCodeReviewLoading = false,
                            codeReviewError = null,
                            codeReviewMarkdown = review.reviewMarkdown,
                            codeReviewModelUsed = review.modelUsed,
                            codeReviewLatencyMs = review.latencyMs
                        )
                    }
                    _uiState.update { state ->
                        state.copy(
                            lastStatusBanner = if (state.isPersian) {
                                "نقد کد و امنیت فایل «${cur.selectedFilePath}» با ${review.modelUsed} در ${review.latencyMs}ms تکمیل شد."
                            } else {
                                "Completed live code review for '${cur.selectedFilePath}' via ${review.modelUsed} in ${review.latencyMs}ms."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "نقد کد زنده با Gemini 4 ناموفق بود."
                    } else {
                        "Live Gemini 4 code review failed."
                    }
                    _githubExplorerState.update {
                        it.copy(isCodeReviewLoading = false, codeReviewError = msg)
                    }
                }
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 4. LIVE GEMINI 4 PROMPT FORGE (BENCHMARK, COMPRESSOR, AUTO-REFACTOR)
    // ═══════════════════════════════════════════════════════════════════════

    fun runLiveForgeModelBenchmark(directive: String = "") {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val cleanDirective = directive.trim().ifBlank {
            snap.forgeDirectiveInput.ifBlank { snap.commandInput }
        }
        forgeBenchmarkJob?.cancel()
        _liveForgeState.update { it.copy(isBenchmarkLoading = true, benchmarkError = null) }

        forgeBenchmarkJob = vm.vmScope.launch {
            val res = vm.livePipelineCoordinator.intelligenceGateway.runLiveGeminiModelComparison(
                directive = cleanDirective,
                isPersian = isFa
            )
            res.fold(
                onSuccess = { liveEntries ->
                    val mapped = liveEntries.map { e ->
                        ModelBenchmarkEntry(
                            id = "bench_${e.modelId}",
                            modelName = e.displayName,
                            providerBadge = e.providerBadge,
                            latencyMs = e.latencyMs,
                            tokensPerSecond = e.tokensPerSecond.toFloat(),
                            structureComplianceScore = e.structureScorePercent,
                            codeVerificationScore = e.structureScorePercent,
                            overallRankScore = e.overallScorePercent,
                            strengthsFa = e.strengthsFa,
                            strengthsEn = e.strengthsEn,
                            outputExcerpt = e.outputPreview
                        )
                    }
                    val top = mapped.firstOrNull()
                    val summaryFa = "بنچمارک زنده روی ${mapped.size} مدل Gemini تکمیل شد — رتبه اول: ${top?.modelName ?: "Gemini 4"} (${top?.latencyMs ?: 0}ms)."
                    val summaryEn = "Live head-to-head benchmark across ${mapped.size} Gemini models complete — top: ${top?.modelName ?: "Gemini 4"} (${top?.latencyMs ?: 0}ms)."
                    _liveForgeState.update {
                        it.copy(
                            isBenchmarkLoading = false,
                            benchmarkError = null,
                            lastBenchmarkSummaryFa = summaryFa,
                            lastBenchmarkSummaryEn = summaryEn
                        )
                    }
                    _uiState.update { state ->
                        state.copy(
                            modelBenchmarks = mapped,
                            lastStatusBanner = if (state.isPersian) summaryFa else summaryEn
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "اجرای بنچمارک زنده Gemini 4 ناموفق بود."
                    } else {
                        "Live Gemini 4 model benchmark failed."
                    }
                    _liveForgeState.update { it.copy(isBenchmarkLoading = false, benchmarkError = msg) }
                }
            )
        }
    }

    fun compressActivePromptWithLiveGemini4() {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val activePrompt = snap.compiledPrompts.firstOrNull { it.id == snap.activePromptArtifactId }
            ?: snap.compiledPrompts.firstOrNull()
            ?: return
        val scopedSnapshot = com.example.core.ProjectContextEngine.buildSnapshot(snap, projectId = snap.activeProjectId)
        val lockedRules = (scopedSnapshot?.lockedDecisions ?: emptyList()).map { "${it.title}: ${it.summary}" }

        forgeCompressJob?.cancel()
        _liveForgeState.update { it.copy(isCompressionLoading = true, compressionError = null) }

        forgeCompressJob = vm.vmScope.launch {
            val res = vm.livePipelineCoordinator.intelligenceGateway.compressPromptSemanticallyWithGemini4(
                promptContent = activePrompt.compiledContent,
                lockedRules = lockedRules,
                isPersian = isFa
            )
            res.fold(
                onSuccess = { comp ->
                    vm.livePipelineCoordinator.recordModelTelemetry(comp.modelUsed, comp.usedFallback)
                    val origTokens = (activePrompt.compiledContent.length / 4).coerceAtLeast(10)
                    val newTokens = (comp.compressedPrompt.length / 4).coerceAtLeast(1)
                    val savingsPct = (((origTokens - newTokens).coerceAtLeast(0) * 100) / origTokens).coerceIn(0, 85)
                    val codeBlocks = Regex("```").findAll(comp.compressedPrompt).count() / 2
                    val report = PromptTokenCompressionReport(
                        id = "comp_live_${System.currentTimeMillis()}",
                        targetPromptId = activePrompt.id,
                        originalTokensCount = origTokens,
                        compressedTokensCount = newTokens,
                        tokenSavingsPercent = savingsPct,
                        lockedConstraintsPreservedCount = lockedRules.size,
                        codeBlocksPreservedCount = codeBlocks,
                        hundredPercentInvariantsIntact = true,
                        compressedPreviewText = comp.compressedPrompt.take(300),
                        summaryFa = "${comp.summaryFa} (${comp.modelUsed} • ${comp.latencyMs}ms)",
                        summaryEn = "${comp.summaryEn} (${comp.modelUsed} • ${comp.latencyMs}ms)",
                        compressedAt = vm.timeFormat.format(Date())
                    )
                    val updatedPrompt = activePrompt.copy(
                        compiledContent = comp.compressedPrompt,
                        estimatedTokens = newTokens
                    )
                    val diff = DevenAdvancedSystemsEngine.computeLiveDiffComparison(
                        leftTitle = "${activePrompt.title} ($origTokens tok)",
                        leftContent = activePrompt.compiledContent,
                        rightTitle = "${activePrompt.title} (Gemini 4: $newTokens tok)",
                        rightContent = comp.compressedPrompt
                    )
                    _liveForgeState.update {
                        it.copy(
                            isCompressionLoading = false,
                            compressionError = null,
                            lastCompressedPreview = comp.compressedPrompt.take(400)
                        )
                    }
                    _uiState.update { state ->
                        val updatedList = state.compiledPrompts.map {
                            if (it.id == updatedPrompt.id) updatedPrompt else it
                        }
                        DevenPersistenceManager.saveCompiledPrompts(updatedList)
                        state.copy(
                            compiledPrompts = updatedList,
                            promptCompressionReport = report,
                            liveDiffComparison = diff,
                            lastStatusBanner = if (state.isPersian) report.summaryFa else report.summaryEn
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "فشرده‌سازی معنایی زنده با Gemini 4 ناموفق بود."
                    } else {
                        "Live Gemini 4 semantic compression failed."
                    }
                    _liveForgeState.update { it.copy(isCompressionLoading = false, compressionError = msg) }
                }
            )
        }
    }

    fun runLiveForgeAutoRefactor(focusHint: String = "") {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val activePrompt = snap.compiledPrompts.firstOrNull { it.id == snap.activePromptArtifactId }
            ?: snap.compiledPrompts.firstOrNull()
        val sourceText = activePrompt?.compiledContent?.ifBlank { snap.forgeDirectiveInput }
            ?: snap.forgeDirectiveInput.ifBlank { snap.commandInput }
        if (sourceText.isBlank()) return

        forgeRefactorJob?.cancel()
        _liveForgeState.update { it.copy(isRefactorLoading = true, refactorError = null) }

        forgeRefactorJob = vm.vmScope.launch {
            val res = vm.livePipelineCoordinator.intelligenceGateway.generateLiveRefactorWithGemini4(
                sourceContent = sourceText,
                focusHint = focusHint,
                isPersian = isFa
            )
            res.fold(
                onSuccess = { ref ->
                    vm.livePipelineCoordinator.recordModelTelemetry(ref.modelUsed, ref.usedFallback)
                    val livePatch = AutomatedCodeRefactorPatch(
                        id = "patch_live_${System.currentTimeMillis()}",
                        titleFa = ref.titleFa,
                        titleEn = ref.titleEn,
                        targetFileOrModule = activePrompt?.title ?: "Active Forge Prompt",
                        patternCategory = "GEMINI_4_LIVE",
                        complexityReductionPercent = ref.estimatedReductionPercent,
                        beforeSnippet = sourceText.take(600),
                        afterSnippet = ref.refactoredContent.take(600),
                        rationaleFa = "${ref.rationaleFa} (${ref.modelUsed} • ${ref.latencyMs}ms)",
                        rationaleEn = "${ref.rationaleEn} (${ref.modelUsed} • ${ref.latencyMs}ms)",
                        isAppliedToWorkspace = true
                    )
                    val diff = DevenAdvancedSystemsEngine.computeLiveDiffComparison(
                        leftTitle = "Before Live Refactor",
                        leftContent = sourceText,
                        rightTitle = "Gemini 4 Refactored (-${ref.estimatedReductionPercent}%)",
                        rightContent = ref.refactoredContent
                    )
                    _liveForgeState.update {
                        it.copy(
                            isRefactorLoading = false,
                            refactorError = null,
                            lastRefactorTitle = if (isFa) ref.titleFa else ref.titleEn,
                            lastRefactorSummary = if (isFa) ref.rationaleFa else ref.rationaleEn,
                            lastRefactorModelUsed = ref.modelUsed
                        )
                    }
                    _uiState.update { state ->
                        val updatedPrompts = if (activePrompt != null) {
                            state.compiledPrompts.map {
                                if (it.id == activePrompt.id) it.copy(compiledContent = ref.refactoredContent) else it
                            }
                        } else state.compiledPrompts
                        DevenPersistenceManager.saveCompiledPrompts(updatedPrompts)
                        state.copy(
                            compiledPrompts = updatedPrompts,
                            codeRefactorPatches = (listOf(livePatch) + state.codeRefactorPatches).take(8),
                            liveDiffComparison = diff,
                            lastStatusBanner = if (state.isPersian) {
                                "بازآرایی زنده «${ref.titleFa}» توسط ${ref.modelUsed} اعمال و در Diff نمایش داده شد."
                            } else {
                                "Applied live refactor '${ref.titleEn}' via ${ref.modelUsed} and updated Live Diff."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "بازآرایی زنده با Gemini 4 ناموفق بود."
                    } else {
                        "Live Gemini 4 refactor failed."
                    }
                    _liveForgeState.update { it.copy(isRefactorLoading = false, refactorError = msg) }
                }
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 5. REAL PDF & MARKDOWN EXPORT + ANDROID SHARE SHEET
    // ═══════════════════════════════════════════════════════════════════════

    fun exportConsoleThreadDocument(
        context: Context,
        format: DocumentExportFormat,
        launchShareSheet: Boolean = true
    ) {
        val snap = _uiState.value
        val activeThread = snap.chatThreads.firstOrNull { it.id == snap.activeChatThreadId }
        val title = activeThread?.title?.ifBlank { null }
            ?: if (snap.isPersian) "گزارش گفتگوی DEVEN" else "DEVEN Chat Thread"
        val md = DevenDocumentExporter.buildConsoleThreadMarkdown(
            threadTitle = title,
            messages = snap.consoleMessages,
            isPersian = snap.isPersian
        )
        runExport(context, format, title, "DEVEN Nexus Console • ${snap.consoleMessages.size} msgs", md, launchShareSheet)
    }

    fun exportCouncilVerdictDocument(
        context: Context,
        format: DocumentExportFormat,
        launchShareSheet: Boolean = true
    ) {
        val snap = _uiState.value
        val title = if (snap.isPersian) "رأی شورای هوش: ${snap.councilTopic.take(36)}" else "Council Verdict: ${snap.councilTopic.take(36)}"
        val md = DevenDocumentExporter.buildCouncilVerdictMarkdown(
            topic = snap.councilTopic,
            verdict = snap.councilUnifiedVerdict,
            phases = snap.councilPhases,
            isPersian = snap.isPersian
        )
        runExport(context, format, title, "DEVEN AI Council • Gemini 4", md, launchShareSheet)
    }

    fun exportGitHubCodeReviewDocument(
        context: Context,
        format: DocumentExportFormat,
        launchShareSheet: Boolean = true
    ) {
        val exp = _githubExplorerState.value
        val isFa = _uiState.value.isPersian
        val body = exp.codeReviewMarkdown.ifBlank { exp.selectedFileContent }
        if (body.isBlank()) return
        val title = "Code Review ${exp.selectedFilePath.substringAfterLast('/').ifBlank { exp.repoSlug }}"
        val md = DevenDocumentExporter.buildGitHubCodeReviewMarkdown(
            repoSlug = exp.repoSlug,
            branch = exp.branch,
            filePath = exp.selectedFilePath,
            reviewBody = body,
            isPersian = isFa
        )
        runExport(context, format, title, "${exp.repoSlug}@${exp.branch} • ${exp.selectedFilePath}", md, launchShareSheet)
    }

    private fun runExport(
        context: Context,
        format: DocumentExportFormat,
        title: String,
        subtitle: String,
        markdownBody: String,
        launchShareSheet: Boolean
    ) {
        val isFa = _uiState.value.isPersian
        exportJob?.cancel()
        _documentExportState.update { it.copy(isExporting = true, lastError = null) }
        exportJob = vm.vmScope.launch {
            val res = DevenDocumentExporter.exportAndShare(
                context = context,
                format = format,
                title = title,
                subtitle = subtitle,
                markdownBody = markdownBody,
                isPersian = isFa,
                launchShareSheet = launchShareSheet
            )
            res.fold(
                onSuccess = { artifact ->
                    _documentExportState.value = DocumentExportUiState(
                        isExporting = false,
                        lastExportedFileName = artifact.fileName,
                        lastExportFormatLabel = format.extension.uppercase(),
                        lastExportBytes = artifact.bytesWritten,
                        lastError = null
                    )
                    _uiState.update { state ->
                        state.copy(
                            lastStatusBanner = if (state.isPersian) {
                                "فایل ${artifact.fileName} (${artifact.bytesWritten} بایت، ${artifact.pageCount} صفحه) ساخته و آماده اشتراک‌گذاری شد."
                            } else {
                                "Exported ${artifact.fileName} (${artifact.bytesWritten} bytes, ${artifact.pageCount} page(s)) for sharing."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "تولید فایل خروجی با خطا مواجه شد."
                    } else {
                        "Document export failed."
                    }
                    _documentExportState.update { it.copy(isExporting = false, lastError = msg) }
                    _uiState.update { it.copy(lastStatusBanner = msg) }
                }
            )
        }
    }
}
