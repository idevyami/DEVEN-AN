package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.DevenPersistenceManager
import com.example.models.DevenDateFormats
import com.example.models.DisplayDensityMode
import com.example.models.FocusAnalyticsCalculator
import com.example.models.ObsidianVaultNote
import com.example.ui.screens.ArchiveKnowledgeVaultScreen
import com.example.ui.screens.ProjectsWorkspaceScreen
import com.example.ui.screens.shouldInitializeVaultTts
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Date
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave24StabilityAndPerfTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    private fun makeNote(
        id: String,
        title: String,
        markdownBody: String = "Body",
        wikiLinks: List<String> = emptyList()
    ): ObsidianVaultNote = ObsidianVaultNote(
        id = id,
        title = title,
        folder = "Core",
        tags = listOf("#core"),
        wikiLinks = wikiLinks,
        yamlFrontmatter = "---\ntitle: $title\n---",
        markdownBody = markdownBody,
        syncTier = "LOCAL",
        updatedAt = "2026-12-20 12:00"
    )

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        DevenPersistenceManager.asyncDebounceEnabled = false
        app.getSharedPreferences("deven_hybrid_vault_prefs", 0).edit().clear().commit()
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.asyncDebounceEnabled = true
        DevenPersistenceManager.flushPendingWritesNow()
    }

    @Test
    fun devenDateFormats_isThreadSafeUnderConcurrentStress() {
        val pool = Executors.newFixedThreadPool(8)
        val failure = AtomicReference<Throwable?>(null)
        val timeRegex = Regex("^\\d{2}:\\d{2}:\\d{2}$")
        val isoRegex = Regex("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$")
        val minuteRegex = Regex("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}$")
        val dayKeyRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

        try {
            val tasks = (0 until 8).map { workerIdx ->
                Callable {
                    try {
                        for (i in 0 until 250) {
                            val sampleDate = Date(1_735_000_000_000L + (workerIdx * 86_400_000L) + (i * 60_000L))
                            val t = DevenDateFormats.time.format(sampleDate)
                            val m = DevenDateFormats.dateTimeMinute.format(sampleDate)
                            val iso = DevenDateFormats.isoDateTime.format(sampleDate)
                            val day = DevenDateFormats.dayKey.format(sampleDate)
                            val weekday = DevenDateFormats.shortWeekdayEn.format(sampleDate)
                            check(timeRegex.matches(t)) { "Bad time: $t" }
                            check(minuteRegex.matches(m)) { "Bad minute: $m" }
                            check(isoRegex.matches(iso)) { "Bad iso: $iso" }
                            check(dayKeyRegex.matches(day)) { "Bad day: $day" }
                            check(weekday.length >= 3) { "Bad weekday: $weekday" }
                            check(DevenDateFormats.dayKey.parse(day) != null) { "Failed parse: $day" }
                            val buckets = FocusAnalyticsCalculator.computeLast7DaysTrend(
                                records = emptyList(),
                                nowMillis = sampleDate.time,
                                isPersian = (i % 2 == 0)
                            )
                            check(buckets.size == 7) { "Expected 7 focus buckets" }
                        }
                    } catch (err: Throwable) {
                        failure.compareAndSet(null, err)
                    }
                }
            }
            pool.invokeAll(tasks)
        } finally {
            pool.shutdown()
            pool.awaitTermination(10, TimeUnit.SECONDS)
        }

        val err = failure.get()
        assertTrue("Unexpected concurrency error: $err", err == null)
    }

    @Test
    fun syncObsidianVaultMarkdownFiles_isolatesErrorsAndCleansOrphanedMdFiles() {
        val vaultDir = File(app.cacheDir, "wave24_vault_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val nonMdFile = File(vaultDir, "keep_me.txt").apply { writeText("preserve") }
            val noteA = makeNote(id = "note_a", title = "Alpha Note", markdownBody = "Alpha body")
            val noteBlank = makeNote(id = "fallback_id_42", title = "///!!!", markdownBody = "Fallback body")
            val blockerNote = makeNote(id = "blocked", title = "BlockedNote", markdownBody = "Should fail gracefully")
            val blockerName = DevenPersistenceManager.buildSafeVaultFileName(blockerNote)
            // Block target .md path with a directory to force an I/O failure on that note only
            File(vaultDir, blockerName).mkdirs()

            val firstCount = DevenPersistenceManager.syncObsidianVaultMarkdownFiles(
                vaultDir,
                listOf(noteA, noteBlank, blockerNote)
            )
            assertEquals(2, firstCount)
            assertTrue(File(vaultDir, "Alpha_Note.md").isFile)
            assertTrue(File(vaultDir, "fallback_id_42.md").isFile)
            assertTrue(nonMdFile.isFile)

            // Delete noteBlank and verify orphan .md file is removed while non-.md stays
            val secondCount = DevenPersistenceManager.syncObsidianVaultMarkdownFiles(vaultDir, listOf(noteA))
            assertEquals(1, secondCount)
            assertTrue(File(vaultDir, "Alpha_Note.md").isFile)
            assertFalse(File(vaultDir, "fallback_id_42.md").exists())
            assertTrue(nonMdFile.isFile)
        } finally {
            vaultDir.deleteRecursively()
        }
    }

    @Test
    fun debouncedPersistence_handlesRapidConcurrentWritesAndCorruptJson() {
        DevenPersistenceManager.asyncDebounceEnabled = true
        val pool = Executors.newFixedThreadPool(4)
        try {
            val jobs = (0 until 40).map { i ->
                Callable {
                    val mode = if (i % 2 == 0) DisplayDensityMode.COMPACT else DisplayDensityMode.STANDARD
                    DevenPersistenceManager.saveDisplayDensityMode(mode)
                    DevenPersistenceManager.saveChatThreadFolders(listOf("General", "Sprint-$i"))
                }
            }
            pool.invokeAll(jobs)
        } finally {
            pool.shutdown()
            pool.awaitTermination(10, TimeUnit.SECONDS)
        }

        // Write a deterministic final value and flush
        DevenPersistenceManager.saveDisplayDensityMode(DisplayDensityMode.COMPACT)
        DevenPersistenceManager.saveChatThreadFolders(listOf("General", "FinalFolder"))
        DevenPersistenceManager.flushPendingWritesNow()

        assertEquals(DisplayDensityMode.COMPACT, DevenPersistenceManager.loadDisplayDensityMode())
        assertEquals(listOf("General", "FinalFolder"), DevenPersistenceManager.loadChatThreadFolders())

        // Corrupt persisted JSON should safely fall back without crashing
        app.getSharedPreferences("deven_hybrid_vault_prefs", 0)
            .edit()
            .putString("custom_obsidian_notes_json", "{not_valid_json")
            .putString("saved_workspace_projects_json", "corrupt")
            .putString("saved_wave20_focus_state_json", "broken")
            .commit()

        val fallbackNotes = listOf(makeNote(id = "n_def", title = "Default", markdownBody = "ok"))
        assertEquals(fallbackNotes, DevenPersistenceManager.loadSavedObsidianNotes(fallbackNotes))
        assertNotNull(DevenPersistenceManager.loadFocusSessionState())
    }

    @Test
    fun vaultTts_initializesLazilyOnlyOnStudyStudioTab() {
        assertFalse(shouldInitializeVaultTts(0))
        assertTrue(shouldInitializeVaultTts(1))
        assertFalse(shouldInitializeVaultTts(2))
    }

    @Test
    fun projectsScreen_handlesEmptyProjectsGracefullyWithoutCrashing() {
        val vm = MainViewModel()
        vm._uiState.update { it.copy(projects = emptyList(), activeProjectId = "") }

        composeRule.setContent {
            DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                ProjectsWorkspaceScreen(viewModel = vm)
            }
        }

        // Empty state renders cleanly instead of throwing NoSuchElementException
        composeRule.onNodeWithTag("projects_workspace_list").assertDoesNotExist()
    }

    @Test
    fun vaultScreen_rendersDuplicateWikiLinksWithoutKeyCrash() {
        val vm = MainViewModel()
        val noteWithDupes = makeNote(
            id = "note_dupes",
            title = "Dupe Link Note",
            markdownBody = "Body with duplicate links",
            wikiLinks = listOf("[[Alpha]]", "[[Alpha]]", "[[Beta]]")
        )
        vm._uiState.update {
            it.copy(
                obsidianNotes = listOf(noteWithDupes),
                activeObsidianNoteId = noteWithDupes.id
            )
        }

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                ArchiveKnowledgeVaultScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("archive_knowledge_vault_list").assertIsDisplayed()
    }
}
