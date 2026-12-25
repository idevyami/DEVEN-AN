package com.example

import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.ProjectContextEngine
import com.example.mcp.UnifiedMcpGateway
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.WorkspaceProject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave35UnificationTest {

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
    }

    @Test
    fun unifiedMcpGateway_exposesRemoteHttpEndpointCheck() {
        assertTrue(UnifiedMcpGateway.isRemoteHttpEndpoint("https://mcp.deven.dev/rpc"))
        assertTrue(UnifiedMcpGateway.isRemoteHttpEndpoint("http://127.0.0.1:8080/mcp"))
        assertFalse(UnifiedMcpGateway.isRemoteHttpEndpoint("sse://localhost:8090/mcp"))
        assertFalse(UnifiedMcpGateway.isRemoteHttpEndpoint("stdio://local-bridge"))
        assertFalse(UnifiedMcpGateway.isRemoteHttpEndpoint("   "))
    }

    @Test
    fun scopedPromptSelection_excludesForeignProjectEvenIfPreSelected() {
        val astro = WorkspaceProject(id = "proj_astro", name = "ASTRO", description = "Space telemetry", isActive = true)
        val dastivo = WorkspaceProject(id = "proj_dastivo", name = "DASTIVO", description = "Commerce stack", isActive = false)

        val state = MainUiState(
            activeProjectId = astro.id,
            projects = listOf(astro, dastivo),
            memories = listOf(
                KnowledgePack("m_astro", "ASTRO Cache", "Use Room for ASTRO orbits", "Arch", "100", 0.9f, sourceOrigin = "ASTRO Spec", projectId = astro.id, scope = com.example.models.ContextScope.PROJECT),
                KnowledgePack("m_dastivo", "DASTIVO Billing", "Invoice tax logic for DASTIVO", "Finance", "90", 0.8f, sourceOrigin = "DASTIVO Spec", projectId = dastivo.id, scope = com.example.models.ContextScope.PROJECT)
            ),
            selectedContextMemoryIds = listOf("m_astro", "m_dastivo")
        )

        val scopedMemories = ProjectContextEngine.buildSnapshot(state, projectId = astro.id)?.relatedMemories.orEmpty()
        val effectiveInjected = scopedMemories.filter { state.selectedContextMemoryIds.contains(it.id) }

        assertEquals(listOf("m_astro"), effectiveInjected.map { it.id })
        assertFalse(effectiveInjected.any { it.id == "m_dastivo" })
    }

    @Test
    fun consoleCouncilWorkflowAndSync_wireSpineUniformly() {
        val console = File("src/main/java/com/example/viewmodel/MainConsoleAndProjectsCoordinator.kt").readText()
        assertTrue("Console must scope context via ProjectContextEngine", console.contains("ProjectContextEngine.buildSnapshot("))
        assertFalse("Console must not slice raw memories unfiltered", console.contains("val topMemories = snapBefore.memories.take(4)"))

        val council = File("src/main/java/com/example/viewmodel/MainCouncilAndVaultCoordinator.kt").readText()
        assertTrue("Forge prompt compilation must use ProjectContextEngine", council.contains("ProjectContextEngine.buildSnapshot("))
        assertTrue("Conduit must check endpoints via UnifiedMcpGateway", council.contains("UnifiedMcpGateway.isRemoteHttpEndpoint("))
        assertFalse("Conduit should not import RealMcpHttpJsonRpcClient directly", council.contains("RealMcpHttpJsonRpcClient"))
        val sharedRegistry = File("src/main/java/com/example/core/SharedToolRegistry.kt").readText()
        assertTrue("Local Conduit execution must route through SharedToolRegistry", council.contains("MainUnifiedRuntimeBinder.invokeLocalMcpViaRegistry("))
        assertTrue("SharedToolRegistry must emit MCP_TOOL_INVOKED", sharedRegistry.contains("DevenSystemEventType.MCP_TOOL_INVOKED"))

        val workflow = File("src/main/java/com/example/viewmodel/MainWorkflowAndGovernanceCoordinator.kt").readText()
        assertTrue("Workflow must scope context via ProjectContextEngine", workflow.contains("ProjectContextEngine.buildSnapshot("))
        val binder = File("src/main/java/com/example/viewmodel/MainUnifiedRuntimeBinder.kt").readText()
        assertTrue("Workflow MCP nodes must route through SharedToolRegistry remote MCP helper", workflow.contains("MainUnifiedRuntimeBinder.invokeRemoteMcpViaRegistry("))
        assertTrue("SharedToolRegistry remote MCP executor must invoke unifiedMcpGateway", binder.contains("unifiedMcpGateway.invokeTool("))
        assertFalse("Workflow must not import RealMcpHttpJsonRpcClient directly", workflow.contains("RealMcpHttpJsonRpcClient"))
        assertTrue("Workflow gate must emit APPROVAL_REQUIRED", workflow.contains("DevenSystemEventType.APPROVAL_REQUIRED"))
        assertTrue("Workflow failure must emit WORKFLOW_FAILED", workflow.contains("DevenSystemEventType.WORKFLOW_FAILED"))
        assertTrue("Real Accessibility capture must emit CAPTURE_VERIFIED", workflow.contains("DevenSystemEventType.CAPTURE_VERIFIED"))
        assertFalse("Forge workflow node must not pass raw snap.memories.take(4)", workflow.contains("injectedMemories = snap.memories.take(4)"))

        val cloud = File("src/main/java/com/example/viewmodel/MainCloudAndBackupCoordinator.kt").readText()
        assertTrue("Cloud Sync errors must emit SYNC_FAILED", cloud.contains("DevenSystemEventType.SYNC_FAILED"))
    }

    @Test
    fun capabilityTruthMatrixCard_usesAutoMirroredFactCheckIcon() {
        val card = File("src/main/java/com/example/ui/components/CapabilityTruthMatrixCard.kt").readText()
        assertTrue(card.contains("Icons.AutoMirrored.Filled.FactCheck"))
        assertFalse(card.contains("Icons.Default.FactCheck"))
    }
}
