package com.example

import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.DevenPersistenceManager
import com.example.models.DisplayDensityMode
import com.example.models.FocusAnalyticsCalculator
import com.example.models.FocusSessionMode
import com.example.models.TaskKanbanStage
import com.example.models.TaskPriority
import com.example.ui.screens.ProjectsWorkspaceScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave26ReleaseReadinessTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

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
    fun releaseMetadata_appNameAndPermissionsAreConsistentAndMinimal() {
        val appName = app.getString(R.string.app_name)
        assertTrue("App name must be <= 30 chars for Google Play", appName.length in 1..30)
        assertEquals("DEVEN", appName)

        val pkgInfo = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(requested.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(requested.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(requested.contains("android.permission.READ_MEDIA_VIDEO"))
        assertFalse(requested.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
        assertEquals(1, pkgInfo.longVersionCode.toInt())
        assertEquals("1.0", pkgInfo.versionName)
    }

    @Test
    fun endToEndJourney_projectTaskFocusVaultSnapshotCheckpointAndDensity() {
        val vm = MainViewModel()
        val initialProject = vm.uiState.value.projects.first()

        // 1. Convert note/chat excerpt into a structured task
        val convertedTask = vm.submitQuickTaskConversion(
            context = app,
            title = "Release 1.0 Smoke Check",
            projectId = initialProject.id,
            priority = TaskPriority.HIGH,
            stage = TaskKanbanStage.TODO,
            reminderDelayMinutes = 30L
        )
        assertNotNull(convertedTask)

        // 2. Capture automatic safety checkpoint & verify presence
        val cp = vm.captureAutoSafetyCheckpoint(
            actionCode = "PRE_RELEASE_CHECK",
            labelFa = "نقطه بازگشت پیش از انتشار",
            labelEn = "Pre-release checkpoint"
        )
        assertTrue(vm.safetyCheckpoints.value.any { it.id == cp.id })

        // 3. Complete a focus session tied to the project & verify analytics breakdown
        val task = convertedTask!!
        vm.openFocusTimer(initialProject.id, task.id, task.title)
        vm.setFocusDuration(25, FocusSessionMode.FOCUS)
        vm.completeFocusSessionNow(app)
        val breakdown = FocusAnalyticsCalculator.computeProjectBreakdown(
            records = vm.completedFocusHistory.value,
            projects = vm.uiState.value.projects,
            unassignedLabel = "Unassigned"
        )
        assertTrue(breakdown.any { it.projectId == initialProject.id && it.minutes >= 25 })

        // 4. Snapshot and restore Vault note reversibly
        val targetNote = vm.uiState.value.obsidianNotes.first()
        val originalBody = targetNote.markdownBody
        vm.wave20Coordinator.recordNoteVersionSnapshot(targetNote)
        val latestSnap = vm.vaultNoteVersions.value.firstOrNull { it.noteId == targetNote.id }
        assertNotNull(latestSnap)
        assertTrue(vm.restoreVaultNoteFromSnapshot(latestSnap!!))
        assertEquals(originalBody, vm.uiState.value.obsidianNotes.first { it.id == targetNote.id }.markdownBody)

        // 5. Toggle display density & wait for async serial persistOnIo write
        vm.toggleDisplayDensityMode()
        val deadline = System.currentTimeMillis() + 2000L
        while (DevenPersistenceManager.loadDisplayDensityMode() != DisplayDensityMode.COMPACT &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(20)
        }
        assertEquals(DisplayDensityMode.COMPACT, DevenPersistenceManager.loadDisplayDensityMode())

        // 6. Verify delete guard protects the last remaining project
        while (vm.uiState.value.projects.size > 1) {
            val victim = vm.uiState.value.projects.last()
            assertTrue(vm.deleteProject(victim.id))
        }
        val lastProject = vm.uiState.value.projects.first()
        assertFalse(vm.deleteProject(lastProject.id))
        assertEquals(1, vm.uiState.value.projects.size)
        DevenPersistenceManager.flushPendingWritesNow()
    }

    @Test
    fun endToEndUi_projectsWorkspaceRendersInBilingualCompactReleaseState() {
        val vm = MainViewModel()
        composeRule.setContent {
            DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                ProjectsWorkspaceScreen(viewModel = vm)
            }
        }
        composeRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("projects_compact_density_toggle"))
        composeRule.onNodeWithTag("projects_compact_density_toggle").assertIsDisplayed()
    }
}
