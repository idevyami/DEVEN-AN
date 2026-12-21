package com.example.viewmodel

import android.content.Context
import com.example.cloud.GeminiWave19EngineeringAndVaultService
import com.example.cloud.GeminiWave19Gateway
import com.example.data.DevenPersistenceManager
import com.example.models.DisplayDensityMode
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.HistoryArchiveCategory
import com.example.models.HistoryArchiveEntry
import com.example.models.HistoryArchiveManager
import com.example.models.ObsidianVaultNote
import com.example.models.PrEngineeringSuiteUiState
import com.example.models.TaskReminderEntry
import com.example.models.TaskReminderRepeat
import com.example.models.VaultEnrichmentUiState
import com.example.models.WeeklyProductivityCalculator
import com.example.nativeops.TaskReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.models.DevenDateFormats

/**
 * Wave 19 Coordinator managing:
 * - Persistent searchable Debug & AI Output History Archive (FIFO cap 60, pinned protection)
 * - PR Automated Unit-Test Generation & Structured Security Audits (Gemini 4)
 * - Vault Note Summarization & Smart [[WikiLink]] / #tag Linking
 * - WorkManager-backed Smart Task Reminders
 * - Adaptive Display Density Mode (STANDARD / COMPACT)
 */
internal class MainWave19StabilityAndIntegrationCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState

    private val defaultGateway: GeminiWave19Gateway by lazy {
        GeminiWave19EngineeringAndVaultService()
    }
    internal var gatewayOverrideForTest: GeminiWave19Gateway? = null

    private fun activeGateway(): GeminiWave19Gateway = gatewayOverrideForTest ?: defaultGateway

    private val _historyArchive = MutableStateFlow(DevenPersistenceManager.loadSavedHistoryArchive())
    val historyArchive: StateFlow<List<HistoryArchiveEntry>> = _historyArchive.asStateFlow()

    private val _prEngineeringState = MutableStateFlow(PrEngineeringSuiteUiState())
    val prEngineeringState: StateFlow<PrEngineeringSuiteUiState> = _prEngineeringState.asStateFlow()

    private val _vaultEnrichmentState = MutableStateFlow(VaultEnrichmentUiState())
    val vaultEnrichmentState: StateFlow<VaultEnrichmentUiState> = _vaultEnrichmentState.asStateFlow()

    private val _taskReminders = MutableStateFlow(DevenPersistenceManager.loadSavedTaskReminders())
    val taskReminders: StateFlow<List<TaskReminderEntry>> = _taskReminders.asStateFlow()

    private val _displayDensityMode = MutableStateFlow(DevenPersistenceManager.loadDisplayDensityMode())
    val displayDensityMode: StateFlow<DisplayDensityMode> = _displayDensityMode.asStateFlow()

    private var prTestsJob: Job? = null
    private var prSecurityJob: Job? = null
    private var vaultEnrichmentJob: Job? = null

    fun cancelAll() {
        prTestsJob?.cancel()
        prSecurityJob?.cancel()
        vaultEnrichmentJob?.cancel()
    }

    // ─── Unified History Archive ──────────────────────────────────────────────

    fun recordHistoryEntry(
        category: HistoryArchiveCategory,
        title: String,
        summary: String,
        fullContent: String,
        modelUsed: String = "",
        latencyMs: Long = 0L
    ): HistoryArchiveEntry {
        val entry = HistoryArchiveEntry(
            id = "hist_${category.name.lowercase()}_${System.nanoTime()}",
            category = if (category == HistoryArchiveCategory.ALL) HistoryArchiveCategory.DEBUG_TRACE else category,
            title = title.trim().ifBlank { category.labelEn },
            summary = summary.trim().take(240),
            fullContent = fullContent.trim(),
            modelUsed = modelUsed,
            latencyMs = latencyMs,
            timestampLabel = WeeklyProductivityCalculator.formatNowLabel(),
            isPinned = false
        )
        _historyArchive.update { existing ->
            val updated = HistoryArchiveManager.appendWithCap(existing, entry)
            vm.persistOnIo { DevenPersistenceManager.saveHistoryArchive(updated) }
            updated
        }
        return entry
    }

    fun togglePinHistoryEntry(id: String) {
        _historyArchive.update { list ->
            val updated = list.map { if (it.id == id) it.copy(isPinned = !it.isPinned) else it }
            vm.persistOnIo { DevenPersistenceManager.saveHistoryArchive(updated) }
            updated
        }
    }

    fun deleteHistoryEntry(id: String) {
        _historyArchive.update { list ->
            val updated = list.filterNot { it.id == id }
            vm.persistOnIo { DevenPersistenceManager.saveHistoryArchive(updated) }
            updated
        }
    }

    fun clearUnpinnedHistory() {
        _historyArchive.update { list ->
            val updated = list.filter { it.isPinned }
            vm.persistOnIo { DevenPersistenceManager.saveHistoryArchive(updated) }
            updated
        }
    }

    fun saveHistoryEntryToVault(entryId: String): ObsidianVaultNote? {
        val entry = _historyArchive.value.firstOrNull { it.id == entryId } ?: return null
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val note = ObsidianVaultNote(
            id = "obs_hist_${System.currentTimeMillis()}",
            title = "${entry.category.badge} • ${entry.title.take(42)}",
            folder = "04-AI-Archive",
            tags = listOf("#ai-archive", "#${entry.category.name.lowercase()}"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
            yamlFrontmatter = "---\ntype: ai-archive\ncategory: ${entry.category.name}\nmodel: ${entry.modelUsed}\ncreated: $stamp\n---",
            markdownBody = "# ${entry.title}\n\n> ${entry.summary}\n\n${entry.fullContent}",
            syncTier = "Tier 1 • Local-First Vault",
            updatedAt = stamp
        )
        _uiState.update { cur ->
            val updated = listOf(note) + cur.obsidianNotes
            vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updated) }
            cur.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = note.id,
                lastStatusBanner = if (cur.isPersian) {
                    "رکورد تاریخچه «${entry.title}» در خزانه ذخیره شد."
                } else {
                    "Saved history entry '${entry.title}' to Vault."
                }
            )
        }
        return note
    }

    // ─── PR Automated Unit Tests & Security Audit ─────────────────────────────

    fun generatePrTestsForFile(file: GitHubPullRequestDiffFile) {
        val inbox = vm.wave15Coordinator.githubInboxState.value
        val prNumber = inbox.selectedItem?.number ?: 0
        val slug = inbox.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val isFa = _uiState.value.isPersian

        prTestsJob?.cancel()
        _prEngineeringState.update { cur ->
            val resetForNewFile = cur.activeFilename != file.filename
            (if (resetForNewFile) PrEngineeringSuiteUiState(activeFilename = file.filename) else cur)
                .copy(activeFilename = file.filename, isGeneratingTests = true, errorMessage = null)
        }

        prTestsJob = vm.vmScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    activeGateway().generatePrUnitTests(slug, prNumber, file, isFa)
                }
                res.onSuccess { result ->
                    _prEngineeringState.update {
                        it.copy(
                            activeFilename = file.filename,
                            isGeneratingTests = false,
                            generatedTests = result,
                            errorMessage = null
                        )
                    }
                    recordHistoryEntry(
                        category = HistoryArchiveCategory.PR_TESTS,
                        title = "PR #$prNumber Tests • ${file.filename.substringAfterLast('/')}",
                        summary = if (isFa) "تست واحد خودکار تولید شد (${result.latencyMs}ms)" else "Generated unit tests (${result.latencyMs}ms)",
                        fullContent = result.testCode,
                        modelUsed = result.modelUsed,
                        latencyMs = result.latencyMs
                    )
                }.onFailure { err ->
                    _prEngineeringState.update {
                        it.copy(
                            isGeneratingTests = false,
                            errorMessage = err.localizedMessage
                                ?: if (isFa) "تولید تست واحد ناموفق بود." else "Unit test generation failed."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun runPrSecurityAuditForFile(file: GitHubPullRequestDiffFile) {
        val inbox = vm.wave15Coordinator.githubInboxState.value
        val prNumber = inbox.selectedItem?.number ?: 0
        val slug = inbox.repoSlug.ifBlank { _uiState.value.githubRepoInspection.repoSlug }
        val isFa = _uiState.value.isPersian

        prSecurityJob?.cancel()
        _prEngineeringState.update { cur ->
            val resetForNewFile = cur.activeFilename != file.filename
            (if (resetForNewFile) PrEngineeringSuiteUiState(activeFilename = file.filename) else cur)
                .copy(activeFilename = file.filename, isAuditingSecurity = true, errorMessage = null)
        }

        prSecurityJob = vm.vmScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    activeGateway().auditPrSecurity(slug, prNumber, file, isFa)
                }
                res.onSuccess { report ->
                    _prEngineeringState.update {
                        it.copy(
                            activeFilename = file.filename,
                            isAuditingSecurity = false,
                            securityReport = report,
                            errorMessage = null
                        )
                    }
                    recordHistoryEntry(
                        category = HistoryArchiveCategory.PR_SECURITY,
                        title = "PR #$prNumber Security • ${file.filename.substringAfterLast('/')}",
                        summary = "${report.findings.size} finding(s) • ${report.summary.take(120)}",
                        fullContent = report.toMarkdownReport(isFa),
                        modelUsed = report.modelUsed,
                        latencyMs = report.latencyMs
                    )
                }.onFailure { err ->
                    _prEngineeringState.update {
                        it.copy(
                            isAuditingSecurity = false,
                            errorMessage = err.localizedMessage
                                ?: if (isFa) "بازبینی امنیتی ناموفق بود." else "Security audit failed."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun saveMarkdownArtifactToVault(title: String, markdown: String, folder: String = "03-PR-Engineering"): ObsidianVaultNote {
        val stamp = DevenDateFormats.nowDateTimeMinute()
        val note = ObsidianVaultNote(
            id = "obs_pr_${System.currentTimeMillis()}",
            title = title.trim().ifBlank { "PR Artifact • $stamp" },
            folder = folder,
            tags = listOf("#github-pr", "#deven"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
            yamlFrontmatter = "---\ntype: pr-engineering\ncreated: $stamp\n---",
            markdownBody = markdown,
            syncTier = "Tier 1 • Local-First Vault",
            updatedAt = stamp
        )
        _uiState.update { cur ->
            val updated = listOf(note) + cur.obsidianNotes
            vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updated) }
            cur.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = note.id,
                lastStatusBanner = if (cur.isPersian) {
                    "خروجی PR در خزانه «${note.title}» ذخیره شد."
                } else {
                    "Saved PR artifact '${note.title}' to Vault."
                }
            )
        }
        return note
    }

    // ─── Automated Vault Summarization & Smart Wiki-Linking ───────────────────

    fun generateVaultNoteEnrichment(note: ObsidianVaultNote) {
        val isFa = _uiState.value.isPersian
        val existingTitles = _uiState.value.obsidianNotes
            .filterNot { it.id == note.id }
            .map { it.title }

        vaultEnrichmentJob?.cancel()
        _vaultEnrichmentState.value = VaultEnrichmentUiState(
            activeNoteId = note.id,
            isGenerating = true
        )

        vaultEnrichmentJob = vm.vmScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    activeGateway().summarizeAndLinkVaultNote(
                        noteId = note.id,
                        noteTitle = note.title,
                        noteBody = note.markdownBody,
                        existingNoteTitles = existingTitles,
                        isPersian = isFa
                    )
                }
                res.onSuccess { enrichment ->
                    _vaultEnrichmentState.value = VaultEnrichmentUiState(
                        activeNoteId = note.id,
                        isGenerating = false,
                        enrichment = enrichment,
                        selectedWikiLinks = enrichment.suggestedWikiLinks.toSet(),
                        selectedTags = enrichment.suggestedTags.toSet(),
                        errorMessage = null
                    )
                    recordHistoryEntry(
                        category = HistoryArchiveCategory.VAULT_SUMMARY,
                        title = "Vault AI • ${note.title.take(40)}",
                        summary = enrichment.summary.take(180),
                        fullContent = buildString {
                            appendLine(enrichment.summary)
                            appendLine()
                            enrichment.keyTakeaways.forEach { appendLine("- $it") }
                            if (enrichment.suggestedWikiLinks.isNotEmpty()) {
                                appendLine()
                                appendLine("Links: ${enrichment.suggestedWikiLinks.joinToString(" ")}")
                            }
                        }.trim(),
                        modelUsed = enrichment.modelUsed,
                        latencyMs = enrichment.latencyMs
                    )
                }.onFailure { err ->
                    _vaultEnrichmentState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = err.localizedMessage
                                ?: if (isFa) "خلاصه‌سازی یادداشت ناموفق بود." else "Note summarization failed."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun toggleSuggestedWikiLink(link: String) {
        _vaultEnrichmentState.update { cur ->
            val next = if (link in cur.selectedWikiLinks) cur.selectedWikiLinks - link else cur.selectedWikiLinks + link
            cur.copy(selectedWikiLinks = next)
        }
    }

    fun toggleSuggestedTag(tag: String) {
        _vaultEnrichmentState.update { cur ->
            val next = if (tag in cur.selectedTags) cur.selectedTags - tag else cur.selectedTags + tag
            cur.copy(selectedTags = next)
        }
    }

    fun applyVaultNoteEnrichment(noteId: String): Boolean {
        val state = _vaultEnrichmentState.value
        val enrichment = state.enrichment?.takeIf { it.noteId == noteId } ?: return false
        val isFa = _uiState.value.isPersian
        var applied = false

        _uiState.update { cur ->
            val updatedNotes = cur.obsidianNotes.map { note ->
                if (note.id != noteId) return@map note
                applied = true
                val mergedTags = (note.tags + state.selectedTags).distinct()
                val mergedLinks = (note.wikiLinks + state.selectedWikiLinks).distinct()
                val tldrHeader = if (isFa) "## خلاصه هوشمند (TL;DR)" else "## AI Summary (TL;DR)"
                val linksHeader = if (isFa) "### پیوندهای مرتبط" else "### Related Notes"
                val enrichmentBlock = buildString {
                    appendLine()
                    appendLine()
                    appendLine(tldrHeader)
                    appendLine(enrichment.summary)
                    if (enrichment.keyTakeaways.isNotEmpty()) {
                        appendLine()
                        enrichment.keyTakeaways.forEach { appendLine("- $it") }
                    }
                    if (state.selectedWikiLinks.isNotEmpty()) {
                        appendLine()
                        appendLine("$linksHeader: ${state.selectedWikiLinks.joinToString("  ")}")
                    }
                }.trimEnd()
                val nextBody = if (note.markdownBody.contains(tldrHeader)) {
                    note.markdownBody.substringBefore(tldrHeader).trimEnd() + enrichmentBlock
                } else {
                    note.markdownBody.trimEnd() + enrichmentBlock
                }
                note.copy(
                    tags = mergedTags,
                    wikiLinks = mergedLinks,
                    markdownBody = nextBody,
                    updatedAt = DevenDateFormats.nowDateTimeMinute()
                )
            }
            if (applied) {
                vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes) }
            }
            cur.copy(
                obsidianNotes = updatedNotes,
                lastStatusBanner = if (applied) {
                    if (isFa) "خلاصه و پیوندهای هوشمند روی یادداشت اعمال شد." else "AI summary & smart links applied to note."
                } else cur.lastStatusBanner
            )
        }
        if (applied) {
            _vaultEnrichmentState.value = VaultEnrichmentUiState()
        }
        return applied
    }

    // ─── WorkManager Smart Task Reminders ─────────────────────────────────────

    fun scheduleTaskReminder(
        context: Context,
        projectId: String,
        taskId: String,
        taskTitle: String,
        delayMinutes: Long,
        repeat: TaskReminderRepeat
    ): TaskReminderEntry {
        val isFa = _uiState.value.isPersian
        val workId = TaskReminderScheduler.scheduleReminder(
            context = context,
            taskId = taskId,
            taskTitle = taskTitle,
            delayMinutes = delayMinutes,
            repeat = repeat,
            isPersian = isFa
        )
        val entry = TaskReminderEntry(
            id = "rem_$taskId",
            projectId = projectId,
            taskId = taskId,
            taskTitle = taskTitle,
            triggerAtMillis = System.currentTimeMillis() + (delayMinutes.coerceAtLeast(1L) * 60_000L),
            repeat = repeat,
            workRequestId = workId,
            isActive = true
        )
        _taskReminders.update { list ->
            val updated = listOf(entry) + list.filterNot { it.taskId == taskId }
            vm.persistOnIo { DevenPersistenceManager.saveTaskReminders(updated) }
            updated
        }
        _uiState.update { cur ->
            cur.copy(
                lastStatusBanner = if (cur.isPersian) {
                    "یادآور هوشمند برای «$taskTitle» زمان‌بندی شد."
                } else {
                    "Scheduled reminder for '$taskTitle'."
                }
            )
        }
        return entry
    }

    fun cancelTaskReminder(context: Context, taskId: String) {
        TaskReminderScheduler.cancelReminder(context, taskId)
        _taskReminders.update { list ->
            val updated = list.filterNot { it.taskId == taskId }
            vm.persistOnIo { DevenPersistenceManager.saveTaskReminders(updated) }
            updated
        }
        _uiState.update { cur ->
            cur.copy(
                lastStatusBanner = if (cur.isPersian) {
                    "یادآور وظیفه لغو شد."
                } else {
                    "Task reminder cancelled."
                }
            )
        }
    }

    // ─── Display Density Mode (Standard / Compact) ────────────────────────────

    fun setDisplayDensityMode(mode: DisplayDensityMode) {
        _displayDensityMode.value = mode
        vm.persistOnIo { DevenPersistenceManager.saveDisplayDensityMode(mode) }
    }

    fun toggleDisplayDensityMode() {
        val next = if (_displayDensityMode.value == DisplayDensityMode.STANDARD) {
            DisplayDensityMode.COMPACT
        } else {
            DisplayDensityMode.STANDARD
        }
        setDisplayDensityMode(next)
    }
}
