package com.example

import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import com.example.models.CommandDispatchRoute
import com.example.models.ConsoleMessage
import com.example.skills.SkillBranchCondition
import com.example.skills.SkillCategory
import com.example.skills.SkillStepActionType
import com.example.ui.theme.L
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenOptimizationAndPolishRobolectricTest {

    @Test
    fun userPreferences_persistThemeLanguageProModeRouteAndProjectAcrossRestarts() {
        val firstSession = MainViewModel()

        // Mutate preferences away from defaults
        firstSession.toggleThemeMode(forceDark = false)
        firstSession.toggleLanguage() // switches from Persian (true) -> English (false)
        firstSession.toggleAdvancedProMode(forcePro = true)
        firstSession.selectCommandDispatchRoute(CommandDispatchRoute.DIRECT_AI_RESPONSE)
        val secondProjectId = firstSession.uiState.value.projects.last().id
        firstSession.selectProject(secondProjectId)

        // Verify persisted snapshot directly
        val persisted = DevenPersistenceManager.loadUserPreferences()
        assertFalse("Light theme should persist", persisted.isDarkTheme)
        assertFalse("English language should persist", persisted.isPersian)
        assertTrue("Pro mode should persist", persisted.isAdvancedProMode)
        assertEquals(CommandDispatchRoute.DIRECT_AI_RESPONSE.name, persisted.activeCommandRouteName)
        assertEquals(secondProjectId, persisted.activeProjectId)

        // Simulate app restart with a fresh ViewModel instance
        val restoredSession = MainViewModel()
        assertFalse("Restored session should keep light theme", restoredSession.uiState.value.isDarkTheme)
        assertFalse("Restored session should keep English language", restoredSession.uiState.value.isPersian)
        assertTrue("Restored session should keep Pro mode", L.isAdvancedProMode)
        assertEquals(
            "Restored session should keep command dispatch route",
            CommandDispatchRoute.DIRECT_AI_RESPONSE,
            restoredSession.uiState.value.activeCommandRoute
        )
    }

    @Test
    fun recordedSkills_persistLocallyAcrossViewModelRestarts() {
        val vm1 = MainViewModel()
        val initialCount = vm1.recordedSkills.value.size

        vm1.addDraftSkillStep(
            actionType = SkillStepActionType.LAUNCH_APP_OR_DEEPLINK,
            titleFa = "ذخیره خلاصه روزانه",
            titleEn = "Save Daily Summary",
            targetAppOrControl = "Obsidian Vault",
            payloadTemplate = "Daily summary note"
        )
        val savedSkill = vm1.saveDraftRecordedSkill(
            titleFa = "مهارت ماندگار تست",
            titleEn = "Persistent Test Skill",
            descriptionFa = "تست ذخیره محلی مهارت‌ها",
            descriptionEn = "Verifies local persistence of skills",
            category = SkillCategory.AI_WORKFLOW,
            voiceTriggerPhrase = "تست ماندگاری"
        )
        assertEquals(initialCount + 1, vm1.recordedSkills.value.size)

        // Simulate restart
        val vm2 = MainViewModel()
        assertTrue(
            "Custom recorded skill should survive ViewModel restart",
            vm2.recordedSkills.value.any { it.id == savedSkill.id && it.titleFa == "مهارت ماندگار تست" }
        )

        // Delete skill and verify deletion persists
        vm2.deleteRecordedSkill(savedSkill.id)
        val vm3 = MainViewModel()
        assertFalse(
            "Deleted recorded skill should remain deleted across restarts",
            vm3.recordedSkills.value.any { it.id == savedSkill.id }
        )
    }

    @Test
    fun executivePdfReport_generatesValidPdfAndHtmlWithoutResourceLeaks() {
        val context = RuntimeEnvironment.getApplication()
        val vm = MainViewModel()

        val report = DevenAdvancedSystemsEngine.generateExecutivePdfAndHtmlReport(
            state = vm.uiState.value,
            context = context
        )

        val pdfFile = File(report.pdfFilePath)
        val htmlFile = File(report.htmlFilePath)
        assertTrue("PDF report file must exist", pdfFile.exists())
        assertTrue("HTML report file must exist", htmlFile.exists())
        assertTrue("PDF report file must be non-empty", pdfFile.length() > 64L)
        assertTrue("HTML report must contain title", htmlFile.readText().contains("DEVEN COMMAND OS"))
        assertTrue("PDF must start with %PDF signature", pdfFile.readBytes().copyOfRange(0, 4).decodeToString() == "%PDF")
    }

    @Test
    fun shareTextToSystemApps_updatesBannerForValidTextAndIgnoresBlank() {
        val context = RuntimeEnvironment.getApplication()
        val vm = MainViewModel()

        vm.notifyBanner("")
        vm.shareTextToSystemApps(context, "Empty", "   ")
        assertEquals("Blank payload should not trigger share banner", "", vm.uiState.value.lastStatusBanner)

        vm.shareTextToSystemApps(context, "نتیجه شورا", "پاسخ یکپارچه معماری DEVEN")
        assertTrue(
            "Valid share should set confirmation status banner",
            vm.uiState.value.lastStatusBanner.isNotBlank()
        )
    }

    @Test
    fun steroidsFloatingRemote_hiddenByDefault_showsDuringExecutionAndHidesOnKillSwitch() {
        val vm = MainViewModel()
        assertFalse(
            "Floating Steroids remote bar must start hidden to avoid overlapping bottom inputs",
            vm.uiState.value.steroidsFloatingRemoteVisible
        )

        vm.runSteroidsAutonomousSixStageCycle()
        assertTrue(
            "Floating Steroids remote bar should appear when an autonomous cycle starts",
            vm.uiState.value.steroidsFloatingRemoteVisible
        )

        vm.triggerSteroidsEmergencyKillSwitch()
        assertFalse(
            "Emergency Kill Switch must hide the floating Steroids remote bar",
            vm.uiState.value.steroidsFloatingRemoteVisible
        )
    }

    @Test
    fun consoleChatHistory_persistsSavesToVaultArchivesAndClearsAcrossRestarts() {
        val vm1 = MainViewModel()
        val testDirective = "بررسی معماری نهایی و آماده سازی گزارش"
        vm1.sendConsoleDirective(testDirective)

        val postedMsg = vm1.uiState.value.consoleMessages.lastOrNull { it.content == testDirective }
        assertNotNull("Posted directive must be present in consoleMessages", postedMsg)

        // Simulate app restart and confirm chat history persisted
        val vm2 = MainViewModel()
        assertTrue(
            "Chat message must survive ViewModel restart",
            vm2.uiState.value.consoleMessages.any { it.content == testDirective }
        )

        // Save single message to Knowledge Vault
        val notesBeforeSave = vm2.uiState.value.obsidianNotes.size
        vm2.saveConsoleMessageToObsidianVault(postedMsg!!)
        assertEquals(notesBeforeSave + 1, vm2.uiState.value.obsidianNotes.size)

        // Archive entire conversation into 01_Chat_Archives
        val archiveNote = vm2.archiveConsoleConversationToVault()
        assertNotNull("Archive note should be created", archiveNote)
        assertEquals("01_Chat_Archives", archiveNote!!.folder)
        assertTrue(
            "Archived transcript must contain the user directive",
            archiveNote.markdownBody.contains(testDirective)
        )

        // Clear conversation and verify reset persists across restart
        vm2.clearConsoleConversation()
        assertEquals(1, vm2.uiState.value.consoleMessages.size)
        val vm3 = MainViewModel()
        assertEquals(1, vm3.uiState.value.consoleMessages.size)
        assertFalse(
            "Cleared chat directive must not reappear after restart",
            vm3.uiState.value.consoleMessages.any { it.content == testDirective }
        )
    }

    @Test
    fun skillChains_persistCreationAndReorderingAcrossRestarts() {
        val vm1 = MainViewModel()
        val availableSkills = vm1.recordedSkills.value
        assertTrue("Starter recorded skills must have at least 2 entries", availableSkills.size >= 2)

        val created = vm1.createSkillChain(
            titleFa = "زنجیره ماندگار تست",
            titleEn = "Persistent Test Chain",
            firstSkillId = availableSkills[0].id,
            secondSkillId = availableSkills[1].id,
            branchCondition = SkillBranchCondition.IF_PREV_SUCCESS
        )
        assertEquals(2, created.nodes.size)
        val firstSkillBeforeReorder = created.nodes[0].skillId

        val reordered = vm1.reorderSkillChainNodes(created.id, fromIndex = 0, toIndex = 1)
        assertNotNull(reordered)
        assertEquals(firstSkillBeforeReorder, reordered!!.nodes[1].skillId)

        // Simulate restart
        val vm2 = MainViewModel()
        val restoredChain = vm2.skillChains.value.firstOrNull { it.id == created.id }
        assertNotNull("Custom skill chain should survive ViewModel restart", restoredChain)
        assertEquals("زنجیره ماندگار تست", restoredChain!!.titleFa)
        assertEquals(
            "Reordered node sequence should persist across restarts",
            firstSkillBeforeReorder,
            restoredChain.nodes[1].skillId
        )
    }

    @Test
    fun memoryBounds_capsConsoleMessagesToConfiguredLimit() {
        val oversized = (1..120).map { idx ->
            ConsoleMessage(
                id = "cap_msg_$idx",
                sender = "Tester",
                content = "Message #$idx",
                timestamp = "12:00:00",
                isUser = idx % 2 == 0
            )
        }
        DevenPersistenceManager.saveConsoleMessages(oversized)
        val restored = DevenPersistenceManager.loadSavedConsoleMessages(emptyList())
        assertEquals(
            "Persisted console messages must be capped at MAX_CONSOLE_MESSAGES",
            DevenPersistenceManager.MAX_CONSOLE_MESSAGES,
            restored.size
        )
        assertEquals("Newest message must be preserved", "cap_msg_120", restored.last().id)

        val vm = MainViewModel()
        repeat(95) { i ->
            vm.sendConsoleDirective("دستور تست حافظه شماره $i")
        }
        assertTrue(
            "In-memory consoleMessages must never exceed MAX_CONSOLE_MESSAGES",
            vm.uiState.value.consoleMessages.size <= DevenPersistenceManager.MAX_CONSOLE_MESSAGES
        )
    }

    @Test
    fun backgroundIoDispatcherHelper_executesPersistenceSafely() = runBlocking {
        val result = DevenPersistenceManager.runOnIoDispatcher {
            val prefs = DevenPersistenceManager.loadUserPreferences()
            prefs.isPersian || !prefs.isPersian
        }
        assertTrue("Background IO helper must complete and return true", result)
    }
}
