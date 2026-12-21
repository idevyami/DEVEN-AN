package com.example.nativeops

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.DevenPersistenceManager
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

private const val TTS_TAG = "DevenTtsController"

object DevenTtsSanitizer {
    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val codeFenceRegex = Regex("```[\\s\\S]*?```")
    private val markdownSymbolsRegex = Regex("[#*`>_~\\[\\]]+")
    private val multiWhitespaceRegex = Regex("\\s+")

    fun stripMarkdownForSpeech(raw: String, maxChars: Int = 1400): String {
        val withoutFences = codeFenceRegex.replace(raw, " ")
        val withoutLinks = markdownLinkRegex.replace(withoutFences, "$1")
        val withoutSymbols = markdownSymbolsRegex.replace(withoutLinks, " ")
        return multiWhitespaceRegex.replace(withoutSymbols, " ").trim().take(maxChars)
    }

    fun detectLocaleTag(cleanText: String, preferPersian: Boolean): String {
        var persianChars = 0
        var latinChars = 0
        for (ch in cleanText) {
            when {
                ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' -> persianChars++
                ch in 'A'..'Z' || ch in 'a'..'z' -> latinChars++
            }
        }
        val totalLetters = persianChars + latinChars
        if (totalLetters == 0) return if (preferPersian) "fa-IR" else "en-US"
        val persianRatio = persianChars.toFloat() / totalLetters.toFloat()
        return when {
            persianRatio >= 0.20f -> "fa-IR"
            latinChars > 0 -> "en-US"
            else -> if (preferPersian) "fa-IR" else "en-US"
        }
    }
}

interface DevenTtsSpeaker {
    fun speak(
        rawText: String,
        preferPersian: Boolean,
        onStarted: (resolvedLocaleTag: String, cleanPreview: String) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    )

    fun stop()

    fun release()
}

/**
 * Lifecycle-managed Android TextToSpeech controller with automatic Persian/English detection,
 * pending-init queuing, and UtteranceProgressListener synchronization so Compose UI accurately
 * tracks active speech state and resets cleanly on utterance completion or ViewModel teardown.
 */
class AndroidDevenTtsController(
    private val contextProvider: () -> Context? = { DevenPersistenceManager.safeAppContext() }
) : DevenTtsSpeaker {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lifecycleGeneration = AtomicInteger(0)
    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var isInitialized = false
    @Volatile
    private var isInitializing = false

    private data class PendingUtterance(
        val cleanText: String,
        val localeTag: String,
        val onStarted: (String, String) -> Unit,
        val onCompleted: () -> Unit,
        val onError: (String) -> Unit
    )

    @Volatile
    private var pendingUtterance: PendingUtterance? = null
    @Volatile
    private var activeCompletedCallback: (() -> Unit)? = null
    @Volatile
    private var activeErrorCallback: ((String) -> Unit)? = null

    private fun postMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    override fun speak(
        rawText: String,
        preferPersian: Boolean,
        onStarted: (resolvedLocaleTag: String, cleanPreview: String) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanText = DevenTtsSanitizer.stripMarkdownForSpeech(rawText)
        if (cleanText.isBlank()) {
            onError(
                if (preferPersian) "متنی برای خواندن صوتی وجود ندارد."
                else "No readable text available for Text-to-Speech."
            )
            return
        }

        val localeTag = DevenTtsSanitizer.detectLocaleTag(cleanText, preferPersian)
        val preview = cleanText.take(90)

        val ctx = contextProvider()?.applicationContext
        if (ctx == null) {
            // Headless / JVM fallback where Android Context is unavailable
            onStarted(localeTag, preview)
            return
        }

        if (tts != null && isInitialized) {
            speakNow(cleanText, localeTag, onStarted, onCompleted, onError)
            return
        }

        // Queue utterance & notify UI immediately while Android TTS engine binds
        pendingUtterance = PendingUtterance(
            cleanText = cleanText,
            localeTag = localeTag,
            onStarted = onStarted,
            onCompleted = onCompleted,
            onError = onError
        )
        onStarted(localeTag, preview)

        if (!isInitializing) {
            isInitializing = true
            val initGen = lifecycleGeneration.get()
            var createdEngine: TextToSpeech? = null
            runCatching {
                createdEngine = TextToSpeech(ctx) { status ->
                    if (lifecycleGeneration.get() != initGen) {
                        runCatching { createdEngine?.stop() }
                        runCatching { createdEngine?.shutdown() }
                        return@TextToSpeech
                    }
                    isInitializing = false
                    if (status == TextToSpeech.SUCCESS) {
                        isInitialized = true
                        attachProgressListener()
                        val queued = pendingUtterance
                        pendingUtterance = null
                        if (queued != null) {
                            speakNow(
                                cleanText = queued.cleanText,
                                localeTag = queued.localeTag,
                                onStarted = queued.onStarted,
                                onCompleted = queued.onCompleted,
                                onError = queued.onError
                            )
                        }
                    } else {
                        isInitialized = false
                        val queued = pendingUtterance
                        pendingUtterance = null
                        Log.w(TTS_TAG, "Android TextToSpeech init returned status=$status")
                        queued?.onError?.let { cb ->
                            postMain {
                                cb(
                                    if (preferPersian) "موتور صوتی دستگاه (TTS) در دسترس نیست."
                                    else "Device Text-to-Speech engine is unavailable."
                                )
                            }
                        }
                    }
                }
                if (lifecycleGeneration.get() == initGen) {
                    tts = createdEngine
                } else {
                    runCatching { createdEngine?.shutdown() }
                }
            }.onFailure { err ->
                isInitializing = false
                isInitialized = false
                pendingUtterance = null
                Log.w(TTS_TAG, "TextToSpeech creation failed: ${err.message}")
            }
        }
    }

    private fun attachProgressListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // Already signaled via onStarted
            }

            override fun onDone(utteranceId: String?) {
                val cb = activeCompletedCallback
                activeCompletedCallback = null
                activeErrorCallback = null
                postMain { cb?.invoke() }
            }

            @Deprecated("Deprecated in Android API 21")
            override fun onError(utteranceId: String?) {
                val cb = activeErrorCallback
                activeCompletedCallback = null
                activeErrorCallback = null
                postMain { cb?.invoke("Android TTS playback error") }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                val cb = activeErrorCallback
                activeCompletedCallback = null
                activeErrorCallback = null
                postMain { cb?.invoke("Android TTS playback error ($errorCode)") }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                activeCompletedCallback = null
                activeErrorCallback = null
            }
        })
    }

    private fun speakNow(
        cleanText: String,
        localeTag: String,
        onStarted: (String, String) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ) {
        val engine = tts ?: return
        runCatching {
            val desired = Locale.forLanguageTag(localeTag)
            val availability = engine.setLanguage(desired)
            val resolvedTag = if (
                availability == TextToSpeech.LANG_MISSING_DATA ||
                availability == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                engine.language = Locale.US
                "en-US"
            } else {
                localeTag
            }
            engine.setSpeechRate(1.0f)
            activeCompletedCallback = onCompleted
            activeErrorCallback = onError
            postMain { onStarted(resolvedTag, cleanText.take(90)) }
            val utteranceId = "deven_tts_${UUID.randomUUID()}"
            val speakResult = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (speakResult == TextToSpeech.ERROR) {
                activeCompletedCallback = null
                activeErrorCallback = null
                postMain { onError("Android TTS engine rejected utterance.") }
            }
        }.onFailure { err ->
            activeCompletedCallback = null
            activeErrorCallback = null
            Log.e(TTS_TAG, "TTS speak failed", err)
            postMain { onError(err.localizedMessage ?: "TTS speak error") }
        }
    }

    override fun stop() {
        pendingUtterance = null
        activeCompletedCallback = null
        activeErrorCallback = null
        runCatching { tts?.stop() }
    }

    override fun release() {
        lifecycleGeneration.incrementAndGet()
        stop()
        val engine = tts
        tts = null
        isInitialized = false
        isInitializing = false
        runCatching { engine?.shutdown() }
    }
}
