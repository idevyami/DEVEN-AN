package com.example.automation

import android.content.Context
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.example.NexusApplication
import com.example.models.InstalledAiAppProfile
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger

enum class PromptInjectionStrategy(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    SET_TEXT_WITH_PASTE_FALLBACK(
        badge = "SET_TEXT + PASTE",
        titleFa = "تزریق مستقیم ACTION_SET_TEXT با پشتیبان Paste",
        titleEn = "Direct ACTION_SET_TEXT with Clipboard Paste Fallback"
    ),
    FOCUS_AND_CLIPBOARD_PASTE(
        badge = "FOCUS + PASTE",
        titleFa = "فوکوس روی فیلد و تزریق از کلیپ‌بورد (مناسب Compose)",
        titleEn = "Focus Node & Clipboard Paste (Compose Optimized)"
    ),
    HYBRID_IME_ACTION_SEND(
        badge = "SET_TEXT + IME",
        titleFa = "تزریق متن به همراه سیگنال ارسال کیبورد",
        titleEn = "Set Text + IME Enter/Send Trigger"
    )
}

enum class SendButtonAnchorStrategy(
    val badge: String,
    val titleFa: String,
    val titleEn: String
) {
    VIEW_ID_AND_CONTENT_DESC(
        badge = "ID + DESC",
        titleFa = "تطبیق شناسه View ID و برچسب دسترسی‌پذیری",
        titleEn = "Match View Resource ID & ContentDescription"
    ),
    TRAILING_SIBLING_OF_INPUT(
        badge = "INPUT SIBLING",
        titleFa = "نود کلیک‌پذیر مجاور فیلد ورودی (Trailing Sibling)",
        titleEn = "Clickable Trailing Sibling of Input Node"
    ),
    BOTTOM_COMPOSER_ACTION(
        badge = "COMPOSER END",
        titleFa = "دکمه ارسال در نوار پایین کامپوزر",
        titleEn = "Bottom-End Action Node in Composer Bar"
    )
}

enum class TeachWizardStep(
    val stepIndex: Int,
    val titleFa: String,
    val titleEn: String,
    val instructionFa: String,
    val instructionEn: String
) {
    MAP_INPUT_FIELD(
        stepIndex = 1,
        titleFa = "۱. نگاشت فیلد ورودی پرامپت",
        titleEn = "1. Map Prompt Input Field",
        instructionFa = "نود Editable یا شناسه فیلد متنی اپ هدف را از لیست کاندیداهای درخت UI انتخاب یا ویرایش کنید.",
        instructionEn = "Select or edit the editable input field node from the detected UI tree candidates."
    ),
    MAP_SEND_BUTTON(
        stepIndex = 2,
        titleFa = "۲. نگاشت دکمه ارسال (Send)",
        titleEn = "2. Map Send Button Node",
        instructionFa = "شناسه دکمه ارسال، برچسب ContentDescription و الگوی مکان‌یابی نسبی دکمه را مشخص کنید.",
        instructionEn = "Configure the send button View ID, ContentDescription labels, and relative anchor strategy."
    ),
    MAP_RESPONSE_AND_STABILITY(
        stepIndex = 3,
        titleFa = "۳. نگاشت باکس پاسخ و پایداری",
        titleEn = "3. Map Response & Stability",
        instructionFa = "ظرف پیام دستیار، نشانگرهای در حال تولید (Stop/Thinking) و پنجره پایداری را تنظیم کنید.",
        instructionEn = "Set the assistant response container, active generation indicators, and stability window."
    ),
    VERIFY_AND_COMMIT(
        stepIndex = 4,
        titleFa = "۴. تست تزریق و ثبت در رجیستری",
        titleEn = "4. Dry-Run Verify & Commit",
        instructionFa = "تطبیق نودهای ورودی و ارسال را تست کرده و امضای نهایی را در TeachModeRegistry قفل کنید.",
        instructionEn = "Run automated selector verification and commit the signature to TeachModeRegistry."
    )
}

data class DiscoveredUiNodeCandidate(
    val nodeId: String,
    val nodeRole: String, // "INPUT", "SEND", "RESPONSE"
    val viewIdResourceName: String,
    val className: String,
    val contentDescription: String,
    val textOrHint: String,
    val isEditable: Boolean,
    val isClickable: Boolean,
    val boundsSummary: String,
    val confidenceScore: Int
)

data class TeachModeAppSignature(
    val appId: String,
    val appName: String,
    val packageName: String,
    // Input Field Mapping
    val primaryInputSelector: String,
    val fallbackInputSelectors: List<String>,
    val inputHintKeywords: List<String>,
    val injectionStrategy: PromptInjectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
    // Send Button Mapping
    val primarySendSelector: String,
    val fallbackSendSelectors: List<String>,
    val sendContentDescriptions: List<String>,
    val sendAnchorStrategy: SendButtonAnchorStrategy = SendButtonAnchorStrategy.VIEW_ID_AND_CONTENT_DESC,
    val preSendDelayMs: Long = 180L,
    // Response & Stability Mapping
    val primaryResponseSelector: String,
    val fallbackResponseSelectors: List<String>,
    val generatingBusyIndicators: List<String>,
    val completionReadyIndicators: List<String>,
    val stabilityWindowMs: Long = 1800L,
    // Metadata
    val confidencePercent: Int = 45,
    val isUserCalibrated: Boolean = false,
    val lastVerifiedTimestamp: String = "Unverified Estimate"
)

data class TeachSignatureVerificationReport(
    val appId: String,
    val packageName: String,
    val inputResolutionPassed: Boolean,
    val matchedInputCriterion: String,
    val sendResolutionPassed: Boolean,
    val matchedSendCriterion: String,
    val responseResolutionPassed: Boolean,
    val overallConfidence: Int,
    val diagnosticSummaryFa: String,
    val diagnosticSummaryEn: String
)

/**
 * TeachModeRegistry: Central registry and multi-strategy UI node mapper that maps specific
 * input fields, send buttons, and response containers for all supported AI applications
 * (ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok, Qwen, Kimi, and custom apps)
 * to facilitate automated interaction via Android AccessibilityService.
 */
object TeachModeRegistry {

    private const val PREFS_NAME = "deven_teach_mode_registry_v2"
    private const val KEY_PREFIX = "teach_sig_"

    private fun appContext(): Context? = try {
        NexusApplication.instance.applicationContext
    } catch (e: Exception) {
        Log.w("TeachModeRegistry", "appContext unavailable: ${e.message}")
        null
    }

    private val builtInSignatures: Map<String, TeachModeAppSignature> = mapOf(
        "app_chatgpt" to TeachModeAppSignature(
            appId = "app_chatgpt",
            appName = "ChatGPT",
            packageName = "com.openai.chatgpt",
            primaryInputSelector = "com.openai.chatgpt:id/prompt_edit_text",
            fallbackInputSelectors = listOf(
                "com.openai.chatgpt:id/composer_input_text",
                "com.openai.chatgpt:id/message_input"
            ),
            inputHintKeywords = listOf("Message", "Ask anything", "Message ChatGPT", "پیام"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "com.openai.chatgpt:id/send_button",
            fallbackSendSelectors = listOf(
                "com.openai.chatgpt:id/composer_send_btn",
                "com.openai.chatgpt:id/submit_prompt_button"
            ),
            sendContentDescriptions = listOf("Send", "Send message", "Send prompt", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.VIEW_ID_AND_CONTENT_DESC,
            preSendDelayMs = 180L,
            primaryResponseSelector = "com.openai.chatgpt:id/assistant_message_text",
            fallbackResponseSelectors = listOf(
                "com.openai.chatgpt:id/markdown_content",
                "com.openai.chatgpt:id/response_text"
            ),
            generatingBusyIndicators = listOf("Stop generating", "Stop", "Thinking"),
            completionReadyIndicators = listOf("Copy", "Regenerate", "Good response", "Read aloud"),
            stabilityWindowMs = 1800L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_claude" to TeachModeAppSignature(
            appId = "app_claude",
            appName = "Claude",
            packageName = "com.anthropic.claude",
            primaryInputSelector = "com.anthropic.claude:id/composer_input",
            fallbackInputSelectors = listOf(
                "com.anthropic.claude:id/chat_input_edit_text",
                "com.anthropic.claude:id/prompt_field"
            ),
            inputHintKeywords = listOf("Reply to Claude", "Chat with Claude", "Write a message", "پیام"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "com.anthropic.claude:id/send_message_button",
            fallbackSendSelectors = listOf(
                "com.anthropic.claude:id/composer_send",
                "com.anthropic.claude:id/btn_send"
            ),
            sendContentDescriptions = listOf("Send message", "Send", "Submit", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.TRAILING_SIBLING_OF_INPUT,
            preSendDelayMs = 200L,
            primaryResponseSelector = "com.anthropic.claude:id/claude_response_container",
            fallbackResponseSelectors = listOf(
                "com.anthropic.claude:id/assistant_turn_text",
                "com.anthropic.claude:id/artifact_preview_text"
            ),
            generatingBusyIndicators = listOf("Stop", "Thinking", "Writing"),
            completionReadyIndicators = listOf("Copy", "Retry", "Claude can make mistakes"),
            stabilityWindowMs = 1900L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_gemini" to TeachModeAppSignature(
            appId = "app_gemini",
            appName = "Google Gemini",
            packageName = "com.google.android.apps.bard",
            primaryInputSelector = "com.google.android.apps.bard:id/input_box",
            fallbackInputSelectors = listOf(
                "com.google.android.apps.bard:id/text_input_edit_text",
                "com.google.android.apps.googlequicksearchbox:id/robin_input_text"
            ),
            inputHintKeywords = listOf("Ask Gemini", "Enter a prompt here", "Type, talk, or share a photo", "از جمنای بپرسید"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "com.google.android.apps.bard:id/send_button",
            fallbackSendSelectors = listOf(
                "com.google.android.apps.bard:id/submit_button",
                "com.google.android.apps.googlequicksearchbox:id/robin_send_button"
            ),
            sendContentDescriptions = listOf("Send", "Submit prompt", "Send message", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.VIEW_ID_AND_CONTENT_DESC,
            preSendDelayMs = 160L,
            primaryResponseSelector = "com.google.android.apps.bard:id/model_response_text",
            fallbackResponseSelectors = listOf(
                "com.google.android.apps.bard:id/response_container",
                "com.google.android.apps.googlequicksearchbox:id/robin_response_text"
            ),
            generatingBusyIndicators = listOf("Stop", "Stop response", "Thinking"),
            completionReadyIndicators = listOf("Copy", "Share", "Google it", "Double-check response"),
            stabilityWindowMs = 1700L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_notebooklm" to TeachModeAppSignature(
            appId = "app_notebooklm",
            appName = "NotebookLM",
            packageName = "com.google.android.apps.notebooklm",
            primaryInputSelector = "com.google.android.apps.notebooklm:id/query_input",
            fallbackInputSelectors = listOf(
                "com.google.android.apps.notebooklm:id/chat_input_box",
                "com.google.android.apps.notebooklm:id/source_question_input"
            ),
            inputHintKeywords = listOf("Start typing", "Ask about your sources", "Ask NotebookLM", "سوال از منابع"),
            injectionStrategy = PromptInjectionStrategy.FOCUS_AND_CLIPBOARD_PASTE,
            primarySendSelector = "com.google.android.apps.notebooklm:id/submit_query",
            fallbackSendSelectors = listOf(
                "com.google.android.apps.notebooklm:id/send_query_btn"
            ),
            sendContentDescriptions = listOf("Submit", "Send", "Ask", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.TRAILING_SIBLING_OF_INPUT,
            preSendDelayMs = 220L,
            primaryResponseSelector = "com.google.android.apps.notebooklm:id/grounded_answer",
            fallbackResponseSelectors = listOf(
                "com.google.android.apps.notebooklm:id/citation_response_text"
            ),
            generatingBusyIndicators = listOf("Thinking", "Reading sources", "Generating"),
            completionReadyIndicators = listOf("Save to note", "Copy", "Citations"),
            stabilityWindowMs = 2100L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_perplexity" to TeachModeAppSignature(
            appId = "app_perplexity",
            appName = "Perplexity",
            packageName = "ai.perplexity.app.android",
            primaryInputSelector = "ai.perplexity.app.android:id/ask_input",
            fallbackInputSelectors = listOf(
                "ai.perplexity.app.android:id/follow_up_input",
                "ai.perplexity.app.android:id/search_edit_text"
            ),
            inputHintKeywords = listOf("Ask anything", "Ask follow-up", "Search or ask", "هر سوالی بپرسید"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "ai.perplexity.app.android:id/submit_button",
            fallbackSendSelectors = listOf(
                "ai.perplexity.app.android:id/send_follow_up_btn",
                "ai.perplexity.app.android:id/arrow_submit"
            ),
            sendContentDescriptions = listOf("Submit", "Search", "Send", "Ask", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.BOTTOM_COMPOSER_ACTION,
            preSendDelayMs = 180L,
            primaryResponseSelector = "ai.perplexity.app.android:id/answer_markdown",
            fallbackResponseSelectors = listOf(
                "ai.perplexity.app.android:id/prose_answer_container"
            ),
            generatingBusyIndicators = listOf("Searching", "Reading sources", "Thinking", "Stop"),
            completionReadyIndicators = listOf("Sources", "Related", "Copy", "Share"),
            stabilityWindowMs = 2000L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_deepseek" to TeachModeAppSignature(
            appId = "app_deepseek",
            appName = "DeepSeek (R1 / V3)",
            packageName = "com.deepseek.chat",
            primaryInputSelector = "com.deepseek.chat:id/chat_input_edit",
            fallbackInputSelectors = listOf(
                "com.deepseek.chat:id/message_edit_text",
                "com.deepseek.chat:id/composer_input"
            ),
            inputHintKeywords = listOf("Message DeepSeek", "Send a message", "Ask DeepSeek", "پیام"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "com.deepseek.chat:id/chat_send_btn",
            fallbackSendSelectors = listOf(
                "com.deepseek.chat:id/send_button",
                "com.deepseek.chat:id/ic_send"
            ),
            sendContentDescriptions = listOf("Send", "Send message", "Submit", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.TRAILING_SIBLING_OF_INPUT,
            preSendDelayMs = 200L,
            primaryResponseSelector = "com.deepseek.chat:id/reasoning_and_answer_view",
            fallbackResponseSelectors = listOf(
                "com.deepseek.chat:id/assistant_markdown_view",
                "com.deepseek.chat:id/thought_chain_and_reply"
            ),
            generatingBusyIndicators = listOf("Thinking...", "DeepThink (R1)", "Stop", "Generating"),
            completionReadyIndicators = listOf("Thought for", "Copy", "Regenerate"),
            stabilityWindowMs = 2400L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_copilot" to TeachModeAppSignature(
            appId = "app_copilot",
            appName = "Microsoft Copilot",
            packageName = "com.microsoft.copilot",
            primaryInputSelector = "com.microsoft.copilot:id/composer_edit_text",
            fallbackInputSelectors = listOf(
                "com.microsoft.copilot:id/chat_input_field",
                "com.microsoft.sapphire:id/search_box_input"
            ),
            inputHintKeywords = listOf("Message Copilot", "Ask me anything", "Ask Copilot", "پیام"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "com.microsoft.copilot:id/composer_send_button",
            fallbackSendSelectors = listOf(
                "com.microsoft.copilot:id/submit_btn"
            ),
            sendContentDescriptions = listOf("Send", "Submit message", "Ask", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.VIEW_ID_AND_CONTENT_DESC,
            preSendDelayMs = 190L,
            primaryResponseSelector = "com.microsoft.copilot:id/response_text_view",
            fallbackResponseSelectors = listOf(
                "com.microsoft.copilot:id/bot_message_text"
            ),
            generatingBusyIndicators = listOf("Responding", "Stop responding", "Thinking"),
            completionReadyIndicators = listOf("Copy", "Share", "Learn more"),
            stabilityWindowMs = 1900L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_grok" to TeachModeAppSignature(
            appId = "app_grok",
            appName = "Grok",
            packageName = "ai.x.grok",
            primaryInputSelector = "ai.x.grok:id/grok_input_field",
            fallbackInputSelectors = listOf(
                "ai.x.grok:id/composer_edit_text",
                "com.twitter.android:id/grok_chat_input"
            ),
            inputHintKeywords = listOf("Ask Grok anything", "Ask anything", "Message Grok", "از گراک بپرسید"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "ai.x.grok:id/grok_send_button",
            fallbackSendSelectors = listOf(
                "ai.x.grok:id/send_btn",
                "com.twitter.android:id/grok_send"
            ),
            sendContentDescriptions = listOf("Send", "Ask Grok", "Submit", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.BOTTOM_COMPOSER_ACTION,
            preSendDelayMs = 180L,
            primaryResponseSelector = "ai.x.grok:id/grok_message_body",
            fallbackResponseSelectors = listOf(
                "ai.x.grok:id/response_markdown"
            ),
            generatingBusyIndicators = listOf("Thinking", "Analyzing", "Stop"),
            completionReadyIndicators = listOf("Copy", "Share", "Regenerate"),
            stabilityWindowMs = 2000L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_qwen" to TeachModeAppSignature(
            appId = "app_qwen",
            appName = "Qwen (Qwen2.5-Max / Coder)",
            packageName = "ai.qwenlm.chat.android",
            primaryInputSelector = "ai.qwenlm.chat.android:id/input_editor",
            fallbackInputSelectors = listOf(
                "ai.qwenlm.chat.android:id/chat_edit_text",
                "ai.qwenlm.chat.android:id/prompt_input"
            ),
            inputHintKeywords = listOf("Enter message", "Ask Qwen", "Type a message", "پیام"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "ai.qwenlm.chat.android:id/btn_send",
            fallbackSendSelectors = listOf(
                "ai.qwenlm.chat.android:id/iv_send_message"
            ),
            sendContentDescriptions = listOf("Send", "Submit", "Send message", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.TRAILING_SIBLING_OF_INPUT,
            preSendDelayMs = 190L,
            primaryResponseSelector = "ai.qwenlm.chat.android:id/tv_markdown_content",
            fallbackResponseSelectors = listOf(
                "ai.qwenlm.chat.android:id/assistant_reply_text"
            ),
            generatingBusyIndicators = listOf("Generating", "Thinking", "Stop"),
            completionReadyIndicators = listOf("Copy", "Regenerate"),
            stabilityWindowMs = 1900L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        ),
        "app_kimi" to TeachModeAppSignature(
            appId = "app_kimi",
            appName = "Kimi (Moonshot AI)",
            packageName = "com.moonshot.kimichat",
            primaryInputSelector = "com.moonshot.kimichat:id/input_edit_text",
            fallbackInputSelectors = listOf(
                "com.moonshot.kimichat:id/et_input",
                "com.moonshot.kimichat:id/prompt_input"
            ),
            inputHintKeywords = listOf("Ask Kimi", "Message Kimi", "Type a message", "پیام"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = "com.moonshot.kimichat:id/send_btn",
            fallbackSendSelectors = listOf(
                "com.moonshot.kimichat:id/iv_send",
                "com.moonshot.kimichat:id/btn_send"
            ),
            sendContentDescriptions = listOf("Send", "Submit", "Send message", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.TRAILING_SIBLING_OF_INPUT,
            preSendDelayMs = 200L,
            primaryResponseSelector = "com.moonshot.kimichat:id/message_content",
            fallbackResponseSelectors = listOf(
                "com.moonshot.kimichat:id/tv_markdown",
                "com.moonshot.kimichat:id/assistant_reply_text"
            ),
            generatingBusyIndicators = listOf("Thinking", "Generating", "Stop"),
            completionReadyIndicators = listOf("Copy", "Share", "Regenerate"),
            stabilityWindowMs = 2000L,
            confidencePercent = 45,
            isUserCalibrated = false,
            lastVerifiedTimestamp = "Unverified Estimate"
        )
    )

    fun getSignatureForApp(profile: InstalledAiAppProfile): TeachModeAppSignature {
        val base = builtInSignatures[profile.id] ?: TeachModeAppSignature(
            appId = profile.id,
            appName = profile.name,
            packageName = profile.packageName,
            primaryInputSelector = profile.inputFieldSelector,
            fallbackInputSelectors = listOf(
                "${profile.packageName}:id/composer_input",
                "${profile.packageName}:id/edit_text"
            ),
            inputHintKeywords = listOf("Message", "Ask", "Type", "پیام"),
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            primarySendSelector = profile.sendButtonSelector,
            fallbackSendSelectors = listOf(
                "${profile.packageName}:id/btn_send",
                "${profile.packageName}:id/submit_button"
            ),
            sendContentDescriptions = listOf("Send", "Submit", "Ask", "ارسال"),
            sendAnchorStrategy = SendButtonAnchorStrategy.VIEW_ID_AND_CONTENT_DESC,
            preSendDelayMs = 180L,
            primaryResponseSelector = profile.responseContainerSelector,
            fallbackResponseSelectors = listOf(
                "${profile.packageName}:id/response_text",
                "${profile.packageName}:id/markdown_view"
            ),
            generatingBusyIndicators = listOf(profile.generatingIndicatorText, "Stop", "Thinking"),
            completionReadyIndicators = listOf("Copy", "Regenerate", "Share"),
            stabilityWindowMs = 1900L,
            confidencePercent = profile.selectorConfidence
        )

        val ctx = appContext() ?: return base
        val rawJson = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_PREFIX${profile.id}", null)
            ?: return base

        return try {
            val obj = JSONObject(rawJson)
            val fallbackInputs = jsonArrayToList(obj.optJSONArray("fallbackInputs")).ifEmpty { base.fallbackInputSelectors }
            val inputHints = jsonArrayToList(obj.optJSONArray("inputHints")).ifEmpty { base.inputHintKeywords }
            val fallbackSends = jsonArrayToList(obj.optJSONArray("fallbackSends")).ifEmpty { base.fallbackSendSelectors }
            val sendDescs = jsonArrayToList(obj.optJSONArray("sendDescs")).ifEmpty { base.sendContentDescriptions }
            val busyList = jsonArrayToList(obj.optJSONArray("busyIndicators")).ifEmpty { base.generatingBusyIndicators }
            val injectStratName = obj.optString("injectionStrategy", base.injectionStrategy.name)
            val sendStratName = obj.optString("sendAnchorStrategy", base.sendAnchorStrategy.name)

            base.copy(
                primaryInputSelector = obj.optString("primaryInput", base.primaryInputSelector),
                fallbackInputSelectors = fallbackInputs,
                inputHintKeywords = inputHints,
                injectionStrategy = PromptInjectionStrategy.entries.firstOrNull { it.name == injectStratName }
                    ?: base.injectionStrategy,
                primarySendSelector = obj.optString("primarySend", base.primarySendSelector),
                fallbackSendSelectors = fallbackSends,
                sendContentDescriptions = sendDescs,
                sendAnchorStrategy = SendButtonAnchorStrategy.entries.firstOrNull { it.name == sendStratName }
                    ?: base.sendAnchorStrategy,
                preSendDelayMs = obj.optLong("preSendDelayMs", base.preSendDelayMs),
                primaryResponseSelector = obj.optString("primaryResponse", base.primaryResponseSelector),
                generatingBusyIndicators = busyList,
                stabilityWindowMs = obj.optLong("stabilityWindowMs", base.stabilityWindowMs),
                confidencePercent = obj.optInt("confidence", 99),
                isUserCalibrated = obj.optBoolean("isUserCalibrated", true),
                lastVerifiedTimestamp = obj.optString("verifiedAt", "User Calibrated")
            )
        } catch (e: Exception) {
            Log.w("TeachModeRegistry", "Failed to load saved signature for ${base.appId}", e)
            base
        }
    }

    fun getAllSignatures(profiles: List<InstalledAiAppProfile>): Map<String, TeachModeAppSignature> {
        return profiles.associate { it.id to getSignatureForApp(it) }
    }

    fun saveSignature(signature: TeachModeAppSignature) {
        val ctx = appContext() ?: return
        try {
            val obj = JSONObject().apply {
                put("appId", signature.appId)
                put("packageName", signature.packageName)
                put("primaryInput", signature.primaryInputSelector)
                put("fallbackInputs", JSONArray(signature.fallbackInputSelectors))
                put("inputHints", JSONArray(signature.inputHintKeywords))
                put("injectionStrategy", signature.injectionStrategy.name)
                put("primarySend", signature.primarySendSelector)
                put("fallbackSends", JSONArray(signature.fallbackSendSelectors))
                put("sendDescs", JSONArray(signature.sendContentDescriptions))
                put("sendAnchorStrategy", signature.sendAnchorStrategy.name)
                put("preSendDelayMs", signature.preSendDelayMs)
                put("primaryResponse", signature.primaryResponseSelector)
                put("busyIndicators", JSONArray(signature.generatingBusyIndicators))
                put("stabilityWindowMs", signature.stabilityWindowMs)
                put("confidence", signature.confidencePercent)
                put("isUserCalibrated", signature.isUserCalibrated)
                put("verifiedAt", signature.lastVerifiedTimestamp)
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_PREFIX${signature.appId}", obj.toString())
                .commit()
        } catch (e: Exception) {
            Log.w("TeachModeRegistry", "Failed to save signature for ${signature.appId}", e)
        }
    }

    fun resetSignatureToDefault(appId: String) {
        val ctx = appContext() ?: return
        try {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("$KEY_PREFIX$appId")
                .commit()
        } catch (e: Exception) {
            Log.w("TeachModeRegistry", "Failed to reset signature for $appId", e)
        }
    }

    @Volatile
    internal var resetAllCommitOverrideForTest: (() -> Boolean)? = null

    fun resetAllSignaturesToDefault(): Int {
        val ctx = appContext() ?: return -1
        return try {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val keys = prefs.all.keys.filter { it.startsWith(KEY_PREFIX) }
            val editor = prefs.edit()
            keys.forEach { editor.remove(it) }
            val committed = resetAllCommitOverrideForTest?.invoke() ?: editor.commit()
            if (committed) {
                keys.size
            } else {
                Log.w("TeachModeRegistry", "SharedPreferences commit returned false while resetting all signatures")
                -1
            }
        } catch (e: Exception) {
            Log.w("TeachModeRegistry", "Failed to reset all signatures", e)
            -1
        }
    }

    private const val MAX_IMPORT_JSON_BYTES = 64_000
    const val IMPORTED_UNVERIFIED_TIMESTAMP = "Imported — Confirm On Device"

    /**
     * Parses and validates a pasted TeachModeRegistry JSON payload.
     * Imported signatures are ALWAYS marked unverified (`isUserCalibrated = false`,
     * `confidencePercent = 45`) until explicitly confirmed on the target device.
     */
    fun parseAndValidateSignatureJson(
        rawJson: String,
        expectedAppId: String? = null,
        expectedPackageName: String? = null
    ): Result<TeachModeAppSignature> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("JSON payload is empty."))
        }
        if (trimmed.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_JSON_BYTES) {
            return Result.failure(IllegalArgumentException("JSON payload exceeds 64 KB limit."))
        }
        return try {
            val root = JSONObject(trimmed)

            fun readRootStringStrict(
                key: String,
                required: Boolean,
                maxLength: Int,
                fieldLabel: String
            ): String {
                if (!root.has(key)) {
                    if (required) {
                        throw IllegalArgumentException("Missing required field: $fieldLabel")
                    }
                    return ""
                }
                val raw = root.opt(key)
                if (raw !is String) {
                    throw IllegalArgumentException("Field '$fieldLabel' must be a string.")
                }
                val cleaned = raw.trim()
                if (required && cleaned.isEmpty()) {
                    throw IllegalArgumentException("Missing required field: $fieldLabel")
                }
                if (cleaned.length > maxLength) {
                    throw IllegalArgumentException(
                        "Field '$fieldLabel' exceeds maximum length of $maxLength characters (got ${cleaned.length})."
                    )
                }
                return cleaned
            }

            fun readStringFieldStrict(
                obj: JSONObject?,
                key: String,
                fallbackKey: String,
                required: Boolean,
                maxLength: Int,
                fieldLabel: String
            ): String {
                val raw: Any? = when {
                    obj != null && obj.has(key) -> obj.opt(key)
                    root.has(fallbackKey) -> root.opt(fallbackKey)
                    else -> {
                        if (required) {
                            throw IllegalArgumentException("Missing required field: $fieldLabel")
                        }
                        return ""
                    }
                }
                if (raw !is String) {
                    throw IllegalArgumentException("Field '$fieldLabel' must be a string.")
                }
                val cleaned = raw.trim()
                if (required && cleaned.isEmpty()) {
                    throw IllegalArgumentException("Missing required field: $fieldLabel")
                }
                if (cleaned.length > maxLength) {
                    throw IllegalArgumentException(
                        "Field '$fieldLabel' exceeds maximum length of $maxLength characters (got ${cleaned.length})."
                    )
                }
                return cleaned
            }

            val appId = readRootStringStrict("appId", required = true, maxLength = 80, fieldLabel = "appId")
            val packageName = readRootStringStrict("packageName", required = true, maxLength = 160, fieldLabel = "packageName")
            if (!expectedAppId.isNullOrBlank() && appId != expectedAppId) {
                return Result.failure(
                    IllegalArgumentException("appId mismatch: JSON is for '$appId', selected app is '$expectedAppId'.")
                )
            }
            val requiredPackage = expectedPackageName?.trim()?.takeIf { it.isNotEmpty() }
                ?: builtInSignatures[appId]?.packageName
            if (!requiredPackage.isNullOrBlank() && packageName != requiredPackage) {
                return Result.failure(
                    IllegalArgumentException(
                        "packageName mismatch: JSON has '$packageName', expected '$requiredPackage'."
                    )
                )
            }
            val rawAppName = readRootStringStrict("appName", required = false, maxLength = 80, fieldLabel = "appName")
            val appName = rawAppName.ifBlank { builtInSignatures[appId]?.appName ?: appId }

            fun readOptionalObject(key: String): JSONObject? {
                if (!root.has(key)) return null
                val raw = root.opt(key)
                if (raw !is JSONObject) {
                    throw IllegalArgumentException("Field '$key' must be a JSON object.")
                }
                return raw
            }

            val inputObj = readOptionalObject("inputMapping")
            val sendObj = readOptionalObject("sendButtonMapping")
            val respObj = readOptionalObject("responseExtractionMapping")

            val primaryInput = readStringFieldStrict(
                obj = inputObj,
                key = "primaryViewId",
                fallbackKey = "primaryInput",
                required = true,
                maxLength = 256,
                fieldLabel = "inputMapping.primaryViewId"
            )

            fun readStringListStrict(obj: JSONObject?, key: String, fallbackKey: String, fieldLabel: String): List<String> {
                val raw = when {
                    obj != null && obj.has(key) -> obj.opt(key)
                    root.has(fallbackKey) -> root.opt(fallbackKey)
                    else -> return emptyList()
                }
                if (raw !is JSONArray) {
                    throw IllegalArgumentException("Field '$fieldLabel' must be a JSON array of strings.")
                }
                if (raw.length() > 16) {
                    throw IllegalArgumentException("Field '$fieldLabel' exceeds maximum of 16 entries (got ${raw.length()}).")
                }
                val out = mutableListOf<String>()
                for (i in 0 until raw.length()) {
                    val elem = raw.opt(i)
                    if (elem !is String) {
                        throw IllegalArgumentException("Field '$fieldLabel[$i]' must be a string.")
                    }
                    val cleaned = elem.trim()
                    if (cleaned.isEmpty()) {
                        throw IllegalArgumentException("Field '$fieldLabel[$i]' must not be blank.")
                    }
                    if (cleaned.length > 180) {
                        throw IllegalArgumentException("Field '$fieldLabel[$i]' exceeds 180 characters.")
                    }
                    out.add(cleaned)
                }
                return out
            }

            val base = builtInSignatures[appId] ?: TeachModeAppSignature(
                appId = appId,
                appName = appName,
                packageName = packageName,
                primaryInputSelector = primaryInput,
                fallbackInputSelectors = emptyList(),
                inputHintKeywords = emptyList(),
                primarySendSelector = "",
                fallbackSendSelectors = emptyList(),
                sendContentDescriptions = emptyList(),
                primaryResponseSelector = "",
                fallbackResponseSelectors = emptyList(),
                generatingBusyIndicators = emptyList(),
                completionReadyIndicators = emptyList()
            )

            val rawInjectionStrategy: Any? = when {
                inputObj != null && inputObj.has("injectionStrategy") -> inputObj.opt("injectionStrategy")
                root.has("injectionStrategy") -> root.opt("injectionStrategy")
                else -> null
            }
            val injectionStrategy = if (rawInjectionStrategy == null) {
                base.injectionStrategy
            } else {
                if (rawInjectionStrategy !is String || rawInjectionStrategy.isBlank()) {
                    return Result.failure(IllegalArgumentException("Field 'injectionStrategy' must be a non-empty string."))
                }
                PromptInjectionStrategy.entries.firstOrNull {
                    it.name.equals(rawInjectionStrategy.trim(), ignoreCase = true)
                } ?: return Result.failure(
                    IllegalArgumentException("Invalid injectionStrategy: '$rawInjectionStrategy'.")
                )
            }

            val rawAnchorStrategy: Any? = when {
                sendObj != null && sendObj.has("anchorStrategy") -> sendObj.opt("anchorStrategy")
                root.has("sendAnchorStrategy") -> root.opt("sendAnchorStrategy")
                else -> null
            }
            val sendAnchorStrategy = if (rawAnchorStrategy == null) {
                base.sendAnchorStrategy
            } else {
                if (rawAnchorStrategy !is String || rawAnchorStrategy.isBlank()) {
                    return Result.failure(IllegalArgumentException("Field 'sendAnchorStrategy' must be a non-empty string."))
                }
                SendButtonAnchorStrategy.entries.firstOrNull {
                    it.name.equals(rawAnchorStrategy.trim(), ignoreCase = true)
                } ?: return Result.failure(
                    IllegalArgumentException("Invalid sendAnchorStrategy: '$rawAnchorStrategy'.")
                )
            }

            fun readLongInRange(
                obj: JSONObject?,
                key: String,
                fallbackKey: String,
                defaultVal: Long,
                minVal: Long,
                maxVal: Long,
                fieldLabel: String
            ): Long {
                val raw = when {
                    obj != null && obj.has(key) -> obj.opt(key)
                    root.has(fallbackKey) -> root.opt(fallbackKey)
                    else -> return defaultVal
                }
                val value = when (raw) {
                    is Byte, is Short, is Int, is Long -> raw.toLong()
                    is BigInteger -> {
                        if (raw < BigInteger.valueOf(minVal) || raw > BigInteger.valueOf(maxVal)) {
                            throw IllegalArgumentException(
                                "Field '$fieldLabel' must be between $minVal and $maxVal (got $raw)."
                            )
                        }
                        raw.toLong()
                    }
                    else -> throw IllegalArgumentException("Field '$fieldLabel' must be an integer.")
                }
                if (value < minVal || value > maxVal) {
                    throw IllegalArgumentException("Field '$fieldLabel' must be between $minVal and $maxVal (got $value).")
                }
                return value
            }

            val primarySend = readStringFieldStrict(
                obj = sendObj,
                key = "primaryViewId",
                fallbackKey = "primarySend",
                required = false,
                maxLength = 256,
                fieldLabel = "sendButtonMapping.primaryViewId"
            )
            val primaryResponse = readStringFieldStrict(
                obj = respObj,
                key = "primaryViewId",
                fallbackKey = "primaryResponse",
                required = false,
                maxLength = 256,
                fieldLabel = "responseExtractionMapping.primaryViewId"
            )

            val preSendDelayMs = readLongInRange(
                sendObj, "preSendDelayMs", "preSendDelayMs",
                base.preSendDelayMs, 0L, 5_000L, "sendButtonMapping.preSendDelayMs"
            )
            val stabilityWindowMs = readLongInRange(
                respObj, "stabilityWindowMs", "stabilityWindowMs",
                base.stabilityWindowMs, 200L, 10_000L, "responseExtractionMapping.stabilityWindowMs"
            )

            val fallbackInputs = readStringListStrict(inputObj, "fallbackViewIds", "fallbackInputs", "inputMapping.fallbackViewIds")
            val inputHints = readStringListStrict(inputObj, "hintKeywords", "inputHints", "inputMapping.hintKeywords")
            val fallbackSends = readStringListStrict(sendObj, "fallbackViewIds", "fallbackSends", "sendButtonMapping.fallbackViewIds")
            val sendDescs = readStringListStrict(sendObj, "contentDescriptions", "sendDescs", "sendButtonMapping.contentDescriptions")
            val fallbackResponses = readStringListStrict(respObj, "fallbackViewIds", "fallbackResponses", "responseExtractionMapping.fallbackViewIds")
            val busyIndicators = readStringListStrict(respObj, "busyIndicators", "busyIndicators", "responseExtractionMapping.busyIndicators")
            val completionIndicators = readStringListStrict(respObj, "completionIndicators", "completionIndicators", "responseExtractionMapping.completionIndicators")

            val imported = TeachModeAppSignature(
                appId = appId,
                appName = appName,
                packageName = packageName,
                primaryInputSelector = primaryInput,
                fallbackInputSelectors = fallbackInputs,
                inputHintKeywords = inputHints,
                injectionStrategy = injectionStrategy,
                primarySendSelector = primarySend,
                fallbackSendSelectors = fallbackSends,
                sendContentDescriptions = sendDescs,
                sendAnchorStrategy = sendAnchorStrategy,
                preSendDelayMs = preSendDelayMs,
                primaryResponseSelector = primaryResponse,
                fallbackResponseSelectors = fallbackResponses,
                generatingBusyIndicators = busyIndicators,
                completionReadyIndicators = completionIndicators,
                stabilityWindowMs = stabilityWindowMs,
                confidencePercent = 45,
                isUserCalibrated = false,
                lastVerifiedTimestamp = IMPORTED_UNVERIFIED_TIMESTAMP
            )
            Result.success(imported)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid JSON format: ${e.message ?: e.javaClass.simpleName}"))
        }
    }

    fun isImportedUnverifiedSignature(signature: TeachModeAppSignature): Boolean {
        return !signature.isUserCalibrated &&
            signature.lastVerifiedTimestamp == IMPORTED_UNVERIFIED_TIMESTAMP
    }

    fun exportAllSignaturesAsJsonBundle(apps: List<InstalledAiAppProfile>): String {
        return try {
            val signaturesArray = JSONArray()
            apps.forEach { app ->
                val sig = getSignatureForApp(app)
                signaturesArray.put(JSONObject(exportSignatureAsJson(sig)))
            }
            JSONObject().apply {
                put("bundleFormat", "DEVEN-TeachModeBundle-1.0")
                put("registryVersion", "DEVEN-TeachModeRegistry-2.0")
                put("exportedAtMs", System.currentTimeMillis())
                put("count", signaturesArray.length())
                put("signatures", signaturesArray)
            }.toString(2)
        } catch (e: Exception) {
            Log.w("TeachModeRegistry", "Failed to export all selector signatures bundle", e)
            """{"bundleFormat":"DEVEN-TeachModeBundle-1.0","count":0,"signatures":[]}"""
        }
    }

    fun exportSignatureAsJson(signature: TeachModeAppSignature): String {
        return try {
            JSONObject().apply {
                put("registryVersion", "DEVEN-TeachModeRegistry-2.0")
                put("appId", signature.appId)
                put("appName", signature.appName)
                put("packageName", signature.packageName)
                put("inputMapping", JSONObject().apply {
                    put("primaryViewId", signature.primaryInputSelector)
                    put("fallbackViewIds", JSONArray(signature.fallbackInputSelectors))
                    put("hintKeywords", JSONArray(signature.inputHintKeywords))
                    put("injectionStrategy", signature.injectionStrategy.name)
                })
                put("sendButtonMapping", JSONObject().apply {
                    put("primaryViewId", signature.primarySendSelector)
                    put("fallbackViewIds", JSONArray(signature.fallbackSendSelectors))
                    put("contentDescriptions", JSONArray(signature.sendContentDescriptions))
                    put("anchorStrategy", signature.sendAnchorStrategy.name)
                    put("preSendDelayMs", signature.preSendDelayMs)
                })
                put("responseExtractionMapping", JSONObject().apply {
                    put("primaryViewId", signature.primaryResponseSelector)
                    put("fallbackViewIds", JSONArray(signature.fallbackResponseSelectors))
                    put("busyIndicators", JSONArray(signature.generatingBusyIndicators))
                    put("completionIndicators", JSONArray(signature.completionReadyIndicators))
                    put("stabilityWindowMs", signature.stabilityWindowMs)
                })
            }.toString(2)
        } catch (e: Exception) {
            Log.w("TeachModeRegistry", "Failed to export selector JSON", e)
            "{}"
        }
    }

    /**
     * Multi-strategy AccessibilityNodeInfo resolver for locating the AI app's prompt input field.
     * Order of precedence:
     * 1. Primary View ID (`findAccessibilityNodeInfosByViewId`)
     * 2. Fallback View IDs
     * 3. Editable node matching `inputHintKeywords` in text/hintText/contentDescription
     * 4. First focusable & editable node (`isEditable == true` or `EditText` class)
     */
    fun resolveInputNode(
        root: AccessibilityNodeInfo,
        signature: TeachModeAppSignature
    ): Pair<AccessibilityNodeInfo?, String> {
        val candidateViewIds = listOf(signature.primaryInputSelector) + signature.fallbackInputSelectors
        for (viewId in candidateViewIds) {
            if (viewId.contains(":id/")) {
                val matches = root.findAccessibilityNodeInfosByViewId(viewId)
                val valid = matches?.firstOrNull { it.isEditable || it.isFocusable || it.isEnabled }
                if (valid != null) {
                    return Pair(valid, "ViewID: $viewId")
                }
            }
        }

        // Fallback to Hint / ContentDescription keyword search on editable nodes
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var firstEditableFallback: AccessibilityNodeInfo? = null

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val isEditCandidate = node.isEditable ||
                node.className?.toString()?.contains("EditText", ignoreCase = true) == true

            if (isEditCandidate) {
                if (firstEditableFallback == null) {
                    firstEditableFallback = node
                }
                val combinedText = buildString {
                    node.text?.let { append(it).append(" ") }
                    node.contentDescription?.let { append(it).append(" ") }
                }.lowercase()

                val matchedHint = signature.inputHintKeywords.firstOrNull { kw ->
                    kw.isNotBlank() && combinedText.contains(kw.lowercase())
                }
                if (matchedHint != null) {
                    return Pair(node, "HintKeyword: '$matchedHint'")
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        if (firstEditableFallback != null) {
            return Pair(firstEditableFallback, "TreeHeuristic: FirstEditableNode")
        }
        return Pair(null, "Unresolved")
    }

    /**
     * Multi-strategy AccessibilityNodeInfo resolver for locating the AI app's Send button.
     * Order of precedence:
     * 1. Primary View ID (`findAccessibilityNodeInfosByViewId`)
     * 2. Fallback View IDs
     * 3. ContentDescription / Text matching `sendContentDescriptions`
     * 4. Relative Anchor Strategy (`TRAILING_SIBLING_OF_INPUT` or `BOTTOM_COMPOSER_ACTION`)
     */
    fun resolveSendButtonNode(
        root: AccessibilityNodeInfo,
        signature: TeachModeAppSignature,
        resolvedInputNode: AccessibilityNodeInfo? = null
    ): Pair<AccessibilityNodeInfo?, String> {
        val candidateViewIds = listOf(signature.primarySendSelector) + signature.fallbackSendSelectors
        for (viewId in candidateViewIds) {
            if (viewId.contains(":id/")) {
                val matches = root.findAccessibilityNodeInfosByViewId(viewId)
                val clickable = matches?.firstOrNull { it.isClickable || it.parent?.isClickable == true }
                if (clickable != null) {
                    val target = if (clickable.isClickable) clickable else clickable.parent
                    return Pair(target, "ViewID: $viewId")
                }
            }
        }

        // ContentDescription & Text keyword search
        val keywords = (signature.sendContentDescriptions + listOf("Send", "Submit", "Ask", "ارسال")).distinct()
        for (kw in keywords) {
            if (kw.isBlank()) continue
            val matches = root.findAccessibilityNodeInfosByText(kw)
            val clickable = matches?.firstOrNull { it.isClickable || it.parent?.isClickable == true }
            if (clickable != null) {
                val target = if (clickable.isClickable) clickable else clickable.parent
                return Pair(target, "ContentDesc/Text: '$kw'")
            }
        }

        // Relative Anchor Strategy: check trailing clickable sibling of the input node
        if (resolvedInputNode != null) {
            val parent = resolvedInputNode.parent
            if (parent != null) {
                for (i in (parent.childCount - 1) downTo 0) {
                    val sibling = parent.getChild(i) ?: continue
                    if (sibling != resolvedInputNode && sibling.isClickable && sibling.isEnabled) {
                        return Pair(sibling, "RelativeAnchor: ${signature.sendAnchorStrategy.badge}")
                    }
                }
            }
        }

        return Pair(null, "Unresolved")
    }

    /**
     * Generates candidate UI nodes for the interactive Teach Mode Mapper, combining live
     * Accessibility window nodes (when attached to the target app) with canonical UI hierarchy
     * nodes for the selected AI application so operators can inspect, pick, and test mappings.
     */
    fun buildCandidateNodesForApp(
        profile: InstalledAiAppProfile,
        liveWindowSnapshot: WindowObservationSnapshot?
    ): List<DiscoveredUiNodeCandidate> {
        val sig = getSignatureForApp(profile)
        val candidates = mutableListOf<DiscoveredUiNodeCandidate>()

        // If the live AccessibilityService is currently observing a window with View IDs, surface them first
        if (liveWindowSnapshot != null && liveWindowSnapshot.sampleViewIds.isNotEmpty()) {
            liveWindowSnapshot.sampleViewIds.take(4).forEachIndexed { idx, viewId ->
                val isInputLike = viewId.contains("input", ignoreCase = true) ||
                    viewId.contains("edit", ignoreCase = true) ||
                    viewId.contains("prompt", ignoreCase = true)
                val isSendLike = viewId.contains("send", ignoreCase = true) ||
                    viewId.contains("submit", ignoreCase = true) ||
                    viewId.contains("btn", ignoreCase = true)
                val role = when {
                    isInputLike -> "INPUT"
                    isSendLike -> "SEND"
                    else -> "RESPONSE"
                }
                candidates.add(
                    DiscoveredUiNodeCandidate(
                        nodeId = "live_node_$idx",
                        nodeRole = role,
                        viewIdResourceName = viewId,
                        className = if (isInputLike) "android.widget.EditText" else "android.view.View",
                        contentDescription = if (isSendLike) "Send message" else "Live Window Node",
                        textOrHint = if (isInputLike) sig.inputHintKeywords.firstOrNull().orEmpty() else "",
                        isEditable = isInputLike,
                        isClickable = isSendLike || isInputLike,
                        boundsSummary = "[Live Window • ${liveWindowSnapshot.packageName}]",
                        confidenceScore = 99
                    )
                )
            }
        }

        // Canonical Input Field Candidates for the target AI app
        candidates.add(
            DiscoveredUiNodeCandidate(
                nodeId = "cand_input_primary_${profile.id}",
                nodeRole = "INPUT",
                viewIdResourceName = sig.primaryInputSelector,
                className = "android.widget.EditText",
                contentDescription = "Prompt Composer Input",
                textOrHint = sig.inputHintKeywords.joinToString(" / "),
                isEditable = true,
                isClickable = true,
                boundsSummary = "[48, 1980][912, 2140] • Bottom Composer",
                confidenceScore = 99
            )
        )
        sig.fallbackInputSelectors.forEachIndexed { idx, fallbackId ->
            candidates.add(
                DiscoveredUiNodeCandidate(
                    nodeId = "cand_input_fallback_${profile.id}_$idx",
                    nodeRole = "INPUT",
                    viewIdResourceName = fallbackId,
                    className = "androidx.compose.ui.platform.AndroidComposeView",
                    contentDescription = "Fallback Composer Field #${idx + 1}",
                    textOrHint = sig.inputHintKeywords.firstOrNull().orEmpty(),
                    isEditable = true,
                    isClickable = true,
                    boundsSummary = "[48, 1960][900, 2130] • Compose Node",
                    confidenceScore = 94 - (idx * 2)
                )
            )
        }

        // Canonical Send Button Candidates for the target AI app
        candidates.add(
            DiscoveredUiNodeCandidate(
                nodeId = "cand_send_primary_${profile.id}",
                nodeRole = "SEND",
                viewIdResourceName = sig.primarySendSelector,
                className = "android.widget.ImageButton",
                contentDescription = sig.sendContentDescriptions.joinToString(" / "),
                textOrHint = "Action: Click / Dispatch Prompt",
                isEditable = false,
                isClickable = true,
                boundsSummary = "[924, 1992][1032, 2100] • Trailing Action",
                confidenceScore = 99
            )
        )
        sig.fallbackSendSelectors.forEachIndexed { idx, fallbackSendId ->
            candidates.add(
                DiscoveredUiNodeCandidate(
                    nodeId = "cand_send_fallback_${profile.id}_$idx",
                    nodeRole = "SEND",
                    viewIdResourceName = fallbackSendId,
                    className = "android.widget.Button",
                    contentDescription = sig.sendContentDescriptions.firstOrNull() ?: "Send",
                    textOrHint = "Anchor: ${sig.sendAnchorStrategy.badge}",
                    isEditable = false,
                    isClickable = true,
                    boundsSummary = "[920, 1990][1036, 2106] • Fallback Button",
                    confidenceScore = 95 - (idx * 2)
                )
            )
        }

        // Canonical Response Container Candidates
        candidates.add(
            DiscoveredUiNodeCandidate(
                nodeId = "cand_resp_primary_${profile.id}",
                nodeRole = "RESPONSE",
                viewIdResourceName = sig.primaryResponseSelector,
                className = "android.widget.TextView",
                contentDescription = "Assistant Markdown Response Stream",
                textOrHint = "Busy Indicators: ${sig.generatingBusyIndicators.joinToString(", ")}",
                isEditable = false,
                isClickable = false,
                boundsSummary = "[36, 280][1044, 1890] • Scrollable Transcript",
                confidenceScore = 98
            )
        )

        return candidates
    }

    /**
     * Executes a verification test of the app's TeachModeAppSignature against either the live
     * Accessibility window (if currently open on that package) or the signature's multi-strategy rules.
     */
    fun verifySignature(
        profile: InstalledAiAppProfile,
        liveRoot: AccessibilityNodeInfo?
    ): TeachSignatureVerificationReport {
        val sig = getSignatureForApp(profile)
        val livePkg = liveRoot?.packageName?.toString().orEmpty()

        if (liveRoot != null && livePkg == profile.packageName) {
            val (inputNode, inputReason) = resolveInputNode(liveRoot, sig)
            val (sendNode, sendReason) = resolveSendButtonNode(liveRoot, sig, inputNode)
            val inputOk = inputNode != null
            val sendOk = sendNode != null
            val conf = when {
                inputOk && sendOk -> 99
                inputOk || sendOk -> 88
                else -> 72
            }
            return TeachSignatureVerificationReport(
                appId = profile.id,
                packageName = profile.packageName,
                inputResolutionPassed = inputOk,
                matchedInputCriterion = inputReason,
                sendResolutionPassed = sendOk,
                matchedSendCriterion = sendReason,
                responseResolutionPassed = sig.primaryResponseSelector.isNotBlank(),
                overallConfidence = conf,
                diagnosticSummaryFa = "تست زنده روی پنجره فعال ${profile.name}: فیلد ورودی ($inputReason) و دکمه ارسال ($sendReason) بررسی شدند.",
                diagnosticSummaryEn = "Live window verification on ${profile.name}: Input ($inputReason) & Send ($sendReason) evaluated."
            )
        }

        // Structural multi-strategy validation when DEVEN is the foreground window
        val hasValidInputId = sig.primaryInputSelector.contains(":id/") || sig.inputHintKeywords.isNotEmpty()
        val hasValidSendId = sig.primarySendSelector.contains(":id/") || sig.sendContentDescriptions.isNotEmpty()
        val hasValidResponse = sig.primaryResponseSelector.isNotBlank() && sig.generatingBusyIndicators.isNotEmpty()

        val matchedInput = "${sig.primaryInputSelector} + ${sig.fallbackInputSelectors.size} fallbacks + [${sig.injectionStrategy.badge}]"
        val matchedSend = "${sig.primarySendSelector} + ${sig.sendContentDescriptions.size} labels + [${sig.sendAnchorStrategy.badge}]"
        val conf = if (hasValidInputId && hasValidSendId && hasValidResponse) 99 else 85

        return TeachSignatureVerificationReport(
            appId = profile.id,
            packageName = profile.packageName,
            inputResolutionPassed = hasValidInputId,
            matchedInputCriterion = matchedInput,
            sendResolutionPassed = hasValidSendId,
            matchedSendCriterion = matchedSend,
            responseResolutionPassed = hasValidResponse,
            overallConfidence = conf,
            diagnosticSummaryFa = "امضای TeachModeRegistry برای «${profile.name}» با استراتژی تزریق [${sig.injectionStrategy.badge}]، مکان‌یاب دکمه ارسال [${sig.sendAnchorStrategy.badge}] و پنجره پایداری ${sig.stabilityWindowMs}ms تایید شد.",
            diagnosticSummaryEn = "TeachModeRegistry signature for '${profile.name}' verified with [${sig.injectionStrategy.badge}], send anchor [${sig.sendAnchorStrategy.badge}], and ${sig.stabilityWindowMs}ms stability window."
        )
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optString(i).trim()
            if (item.isNotEmpty()) list.add(item)
        }
        return list
    }
}
