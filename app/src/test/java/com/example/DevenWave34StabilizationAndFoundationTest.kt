package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.core.CapabilityTruthMatrix
import com.example.core.CapabilityVerificationStatus
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.ProjectContextEngine
import com.example.mcp.McpDiscoveryResult
import com.example.mcp.McpToolCallResult
import com.example.mcp.McpTransportClient
import com.example.mcp.UnifiedMcpGateway
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.McpToolSpec
import com.example.models.ObsidianVaultNote
import com.example.models.ProjectTask
import com.example.models.SharedChannel
import com.example.models.TaskPriority
import com.example.models.WorkspaceProject
import com.example.ui.components.CapabilityTruthMatrixCard
import com.example.ui.theme.DevoidNexusTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave34StabilizationAndFoundationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
    }

    @Test
    fun projectContextEngine_isolatesMemoriesNotesChannelsAndTasksByProject() {
        val astro = WorkspaceProject(
            id = "proj_astro",
            name = "ASTRO",
            description = "Telemetry app",
            isActive = true,
            tasks = listOf(
                ProjectTask("t1", "Build orbit chart", "UI", TaskPriority.HIGH, isCompleted = false),
                ProjectTask("t2", "Ship splash", "UI", TaskPriority.LOW, isCompleted = true)
            )
        )
        val dastivo = WorkspaceProject(
            id = "proj_dastivo",
            name = "DASTIVO",
            description = "Commerce platform",
            isActive = false,
            tasks = listOf(
                ProjectTask("t3", "Wire checkout", "Backend", TaskPriority.HIGH, isCompleted = false)
            )
        )

        val state = MainUiState(
            activeProjectId = astro.id,
            projects = listOf(astro, dastivo),
            channels = listOf(
                SharedChannel("ch_a", "astro-arch", "ASTRO channel", "ROUND_ROBIN", listOf("Architect"), emptyList(), projectId = astro.id),
                SharedChannel("ch_d", "dastivo-sales", "DASTIVO channel", "ROUND_ROBIN", listOf("Analyst"), emptyList(), projectId = dastivo.id)
            ),
            memories = listOf(
                KnowledgePack("m_astro", "ASTRO caching", "Use Room cache for ASTRO telemetry", "Architecture", "120", 0.9f, sourceOrigin = "ASTRO Spec", isLockedDecision = true, projectId = astro.id, scope = com.example.models.ContextScope.PROJECT),
                KnowledgePack("m_dastivo", "DASTIVO tax", "VAT rules for DASTIVO invoices", "Finance", "90", 0.8f, sourceOrigin = "DASTIVO Spec", isLockedDecision = false, projectId = dastivo.id, scope = com.example.models.ContextScope.PROJECT),
                KnowledgePack("m_shared", "Kotlin style", "Use immutable state classes", "General", "60", 0.7f, sourceOrigin = "Core Standards", isLockedDecision = true, scope = com.example.models.ContextScope.GLOBAL)
            ),
            obsidianNotes = listOf(
                ObsidianVaultNote("n_a", "ASTRO Notes", "Projects/ASTRO", listOf("astro"), emptyList(), "", "body", "local", "now", projectId = astro.id, scope = com.example.models.ContextScope.PROJECT),
                ObsidianVaultNote("n_d", "DASTIVO Notes", "Projects/DASTIVO", listOf("dastivo"), emptyList(), "", "body", "local", "now", projectId = dastivo.id, scope = com.example.models.ContextScope.PROJECT)
            )
        )

        val astroSnap = ProjectContextEngine.buildSnapshot(state, projectId = astro.id, emitEvent = true)
        assertNotNull(astroSnap)
        astroSnap!!
        assertEquals(listOf("t1"), astroSnap.openTasks.map { it.id })
        assertEquals(1, astroSnap.completedTasksCount)
        assertEquals(listOf("ch_a"), astroSnap.scopedChannels.map { it.id })
        assertEquals(listOf("m_astro", "m_shared"), astroSnap.relatedMemories.map { it.id })
        assertEquals(listOf("n_a"), astroSnap.relatedVaultNotes.map { it.id })
        assertEquals(3, astroSnap.excludedForeignItemsCount)

        val dastivoSnap = ProjectContextEngine.buildSnapshot(state, projectId = dastivo.id, emitEvent = false)
        assertNotNull(dastivoSnap)
        dastivoSnap!!
        assertEquals(listOf("ch_d"), dastivoSnap.scopedChannels.map { it.id })
        assertEquals(listOf("m_dastivo", "m_shared"), dastivoSnap.relatedMemories.map { it.id })
        assertEquals(listOf("n_d"), dastivoSnap.relatedVaultNotes.map { it.id })
        assertEquals(3, dastivoSnap.excludedForeignItemsCount)

        val emitted = DevenSystemEventBus.eventsForProject(astro.id)
        assertEquals(1, emitted.size)
        assertEquals(DevenSystemEventType.CONTEXT_SCOPED, emitted.first().type)
    }

    @Test
    fun devenSystemEventBus_enforcesRingBufferCapAndProjectFilter() {
        val total = DevenSystemEventBus.DEFAULT_MAX_EVENTS + 25
        for (i in 1..total) {
            DevenSystemEventBus.emit(
                type = if (i % 2 == 0) DevenSystemEventType.TASK_COMPLETED else DevenSystemEventType.MCP_TOOL_INVOKED,
                source = "UnitTest",
                projectId = if (i % 2 == 0) "proj_even" else "proj_odd",
                messageFa = "رویداد $i",
                messageEn = "Event $i"
            )
        }

        val all = DevenSystemEventBus.events.value
        assertEquals(DevenSystemEventBus.DEFAULT_MAX_EVENTS, all.size)
        assertEquals("Event $total", all.first().messageEn)
        assertTrue(DevenSystemEventBus.eventsForProject("proj_even").all { it.projectId == "proj_even" })
        assertTrue(DevenSystemEventBus.eventsForProject("proj_odd").all { it.projectId == "proj_odd" })
    }

    @Test
    fun capabilityTruthMatrix_hasValidUniqueBilingualEntriesAndFilters() {
        val entries = CapabilityTruthMatrix.entries
        assertTrue(entries.size >= 10)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        for (e in entries) {
            assertTrue("Missing EN title for ${e.id}", e.titleEn.isNotBlank())
            assertTrue("Missing FA title for ${e.id}", e.titleFa.isNotBlank())
            assertTrue("Missing EN truthSource for ${e.id}", e.truthSourceEn.isNotBlank())
            assertTrue("Missing FA truthSource for ${e.id}", e.truthSourceFa.isNotBlank())
            assertTrue("Missing EN checklist for ${e.id}", e.physicalTestChecklistEn.isNotBlank())
            assertTrue("Missing FA checklist for ${e.id}", e.physicalTestChecklistFa.isNotBlank())
        }

        val summary = CapabilityTruthMatrix.summarize()
        assertEquals(
            summary.total,
            summary.liveCount + summary.partialCount + summary.needsDeviceQaCount +
                summary.simulatedCount + summary.brokenCount + summary.notImplementedCount
        )

        val simulatedOnly = CapabilityTruthMatrix.filter(statusFilter = CapabilityVerificationStatus.SIMULATED)
        assertTrue(simulatedOnly.isNotEmpty())
        assertTrue(simulatedOnly.all { it.status == CapabilityVerificationStatus.SIMULATED })

        val mcpHits = CapabilityTruthMatrix.filter(query = "json-rpc")
        assertTrue(mcpHits.any { it.id == "cap_mcp_http_client" })
    }

    @Test
    fun unifiedMcpGateway_validatesEndpointsPermissionsAndEmitsEvents() = runBlocking {
        var transportCalls = 0
        var shouldReturnToolError = false
        val fakeClient = object : McpTransportClient {
            override suspend fun initializeAndDiscoverTools(
                endpoint: String,
                authHeader: String?
            ): Result<McpDiscoveryResult> {
                transportCalls++
                return Result.success(
                    McpDiscoveryResult(
                        serverName = "TestServer",
                        protocolVersion = "2025-03-26",
                        tools = listOf(McpToolSpec("ping", "Ping server", "{}", "{}")),
                        latencyMs = 12
                    )
                )
            }

            override suspend fun callTool(
                endpoint: String,
                toolName: String,
                argumentsJson: String,
                authHeader: String?
            ): Result<McpToolCallResult> {
                transportCalls++
                return Result.success(
                    McpToolCallResult(
                        toolName = toolName,
                        isError = shouldReturnToolError,
                        outputText = if (shouldReturnToolError) "Tool refused input" else "pong",
                        latencyMs = 15
                    )
                )
            }
        }

        val gateway = UnifiedMcpGateway(transportClient = fakeClient)

        val denied = gateway.discoverTools("https://mcp.example.com", permissionGranted = false, projectId = "p1")
        assertFalse(denied.isSuccess)
        assertEquals(0, transportCalls)
        assertEquals(DevenSystemEventType.MCP_FAILED, DevenSystemEventBus.events.value.first().type)

        val invalidUrl = gateway.invokeTool("ftp://invalid.local", "ping", "{}", projectId = "p1")
        assertFalse(invalidUrl.isSuccess)
        assertEquals(0, transportCalls)

        val blankTool = gateway.invokeTool("https://mcp.example.com", "  ", "{}", projectId = "p1")
        assertFalse(blankTool.isSuccess)
        assertEquals(0, transportCalls)

        val okDiscover = gateway.discoverTools("https://mcp.example.com", projectId = "p1")
        assertTrue(okDiscover.isSuccess)
        assertEquals(1, okDiscover.data?.tools?.size)
        assertEquals(1, transportCalls)
        assertEquals(DevenSystemEventType.MCP_TOOL_INVOKED, DevenSystemEventBus.events.value.first().type)

        val okCall = gateway.invokeTool("https://mcp.example.com", "ping", "{}", projectId = "p1")
        assertTrue(okCall.isSuccess)
        assertEquals("pong", okCall.data?.outputText)
        assertNull(okCall.errorMessage)

        shouldReturnToolError = true
        val toolErr = gateway.invokeTool("https://mcp.example.com", "ping", "{}", projectId = "p1")
        assertFalse(toolErr.isSuccess)
        assertNotNull(toolErr.data)
        assertEquals("Tool refused input", toolErr.errorMessage)
        assertEquals(DevenEventSeverity.WARNING, DevenSystemEventBus.events.value.first().severity)
        assertEquals(DevenSystemEventType.MCP_FAILED, DevenSystemEventBus.events.value.first().type)
    }

    @Test
    fun capabilityTruthMatrixCard_filtersByStatusSearchAndTogglesEvents() {
        val sampleEvent = DevenSystemEventBus.emit(
            type = DevenSystemEventType.PROJECT_SELECTED,
            source = "ComposeTest",
            projectId = "proj_test",
            messageFa = "پروژه انتخاب شد",
            messageEn = "Project selected"
        )
        val snapshot = ProjectContextEngine.buildSnapshot(
            MainUiState(
                activeProjectId = "proj_test",
                projects = listOf(WorkspaceProject("proj_test", "TEST", "desc", isActive = true))
            )
        )

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CapabilityTruthMatrixCard(
                        isPersian = false,
                        isDarkTheme = true,
                        contextSnapshot = snapshot,
                        recentEvents = listOf(sampleEvent)
                    )
                }
            }
        }

        composeRule.onNodeWithTag("capability_truth_matrix_card").assertIsDisplayed()
        composeRule.onNodeWithTag("truth_matrix_context_summary").assertIsDisplayed()

        composeRule.onNodeWithTag("truth_matrix_filter_simulated").performScrollTo().performClick()
        composeRule.onNodeWithTag("truth_matrix_item_cap_diagnostic_simulators").assertIsDisplayed()
        composeRule.onNodeWithTag("truth_matrix_item_cap_gemini_console").assertDoesNotExist()

        composeRule.onNodeWithTag("truth_matrix_filter_all").performScrollTo().performClick()
        composeRule.onNodeWithTag("truth_matrix_search_input").performScrollTo().performTextInput("zzz_no_match_zzz")
        composeRule.onNodeWithTag("truth_matrix_empty_state").assertIsDisplayed()

        composeRule.onNodeWithTag("truth_matrix_search_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("truth_matrix_toggle_events_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("truth_matrix_events_list").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun wave34WiringAndDocs_areInPlace() {
        val memoryTab = File("src/main/java/com/example/ui/screens/LivingWorldMemoryKernelTab.kt").readText()
        assertTrue(memoryTab.contains("if (state.isDeveloperDiagnosticsEnabled)"))
        assertTrue(memoryTab.contains("CapabilityTruthMatrixCard"))

        val pipeline = File("src/main/java/com/example/viewmodel/MainLivePipelineCoordinator.kt").readText()
        assertTrue(pipeline.contains("unifiedMcpGateway"))

        val govExt = File("src/main/java/com/example/viewmodel/MainWorkflowGovernanceExtensions.kt")
        assertTrue("Expected MainWorkflowGovernanceExtensions.kt to exist", govExt.exists())

        val govMain = File("src/main/java/com/example/viewmodel/MainWorkflowAndGovernanceCoordinator.kt")
        val lineCount = govMain.readLines().size
        assertTrue("Expected MainWorkflowAndGovernanceCoordinator.kt < 1750 lines, was $lineCount", lineCount < 1750)

        val qaDoc = File("../docs/REAL_DEVICE_QA_CHECKLIST.md")
        assertTrue("Expected /docs/REAL_DEVICE_QA_CHECKLIST.md to exist", qaDoc.exists())
        val qaText = qaDoc.readText()
        assertTrue(qaText.contains("UnifiedMcpGateway"))
        assertTrue(qaText.contains("App Check"))
        assertTrue(qaText.contains("Private Release Keystore"))
    }
}
