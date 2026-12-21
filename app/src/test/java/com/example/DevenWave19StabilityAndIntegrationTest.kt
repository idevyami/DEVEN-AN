package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.GeminiWave19EngineeringAndVaultService
import com.example.cloud.GeminiWave19Gateway
import com.example.data.DevenPersistenceManager
import com.example.models.DisplayDensityMode
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.HistoryArchiveCategory
import com.example.models.HistoryArchiveEntry
import com.example.models.HistoryArchiveManager
import com.example.models.PrFileAiQaState
import com.example.models.PrGeneratedTestsResult
import com.example.models.PrSecurityAuditReport
import com.example.models.PrSecurityFinding
import com.example.models.ProjectTask
import com.example.models.SecurityFindingSeverity
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.models.TaskReminderRepeat
import com.example.models.VaultNoteAiEnrichment
import com.example.models.VaultSmartLinkValidator
import com.example.ui.components.ProjectKanbanBoardView
import com.example.ui.components.Wave18PrDiffViewer
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import android.os.Looper
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave19StabilityAndIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        DevenPersistenceManager.asyncDebounceEnabled = false
    }

    @Test
    fun historyArchive_fifoCapPreservesPinnedAndFiltersCorrectly() {
        val pinned = HistoryArchiveEntry(
            id = "pinned_1",
            category = HistoryArchiveCategory.PR_SECURITY,
            title = "Critical Auth Audit",
            summary = "Token exposure check",
            fullContent = "Details about auth hardening",
            modelUsed = "gemini-4-hydrogen",
            latencyMs = 410L,
            timestampLabel = "12:00",
            isPinned = true
        )
        var list = listOf(pinned)
        for (i in 1..70) {
            list = HistoryArchiveManager.appendWithCap(
                existing = list,
                newEntry = HistoryArchiveEntry(
                    id = "item_$i",
                    category = HistoryArchiveCategory.DEBUG_TRACE,
                    title = "Trace $i",
                    summary = "Step log $i",
                    fullContent = "Payload $i",
                    timestampLabel = "12:0$i"
                ),
                maxEntries = 60
            )
        }

        assertEquals(60, list.size)
        assertTrue(list.any { it.id == "pinned_1" })
        val secHits = HistoryArchiveManager.filterEntries(list, HistoryArchiveCategory.PR_SECURITY, "auth", pinnedOnly = true)
        assertEquals(1, secHits.size)
        assertEquals("pinned_1", secHits.first().id)

        // Persistence round-trip
        DevenPersistenceManager.saveHistoryArchive(list)
        val reloaded = DevenPersistenceManager.loadSavedHistoryArchive()
        assertEquals(60, reloaded.size)
        assertTrue(reloaded.any { it.id == "pinned_1" && it.isPinned })
    }

    @Test
    fun securityAuditAndVaultLinkParsing_strictlyValidatesSchemas() {
        val secJson = """
            {
              "summary": "One medium input-validation issue found.",
              "findings": [
                {"title": "Missing path check", "severity": "MEDIUM", "reason": "Unsanitized filename", "fix": "Normalize path before open"}
              ]
            }
        """.trimIndent()
        val report = GeminiWave19EngineeringAndVaultService.parseSecurityReportJson(
            filename = "VaultWriter.kt",
            rawJson = secJson,
            modelUsed = "gemini-4-hydrogen",
            latencyMs = 320L,
            isPersian = false
        )
        assertEquals(1, report.findings.size)
        assertEquals(SecurityFindingSeverity.MEDIUM, report.findings.first().severity)
        assertTrue(report.toMarkdownReport(false).contains("Missing path check"))

        val filtered = VaultSmartLinkValidator.filterRealNoteWikiLinks(
            rawLinks = listOf("[[DEVEN-Core-Architecture]]", "Ghost Imaginary Note", "Current Note"),
            currentNoteTitle = "Current Note",
            existingTitles = listOf("DEVEN-Core-Architecture", "Current Note", "MCP-Conduit-Bridge")
        )
        assertEquals(listOf("[[DEVEN-Core-Architecture]]"), filtered)
    }

    @Test
    fun viewModel_prEngineeringAndVaultEnrichmentAndReminders_endToEnd() = runBlocking {
        val vm = MainViewModel()
        vm.setWave19GatewayForTest(object : GeminiWave19Gateway {
            override suspend fun generatePrUnitTests(
                repoSlug: String,
                prNumber: Int,
                file: GitHubPullRequestDiffFile,
                isPersian: Boolean
            ): Result<PrGeneratedTestsResult> = Result.success(
                PrGeneratedTestsResult(
                    filename = file.filename,
                    testCode = "@Test fun happyPath() { assertTrue(true) }",
                    modelUsed = "gemini-4-hydrogen",
                    latencyMs = 250L
                )
            )

            override suspend fun auditPrSecurity(
                repoSlug: String,
                prNumber: Int,
                file: GitHubPullRequestDiffFile,
                isPersian: Boolean
            ): Result<PrSecurityAuditReport> = Result.success(
                PrSecurityAuditReport(
                    filename = file.filename,
                    summary = "Clean patch with one low hardening note.",
                    findings = listOf(
                        PrSecurityFinding("Check nullability", SecurityFindingSeverity.LOW, "Nullable arg", "Use requireNotNull")
                    ),
                    modelUsed = "gemini-4-hydrogen",
                    latencyMs = 290L
                )
            )

            override suspend fun summarizeAndLinkVaultNote(
                noteId: String,
                noteTitle: String,
                noteBody: String,
                existingNoteTitles: List<String>,
                isPersian: Boolean
            ): Result<VaultNoteAiEnrichment> = Result.success(
                VaultNoteAiEnrichment(
                    noteId = noteId,
                    summary = "Concise TL;DR summary.",
                    keyTakeaways = listOf("Point A", "Point B"),
                    suggestedTags = listOf("#architecture", "#ai"),
                    suggestedWikiLinks = existingNoteTitles.take(1).map { "[[$it]]" },
                    modelUsed = "gemini-4-hydrogen",
                    latencyMs = 180L
                )
            )
        })

        val diffFile = GitHubPullRequestDiffFile(
            filename = "app/src/Sample.kt",
            status = "modified",
            additions = 8,
            deletions = 2,
            patch = "@@ -1,2 +1,3 @@\n+fun ok() = true"
        )
        vm.generatePrTestsForFile(diffFile)
        vm.runPrSecurityAuditForFile(diffFile)
        awaitCondition {
            vm.prEngineeringState.value.generatedTests != null &&
                vm.prEngineeringState.value.securityReport != null
        }

        assertNotNull(vm.prEngineeringState.value.generatedTests)
        assertNotNull(vm.prEngineeringState.value.securityReport)
        assertTrue(vm.historyArchive.value.any { it.category == HistoryArchiveCategory.PR_TESTS })
        assertTrue(vm.historyArchive.value.any { it.category == HistoryArchiveCategory.PR_SECURITY })

        val note = vm.uiState.value.obsidianNotes.first()
        vm.generateVaultNoteEnrichment(note)
        awaitCondition { vm.vaultEnrichmentState.value.enrichment != null }
        assertTrue(vm.applyVaultNoteEnrichment(note.id))
        val updatedNote = vm.uiState.value.obsidianNotes.first { it.id == note.id }
        assertTrue(updatedNote.tags.contains("#architecture"))

        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val rem = vm.scheduleTaskReminder(ctx, "proj_1", "task_99", "Ship Wave 19", 60L, TaskReminderRepeat.DAILY)
        assertEquals("task_99", rem.taskId)
        assertTrue(vm.taskReminders.value.any { it.taskId == "task_99" })
        vm.cancelTaskReminder(ctx, "task_99")
        assertFalse(vm.taskReminders.value.any { it.taskId == "task_99" })

        vm.setDisplayDensityMode(DisplayDensityMode.COMPACT)
        awaitCondition { DevenPersistenceManager.loadDisplayDensityMode() == DisplayDensityMode.COMPACT }
        assertEquals(DisplayDensityMode.COMPACT, DevenPersistenceManager.loadDisplayDensityMode())
    }

    @Test
    @Config(sdk = [34], qualifiers = "w840dp-h1000dp-xhdpi")
    fun adaptiveTabletLayouts_kanbanMultiColumnAndDiffSplitPane_render() {
        val sampleTasks = listOf(
            ProjectTask("t1", "Plan architecture", "ARCH", TaskPriority.HIGH, false, kanbanStage = TaskKanbanStage.TODO),
            ProjectTask("t2", "Build diff pane", "UI", TaskPriority.MEDIUM, false, kanbanStage = TaskKanbanStage.IN_PROGRESS),
            ProjectTask("t3", "Verify tests", "QA", TaskPriority.LOW, true, kanbanStage = TaskKanbanStage.DONE)
        )
        val sampleDiffs = listOf(
            GitHubPullRequestDiffFile("src/A.kt", "modified", 4, 1, "@@ -1 +1 @@\n+val a = 1"),
            GitHubPullRequestDiffFile("src/B.kt", "added", 5, 0, "@@ -0,0 +1 @@\n+val b = 2")
        )

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                androidx.compose.foundation.layout.Column {
                    ProjectKanbanBoardView(
                        tasks = sampleTasks,
                        isPersian = false,
                        onMoveTaskStage = { _, _ -> },
                        onEditTask = {},
                        onDeleteTask = {},
                        isCompactDensity = true,
                        onToggleCompactDensity = {},
                        onOpenTaskReminder = {}
                    )
                    Wave18PrDiffViewer(
                        prNumber = 42,
                        diffFiles = sampleDiffs,
                        fileQaState = PrFileAiQaState(),
                        isPersian = false,
                        onSelectFileForQa = {},
                        onUpdateFileQuestion = {},
                        onAskGeminiAboutFile = {},
                        isCompactDensity = true,
                        onToggleCompactDensity = {},
                        onGenerateUnitTests = {},
                        onRunSecurityAudit = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("kanban_multi_column_tablet").assertIsDisplayed()
        composeRule.onNodeWithTag("pr_diff_split_pane_layout").assertIsDisplayed()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            delay(20)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }
}
