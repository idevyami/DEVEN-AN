package com.example.mcp

import android.util.Log
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import kotlinx.coroutines.CancellationException

data class UnifiedMcpExecutionResult<T>(
    val isSuccess: Boolean,
    val data: T? = null,
    val errorMessage: String? = null,
    val latencyMs: Long = 0L,
    val endpoint: String = ""
)

/**
 * Shared MCP execution facade unifying HTTPS/loopback endpoint validation,
 * permission enforcement, coroutine cancellation safety, latency timing,
 * failure logging, and correlated event emission across Council, Forge,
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
        source: String = "UnifiedMcpGateway",
        correlationId: String? = null,
        taskId: String? = null,
        agentId: String? = null
    ): UnifiedMcpExecutionResult<McpDiscoveryResult> {
        val cleanEndpoint = endpoint.trim()
        if (!permissionGranted) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "MCP discovery blocked: permission denied for '$cleanEndpoint'.",
                messageFa = "کشف ابزار MCP متوقف شد: مجوز دسترسی برای «$cleanEndpoint» صادر نشده است.",
                correlationId = correlationId,
                taskId = taskId,
                agentId = agentId
            )
        }
        if (!RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint(cleanEndpoint)) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "Invalid MCP endpoint: HTTPS required (HTTP allowed only for localhost loopback).",
                messageFa = "آدرس MCP نامعتبر یا ناامن است: استفاده از HTTPS الزامی است (HTTP فقط برای localhost مجاز است).",
                correlationId = correlationId,
                taskId = taskId,
                agentId = agentId
            )
        }
        val startMs = System.currentTimeMillis()
        val result = try {
            transportClient.initializeAndDiscoverTools(cleanEndpoint, authHeader)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)

        return result.fold(
            onSuccess = { discovery ->
                DevenSystemEventBus.emit(
                    type = DevenSystemEventType.MCP_TOOL_INVOKED,
                    source = source,
                    projectId = projectId,
                    messageFa = "کشف ${discovery.tools.size} ابزار از سرور MCP انجام شد (${elapsed}ms).",
                    messageEn = "Discovered ${discovery.tools.size} MCP tools in ${elapsed}ms.",
                    correlationId = correlationId,
                    taskId = taskId,
                    agentId = agentId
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
                    messageFa = "خطا در کشف ابزارهای سرور MCP: ${err.localizedMessage ?: "ارتباط برقرار نشد"}",
                    correlationId = correlationId,
                    taskId = taskId,
                    agentId = agentId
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
        source: String = "UnifiedMcpGateway",
        correlationId: String? = null,
        taskId: String? = null,
        agentId: String? = null
    ): UnifiedMcpExecutionResult<McpToolCallResult> {
        val cleanEndpoint = endpoint.trim()
        val cleanTool = toolName.trim()
        if (!permissionGranted) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "MCP tool '$cleanTool' blocked: permission denied.",
                messageFa = "اجرای ابزار «$cleanTool» مسدود شد: مجوز دسترسی وجود ندارد.",
                correlationId = correlationId,
                taskId = taskId,
                agentId = agentId
            )
        }
        if (cleanTool.isEmpty()) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "MCP tool name cannot be empty.",
                messageFa = "نام ابزار MCP نمی‌تواند خالی باشد.",
                correlationId = correlationId,
                taskId = taskId,
                agentId = agentId
            )
        }
        if (!RealMcpHttpJsonRpcClient.isRemoteHttpEndpoint(cleanEndpoint)) {
            return failAndEmit(
                endpoint = cleanEndpoint,
                projectId = projectId,
                source = source,
                messageEn = "Invalid MCP endpoint: HTTPS required (HTTP allowed only for localhost loopback).",
                messageFa = "آدرس MCP نامعتبر یا ناامن است: استفاده از HTTPS الزامی است (HTTP فقط برای localhost مجاز است).",
                correlationId = correlationId,
                taskId = taskId,
                agentId = agentId
            )
        }
        val startMs = System.currentTimeMillis()
        val result = try {
            transportClient.callTool(cleanEndpoint, cleanTool, argumentsJson, authHeader)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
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
                    messageEn = "MCP tool '$cleanTool' completed in ${elapsed}ms (${if (callResult.isError) "tool error" else "ok"}).",
                    correlationId = correlationId,
                    taskId = taskId,
                    agentId = agentId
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
                    messageFa = "خطا در اجرای ابزار «$cleanTool»: ${err.localizedMessage ?: "ارتباط ناموفق"}",
                    correlationId = correlationId,
                    taskId = taskId,
                    agentId = agentId
                ).copy(latencyMs = elapsed)
            }
        )
    }

    private fun <T> failAndEmit(
        endpoint: String,
        projectId: String?,
        source: String,
        messageEn: String,
        messageFa: String,
        correlationId: String? = null,
        taskId: String? = null,
        agentId: String? = null
    ): UnifiedMcpExecutionResult<T> {
        DevenSystemEventBus.emit(
            type = DevenSystemEventType.MCP_FAILED,
            severity = DevenEventSeverity.ERROR,
            source = source,
            projectId = projectId,
            messageFa = messageFa,
            messageEn = messageEn,
            correlationId = correlationId,
            taskId = taskId,
            agentId = agentId
        )
        return UnifiedMcpExecutionResult(
            isSuccess = false,
            errorMessage = messageEn,
            endpoint = endpoint
        )
    }
}
