package com.example.models

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable

enum class ConsoleDocumentKind(
    val badgeFa: String,
    val badgeEn: String
) {
    PDF("PDF", "PDF"),
    CODE_OR_TEXT("کد / متن", "CODE / TEXT")
}

/**
 * In-memory attached document (PDF or code/text file picked via Android OpenDocument SAF)
 * queued for live multimodal Gemini 4 streaming analysis in Nexus Console.
 */
data class PendingConsoleDocument(
    val uri: Uri? = null,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: ConsoleDocumentKind,
    val pdfBytes: ByteArray? = null,
    val textContent: String? = null,
    val isTruncated: Boolean = false
) {
    val estimatedKb: Int
        get() = (sizeBytes / 1024L).toInt().coerceAtLeast(1)
}

enum class AiImageAspectRatioOption(
    val label: String,
    val titleFa: String,
    val titleEn: String
) {
    SQUARE_1_1("1:1", "مربع ۱:۱", "Square 1:1"),
    LANDSCAPE_16_9("16:9", "عریض ۱۶:۹", "Wide 16:9"),
    PORTRAIT_9_16("9:16", "عمودی ۹:۱۶", "Portrait 9:16"),
    CLASSIC_4_3("4:3", "کلاسیک ۴:۳", "Classic 4:3")
}

data class GeneratedAiImageRecord(
    val id: String,
    val prompt: String,
    val aspectRatio: AiImageAspectRatioOption,
    val bitmap: Bitmap,
    val isEditedFromPhoto: Boolean = false,
    val savedFilePath: String? = null,
    val modelUsed: String = "gemini-nano-banana-2.1",
    val latencyMs: Long = 0L,
    val createdAt: String = ""
)

data class AiImageStudioState(
    val isGenerating: Boolean = false,
    val promptInput: String = "",
    val selectedAspectRatio: AiImageAspectRatioOption = AiImageAspectRatioOption.SQUARE_1_1,
    val latestImage: GeneratedAiImageRecord? = null,
    val history: List<GeneratedAiImageRecord> = emptyList(),
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

@Immutable
data class GitHubCreatedArtifact(
    val id: String,
    val kind: String, // "ISSUE" or "PR"
    val number: Int,
    val title: String,
    val htmlUrl: String,
    val stateLabel: String,
    val repoSlug: String,
    val createdAt: String
)

@Immutable
data class GitHubWriteOpsState(
    val branches: List<String> = emptyList(),
    val isLoadingBranches: Boolean = false,
    val isSubmitting: Boolean = false,
    val lastError: String? = null,
    val lastSuccessSummary: String? = null,
    val createdArtifacts: List<GitHubCreatedArtifact> = emptyList()
)

@Immutable
data class KnowledgeGraphAutoLinkSuggestion(
    val sourceNoteId: String,
    val sourceTitle: String,
    val targetTitle: String,
    val wikiLinkTag: String,
    val rationale: String = ""
)

@Immutable
data class KnowledgeGraphAutoLinkState(
    val isRunning: Boolean = false,
    val lastAddedLinksCount: Int = 0,
    val lastAnalyzedNotesCount: Int = 0,
    val lastModelUsed: String = "",
    val lastSummaryFa: String = "",
    val lastSummaryEn: String = "",
    val lastError: String? = null,
    val recentSuggestions: List<KnowledgeGraphAutoLinkSuggestion> = emptyList()
)
