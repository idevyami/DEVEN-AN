package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import com.example.models.AiImageAspectRatioOption
import com.example.models.ConsoleDocumentKind
import com.example.models.KnowledgeGraphAutoLinkSuggestion
import com.example.models.ObsidianVaultNote
import com.example.models.PendingConsoleDocument
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import com.example.models.DevenDateFormats
import java.util.Locale

private const val W14_AI_TAG = "GeminiImageDocService"

const val GEMINI_IMAGE_GEN_MODEL = "gemini-nano-banana-2.1"
const val GEMINI_IMAGE_GEN_TIMEOUT_MS = 60_000L
const val MAX_PDF_ATTACHMENT_BYTES = 12 * 1024 * 1024L // 12 MB client guard (below 20 MB inline limit)
const val MAX_TEXT_ATTACHMENT_BYTES = 512 * 1024L      // 512 KB client guard for code/text
const val MAX_TEXT_ATTACHMENT_CHARS = 36_000

data class GeneratedImageOutput(
    val bitmap: Bitmap,
    val modelUsed: String = GEMINI_IMAGE_GEN_MODEL,
    val latencyMs: Long = 0L
)

data class KnowledgeGraphAutoLinkResult(
    val suggestions: List<KnowledgeGraphAutoLinkSuggestion>,
    val modelUsed: String = GEMINI_4_PRIMARY_MODEL,
    val usedFallback: Boolean = false,
    val latencyMs: Long = 0L
)

interface GeminiImageGeneratorGateway {
    suspend fun generateOrEditImage(
        prompt: String,
        aspectRatio: AiImageAspectRatioOption,
        sourceBitmap: Bitmap?,
        isPersian: Boolean
    ): Result<GeneratedImageOutput>
}

interface KnowledgeGraphAutoLinkerGateway {
    suspend fun discoverSemanticLinks(
        notes: List<ObsidianVaultNote>,
        isPersian: Boolean
    ): Result<KnowledgeGraphAutoLinkResult>
}

/**
 * Real Firebase AI Logic runtime image generator & editor powered by `gemini-nano-banana-2.1`.
 * Enforces a realistic 60-second timeout and strict mock ban (never renders procedural Canvas drawings on error).
 */
class FirebaseGeminiImageGenerator : GeminiImageGeneratorGateway {

    override suspend fun generateOrEditImage(
        prompt: String,
        aspectRatio: AiImageAspectRatioOption,
        sourceBitmap: Bitmap?,
        isPersian: Boolean
    ): Result<GeneratedImageOutput> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(
                IllegalArgumentException(
                    if (isPersian) "لطفاً توضیح یا دستور تصویر را وارد کنید."
                    else "Please enter an image prompt or edit instruction."
                )
            )
        }
        val startedMs = System.currentTimeMillis()
        val sdkRatio = when (aspectRatio) {
            AiImageAspectRatioOption.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
            AiImageAspectRatioOption.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
            AiImageAspectRatioOption.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
            AiImageAspectRatioOption.CLASSIC_4_3 -> AspectRatio.LANDSCAPE_4x3
        }
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(sdkRatio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val model = Firebase.ai.generativeModel(
            modelName = GEMINI_IMAGE_GEN_MODEL,
            generationConfig = config
        )
        return try {
            val bitmap = withTimeout(GEMINI_IMAGE_GEN_TIMEOUT_MS) {
                val response = if (sourceBitmap != null) {
                    model.generateContent(
                        content {
                            image(sourceBitmap)
                            text(cleanPrompt)
                        }
                    )
                } else {
                    model.generateContent(cleanPrompt)
                }
                response.candidates.firstOrNull()
                    ?.content
                    ?.parts
                    ?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }
            if (bitmap == null) {
                Result.failure(
                    IllegalStateException(
                        if (isPersian) "مدل تصویری برنگرداند. لطفاً پرامپت را شفاف‌تر کرده و دوباره تلاش کنید."
                        else "No image was returned by $GEMINI_IMAGE_GEN_MODEL. Try refining your prompt."
                    )
                )
            } else {
                Result.success(
                    GeneratedImageOutput(
                        bitmap = bitmap,
                        modelUsed = GEMINI_IMAGE_GEN_MODEL,
                        latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(
                IllegalStateException(
                    if (isPersian) "زمان تولید تصویر به پایان رسید (۶۰ ثانیه). اتصال را بررسی و دوباره تلاش کنید."
                    else "Image generation timed out after 60 seconds. Check connectivity and retry."
                )
            )
        } catch (e: QuotaExceededException) {
            Result.failure(
                IllegalStateException(
                    if (isPersian) "سهمیه تولید تصویر تکمیل شده یا پروژه Firebase نیازمند فعال‌سازی طرح Blaze است."
                    else "Image generation quota exceeded or Firebase Blaze billing plan is required."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(W14_AI_TAG, "Live image generation failed", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
            Result.failure(
                IllegalStateException(
                    detail ?: if (isPersian) {
                        "تولید تصویر زنده با $GEMINI_IMAGE_GEN_MODEL ناموفق بود."
                    } else {
                        "Live image generation failed on $GEMINI_IMAGE_GEN_MODEL."
                    }
                )
            )
        }
    }
}

/**
 * Live Gemini 4 structured JSON knowledge-graph auto-linker that discovers semantic
 * [[WikiLinks]] strictly between existing notes in the Obsidian Vault.
 */
class GeminiKnowledgeGraphAutoLinker : KnowledgeGraphAutoLinkerGateway {

    private val autoLinkSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "links" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sourceNoteId" to Schema.string(description = "Exact id of the source note from the provided catalog"),
                            "targetNoteTitle" to Schema.string(description = "Exact title of the target note from the provided catalog"),
                            "rationale" to Schema.string(description = "Short 1-sentence reason why these two notes are semantically connected")
                        )
                    ),
                    description = "Up to 12 high-value missing semantic links between existing vault notes"
                )
            )
        )
    }

    override suspend fun discoverSemanticLinks(
        notes: List<ObsidianVaultNote>,
        isPersian: Boolean
    ): Result<KnowledgeGraphAutoLinkResult> {
        if (notes.size < 2) {
            return Result.failure(
                IllegalArgumentException(
                    if (isPersian) "برای اتصال خودکار گراف، حداقل ۲ یادداشت در خزانه لازم است."
                    else "At least 2 notes in the vault are required for AI auto-linking."
                )
            )
        }
        val catalog = notes.take(24).joinToString("\n\n") { note ->
            val existingLinks = note.wikiLinks.joinToString(", ").ifBlank { "(none)" }
            val tags = note.tags.joinToString(" ").ifBlank { "(none)" }
            """
            - id: ${note.id}
              title: ${note.title}
              folder: ${note.folder}
              tags: $tags
              existingLinks: $existingLinks
              excerpt: ${note.markdownBody.replace("\n", " ").trim().take(260)}
            """.trimIndent()
        }
        val langHint = if (isPersian) {
            "Write each rationale concisely in Persian (فارسی), while keeping sourceNoteId and targetNoteTitle EXACTLY matching the catalog."
        } else {
            "Write each rationale concisely in English, while keeping sourceNoteId and targetNoteTitle EXACTLY matching the catalog."
        }
        val prompt = """
            You are the DEVEN Knowledge Graph Architect.
            Inspect the Obsidian Vault note catalog below and discover genuine, high-signal semantic connections that are NOT already present in existingLinks.
            Rules:
            1. Never link a note to itself.
            2. sourceNoteId MUST be an exact id from the catalog.
            3. targetNoteTitle MUST be an exact title from the catalog.
            4. Return only meaningful architectural, conceptual, or workflow connections (max 12 links).
            $langHint

            === VAULT NOTE CATALOG ===
            $catalog
        """.trimIndent()

        return try {
            val exec = Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
                schema = autoLinkSchema,
                prompt = prompt,
                maxOutputTokens = 3072
            ).getOrElse { return Result.failure(it) }

            val noteById = notes.associateBy { it.id }
            val noteByLowerTitle = notes.associateBy { it.title.trim().lowercase(Locale.ROOT) }
            val json = JSONObject(exec.text)
            val arr = json.optJSONArray("links")
            val seenPairs = mutableSetOf<String>()
            val verifiedSuggestions = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val srcId = obj.optString("sourceNoteId").trim()
                        val rawTarget = obj.optString("targetNoteTitle").trim()
                            .removePrefix("[[")
                            .removeSuffix("]]")
                            .trim()
                        val srcNote = noteById[srcId] ?: continue
                        val targetNote = noteByLowerTitle[rawTarget.lowercase(Locale.ROOT)] ?: continue
                        if (srcNote.id == targetNote.id) continue
                        val wikiTag = "[[${targetNote.title}]]"
                        val alreadyLinked = srcNote.wikiLinks.any {
                            it.trim().equals(wikiTag, ignoreCase = true) ||
                                it.removePrefix("[[").removeSuffix("]]").trim()
                                    .equals(targetNote.title.trim(), ignoreCase = true)
                        }
                        if (alreadyLinked) continue
                        val pairKey = "${srcNote.id}->${targetNote.id}"
                        if (!seenPairs.add(pairKey)) continue
                        add(
                            KnowledgeGraphAutoLinkSuggestion(
                                sourceNoteId = srcNote.id,
                                sourceTitle = srcNote.title,
                                targetTitle = targetNote.title,
                                wikiLinkTag = wikiTag,
                                rationale = obj.optString("rationale").trim()
                            )
                        )
                    }
                }
            }
            Result.success(
                KnowledgeGraphAutoLinkResult(
                    suggestions = verifiedSuggestions,
                    modelUsed = exec.modelUsed,
                    usedFallback = exec.usedFallback,
                    latencyMs = exec.latencyMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(W14_AI_TAG, "Knowledge Graph AI auto-link failed", e)
            Result.failure(e)
        }
    }
}

/**
 * Helper for zero-permission SAF document reading (PDF & code/text files),
 * live Gemini 4 document streaming, and saving/sharing generated AI images via FileProvider.
 */
object GeminiDocumentAndImageHelper {

    fun streamConsoleDocumentChat(
        userMessage: String,
        document: PendingConsoleDocument,
        recentHistory: List<Pair<Boolean, String>>,
        workspaceContext: String,
        isPersian: Boolean
    ): Flow<ConsoleChatStreamEvent> = flow {
        val langRule = if (isPersian) {
            "Respond in clear, natural, modern Persian (فارسی) unless the user asks in English. Use crisp Markdown."
        } else {
            "Respond in clear, concise technical English unless the user asks in Persian. Use crisp Markdown."
        }
        val historyBlock = recentHistory
            .takeLast(6)
            .joinToString("\n") { (isUser, body) ->
                val role = if (isUser) "User" else "Assistant"
                "$role: ${body.trim().take(360)}"
            }
            .ifBlank { "(New conversation thread)" }

        val effectivePrompt = userMessage.trim().ifBlank {
            if (isPersian) {
                when (document.kind) {
                    ConsoleDocumentKind.PDF ->
                        "این فایل PDF پیوست‌شده را به دقت تحلیل کن، خلاصه اجرایی، نکات کلیدی و اقدامات پیشنهادی را استخراج کن."
                    ConsoleDocumentKind.CODE_OR_TEXT ->
                        "این فایل کد/متن پیوست‌شده را بررسی کن، ساختار، باگ‌ها یا نکات مهم آن را توضیح بده و بهبودهای پیشنهادی را فهرست کن."
                }
            } else {
                when (document.kind) {
                    ConsoleDocumentKind.PDF ->
                        "Thoroughly analyze this attached PDF document and provide an executive summary, key takeaways, and recommended next actions."
                    ConsoleDocumentKind.CODE_OR_TEXT ->
                        "Review this attached code/text file, explain its structure, highlight any bugs or risks, and suggest concrete improvements."
                }
            }
        }

        try {
            val result = if (document.kind == ConsoleDocumentKind.PDF && document.pdfBytes != null) {
                val promptHeader = buildString {
                    appendLine("You are DEVEN, an expert multimodal document analyst powered by Gemini 4.")
                    appendLine(langRule)
                    appendLine("Attached PDF file: ${document.fileName} (${document.estimatedKb} KB)")
                    appendLine()
                    appendLine("=== ACTIVE WORKSPACE CONTEXT ===")
                    appendLine(workspaceContext.take(1500))
                    appendLine()
                    appendLine("=== RECENT CONVERSATION HISTORY ===")
                    appendLine(historyBlock)
                    appendLine()
                    appendLine("=== USER REQUEST ABOUT ATTACHED PDF ===")
                    appendLine(effectivePrompt)
                }
                val payload = content {
                    inlineData(document.pdfBytes, "application/pdf")
                    text(promptHeader)
                }
                Gemini4FailoverExecutor.generateMultimodalTextWithFailover(
                    content = payload,
                    maxOutputTokens = 4096,
                    onPrimaryChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) },
                    onFallbackChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) }
                )
            } else {
                val textBody = document.textContent.orEmpty().take(MAX_TEXT_ATTACHMENT_CHARS)
                val truncNote = if (document.isTruncated) {
                    "\n[Note: File was truncated to the first $MAX_TEXT_ATTACHMENT_CHARS characters for low-latency analysis.]"
                } else ""
                val composed = buildString {
                    appendLine("You are DEVEN, a senior software engineer & document analyst powered by Gemini 4.")
                    appendLine(langRule)
                    appendLine("Attached file: ${document.fileName} (${document.mimeType}, ${document.estimatedKb} KB)$truncNote")
                    appendLine()
                    appendLine("=== ATTACHED FILE CONTENT ===")
                    appendLine("```")
                    appendLine(textBody)
                    appendLine("```")
                    appendLine()
                    appendLine("=== ACTIVE WORKSPACE CONTEXT ===")
                    appendLine(workspaceContext.take(1400))
                    appendLine()
                    appendLine("=== RECENT CONVERSATION HISTORY ===")
                    appendLine(historyBlock)
                    appendLine()
                    appendLine("=== USER REQUEST ===")
                    appendLine(effectivePrompt)
                }
                Gemini4FailoverExecutor.generateTextWithFailover(
                    prompt = composed,
                    maxOutputTokens = 4096,
                    onPrimaryChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) },
                    onFallbackChunk = { acc -> emit(ConsoleChatStreamEvent.Chunk(acc)) }
                )
            }

            result.fold(
                onSuccess = { exec ->
                    emit(
                        ConsoleChatStreamEvent.Completed(
                            fullText = exec.text,
                            modelUsed = exec.modelUsed,
                            latencyMs = exec.latencyMs,
                            usedFallback = exec.usedFallback
                        )
                    )
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isPersian) {
                        "تحلیل زنده فایل پیوست‌شده با Gemini 4 ناموفق بود."
                    } else {
                        "Live Gemini 4 analysis of attached document failed."
                    }
                    emit(ConsoleChatStreamEvent.Failed(msg))
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(W14_AI_TAG, "Document multimodal stream failed", e)
            emit(
                ConsoleChatStreamEvent.Failed(
                    e.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isPersian) {
                        "خطا در تحلیل فایل پیوست‌شده با Gemini 4."
                    } else {
                        "Failed to analyze attached document with Gemini 4."
                    }
                )
            )
        }
    }

    /**
     * Reads a document picked via Android Storage Access Framework (`OpenDocument`)
     * on Dispatchers.IO with strict size bounds (zero broad storage permissions).
     */
    suspend fun readDocumentFromUri(
        context: Context,
        uri: Uri,
        isPersian: Boolean
    ): Result<PendingConsoleDocument> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "document"
            var reportedSize = -1L
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                reportedSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }
            }
            val rawMime = resolver.getType(uri).orEmpty().ifBlank { inferMimeFromFileName(displayName) }
            val isPdf = rawMime.equals("application/pdf", ignoreCase = true) ||
                displayName.lowercase(Locale.ROOT).endsWith(".pdf")

            val maxAllowed = if (isPdf) MAX_PDF_ATTACHMENT_BYTES else MAX_TEXT_ATTACHMENT_BYTES
            if (reportedSize > maxAllowed) {
                val limitLabel = if (isPdf) "12 MB" else "512 KB"
                return@withContext Result.failure(
                    IllegalArgumentException(
                        if (isPersian) "حجم فایل «$displayName» از سقف مجاز ($limitLabel) بیشتر است."
                        else "File '$displayName' exceeds the $limitLabel attachment limit."
                    )
                )
            }

            val bytes = resolver.openInputStream(uri)?.use { stream ->
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > maxAllowed) {
                        val limitLabel = if (isPdf) "12 MB" else "512 KB"
                        return@withContext Result.failure(
                            IllegalArgumentException(
                                if (isPersian) "حجم فایل «$displayName» از سقف مجاز ($limitLabel) بیشتر است."
                                else "File '$displayName' exceeds the $limitLabel attachment limit."
                            )
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(
                IllegalStateException(
                    if (isPersian) "خواندن محتوای فایل انتخاب‌شده ممکن نشد."
                    else "Could not open selected document."
                )
            )

            if (bytes.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        if (isPersian) "فایل «$displayName» خالی است."
                        else "File '$displayName' is empty."
                    )
                )
            }

            if (isPdf) {
                Result.success(
                    PendingConsoleDocument(
                        uri = uri,
                        fileName = displayName.take(64),
                        mimeType = "application/pdf",
                        sizeBytes = bytes.size.toLong(),
                        kind = ConsoleDocumentKind.PDF,
                        pdfBytes = bytes,
                        textContent = null,
                        isTruncated = false
                    )
                )
            } else {
                val decoded = String(bytes, Charsets.UTF_8)
                val truncated = decoded.length > MAX_TEXT_ATTACHMENT_CHARS
                Result.success(
                    PendingConsoleDocument(
                        uri = uri,
                        fileName = displayName.take(64),
                        mimeType = rawMime.ifBlank { "text/plain" },
                        sizeBytes = bytes.size.toLong(),
                        kind = ConsoleDocumentKind.CODE_OR_TEXT,
                        pdfBytes = null,
                        textContent = if (truncated) decoded.take(MAX_TEXT_ATTACHMENT_CHARS) else decoded,
                        isTruncated = truncated
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(W14_AI_TAG, "Failed reading picked document", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isPersian) {
                        "خطا در بارگذاری فایل پیوست."
                    } else {
                        "Failed to load attached document."
                    }
                )
            )
        }
    }

    private fun inferMimeFromFileName(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".json") -> "application/json"
            lower.endsWith(".md") -> "text/markdown"
            lower.endsWith(".xml") -> "application/xml"
            lower.endsWith(".kt") || lower.endsWith(".java") || lower.endsWith(".py") ||
                lower.endsWith(".ts") || lower.endsWith(".tsx") || lower.endsWith(".js") ||
                lower.endsWith(".yaml") || lower.endsWith(".yml") || lower.endsWith(".txt") -> "text/plain"
            else -> "text/plain"
        }
    }

    /**
     * Saves a generated AI Bitmap as a PNG inside cacheDir/exports for FileProvider sharing.
     */
    suspend fun saveBitmapToExportCache(context: Context, bitmap: Bitmap): File? = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = DevenDateFormats.nowCompactFileStamp()
            val outFile = File(exportDir, "deven_ai_image_$stamp.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
                fos.flush()
            }
            outFile
        }.getOrNull()
    }

    fun shareSavedImageFile(context: Context, filePath: String, promptCaption: String, isPersian: Boolean): Boolean {
        val file = File(filePath)
        if (!file.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, promptCaption.take(240))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                intent,
                if (isPersian) "اشتراک‌گذاری تصویر هوش مصنوعی" else "Share AI Generated Image"
            )
            if (context !is Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
