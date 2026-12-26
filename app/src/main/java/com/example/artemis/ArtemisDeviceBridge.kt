package com.example.artemis

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import com.example.NexusApplication
import com.example.automation.AccessibilityController
import com.example.automation.WorkflowAccessibilityService
import com.example.models.AppConnectionProtocol
import com.example.models.DirectAppInjectionLogEntry
import com.example.models.InstalledAiAppProfile
import kotlinx.coroutines.delay
import java.util.Locale

data class ArtemisActionExecutionResult(
    val succeeded: Boolean,
    val detailFa: String,
    val detailEn: String,
    val targetLabel: String = "",
    val extractedText: String = ""
)

interface ArtemisDeviceController {
    fun isAccessibilityConnected(): Boolean
    fun supportsVisualScreenshot(): Boolean
    suspend fun observeCurrentScreen(includeScreenshot: Boolean = true): ArtemisScreenObservation
    suspend fun executeAction(
        plan: ArtemisActionPlan,
        lastObservation: ArtemisScreenObservation
    ): ArtemisActionExecutionResult
}

/**
 * Real Android OS sensor & actuator bridge for Artemis, backed by the existing
 * WorkflowAccessibilityService + standard Android Intents (zero extra prohibited permissions).
 */
class AndroidArtemisDeviceBridge(
    private val contextProvider: () -> Context? = {
        runCatching { NexusApplication.instance.applicationContext }.getOrNull()
    }
) : ArtemisDeviceController {

    private val friendlyAppPackages = mapOf(
        "chatgpt" to "com.openai.chatgpt",
        "openai" to "com.openai.chatgpt",
        "claude" to "com.anthropic.claude",
        "anthropic" to "com.anthropic.claude",
        "gemini" to "com.google.android.apps.bard",
        "bard" to "com.google.android.apps.bard",
        "notebooklm" to "com.google.android.apps.notebooklm",
        "perplexity" to "ai.perplexity.app.android",
        "deepseek" to "com.deepseek.chat",
        "copilot" to "com.microsoft.copilot",
        "grok" to "ai.x.grok",
        "qwen" to "ai.qwenlm.chat.android",
        "kimi" to "com.moonshot.kimichat",
        "moonshot" to "com.moonshot.kimichat",
        "obsidian" to "md.obsidian"
    )

    override fun isAccessibilityConnected(): Boolean {
        return AccessibilityController.isAccessibilityServiceEnabled()
    }

    override fun supportsVisualScreenshot(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    }

    override suspend fun observeCurrentScreen(includeScreenshot: Boolean): ArtemisScreenObservation {
        val service = WorkflowAccessibilityService.instance
            ?: return ArtemisScreenObservation(
                packageName = "",
                elements = emptyList(),
                visibleTextSummary = "",
                screenshotBitmap = null,
                hasVisualScreenshot = false
            )

        val baseObs = service.captureArtemisScreenObservation()
        val screenshot = if (includeScreenshot && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            service.captureArtemisScreenshotBitmap(maxDimPx = 1024)
        } else {
            null
        }
        return baseObs.copy(
            screenshotBitmap = screenshot,
            hasVisualScreenshot = screenshot != null
        )
    }

    override suspend fun executeAction(
        plan: ArtemisActionPlan,
        lastObservation: ArtemisScreenObservation
    ): ArtemisActionExecutionResult {
        val ctx = contextProvider()
        val service = WorkflowAccessibilityService.instance

        return when (plan.actionType) {
            ArtemisActionType.LAUNCH_APP -> executeLaunchApp(ctx, plan.targetPackageOrApp)

            ArtemisActionType.CLICK_NODE -> {
                val targetId = plan.targetElementId
                val element = targetId?.let { id -> lastObservation.elements.firstOrNull { it.elementId == id } }
                if (service == null) {
                    noServiceResult("CLICK_NODE")
                } else {
                    val (ok, detail) = if (targetId != null) {
                        service.clickArtemisElement(targetId)
                    } else if (plan.xNormalized != null && plan.yNormalized != null) {
                        val px = (plan.xNormalized * lastObservation.screenWidthPx).coerceIn(1f, lastObservation.screenWidthPx.toFloat())
                        val py = (plan.yNormalized * lastObservation.screenHeightPx).coerceIn(1f, lastObservation.screenHeightPx.toFloat())
                        service.dispatchTapGesture(px, py)
                    } else {
                        Pair(false, "Missing targetElementId and coordinates")
                    }
                    ArtemisActionExecutionResult(
                        succeeded = ok,
                        detailFa = if (ok) "کلیک موفق روی «${element?.displayLabel ?: "#$targetId"}» [$detail]." else "کلیک روی المان انجام نشد [$detail].",
                        detailEn = if (ok) "Clicked '${element?.displayLabel ?: "#$targetId"}' [$detail]." else "Failed to click element [$detail].",
                        targetLabel = element?.displayLabel ?: "#${targetId ?: "?"}"
                    )
                }
            }

            ArtemisActionType.TAP_COORDINATES -> {
                if (service == null) {
                    noServiceResult("TAP_COORDINATES")
                } else {
                    val xNorm = (plan.xNormalized ?: 0.5f).coerceIn(0.01f, 0.99f)
                    val yNorm = (plan.yNormalized ?: 0.5f).coerceIn(0.01f, 0.99f)
                    val px = xNorm * lastObservation.screenWidthPx
                    val py = yNorm * lastObservation.screenHeightPx
                    val (ok, detail) = service.dispatchTapGesture(px, py)
                    ArtemisActionExecutionResult(
                        succeeded = ok,
                        detailFa = if (ok) "لمس مختصات (${px.toInt()}, ${py.toInt()}) با موفقیت اجرا شد." else "لمس مختصات ناموفق بود [$detail].",
                        detailEn = if (ok) "Tapped coordinates (${px.toInt()}, ${py.toInt()}) successfully." else "Coordinate tap failed [$detail].",
                        targetLabel = "(${(xNorm * 100).toInt()}%, ${(yNorm * 100).toInt()}%)"
                    )
                }
            }

            ArtemisActionType.LONG_PRESS -> {
                if (service == null) {
                    noServiceResult("LONG_PRESS")
                } else {
                    val element = plan.targetElementId?.let { id ->
                        lastObservation.elements.firstOrNull { it.elementId == id }
                    }
                    val (ok, detail) = when {
                        plan.targetElementId != null -> service.longPressArtemisElement(plan.targetElementId)
                        plan.xNormalized != null && plan.yNormalized != null -> service.dispatchLongPressGesture(
                            plan.xNormalized * lastObservation.screenWidthPx,
                            plan.yNormalized * lastObservation.screenHeightPx
                        )
                        else -> Pair(false, "No target for long press")
                    }
                    ArtemisActionExecutionResult(
                        succeeded = ok,
                        detailFa = if (ok) "لمس طولانی روی «${element?.displayLabel ?: "مختصات"}» اجرا شد." else "لمس طولانی انجام نشد [$detail].",
                        detailEn = if (ok) "Long-pressed '${element?.displayLabel ?: "coordinates"}' [$detail]." else "Long press failed [$detail].",
                        targetLabel = element?.displayLabel ?: "LONG_PRESS"
                    )
                }
            }

            ArtemisActionType.TYPE_TEXT -> {
                if (service == null) {
                    noServiceResult("TYPE_TEXT")
                } else {
                    val text = plan.inputText
                    val element = plan.targetElementId?.let { id ->
                        lastObservation.elements.firstOrNull { it.elementId == id }
                    }
                    val isSensitivePayload = element?.isPassword == true ||
                        ArtemisSecretRedactor.containsSensitiveSecret(text) ||
                        ArtemisSecretRedactor.isLikelyOtpOnly(text) ||
                        lastObservation.elements.any { it.isPassword }
                    val (ok, detail) = service.typeIntoArtemisElement(
                        elementId = plan.targetElementId,
                        text = text,
                        allowClipboardFallback = !isSensitivePayload
                    )
                    ArtemisActionExecutionResult(
                        succeeded = ok,
                        detailFa = if (ok) "متن (${text.length} کاراکتر) بدون نشت به کلیپ‌بورد در «${element?.displayLabel ?: "فیلد ورودی"}» نوشته شد [$detail]." else "تایپ متن در فیلد انجام نشد [$detail].",
                        detailEn = if (ok) "Typed ${text.length} chars directly into '${element?.displayLabel ?: "input field"}' without clipboard retention [$detail]." else "Failed to type text [$detail].",
                        targetLabel = element?.displayLabel ?: "Input Field"
                    )
                }
            }

            ArtemisActionType.SCROLL -> {
                if (service == null) {
                    noServiceResult("SCROLL")
                } else {
                    val dir = plan.scrollDirection.uppercase(Locale.ROOT)
                    val forward = dir == "DOWN" || dir == "RIGHT"
                    val (nodeOk, nodeDetail) = service.scrollArtemisElement(plan.targetElementId, forward)
                    if (nodeOk) {
                        ArtemisActionExecutionResult(
                            succeeded = true,
                            detailFa = "اسکرول صفحه به سمت $dir اجرا شد [$nodeDetail].",
                            detailEn = "Scrolled $dir successfully [$nodeDetail].",
                            targetLabel = "SCROLL_$dir"
                        )
                    } else {
                        val (swipeOk, swipeDetail) = performDirectionalSwipe(service, lastObservation, dir)
                        ArtemisActionExecutionResult(
                            succeeded = swipeOk,
                            detailFa = if (swipeOk) "اسکرول لمسی به سمت $dir اجرا شد." else "اسکرول انجام نشد [$swipeDetail].",
                            detailEn = if (swipeOk) "Gesture-scrolled $dir successfully." else "Scroll failed [$swipeDetail].",
                            targetLabel = "SCROLL_$dir"
                        )
                    }
                }
            }

            ArtemisActionType.SWIPE -> {
                if (service == null) {
                    noServiceResult("SWIPE")
                } else {
                    val dir = plan.scrollDirection.uppercase(Locale.ROOT)
                    val (ok, detail) = performDirectionalSwipe(service, lastObservation, dir)
                    ArtemisActionExecutionResult(
                        succeeded = ok,
                        detailFa = if (ok) "سوایپ لمسی به سمت $dir اجرا شد." else "سوایپ لمسی ناموفق بود [$detail].",
                        detailEn = if (ok) "Swiped $dir successfully." else "Swipe failed [$detail].",
                        targetLabel = "SWIPE_$dir"
                    )
                }
            }

            ArtemisActionType.PRESS_BACK -> executeGlobalSystemAction(
                service,
                AccessibilityService.GLOBAL_ACTION_BACK,
                "دکمه بازگشت سیستم",
                "System Back"
            )

            ArtemisActionType.PRESS_HOME -> executeGlobalSystemAction(
                service,
                AccessibilityService.GLOBAL_ACTION_HOME,
                "صفحه اصلی گوشی",
                "System Home"
            )

            ArtemisActionType.OPEN_RECENTS -> executeGlobalSystemAction(
                service,
                AccessibilityService.GLOBAL_ACTION_RECENTS,
                "لیست اپ‌های اخیر",
                "System Recents"
            )

            ArtemisActionType.OPEN_NOTIFICATIONS -> executeGlobalSystemAction(
                service,
                AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS,
                "پنل اعلان‌ها",
                "Notification Shade"
            )

            ArtemisActionType.WAIT -> {
                delay(1200L)
                ArtemisActionExecutionResult(
                    succeeded = true,
                    detailFa = "مکث کوتاه ۱.۲ ثانیه‌ای برای بارگذاری کامل صفحه انجام شد.",
                    detailEn = "Waited 1.2s for UI content to settle.",
                    targetLabel = "WAIT_1.2S"
                )
            }

            ArtemisActionType.READ_EXTRACT -> {
                val extracted = plan.extractedResult.ifBlank {
                    lastObservation.visibleTextSummary
                }
                ArtemisActionExecutionResult(
                    succeeded = extracted.isNotBlank(),
                    detailFa = if (extracted.isNotBlank()) "متن صفحه (${extracted.length} کاراکتر) بدون ذخیره در کلیپ‌بورد سیستم استخراج شد." else "متن قابل استخراجی روی صفحه یافت نشد.",
                    detailEn = if (extracted.isNotBlank()) "Extracted ${extracted.length} chars from active screen without copying to clipboard." else "No readable text found on screen.",
                    targetLabel = lastObservation.packageName.ifBlank { "SCREEN_TEXT" },
                    extractedText = extracted
                )
            }

            ArtemisActionType.FINISH -> ArtemisActionExecutionResult(
                succeeded = true,
                detailFa = plan.extractedResult.ifBlank { plan.thought },
                detailEn = plan.extractedResult.ifBlank { plan.thought },
                targetLabel = "FINISH",
                extractedText = plan.extractedResult
            )

            ArtemisActionType.FAIL -> ArtemisActionExecutionResult(
                succeeded = false,
                detailFa = plan.thought,
                detailEn = plan.thought,
                targetLabel = "FAIL"
            )
        }
    }

    private fun executeLaunchApp(ctx: Context?, rawTarget: String): ArtemisActionExecutionResult {
        val target = rawTarget.trim()
        if (ctx == null || target.isBlank()) {
            return ArtemisActionExecutionResult(
                succeeded = false,
                detailFa = "نام اپلیکیشن یا پکیج هدف مشخص نشده است.",
                detailEn = "Target app or package name is missing.",
                targetLabel = target
            )
        }

        val lower = target.lowercase(Locale.ROOT)
        // Standard system settings & native Android intents (Play-compliant, no QUERY_ALL_PACKAGES)
        val systemIntent: Intent? = when {
            lower.contains("wifi") || lower.contains("وایفای") || lower.contains("وای‌فای") -> Intent(Settings.ACTION_WIFI_SETTINGS)
            lower.contains("bluetooth") || lower.contains("بلوتوث") -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            lower.contains("battery") || lower.contains("باتری") -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            lower.contains("display") || lower.contains("brightness") || lower.contains("صفحه") -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            lower.contains("sound") || lower.contains("volume") || lower.contains("صدا") -> Intent(Settings.ACTION_SOUND_SETTINGS)
            lower.contains("clock") || lower.contains("alarm") || lower.contains("ساعت") || lower.contains("آلارم") -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            lower == "settings" || lower == "com.android.settings" || lower.contains("تنظیمات") -> Intent(Settings.ACTION_SETTINGS)
            lower.startsWith("http://") || lower.startsWith("https://") -> {
                if (com.example.nativeops.DevenSafeExternalActions.isSafeWebUrl(target)) {
                    Intent(Intent.ACTION_VIEW, Uri.parse(target))
                } else {
                    null
                }
            }
            else -> null
        }

        if (systemIntent != null) {
            val ok = runCatching {
                systemIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(systemIntent)
                true
            }.getOrDefault(false)
            return ArtemisActionExecutionResult(
                succeeded = ok,
                detailFa = if (ok) "بخش سیستمی «$target» با موفقیت باز شد." else "باز کردن بخش سیستمی «$target» ممکن نشد.",
                detailEn = if (ok) "Opened system destination '$target'." else "Failed to open system destination '$target'.",
                targetLabel = target
            )
        }

        val resolvedPackage = friendlyAppPackages.entries.firstOrNull { (k, _) ->
            lower == k || lower.contains(k)
        }?.value ?: target

        val launchIntent = runCatching {
            ctx.packageManager.getLaunchIntentForPackage(resolvedPackage)
        }.getOrNull()

        if (launchIntent != null) {
            val ok = runCatching {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(launchIntent)
                true
            }.getOrDefault(false)
            return ArtemisActionExecutionResult(
                succeeded = ok,
                detailFa = if (ok) "اپلیکیشن «$resolvedPackage» باز شد." else "اجرای اپلیکیشن «$resolvedPackage» با خطا مواجه شد.",
                detailEn = if (ok) "Launched app '$resolvedPackage'." else "Failed to launch app '$resolvedPackage'.",
                targetLabel = resolvedPackage
            )
        }

        // Web fallback for known AI apps if not installed locally
        val knownProfile = AccessibilityController.createDefaultInstalledAiApps().firstOrNull {
            it.packageName.equals(resolvedPackage, ignoreCase = true) ||
                it.name.equals(target, ignoreCase = true)
        }
        if (knownProfile != null && com.example.nativeops.DevenSafeExternalActions.isSafeWebUrl(knownProfile.webFallbackUrl)) {
            val webOk = runCatching {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(knownProfile.webFallbackUrl.trim())).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(webIntent)
                true
            }.getOrDefault(false)
            return ArtemisActionExecutionResult(
                succeeded = webOk,
                detailFa = if (webOk) "نسخه وب «${knownProfile.name}» باز شد (اپ بومی نصب نبود)." else "اپلیکیشن «$resolvedPackage» نصب نیست.",
                detailEn = if (webOk) "Opened web fallback for '${knownProfile.name}' (native app not installed)." else "App '$resolvedPackage' is not installed.",
                targetLabel = knownProfile.name
            )
        }

        return ArtemisActionExecutionResult(
            succeeded = false,
            detailFa = "اپلیکیشن «$target» روی گوشی یافت نشد.",
            detailEn = "App '$target' could not be launched on this device.",
            targetLabel = target
        )
    }

    private suspend fun performDirectionalSwipe(
        service: WorkflowAccessibilityService,
        obs: ArtemisScreenObservation,
        direction: String
    ): Pair<Boolean, String> {
        val w = obs.screenWidthPx.coerceAtLeast(320).toFloat()
        val h = obs.screenHeightPx.coerceAtLeast(480).toFloat()
        return when (direction) {
            "DOWN" -> service.dispatchSwipeGesture(w * 0.5f, h * 0.78f, w * 0.5f, h * 0.25f, 340L)
            "UP" -> service.dispatchSwipeGesture(w * 0.5f, h * 0.25f, w * 0.5f, h * 0.78f, 340L)
            "LEFT" -> service.dispatchSwipeGesture(w * 0.85f, h * 0.5f, w * 0.15f, h * 0.5f, 320L)
            "RIGHT" -> service.dispatchSwipeGesture(w * 0.15f, h * 0.5f, w * 0.85f, h * 0.5f, 320L)
            else -> service.dispatchSwipeGesture(w * 0.5f, h * 0.75f, w * 0.5f, h * 0.28f, 340L)
        }
    }

    private fun executeGlobalSystemAction(
        service: WorkflowAccessibilityService?,
        globalActionId: Int,
        labelFa: String,
        labelEn: String
    ): ArtemisActionExecutionResult {
        if (service == null) return noServiceResult(labelEn)
        val ok = service.performGlobalAction(globalActionId)
        return ArtemisActionExecutionResult(
            succeeded = ok,
            detailFa = if (ok) "فرمان سیستمی «$labelFa» اجرا شد." else "فرمان سیستمی «$labelFa» اجرا نشد.",
            detailEn = if (ok) "Performed global system action: $labelEn." else "Failed global system action: $labelEn.",
            targetLabel = labelEn
        )
    }

    private fun noServiceResult(actionName: String): ArtemisActionExecutionResult =
        ArtemisActionExecutionResult(
            succeeded = false,
            detailFa = "سرویس دسترسی‌پذیری (Accessibility) برای اجرای $actionName فعال نیست.",
            detailEn = "Accessibility Service is not active for $actionName.",
            targetLabel = actionName
        )

    companion object {
        /**
         * Unified AI-App Control Facade used by AI Council, Steroids, Prompt/MCP & Skills.
         * Fast-paths via AccessibilityController / TeachMode signature, and cleanly signals
         * whether an autonomous Artemis visual takeover is needed to finish injecting & reading.
         */
        fun dispatchAiAppThroughUnifiedBridge(
            context: Context?,
            profile: InstalledAiAppProfile,
            promptText: String,
            protocol: AppConnectionProtocol = AppConnectionProtocol.AUTO_HYBRID
        ): Pair<DirectAppInjectionLogEntry, Boolean> {
            val baseLog = AccessibilityController.dispatchWithMultiTierProtocol(
                context = context,
                profile = profile,
                promptText = promptText,
                protocol = protocol,
                useWebFallbackIfMissing = true
            )
            val fullyInjectedByFastPath = baseLog.statusBadge in setOf(
                "A11Y_INJECTED_AND_SENT",
                "AUTO_A11Y_INJECTED"
            )
            val taggedLog = baseLog.copy(
                protocolUsed = "ARTEMIS • ${baseLog.protocolUsed}",
                detailFa = "[موتور یکپارچه آرتمیس] ${baseLog.detailFa}",
                detailEn = "[Unified Artemis Engine] ${baseLog.detailEn}"
            )
            val needsAutonomousTakeover = !fullyInjectedByFastPath
            return Pair(taggedLog, needsAutonomousTakeover)
        }
    }
}
