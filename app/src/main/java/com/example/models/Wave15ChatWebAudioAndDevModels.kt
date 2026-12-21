package com.example.models

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.skills.RecordedSkill

/**
 * Kanban board stage for ProjectTask items.
 * Backwards-compatible: defaults to DONE when isCompleted == true, else TODO.
 */
enum class TaskKanbanStage(
    val titleFa: String,
    val titleEn: String,
    val badge: String
) {
    TODO("در صف انجام", "To Do", "TODO"),
    IN_PROGRESS("در حال انجام", "In Progress", "DOING"),
    DONE("انجام‌شده", "Done", "DONE")
}

/**
 * Clickable web citation returned by Gemini 4 Google Search Grounding.
 */
@Immutable
data class WebCitationSource(
    val title: String,
    val uri: String,
    val domain: String = ""
)

/**
 * Pending audio memo or SAF-picked audio file attached to the Nexus Console composer.
 */
data class PendingConsoleAudio(
    val uri: Uri? = null,
    val filePath: String? = null,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationSec: Int = 0,
    val audioBytes: ByteArray
) {
    val sizeKb: Int get() = (sizeBytes / 1024L).toInt().coerceAtLeast(1)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingConsoleAudio) return false
        return uri == other.uri &&
            filePath == other.filePath &&
            displayName == other.displayName &&
            mimeType == other.mimeType &&
            sizeBytes == other.sizeBytes &&
            durationSec == other.durationSec &&
            audioBytes.contentEquals(other.audioBytes)
    }

    override fun hashCode(): Int {
        var result = uri?.hashCode() ?: 0
        result = 31 * result + (filePath?.hashCode() ?: 0)
        result = 31 * result + displayName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + sizeBytes.hashCode()
        result = 31 * result + durationSec
        result = 31 * result + audioBytes.contentHashCode()
        return result
    }
}

@Immutable
data class AudioRecorderState(
    val isRecording: Boolean = false,
    val elapsedSec: Int = 0,
    val isAnalyzing: Boolean = false,
    val errorMessage: String? = null
)

@Immutable
data class AudioMeetingAnalysisResult(
    val summaryMarkdown: String,
    val keyDecisions: List<String> = emptyList(),
    val actionItems: List<String> = emptyList(),
    val modelUsed: String = "gemini-4-hydrogen",
    val latencyMs: Long = 0L,
    val usedFallback: Boolean = false
)

/**
 * Live GitHub Open Issue or Pull Request item from REST API v3.
 */
@Immutable
data class GitHubLiveInboxItem(
    val number: Int,
    val title: String,
    val body: String,
    val authorLogin: String,
    val isPullRequest: Boolean,
    val state: String,
    val htmlUrl: String,
    val commentsCount: Int = 0,
    val updatedAt: String = "",
    val labels: List<String> = emptyList()
)

@Immutable
data class GitHubPullRequestDiffFile(
    val filename: String,
    val status: String,
    val additions: Int,
    val deletions: Int,
    val patch: String
)

@Immutable
data class GitHubInboxState(
    val repoSlug: String = "",
    val items: List<GitHubLiveInboxItem> = emptyList(),
    val filterMode: String = "ALL", // "ALL", "PR", "ISSUE"
    val isLoadingItems: Boolean = false,
    val loadError: String? = null,
    val selectedItem: GitHubLiveInboxItem? = null,
    val diffFiles: List<GitHubPullRequestDiffFile> = emptyList(),
    val isLoadingDiff: Boolean = false,
    val diffError: String? = null,
    val aiReviewMarkdown: String = "",
    val aiReviewModelUsed: String = "",
    val aiReviewLatencyMs: Long = 0L,
    val isReviewingDiff: Boolean = false,
    val reviewError: String? = null,
    val commentDraft: String = "",
    val isPostingComment: Boolean = false,
    val commentError: String? = null,
    val lastPostedCommentUrl: String = ""
)

@Immutable
data class TextToSkillBuilderState(
    val promptText: String = "",
    val isGenerating: Boolean = false,
    val generatedSkill: RecordedSkill? = null,
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
    val errorMessage: String? = null,
    val lastSavedTitle: String = ""
)
