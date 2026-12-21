package com.example.models

import com.example.cloud.PromptScoreBreakdown

data class PipelineSyncEvent(
    val id: String,
    val sourceSubsystem: String,
    val targetSubsystem: String,
    val title: String,
    val summaryFa: String,
    val summaryEn: String,
    val timestamp: String
)

sealed interface VaultRagUiState {
    data object Idle : VaultRagUiState
    data class Loading(val question: String) : VaultRagUiState
    data class Success(
        val question: String,
        val answerMarkdown: String,
        val citedNoteTitles: List<String> = emptyList(),
        val followUpSuggestions: List<String> = emptyList(),
        val confidencePercent: Int = 90,
        val retrievedSourcesCount: Int = 0,
        val latencyMs: Long = 0L
    ) : VaultRagUiState
    data class Error(val question: String, val message: String) : VaultRagUiState
}

data class UnifiedLivePipelineState(
    val autoPipelineEnabled: Boolean = true,
    val autoSyncedNotesCount: Int = 0,
    val contextInjectionsCount: Int = 0,
    val pipelineFeed: List<PipelineSyncEvent> = emptyList(),
    val vaultRagState: VaultRagUiState = VaultRagUiState.Idle,
    val noteEnrichmentLoading: Boolean = false,
    val noteEnrichmentError: String? = null,
    val notebookLmAiLoading: Boolean = false,
    val notebookLmAiError: String? = null,
    val forgeAiLoading: Boolean = false,
    val forgeAiError: String? = null,
    val lastPromptScoreBreakdown: PromptScoreBreakdown? = null,
    val mcpLiveLoading: Boolean = false,
    val mcpLiveError: String? = null,
    val mcpLastDiscoverySummary: String = "",
    val projectDecompositionLoading: Boolean = false,
    val projectDecompositionError: String? = null,
    val councilAiError: String? = null,
    val workflowLiveError: String? = null,
    val orchestrationLiveError: String? = null,
    val channelsLiveError: String? = null,
    val autopilotLiveError: String? = null,
    val backgroundThinkingError: String? = null,
    val steroidsAiLoading: Boolean = false,
    val steroidsLiveError: String? = null,
    val steroidsLastAiSummary: String = "",
    val activeModelId: String = "gemini-4-hydrogen",
    val lastAiUsedFallback: Boolean = false,
    val promptChainLoading: Boolean = false,
    val promptChainError: String? = null,
    val seamlessPipelineLoading: Boolean = false,
    val seamlessPipelineError: String? = null,
    val daisyChainLoading: Boolean = false,
    val daisyChainError: String? = null,
    val githubInspectLoading: Boolean = false,
    val githubInspectError: String? = null
)
