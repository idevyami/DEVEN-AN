package com.example

import android.os.Looper
import com.example.data.DevenAdvancedSystemsEngine
import com.example.data.DevenPersistenceManager
import com.example.models.AppScreen
import com.example.models.RoundtableAgreementDelta
import com.example.models.RoundtableContribution
import com.example.models.RoundtablePhaseInferencePayload
import com.example.models.RoundtablePhaseState
import com.example.models.RoundtablePhaseStatus
import com.example.models.RoundtablePhaseType
import com.example.models.RoundtableRunState
import com.example.models.RoundtableSavedSessionRecord
import com.example.nativeops.VaultZipBackupManager
import com.example.viewmodel.MainViewModel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave6CompletionAndFixesRobolectricTest {

    private fun waitUntil(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(15L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun deterministicRoundtablePayload(
        phase: RoundtablePhaseType,
        agentIds: List<String>
    ): RoundtablePhaseInferencePayload {
        val contributions = agentIds.mapIndexed { idx, id ->
            RoundtableContribution(
                id = "w6_${phase.code}_$id",
                agentId = id,
                agentName = id.removePrefix("agent_"),
                roleBadge = "AGT",
                phase = phase,
                headline = "${phase.titleEn} note by $id",
                argumentBody = "Verified reasoning step for ${phase.titleEn}.",
                agreementDelta = RoundtableAgreementDelta.ALIGN,
                confidencePercent = 88 + idx,
                timestamp = "14:00:00"
            )
        }
        return RoundtablePhaseInferencePayload(
            phaseSummary = "Summary for ${phase.titleEn}",
            consensusScorePercent = 91,
            contributions = contributions,
            finalVerdict = if (phase == RoundtablePhaseType.FINAL_CONSENSUS) {
                "Consensus achieved: persist roundtable sessions in ZIP v3."
            } else "",
            dissentNotes = if (phase == RoundtablePhaseType.FINAL_CONSENSUS) {
                listOf("Keep maximum 20 records to bound storage.")
            } else emptyList(),
            actionableNextSteps = if (phase == RoundtablePhaseType.FINAL_CONSENSUS) {
                listOf("Persist JSON history", "Include in ZIP backup")
            } else emptyList(),
            durationMs = 30L
        )
    }

    @Test
    fun drawerRouting_mapsChannelsAndMemoryToCorrectLivingWorldTabs() {
        assertEquals(0, resolveLivingWorldTabForScreen(AppScreen.WORKFLOWS))
        assertEquals(1, resolveLivingWorldTabForScreen(AppScreen.CHANNELS))
        assertEquals(2, resolveLivingWorldTabForScreen(AppScreen.MEMORY))
        assertEquals(2, resolveLivingWorldTabForScreen(AppScreen.SUBSYSTEMS))
        assertNull(resolveLivingWorldTabForScreen(AppScreen.AI_COUNCIL))
        assertNull(resolveLivingWorldTabForScreen(AppScreen.PROJECTS))
    }

    @Test
    fun projectCrud_editAndDeleteProjectWithMinimumOneGuardAndPersistence() {
        val vm = MainViewModel()
        val initialCount = vm.uiState.value.projects.size

        // Add a new project and verify it becomes active
        vm.addProject("Alpha Launch", "Initial description")
        val created = vm.uiState.value.projects.first { it.name == "Alpha Launch" }
        assertEquals(created.id, vm.uiState.value.activeProjectId)
        assertEquals(initialCount + 1, vm.uiState.value.projects.size)

        // Edit the created project
        val edited = vm.updateProject(created.id, "Alpha Launch v2", "Updated mission")
        assertTrue(edited)
        val afterEdit = vm.uiState.value.projects.first { it.id == created.id }
        assertEquals("Alpha Launch v2", afterEdit.name)
        assertEquals("Updated mission", afterEdit.description)

        // Reject blank rename
        assertFalse(vm.updateProject(created.id, "   ", "Ignored"))

        // Delete active project and verify activeProjectId switches cleanly
        val deleted = vm.deleteProject(created.id)
        assertTrue(deleted)
        assertTrue(vm.uiState.value.projects.none { it.id == created.id })
        assertTrue(vm.uiState.value.projects.any { it.id == vm.uiState.value.activeProjectId })

        // Delete until only 1 project remains, then ensure min-1 guard prevents deleting the last one
        while (vm.uiState.value.projects.size > 1) {
            val idToRemove = vm.uiState.value.projects.last().id
            assertTrue(vm.deleteProject(idToRemove))
        }
        assertEquals(1, vm.uiState.value.projects.size)
        val lastProjectId = vm.uiState.value.projects.first().id
        assertFalse(vm.deleteProject(lastProjectId))
        assertEquals(1, vm.uiState.value.projects.size)
    }

    @Test
    fun roundtableHistory_autoSavesOnCompletion_reloadsAndDeletesPersistently() {
        val vm = MainViewModel()
        vm.setRoundtablePhaseExecutorForTest { _, phase, seated, _, _ ->
            Result.success(deterministicRoundtablePayload(phase, seated.map { it.id }))
        }
        val topic = "Zero-trust mobile sync architecture"
        vm.updateRoundtableTopic(topic)
        vm.startOrResumeRoundtable()

        waitUntil { vm.roundtableState.value.runState == RoundtableRunState.COMPLETED }

        val completedState = vm.roundtableState.value
        assertEquals(RoundtableRunState.COMPLETED, completedState.runState)
        assertTrue(completedState.savedHistory.isNotEmpty())
        val savedRecord = completedState.savedHistory.first()
        assertEquals(topic, savedRecord.topic)
        assertEquals(91, savedRecord.consensusScorePercent)
        assertEquals(4, savedRecord.phases.size)

        // Wait for async IO persistence to flush
        waitUntil { DevenPersistenceManager.loadSavedRoundtableHistory().any { it.id == savedRecord.id } }

        // Reset current session and reload from saved history
        vm.resetRoundtableSession()
        assertEquals(RoundtableRunState.IDLE, vm.roundtableState.value.runState)
        assertTrue(vm.roundtableState.value.savedHistory.any { it.id == savedRecord.id })

        vm.loadRoundtableHistorySession(savedRecord.id)
        val reloaded = vm.roundtableState.value
        assertEquals(RoundtableRunState.COMPLETED, reloaded.runState)
        assertEquals(topic, reloaded.topic)
        assertEquals(91, reloaded.consensusScorePercent)
        assertEquals(4, reloaded.phases.size)

        // Delete session from history and verify removal
        vm.deleteRoundtableHistorySession(savedRecord.id)
        assertTrue(vm.roundtableState.value.savedHistory.none { it.id == savedRecord.id })
    }

    @Test
    fun vaultZipBackupV3_roundTripsRoundtableHistory_andSupportsV2BackwardCompat() {
        val vm = MainViewModel()
        val sampleRecord = RoundtableSavedSessionRecord(
            id = "rt_zip_test_01",
            topic = "Portable ZIP v3 Persistence Test",
            savedAt = "2026-11-23 05:00",
            consensusScorePercent = 94,
            finalVerdict = "Adopt schemaVersion 3 with full backward compatibility.",
            dissentNotes = listOf("Validate legacy v2 restores."),
            actionableNextSteps = listOf("Export ZIP", "Import ZIP"),
            enabledAgentIds = listOf("agent_architect", "agent_security"),
            phases = listOf(
                RoundtablePhaseState(
                    phase = RoundtablePhaseType.FINAL_CONSENSUS,
                    status = RoundtablePhaseStatus.COMPLETED,
                    progress = 1f,
                    phaseSummary = "Final consensus complete"
                )
            )
        )

        val baos = ByteArrayOutputStream()
        val exportReport = VaultZipBackupManager.exportToStream(
            outputStream = baos,
            state = vm.uiState.value,
            roundtableHistory = listOf(sampleRecord)
        )
        assertTrue(exportReport.success)
        assertEquals(1, exportReport.roundtablesProcessedCount)

        val importResult = VaultZipBackupManager.importFromStream(ByteArrayInputStream(baos.toByteArray()))
        assertTrue(importResult.report.success)
        assertEquals(1, importResult.restoredRoundtableHistory.size)
        val restored = importResult.restoredRoundtableHistory.first()
        assertEquals("rt_zip_test_01", restored.id)
        assertEquals("Portable ZIP v3 Persistence Test", restored.topic)
        assertEquals(94, restored.consensusScorePercent)

        // Backward compatibility: v2 archive without roundtableHistory key must import cleanly
        val legacyBaos = ByteArrayOutputStream()
        ZipOutputStream(legacyBaos).use { zos ->
            val v2State = JSONObject().apply {
                put("schemaVersion", 2)
                put("projects", DevenPersistenceManager.projectsToJsonArray(vm.uiState.value.projects))
            }.toString().toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry("workspace/full_state_backup.json"))
            zos.write(v2State)
            zos.closeEntry()
        }
        val legacyImport = VaultZipBackupManager.importFromStream(ByteArrayInputStream(legacyBaos.toByteArray()))
        assertTrue(legacyImport.report.success)
        assertTrue(legacyImport.restoredProjects.isNotEmpty())
        assertTrue(legacyImport.restoredRoundtableHistory.isEmpty())
    }

    @Test
    fun advancedSystemsEngine_shellCommandsExecuteSafelyWithoutNullChecksFailure() {
        val vm = MainViewModel()
        val state = vm.uiState.value

        val lsRes = DevenAdvancedSystemsEngine.executeTerminalCommand("ls", state, context = null)
        assertEquals(0, lsRes.exitCode)
        assertTrue(lsRes.output.contains("Directory:"))

        val writeRes = DevenAdvancedSystemsEngine.executeTerminalCommand(
            "write wave6_check.md Hello Wave 6",
            state,
            context = null
        )
        assertEquals(0, writeRes.exitCode)
        assertTrue(writeRes.output.contains("Wrote"))

        val catRes = DevenAdvancedSystemsEngine.executeTerminalCommand(
            "cat wave6_check.md",
            state,
            context = null
        )
        assertEquals(0, catRes.exitCode)
        assertTrue(catRes.output.contains("Hello Wave 6"))
    }
}
