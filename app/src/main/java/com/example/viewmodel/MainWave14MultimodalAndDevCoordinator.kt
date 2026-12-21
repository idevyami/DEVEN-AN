package com.example.viewmodel

import android.content.Context
import android.net.Uri
import com.example.cloud.FirebaseGeminiImageGenerator
import com.example.cloud.GeminiDocumentAndImageHelper
import com.example.cloud.GeminiImageGeneratorGateway
import com.example.cloud.GeminiKnowledgeGraphAutoLinker
import com.example.cloud.KnowledgeGraphAutoLinkerGateway
import com.example.data.DevenPersistenceManager
import com.example.models.AiImageAspectRatioOption
import com.example.models.AiImageStudioState
import com.example.models.GeneratedAiImageRecord
import com.example.models.GitHubCreatedArtifact
import com.example.models.GitHubWriteOpsState
import com.example.models.KnowledgeGraphAutoLinkState
import com.example.models.PendingConsoleDocument
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * Coordinates Wave 14 live flows:
 * 1) Zero-permission OpenDocument PDF & Code/Text attachments for Console Gemini 4 streaming
 * 2) Live AI Image Generation & Editing (`gemini-nano-banana-2.1`, 60s timeout, strict mock ban)
 * 3) Real GitHub REST API v3 branch lookup, Issue creation & Pull Request creation (RAM-only PAT)
 * 4) Interactive Knowledge Graph live Gemini 4 structured JSON Auto-Linking (`[[WikiLinks]]`)
 */
internal class MainWave14MultimodalAndDevCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    private val _pendingConsoleDocument = MutableStateFlow<PendingConsoleDocument?>(null)
    val pendingConsoleDocument: StateFlow<PendingConsoleDocument?> = _pendingConsoleDocument.asStateFlow()

    private val _aiImageStudioState = MutableStateFlow(AiImageStudioState())
    val aiImageStudioState: StateFlow<AiImageStudioState> = _aiImageStudioState.asStateFlow()

    private val _githubWriteOpsState = MutableStateFlow(GitHubWriteOpsState())
    val githubWriteOpsState: StateFlow<GitHubWriteOpsState> = _githubWriteOpsState.asStateFlow()

    private val _knowledgeGraphAutoLinkState = MutableStateFlow(KnowledgeGraphAutoLinkState())
    val knowledgeGraphAutoLinkState: StateFlow<KnowledgeGraphAutoLinkState> = _knowledgeGraphAutoLinkState.asStateFlow()

    private val defaultImageGenerator: GeminiImageGeneratorGateway by lazy { FirebaseGeminiImageGenerator() }
    internal var imageGeneratorOverrideForTest: GeminiImageGeneratorGateway? = null
    private val activeImageGenerator: GeminiImageGeneratorGateway
        get() = imageGeneratorOverrideForTest ?: defaultImageGenerator

    private val defaultGraphAutoLinker: KnowledgeGraphAutoLinkerGateway by lazy { GeminiKnowledgeGraphAutoLinker() }
    internal var graphAutoLinkerOverrideForTest: KnowledgeGraphAutoLinkerGateway? = null
    private val activeGraphAutoLinker: KnowledgeGraphAutoLinkerGateway
        get() = graphAutoLinkerOverrideForTest ?: defaultGraphAutoLinker

    private var docAttachJob: Job? = null
    private var imageGenJob: Job? = null
    private var githubBranchesJob: Job? = null
    private var githubWriteJob: Job? = null
    private var graphAutoLinkJob: Job? = null

    fun cancelAll() {
        docAttachJob?.cancel()
        imageGenJob?.cancel()
        githubBranchesJob?.cancel()
        githubWriteJob?.cancel()
        graphAutoLinkJob?.cancel()
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 1. PDF, CODE & TEXT DOCUMENT ATTACHMENT FOR CONSOLE MULTIMODAL CHAT
    // ═══════════════════════════════════════════════════════════════════════

    fun attachConsoleDocumentFromUri(context: Context, uri: Uri) {
        val isFa = _uiState.value.isPersian
        docAttachJob?.cancel()
        docAttachJob = vm.vmScope.launch {
            val res = GeminiDocumentAndImageHelper.readDocumentFromUri(context, uri, isFa)
            res.fold(
                onSuccess = { doc ->
                    _pendingConsoleDocument.value = doc
                    _uiState.update { state ->
                        state.copy(
                            lastStatusBanner = if (state.isPersian) {
                                "فایل «${doc.fileName}» (${doc.kind.badgeFa} • ${doc.estimatedKb}KB) آماده تحلیل زنده Gemini 4 شد."
                            } else {
                                "Attached '${doc.fileName}' (${doc.kind.badgeEn} • ${doc.estimatedKb}KB) for live Gemini 4 analysis."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "بارگذاری فایل پیوست ناموفق بود."
                    } else {
                        "Failed to attach document."
                    }
                    _uiState.update { it.copy(lastStatusBanner = msg) }
                }
            )
        }
    }

    fun attachConsoleDocumentDirect(document: PendingConsoleDocument) {
        _pendingConsoleDocument.value = document
    }

    fun clearPendingConsoleDocument() {
        _pendingConsoleDocument.value = null
    }

    internal fun consumePendingConsoleDocument(): PendingConsoleDocument? {
        val current = _pendingConsoleDocument.value
        _pendingConsoleDocument.value = null
        return current
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 2. LIVE AI IMAGE GENERATION & EDITING (gemini-nano-banana-2.1)
    // ═══════════════════════════════════════════════════════════════════════

    fun updateAiImagePrompt(prompt: String) {
        _aiImageStudioState.update { it.copy(promptInput = prompt, errorMessage = null) }
    }

    fun selectAiImageAspectRatio(ratio: AiImageAspectRatioOption) {
        _aiImageStudioState.update { it.copy(selectedAspectRatio = ratio) }
    }

    fun clearAiImageError() {
        _aiImageStudioState.update { it.copy(errorMessage = null) }
    }

    fun cancelAiImageGeneration() {
        imageGenJob?.cancel()
        imageGenJob = null
        _aiImageStudioState.update {
            it.copy(
                isGenerating = false,
                statusMessage = if (_uiState.value.isPersian) "تولید تصویر لغو شد." else "Image generation cancelled."
            )
        }
    }

    fun generateOrEditAiImage(
        context: Context? = null,
        promptOverride: String? = null,
        useAttachedPhotoForEdit: Boolean = false
    ) {
        val isFa = _uiState.value.isPersian
        val currentState = _aiImageStudioState.value
        val prompt = (promptOverride ?: currentState.promptInput).trim()
        if (prompt.isBlank()) {
            _aiImageStudioState.update {
                it.copy(
                    errorMessage = if (isFa) "لطفاً توضیح تصویر را وارد کنید." else "Please enter an image prompt."
                )
            }
            return
        }
        val sourcePhoto = if (useAttachedPhotoForEdit) {
            vm.wave13Coordinator.pendingConsoleImage.value?.bitmap
        } else null
        val ratio = currentState.selectedAspectRatio

        imageGenJob?.cancel()
        _aiImageStudioState.update {
            it.copy(
                isGenerating = true,
                promptInput = prompt,
                errorMessage = null,
                statusMessage = if (isFa) {
                    if (sourcePhoto != null) "در حال ویرایش تصویر با gemini-nano-banana-2.1 (ممکن است ۳۰ تا ۶۰ ثانیه زمان ببرد)..."
                    else "در حال تولید تصویر با gemini-nano-banana-2.1 (ممکن است ۳۰ تا ۶۰ ثانیه زمان ببرد)..."
                } else {
                    if (sourcePhoto != null) "Editing image with gemini-nano-banana-2.1 (may take 30-60s)..."
                    else "Generating image with gemini-nano-banana-2.1 (may take 30-60s)..."
                }
            )
        }

        imageGenJob = vm.vmScope.launch {
            val res = activeImageGenerator.generateOrEditImage(
                prompt = prompt,
                aspectRatio = ratio,
                sourceBitmap = sourcePhoto,
                isPersian = isFa
            )
            res.fold(
                onSuccess = { output ->
                    val appCtx = context ?: DevenPersistenceManager.safeAppContext()
                    val savedFile = appCtx?.let {
                        GeminiDocumentAndImageHelper.saveBitmapToExportCache(it, output.bitmap)
                    }
                    val record = GeneratedAiImageRecord(
                        id = "ai_img_${System.currentTimeMillis()}",
                        prompt = prompt,
                        aspectRatio = ratio,
                        bitmap = output.bitmap,
                        isEditedFromPhoto = sourcePhoto != null,
                        savedFilePath = savedFile?.absolutePath,
                        modelUsed = output.modelUsed,
                        latencyMs = output.latencyMs,
                        createdAt = vm.timeFormat.format(Date())
                    )
                    val okBanner = if (isFa) {
                        "تصویر با ${output.modelUsed} در ${output.latencyMs}ms تولید شد (${ratio.label})."
                    } else {
                        "Image generated via ${output.modelUsed} in ${output.latencyMs}ms (${ratio.label})."
                    }
                    _aiImageStudioState.update { cur ->
                        cur.copy(
                            isGenerating = false,
                            latestImage = record,
                            history = (listOf(record) + cur.history).take(8),
                            errorMessage = null,
                            statusMessage = okBanner
                        )
                    }
                    _uiState.update { it.copy(lastStatusBanner = okBanner) }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "تولید تصویر با خطا مواجه شد."
                    } else {
                        "AI image generation failed."
                    }
                    _aiImageStudioState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = msg,
                            statusMessage = null
                        )
                    }
                    _uiState.update { it.copy(lastStatusBanner = msg) }
                }
            )
        }
    }

    fun attachGeneratedImageToConsoleForEdit(record: GeneratedAiImageRecord) {
        vm.wave13Coordinator.attachConsolePhotoBitmap(
            bitmap = record.bitmap,
            label = "ai_${record.aspectRatio.label.replace(':', 'x')}.png"
        )
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "تصویر تولیدشده برای ویرایش یا تحلیل چندوجهی به کنسول پیوست شد."
                } else {
                    "Attached generated image to Console for further analysis or editing."
                }
            )
        }
    }

    fun shareGeneratedImage(context: Context, record: GeneratedAiImageRecord): Boolean {
        val isFa = _uiState.value.isPersian
        val path = record.savedFilePath
        if (path.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    lastStatusBanner = if (isFa) "فایل تصویر برای اشتراک‌گذاری هنوز آماده نیست."
                    else "Image file is not cached for sharing yet."
                )
            }
            return false
        }
        return GeminiDocumentAndImageHelper.shareSavedImageFile(context, path, record.prompt, isFa)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 3. REAL GITHUB REST API V3 BRANCHES, ISSUES & PULL REQUESTS
    // ═══════════════════════════════════════════════════════════════════════

    fun loadGitHubBranches(repoSlugOverride: String = "") {
        val isFa = _uiState.value.isPersian
        val slug = repoSlugOverride.trim()
            .ifBlank { vm.wave13Coordinator.githubExplorerState.value.repoSlug }
            .ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        if (slug.isBlank()) return
        githubBranchesJob?.cancel()
        _githubWriteOpsState.update { it.copy(isLoadingBranches = true, lastError = null) }
        githubBranchesJob = vm.vmScope.launch {
            val res = vm.advancedEnginesCoordinator.activeGitHubClientRef.listBranches(
                repoSlug = slug,
                sessionPat = vm.wave13Coordinator.currentGitHubSessionPat(),
                isPersian = isFa
            )
            res.fold(
                onSuccess = { branches ->
                    _githubWriteOpsState.update {
                        it.copy(
                            branches = branches,
                            isLoadingBranches = false,
                            lastError = null
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Failed to load branches"
                    _githubWriteOpsState.update {
                        it.copy(isLoadingBranches = false, lastError = msg)
                    }
                }
            )
        }
    }

    fun createLiveGitHubIssue(
        repoSlug: String,
        title: String,
        body: String,
        labelsCsv: String
    ) {
        val isFa = _uiState.value.isPersian
        val cleanSlug = repoSlug.trim()
            .ifBlank { vm.wave13Coordinator.githubExplorerState.value.repoSlug }
            .ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val labels = labelsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }

        githubWriteJob?.cancel()
        _githubWriteOpsState.update {
            it.copy(isSubmitting = true, lastError = null, lastSuccessSummary = null)
        }
        githubWriteJob = vm.vmScope.launch {
            val res = vm.advancedEnginesCoordinator.activeGitHubClientRef.createIssue(
                repoSlug = cleanSlug,
                title = title,
                body = body,
                labels = labels,
                sessionPat = vm.wave13Coordinator.currentGitHubSessionPat(),
                isPersian = isFa
            )
            res.fold(
                onSuccess = { created ->
                    val artifact = GitHubCreatedArtifact(
                        id = "gh_issue_${created.number}_${System.currentTimeMillis()}",
                        kind = created.kind,
                        number = created.number,
                        title = created.title,
                        htmlUrl = created.htmlUrl,
                        stateLabel = created.stateLabel,
                        repoSlug = created.repoSlug,
                        createdAt = vm.timeFormat.format(Date())
                    )
                    val summary = if (isFa) {
                        "Issue #${created.number} با موفقیت روی ${created.repoSlug} ساخته شد (${created.latencyMs}ms)."
                    } else {
                        "Created live Issue #${created.number} on ${created.repoSlug} (${created.latencyMs}ms)."
                    }
                    _githubWriteOpsState.update { cur ->
                        cur.copy(
                            isSubmitting = false,
                            lastError = null,
                            lastSuccessSummary = summary,
                            createdArtifacts = (listOf(artifact) + cur.createdArtifacts).take(12)
                        )
                    }
                    _uiState.update { it.copy(lastStatusBanner = summary) }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "ساخت Issue روی GitHub ناموفق بود."
                    } else {
                        "Creating GitHub Issue failed."
                    }
                    _githubWriteOpsState.update { it.copy(isSubmitting = false, lastError = msg) }
                    _uiState.update { it.copy(lastStatusBanner = msg) }
                }
            )
        }
    }

    fun createLiveGitHubPullRequest(
        repoSlug: String,
        title: String,
        body: String,
        headBranch: String,
        baseBranch: String,
        isDraft: Boolean
    ) {
        val isFa = _uiState.value.isPersian
        val cleanSlug = repoSlug.trim()
            .ifBlank { vm.wave13Coordinator.githubExplorerState.value.repoSlug }
            .ifBlank { _uiState.value.githubRepoInspection.repoSlug }

        githubWriteJob?.cancel()
        _githubWriteOpsState.update {
            it.copy(isSubmitting = true, lastError = null, lastSuccessSummary = null)
        }
        githubWriteJob = vm.vmScope.launch {
            val res = vm.advancedEnginesCoordinator.activeGitHubClientRef.createPullRequest(
                repoSlug = cleanSlug,
                title = title,
                body = body,
                headBranch = headBranch,
                baseBranch = baseBranch,
                isDraft = isDraft,
                sessionPat = vm.wave13Coordinator.currentGitHubSessionPat(),
                isPersian = isFa
            )
            res.fold(
                onSuccess = { created ->
                    val artifact = GitHubCreatedArtifact(
                        id = "gh_pr_${created.number}_${System.currentTimeMillis()}",
                        kind = created.kind,
                        number = created.number,
                        title = created.title,
                        htmlUrl = created.htmlUrl,
                        stateLabel = created.stateLabel,
                        repoSlug = created.repoSlug,
                        createdAt = vm.timeFormat.format(Date())
                    )
                    val summary = if (isFa) {
                        "Pull Request #${created.number} با موفقیت روی ${created.repoSlug} ساخته شد (${created.latencyMs}ms)."
                    } else {
                        "Created live Pull Request #${created.number} on ${created.repoSlug} (${created.latencyMs}ms)."
                    }
                    _githubWriteOpsState.update { cur ->
                        cur.copy(
                            isSubmitting = false,
                            lastError = null,
                            lastSuccessSummary = summary,
                            createdArtifacts = (listOf(artifact) + cur.createdArtifacts).take(12)
                        )
                    }
                    _uiState.update { it.copy(lastStatusBanner = summary) }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "ساخت Pull Request روی GitHub ناموفق بود."
                    } else {
                        "Creating GitHub Pull Request failed."
                    }
                    _githubWriteOpsState.update { it.copy(isSubmitting = false, lastError = msg) }
                    _uiState.update { it.copy(lastStatusBanner = msg) }
                }
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 4. INTERACTIVE KNOWLEDGE GRAPH LIVE AI AUTO-LINKING
    // ═══════════════════════════════════════════════════════════════════════

    fun runKnowledgeGraphAiAutoLink() {
        val snap = _uiState.value
        val isFa = snap.isPersian
        val notes = snap.obsidianNotes
        if (notes.size < 2) {
            val msg = if (isFa) "حداقل ۲ یادداشت در خزانه برای اتصال خودکار نیاز است."
            else "At least 2 notes are required in the vault for AI auto-linking."
            _knowledgeGraphAutoLinkState.update { it.copy(isRunning = false, lastError = msg) }
            return
        }

        graphAutoLinkJob?.cancel()
        _knowledgeGraphAutoLinkState.update {
            it.copy(isRunning = true, lastError = null)
        }
        graphAutoLinkJob = vm.vmScope.launch {
            val res = activeGraphAutoLinker.discoverSemanticLinks(notes, isFa)
            res.fold(
                onSuccess = { linkResult ->
                    vm.livePipelineCoordinator.recordModelTelemetry(linkResult.modelUsed, linkResult.usedFallback)
                    val additionsByNoteId = linkResult.suggestions.groupBy { it.sourceNoteId }
                    var totalAdded = 0
                    val updatedNotes = _uiState.value.obsidianNotes.map { note ->
                        val newTags = additionsByNoteId[note.id]
                            ?.map { it.wikiLinkTag }
                            ?.filter { tag -> note.wikiLinks.none { it.equals(tag, ignoreCase = true) } }
                            ?.distinct()
                            .orEmpty()
                        if (newTags.isEmpty()) {
                            note
                        } else {
                            totalAdded += newTags.size
                            val appendedLinksBlock = newTags.joinToString(" ")
                            val updatedBody = if (note.markdownBody.contains(appendedLinksBlock)) {
                                note.markdownBody
                            } else {
                                "${note.markdownBody.trimEnd()}\n\n<!-- AI Graph Links -->\n$appendedLinksBlock"
                            }
                            note.copy(
                                wikiLinks = (note.wikiLinks + newTags).distinct(),
                                markdownBody = updatedBody,
                                updatedAt = vm.timeFormat.format(Date())
                            )
                        }
                    }

                    if (totalAdded > 0) {
                        vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes) }
                    }
                    val summaryFa = if (totalAdded > 0) {
                        "اتصال خودکار گراف با ${linkResult.modelUsed}: $totalAdded پیوند معنایی جدید میان ${notes.size} یادداشت کشف و ذخیره شد."
                    } else {
                        "گراف دانش بررسی شد (${notes.size} یادداشت) — پیوندهای معنایی فعلی کامل هستند."
                    }
                    val summaryEn = if (totalAdded > 0) {
                        "AI Graph Auto-Link (${linkResult.modelUsed}): discovered & persisted $totalAdded new semantic WikiLinks across ${notes.size} notes."
                    } else {
                        "Audited ${notes.size} notes via ${linkResult.modelUsed} — existing semantic links are already up to date."
                    }
                    _uiState.update { state ->
                        state.copy(
                            obsidianNotes = updatedNotes,
                            lastStatusBanner = if (state.isPersian) summaryFa else summaryEn
                        )
                    }
                    vm.refreshDerivedSummaries()
                    _knowledgeGraphAutoLinkState.value = KnowledgeGraphAutoLinkState(
                        isRunning = false,
                        lastAddedLinksCount = totalAdded,
                        lastAnalyzedNotesCount = notes.size,
                        lastModelUsed = linkResult.modelUsed,
                        lastSummaryFa = summaryFa,
                        lastSummaryEn = summaryEn,
                        lastError = null,
                        recentSuggestions = linkResult.suggestions
                    )
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                        "اتصال خودکار گراف با Gemini 4 ناموفق بود."
                    } else {
                        "AI Knowledge Graph auto-linking failed."
                    }
                    _knowledgeGraphAutoLinkState.update { it.copy(isRunning = false, lastError = msg) }
                    _uiState.update { it.copy(lastStatusBanner = msg) }
                }
            )
        }
    }
}
