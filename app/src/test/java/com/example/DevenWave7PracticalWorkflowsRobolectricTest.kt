package com.example

import com.example.data.DevenPersistenceManager
import com.example.models.AppScreen
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.TaskPriority
import com.example.models.VaultNoteTemplateType
import com.example.nativeops.VaultZipBackupManager
import com.example.viewmodel.MainViewModel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave7PracticalWorkflowsRobolectricTest {

    @Test
    fun multiThreadChat_createSwitchRenameDeleteAndPinMessages_persistsAndArchivesToVault() {
        val vm = MainViewModel()
        val initialMainThreadId = vm.uiState.value.activeChatThreadId
        assertTrue(vm.uiState.value.chatThreads.isNotEmpty())

        // Create a second thread and verify it becomes active
        val secondThread = vm.createChatThread("Architecture Sprint")
        assertEquals(secondThread.id, vm.uiState.value.activeChatThreadId)
        assertTrue(vm.uiState.value.chatThreads.any { it.id == secondThread.id && it.title == "Architecture Sprint" })

        // Pin the welcome message in the second thread
        val firstMsgId = vm.uiState.value.consoleMessages.first().id
        assertFalse(vm.uiState.value.consoleMessages.first().isPinned)
        vm.togglePinConsoleMessage(firstMsgId)
        assertTrue(vm.uiState.value.consoleMessages.first { it.id == firstMsgId }.isPinned)

        // Rename second thread
        vm.renameChatThread(secondThread.id, "Sprint Review v2")
        assertEquals("Sprint Review v2", vm.uiState.value.chatThreads.first { it.id == secondThread.id }.title)

        // Archive active conversation to Knowledge Vault and verify [PINNED] marker & thread title
        val archived = vm.archiveConsoleConversationToVault()
        assertNotNull(archived)
        assertTrue(archived!!.title.contains("Sprint Review v2"))
        assertTrue(archived.markdownBody.contains("[PINNED]"))

        // Verify persistence saved chatThreads with pinned state
        val persistedThreads = DevenPersistenceManager.loadSavedChatThreads(emptyList())
        val persistedSecond = persistedThreads.firstOrNull { it.id == secondThread.id }
        assertNotNull(persistedSecond)
        assertTrue(persistedSecond!!.messages.any { it.id == firstMsgId && it.isPinned })

        // Switch back to main thread and verify isolation
        vm.selectChatThread(initialMainThreadId)
        assertEquals(initialMainThreadId, vm.uiState.value.activeChatThreadId)

        // Delete second thread, then verify min-1 guard prevents deleting the last remaining thread
        assertTrue(vm.deleteChatThread(secondThread.id))
        while (vm.uiState.value.chatThreads.size > 1) {
            assertTrue(vm.deleteChatThread(vm.uiState.value.chatThreads.last().id))
        }
        assertEquals(1, vm.uiState.value.chatThreads.size)
        assertFalse(vm.deleteChatThread(vm.uiState.value.chatThreads.first().id))
        assertEquals(1, vm.uiState.value.chatThreads.size)
    }

    @Test
    fun consoleSlashCommands_executeTaskNoteProjectRoundtableHelpAndClear() {
        val vm = MainViewModel()

        // /task adds a HIGH priority task to active project
        val handledTask = vm.tryExecuteConsoleSlashCommand("/task Ship Wave 7 release")
        assertTrue(handledTask)
        val activeProjAfterTask = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }
        assertTrue(activeProjAfterTask.tasks.any { it.title == "Ship Wave 7 release" && it.priority == TaskPriority.HIGH })

        // /note creates an Obsidian Vault note
        val handledNote = vm.tryExecuteConsoleSlashCommand("/note Release Checklist | Verify ZIP v4 and slash bar")
        assertTrue(handledNote)
        assertTrue(vm.uiState.value.obsidianNotes.any { it.title == "Release Checklist" && it.markdownBody.contains("ZIP v4") })

        // /project creates and activates a new project
        val handledProject = vm.tryExecuteConsoleSlashCommand("/project Wave7 Mobile Ops")
        assertTrue(handledProject)
        val newProj = vm.uiState.value.projects.firstOrNull { it.name == "Wave7 Mobile Ops" }
        assertNotNull(newProj)
        assertEquals(newProj!!.id, vm.uiState.value.activeProjectId)

        // /roundtable updates roundtable topic and navigates directly to ROUNDTABLE_DASHBOARD
        val handledRoundtable = vm.tryExecuteConsoleSlashCommand("/roundtable Zero-latency multi-thread UX")
        assertTrue(handledRoundtable)
        assertEquals(AppScreen.ROUNDTABLE_DASHBOARD, vm.uiState.value.currentScreen)
        assertEquals("Zero-latency multi-thread UX", vm.roundtableState.value.topic)

        // /help appends a slash help message
        val beforeHelpCount = vm.uiState.value.consoleMessages.size
        assertTrue(vm.tryExecuteConsoleSlashCommand("/help"))
        assertTrue(vm.uiState.value.consoleMessages.size > beforeHelpCount)

        // /clear resets active thread to 1 fresh message
        assertTrue(vm.tryExecuteConsoleSlashCommand("/clear"))
        assertEquals(1, vm.uiState.value.consoleMessages.size)

        // Non-slash text returns false
        assertFalse(vm.tryExecuteConsoleSlashCommand("regular message without slash"))
    }

    @Test
    fun projectsTaskUpgrades_prioritySelectionInlineEditAndClearCompletedTasks() {
        val vm = MainViewModel()

        // Add tasks with distinct priorities (LOW, MEDIUM, HIGH)
        vm.addTaskToActiveProject("Write unit tests", TaskPriority.LOW)
        vm.addTaskToActiveProject("Polish Markdown preview", TaskPriority.MEDIUM)
        val activeProj = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }
        val lowTask = activeProj.tasks.first { it.title == "Write unit tests" }
        assertEquals(TaskPriority.LOW, lowTask.priority)

        // Inline edit title, priority, and category
        vm.updateTaskInActiveProject(
            taskId = lowTask.id,
            newTitle = "Write Robolectric Wave 7 tests",
            newPriority = TaskPriority.HIGH,
            newCategory = "qa"
        )
        val editedTask = vm.uiState.value.projects
            .first { it.id == vm.uiState.value.activeProjectId }
            .tasks
            .first { it.id == lowTask.id }
        assertEquals("Write Robolectric Wave 7 tests", editedTask.title)
        assertEquals(TaskPriority.HIGH, editedTask.priority)
        assertEquals("QA", editedTask.category)

        // Mark edited task completed, then bulk-clear completed tasks
        if (!editedTask.isCompleted) {
            vm.toggleTaskCompletion(editedTask.id)
        }
        val completedBefore = vm.uiState.value.projects
            .first { it.id == vm.uiState.value.activeProjectId }
            .tasks
            .count { it.isCompleted }
        assertTrue(completedBefore >= 1)

        val clearedCount = vm.clearCompletedTasksInActiveProject()
        assertEquals(completedBefore, clearedCount)
        val remainingTasks = vm.uiState.value.projects
            .first { it.id == vm.uiState.value.activeProjectId }
            .tasks
        assertTrue(remainingTasks.none { it.isCompleted })
    }

    @Test
    fun knowledgeVaultTemplatesAndCrossModuleBridges_createStructuredNotesAndLaunchRoundtable() {
        val vm = MainViewModel()

        val adrNote = vm.createObsidianNoteFromTemplate(VaultNoteTemplateType.ARCHITECTURE_ADR)
        assertEquals(VaultNoteTemplateType.ARCHITECTURE_ADR.defaultFolder, adrNote.folder)
        assertEquals(adrNote.id, vm.uiState.value.activeObsidianNoteId)
        assertTrue(adrNote.markdownBody.contains("- [ ]"))
        assertTrue(adrNote.markdownBody.contains("> "))

        val meetingNote = vm.createObsidianNoteFromTemplate(VaultNoteTemplateType.MEETING_NOTES, "Weekly Sync")
        assertEquals("Weekly Sync", meetingNote.title)
        assertEquals("03_Meetings", meetingNote.folder)

        // One-tap cross-module handoffs
        vm.createTaskFromText("# Follow up on ${meetingNote.title}\nSecond line ignored", TaskPriority.MEDIUM)
        val activeTasks = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }.tasks
        assertTrue(activeTasks.any { it.title == "Follow up on Weekly Sync" && it.priority == TaskPriority.MEDIUM })

        vm.launchRoundtableWithTopic("Debate ADR tradeoffs for local vault")
        assertEquals(AppScreen.ROUNDTABLE_DASHBOARD, vm.uiState.value.currentScreen)
        assertEquals("Debate ADR tradeoffs for local vault", vm.roundtableState.value.topic)
    }

    @Test
    fun vaultZipBackupV4_roundTripsChatThreadsWithPinnedMessages_andPreservesLegacyV3Compat() {
        val vm = MainViewModel()
        val pinnedMsg = ConsoleMessage(
            id = "msg_zip_v4_pin",
            sender = "DEVEN Kernel",
            content = "Critical architectural decision pinned for backup.",
            timestamp = "09:15:00",
            isUser = false,
            isPinned = true
        )
        val customThread = ConsoleChatThread(
            id = "thread_zip_v4_01",
            title = "Backup Verification Thread",
            updatedAt = "09:15:00",
            messages = listOf(pinnedMsg),
            isActive = true
        )
        val stateWithThreads = vm.uiState.value.copy(
            chatThreads = listOf(customThread),
            activeChatThreadId = customThread.id,
            consoleMessages = listOf(pinnedMsg)
        )

        val baos = ByteArrayOutputStream()
        val exportReport = VaultZipBackupManager.exportToStream(
            outputStream = baos,
            state = stateWithThreads
        )
        assertTrue(exportReport.success)
        assertEquals(1, exportReport.chatThreadsProcessedCount)

        val importResult = VaultZipBackupManager.importFromStream(ByteArrayInputStream(baos.toByteArray()))
        assertTrue(importResult.report.success)
        assertEquals(1, importResult.restoredChatThreads.size)
        val restoredThread = importResult.restoredChatThreads.first()
        assertEquals("thread_zip_v4_01", restoredThread.id)
        assertEquals("Backup Verification Thread", restoredThread.title)
        assertEquals(1, restoredThread.messages.size)
        assertTrue(restoredThread.messages.first().isPinned)

        // Legacy ZIP v3 archive (without chatThreads key) must restore cleanly without failing
        val legacyV3 = ByteArrayOutputStream()
        ZipOutputStream(legacyV3).use { zos ->
            val v3State = JSONObject().apply {
                put("schemaVersion", 3)
                put("projects", DevenPersistenceManager.projectsToJsonArray(vm.uiState.value.projects))
                put("consoleMessages", DevenPersistenceManager.consoleMessagesToJsonArray(vm.uiState.value.consoleMessages))
            }.toString().toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry("workspace/full_state_backup.json"))
            zos.write(v3State)
            zos.closeEntry()
        }
        val legacyImport = VaultZipBackupManager.importFromStream(ByteArrayInputStream(legacyV3.toByteArray()))
        assertTrue(legacyImport.report.success)
        assertTrue(legacyImport.restoredProjects.isNotEmpty())
        assertTrue(legacyImport.restoredChatThreads.isEmpty())
    }
}
