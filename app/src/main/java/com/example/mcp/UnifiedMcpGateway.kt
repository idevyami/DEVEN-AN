package com.example.mcp

import android.util.Log
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType

data class UnifiedMcpExecutionResult<T>(
    val isSuccess: Boolean,
    val data: T? = null,
    val errorMessage: String? = null,
    val latencyMs: Long = 0L,
    val endpoint: String = ""
)

/**
 * Shared MCP execution facade unifying endpoint validation, permission enforcement,
 * latency timing, failure logging, and typed event emission across Council, Forge,
 * Workflows, and Projects.
 */
class UnifiedMcpGateway(
    private val transportClient: McpTransportClient = RealMcpHttpJsonRpcClient()
) {
    companion object {
        private const val TAG = "UnifiedMcpGateway"

        fun isRemoteHttpEndpoint(endpoint: String): Boolean {
            return RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint(endpoint)
        }
    }

    suspend fun discoverTools(
        endpoint: String,
        authHeader: String? = null,
        projectId: String? = null,
        permissionGranted: Boolean = true,
        source: String = "UnifiedMcpGateway"
    ): UnifiedMcpExecutionResult<McpDiscoveryResult> {
        val cleanEndpoint = endpoint.trim()
        if (!permissionGranted) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "MCP discovery blocked: permission denied for '$cleanEndpoint'.",
                messageFa = "کشف ابزار MCP متوقف شد: مجوز دسترسی برای «$cleanEndpoint» صادر نشده است."
            )
        }
        if (!RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint(cleanEndpoint)) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "Invalid MCP endpoint: HTTP/HTTPS URL required.",
                messageFa = "آدرس MCP نامعتبر است: باید با http:// یا https:// شروع شود."
            )
        }
        val startMs = System.currentTimeMillis()
        val result = runCatching {
            transportClient.initializeAndDiscoverTools(cleanEndpoint, authHeader)
        }.getOrElse { Result.failure(it) }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)

        return result.fold(
            onSuccess = { discovery ->
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.MCP_TOOL_INVOKED,
                    source = source,
                    projectId = projectId,
                    messageFa = "کشف ${discovery.tools.size} ابزار از سرور MCP انجام شد (${elapsed}ms).",
                    messageEn = "Discovered ${discovery.tools.size} MCP tools in ${elapsed}ms."
                )
                UnifiedMcpExecutionResult(
                    isSuccess = true,
                    data = discovery,
                    latencyMs = elapsed,
                    endpoint = cleanEndpoint
                )
            },
            onFailure = { err ->
                Log.w(TAG, "MCP tool discovery failed for $cleanEndpoint", err)
                failAndEmit<McpDiscoveryResult>(
                    endpoint = cleanEndpoint,
                    projectId = projectId,
                    source = source,
                    messageEn = err.localizedMessage ?: "MCP discovery request failed.",
                    messageFa = "خطا در کشف ابزارهای سرور MCP: ${err.localizedMessage ?: "ارتباط برقرار نشد"}"
                ).copy(latencyMs = elapsed)
            }
        )
    }

    suspend fun invokeTool(
        endpoint: String,
        toolName: String,
        argumentsJson: String,
        authHeader: String? = null,
        projectId: String? = null,
        permissionGranted: Boolean = true,
        source: String = "UnifiedMcpGateway"
    ): UnifiedMcpExecutionResult<McpToolCallResult> {
        val cleanEndpoint = endpoint.trim()
        val cleanTool = toolName.trim()
        if (!permissionGranted) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "MCP tool '$cleanTool' blocked: permission denied.",
                messageFa = "اجرای ابزار «$cleanTool» مسدود شد: مجوز دسترسی وجود ندارد."
            )
        }
        if (cleanTool.isEmpty()) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "MCP tool name cannot be empty.",
                messageFa = "نام ابزار MCP نمی‌تواند خالی باشد."
            )
        }
        if (!RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint(cleanEndpoint)) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "Invalid MCP endpoint: HTTP/HTTPS URL required.",
                messageFa = "آدرس MCP نامعتبر است: باید با http:// یا https:// شروع شود."
            )
        }
        val startMs = System.currentTimeMillis()
        val result = runCatching {
            transportClient.callTool(cleanEndpoint, cleanTool, argumentsJson, authHeader)
        }.getOrElse { Result.failure(it) }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)

        return result.fold(
            onSuccess = { callResult ->
                val severity = if (callResult.isError) DevenEventSeverity.WARNING else DevenEventSeverity.INFO
                val type = if (callResult.isError) DevenSystemEventType.MCP_FAILED else DevenSystemEventType.MCP_TOOL_INVOKED
                DevenSystemEventBus.emit(
                    type = type,
                    severity = severity,
                    source = source,
                    projectId = projectId,
                    messageFa = "ابزار MCP «$cleanTool» در ${elapsed}ms اجرا شد (${if (callResult.isError) "خطای ابزار" else "موفق"}).",
                    messageEn = "MCP tool '$cleanTool' completed in ${elapsed}ms (${if (callResult.isError) "tool error" else "ok"})."
                )
                UnifiedMcpExecutionResult(
                    isSuccess = !callResult.isError,
                    data = callResult,
                    errorMessage = if (callResult.isError) callResult.outputText else null,
                    latencyMs = elapsed,
                    endpoint = cleanEndpoint
                )
            },
            onFailure = { err ->
                Log.w(TAG, "MCP tool call failed for $cleanTool @ $cleanEndpoint", err)
                failAndEmit<McpToolCallResult>(
                    endpoint = cleanEndpoint,
                    projectId = projectId,
                    source = source,
                    messageEn = err.localizedMessage ?: "MCP tool call failed.",
                    messageFa = "خطا در اجرای ابزار «$cleanTool»: ${err.localizedMessage ?: "ارتباط ناموفق"}"
                ).copy(latencyMs = elapsed)
            }
        )
    }

    private fun <T> failAndEmit(
        endpoint: String,
        projectId: String?,
        source: String,
        messageEn: String,
        messageFa: String
    ): UnifiedMcpExecutionResult<T> {
        DevenSystemEventBus.emit(
            type = DevenSystemEventType.MCP_FAILED,
            severity = DevenEventSeverity.ERROR,
            source = source,
            projectId = projectId,
            messageFa = messageFa,
            messageEn = messageEn
        )
        return UnifiedMcpExecutionResult(
            isSuccess = false,
            errorMessage = messageEn,
            endpoint = endpoint
        )
    }
}
