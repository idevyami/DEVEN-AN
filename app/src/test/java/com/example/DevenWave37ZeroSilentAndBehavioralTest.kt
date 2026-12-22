package com.example

import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.data.DevenAdvancedSystemsEngine
import com.example.models.KnowledgePack
import com.example.models.WorkspaceProject
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave37ZeroSilentAndBehavioralTest {

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
    }

    @Test
    fun entireMainSourceTree_containsZeroSilentExceptionCatches() {
        val srcRoot = File("src/main/java/com/example")
        val offenders = srcRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("catch (_: Exception)") }
            .map { it.relativeTo(srcRoot).path.replace('\\', '/') }
            .toList()

        assertTrue(
            "Expected zero silent catch (_: Exception) blocks across src/main/java/com/example, found: $offenders",
            offenders.isEmpty()
        )
    }

    @Test
    fun wave37HardenedFiles_emitStructuredWarningLogs() {
        val hardenedPaths = listOf(
            "src/main/java/com/example/data/DevenPromptAndEvaluationEngine.kt",
            "src/main/java/com/example/data/DevenJsonSerializationCodec.kt",
            "src/main/java/com/example/skills/SkillRecorderModelsAndEngine.kt",
            "src/main/java/com/example/viewmodel/MainSkillStudioCoordinator.kt",
            "src/main/java/com/example/ui/components/Wave18LiveCameraModal.kt"
        )

        for (path in hardenedPaths) {
            val file = File(path)
            assertTrue("Missing file: $path", file.exists())
            assertTrue("Expected Log.w warning logging in $path", file.readText().contains("Log.w("))
        }
    }

    @Test
    fun splitWave37Files_existAndOriginalFilesStayBelowSizeLimit() {
        val extractedPaths = listOf(
            "src/main/java/com/example/viewmodel/MainInitialStateHydrationSupport.kt",
            "src/main/java/com/example/data/DevenSteroidsOmniSyncHelper.kt",
            "src/main/java/com/example/data/DevenAdvancedSystemsReportHelper.kt",
            "src/main/java/com/example/viewmodel/MainWorkflowBackgroundAndTokenExtensions.kt"
        )
        for (path in extractedPaths) {
            assertTrue("Expected extracted file to exist: $path", File(path).exists())
        }

        val boundedOriginals = listOf(
            "src/main/java/com/example/viewmodel/MainInitialStateFactory.kt",
            "src/main/java/com/example/data/DevenSteroidsAutomationEngine.kt",
            "src/main/java/com/example/data/DevenAdvancedSystemsEngine.kt",
            "src/main/java/com/example/viewmodel/MainWorkflowAndGovernanceCoordinator.kt"
        )
        for (path in boundedOriginals) {
            val lineCount = File(path).readLines().size
            assertTrue("Expected $path < 1450 lines after Wave 37 split, was $lineCount", lineCount < 1450)
        }
    }

    @Test
    fun mainViewModel_projectSwitchAndForgeCompile_enforceStrictProjectIsolationAndEvents() {
        val vm = MainViewModel()
        val astro = WorkspaceProject(id = "proj_astro", name = "ASTRO", description = "Orbital telemetry stack", isActive = true)
        val dastivo = WorkspaceProject(id = "proj_dastivo", name = "DASTIVO", description = "Commerce invoice ledger", isActive = false)
        val astroMemory = KnowledgePack(
            id = "m_astro",
            title = "ASTRO Orbit Cache",
            summary = "Store ASTRO ephemeris snapshots locally",
            category = "ARCH",
            tokenSize = "120 tok",
            importanceScore = 0.95f,
            sourceOrigin = "ASTRO Architecture",
            isLockedDecision = true,
            projectId = astro.id,
            scope = com.example.models.ContextScope.PROJECT
        )
        val dastivoMemory = KnowledgePack(
            id = "m_dastivo",
            title = "DASTIVO Tax Ledger",
            summary = "Compute DASTIVO invoice VAT per region",
            category = "FINANCE",
            tokenSize = "110 tok",
            importanceScore = 0.92f,
            sourceOrigin = "DASTIVO Billing Spec",
            isLockedDecision = true,
            projectId = dastivo.id,
            scope = com.example.models.ContextScope.PROJECT
        )

        vm._uiState.value = vm._uiState.value.copy(
            activeProjectId = astro.id,
            projects = listOf(astro, dastivo),
            memories = listOf(astroMemory, dastivoMemory),
            selectedContextMemoryIds = listOf(astroMemory.id, dastivoMemory.id)
        )

        vm.selectProject(astro.id)
        vm.compileNewPromptArtifact("Audit ASTRO orbital cache synchronization")

        val astroPrompt = vm.uiState.value.compiledPrompts.firstOrNull()
        assertNotNull("Expected compiled ASTRO prompt artifact", astroPrompt)
        assertTrue(astroPrompt!!.includedMemoryIds.contains(astroMemory.id))
        assertFalse(astroPrompt.includedMemoryIds.contains(dastivoMemory.id))

        val eventsAfterAstro = DevenSystemEventBus.events.value.map { it.type }
        assertTrue("Expected PROJECT_SELECTED event", eventsAfterAstro.contains(DevenSystemEventType.PROJECT_SELECTED))
        assertTrue("Expected CONTEXT_SCOPED event", eventsAfterAstro.contains(DevenSystemEventType.CONTEXT_SCOPED))

        DevenSystemEventBus.clear()
        vm.selectProject(dastivo.id)
        vm.compileNewPromptArtifact("Audit DASTIVO invoice VAT pipeline")

        val dastivoPrompt = vm.uiState.value.compiledPrompts.firstOrNull()
        assertNotNull("Expected compiled DASTIVO prompt artifact", dastivoPrompt)
        assertEquals(dastivo.id, vm.uiState.value.activeProjectId)
        assertTrue(dastivoPrompt!!.includedMemoryIds.contains(dastivoMemory.id))
        assertFalse(dastivoPrompt.includedMemoryIds.contains(astroMemory.id))

        val eventsAfterDastivo = DevenSystemEventBus.events.value.map { it.type }
        assertTrue("Expected PROJECT_SELECTED event for DASTIVO", eventsAfterDastivo.contains(DevenSystemEventType.PROJECT_SELECTED))
        assertTrue("Expected CONTEXT_SCOPED event for DASTIVO", eventsAfterDastivo.contains(DevenSystemEventType.CONTEXT_SCOPED))

        vm.cancelBackgroundJobsForTestingSafe()
    }

    @Test
    fun advancedSystemsEngine_conditionEvaluatorDelegation_remainsAccurate() {
        val (passResult, passDetail) = DevenAdvancedSystemsEngine.evaluateNodeConditionExpression(
            expression = "confidence >= 90 && status == 200 && retries <= 1 && council_ready",
            confidenceScore = 95,
            httpStatus = 200,
            retryCount = 0,
            hasCouncilVerdict = true
        )
        assertTrue(passDetail, passResult)

        val (failResult, _) = DevenAdvancedSystemsEngine.evaluateNodeConditionExpression(
            expression = "confidence >= 95",
            confidenceScore = 72
        )
        assertFalse(failResult)
    }

    private fun MainViewModel.cancelBackgroundJobsForTestingSafe() {
        workflowAndGovernanceCoordinator.cancelJobs()
    }
}
