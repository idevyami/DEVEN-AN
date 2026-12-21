package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemDiffRemove
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemWarning
import kotlinx.coroutines.delay

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class CodeFence(val language: String, val code: String) : MarkdownBlock
    data class BulletList(val items: List<String>) : MarkdownBlock
    data class NumberedList(val items: List<Pair<String, String>>) : MarkdownBlock
    data class Blockquote(val text: String) : MarkdownBlock
    data class MarkdownTable(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

/**
 * Zero-dependency, resilient Markdown parser supporting headings (H1-H3), fenced code blocks
 * (even unclosed fences while streaming!), bullet & numbered lists, blockquotes, and tables.
 */
object DevenMarkdownParser {

    private val headingRegex = Regex("^(#{1,3})\\s+(.+)$")
    private val bulletRegex = Regex("^\\s*[-*•]\\s+(.+)$")
    private val numberedRegex = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
    private val tableDividerRegex = Regex("^\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)+\\|?$")

    fun parse(raw: String): List<MarkdownBlock> {
        if (raw.isBlank()) return emptyList()
        val lines = raw.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // 1. Fenced code block (supports partial/streaming unclosed fences cleanly)
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim().take(24)
                i++
                val codeLines = mutableListOf<String>()
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size && lines[i].trim().startsWith("```")) {
                    i++
                }
                blocks.add(MarkdownBlock.CodeFence(lang.ifBlank { "CODE" }, codeLines.joinToString("\n")))
                continue
            }

            // 2. Headings (# / ## / ###)
            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                blocks.add(MarkdownBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2].trim()))
                i++
                continue
            }

            // 3. Markdown Table (header row + divider row + data rows)
            if (trimmed.contains("|") && i + 1 < lines.size && tableDividerRegex.matches(lines[i + 1].trim())) {
                val headers = splitTableRow(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().contains("|") && lines[i].trim().isNotEmpty()) {
                    rows.add(splitTableRow(lines[i].trim()))
                    i++
                }
                blocks.add(MarkdownBlock.MarkdownTable(headers, rows))
                continue
            }

            // 4. Blockquote (> ...)
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trim())
                    i++
                }
                blocks.add(MarkdownBlock.Blockquote(quoteLines.joinToString("\n")))
                continue
            }

            // 5. Bullet list (- / * / •)
            if (bulletRegex.matches(line)) {
                val items = mutableListOf<String>()
                while (i < lines.size) {
                    val m = bulletRegex.matchEntire(lines[i]) ?: break
                    items.add(m.groupValues[1].trim())
                    i++
                }
                blocks.add(MarkdownBlock.BulletList(items))
                continue
            }

            // 6. Numbered list (1. / 2))
            if (numberedRegex.matches(line)) {
                val items = mutableListOf<Pair<String, String>>()
                while (i < lines.size) {
                    val m = numberedRegex.matchEntire(lines[i]) ?: break
                    items.add(m.groupValues[1] to m.groupValues[2].trim())
                    i++
                }
                blocks.add(MarkdownBlock.NumberedList(items))
                continue
            }

            // 7. Paragraph (coalesce contiguous plain lines)
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i]
                val curTrim = cur.trim()
                if (curTrim.isEmpty() ||
                    curTrim.startsWith("```") ||
                    headingRegex.matches(curTrim) ||
                    curTrim.startsWith(">") ||
                    bulletRegex.matches(cur) ||
                    numberedRegex.matches(cur) ||
                    (curTrim.contains("|") && i + 1 < lines.size && tableDividerRegex.matches(lines[i + 1].trim()))
                ) {
                    break
                }
                paraLines.add(curTrim)
                i++
            }
            if (paraLines.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString("\n")))
            }
        }
        return blocks
    }

    private fun splitTableRow(row: String): List<String> =
        row.trim()
            .removePrefix("|")
            .removeSuffix("|")
            .split("|")
            .map { it.trim() }
}

private val INLINE_TOKEN_REGEX = Regex(
    "(\\*\\*[^*]+\\*\\*|`[^`]+`|\\[[^\\]]+]\\([^)]+\\)|\\*[^*]+\\*)"
)

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum", "suspend",
    "return", "if", "else", "when", "for", "while", "try", "catch", "finally", "import", "package",
    "private", "public", "internal", "override", "const", "true", "false", "null", "override",
    "def", "async", "await", "lambda", "yield", "from", "as", "with", "pass", "None", "True", "False",
    "function", "let", "export", "default", "interface", "type", "extends", "implements", "new",
    "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "DELETE", "JOIN", "ORDER", "GROUP", "BY", "LIMIT"
)

private val CODE_TOKEN_REGEX = Regex(
    "(//[^\\n]*|#[^\\n]*|\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|\\b\\d+(?:\\.\\d+)?\\b|\\b[A-Za-z_][A-Za-z0-9_]*\\b)"
)

fun buildInlineMarkdownAnnotatedString(
    text: String,
    inlineCodeBg: Color,
    inlineCodeFg: Color,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(token.substring(2, token.length - 2))
                pop()
            }
            token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = MonoFontFamily,
                        background = inlineCodeBg,
                        color = inlineCodeFg,
                        fontSize = 12.sp
                    )
                )
                append(" ${token.substring(1, token.length - 1)} ")
                pop()
            }
            token.startsWith("[") && token.contains("](") && token.endsWith(")") -> {
                val closeIdx = token.indexOf("](")
                val label = token.substring(1, closeIdx)
                pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium))
                append(label)
                pop()
            }
            token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(token.substring(1, token.length - 1))
                pop()
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

fun highlightCodeSnippet(
    code: String,
    language: String,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    numberColor: Color,
    defaultColor: Color
): AnnotatedString = buildAnnotatedString {
    val isDiff = language.equals("diff", ignoreCase = true)
    if (isDiff) {
        code.split("\n").forEachIndexed { idx, line ->
            if (idx > 0) append("\n")
            val lineColor = when {
                line.startsWith("+") && !line.startsWith("+++") -> VoidemSuccess
                line.startsWith("-") && !line.startsWith("---") -> VoidemDiffRemove
                line.startsWith("@@") -> VoidemSecondaryAccent
                else -> defaultColor
            }
            pushStyle(SpanStyle(color = lineColor))
            append(line)
            pop()
        }
        return@buildAnnotatedString
    }

    var cursor = 0
    for (match in CODE_TOKEN_REGEX.findAll(code)) {
        if (match.range.first > cursor) {
            append(code.substring(cursor, match.range.first))
        }
        val token = match.value
        val style = when {
            token.startsWith("//") || token.startsWith("#") -> SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)
            token.startsWith("\"") || token.startsWith("'") -> SpanStyle(color = stringColor)
            token.firstOrNull()?.isDigit() == true -> SpanStyle(color = numberColor)
            token in CODE_KEYWORDS -> SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
            else -> SpanStyle(color = defaultColor)
        }
        pushStyle(style)
        append(token)
        pop()
        cursor = match.range.last + 1
    }
    if (cursor < code.length) {
        append(code.substring(cursor))
    }
}

/**
 * Native Jetpack Compose Markdown renderer with syntax-highlighted fenced code blocks,
 * horizontal scrolling, language badges, and 1-tap independent code Copy buttons.
 */
@Composable
fun DevenRichMarkdownText(
    markdown: String,
    isPersian: Boolean,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    onCodeCopied: ((String) -> Unit)? = null
) {
    val blocks = remember(markdown) { DevenMarkdownParser.parse(markdown) }
    val colorScheme = MaterialTheme.colorScheme
    val inlineCodeBg = colorScheme.surfaceVariant.copy(alpha = 0.72f)
    val inlineCodeFg = VoidemSecondaryAccent
    val linkColor = VoidemPrimaryAccent

    if (blocks.isEmpty()) {
        Text(
            text = markdown,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEachIndexed { idx, block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = buildInlineMarkdownAnnotatedString(block.text, inlineCodeBg, inlineCodeFg, linkColor),
                        style = headingStyle,
                        color = if (block.level == 1) VoidemPrimaryAccent else textColor
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdownAnnotatedString(block.text, inlineCodeBg, inlineCodeFg, linkColor),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = textColor
                    )
                }

                is MarkdownBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VoidemPrimaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildInlineMarkdownAnnotatedString(item, inlineCodeBg, inlineCodeFg, linkColor),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    color = textColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.NumberedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.items.forEach { (num, item) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "$num.",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = MonoFontFamily,
                                    color = VoidemSecondaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildInlineMarkdownAnnotatedString(item, inlineCodeBg, inlineCodeFg, linkColor),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    color = textColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.Blockquote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(vertical = 8.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .heightIn(min = 24.dp)
                                .background(VoidemPrimaryAccent, RoundedCornerShape(2.dp))
                        )
                        Text(
                            text = buildInlineMarkdownAnnotatedString(block.text, inlineCodeBg, inlineCodeFg, linkColor),
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, lineHeight = 20.sp),
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.MarkdownTable -> {
                    MarkdownTableBlock(block = block, textColor = textColor)
                }

                is MarkdownBlock.CodeFence -> {
                    MarkdownCodeFenceCard(
                        language = block.language,
                        code = block.code,
                        isPersian = isPersian,
                        blockIndex = idx,
                        onCodeCopied = onCodeCopied
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownCodeFenceCard(
    language: String,
    code: String,
    isPersian: Boolean,
    blockIndex: Int,
    onCodeCopied: ((String) -> Unit)?
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val codeBg = colorScheme.surfaceContainerLowest
    val headerBg = colorScheme.surfaceContainerHigh
    val borderCol = colorScheme.outlineVariant.copy(alpha = 0.65f)

    val highlighted = remember(code, language, colorScheme) {
        highlightCodeSnippet(
            code = code,
            language = language,
            keywordColor = VoidemPrimaryAccent,
            stringColor = VoidemSuccess,
            commentColor = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            numberColor = VoidemWarning,
            defaultColor = colorScheme.onSurface
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("markdown_code_block_$blockIndex"),
            shape = RoundedCornerShape(12.dp),
            color = codeBg,
            border = androidx.compose.foundation.BorderStroke(1.dp, borderCol)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = language.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = VoidemSecondaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(code))
                            copied = true
                            onCodeCopied?.invoke(code)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("markdown_code_copy_button")
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = if (isPersian) "کپی کد" else "Copy code",
                            tint = if (copied) VoidemSuccess else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = when {
                                copied && isPersian -> "کپی شد"
                                copied -> "Copied"
                                isPersian -> "کپی کد"
                                else -> "Copy"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (copied) VoidemSuccess else colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = highlighted,
                        fontFamily = MonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableBlock(
    block: MarkdownBlock.MarkdownTable,
    textColor: Color
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Column {
            Row(
                modifier = Modifier
                    .background(colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                block.headers.forEach { h ->
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = VoidemPrimaryAccent,
                        modifier = Modifier.width(120.dp)
                    )
                }
            }
            block.rows.forEachIndexed { rIdx, row ->
                Row(
                    modifier = Modifier
                        .background(
                            if (rIdx % 2 == 0) colorScheme.surface else colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { cell ->
                        Text(
                            text = cell,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor,
                            modifier = Modifier.width(120.dp)
                        )
                    }
                }
            }
        }
    }
}
