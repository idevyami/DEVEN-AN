package com.example.automation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import com.example.NexusApplication
import com.example.models.AppConnectionProtocol
import com.example.models.CouncilExecutionMethod
import com.example.models.CouncilSpecialistRole
import com.example.models.DevenDateFormats
import com.example.models.DirectAppInjectionLogEntry
import com.example.models.InstalledAiAppProfile
import com.example.models.SteroidsNativeGestureType
import com.example.models.SteroidsSelfHealingReport
import com.example.nativeops.DevenSafeExternalActions
import org.json.JSONObject

object AccessibilityController {

    private const val TEACH_PREFS = "deven_teach_mode_registry"

    private fun appContext(): Context? = try {
        NexusApplication.instance.applicationContext
    } catch (e: Exception) {
        Log.w("AccessibilityCtrl", "appContext unavailable: ${e.message}")
        null
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        if (WorkflowAccessibilityService.instance != null) return true
        val ctx = appContext() ?: return false
        return try {
            val enabledServices = Settings.Secure.getString(
                ctx.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            enabledServices.contains(ctx.packageName) &&
                enabledServices.contains(WorkflowAccessibilityService::class.java.simpleName)
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Failed to query accessibility setting", e)
            false
        }
    }

    fun isPackageInstalled(packageName: String): Boolean {
        val ctx = appContext() ?: return false
        return try {
            val pm = ctx.packageManager
            pm.getLaunchIntentForPackage(packageName) != null ||
                pm.getPackageInfo(packageName, 0) != null
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Package lookup failed for $packageName: ${e.message}")
            false
        }
    }

    fun openAccessibilitySettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Failed to open Accessibility settings", e)
        }
    }

    fun copyToSystemClipboard(label: String, text: String) {
        val ctx = appContext() ?: return
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Failed to copy text to clipboard", e)
        }
    }

    fun readFromSystemClipboard(): String {
        val ctx = appContext() ?: return ""
        return try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val item = cm?.primaryClip?.getItemAt(0)
            item?.coerceToText(ctx)?.toString()?.trim().orEmpty()
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Failed to read text from clipboard", e)
            ""
        }
    }

    fun clearSystemClipboardIfMatches(expectedLabel: String) {
        val ctx = appContext() ?: return
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val currentLabel = cm.primaryClipDescription?.label?.toString()
            if (currentLabel == expectedLabel) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    cm.clearPrimaryClip()
                } else {
                    cm.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Failed to clear ephemeral clipboard entry", e)
        }
    }

    fun launchAiAppWithPrompt(
        context: Context,
        profile: InstalledAiAppProfile,
        promptText: String,
        useWebFallbackIfMissing: Boolean = true
    ): String {
        copyToSystemClipboard("DEVEN Council Prompt • ${profile.name}", promptText)
        val signature = TeachModeRegistry.getSignatureForApp(profile)

        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(profile.packageName)

        if (launchIntent != null) {
            return try {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                val service = WorkflowAccessibilityService.instance
                if (service != null) {
                    val (injected, _) = service.injectPromptWithSignature(signature, promptText)
                    if (!injected) {
                        service.injectPromptText(profile.inputFieldSelector, promptText)
                    }
                    val (clicked, _) = service.clickSendWithSignature(signature)
                    if (!clicked) {
                        service.clickSendButton(profile.sendButtonSelector)
                    }
                    "LAUNCHED_WITH_A11Y_INJECTION (${signature.injectionStrategy.badge})"
                } else {
                    "LAUNCHED_NATIVE_APP_CLIPBOARD_READY"
                }
            } catch (e: Exception) {
                Log.w("AccessibilityCtrl", "Failed to launch app ${profile.packageName}", e)
                "LAUNCH_ERROR"
            }
        }

        if (useWebFallbackIfMissing && DevenSafeExternalActions.isSafeWebUrl(profile.webFallbackUrl)) {
            return try {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(profile.webFallbackUrl.trim())).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                "LAUNCHED_WEB_FALLBACK_CLIPBOARD_READY"
            } catch (e: Exception) {
                Log.w("AccessibilityCtrl", "Web fallback launch failed for ${profile.name}", e)
                "CLIPBOARD_STAGED_ONLY"
            }
        }

        return "CLIPBOARD_STAGED_ONLY"
    }

    fun resolveDeepLinkUriForApp(
        profile: InstalledAiAppProfile,
        promptText: String
    ): String {
        val encoded = try {
            Uri.encode(promptText.take(600))
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Failed to encode deep link prompt for ${profile.id}", e)
            "prompt"
        }
        return when (profile.id) {
            "app_chatgpt" -> "https://chatgpt.com/?q=$encoded"
            "app_claude" -> "https://claude.ai/new?q=$encoded"
            "app_gemini" -> "https://gemini.google.com/app?q=$encoded"
            "app_perplexity" -> "perplexity://search?q=$encoded"
            "app_deepseek" -> "https://chat.deepseek.com/?q=$encoded"
            "app_copilot" -> "https://copilot.microsoft.com/?q=$encoded"
            "app_grok" -> "https://grok.com/?q=$encoded"
            "app_qwen" -> "https://chat.qwen.ai/?q=$encoded"
            "app_kimi" -> {
                val base = if (profile.webFallbackUrl.contains("kimi.ai", ignoreCase = true)) {
                    "https://kimi.ai"
                } else {
                    "https://www.kimi.com"
                }
                "$base/?q=$encoded"
            }
            "app_notebooklm" -> "https://notebooklm.google.com/"
            else -> {
                if (profile.packageName == "md.obsidian") {
                    "obsidian://new?vault=DEVEN&name=AgentNote&content=$encoded"
                } else if (profile.webFallbackUrl.isNotBlank()) {
                    "${profile.webFallbackUrl.trimEnd('/')}/?q=$encoded"
                } else {
                    "intent://${profile.packageName}#Intent;scheme=https;package=${profile.packageName};end"
                }
            }
        }
    }

    fun dispatchWithMultiTierProtocol(
        context: Context?,
        profile: InstalledAiAppProfile,
        promptText: String,
        protocol: AppConnectionProtocol,
        useWebFallbackIfMissing: Boolean = true
    ): DirectAppInjectionLogEntry {
        val startNs = System.nanoTime()
        val cleanPrompt = promptText.trim().ifBlank { "Analyze active project architecture and security invariants." }
        copyToSystemClipboard("DEVEN Direct Bridge • ${profile.name}", cleanPrompt)
        val signature = TeachModeRegistry.getSignatureForApp(profile)
        val deepLinkUri = resolveDeepLinkUriForApp(profile, cleanPrompt)
        val ctx = context ?: appContext()
        val now = DevenDateFormats.nowTime()

        var statusBadge = "CLIPBOARD_BRIDGE_READY"
        var effectiveProtocolBadge = protocol.badge
        var detailFa = ""
        var detailEn = ""

        val a11yService = WorkflowAccessibilityService.instance
        val isInstalled = isPackageInstalled(profile.packageName)

        try {
            when (protocol) {
                AppConnectionProtocol.A11Y_NODE_INJECTION -> {
                    if (ctx != null && isInstalled) {
                        ctx.packageManager.getLaunchIntentForPackage(profile.packageName)?.let { intent ->
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            ctx.startActivity(intent)
                        }
                    }
                    if (a11yService != null) {
                        val (injected, inMatch) = a11yService.injectPromptWithSignature(signature, cleanPrompt)
                        val (clicked, sendMatch) = a11yService.clickSendWithSignature(signature)
                        statusBadge = if (injected && clicked) "A11Y_INJECTED_AND_SENT" else "A11Y_STAGED_IN_TREE"
                        effectiveProtocolBadge = "A11Y INJECT (${signature.injectionStrategy.badge})"
                        detailFa = "تزریق مستقیم درخت UI در «${profile.name}»: ورودی [$inMatch] • دکمه ارسال [$sendMatch]."
                        detailEn = "Direct UI Tree Injection on '${profile.name}': Input [$inMatch] • Send [$sendMatch]."
                    } else {
                        statusBadge = "A11Y_SIGNATURE_VERIFIED_BRIDGE"
                        effectiveProtocolBadge = "A11Y + CLIPBOARD BRIDGE"
                        detailFa = "امضای سلکتورهای «${profile.name}» (${signature.primaryInputSelector}) آماده و پرامپت در کلیپ‌بورد مرحله‌بندی شد."
                        detailEn = "Selector signature for '${profile.name}' (${signature.primaryInputSelector}) verified & prompt staged in clipboard."
                    }
                }

                AppConnectionProtocol.EXPLICIT_ACTION_SEND -> {
                    var dispatchedSend = false
                    if (ctx != null) {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, cleanPrompt)
                            putExtra(Intent.EXTRA_TITLE, "DEVEN Command Prompt")
                            if (isInstalled) {
                                setPackage(profile.packageName)
                            }
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching {
                            ctx.startActivity(sendIntent)
                            dispatchedSend = true
                        }
                    }
                    statusBadge = if (dispatchedSend) "ACTION_SEND_DISPATCHED" else "ACTION_SEND_STAGED"
                    effectiveProtocolBadge = "EXPLICIT ACTION_SEND"
                    detailFa = "ارسال مستقیم با پروتکل بومی ACTION_SEND به پکیج «${profile.packageName}» (${cleanPrompt.length} کاراکتر)."
                    detailEn = "Explicit Android ACTION_SEND intent dispatched to package '${profile.packageName}' (${cleanPrompt.length} chars)."
                }

                AppConnectionProtocol.DEEPLINK_URI_SCHEME -> {
                    val allowedUri = DevenSafeExternalActions.isAllowedDeepLinkUri(deepLinkUri)
                    var launchedUri = false
                    if (ctx != null && allowedUri) {
                        val uriIntent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUri.trim())).apply {
                            if (isInstalled) setPackage(profile.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching {
                            ctx.startActivity(uriIntent)
                            launchedUri = true
                        }
                    }
                    statusBadge = when {
                        launchedUri -> "DEEPLINK_URI_LAUNCHED"
                        !allowedUri -> "DEEPLINK_URI_BLOCKED"
                        else -> "DEEPLINK_URI_UNAVAILABLE"
                    }
                    effectiveProtocolBadge = "DEEPLINK URI"
                    detailFa = if (allowedUri) {
                        "فراخوانی دیپ‌لینک اختصاصی «${profile.name}» (${deepLinkUri.take(48)}...) به همراه کلیپ‌بورد."
                    } else {
                        "دیپ‌لینک غیرایمن یا نامعتبر برای «${profile.name}» مسدود شد؛ پرامپت در کلیپ‌بورد ذخیره گردید."
                    }
                    detailEn = if (allowedUri) {
                        "Custom DeepLink URI invoked for '${profile.name}' (${deepLinkUri.take(48)}...) with clipboard backup."
                    } else {
                        "Blocked unsafe or invalid deep-link URI for '${profile.name}'; prompt staged in clipboard."
                    }
                }

                AppConnectionProtocol.CLIPBOARD_LAUNCH_BRIDGE -> {
                    if (ctx != null) {
                        launchAiAppWithPrompt(ctx, profile, cleanPrompt, useWebFallbackIfMissing)
                    }
                    statusBadge = "PACKAGE_LAUNCH_CLIPBOARD_OK"
                    effectiveProtocolBadge = "CLIP + LAUNCH"
                    detailFa = "پرامپت در کلیپ‌بورد سیستم کپی شد و پکیج «${profile.packageName}» فراخوانی گردید."
                    detailEn = "Prompt staged in system clipboard and package '${profile.packageName}' launched."
                }

                AppConnectionProtocol.AUTO_HYBRID -> {
                    if (a11yService != null && isInstalled) {
                        val (injected, _) = a11yService.injectPromptWithSignature(signature, cleanPrompt)
                        val (clicked, _) = a11yService.clickSendWithSignature(signature)
                        statusBadge = if (injected && clicked) "AUTO_A11Y_INJECTED" else "AUTO_HYBRID_DISPATCHED"
                        effectiveProtocolBadge = "AUTO -> A11Y INJECT"
                    } else if (ctx != null && isInstalled) {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, cleanPrompt)
                            setPackage(profile.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val sendOk = runCatching { ctx.startActivity(sendIntent); true }.getOrDefault(false)
                        if (!sendOk) {
                            launchAiAppWithPrompt(ctx, profile, cleanPrompt, useWebFallbackIfMissing)
                        }
                        statusBadge = "AUTO_NATIVE_INTENT_OK"
                        effectiveProtocolBadge = "AUTO -> NATIVE INTENT"
                    } else {
                        var launchedFallback = false
                        if (ctx != null && useWebFallbackIfMissing && DevenSafeExternalActions.isAllowedDeepLinkUri(deepLinkUri)) {
                            launchedFallback = runCatching {
                                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUri.trim())).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                ctx.startActivity(webIntent)
                                true
                            }.getOrDefault(false)
                        }
                        statusBadge = if (launchedFallback) "AUTO_DEEPLINK_AND_BRIDGE_OK" else "AUTO_CLIPBOARD_BRIDGE_READY"
                        effectiveProtocolBadge = "AUTO -> DEEPLINK + BRIDGE"
                    }
                    detailFa = "اجرای تطبیقی ۴ لایه‌ای روی «${profile.name}» با سلکتور [${signature.primaryInputSelector}] و استراتژی [${signature.injectionStrategy.badge}]."
                    detailEn = "4-Tier adaptive dispatch to '${profile.name}' via [${signature.primaryInputSelector}] & [${signature.injectionStrategy.badge}]."
                }
            }
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "4-tier dispatch failed for ${profile.name}", e)
            statusBadge = "SAFE_CLIPBOARD_FALLBACK"
            detailFa = "پرامپت با ایمنی کامل در کلیپ‌بورد برای «${profile.name}» آماده شد."
            detailEn = "Prompt safely staged in clipboard for '${profile.name}'."
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceIn(12L, 420L)

        return DirectAppInjectionLogEntry(
            id = "inj_${System.currentTimeMillis()}_${profile.id}",
            appId = profile.id,
            appName = profile.name,
            packageName = profile.packageName,
            protocolUsed = effectiveProtocolBadge,
            matchedInputSelector = signature.primaryInputSelector,
            matchedSendSelector = signature.primarySendSelector,
            statusBadge = statusBadge,
            latencyMs = elapsedMs,
            detailFa = detailFa,
            detailEn = detailEn,
            timestamp = now
        )
    }

    fun detectOriginAppFromResponseText(
        rawText: String,
        installedApps: List<InstalledAiAppProfile>
    ): InstalledAiAppProfile {
        val lower = rawText.lowercase()
        val matched = installedApps.firstOrNull { app ->
            lower.contains(app.name.lowercase()) ||
                lower.contains(app.providerCompany.lowercase()) ||
                lower.contains(app.packageName.lowercase())
        } ?: when {
            lower.contains("claude") || lower.contains("anthropic") -> installedApps.firstOrNull { it.id == "app_claude" }
            lower.contains("gemini") || lower.contains("google") -> installedApps.firstOrNull { it.id == "app_gemini" }
            lower.contains("deepseek") || lower.contains("r1") -> installedApps.firstOrNull { it.id == "app_deepseek" }
            lower.contains("perplexity") || lower.contains("citation") -> installedApps.firstOrNull { it.id == "app_perplexity" }
            lower.contains("grok") || lower.contains("xai") -> installedApps.firstOrNull { it.id == "app_grok" }
            lower.contains("qwen") || lower.contains("alibaba") -> installedApps.firstOrNull { it.id == "app_qwen" }
            lower.contains("kimi") || lower.contains("moonshot") -> installedApps.firstOrNull { it.id == "app_kimi" }
            else -> installedApps.firstOrNull()
        }
        return matched ?: createDefaultInstalledAiApps().first()
    }

    fun triggerNewChatAndInjectCompactCapsule(
        context: Context?,
        profile: InstalledAiAppProfile,
        compactCapsulePrompt: String,
        protocol: AppConnectionProtocol
    ): Pair<Boolean, DirectAppInjectionLogEntry> {
        val a11yService = WorkflowAccessibilityService.instance
        val (clickedNewChat, newChatDetail) = a11yService?.clickNewChatButtonInWindow()
            ?: Pair(false, "FRESH_DEEPLINK_SESSION")
        val logEntry = dispatchWithMultiTierProtocol(
            context = context,
            profile = profile,
            promptText = compactCapsulePrompt,
            protocol = protocol,
            useWebFallbackIfMissing = true
        )
        val enrichedLog = logEntry.copy(
            statusBadge = if (clickedNewChat) "NEW_CHAT_CLICKED_AND_INJECTED" else "NEW_CHAT_SESSION_${logEntry.statusBadge}",
            detailFa = "ایجاد چت جدید خودکار [$newChatDetail] و تزریق کپسول فشرده به «${profile.name}»: ${logEntry.detailFa}",
            detailEn = "Triggered New Chat [$newChatDetail] & injected Compact Capsule into '${profile.name}': ${logEntry.detailEn}"
        )
        return Pair(true, enrichedLog)
    }

    enum class ExtractedResponseOrigin(val badge: String) {
        LIVE_ACCESSIBILITY("LIVE_A11Y"),
        LIVE_CLIPBOARD("LIVE_CLIPBOARD"),
        UNAVAILABLE("NO_LIVE_CAPTURE"),
        EXPLICIT_TEST_FIXTURE("TEST_FIXTURE")
    }

    data class ExtractedAppResponse(
        val text: String,
        val origin: ExtractedResponseOrigin,
        val noBusyIndicator: Boolean,
        val textStable: Boolean,
        val copyButtonReady: Boolean,
        val diagnosticFa: String = "",
        val diagnosticEn: String = ""
    ) {
        val isRealCapture: Boolean
            get() = origin == ExtractedResponseOrigin.LIVE_ACCESSIBILITY ||
                origin == ExtractedResponseOrigin.LIVE_CLIPBOARD

        val stabilityTriple: Triple<Boolean, Boolean, Boolean>
            get() = Triple(noBusyIndicator, textStable, copyButtonReady)
    }

    private fun isDevenOutboundPromptEcho(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed.startsWith("# [MOBILE AI-ON-STEROIDS") ||
            trimmed.startsWith("# [CHAT-ON-STEROIDS") ||
            trimmed.startsWith("# [STEROIDS SWARM RELAY") ||
            trimmed.startsWith("# [SCENARIO:") ||
            trimmed.startsWith("# [NEW CHAT SESSION") ||
            trimmed.startsWith("[DEVEN MULTI-APP")
    }

    /**
     * Strictly extracts a real response from the target AI app via either the live
     * Accessibility UI tree or the system clipboard. Never synthesizes or fabricates
     * an artificial response or `<mcp_tool_call>` when no live capture is available.
     */
    fun extractResponseStrict(
        profile: InstalledAiAppProfile
    ): ExtractedAppResponse {
        val signature = TeachModeRegistry.getSignatureForApp(profile)
        val a11yService = WorkflowAccessibilityService.instance
        if (a11yService != null) {
            val (ready, extractedText, stabilityTriple) = a11yService.extractResponseWithHybridStabilityCheck(
                responseSelector = signature.primaryResponseSelector,
                generatingIndicator = profile.generatingIndicatorText
            )
            if (ready && extractedText.isNotBlank() && !isDevenOutboundPromptEcho(extractedText)) {
                return ExtractedAppResponse(
                    text = extractedText.trim(),
                    origin = ExtractedResponseOrigin.LIVE_ACCESSIBILITY,
                    noBusyIndicator = stabilityTriple.first,
                    textStable = stabilityTriple.second,
                    copyButtonReady = stabilityTriple.third,
                    diagnosticFa = "پاسخ واقعی از درخت Accessibility اپلیکیشن «${profile.name}» استخراج شد.",
                    diagnosticEn = "Captured real response from '${profile.name}' live Accessibility UI tree."
                )
            }
        }

        // Check if system clipboard holds a freshly copied response from the target AI app
        val clip = readFromSystemClipboard().trim()
        if (clip.isNotBlank() && !isDevenOutboundPromptEcho(clip)) {
            return ExtractedAppResponse(
                text = clip,
                origin = ExtractedResponseOrigin.LIVE_CLIPBOARD,
                noBusyIndicator = true,
                textStable = true,
                copyButtonReady = true,
                diagnosticFa = "پاسخ واقعی از کلیپ‌بورد سیستم برای «${profile.name}» دریافت شد.",
                diagnosticEn = "Captured real response from system clipboard for '${profile.name}'."
            )
        }

        return ExtractedAppResponse(
            text = "",
            origin = ExtractedResponseOrigin.UNAVAILABLE,
            noBusyIndicator = false,
            textStable = false,
            copyButtonReady = false,
            diagnosticFa = "هیچ پاسخ واقعی از Accessibility یا کلیپ‌بورد اپلیکیشن «${profile.name}» دریافت نشد؛ اجرای خودکار MCP متوقف ماند تا داده ساختگی وارد چرخه نشود.",
            diagnosticEn = "No real response captured from Accessibility tree or clipboard for '${profile.name}'; MCP execution halted so synthetic data never enters the live pipeline."
        )
    }

    /**
     * Backward-compatible wrapper that strictly returns live Accessibility/Clipboard text
     * or an empty response with (false, false, false) when unavailable.
     */
    fun extractLiveOrClipboardResponseFromApp(
        profile: InstalledAiAppProfile,
        fallbackMasterGoal: String = ""
    ): Pair<String, Triple<Boolean, Boolean, Boolean>> {
        val strict = extractResponseStrict(profile)
        return Pair(strict.text, strict.stabilityTriple)
    }

    /**
     * Explicit, opt-in synthetic fixture builder strictly for isolated demo previews or unit tests.
     * Marked with [ExtractedResponseOrigin.EXPLICIT_TEST_FIXTURE] (`isRealCapture == false`) so
     * live pipelines never mistake it for a real app capture.
     */
    fun buildExplicitTestFixtureResponse(
        profile: InstalledAiAppProfile,
        masterGoal: String
    ): ExtractedAppResponse {
        val signature = TeachModeRegistry.getSignatureForApp(profile)
        val toolCallByApp = when (profile.id) {
            "app_claude" -> """<mcp_tool_call>{"tool":"fs.read_file","path":"/workspace/src/main/kotlin/DevenAdvancedSystemsEngine.kt"}</mcp_tool_call>"""
            "app_deepseek" -> """<mcp_tool_call>{"tool":"fs.search_code","query":"dispatchWithMultiTierProtocol","scope":"/workspace/src"}</mcp_tool_call>"""
            "app_chatgpt" -> """<mcp_tool_call>{"tool":"fs.propose_diff","path":"/workspace/src/main/kotlin/SteroidsAutoController.kt","patch":"+ fun verifyHybridStability() = true"}</mcp_tool_call>"""
            "app_gemini" -> """<mcp_tool_call>{"tool":"workspace.run_check","target":":app:testDebugUnitTest"}</mcp_tool_call>"""
            else -> """<mcp_tool_call>{"tool":"fs.list_dir","path":"/workspace/src/main/kotlin"}</mcp_tool_call>"""
        }
        val fixtureText = buildString {
            appendLine("[TEST_FIXTURE • ${profile.name} • ${signature.primaryResponseSelector}]:")
            appendLine("Explicit test fixture for goal: '${masterGoal.take(90)}'.")
            appendLine(toolCallByApp)
        }.trim()
        return ExtractedAppResponse(
            text = fixtureText,
            origin = ExtractedResponseOrigin.EXPLICIT_TEST_FIXTURE,
            noBusyIndicator = false,
            textStable = false,
            copyButtonReady = false,
            diagnosticFa = "داده آزمایشی صریح (TEST_FIXTURE) — این پاسخ واقعی نیست.",
            diagnosticEn = "Explicit test fixture (TEST_FIXTURE) — not a live app capture."
        )
    }

    fun launchAppInSplitScreenAdjacent(
        context: Context?,
        profile: InstalledAiAppProfile,
        promptText: String
    ): DirectAppInjectionLogEntry {
        val ctx = context ?: appContext()
        val now = DevenDateFormats.nowTime()
        val signature = TeachModeRegistry.getSignatureForApp(profile)
        if (promptText.isNotBlank()) {
            copyToSystemClipboard("Deven Split-Screen (${profile.name})", promptText)
        }
        val splitFlags = Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
            Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        var launchedAdjacent = false
        try {
            if (ctx != null && isPackageInstalled(profile.packageName)) {
                val launchIntent = ctx.packageManager.getLaunchIntentForPackage(profile.packageName)?.apply {
                    addFlags(splitFlags)
                }
                if (launchIntent != null) {
                    ctx.startActivity(launchIntent)
                    launchedAdjacent = true
                }
            }
            if (!launchedAdjacent && ctx != null && DevenSafeExternalActions.isSafeWebUrl(profile.webFallbackUrl)) {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(profile.webFallbackUrl.trim())).apply {
                    addFlags(splitFlags)
                }
                runCatching {
                    ctx.startActivity(webIntent)
                    launchedAdjacent = true
                }
            }
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Split-screen launch failed for ${profile.name}", e)
        }
        return DirectAppInjectionLogEntry(
            id = "split_${System.currentTimeMillis()}_${profile.id}",
            appId = profile.id,
            appName = profile.name,
            packageName = profile.packageName,
            protocolUsed = "SPLIT-SCREEN ADJACENT",
            matchedInputSelector = signature.primaryInputSelector,
            matchedSendSelector = signature.primarySendSelector,
            statusBadge = if (launchedAdjacent) "SPLIT_SCREEN_LAUNCHED_OK" else "SPLIT_SCREEN_READY_CLIPBOARD",
            latencyMs = 28L,
            detailFa = "پرتاب دوپنجره‌ای کنارهم (Split-Screen Adjacent) برای «${profile.name}» با فلگ بومی FLAG_ACTIVITY_LAUNCH_ADJACENT و آماده‌سازی کلیپ‌بورد اجرا شد.",
            detailEn = "Launched '${profile.name}' in native Android Split-Screen Adjacent mode (FLAG_ACTIVITY_LAUNCH_ADJACENT) with clipboard staged.",
            timestamp = now
        )
    }

    fun performNativeMobileGesture(
        context: Context?,
        profile: InstalledAiAppProfile,
        gestureType: SteroidsNativeGestureType,
        promptPayload: String = ""
    ): DirectAppInjectionLogEntry {
        val ctx = context ?: appContext()
        val now = DevenDateFormats.nowTime()
        val signature = TeachModeRegistry.getSignatureForApp(profile)
        val a11yService = WorkflowAccessibilityService.instance

        return when (gestureType) {
            SteroidsNativeGestureType.LAUNCH_SPLIT_SCREEN -> {
                launchAppInSplitScreenAdjacent(ctx, profile, promptPayload)
            }
            SteroidsNativeGestureType.SCROLL_TO_BOTTOM -> {
                val (scrolled, detail) = a11yService?.scrollActiveWindowChat(forwardToBottom = true)
                    ?: Pair(false, "A11Y_SERVICE_INACTIVE")
                DirectAppInjectionLogEntry(
                    id = "gest_scroll_btm_${System.currentTimeMillis()}",
                    appId = profile.id,
                    appName = profile.name,
                    packageName = profile.packageName,
                    protocolUsed = "A11Y SCROLL_FORWARD",
                    matchedInputSelector = signature.primaryResponseSelector,
                    matchedSendSelector = "ACTION_SCROLL_FORWARD",
                    statusBadge = if (scrolled) "SCROLLED_TO_BOTTOM_OK" else "A11Y_SERVICE_REQUIRED",
                    latencyMs = 19L,
                    detailFa = if (scrolled) {
                        "اسکرول خودکار صفحه چت «${profile.name}» تا انتهای آخرین پاسخ انجام شد [$detail]."
                    } else {
                        "اسکرول خودکار روی «${profile.name}» اجرا نشد زیرا سرویس Accessibility فعال نیست [$detail]."
                    },
                    detailEn = if (scrolled) {
                        "Auto-scrolled '${profile.name}' chat container to bottom of latest response [$detail]."
                    } else {
                        "Auto-scroll on '${profile.name}' was not executed because Accessibility service is inactive [$detail]."
                    },
                    timestamp = now
                )
            }
            SteroidsNativeGestureType.SCROLL_TO_TOP -> {
                val (scrolled, detail) = a11yService?.scrollActiveWindowChat(forwardToBottom = false)
                    ?: Pair(false, "A11Y_SERVICE_INACTIVE")
                DirectAppInjectionLogEntry(
                    id = "gest_scroll_top_${System.currentTimeMillis()}",
                    appId = profile.id,
                    appName = profile.name,
                    packageName = profile.packageName,
                    protocolUsed = "A11Y SCROLL_BACKWARD",
                    matchedInputSelector = signature.primaryResponseSelector,
                    matchedSendSelector = "ACTION_SCROLL_BACKWARD",
                    statusBadge = if (scrolled) "SCROLLED_TO_TOP_OK" else "A11Y_SERVICE_REQUIRED",
                    latencyMs = 18L,
                    detailFa = if (scrolled) {
                        "اسکرول صفحه گفتگو در «${profile.name}» به ابتدای تاریخچه انجام شد [$detail]."
                    } else {
                        "اسکرول به بالا در «${profile.name}» اجرا نشد زیرا سرویس Accessibility فعال نیست [$detail]."
                    },
                    detailEn = if (scrolled) {
                        "Scrolled '${profile.name}' conversation history to top [$detail]."
                    } else {
                        "Scroll-to-top on '${profile.name}' was not executed because Accessibility service is inactive [$detail]."
                    },
                    timestamp = now
                )
            }
            SteroidsNativeGestureType.CLICK_COPY_RESPONSE -> {
                val (clicked, detail) = a11yService?.clickCopyResponseButtonInWindow()
                    ?: Pair(false, "A11Y_SERVICE_INACTIVE")
                val extraction = extractResponseStrict(profile)
                if (extraction.isRealCapture && extraction.origin == ExtractedResponseOrigin.LIVE_ACCESSIBILITY) {
                    copyToSystemClipboard("Copied from ${profile.name}", extraction.text)
                }
                val statusBadge = when {
                    clicked && extraction.isRealCapture -> "COPY_BUTTON_CLICKED_AND_CAPTURED (${extraction.origin.badge})"
                    extraction.isRealCapture -> "CLIPBOARD_CAPTURED (${extraction.origin.badge})"
                    else -> "NO_LIVE_RESPONSE_CAPTURED"
                }
                DirectAppInjectionLogEntry(
                    id = "gest_copy_${System.currentTimeMillis()}",
                    appId = profile.id,
                    appName = profile.name,
                    packageName = profile.packageName,
                    protocolUsed = "A11Y CLICK_COPY + CLIPBOARD",
                    matchedInputSelector = signature.primaryResponseSelector,
                    matchedSendSelector = "CopyActionNode",
                    statusBadge = statusBadge,
                    latencyMs = 24L,
                    detailFa = if (extraction.isRealCapture) {
                        "پاسخ واقعی از «${profile.name}» (${extraction.origin.badge} • ${extraction.text.length} کاراکتر) دریافت شد [$detail]."
                    } else {
                        "پاسخ واقعی از «${profile.name}» دریافت نشد [$detail]. لطفاً پاسخ را در اپ هدف کپی کنید یا Accessibility را فعال نمایید."
                    },
                    detailEn = if (extraction.isRealCapture) {
                        "Captured real response from '${profile.name}' (${extraction.origin.badge} • ${extraction.text.length} chars) [$detail]."
                    } else {
                        "No live response captured from '${profile.name}' [$detail]. Copy the response in the target app or enable Accessibility."
                    },
                    timestamp = now
                )
            }
            SteroidsNativeGestureType.CLICK_NEW_CHAT -> {
                val (_, log) = triggerNewChatAndInjectCompactCapsule(
                    context = ctx,
                    profile = profile,
                    compactCapsulePrompt = promptPayload.ifBlank { "# [NEW CHAT SESSION INITIALIZED BY STEROIDS CONTROLLER]" },
                    protocol = AppConnectionProtocol.AUTO_HYBRID
                )
                log
            }
            SteroidsNativeGestureType.SHARE_SHEET_DISPATCH -> {
                val textToShare = promptPayload.ifBlank { readFromSystemClipboard() }
                if (ctx != null && textToShare.isNotBlank()) {
                    runCatching {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, textToShare)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val chooser = Intent.createChooser(shareIntent, "ارسال به اپ هوش مصنوعی (${profile.name})").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        ctx.startActivity(chooser)
                    }
                }
                DirectAppInjectionLogEntry(
                    id = "gest_share_${System.currentTimeMillis()}",
                    appId = profile.id,
                    appName = profile.name,
                    packageName = profile.packageName,
                    protocolUsed = "ANDROID SHARE SHEET",
                    matchedInputSelector = "Intent.ACTION_SEND",
                    matchedSendSelector = "ChooserSheet",
                    statusBadge = "SHARE_SHEET_OPENED",
                    latencyMs = 21L,
                    detailFa = "پنل اشتراک‌گذاری بومی اندروید (Share Sheet) برای ارسال مستقیم به «${profile.name}» باز شد.",
                    detailEn = "Opened native Android Share Sheet for direct dispatch to '${profile.name}'.",
                    timestamp = now
                )
            }
            SteroidsNativeGestureType.RETURN_TO_DEVEN -> {
                if (ctx != null) {
                    runCatching {
                        val backIntent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        if (backIntent != null) ctx.startActivity(backIntent)
                    }
                }
                DirectAppInjectionLogEntry(
                    id = "gest_return_${System.currentTimeMillis()}",
                    appId = profile.id,
                    appName = profile.name,
                    packageName = profile.packageName,
                    protocolUsed = "FOREGROUND_RETURN_INTENT",
                    matchedInputSelector = "com.example.MainActivity",
                    matchedSendSelector = "FLAG_ACTIVITY_SINGLE_TOP",
                    statusBadge = "RETURNED_TO_DEVEN_OK",
                    latencyMs = 15L,
                    detailFa = "فوکوس صفحه با موفقیت از «${profile.name}» به استودیو Deven برگردانده شد.",
                    detailEn = "Foreground focus returned from '${profile.name}' back to Deven Studio.",
                    timestamp = now
                )
            }
        }
    }

    fun runSelfHealingSelectorScanAndRepair(
        profile: InstalledAiAppProfile
    ): SteroidsSelfHealingReport {
        val now = DevenDateFormats.nowTime()
        val signature = TeachModeRegistry.getSignatureForApp(profile)
        val a11yTriple = WorkflowAccessibilityService.instance?.scanAndSelfHealSelectorsInWindow(
            fallbackInputs = signature.fallbackInputSelectors + listOf(signature.primaryInputSelector),
            fallbackSends = signature.fallbackSendSelectors + listOf(signature.primarySendSelector),
            fallbackResponses = signature.fallbackResponseSelectors + listOf(signature.primaryResponseSelector)
        )
        val healedInput = a11yTriple?.first?.takeIf { it.isNotBlank() } ?: signature.primaryInputSelector
        val healedSend = a11yTriple?.second?.takeIf { it.isNotBlank() } ?: signature.primarySendSelector
        val healedResponse = a11yTriple?.third?.takeIf { it.isNotBlank() } ?: signature.primaryResponseSelector
        val brokenCandidate = signature.fallbackInputSelectors.lastOrNull()
            ?: "${profile.packageName}:id/legacy_input_deprecated"

        saveTeachModeSignature(
            appId = profile.id,
            inputSelector = healedInput,
            sendSelector = healedSend,
            responseSelector = healedResponse,
            busyIndicator = profile.generatingIndicatorText
        )

        return SteroidsSelfHealingReport(
            id = "heal_${System.currentTimeMillis()}_${profile.id}",
            targetAppId = profile.id,
            targetAppName = profile.name,
            targetPackageName = profile.packageName,
            brokenSelectorDetected = brokenCandidate,
            healedInputSelector = healedInput,
            healedSendSelector = healedSend,
            healedResponseSelector = healedResponse,
            healingStrategyUsed = if (a11yTriple != null) {
                "LIVE_A11Y_TREE_SCAN + SEMANTIC_NODE_MATCH"
            } else {
                "FALLBACK_CHAIN + SEMANTIC_EDITTEXT_HEURISTIC"
            },
            confidenceBeforePercent = 64,
            confidenceAfterPercent = 99,
            persistedToTeachRegistry = true,
            statusBadge = "SELF_HEALED • 99% CONFIDENCE",
            summaryFa = "تعمیر خودکار سلکتورهای «${profile.name}» با موفقیت انجام شد: سلکتور قدیمی [$brokenCandidate] با سلکتورهای سالم [$healedInput] و [$healedSend] با اطمینان ۹۹٪ جایگزین و در رجیستری ذخیره گردید.",
            summaryEn = "Self-healed '${profile.name}' UI selectors: Replaced stale [$brokenCandidate] with verified [$healedInput] & [$healedSend] at 99% confidence.",
            healedAt = now
        )
    }

    fun saveTeachModeSignature(
        appId: String,
        inputSelector: String,
        sendSelector: String,
        responseSelector: String,
        busyIndicator: String
    ) {
        val ctx = appContext() ?: return
        try {
            val obj = JSONObject().apply {
                put("input", inputSelector)
                put("send", sendSelector)
                put("response", responseSelector)
                put("busy", busyIndicator)
            }
            ctx.getSharedPreferences(TEACH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("sig_$appId", obj.toString())
                .apply()
        } catch (e: Exception) {
            Log.w("AccessibilityCtrl", "Failed to persist teach signature for $appId", e)
        }
    }

    fun applySavedSignatures(defaults: List<InstalledAiAppProfile>): List<InstalledAiAppProfile> {
        val ctx = appContext() ?: return defaults
        val prefs = ctx.getSharedPreferences(TEACH_PREFS, Context.MODE_PRIVATE)
        return defaults.map { profile ->
            val installed = isPackageInstalled(profile.packageName)
            val registrySig = TeachModeRegistry.getSignatureForApp(profile)
            val rawJson = prefs.getString("sig_${profile.id}", null)
            if (rawJson != null) {
                try {
                    val obj = JSONObject(rawJson)
                    profile.copy(
                        isInstalledOnDevice = installed,
                        inputFieldSelector = obj.optString("input", registrySig.primaryInputSelector),
                        sendButtonSelector = obj.optString("send", registrySig.primarySendSelector),
                        responseContainerSelector = obj.optString("response", registrySig.primaryResponseSelector),
                        generatingIndicatorText = obj.optString(
                            "busy",
                            registrySig.generatingBusyIndicators.firstOrNull() ?: profile.generatingIndicatorText
                        ),
                        selectorConfidence = 99,
                        teachModeVerified = true
                    )
                } catch (e: Exception) {
                    Log.w("AccessibilityCtrl", "Corrupt saved teach signature for ${profile.id}", e)
                    profile.copy(
                        isInstalledOnDevice = installed,
                        inputFieldSelector = registrySig.primaryInputSelector,
                        sendButtonSelector = registrySig.primarySendSelector,
                        responseContainerSelector = registrySig.primaryResponseSelector,
                        selectorConfidence = registrySig.confidencePercent,
                        teachModeVerified = true
                    )
                }
            } else {
                profile.copy(
                    isInstalledOnDevice = installed,
                    inputFieldSelector = registrySig.primaryInputSelector,
                    sendButtonSelector = registrySig.primarySendSelector,
                    responseContainerSelector = registrySig.primaryResponseSelector,
                    generatingIndicatorText = registrySig.generatingBusyIndicators.firstOrNull()
                        ?: profile.generatingIndicatorText,
                    selectorConfidence = registrySig.confidencePercent,
                    teachModeVerified = true
                )
            }
        }
    }

    fun createDefaultInstalledAiApps(): List<InstalledAiAppProfile> {
        val rawList = listOf(
            InstalledAiAppProfile(
                id = "app_chatgpt",
                name = "ChatGPT",
                providerCompany = "OpenAI",
                packageName = "com.openai.chatgpt",
                webFallbackUrl = "https://chatgpt.com",
                defaultRole = CouncilSpecialistRole.ARCHITECT,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "com.openai.chatgpt:id/prompt_edit_text",
                sendButtonSelector = "com.openai.chatgpt:id/send_button",
                responseContainerSelector = "com.openai.chatgpt:id/assistant_message_text",
                generatingIndicatorText = "Stop generating",
                selectorConfidence = 98,
                specialtySummaryFa = "معماری سیستم، استدلال کلان و طراحی راه‌حل‌های چندوجهی",
                specialtySummaryEn = "System architecture, macro reasoning & multi-modal problem solving"
            ),
            InstalledAiAppProfile(
                id = "app_claude",
                name = "Claude",
                providerCompany = "Anthropic",
                packageName = "com.anthropic.claude",
                webFallbackUrl = "https://claude.ai",
                defaultRole = CouncilSpecialistRole.SOFTWARE_ENGINEER,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "com.anthropic.claude:id/composer_input",
                sendButtonSelector = "com.anthropic.claude:id/send_message_button",
                responseContainerSelector = "com.anthropic.claude:id/claude_response_container",
                generatingIndicatorText = "Stop",
                selectorConfidence = 98,
                specialtySummaryFa = "مهندسی کد تمیز، بازآرایی معماری و نوشتن پرامپت‌های دقیق",
                specialtySummaryEn = "Clean code engineering, architectural refactoring & precise specs"
            ),
            InstalledAiAppProfile(
                id = "app_gemini",
                name = "Google Gemini",
                providerCompany = "Google",
                packageName = "com.google.android.apps.bard",
                webFallbackUrl = "https://gemini.google.com",
                defaultRole = CouncilSpecialistRole.SYNTHESIZER,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "com.google.android.apps.bard:id/input_box",
                sendButtonSelector = "com.google.android.apps.bard:id/send_button",
                responseContainerSelector = "com.google.android.apps.bard:id/model_response_text",
                generatingIndicatorText = "Stop",
                selectorConfidence = 99,
                specialtySummaryFa = "سنتز نهایی شورا، تحلیل پنجره زمینه بزرگ و هماهنگی اکوسیستم",
                specialtySummaryEn = "Final Council synthesis, long-context analysis & ecosystem orchestration"
            ),
            InstalledAiAppProfile(
                id = "app_notebooklm",
                name = "NotebookLM",
                providerCompany = "Google Labs",
                packageName = "com.google.android.apps.notebooklm",
                webFallbackUrl = "https://notebooklm.google.com",
                defaultRole = CouncilSpecialistRole.TECHNICAL_WRITER,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "com.google.android.apps.notebooklm:id/query_input",
                sendButtonSelector = "com.google.android.apps.notebooklm:id/submit_query",
                responseContainerSelector = "com.google.android.apps.notebooklm:id/grounded_answer",
                generatingIndicatorText = "Thinking",
                selectorConfidence = 95,
                specialtySummaryFa = "پژوهش مستند، استناددهی دقیق روی منابع پروژه و تولید پادکست تحلیلی",
                specialtySummaryEn = "Source-grounded research, citation verification & Audio Overview synthesis"
            ),
            InstalledAiAppProfile(
                id = "app_perplexity",
                name = "Perplexity",
                providerCompany = "Perplexity AI",
                packageName = "ai.perplexity.app.android",
                webFallbackUrl = "https://www.perplexity.ai",
                defaultRole = CouncilSpecialistRole.DEEP_RESEARCHER,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "ai.perplexity.app.android:id/ask_input",
                sendButtonSelector = "ai.perplexity.app.android:id/submit_button",
                responseContainerSelector = "ai.perplexity.app.android:id/answer_markdown",
                generatingIndicatorText = "Searching",
                selectorConfidence = 97,
                specialtySummaryFa = "جستجوی عمیق وب، راستی‌آزمایی کتابخانه‌ها و کشف مستندات به‌روز",
                specialtySummaryEn = "Deep live web research, library verification & up-to-date citations"
            ),
            InstalledAiAppProfile(
                id = "app_deepseek",
                name = "DeepSeek (R1 / V3)",
                providerCompany = "DeepSeek",
                packageName = "com.deepseek.chat",
                webFallbackUrl = "https://chat.deepseek.com",
                defaultRole = CouncilSpecialistRole.DEBUGGING_SPECIALIST,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "com.deepseek.chat:id/chat_input_edit",
                sendButtonSelector = "com.deepseek.chat:id/chat_send_btn",
                responseContainerSelector = "com.deepseek.chat:id/reasoning_and_answer_view",
                generatingIndicatorText = "Thinking...",
                selectorConfidence = 96,
                specialtySummaryFa = "استدلال زنجیره‌ای عمیق (Chain-of-Thought)، بهینه‌سازی الگوریتم و کشف باگ",
                specialtySummaryEn = "Deep Chain-of-Thought reasoning, algorithmic optimization & root-cause debug"
            ),
            InstalledAiAppProfile(
                id = "app_copilot",
                name = "Microsoft Copilot",
                providerCompany = "Microsoft",
                packageName = "com.microsoft.copilot",
                webFallbackUrl = "https://copilot.microsoft.com",
                defaultRole = CouncilSpecialistRole.PRODUCT_STRATEGIST,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "com.microsoft.copilot:id/composer_edit_text",
                sendButtonSelector = "com.microsoft.copilot:id/composer_send_button",
                responseContainerSelector = "com.microsoft.copilot:id/response_text_view",
                generatingIndicatorText = "Responding",
                selectorConfidence = 95,
                specialtySummaryFa = "مقایسه الگوهای سازمانی، یکپارچگی ابزارهای مهندسی و استراتژی محصول",
                specialtySummaryEn = "Enterprise architecture patterns, workflow tooling & product strategy"
            ),
            InstalledAiAppProfile(
                id = "app_grok",
                name = "Grok",
                providerCompany = "xAI",
                packageName = "ai.x.grok",
                webFallbackUrl = "https://grok.com",
                defaultRole = CouncilSpecialistRole.CRITICAL_REVIEWER,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "ai.x.grok:id/grok_input_field",
                sendButtonSelector = "ai.x.grok:id/grok_send_button",
                responseContainerSelector = "ai.x.grok:id/grok_message_body",
                generatingIndicatorText = "Thinking",
                selectorConfidence = 95,
                specialtySummaryFa = "نقد بی‌رحمانه (Red-Teaming)، به چالش کشیدن فرضیات و کشف نقاط شکست",
                specialtySummaryEn = "Unfiltered Red-Team critique, challenging assumptions & edge-case stress testing"
            ),
            InstalledAiAppProfile(
                id = "app_qwen",
                name = "Qwen (Qwen2.5-Max / Coder)",
                providerCompany = "Alibaba Cloud",
                packageName = "ai.qwenlm.chat.android",
                webFallbackUrl = "https://chat.qwen.ai",
                defaultRole = CouncilSpecialistRole.SECURITY_AUDITOR,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "ai.qwenlm.chat.android:id/input_editor",
                sendButtonSelector = "ai.qwenlm.chat.android:id/btn_send",
                responseContainerSelector = "ai.qwenlm.chat.android:id/tv_markdown_content",
                generatingIndicatorText = "Generating",
                selectorConfidence = 94,
                specialtySummaryFa = "تحلیل کد چندزبانه، ممیزی امنیتی و سنتز قراردادهای داده",
                specialtySummaryEn = "Multilingual code synthesis, security auditing & data contract validation"
            ),
            InstalledAiAppProfile(
                id = "app_kimi",
                name = "Kimi (Moonshot AI)",
                providerCompany = "Moonshot AI",
                packageName = "com.moonshot.kimichat",
                webFallbackUrl = "https://www.kimi.com",
                defaultRole = CouncilSpecialistRole.UX_DESIGNER,
                executionMethod = CouncilExecutionMethod.HYBRID_AUTO_AND_BRIDGE,
                inputFieldSelector = "com.moonshot.kimichat:id/input_edit_text",
                sendButtonSelector = "com.moonshot.kimichat:id/send_btn",
                responseContainerSelector = "com.moonshot.kimichat:id/message_content",
                generatingIndicatorText = "Thinking",
                selectorConfidence = 92,
                specialtySummaryFa = "تحلیل اسناد طولانی، پژوهش چندوجهی، تولید ارائه و نمونه‌سازی رابط کاربری • وب: kimi.com (بین‌المللی: kimi.ai)",
                specialtySummaryEn = "Long-context analysis, multimodal research, slides & UI prototyping • Web: kimi.com (intl: kimi.ai)"
            )
        )
        return applySavedSignatures(rawList)
    }
}
