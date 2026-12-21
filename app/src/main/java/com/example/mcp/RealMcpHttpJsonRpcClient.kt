package com.example.mcp

import com.example.models.McpToolSpec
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

data class McpDiscoveryResult(
    val serverName: String,
    val protocolVersion: String,
    val tools: List<McpToolSpec>,
    val latencyMs: Int,
    val rawTranscript: String = ""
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

    companion object {
        fun isRemoteHttpEndpoint(endpoint: String): Boolean {
            val trimmed = endpoint.trim().lowercase()
            return trimmed.startsWith("http://") || trimmed.startsWith("https://")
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
        if (!isRemoteHttpEndpoint(endpoint)) {
            throw IllegalArgumentException("Endpoint must start with http:// or https:// for live MCP HTTP transport.")
        }
        val uri = URI(endpoint.trim())
        if (uri.host.isNullOrBlank()) {
            throw IllegalArgumentException("Invalid MCP endpoint URL: missing host.")
        }
        return uri.toURL()
    }

    private fun postJsonRpc(
        url: URL,
        payload: JSONObject,
        authHeader: String?,
        sessionId: String? = null
    ): Triple<Int, String?, JSONObject> {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
            if (!authHeader.isNullOrBlank()) {
                val formattedAuth = if (authHeader.startsWith("Bearer ", ignoreCase = true)) {
                    authHeader.trim()
                } else {
                    "Bearer ${authHeader.trim()}"
                }
                setRequestProperty("Authorization", formattedAuth)
            }
            if (!sessionId.isNullOrBlank()) {
                setRequestProperty("Mcp-Session-Id", sessionId)
            }
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val statusCode = conn.responseCode
            val returnedSessionId = conn.getHeaderField("Mcp-Session-Id") ?: sessionId
            val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
            }.orEmpty()
            if (statusCode !in 200..299) {
                throw IllegalStateException("MCP HTTP $statusCode: ${body.take(280).ifBlank { conn.responseMessage ?: "Error" }}")
            }
            if (body.isBlank()) {
                Triple(statusCode, returnedSessionId, JSONObject())
            } else {
                Triple(statusCode, returnedSessionId, extractJsonRpcPayload(body))
            }
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun initializeAndDiscoverTools(
        endpoint: String,
        authHeader: String?
    ): Result<McpDiscoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            val startMs = System.currentTimeMillis()
            val url = validateEndpointUrl(endpoint)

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
            val (_, sessionId, initJson) = postJsonRpc(url, initPayload, authHeader)
            initJson.optJSONObject("error")?.let { err ->
                throw IllegalStateException("MCP initialize error (${err.optInt("code")}): ${err.optString("message")}")
            }
            val initResult = initJson.optJSONObject("result") ?: JSONObject()
            val serverInfo = initResult.optJSONObject("serverInfo")
            val serverName = serverInfo?.optString("name")?.takeIf { it.isNotBlank() } ?: url.host
            val protocolVersion = initResult.optString("protocolVersion").ifBlank { "2024-11-05" }

            // 2. Best-effort notifications/initialized
            runCatching {
                val notifyPayload = JSONObject().apply {
                    put("jsonrpc", "2.0")
                    put("method", "notifications/initialized")
                }
                postJsonRpc(url, notifyPayload, authHeader, sessionId)
            }

            // 3. tools/list discovery
            val listPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 2)
                put("method", "tools/list")
                put("params", JSONObject())
            }
            val (_, _, listJson) = postJsonRpc(url, listPayload, authHeader, sessionId)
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
            McpDiscoveryResult(
                serverName = serverName,
                protocolVersion = protocolVersion,
                tools = discoveredTools,
                latencyMs = elapsed,
                rawTranscript = listJson.toString(2)
            )
        }
    }

    override suspend fun callTool(
        endpoint: String,
        toolName: String,
        argumentsJson: String,
        authHeader: String?
    ): Result<McpToolCallResult> = withContext(Dispatchers.IO) {
        runCatching {
            val startMs = System.currentTimeMillis()
            val url = validateEndpointUrl(endpoint)
            val parsedArgs = runCatching {
                val trimmed = argumentsJson.trim()
                if (trimmed.isBlank()) JSONObject() else JSONObject(trimmed)
            }.getOrElse {
                throw IllegalArgumentException("Arguments must be valid JSON object: ${it.localizedMessage}")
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
            val (_, _, respJson) = postJsonRpc(url, callPayload, authHeader)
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
            McpToolCallResult(
                toolName = toolName,
                isError = isToolError,
                outputText = extractedText,
                rawJson = respJson.toString(2),
                latencyMs = elapsed
            )
        }
    }
}
