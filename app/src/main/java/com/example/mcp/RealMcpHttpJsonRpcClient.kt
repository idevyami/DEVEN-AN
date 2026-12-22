package com.example.mcp

import android.util.Log
import com.example.models.McpToolSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class McpDiscoveryResult(
    val serverName: String,
    val protocolVersion: String,
    val tools: List<McpToolSpec>,
    val latencyMs: Int,
    val rawTranscript: String = "",
    val sessionId: String? = null
)

data class McpToolCallResult(
    val toolName: String,
    val isError: Boolean,
    val outputText: String,
    val rawJson: String = "",
    val latencyMs: Int = 0
)

/**
 * Transport abstraction for Model Context Protocol (MCP) JSON-RPC 2.0 over Streamable HTTP / SSE.
 */
interface McpTransportClient {
    suspend fun initializeAndDiscoverTools(
        endpoint: String,
        authHeader: String? = null
    ): Result<McpDiscoveryResult>

    suspend fun callTool(
        endpoint: String,
        toolName: String,
        argumentsJson: String,
        authHeader: String? = null
    ): Result<McpToolCallResult>
}

class RealMcpHttpJsonRpcClient(
    private val connectTimeoutMs: Int = 12_000,
    private val readTimeoutMs: Int = 25_000
) : McpTransportClient {

    private val sessionCache = ConcurrentHashMap<String, String>()

    fun cachedSessionId(endpoint: String): String? = sessionCache[normalizeEndpointKey(endpoint)]

    fun clearSessions() {
        sessionCache.clear()
    }

    companion object {
        private const val MAX_REDIRECTS = 5

        fun isLoopbackHost(host: String?): Boolean {
            val normalized = host?.trim()?.lowercase(Locale.ROOT)?.removePrefix("[")?.removeSuffix("]")
                ?: return false
            return normalized == "localhost" ||
                normalized == "127.0.0.1" ||
                normalized == "::1" ||
                normalized == "10.0.2.2"
        }

        /**
         * Enforces HTTPS by default. Plain HTTP is permitted strictly for local loopback
         * development hosts (`localhost`, `127.0.0.1`, `::1`, `10.0.2.2`).
         */
        fun isRemoteHttpEndpoint(endpoint: String): Boolean {
            val trimmed = endpoint.trim()
            if (trimmed.isEmpty()) return false
            val uri = try {
                URI(trimmed)
            } catch (_: IllegalArgumentException) {
                return false
            }
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return false
            return when (scheme) {
                "https" -> true
                "http" -> isLoopbackHost(host)
                else -> false
            }
        }

        fun normalizeEndpointKey(endpoint: String): String {
            return endpoint.trim().trimEnd('/').lowercase(Locale.ROOT)
        }

        internal fun shouldKeepAuthHeaderOnRedirect(currentUrl: URL, nextUrl: URL): Boolean {
            val sameScheme = currentUrl.protocol.equals(nextUrl.protocol, ignoreCase = true)
            val sameHost = currentUrl.host.equals(nextUrl.host, ignoreCase = true)
            val currentPort = if (currentUrl.port != -1) currentUrl.port else currentUrl.defaultPort
            val nextPort = if (nextUrl.port != -1) nextUrl.port else nextUrl.defaultPort
            return sameScheme && sameHost && currentPort == nextPort
        }

        /**
         * Extracts the JSON-RPC 2.0 payload object from either standard `application/json`
         * or Streamable HTTP `text/event-stream` (`data: {...}`) responses.
         */
        fun extractJsonRpcPayload(rawBody: String): JSONObject {
            val trimmed = rawBody.trim()
            if (trimmed.startsWith("{")) {
                return JSONObject(trimmed)
            }
            val dataLines = trimmed.lines()
                .map { it.trim() }
                .filter { it.startsWith("data:") }
                .map { it.removePrefix("data:").trim() }
                .filter { it.isNotEmpty() && it != "[DONE]" }

            for (candidate in dataLines.asReversed()) {
                if (candidate.startsWith("{")) {
                    return JSONObject(candidate)
                }
            }
            throw IllegalStateException("MCP server response did not contain a valid JSON-RPC 2.0 payload.")
        }
    }

    private fun validateEndpointUrl(endpoint: String): URL {
        val trimmed = endpoint.trim()
        val uri = try {
            URI(trimmed)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Invalid MCP endpoint URL: ${e.message}", e)
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host
        if (host.isNullOrBlank()) {
            throw IllegalArgumentException("Invalid MCP endpoint URL: missing host.")
        }
        when (scheme) {
            "https" -> Unit
            "http" -> if (!isLoopbackHost(host)) {
                throw IllegalArgumentException(
                    "Insecure HTTP MCP endpoint rejected for '$host'. HTTPS is required except for localhost/loopback development."
                )
            }
            else -> throw IllegalArgumentException(
                "Unsupported MCP endpoint scheme '$scheme'. HTTPS (or loopback HTTP) is required."
            )
        }
        return uri.toURL()
    }

    private fun postJsonRpc(
        initialUrl: URL,
        payload: JSONObject,
        authHeader: String?,
        sessionId: String? = null
    ): Triple<Int, String?, JSONObject> {
        var currentUrl = initialUrl
        var activeAuth = authHeader
        var activeSession = sessionId
        var redirects = 0

        while (true) {
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json, text/event-stream")
                if (!activeAuth.isNullOrBlank()) {
                    val formattedAuth = if (activeAuth.startsWith("Bearer ", ignoreCase = true)) {
                        activeAuth.trim()
                    } else {
                        "Bearer ${activeAuth.trim()}"
                    }
                    setRequestProperty("Authorization", formattedAuth)
                }
                if (!activeSession.isNullOrBlank()) {
                    setRequestProperty("Mcp-Session-Id", activeSession)
                }
            }
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                val statusCode = conn.responseCode
                val returnedSessionId = conn.getHeaderField("Mcp-Session-Id")?.takeIf { it.isNotBlank() }
                    ?: activeSession

                if (statusCode in setOf(301, 302, 303, 307, 308)) {
                    if (redirects >= MAX_REDIRECTS) {
                        throw IllegalStateException("MCP HTTP redirect limit exceeded ($MAX_REDIRECTS hops).")
                    }
                    val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("MCP HTTP $statusCode redirect missing Location header.")
                    val resolved = currentUrl.toURI().resolve(location).toString()
                    val nextUrl = validateEndpointUrl(resolved)
                    if (!shouldKeepAuthHeaderOnRedirect(currentUrl, nextUrl)) {
                        activeAuth = null
                    }
                    activeSession = returnedSessionId
                    currentUrl = nextUrl
                    redirects++
                    continue
                }

                val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.let {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
                }.orEmpty()
                if (statusCode !in 200..299) {
                    throw IllegalStateException("MCP HTTP $statusCode: ${body.take(280).ifBlank { conn.responseMessage ?: "Error" }}")
                }
                return if (body.isBlank()) {
                    Triple(statusCode, returnedSessionId, JSONObject())
                } else {
                    Triple(statusCode, returnedSessionId, extractJsonRpcPayload(body))
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun initializeAndDiscoverTools(
        endpoint: String,
        authHeader: String?
    ): Result<McpDiscoveryResult> = withContext(Dispatchers.IO) {
        try {
            val startMs = System.currentTimeMillis()
            val url = validateEndpointUrl(endpoint)
            val endpointKey = normalizeEndpointKey(endpoint)

            // 1. JSON-RPC 2.0 initialize handshake
            val initPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 1)
                put("method", "initialize")
                put("params", JSONObject().apply {
                    put("protocolVersion", "2024-11-05")
                    put("capabilities", JSONObject())
                    put("clientInfo", JSONObject().apply {
                        put("name", "DEVEN-Android-Conduit")
                        put("version", "1.0.0")
                    })
                })
            }
            val (_, initSessionId, initJson) = postJsonRpc(url, initPayload, authHeader)
            var activeSessionId = initSessionId?.takeIf { it.isNotBlank() }
            if (activeSessionId != null) {
                sessionCache[endpointKey] = activeSessionId
            }
            initJson.optJSONObject("error")?.let { err ->
                throw IllegalStateException("MCP initialize error (${err.optInt("code")}): ${err.optString("message")}")
            }
            val initResult = initJson.optJSONObject("result") ?: JSONObject()
            val serverInfo = initResult.optJSONObject("serverInfo")
            val serverName = serverInfo?.optString("name")?.takeIf { it.isNotBlank() } ?: url.host
            val protocolVersion = initResult.optString("protocolVersion").ifBlank { "2024-11-05" }

            // 2. Best-effort notifications/initialized (always preserve coroutine cancellation)
            try {
                val notifyPayload = JSONObject().apply {
                    put("jsonrpc", "2.0")
                    put("method", "notifications/initialized")
                }
                val (_, notifySessionId, _) = postJsonRpc(url, notifyPayload, authHeader, activeSessionId)
                if (!notifySessionId.isNullOrBlank()) {
                    activeSessionId = notifySessionId
                    sessionCache[endpointKey] = notifySessionId
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                // Notification endpoint may legally return 204/405 on minimal MCP servers.
                Log.w("RealMcpClient", "Best-effort notifications/initialized failed for $endpoint", e)
            }

            // 3. tools/list discovery
            val listPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 2)
                put("method", "tools/list")
                put("params", JSONObject())
            }
            val (_, listSessionId, listJson) = postJsonRpc(url, listPayload, authHeader, activeSessionId)
            if (!listSessionId.isNullOrBlank()) {
                activeSessionId = listSessionId
                sessionCache[endpointKey] = listSessionId
            }
            listJson.optJSONObject("error")?.let { err ->
                throw IllegalStateException("MCP tools/list error (${err.optInt("code")}): ${err.optString("message")}")
            }
            val toolsArr = listJson.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
            val discoveredTools = buildList {
                for (i in 0 until toolsArr.length()) {
                    val tObj = toolsArr.optJSONObject(i) ?: continue
                    val name = tObj.optString("name").trim()
                    if (name.isBlank()) continue
                    val desc = tObj.optString("description").ifBlank { "Live MCP tool '$name'" }
                    val schemaObj = tObj.optJSONObject("inputSchema")
                    val props = schemaObj?.optJSONObject("properties")
                    val propKeys = props?.keys()?.asSequence()?.toList().orEmpty()
                    val schemaSummary = if (propKeys.isNotEmpty()) {
                        "{ ${propKeys.joinToString(", ") { k -> "$k: ${props?.optJSONObject(k)?.optString("type") ?: "any"}" }} }"
                    } else {
                        "{}"
                    }
                    val sampleObj = JSONObject()
                    propKeys.take(3).forEach { key ->
                        val pType = props?.optJSONObject(key)?.optString("type").orEmpty()
                        when (pType) {
                            "integer", "number" -> sampleObj.put(key, 1)
                            "boolean" -> sampleObj.put(key, true)
                            else -> sampleObj.put(key, "value")
                        }
                    }
                    add(
                        McpToolSpec(
                            name = name,
                            description = desc,
                            inputSchemaSummary = schemaSummary,
                            samplePayload = sampleObj.toString()
                        )
                    )
                }
            }
            val elapsed = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
            Result.success(
                McpDiscoveryResult(
                    serverName = serverName,
                    protocolVersion = protocolVersion,
                    tools = discoveredTools,
                    latencyMs = elapsed,
                    rawTranscript = listJson.toString(2),
                    sessionId = activeSessionId
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun callTool(
        endpoint: String,
        toolName: String,
        argumentsJson: String,
        authHeader: String?
    ): Result<McpToolCallResult> = withContext(Dispatchers.IO) {
        try {
            val startMs = System.currentTimeMillis()
            val url = validateEndpointUrl(endpoint)
            val endpointKey = normalizeEndpointKey(endpoint)
            val parsedArgs = try {
                val trimmed = argumentsJson.trim()
                if (trimmed.isBlank()) JSONObject() else JSONObject(trimmed)
            } catch (e: Exception) {
                throw IllegalArgumentException("Arguments must be valid JSON object: ${e.localizedMessage}", e)
            }

            val callPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 3)
                put("method", "tools/call")
                put("params", JSONObject().apply {
                    put("name", toolName)
                    put("arguments", parsedArgs)
                })
            }
            val existingSession = sessionCache[endpointKey]
            val (_, returnedSessionId, respJson) = postJsonRpc(url, callPayload, authHeader, existingSession)
            if (!returnedSessionId.isNullOrBlank()) {
                sessionCache[endpointKey] = returnedSessionId
            }
            respJson.optJSONObject("error")?.let { err ->
                throw IllegalStateException("MCP tools/call error (${err.optInt("code")}): ${err.optString("message")}")
            }
            val resultObj = respJson.optJSONObject("result") ?: JSONObject()
            val isToolError = resultObj.optBoolean("isError", false)
            val contentArr = resultObj.optJSONArray("content")
            val extractedText = buildString {
                if (contentArr != null && contentArr.length() > 0) {
                    for (i in 0 until contentArr.length()) {
                        val c = contentArr.optJSONObject(i) ?: continue
                        val text = c.optString("text")
                        if (text.isNotBlank()) {
                            if (isNotEmpty()) appendLine()
                            append(text)
                        }
                    }
                }
                if (isBlank()) {
                    append(resultObj.toString(2))
                }
            }
            val elapsed = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
            Result.success(
                McpToolCallResult(
                    toolName = toolName,
                    isError = isToolError,
                    outputText = extractedText,
                    rawJson = respJson.toString(2),
                    latencyMs = elapsed
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
