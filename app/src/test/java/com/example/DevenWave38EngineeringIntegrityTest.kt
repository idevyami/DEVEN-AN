package com.example

import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.ProjectContextEngine
import com.example.data.DevenJsonSerializationCodec
import com.example.mcp.McpDiscoveryResult
import com.example.mcp.McpToolCallResult
import com.example.mcp.McpTransportClient
import com.example.mcp.RealMcpHttpJsonRpcClient
import com.example.mcp.UnifiedMcpGateway
import com.example.models.ContextScope
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.ObsidianVaultNote
import com.example.models.WorkspaceProject
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave38EngineeringIntegrityTest {

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
        DevenSystemEventBus.attachPersistenceSink(null)
    }

    @Test
    fun projectContextEngine_strictOwnership_excludesUnownedAndPrivateAndSharesOnlyGlobal() {
        val astro = WorkspaceProject(id = "proj_astro", name = "ASTRO", description = "Telemetry", isActive = true)
        val dastivo = WorkspaceProject(id = "proj_dastivo", name = "DASTIVO", description = "Commerce", isActive = false)

        val state = MainUiState(
            activeProjectId = astro.id,
            projects = listOf(astro, dastivo),
            memories = listOf(
                KnowledgePack("m_astro", "Orbit Cache", "ASTRO room cache", "ARCH", "100", 0.9f, projectId = astro.id, scope = ContextScope.PROJECT),
                KnowledgePack("m_dastivo", "Tax Ledger", "DASTIVO VAT", "FIN", "90", 0.8f, projectId = dastivo.id, scope = ContextScope.PROJECT),
                // Even if title mentions ASTRO, unowned PROJECT memory must NEVER leak.
                KnowledgePack("m_unowned", "ASTRO Note Unowned", "No explicit owner", "MISC", "50", 0.5f, projectId = null, scope = ContextScope.PROJECT),
                KnowledgePack("m_global", "Shared Coding Standard", "Immutable state", "STD", "70", 0.9f, projectId = null, scope = ContextScope.GLOBAL),
                KnowledgePack("m_private", "Personal Scratchpad", "Never inject", "PRIV", "40", 0.4f, projectId = astro.id, scope = ContextScope.PRIVATE)
            ),
            obsidianNotes = listOf(
                ObsidianVaultNote("n_astro", "ASTRO Spec", "Projects", listOf("#astro"), emptyList(), "", "body", "local", "now", projectId = astro.id, scope = ContextScope.PROJECT),
                ObsidianVaultNote("n_dastivo", "DASTIVO Spec", "Projects", listOf("#dastivo"), emptyList(), "", "body", "local", "now", projectId = dastivo.id, scope = ContextScope.PROJECT),
                ObsidianVaultNote("n_unowned", "Unowned Note", "Inbox", emptyList(), emptyList(), "", "body", "local", "now", projectId = null, scope = ContextScope.PROJECT),
                ObsidianVaultNote("n_global", "Global ADR", "Standards", emptyList(), emptyList(), "", "body", "local", "now", projectId = null, scope = ContextScope.GLOBAL),
                ObsidianVaultNote("n_private", "Private Journal", "Private", emptyList(), emptyList(), "", "body", "local", "now", projectId = astro.id, scope = ContextScope.PRIVATE)
            )
        )

        val astroSnap = ProjectContextEngine.buildSnapshot(state, projectId = astro.id, emitEvent = true)
        assertNotNull(astroSnap)
        astroSnap!!

        assertEquals(listOf("m_astro", "m_global"), astroSnap.relatedMemories.map { it.id })
        assertEquals(listOf("n_astro", "n_global"), astroSnap.relatedVaultNotes.map { it.id })
        assertEquals(2, astroSnap.excludedForeignItemsCount)
        assertEquals(2, astroSnap.excludedUnownedItemsCount)
        assertEquals(2, astroSnap.excludedPrivateItemsCount)

        val dastivoSnap = ProjectContextEngine.buildSnapshot(state, projectId = dastivo.id, emitEvent = false)
        assertNotNull(dastivoSnap)
        dastivoSnap!!
        assertEquals(listOf("m_dastivo", "m_global"), dastivoSnap.relatedMemories.map { it.id })
        assertEquals(listOf("n_dastivo", "n_global"), dastivoSnap.relatedVaultNotes.map { it.id })
    }

    @Test
    fun memoryAndNoteJsonCodec_roundTripsProjectIdAndScope() {
        val memories = listOf(
            KnowledgePack("m1", "Owned", "s", "ARCH", "100", 0.9f, projectId = "proj_a", scope = ContextScope.PROJECT),
            KnowledgePack("m2", "Global", "s", "STD", "80", 0.8f, projectId = null, scope = ContextScope.GLOBAL),
            KnowledgePack("m3", "Private", "s", "PRIV", "60", 0.5f, projectId = "proj_a", scope = ContextScope.PRIVATE)
        )
        val restoredMemories = DevenJsonSerializationCodec.memoriesFromJsonArray(
            DevenJsonSerializationCodec.memoriesToJsonArray(memories)
        )
        assertEquals("proj_a", restoredMemories[0].projectId)
        assertEquals(ContextScope.PROJECT, restoredMemories[0].scope)
        assertNull(restoredMemories[1].projectId)
        assertEquals(ContextScope.GLOBAL, restoredMemories[1].scope)
        assertEquals("proj_a", restoredMemories[2].projectId)
        assertEquals(ContextScope.PRIVATE, restoredMemories[2].scope)

        val notes = listOf(
            ObsidianVaultNote("n1", "N1", "F", listOf("#t"), emptyList(), "", "b", "tier", "now", projectId = "proj_a", scope = ContextScope.PROJECT),
            ObsidianVaultNote("n2", "N2", "F", listOf("#t"), emptyList(), "", "b", "tier", "now", projectId = null, scope = ContextScope.GLOBAL)
        )
        val restoredNotes = DevenJsonSerializationCodec.obsidianNotesFromJsonArray(
            DevenJsonSerializationCodec.obsidianNotesToJsonArray(notes)
        )
        assertEquals("proj_a", restoredNotes[0].projectId)
        assertEquals(ContextScope.PROJECT, restoredNotes[0].scope)
        assertNull(restoredNotes[1].projectId)
        assertEquals(ContextScope.GLOBAL, restoredNotes[1].scope)
    }

    @Test
    fun unifiedMcpGateway_rethrowsCancellationExceptionInsteadOfSwallowing() = runBlocking {
        val cancellingClient = object : McpTransportClient {
            override suspend fun initializeAndDiscoverTools(
                endpoint: String,
                authHeader: String?
            ): Result<McpDiscoveryResult> = throw CancellationException("Cancelled discovery")

            override suspend fun callTool(
                endpoint: String,
                toolName: String,
                argumentsJson: String,
                authHeader: String?
            ): Result<McpToolCallResult> = throw CancellationException("Cancelled tool call")
        }
        val gateway = UnifiedMcpGateway(transportClient = cancellingClient)

        try {
            gateway.discoverTools("https://mcp.example.com/rpc", projectId = "proj_1")
            fail("Expected CancellationException to propagate from discoverTools")
        } catch (_: CancellationException) {
            // expected
        }

        try {
            gateway.invokeTool("https://mcp.example.com/rpc", "ping", "{}", projectId = "proj_1")
            fail("Expected CancellationException to propagate from invokeTool")
        } catch (_: CancellationException) {
            // expected
        }

        assertTrue("Cancellation must not emit fake MCP_FAILED events", DevenSystemEventBus.events.value.isEmpty())
    }

    @Test
    fun unifiedMcpGateway_enforcesHttpsAndAllowsLoopbackHttpOnly() = runBlocking {
        var transportCalled = false
        val fakeClient = object : McpTransportClient {
            override suspend fun initializeAndDiscoverTools(endpoint: String, authHeader: String?): Result<McpDiscoveryResult> {
                transportCalled = true
                return Result.success(McpDiscoveryResult("srv", "2025-03-26", emptyList(), 5))
            }

            override suspend fun callTool(endpoint: String, toolName: String, argumentsJson: String, authHeader: String?): Result<McpToolCallResult> {
                transportCalled = true
                return Result.success(McpToolCallResult(toolName, false, "ok", "{}", 5))
            }
        }
        val gateway = UnifiedMcpGateway(transportClient = fakeClient)

        assertTrue(UnifiedMcpGateway.isRemoteHttpEndpoint("https://mcp.deven.dev/rpc"))
        assertTrue(UnifiedMcpGateway.isRemoteHttpEndpoint("http://localhost:8080/mcp"))
        assertTrue(UnifiedMcpGateway.isRemoteHttpEndpoint("http://127.0.0.1:8080/mcp"))
        assertTrue(UnifiedMcpGateway.isRemoteHttpEndpoint("http://10.0.2.2:8080/mcp"))
        assertTrue(UnifiedMcpGateway.isRemoteHttpEndpoint("http://[::1]:8080/mcp"))
        assertFalse(UnifiedMcpGateway.isRemoteHttpEndpoint("http://remote-mcp.example.com/rpc"))
        assertFalse(UnifiedMcpGateway.isRemoteHttpEndpoint("ftp://mcp.deven.dev/rpc"))

        val rejected = gateway.invokeTool(
            endpoint = "http://remote-mcp.example.com/rpc",
            toolName = "ping",
            argumentsJson = "{}",
            authHeader = "Bearer test_token_never_send_over_http",
            projectId = "proj_1"
        )
        assertFalse(rejected.isSuccess)
        assertFalse("Transport must never be called for non-loopback HTTP", transportCalled)
        assertEquals(DevenSystemEventType.MCP_FAILED, DevenSystemEventBus.events.value.first().type)
    }

    @Test
    fun realMcpHttpJsonRpcClient_reusesNegotiatedSessionIdAndChecksRedirectAuthPolicy() = runBlocking {
        var receivedSessionOnCallTool: String? = null
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/mcp") { exchange ->
                val body = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                val req = if (body.isNotBlank()) JSONObject(body) else JSONObject()
                val method = req.optString("method")
                val incomingSession = exchange.requestHeaders.getFirst("Mcp-Session-Id")

                val responseJson = when (method) {
                    "initialize" -> {
                        exchange.responseHeaders.add("Mcp-Session-Id", "sess_wave38_001")
                        """{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-03-26","serverInfo":{"name":"LocalTestMCP"}}}"""
                    }
                    "notifications/initialized" -> ""
                    "tools/list" -> {
                        assertEquals("sess_wave38_001", incomingSession)
                        """{"jsonrpc":"2.0","id":2,"result":{"tools":[{"name":"echo","description":"Echo tool","inputSchema":{"properties":{}}}]}}"""
                    }
                    "tools/call" -> {
                        receivedSessionOnCallTool = incomingSession
                        """{"jsonrpc":"2.0","id":3,"result":{"isError":false,"content":[{"type":"text","text":"session_ok"}]}}"""
                    }
                    else -> """{"jsonrpc":"2.0","id":0,"result":{}}"""
                }
                val bytes = responseJson.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(if (bytes.isEmpty()) 204 else 200, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                if (bytes.isNotEmpty()) {
                    exchange.responseBody.use { it.write(bytes) }
                } else {
                    exchange.close()
                }
            }
            server.start()

            val port = server.address.port
            val endpoint = "http://127.0.0.1:$port/mcp"
            val client = RealMcpHttpJsonRpcClient()

            val discovery = client.initializeAndDiscoverTools(endpoint)
            assertTrue("Discovery should succeed on loopback HTTP", discovery.isSuccess)
            assertEquals("sess_wave38_001", discovery.getOrNull()?.sessionId)
            assertEquals("sess_wave38_001", client.cachedSessionId(endpoint))

            val callResult = client.callTool(endpoint, "echo", "{}")
            assertTrue("Tool call should succeed reusing session", callResult.isSuccess)
            assertEquals("session_ok", callResult.getOrNull()?.outputText)
            assertEquals("sess_wave38_001", receivedSessionOnCallTool)
        } finally {
            server.stop(0)
        }

        // Redirect Authorization policy checks
        assertTrue(
            RealMcpHttpJsonRpcClient.shouldKeepAuthHeaderOnRedirect(
                URL("https://mcp.example.com/v1"),
                URL("https://mcp.example.com:443/v2")
            )
        )
        assertFalse(
            RealMcpHttpJsonRpcClient.shouldKeepAuthHeaderOnRedirect(
                URL("https://mcp.example.com/v1"),
                URL("https://evil.other.com/v2")
            )
        )
        assertFalse(
            RealMcpHttpJsonRpcClient.shouldKeepAuthHeaderOnRedirect(
                URL("https://mcp.example.com/v1"),
                URL("http://mcp.example.com/v1")
            )
        )
        assertFalse(
            RealMcpHttpJsonRpcClient.shouldKeepAuthHeaderOnRedirect(
                URL("https://mcp.example.com:8443/v1"),
                URL("https://mcp.example.com:9443/v1")
            )
        )
    }

    @Test
    fun devenSystemEventBus_persistsCorrelationMetadataAcrossJsonRoundTrip() {
        var persistedSnapshot = ""
        DevenSystemEventBus.attachPersistenceSink(debounceMs = 0L) { json -> persistedSnapshot = json }

        val parent = DevenSystemEventBus.emit(
            type = DevenSystemEventType.AGENT_STARTED,
            source = "Workflow",
            projectId = "proj_astro",
            messageFa = "شروع",
            messageEn = "Started",
            correlationId = "corr_99",
            taskId = "task_42",
            agentId = "agent_claude"
        )
        DevenSystemEventBus.emit(
            type = DevenSystemEventType.MCP_TOOL_INVOKED,
            severity = DevenEventSeverity.INFO,
            source = "UnifiedMcpGateway",
            projectId = "proj_astro",
            messageFa = "ابزار اجرا شد",
            messageEn = "Tool invoked",
            correlationId = "corr_99",
            parentEventId = parent.id,
            taskId = "task_42",
            agentId = "agent_claude"
        )

        assertTrue("Expected persistence sink to receive JSON snapshot", persistedSnapshot.isNotBlank())
        assertEquals(2, DevenSystemEventBus.eventsForCorrelation("corr_99").size)

        DevenSystemEventBus.clear()
        assertEquals(0, DevenSystemEventBus.events.value.size)

        val restoredCount = DevenSystemEventBus.importFromJson(persistedSnapshot)
        assertEquals(2, restoredCount)

        val child = DevenSystemEventBus.events.value.first()
        assertEquals("corr_99", child.correlationId)
        assertEquals(parent.id, child.parentEventId)
        assertEquals("task_42", child.taskId)
        assertEquals("agent_claude", child.agentId)
    }

    @Test
    fun securityAndBuildDocs_matchFirestoreRulesCollectionsAndFields() {
        val docFile = if (File("SECURITY_AND_BUILD.md").exists()) {
            File("SECURITY_AND_BUILD.md")
        } else {
            File("../SECURITY_AND_BUILD.md")
        }
        val doc = docFile.readText()
        assertTrue(doc.contains("users/{userId}"))
        assertTrue(doc.contains("shared_skills/{skillId}"))
        assertTrue(doc.contains("authorUid"))
        assertFalse(doc.contains("workspaces/{userId}"))
        assertFalse(doc.contains("public_skills/{skillId}"))
        assertFalse(doc.contains("ownerUid"))
    }
}
