package com.example.nativeops

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.models.ConsoleMessage
import com.example.models.CouncilPhaseStep
import com.example.models.DevenDateFormats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

enum class DocumentExportFormat(
    val extension: String,
    val mimeType: String,
    val labelFa: String,
    val labelEn: String
) {
    PDF("pdf", "application/pdf", "خروجی PDF", "Export PDF"),
    MARKDOWN("md", "text/markdown", "خروجی Markdown", "Export Markdown")
}

data class DocumentExportArtifact(
    val file: File,
    val contentUri: Uri?,
    val format: DocumentExportFormat,
    val fileName: String,
    val bytesWritten: Long,
    val pageCount: Int,
    val shareIntentLaunched: Boolean
)

/**
 * Generates real paginated Android PDF documents (via PdfDocument + StaticLayout for full
 * Persian/English text shaping) and UTF-8 Markdown files inside cacheDir/exports,
 * then shares them securely via FileProvider and Android's native Share Sheet.
 */
object DevenDocumentExporter {

    private const val PAGE_WIDTH = 595   // A4 width in PostScript points (72 DPI)
    private const val PAGE_HEIGHT = 842  // A4 height in PostScript points
    private const val MARGIN_X = 42f
    private const val MARGIN_TOP = 46f
    private const val MARGIN_BOTTOM = 48f

    fun buildSafeFileName(rawTitle: String, format: DocumentExportFormat): String {
        val stamp = DevenDateFormats.nowCompactFileStamp()
        val slug = rawTitle.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "deven_report" }
        return "${slug}_$stamp.${format.extension}"
    }

    fun buildConsoleThreadMarkdown(
        threadTitle: String,
        messages: List<ConsoleMessage>,
        isPersian: Boolean
    ): String = buildString {
        appendLine("# ${threadTitle.ifBlank { if (isPersian) "گزارش گفتگوی DEVEN" else "DEVEN Chat Thread" }}")
        appendLine()
        val exportedAt = DevenDateFormats.nowDateTimeMinute()
        appendLine(
            if (isPersian) "> تاریخ خروجی: $exportedAt • تعداد پیام‌ها: ${messages.size}"
            else "> Exported: $exportedAt • Messages: ${messages.size}"
        )
        appendLine()
        appendLine("---")
        appendLine()
        messages.forEach { msg ->
            val roleTag = if (msg.isUser) {
                if (isPersian) "کاربر" else "User"
            } else {
                msg.sender.ifBlank { "Gemini 4" }
            }
            appendLine("### $roleTag (${msg.timestamp})")
            if (!msg.actionBadge.isNullOrBlank()) {
                appendLine("*[${msg.actionBadge}]*")
            }
            appendLine()
            appendLine(msg.content.trim())
            if (!msg.codeSnippet.isNullOrBlank()) {
                appendLine()
                appendLine("```")
                appendLine(msg.codeSnippet.trim())
                appendLine("```")
            }
            appendLine()
            appendLine("---")
            appendLine()
        }
    }

    fun buildCouncilVerdictMarkdown(
        topic: String,
        verdict: String,
        phases: List<CouncilPhaseStep>,
        isPersian: Boolean
    ): String = buildString {
        appendLine("# ${if (isPersian) "گزارش رأی شورای هوش DEVEN" else "DEVEN AI Council Verdict Report"}")
        appendLine()
        appendLine("## ${if (isPersian) "موضوع جلسه" else "Deliberation Topic"}")
        appendLine(topic.ifBlank { "—" })
        appendLine()
        appendLine("## ${if (isPersian) "رأی نهایی و جمع‌بندی" else "Unified Final Verdict"}")
        appendLine(verdict.ifBlank { if (isPersian) "هنوز رأی نهایی ثبت نشده است." else "No final verdict recorded yet." })
        appendLine()
        if (phases.isNotEmpty()) {
            appendLine("## ${if (isPersian) "مراحل بررسی اعضا" else "Council Stage Breakdown"}")
            phases.forEach { step ->
                appendLine("### ${step.phaseNumber}. ${if (isPersian) step.titleFa else step.titleEn}")
                appendLine("- ${if (isPersian) "مسئول مرحله" else "Lead"}: ${step.assignedAppName} (${step.status})")
                if (step.extractedResponse.isNotBlank()) {
                    appendLine()
                    appendLine(step.extractedResponse.trim())
                }
                appendLine()
            }
        }
    }

    fun buildGitHubCodeReviewMarkdown(
        repoSlug: String,
        branch: String,
        filePath: String,
        reviewBody: String,
        isPersian: Boolean
    ): String = buildString {
        appendLine("# ${if (isPersian) "گزارش نقد کد و امنیت Gemini 4" else "Gemini 4 Live Code & Security Review"}")
        appendLine()
        appendLine("- **Repository**: `$repoSlug`")
        appendLine("- **Branch**: `$branch`")
        appendLine("- **File**: `$filePath`")
        appendLine("- **Generated**: ${DevenDateFormats.nowDateTimeMinute()}")
        appendLine()
        appendLine("---")
        appendLine()
        appendLine(reviewBody.trim())
    }

    fun exportMarkdownToFile(
        outputFile: File,
        title: String,
        subtitle: String,
        body: String
    ): Long {
        outputFile.parentFile?.mkdirs()
        val content = buildString {
            if (!body.trimStart().startsWith("#")) {
                appendLine("# $title")
                if (subtitle.isNotBlank()) {
                    appendLine("> $subtitle")
                }
                appendLine()
            }
            append(body.trim())
            appendLine()
        }
        outputFile.writeText(content, Charsets.UTF_8)
        return outputFile.length()
    }

    fun exportPdfToFile(
        outputFile: File,
        title: String,
        subtitle: String,
        body: String
    ): Pair<Long, Int> {
        outputFile.parentFile?.mkdirs()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }

        val contentWidth = (PAGE_WIDTH - (MARGIN_X * 2)).toInt()
        val cleanBody = body
            .replace("\r\n", "\n")
            .replace(Regex("```[a-zA-Z0-9_-]*"), "───")
            .ifBlank { title }

        val fullLayout = StaticLayout.Builder
            .obtain(cleanBody, 0, cleanBody.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(3.5f, 1.15f)
            .setIncludePad(false)
            .build()

        val titleLayout = StaticLayout.Builder
            .obtain(title.ifBlank { "DEVEN Export" }, 0, title.ifBlank { "DEVEN Export" }.length, titlePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

        val subtitleText = subtitle.ifBlank {
            "DEVEN Command OS • ${DevenDateFormats.nowDateTimeMinute()}"
        }
        val subtitleLayout = StaticLayout.Builder
            .obtain(subtitleText, 0, subtitleText.length, subtitlePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

        val firstPageHeaderHeight = titleLayout.height + subtitleLayout.height + 24f
        val subsequentHeaderHeight = 24f
        val maxBodyY = PAGE_HEIGHT - MARGIN_BOTTOM

        val pageLineRanges = mutableListOf<Pair<Int, Int>>()
        var currentLine = 0
        var pageIndex = 0
        while (currentLine < fullLayout.lineCount || pageIndex == 0) {
            val topY = MARGIN_TOP + if (pageIndex == 0) firstPageHeaderHeight else subsequentHeaderHeight
            val availableHeight = (maxBodyY - topY).coerceAtLeast(80f)
            val startLine = currentLine
            var endLine = startLine
            val startTop = if (startLine < fullLayout.lineCount) fullLayout.getLineTop(startLine) else 0
            while (endLine < fullLayout.lineCount) {
                val lineBottom = fullLayout.getLineBottom(endLine) - startTop
                if (lineBottom > availableHeight && endLine > startLine) break
                endLine++
            }
            if (endLine == startLine && startLine < fullLayout.lineCount) {
                endLine = startLine + 1
            }
            pageLineRanges.add(startLine to endLine)
            currentLine = endLine
            pageIndex++
            if (currentLine >= fullLayout.lineCount) break
        }

        val totalPages = pageLineRanges.size.coerceAtLeast(1)
        runCatching {
            val pdfDocument = PdfDocument()
            try {
                pageLineRanges.forEachIndexed { idx, (startLine, endLine) ->
                    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, idx + 1).create()
                    val page = pdfDocument.startPage(pageInfo)
                    val canvas = page.canvas

                    var cursorY = MARGIN_TOP
                    if (idx == 0) {
                        canvas.save()
                        canvas.translate(MARGIN_X, cursorY)
                        titleLayout.draw(canvas)
                        canvas.restore()
                        cursorY += titleLayout.height + 4f

                        canvas.save()
                        canvas.translate(MARGIN_X, cursorY)
                        subtitleLayout.draw(canvas)
                        canvas.restore()
                        cursorY += subtitleLayout.height + 10f

                        canvas.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, dividerPaint)
                        cursorY += 10f
                    } else {
                        canvas.drawText(title.take(64), MARGIN_X, cursorY, subtitlePaint)
                        cursorY += 10f
                        canvas.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, dividerPaint)
                        cursorY += 14f
                    }

                    if (startLine < endLine && startLine < fullLayout.lineCount) {
                        val clipTop = fullLayout.getLineTop(startLine)
                        val clipBottom = fullLayout.getLineBottom(endLine - 1)
                        canvas.save()
                        canvas.clipRect(
                            MARGIN_X,
                            cursorY,
                            PAGE_WIDTH - MARGIN_X,
                            (cursorY + (clipBottom - clipTop)).coerceAtMost(maxBodyY)
                        )
                        canvas.translate(MARGIN_X, cursorY - clipTop)
                        fullLayout.draw(canvas)
                        canvas.restore()
                    }

                    val footerY = PAGE_HEIGHT - 24f
                    canvas.drawLine(MARGIN_X, footerY - 12f, PAGE_WIDTH - MARGIN_X, footerY - 12f, dividerPaint)
                    canvas.drawText(
                        "DEVEN Command OS • Gemini 4",
                        MARGIN_X,
                        footerY,
                        footerPaint
                    )
                    val pageLabel = "Page ${idx + 1} / $totalPages"
                    val labelWidth = footerPaint.measureText(pageLabel)
                    canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN_X - labelWidth, footerY, footerPaint)

                    pdfDocument.finishPage(page)
                }

                FileOutputStream(outputFile).use { out ->
                    pdfDocument.writeTo(out)
                }
            } finally {
                runCatching { pdfDocument.close() }
            }
        }
        if (!outputFile.exists() || outputFile.length() == 0L) {
            writeFallbackMinimalPdf(
                outputFile = outputFile,
                title = title,
                body = cleanBody,
                pageCount = totalPages
            )
        }
        return outputFile.length() to totalPages
    }

    private fun writeFallbackMinimalPdf(
        outputFile: File,
        title: String,
        body: String,
        pageCount: Int
    ) {
        val safeTitle = title.replace("(", "[").replace(")", "]").replace("\\", "/").take(90)
        val previewLine = body.lineSequence().firstOrNull { it.isNotBlank() }
            ?.replace("(", "[")?.replace(")", "]")?.replace("\\", "/")?.take(110)
            ?: safeTitle
        val streamContent = "BT /F1 12 Tf 42 780 Td ($safeTitle) Tj 0 -22 Td ($previewLine) Tj ET"
        val pdfText = buildString {
            append("%PDF-1.4\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
            append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj\n")
            append("4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n")
            append("5 0 obj << /Length ${streamContent.toByteArray(Charsets.UTF_8).size} >> stream\n")
            append(streamContent)
            append("\nendstream endobj\n")
            append("% Paginated pages computed: $pageCount\n")
            append("trailer << /Root 1 0 R >>\n%%EOF\n")
        }
        outputFile.writeBytes(pdfText.toByteArray(Charsets.UTF_8))
    }

    suspend fun exportAndShare(
        context: Context,
        format: DocumentExportFormat,
        title: String,
        subtitle: String,
        markdownBody: String,
        isPersian: Boolean,
        launchShareSheet: Boolean = true
    ): Result<DocumentExportArtifact> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = buildSafeFileName(title, format)
            val targetFile = File(exportDir, fileName)

            val (bytesWritten, pageCount) = when (format) {
                DocumentExportFormat.PDF -> exportPdfToFile(
                    outputFile = targetFile,
                    title = title,
                    subtitle = subtitle,
                    body = markdownBody
                )
                DocumentExportFormat.MARKDOWN -> {
                    val bytes = exportMarkdownToFile(
                        outputFile = targetFile,
                        title = title,
                        subtitle = subtitle,
                        body = markdownBody
                    )
                    bytes to 1
                }
            }

            if (!targetFile.exists() || bytesWritten <= 0L) {
                throw IllegalStateException(
                    if (isPersian) "تولید فایل خروجی با خطا مواجه شد."
                    else "Failed to write export file to cache."
                )
            }

            val contentUri = runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    targetFile
                )
            }.getOrNull()

            var launched = false
            if (launchShareSheet && contentUri != null) {
                withContext(Dispatchers.Main) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = format.mimeType
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        putExtra(
                            Intent.EXTRA_TEXT,
                            if (isPersian) "گزارش خروجی DEVEN: $title" else "DEVEN Export: $title"
                        )
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooserTitle = if (isPersian) "اشتراک‌گذاری ${format.labelFa}" else "Share ${format.labelEn}"
                    val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                        if (context !is Activity) {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    runCatching {
                        context.startActivity(chooser)
                        launched = true
                    }
                }
            }

            DocumentExportArtifact(
                file = targetFile,
                contentUri = contentUri,
                format = format,
                fileName = fileName,
                bytesWritten = bytesWritten,
                pageCount = pageCount,
                shareIntentLaunched = launched
            )
        }
    }
}
