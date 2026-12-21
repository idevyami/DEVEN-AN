package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSurfaceElevated

/**
 * Quick Markdown formatting actions for Knowledge Vault note editors.
 */
enum class MarkdownFormatAction(
    val key: String,
    val symbol: String,
    val labelFa: String,
    val labelEn: String
) {
    H2(key = "h2", symbol = "##", labelFa = "تیتر", labelEn = "H2"),
    BOLD(key = "bold", symbol = "**B**", labelFa = "ضخیم", labelEn = "Bold"),
    CODE(key = "code", symbol = "</>", labelFa = "کد", labelEn = "Code"),
    CHECKLIST(key = "checklist", symbol = "[ ]", labelFa = "چک‌لیست", labelEn = "Task"),
    QUOTE(key = "quote", symbol = ">", labelFa = "نقل‌قول", labelEn = "Quote"),
    WIKILINK(key = "wikilink", symbol = "[[]]", labelFa = "پیوند", labelEn = "WikiLink")
}

/**
 * Pure Markdown snippet appender so formatting behavior is deterministic and unit-testable.
 */
fun applyMarkdownSnippet(
    currentText: String,
    action: MarkdownFormatAction,
    isPersian: Boolean = false
): String {
    val needsNewLine = currentText.isNotEmpty() && !currentText.endsWith("\n")
    val lineBreak = if (needsNewLine) "\n" else ""
    val inlineSpace = if (currentText.isNotEmpty() && !currentText.endsWith(" ") && !currentText.endsWith("\n")) " " else ""

    val snippet = when (action) {
        MarkdownFormatAction.H2 ->
            "$lineBreak## ${if (isPersian) "عنوان بخش" else "Section Heading"}\n"
        MarkdownFormatAction.BOLD ->
            "$inlineSpace**${if (isPersian) "متن مهم" else "bold text"}**"
        MarkdownFormatAction.CODE ->
            "$lineBreak```kotlin\n${if (isPersian) "// کد شما اینجا" else "// your code here"}\n```\n"
        MarkdownFormatAction.CHECKLIST ->
            "$lineBreak- [ ] ${if (isPersian) "کار جدید" else "Action item"}"
        MarkdownFormatAction.QUOTE ->
            "$lineBreak> ${if (isPersian) "نکته کلیدی یا نقل‌قول" else "Key takeaway or quote"}"
        MarkdownFormatAction.WIKILINK ->
            "$inlineSpace[[DEVEN-Core-Architecture]]"
    }
    return currentText + snippet
}

/**
 * Compact horizontal Markdown Quick Formatting Toolbar for Knowledge Vault note editing.
 */
@Composable
fun MarkdownQuickFormatToolbar(
    currentText: String,
    onTextUpdated: (String) -> Unit,
    isPersian: Boolean,
    testTagPrefix: String = "md_fmt",
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_toolbar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(MarkdownFormatAction.entries, key = { it.key }) { action ->
            val accent = when (action) {
                MarkdownFormatAction.H2, MarkdownFormatAction.BOLD -> VoidemPrimaryAccent
                MarkdownFormatAction.CODE -> VoidemNeonCyan
                MarkdownFormatAction.CHECKLIST, MarkdownFormatAction.QUOTE, MarkdownFormatAction.WIKILINK -> VoidemSecondaryAccent
            }
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onTextUpdated(applyMarkdownSnippet(currentText, action, isPersian))
                    }
                    .testTag("${testTagPrefix}_${action.key}"),
                shape = RoundedCornerShape(10.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(0.75.dp, VoidemBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = action.symbol,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = MonoFontFamily
                    )
                    Text(
                        text = if (isPersian) action.labelFa else action.labelEn,
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }
    }
}
