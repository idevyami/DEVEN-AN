package com.example.nativeops

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "VoiceCopilotEngine"

enum class VoiceCommandIntentType(
    val labelFa: String,
    val labelEn: String
) {
    RUN_OMNI_SYNC("اجرای همگام‌سازی ۱۰ زیرسیستم", "Run 10-Subsystem Omni-Sync"),
    EMERGENCY_KILL_SWITCH("توقف اضطراری (Kill-Switch)", "Emergency Kill-Switch"),
    SET_STEROIDS_GOAL("ثبت هدف جدید استروئید AI", "Set Steroids Master Goal"),
    ASK_GEMINI_COUNCIL("پرسش زنده از Gemini و شورا", "Ask Live Gemini Council"),
    OPEN_OBSIDIAN_VAULT("باز کردن خزانه Obsidian", "Open Obsidian Vault"),
    TOGGLE_LANGUAGE("تغییر زبان فارسی/انگلیسی", "Toggle FA/EN Language"),
    START_RECORD_SKILL("شروع ضبط مهارت جدید", "Start Recording New Skill"),
    RUN_RECORDED_SKILL("اجرای مهارت ضبط‌شده", "Run Recorded Skill")
}

data class ParsedVoiceCommand(
    val intentType: VoiceCommandIntentType,
    val rawTranscript: String,
    val extractedPayload: String
)

data class VoiceCopilotUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val voiceLocaleTag: String = "fa-IR",
    val partialTranscript: String = "",
    val lastFinalTranscript: String = "",
    val lastDetectedCommand: ParsedVoiceCommand? = null,
    val lastSpokenReply: String = "",
    val permissionMissing: Boolean = false,
    val errorMessage: String? = null
)

object VoiceCommandRouter {
    fun parseTranscript(transcript: String): ParsedVoiceCommand {
        val cleaned = transcript.trim()
        val lower = cleaned.lowercase(Locale.ROOT)
        return when {
            lower.contains("توقف اضطراری") || lower.contains("kill switch") ||
                lower.contains("emergency stop") || lower.contains("استاپ") ||
                lower.contains("متوقف کن") ->
                ParsedVoiceCommand(VoiceCommandIntentType.EMERGENCY_KILL_SWITCH, cleaned, cleaned)

            lower.contains("ضبط مهارت") || lower.contains("ساخت مهارت") ||
                lower.contains("record skill") || lower.contains("new skill") ->
                ParsedVoiceCommand(VoiceCommandIntentType.START_RECORD_SKILL, cleaned, cleaned)

            lower.startsWith("اجرای مهارت") || lower.contains("اجرا کن مهارت") ||
                lower.startsWith("مهارت ") || lower.startsWith("run skill") ||
                lower.contains("execute skill") -> {
                val payload = cleaned
                    .replace(
                        Regex("^(اجرای مهارت|اجرا کن مهارت|مهارت|run skill|execute skill)\\s*[:：]?\\s*", RegexOption.IGNORE_CASE),
                        ""
                    )
                    .trim(':', ' ', '‌')
                    .ifBlank { cleaned }
                ParsedVoiceCommand(VoiceCommandIntentType.RUN_RECORDED_SKILL, cleaned, payload)
            }

            lower.startsWith("هدف") || lower.contains("هدف جدید") ||
                lower.startsWith("goal ") || lower.startsWith("set goal") ||
                lower.contains("set goal ") -> {
                val payload = cleaned
                    .replace(Regex("^(هدف جدید|هدف|set goal|goal)\\s*[:：]?\\s*", RegexOption.IGNORE_CASE), "")
                    .trim(':', ' ', '‌')
                    .ifBlank { cleaned }
                ParsedVoiceCommand(VoiceCommandIntentType.SET_STEROIDS_GOAL, cleaned, payload)
            }

            lower.contains("همگام") || lower.contains("بهینه") ||
                lower.contains("omni sync") || lower.contains("vacuum") ||
                lower.contains("سینک") || lower.contains("sync all") ->
                ParsedVoiceCommand(VoiceCommandIntentType.RUN_OMNI_SYNC, cleaned, cleaned)

            lower.contains("خزانه") || lower.contains("ابسیدین") ||
                lower.contains("obsidian") || lower.contains("open vault") ->
                ParsedVoiceCommand(VoiceCommandIntentType.OPEN_OBSIDIAN_VAULT, cleaned, cleaned)

            lower.contains("تغییر زبان") || lower.contains("switch language") ||
                lower.contains("english mode") || lower.contains("فارسی کن") ->
                ParsedVoiceCommand(VoiceCommandIntentType.TOGGLE_LANGUAGE, cleaned, cleaned)

            else ->
                ParsedVoiceCommand(VoiceCommandIntentType.ASK_GEMINI_COUNCIL, cleaned, cleaned)
        }
    }
}

/**
 * On-device Android SpeechRecognizer + TextToSpeech controller for hands-free bilingual dictation
 * and spoken Council / Omni-Sync responses.
 */
class AndroidVoiceCopilotController(
    context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val lifecycleGeneration = AtomicInteger(0)
    @Volatile
    private var speechRecognizer: SpeechRecognizer? = null
    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false

    init {
        val initGen = lifecycleGeneration.get()
        var createdEngine: TextToSpeech? = null
        runCatching {
            createdEngine = TextToSpeech(appContext) { status ->
                if (lifecycleGeneration.get() != initGen) {
                    runCatching { createdEngine?.stop() }
                    runCatching { createdEngine?.shutdown() }
                    return@TextToSpeech
                }
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    createdEngine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            onSpeakingChanged(true)
                        }

                        override fun onDone(utteranceId: String?) {
                            onSpeakingChanged(false)
                        }

                        @Deprecated("Deprecated in API 21")
                        override fun onError(utteranceId: String?) {
                            onSpeakingChanged(false)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            onSpeakingChanged(false)
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            onSpeakingChanged(false)
                        }
                    })
                }
            }
            if (lifecycleGeneration.get() == initGen) {
                tts = createdEngine
            } else {
                runCatching { createdEngine?.shutdown() }
            }
        }.onFailure {
            Log.w(TAG, "TTS unavailable in current environment: ${it.message}")
        }
    }

    fun startListening(localeTag: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError(
                if (localeTag.startsWith("fa")) {
                    "موتور تشخیص گفتار اندروید روی این دستگاه در دسترس نیست."
                } else {
                    "Android SpeechRecognizer is not available on this device."
                }
            )
            return
        }
        stopSpeaking()
        runCatching {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    onListeningChanged(false)
                }

                override fun onError(error: Int) {
                    onListeningChanged(false)
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            if (localeTag.startsWith("fa")) "گفتاری تشخیص داده نشد؛ دوباره تلاش کنید."
                            else "No speech recognized. Please try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            if (localeTag.startsWith("fa")) "زمانی برای گفتار دریافت نشد."
                            else "Speech input timed out."
                        else -> "Speech recognition error ($error)"
                    }
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    onListeningChanged(false)
                    val best = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                        .trim()
                    if (best.isNotEmpty()) {
                        onFinalResult(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                        .trim()
                    if (partial.isNotEmpty()) {
                        onPartialResult(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer = recognizer
            recognizer.startListening(intent)
        }.onFailure { e ->
            onListeningChanged(false)
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            onError(e.localizedMessage ?: "Failed to start voice recognition")
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        onListeningChanged(false)
    }

    fun speak(text: String, localeTag: String) {
        val cleanText = text.replace(Regex("[#*`\\[\\]]"), "").trim().take(1200)
        if (cleanText.isEmpty()) return
        val engine = tts
        if (engine == null || !ttsReady) {
            onSpeakingChanged(false)
            return
        }
        runCatching {
            val locale = Locale.forLanguageTag(localeTag)
            val result = engine.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale.US
            }
            onSpeakingChanged(true)
            engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "deven_voice_reply")
        }.onFailure {
            onSpeakingChanged(false)
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        onSpeakingChanged(false)
    }

    fun release() {
        lifecycleGeneration.incrementAndGet()
        ttsReady = false
        val sr = speechRecognizer
        speechRecognizer = null
        runCatching { sr?.destroy() }
        val engine = tts
        tts = null
        runCatching {
            engine?.stop()
            engine?.shutdown()
        }
    }
}
