package com.example.viewmodel

import android.content.Context
import android.net.Uri
import com.example.cloud.ConsoleChatStreamEvent
import com.example.cloud.GeminiAudioAnalysisGateway
import com.example.cloud.GeminiPrDiffReviewerGateway
import com.example.cloud.GeminiTextToSkillGateway
import com.example.cloud.GeminiWave15WebAudioSkillService
import com.example.models.AudioMeetingAnalysisResult
import com.example.models.AudioRecorderState
import com.example.models.GitHubInboxState
import com.example.models.GitHubLiveInboxItem
import com.example.models.PendingConsoleAudio
import com.example.models.TaskPriority
import com.example.models.TextToSkillBuilderState
import com.example.nativeops.AndroidMediaVoiceMemoRecorder
import com.example.nativeops.VoiceMemoRecorderController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wave 15 Coordinator managing:
 * 1) Live Google Search Grounding toggle & stream routing in Nexus Console
 * 2) Voice Memo Recording (MediaRecorder) + SAF Audio File Attachment + Gemini 4 Meeting Summary & 1-Tap Action Items
 * 3) Live GitHub PR & Issue Inbox + Real Diff Viewer + AI Diff Code Review + Live Comment Posting
 * 4) Persian / English Natural-Language Text-to-Skill AI Builder
 */
internal class MainWave15WebAudioDevCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    private val defaultWave15Service = GeminiWave15WebAudioSkillService()
    private val defaultVoiceMemoRecorder: VoiceMemoRecorderController = AndroidMediaVoiceMemoRecorder()

    // Test hooks for deterministic Robolectric / JVM unit verification
    internal var webGroundedStreamerForTest: ((String, String, String, Boolean) -> Flow<ConsoleChatStreamEvent>)? = null
    internal var audioAnalyzerOverrideForTest: GeminiAudioAnalysisGateway? = null
    internal var prDiffReviewerOverrideForTest: GeminiPrDiffReviewerGateway? = null
    internal var textToSkillOverrideForTest: GeminiTextToSkillGateway? = null
    internal var voiceMemoRecorderOverrideForTest: VoiceMemoRecorderController? = null

    private val audioAnalyzer: GeminiAudioAnalysisGateway
        get() = audioAnalyzerOverrideForTest ?: defaultWave15Service
    private val prDiffReviewer: GeminiPrDiffReviewerGateway
        get() = prDiffReviewerOverrideForTest ?: defaultWave15Service
    private val textToSkillGenerator: GeminiTextToSkillGateway
        get() = textToSkillOverrideForTest ?: defaultWave15Service
    private val voiceRecorder: VoiceMemoRecorderController
        get() = voiceMemoRecorderOverrideForTest ?: defaultVoiceMemoRecorder

    // 1. Live Web Search Grounding toggle
    private val _isWebSearchEnabled = MutableStateFlow(false)
    val isWebSearchEnabled: StateFlow<Boolean> = _isWebSearchEnabled.asStateFlow()

    // 2. Voice Memo Recorder & Pending Console Audio
    private val _pendingConsoleAudio = MutableStateFlow<PendingConsoleAudio?>(null)
    val pendingConsoleAudio: StateFlow<PendingConsoleAudio?> = _pendingConsoleAudio.asStateFlow()

    private val _audioRecorderState = MutableStateFlow(AudioRecorderState())
    val audioRecorderState: StateFlow<AudioRecorderState> = _audioRecorderState.asStateFlow()

    // 3. Live GitHub PR & Issue Inbox
    private val _githubInboxState = MutableStateFlow(GitHubInboxState())
    val githubInboxState: StateFlow<GitHubInboxState> = _githubInboxState.asStateFlow()

    // 4. Persian / English Text-to-Skill AI Builder
    private val _textToSkillState = MutableStateFlow(TextToSkillBuilderState())
    val textToSkillState: StateFlow<TextToSkillBuilderState> = _textToSkillState.asStateFlow()

    private var recordTimerJob: Job? = null
    private var audioAttachJob: Job? = null
    private var githubInboxJob: Job? = null
    private var githubDiffJob: Job? = null
    private var githubReviewJob: Job? = null
    private var githubCommentJob: Job? = null
    private var textToSkillJob: Job? = null

    // ═══════════════════════════════════════════════════════════════════════
    // 1. LIVE WEB SEARCH GROUNDING
    // ═══════════════════════════════════════════════════════════════════════

    fun toggleWebSearchMode() {
        val next = !_isWebSearchEnabled.value
        _isWebSearchEnabled.value = next
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (next) {
                    if (state.isPersian) "جستجوی زنده وب با Gemini 4 فعال شد — منابع قابل کلیک نمایش داده می‌شوند."
                    else "Live Gemini 4 Web Search enabled — clickable sources will be cited."
                } else {
                    if (state.isPersian) "حالت جستجوی زنده وب غیرفعال شد."
                    else "Live Web Search mode turned off."
                }
            )
        }
    }

    fun setWebSearchMode(enabled: Boolean) {
        _isWebSearchEnabled.value = enabled
    }

    fun streamWebGroundedChat(
        userMessage: String,
        recentHistoryContext: String,
        activeProjectName: String,
        isPersian: Boolean
    ): Flow<ConsoleChatStreamEvent> {
        val custom = webGroundedStreamerForTest
        return if (custom != null) {
            custom(userMessage, recentHistoryContext, activeProjectName, isPersian)
        } else {
            defaultWave15Service.streamConsoleWebGroundedChat(
                userMessage = userMessage,
                recentHistoryContext = recentHistoryContext,
                activeProjectName = activeProjectName,
                isPersian = isPersian
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 2. AUDIO ATTACHMENT, VOICE MEMO RECORDER & MEETING ACTION EXTRACTION
    // ═══════════════════════════════════════════════════════════════════════

    fun attachConsoleAudioFromUri(context: Context, uri: Uri) {
        audioAttachJob?.cancel()
        val isFa = _uiState.value.isPersian
        audioAttachJob = vm.vmScope.launch {
            val result = GeminiWave15WebAudioSkillService.readAudioFromUri(context, uri, isFa)
            result.onSuccess { audio ->
                _pendingConsoleAudio.value = audio
                _audioRecorderState.update { it.copy(errorMessage = null) }
                _uiState.update { state ->
                    state.copy(
                        lastStatusBanner = if (state.isPersian) {
                            "فایل صوتی «${audio.displayName}» (${audio.sizeKb}KB) پیوست شد — ارسال را بزنید تا خلاصه جلسه و کارها استخراج شود."
                        } else {
                            "Attached audio '${audio.displayName}' (${audio.sizeKb}KB) — tap Send for meeting summary & tasks."
                        }
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: if (isFa) "خطا در پیوست فایل صوتی." else "Failed to attach audio."
                _audioRecorderState.update { it.copy(errorMessage = msg) }
                _uiState.update { it.copy(lastStatusBanner = msg) }
            }
        }
    }

    fun attachConsoleAudioDirect(audio: PendingConsoleAudio) {
        _pendingConsoleAudio.value = audio
        _audioRecorderState.update { it.copy(errorMessage = null) }
    }

    fun clearPendingConsoleAudio() {
        _pendingConsoleAudio.value = null
        _audioRecorderState.update { it.copy(errorMessage = null) }
    }

    fun consumePendingConsoleAudio(): PendingConsoleAudio? {
        val current = _pendingConsoleAudio.value
        if (current != null) {
            _pendingConsoleAudio.value = null
        }
        return current
    }

    fun startVoiceMemoRecording(context: Context) {
        if (_audioRecorderState.value.isRecording) return
        val isFa = _uiState.value.isPersian
        val startResult = voiceRecorder.startRecording(context)
        startResult.onSuccess {
            _audioRecorderState.value = AudioRecorderState(
                isRecording = true,
                elapsedSec = 0,
                isAnalyzing = false,
                errorMessage = null
            )
            recordTimerJob?.cancel()
            recordTimerJob = vm.vmScope.launch {
                while (isActive && _audioRecorderState.value.isRecording) {
                    delay(1_000L)
                    _audioRecorderState.update { st ->
                        if (st.isRecording) st.copy(elapsedSec = st.elapsedSec + 1) else st
                    }
                }
            }
        }.onFailure { err ->
            val msg = err.localizedMessage ?: if (isFa) "ضبط صوت شروع نشد. مجوز میکروفون را بررسی کنید." else "Could not start recording. Check microphone permission."
            _audioRecorderState.value = AudioRecorderState(isRecording = false, errorMessage = msg)
            _uiState.update { it.copy(lastStatusBanner = msg) }
        }
    }

    fun stopVoiceMemoRecording() {
        if (!_audioRecorderState.value.isRecording) return
        val elapsed = _audioRecorderState.value.elapsedSec
        recordTimerJob?.cancel()
        val isFa = _uiState.value.isPersian
        val stopResult = voiceRecorder.stopRecording(elapsed)
        stopResult.onSuccess { audio ->
            _pendingConsoleAudio.value = audio
            _audioRecorderState.value = AudioRecorderState(isRecording = false, elapsedSec = 0)
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "یادداشت صوتی (${audio.durationSec} ثانیه) آماده تحلیل با Gemini 4 است."
                    } else {
                        "Voice memo (${audio.durationSec}s) ready for Gemini 4 meeting analysis."
                    }
                )
            }
        }.onFailure { err ->
            val msg = err.localizedMessage ?: if (isFa) "خطا در پایان ضبط صدا." else "Failed to finalize audio memo."
            _audioRecorderState.value = AudioRecorderState(isRecording = false, errorMessage = msg)
            _uiState.update { it.copy(lastStatusBanner = msg) }
        }
    }

    fun cancelVoiceMemoRecording() {
        recordTimerJob?.cancel()
        voiceRecorder.cancelAndRelease()
        _audioRecorderState.value = AudioRecorderState(isRecording = false, elapsedSec = 0)
    }

    suspend fun analyzeAttachedAudio(
        audio: PendingConsoleAudio,
        userPrompt: String,
        projectContext: String,
        isPersian: Boolean
    ): Result<AudioMeetingAnalysisResult> {
        _audioRecorderState.update { it.copy(isAnalyzing = true, errorMessage = null) }
        return try {
            val res = withContext(Dispatchers.IO) {
                audioAnalyzer.analyzeAudioMeeting(audio, userPrompt, projectContext, isPersian)
            }
            _audioRecorderState.update {
                it.copy(
                    isAnalyzing = false,
                    errorMessage = res.exceptionOrNull()?.localizedMessage
                )
            }
            res
        } catch (ce: CancellationException) {
            _audioRecorderState.update { it.copy(isAnalyzing = false) }
            throw ce
        } catch (e: Exception) {
            _audioRecorderState.update { it.copy(isAnalyzing = false, errorMessage = e.localizedMessage) }
            Result.failure(e)
        }
    }

    fun addExtractedActionItemsToActiveProject(items: List<String>): Int {
        val cleanItems = items.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanItems.isEmpty()) return 0
        cleanItems.forEach { title ->
            vm.consoleAndProjectsCoordinator.addTaskToActiveProject(title, TaskPriority.HIGH)
        }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "${cleanItems.size} کار استخراج‌شده از صدا به پروژه فعال اضافه شد."
                } else {
                    "Added ${cleanItems.size} extracted audio action items to active project."
                }
            )
        }
        return cleanItems.size
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 3. LIVE GITHUB PR & ISSUE INBOX + AI DIFF CODE REVIEW + LIVE COMMENT
    // ═══════════════════════════════════════════════════════════════════════

    fun setGitHubInboxFilter(mode: String) {
        val normalized = when (mode.uppercase()) {
            "PR", "ISSUE" -> mode.uppercase()
            else -> "ALL"
        }
        _githubInboxState.update { it.copy(filterMode = normalized) }
    }

    fun loadGitHubOpenInbox(repoSlugOverride: String = "") {
        githubInboxJob?.cancel()
        val state = _uiState.value
        val slug = repoSlugOverride.trim()
            .ifBlank { vm.wave13Coordinator.githubExplorerState.value.repoSlug }
            .ifBlank { state.githubRepoInspection.repoSlug }
        val pat = vm.wave13Coordinator.currentGitHubSessionPat()
        val isFa = state.isPersian

        _githubInboxState.update {
            it.copy(
                repoSlug = slug,
                isLoadingItems = true,
                loadError = null
            )
        }

        githubInboxJob = vm.vmScope.launch {
            val result = withContext(Dispatchers.IO) {
                vm.advancedEnginesCoordinator.activeGitHubClientRef.listOpenPullRequestsAndIssues(
                    repoSlug = slug,
                    sessionPat = pat,
                    isPersian = isFa
                )
            }
            result.onSuccess { items ->
                _githubInboxState.update { cur ->
                    cur.copy(
                        repoSlug = slug,
                        items = items,
                        isLoadingItems = false,
                        loadError = null
                    )
                }
                _uiState.update { st ->
                    st.copy(
                        lastStatusBanner = if (st.isPersian) {
                            "${items.size} مورد باز (PR و Issue) از مخزن «$slug» بارگذاری شد."
                        } else {
                            "Loaded ${items.size} open PRs & Issues from '$slug'."
                        }
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: if (isFa) "خطا در خواندن PR/Issueها." else "Failed loading PRs & Issues."
                _githubInboxState.update { it.copy(isLoadingItems = false, loadError = msg) }
                _uiState.update { it.copy(lastStatusBanner = msg) }
            }
        }
    }

    fun selectGitHubInboxItem(item: GitHubLiveInboxItem) {
        githubDiffJob?.cancel()
        val isFa = _uiState.value.isPersian
        val slug = _githubInboxState.value.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val pat = vm.wave13Coordinator.currentGitHubSessionPat()

        _githubInboxState.update {
            it.copy(
                selectedItem = item,
                diffFiles = emptyList(),
                isLoadingDiff = item.isPullRequest,
                diffError = null,
                aiReviewMarkdown = "",
                reviewError = null,
                commentError = null,
                lastPostedCommentUrl = ""
            )
        }

        if (!item.isPullRequest) return

        githubDiffJob = vm.vmScope.launch {
            val result = withContext(Dispatchers.IO) {
                vm.advancedEnginesCoordinator.activeGitHubClientRef.fetchPullRequestDiffFiles(
                    repoSlug = slug,
                    prNumber = item.number,
                    sessionPat = pat,
                    isPersian = isFa
                )
            }
            result.onSuccess { files ->
                _githubInboxState.update {
                    it.copy(
                        diffFiles = files,
                        isLoadingDiff = false,
                        diffError = null
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: if (isFa) "دریافت Diff ناموفق بود." else "Failed to load PR diff."
                _githubInboxState.update { it.copy(isLoadingDiff = false, diffError = msg) }
            }
        }
    }

    fun reviewSelectedGitHubItemWithGemini() {
        val current = _githubInboxState.value
        val item = current.selectedItem ?: return
        val slug = current.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val isFa = _uiState.value.isPersian

        githubReviewJob?.cancel()
        _githubInboxState.update {
            it.copy(isReviewingDiff = true, reviewError = null)
        }

        githubReviewJob = vm.vmScope.launch {
            val result = withContext(Dispatchers.IO) {
                prDiffReviewer.reviewPullRequestDiff(
                    repoSlug = slug,
                    item = item,
                    diffFiles = current.diffFiles,
                    isPersian = isFa
                )
            }
            result.onSuccess { exec ->
                vm.livePipelineCoordinator.recordModelTelemetry(exec.modelUsed, exec.usedFallback)
                _githubInboxState.update {
                    it.copy(
                        isReviewingDiff = false,
                        aiReviewMarkdown = exec.text,
                        aiReviewModelUsed = exec.modelUsed,
                        aiReviewLatencyMs = exec.latencyMs,
                        reviewError = null
                    )
                }
                _uiState.update { st ->
                    st.copy(
                        lastStatusBanner = if (st.isPersian) {
                            "نقد کد #${item.number} با Gemini 4 آماده شد (${exec.latencyMs}ms)."
                        } else {
                            "Gemini 4 review ready for #${item.number} (${exec.latencyMs}ms)."
                        }
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: if (isFa) "خطا در نقد کد با Gemini 4." else "Gemini 4 diff review failed."
                _githubInboxState.update { it.copy(isReviewingDiff = false, reviewError = msg) }
            }
        }
    }

    fun updateGitHubCommentDraft(text: String) {
        _githubInboxState.update { it.copy(commentDraft = text, commentError = null) }
    }

    fun applyAiReviewAsGitHubCommentDraft() {
        val review = _githubInboxState.value.aiReviewMarkdown.trim()
        if (review.isNotBlank()) {
            _githubInboxState.update { it.copy(commentDraft = review, commentError = null) }
        }
    }

    fun postLiveGitHubComment(bodyOverride: String? = null) {
        val current = _githubInboxState.value
        val item = current.selectedItem ?: return
        val slug = current.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val body = (bodyOverride ?: current.commentDraft).trim()
        val isFa = _uiState.value.isPersian
        val pat = vm.wave13Coordinator.currentGitHubSessionPat()

        if (body.isBlank()) {
            _githubInboxState.update {
                it.copy(
                    commentError = if (isFa) "لطفاً متن کامنت را وارد کنید." else "Please enter a comment body."
                )
            }
            return
        }

        githubCommentJob?.cancel()
        _githubInboxState.update { it.copy(isPostingComment = true, commentError = null) }

        githubCommentJob = vm.vmScope.launch {
            val result = withContext(Dispatchers.IO) {
                vm.advancedEnginesCoordinator.activeGitHubClientRef.postIssueOrPrComment(
                    repoSlug = slug,
                    issueNumber = item.number,
                    body = body,
                    sessionPat = pat,
                    isPersian = isFa
                )
            }
            result.onSuccess { created ->
                _githubInboxState.update {
                    it.copy(
                        isPostingComment = false,
                        commentDraft = "",
                        commentError = null,
                        lastPostedCommentUrl = created.htmlUrl
                    )
                }
                _uiState.update { st ->
                    st.copy(
                        lastStatusBanner = if (st.isPersian) {
                            "کامنت واقعی روی #${item.number} در GitHub ثبت شد."
                        } else {
                            "Posted live comment to #${item.number} on GitHub."
                        }
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: if (isFa) "ثبت کامنت ناموفق بود." else "Failed posting comment."
                _githubInboxState.update { it.copy(isPostingComment = false, commentError = msg) }
                _uiState.update { it.copy(lastStatusBanner = msg) }
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 4. PERSIAN / ENGLISH NATURAL-LANGUAGE TEXT-TO-SKILL AI BUILDER
    // ═══════════════════════════════════════════════════════════════════════

    fun updateTextToSkillPrompt(text: String) {
        _textToSkillState.update { it.copy(promptText = text, errorMessage = null) }
    }

    fun clearTextToSkillDraft() {
        _textToSkillState.update {
            it.copy(generatedSkill = null, errorMessage = null, lastSavedTitle = "")
        }
    }

    fun generateSkillFromNaturalLanguage(promptOverride: String? = null) {
        val prompt = (promptOverride ?: _textToSkillState.value.promptText).trim()
        val snap = _uiState.value
        val isFa = snap.isPersian
        if (prompt.length < 4) {
            _textToSkillState.update {
                it.copy(
                    errorMessage = if (isFa) "لطفاً توضیح دهید مهارت جدید چه کاری انجام دهد."
                    else "Describe what the new automation skill should do."
                )
            }
            return
        }
        val activeProjName = snap.projects.firstOrNull { it.id == snap.activeProjectId }?.name ?: "DEVEN"

        textToSkillJob?.cancel()
        _textToSkillState.update {
            it.copy(
                promptText = prompt,
                isGenerating = true,
                errorMessage = null,
                lastSavedTitle = ""
            )
        }

        textToSkillJob = vm.vmScope.launch {
            val result = withContext(Dispatchers.IO) {
                textToSkillGenerator.generateSkillFromDescription(
                    description = prompt,
                    activeProjectName = activeProjName,
                    isPersian = isFa
                )
            }
            result.onSuccess { (skill, exec) ->
                vm.livePipelineCoordinator.recordModelTelemetry(exec.modelUsed, exec.usedFallback)
                _textToSkillState.update {
                    it.copy(
                        isGenerating = false,
                        generatedSkill = skill,
                        modelUsed = exec.modelUsed,
                        latencyMs = exec.latencyMs,
                        errorMessage = null
                    )
                }
                _uiState.update { st ->
                    st.copy(
                        lastStatusBanner = if (st.isPersian) {
                            "مهارت «${skill.titleFa}» با ${skill.steps.size} گام توسط Gemini 4 ساخته شد."
                        } else {
                            "Compiled skill '${skill.titleEn}' (${skill.steps.size} steps) via Gemini 4."
                        }
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: if (isFa) "ساخت خودکار مهارت با خطا روبه‌رو شد." else "AI Skill generation failed."
                _textToSkillState.update { it.copy(isGenerating = false, errorMessage = msg) }
                _uiState.update { it.copy(lastStatusBanner = msg) }
            }
        }
    }

    fun saveGeneratedAiSkillToLibrary(runImmediately: Boolean = false, context: Context? = null): Boolean {
        val skill = _textToSkillState.value.generatedSkill ?: return false
        vm.skillStudioCoordinator.registerExternalSynthesizedSkill(skill)
        val savedTitle = if (_uiState.value.isPersian) skill.titleFa else skill.titleEn
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "مهارت «${skill.titleFa}» در کتابخانه مهارت‌ها ذخیره شد."
                } else {
                    "Saved skill '${skill.titleEn}' to Skill Library."
                }
            )
        }
        _textToSkillState.update {
            it.copy(
                generatedSkill = null,
                promptText = "",
                lastSavedTitle = savedTitle
            )
        }
        if (runImmediately) {
            val defaultParams = skill.parameters.associate { it.key to it.defaultValue }
            vm.executeRecordedSkill(skill.id, defaultParams, context)
        }
        return true
    }

    fun cancelAll() {
        recordTimerJob?.cancel()
        audioAttachJob?.cancel()
        githubInboxJob?.cancel()
        githubDiffJob?.cancel()
        githubReviewJob?.cancel()
        githubCommentJob?.cancel()
        textToSkillJob?.cancel()
        voiceRecorder.cancelAndRelease()
    }
}
