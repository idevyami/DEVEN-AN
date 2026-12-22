package com.example.models

// ═══════════════════════════════════════════════════════════════════════════
// KNOWLEDGE VAULT (OBSIDIAN / NOTEBOOKLM), PROMPT FORGE & MCP CONDUIT MODELS
// ═══════════════════════════════════════════════════════════════════════════

enum class ExternalAgentTarget(
    val displayName: String,
    val badge: String,
    val formatHint: String
) {
    CLAUDE_CODE("Claude Code (CLI / Agent)", "XML + BASH", "<context> + <constraints> + <verification>"),
    CURSOR_COMPOSER("Cursor Composer (.cursorrules)", "MDC + DIFF", "Multi-file composer spec + rule directives"),
    WINDSURF_CASCADE("Windsurf Cascade Flow", "CASCADE", "Stepwise tool-call & memory context blocks"),
    GEMINI_CODE_ASSIST("Gemini 4 Coding", "GROUNDED", "Deep architecture reasoning + Kotlin/Compose spec"),
    CLINE_ROO("Cline / Roo Autonomous", "MCP-READY", "Autonomous MCP tool execution + file tree contract")
}

data class CompiledPromptArtifact(
    val id: String,
    val title: String,
    val targetAgent: ExternalAgentTarget,
    val rawDirective: String,
    val compiledContent: String,
    val includedMemoryIds: List<String>,
    val estimatedTokens: Int,
    val qualityScore: Int,
    val versionTag: String,
    val timestamp: String
)

data class McpToolSpec(
    val name: String,
    val description: String,
    val inputSchemaSummary: String,
    val samplePayload: String
)

data class McpServerNode(
    val id: String,
    val name: String,
    val endpoint: String,
    val transportType: String,
    val isConnected: Boolean,
    val latencyMs: Int,
    val tools: List<McpToolSpec>,
    val resources: List<String>,
    val lastRpcOutput: String = ""
)

data class ObsidianVaultNote(
    val id: String,
    val title: String,
    val folder: String,
    val tags: List<String>,
    val wikiLinks: List<String>,
    val yamlFrontmatter: String,
    val markdownBody: String,
    val syncTier: String,
    val updatedAt: String,
    val graphX: Float = 0.5f,
    val graphY: Float = 0.5f,
    val projectId: String? = null,
    val scope: ContextScope = ContextScope.PROJECT
)

data class NotebookLmSourceBundle(
    val id: String,
    val title: String,
    val sourceCount: Int,
    val totalWords: Int,
    val audioOverviewFocus: String,
    val citationsReady: Boolean,
    val compiledDocument: String,
    val podcastBriefingPrompt: String,
    val createdAt: String
)

data class StorageTierStatus(
    val tierId: String,
    val nameFa: String,
    val nameEn: String,
    val status: String,
    val syncedItemsCount: Int,
    val lastSyncTime: String,
    val detailsFa: String,
    val detailsEn: String
)

enum class VaultNoteTemplateType(
    val badge: String,
    val titleFa: String,
    val titleEn: String,
    val defaultFolder: String,
    val defaultTags: String
) {
    MEETING_NOTES(
        badge = "MEETING",
        titleFa = "صورت‌جلسه",
        titleEn = "Meeting Notes",
        defaultFolder = "03_Meetings",
        defaultTags = "#deven/meeting #decisions #action-items"
    ),
    ARCHITECTURE_ADR(
        badge = "ADR",
        titleFa = "تصمیم معماری",
        titleEn = "Architecture ADR",
        defaultFolder = "01_Knowledge_Graph",
        defaultTags = "#deven/adr #architecture #locked"
    ),
    DAILY_FOCUS_LOG(
        badge = "DAILY",
        titleFa = "گزارش روزانه",
        titleEn = "Daily Focus Log",
        defaultFolder = "04_Daily_Logs",
        defaultTags = "#deven/daily #focus #journal"
    )
}

data class ObsidianVaultNoteEntry(
    val id: String,
    val projectId: String,
    val relativePath: String,
    val title: String,
    val yamlFrontmatter: String,
    val markdownBody: String,
    val wikiLinks: List<String>,
    val overwriteAuthorized: Boolean = false,
    val lastSyncedAt: String
)

data class HonestNotebookLmBundle(
    val id: String,
    val projectId: String,
    val bundleTitle: String,
    val formatBadge: String = "HONEST EXPORT/IMPORT (.MD + CITATION JSON)",
    val includedSourcesCount: Int,
    val exportedMarkdownPreview: String,
    val importedDigestSummaryFa: String,
    val importedDigestSummaryEn: String,
    val lastUpdatedAt: String
)

data class PromptRevisionSnapshot(
    val id: String,
    val promptArtifactId: String,
    val versionTag: String,
    val targetAgent: ExternalAgentTarget,
    val refinementFocusNote: String,
    val compiledElevenSectionSpec: String,
    val includedFactsCount: Int,
    val includedCouncilSynthesis: Boolean,
    val qualityScore: Int,
    val timestamp: String
)

data class FtsSearchResultItem(
    val docId: String,
    val category: String,
    val title: String,
    val snippet: String,
    val tagsOrMeta: String,
    val rankBadge: String = "FTS4 MATCH"
)

data class ZipExportPackageResult(
    val zipFilePath: String,
    val entriesCount: Int,
    val totalBytes: Long,
    val markdownReport: String,
    val createdAt: String
)

data class HybridSemanticSearchHit(
    val docId: String,
    val category: String,
    val title: String,
    val snippet: String,
    val lexicalFtsScore: Int,
    val semanticCosinePercent: Int,
    val hybridFusedScore: Int,
    val matchedConceptTags: List<String>,
    val clusterName: String
)

data class SemanticKnowledgeCluster(
    val id: String,
    val clusterTitleFa: String,
    val clusterTitleEn: String,
    val dominantThemeBadge: String,
    val memberNoteIds: List<String>,
    val memberNoteTitles: List<String>,
    val cohesionScorePercent: Int,
    val bridgeWikiLinksCount: Int,
    val summaryFa: String,
    val summaryEn: String
)

data class McpJsonSchemaFieldCheck(
    val fieldName: String,
    val expectedType: String,
    val actualType: String,
    val isRequired: Boolean,
    val passed: Boolean,
    val detailFa: String,
    val detailEn: String
)

data class McpSchemaValidationResult(
    val id: String = "schema_init",
    val serverId: String = "mcp_obsidian",
    val toolName: String = "upsert_obsidian_note",
    val schemaVersionBadge: String = "JSON-SCHEMA-2020-12",
    val rawPayloadTested: String = """{"title": "Architecture Spec", "folder": "01_Graph", "tags": ["#deven", "#verified"]}""",
    val fieldChecks: List<McpJsonSchemaFieldCheck> = emptyList(),
    val isContractValid: Boolean = true,
    val compliancePercent: Int = 100,
    val summaryFa: String = "قرارداد JSON Schema ابزار MCP با انطباق ۱۰۰٪ و بدون خطای نوع داده تایید شد.",
    val summaryEn: String = "MCP Tool JSON Schema Contract validated with 100% type & required-field compliance.",
    val validatedAt: String = "20:50:00"
)

data class PromptTokenCompressionReport(
    val id: String = "comp_init",
    val targetPromptId: String = "",
    val originalTokensCount: Int = 640,
    val compressedTokensCount: Int = 410,
    val tokenSavingsPercent: Int = 36,
    val lockedConstraintsPreservedCount: Int = 6,
    val codeBlocksPreservedCount: Int = 2,
    val hundredPercentInvariantsIntact: Boolean = true,
    val compressedPreviewText: String = "",
    val summaryFa: String = "فشرده‌سازی معنایی پرامپت: ۳۶٪ کاهش مصرف توکن با حفظ ۱۰۰٪ محدودیت‌های قفل‌شده و بلوک‌های کد.",
    val summaryEn: String = "Semantic Prompt Compression: 36% token savings with 100% locked constraints & code blocks intact.",
    val compressedAt: String = "20:50:00"
)
