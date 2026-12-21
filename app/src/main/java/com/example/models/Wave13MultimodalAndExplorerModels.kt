package com.example.models

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable

/**
 * In-memory downscaled image attached to the Nexus Console composer for live Gemini 4 multimodal chat.
 */
data class PendingConsoleImage(
    val uri: Uri? = null,
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val estimatedKb: Int,
    val bitmap: Bitmap
)

enum class ContinuousVoicePhase(
    val titleFa: String,
    val titleEn: String
) {
    IDLE("آماده مکالمه صوتی", "Voice Loop Ready"),
    LISTENING("در حال شنیدن صدای شما...", "Listening to you..."),
    THINKING("در حال پردازش با Gemini 4...", "Thinking with Gemini 4..."),
    SPEAKING("در حال خواندن پاسخ...", "Speaking reply...")
}

@Immutable
data class ContinuousVoiceLoopState(
    val isActive: Boolean = false,
    val phase: ContinuousVoicePhase = ContinuousVoicePhase.IDLE,
    val localeTag: String = "fa-IR",
    val partialTranscript: String = "",
    val lastHeardTranscript: String = "",
    val turnsCompleted: Int = 0,
    val errorMessage: String? = null
)

@Immutable
data class GitHubFileNode(
    val name: String,
    val path: String,
    val type: String, // "dir" or "file"
    val sizeBytes: Long = 0L,
    val sha: String = ""
) {
    val isDirectory: Boolean get() = type.equals("dir", ignoreCase = true)
}

@Immutable
data class GitHubCodeExplorerState(
    val repoSlug: String = "",
    val branch: String = "main",
    val currentPath: String = "",
    val entries: List<GitHubFileNode> = emptyList(),
    val isLoadingDirectory: Boolean = false,
    val directoryError: String? = null,
    val selectedFilePath: String = "",
    val selectedFileContent: String = "",
    val selectedFileSizeBytes: Long = 0L,
    val isSelectedFileTruncated: Boolean = false,
    val isLoadingFile: Boolean = false,
    val fileError: String? = null,
    val codeReviewMarkdown: String = "",
    val codeReviewModelUsed: String = "",
    val codeReviewLatencyMs: Long = 0L,
    val isCodeReviewLoading: Boolean = false,
    val codeReviewError: String? = null,
    val hasSessionPat: Boolean = false,
    val sessionPatMasked: String = ""
)

@Immutable
data class LiveForgeStudioState(
    val isBenchmarkLoading: Boolean = false,
    val benchmarkError: String? = null,
    val lastBenchmarkSummaryFa: String = "",
    val lastBenchmarkSummaryEn: String = "",
    val isCompressionLoading: Boolean = false,
    val compressionError: String? = null,
    val lastCompressedPreview: String = "",
    val isRefactorLoading: Boolean = false,
    val refactorError: String? = null,
    val lastRefactorTitle: String = "",
    val lastRefactorSummary: String = "",
    val lastRefactorModelUsed: String = ""
)

@Immutable
data class DocumentExportUiState(
    val isExporting: Boolean = false,
    val lastExportedFileName: String = "",
    val lastExportFormatLabel: String = "",
    val lastExportBytes: Long = 0L,
    val lastError: String? = null
)
