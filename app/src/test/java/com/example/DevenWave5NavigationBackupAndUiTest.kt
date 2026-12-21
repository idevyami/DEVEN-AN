package com.example

import com.example.data.DevenPersistenceManager
import com.example.data.UserAppPreferences
import com.example.models.AppScreen
import com.example.models.ConsoleMessage
import com.example.models.MainUiState
import com.example.models.ObsidianVaultNote
import com.example.models.ProjectTask
import com.example.models.SteroidsGoalSession
import com.example.models.TaskPriority
import com.example.models.WorkspaceProject
import com.example.nativeops.VaultZipBackupManager
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillBranchCondition
import com.example.skills.SkillCategory
import com.example.skills.SkillChainNode
import com.example.skills.SkillChainWorkflow
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillStepActionType
import com.example.ui.components.DrawerSectionGroup
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave5NavigationBackupAndUiTest {

    @Test
    fun fullWorkspaceZipBackup_exportsAndRestoresAllEntitiesLosslessly() {
        val sampleNote = ObsidianVaultNote(
            id = "note_w5_1",
            title = "DEVEN Wave5 Architecture",
            folder = "01_Architecture",
            yamlFrontmatter = "---\ntitle: DEVEN Wave5 Architecture\n---",
            markdownBody = "Core architecture notes with [[DEVEN-Core-Architecture]].",
            tags = listOf("#deven/wave5"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]"),
            syncTier = "TIER-1 HOT",
            updatedAt = "2026-11-21"
        )
        val sampleMsg = ConsoleMessage(
            id = "msg_w5_1",
            sender = "USER",
            content = "ساخت گزارش معماری و پشتیبان کامل",
            timestamp = "14:20:00",
            isUser = true
        )
        val sampleProject = WorkspaceProject(
            id = "proj_w5_1",
            name = "DEVEN Release 5",
            description = "Unified minimalist navigation & full ZIP backup",
            isActive = true,
            tasks = listOf(
                ProjectTask(
                    id = "task_w5_1",
                    title = "Verify full ZIP restore",
                    category = "QA",
                    priority = TaskPriority.HIGH,
                    isCompleted = false
                )
            )
        )
        val sampleSkill = RecordedSkill(
            id = "skill_w5_1",
            slug = "daily-vault-digest",
            titleFa = "خلاصه روزانه خزانه",
            titleEn = "Daily Vault Digest",
            descriptionFa = "تولید خلاصه خودکار یادداشت‌ها",
            descriptionEn = "Auto-generate daily vault digest",
            category = SkillCategory.AI_WORKFLOW,
            voiceTriggerPhrase = "خلاصه روزانه",
            sourceOrigin = "INTERACTIVE_REC",
            parameters = listOf(
                SkillParameterSpec(
                    key = "topic",
                    labelFa = "موضوع",
                    labelEn = "Topic",
                    defaultValue = "معماری",
                    required = true
                )
            ),
            steps = listOf(
                RecordedSkillStep(
                    id = "step_w5_1",
                    orderIndex = 1,
                    actionType = SkillStepActionType.LAUNCH_APP_OR_DEEPLINK,
                    titleFa = "تحلیل یادداشت‌ها",
                    titleEn = "Analyze notes",
                    targetAppOrControl = "gemini",
                    payloadTemplate = "Summarize {{topic}}"
                )
            ),
            compiledSkillMarkdown = "# Daily Vault Digest\nSummarize {{topic}}",
            runsCount = 3
        )
        val sampleChain = SkillChainWorkflow(
            id = "chain_w5_1",
            titleFa = "زنجیره گزارش و ذخیره",
            titleEn = "Report & Archive Chain",
            descriptionFa = "اجرای متوالی خلاصه‌ساز",
            descriptionEn = "Sequential digest chain",
            nodes = listOf(
                SkillChainNode(
                    id = "cnode_w5_1",
                    orderIndex = 1,
                    skillId = sampleSkill.id,
                    branchCondition = SkillBranchCondition.ALWAYS
                )
            ),
            runsCount = 2,
            lastExecutedAt = "14:22:00"
        )
        val samplePrefs = UserAppPreferences(
            isDarkTheme = false,
            isPersian = true,
            isAdvancedProMode = true,
            activeCommandRouteName = "DIRECT_AI_RESPONSE",
            activeProjectId = sampleProject.id,
            hasCompletedOnboarding = true
        )
        val state = MainUiState(
            isDarkTheme = false,
            isPersian = true,
            activeProjectId = sampleProject.id,
            obsidianNotes = listOf(sampleNote),
            consoleMessages = listOf(sampleMsg),
            projects = listOf(sampleProject),
            steroidsGoalSession = SteroidsGoalSession(
                masterGoalTitleFa = "هماهنگی کامل موبایل",
                masterGoalTitleEn = "Full Mobile Orchestration"
            )
        )

        val baos = ByteArrayOutputStream()
        val exportReport = VaultZipBackupManager.exportToStream(
            outputStream = baos,
            state = state,
            recordedSkills = listOf(sampleSkill),
            skillChains = listOf(sampleChain),
            preferences = samplePrefs
        )

        assertTrue("ZIP export must succeed", exportReport.success)
        assertEquals(1, exportReport.notesProcessedCount)
        assertEquals(1, exportReport.skillsProcessedCount)
        assertEquals(1, exportReport.messagesProcessedCount)
        assertEquals(1, exportReport.projectsProcessedCount)
        assertEquals(1, exportReport.chainsProcessedCount)
        assertEquals("SHA-256 digest must be 64 hex chars", 64, exportReport.manifestSha256.length)

        val importResult = VaultZipBackupManager.importFromStream(ByteArrayInputStream(baos.toByteArray()))
        assertTrue("ZIP import must succeed", importResult.report.success)
        assertEquals(exportReport.manifestSha256, importResult.report.manifestSha256)
        assertEquals(1, importResult.restoredNotes.size)
        assertEquals("DEVEN Wave5 Architecture", importResult.restoredNotes.first().title)
        assertEquals(1, importResult.restoredSkills.size)
        assertEquals(sampleSkill.id, importResult.restoredSkills.first().id)
        assertEquals(1, importResult.restoredSkills.first().steps.size)
        assertEquals(1, importResult.restoredConsoleMessages.size)
        assertEquals(sampleMsg.content, importResult.restoredConsoleMessages.first().content)
        assertEquals(1, importResult.restoredProjects.size)
        assertEquals(sampleProject.name, importResult.restoredProjects.first().name)
        assertEquals(1, importResult.restoredProjects.first().tasks.size)
        assertEquals(1, importResult.restoredSkillChains.size)
        assertEquals(sampleChain.id, importResult.restoredSkillChains.first().id)
        assertEquals("هماهنگی کامل موبایل", importResult.restoredMasterGoalFa)
        assertNotNull("Preferences must restore", importResult.restoredPreferences)
        assertEquals(samplePrefs, importResult.restoredPreferences)
    }

    @Test
    fun onboardingCompletion_persistsAcrossViewModelRestartsAndCanBeReopened() {
        val vm1 = MainViewModel()
        vm1.completeOnboarding()

        assertTrue("Onboarding should be marked completed", vm1.hasCompletedOnboarding.value)
        assertTrue(
            "SharedPreferences must store hasCompletedOnboarding=true",
            DevenPersistenceManager.loadUserPreferences().hasCompletedOnboarding
        )

        val vm2 = MainViewModel()
        assertTrue("Fresh ViewModel should restore hasCompletedOnboarding=true", vm2.hasCompletedOnboarding.value)

        vm2.reopenOnboarding()
        assertFalse("reopenOnboarding should show guide again", vm2.hasCompletedOnboarding.value)
    }

    @Test
    fun quickWorkspaceMarkdownSummary_rendersBothPersianAndEnglishAccurately() {
        val vm = MainViewModel()
        val faSummary = vm.buildShareableWorkspaceMarkdown()
        assertTrue("Persian summary should include DEVEN header", faSummary.contains("گزارش خلاصه فضای کار DEVEN"))
        assertTrue("Persian summary should include totals", faSummary.contains("یادداشت"))

        vm.toggleLanguage()
        val enSummary = vm.buildShareableWorkspaceMarkdown()
        assertTrue("English summary should include DEVEN header", enSummary.contains("DEVEN Workspace Summary"))
        assertTrue("English summary should include totals", enSummary.contains("notes"))
    }

    @Test
    fun navigationDrawerGroupsAndAllScreens_switchCleanlyAndLaunchMainActivity() {
        val vm = MainViewModel()
        assertEquals(3, DrawerSectionGroup.entries.size)
        AppScreen.entries.forEach { screen ->
            vm.selectScreen(screen)
            assertEquals("Active screen must match selected screen", screen, vm.uiState.value.currentScreen)
        }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull("MainActivity must launch cleanly with upgraded dock, drawer & onboarding", activity)
        assertFalse("MainActivity must remain active after launch", activity.isFinishing)
    }

    @Test
    fun persistenceJsonCodecs_roundTripPreferencesAndProjectsWithoutLoss() {
        val prefs = UserAppPreferences(
            isDarkTheme = false,
            isPersian = false,
            isAdvancedProMode = true,
            activeCommandRouteName = "COUNCIL_DELIBERATION",
            activeProjectId = "proj_codec_1",
            hasCompletedOnboarding = true
        )
        val decodedPrefs = DevenPersistenceManager.userPreferencesFromJson(
            DevenPersistenceManager.userPreferencesToJson(prefs)
        )
        assertEquals(prefs, decodedPrefs)

        val projects = listOf(
            WorkspaceProject(
                id = "proj_codec_1",
                name = "Codec Test Project",
                description = "Verifying lossless JSON round-trip",
                isActive = true,
                tasks = listOf(
                    ProjectTask("t1", "Task One", "CORE", TaskPriority.HIGH, true),
                    ProjectTask("t2", "Task Two", "UI", TaskPriority.LOW, false)
                )
            )
        )
        val decodedProjects = DevenPersistenceManager.projectsFromJsonArray(
            DevenPersistenceManager.projectsToJsonArray(projects)
        )
        assertEquals(projects, decodedProjects)
    }
}
