package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DensitySmall
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.PrDiffLineType
import com.example.models.PrDiffParser
import com.example.models.PrEngineeringSuiteUiState
import com.example.models.PrFileAiQaState
import com.example.models.SecurityFindingSeverity
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemWarning

/**
 * Adaptive Wave 18/19 GitHub PR Code Diff Viewer:
 * - On tablets / wide screens (`>= 600.dp`): Split-pane (file list | active diff code & AI tools)
 * - On phones (`< 600.dp`): Collapsible per-file accordions
 * - Compact density toggle, per-file Gemini 4 Q&A, Automated Unit Tests & Structured Security Audit
 */
@Composable
fun Wave18PrDiffViewer(
    prNumber: Int,
    diffFiles: List<GitHubPullRequestDiffFile>,
    fileQaState: PrFileAiQaState,
    isPersian: Boolean,
    onSelectFileForQa: (String?) -> Unit,
    onUpdateFileQuestion: (String) -> Unit,
    onAskGeminiAboutFile: (GitHubPullRequestDiffFile) -> Unit,
    modifier: Modifier = Modifier,
    engineeringState: PrEngineeringSuiteUiState = PrEngineeringSuiteUiState(),
    isCompactDensity: Boolean = false,
    onToggleCompactDensity: (() -> Unit)? = null,
    onGenerateUnitTests: ((GitHubPullRequestDiffFile) -> Unit)? = null,
    onRunSecurityAudit: ((GitHubPullRequestDiffFile) -> Unit)? = null,
    onCopyToCommentDraft: ((String) -> Unit)? = null,
    onSaveArtifactToVault: ((String, String) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    var fileFilter by remember(prNumber) { mutableStateOf("") }
    var selectedSplitFilename by remember(prNumber, diffFiles) {
        mutableStateOf(diffFiles.firstOrNull()?.filename)
    }
    val expandedFiles = remember(prNumber) {
        mutableStateMapOf<String, Boolean>().apply {
            diffFiles.firstOrNull()?.let { put(it.filename, true) }
        }
    }
    val showFullPatch = remember(prNumber) { mutableStateMapOf<String, Boolean>() }

    val filteredFiles by remember(diffFiles, fileFilter) {
        derivedStateOf {
            val q = fileFilter.trim()
            if (q.isEmpty()) diffFiles
            else diffFiles.filter { it.filename.contains(q, ignoreCase = true) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wave18_pr_diff_viewer"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Code,
                    contentDescription = null,
                    tint = VoidemSecondaryAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isPersian) {
                        "${diffFiles.size} فایل تغییریافته (نمایشگر تعاملی Diff)"
                    } else {
                        "${diffFiles.size} changed files (Interactive Diff)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = VoidemSecondaryAccent
                )
            }
            if (onToggleCompactDensity != null) {
                FilterChip(
                    selected = isCompactDensity,
                    onClick = onToggleCompactDensity,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("pr_diff_compact_density_chip"),
                    leadingIcon = {
                        Icon(Icons.Outlined.DensitySmall, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = if (isPersian) "فشرده" else "Compact",
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                )
            }
        }

        if (diffFiles.size > 1) {
            OutlinedTextField(
                value = fileFilter,
                onValueChange = { fileFilter = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pr_diff_file_filter_input"),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                placeholder = {
                    Text(
                        text = if (isPersian) "فیلتر نام فایل..." else "Filter changed files...",
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                },
                shape = RoundedCornerShape(10.dp)
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useSplitPane = maxWidth >= 600.dp && filteredFiles.isNotEmpty()
            if (useSplitPane) {
                val activeFile = filteredFiles.firstOrNull { it.filename == selectedSplitFilename }
                    ?: filteredFiles.firstOrNull()
                    ?: return@BoxWithConstraints
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pr_diff_split_pane_layout"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(0.36f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredFiles.forEachIndexed { idx, file ->
                            val isSelected = file.filename == activeFile.filename
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) VoidemSecondaryAccent.copy(alpha = 0.16f) else cs.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) VoidemSecondaryAccent else cs.outlineVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { selectedSplitFilename = file.filename }
                                    .testTag("pr_diff_split_file_item_$idx")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = file.filename.substringAfterLast('/'),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "+${file.additions} / -${file.deletions}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = cs.onSurfaceVariant,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(0.64f)
                            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                    ) {
                        PrDiffFileBodyContent(
                            prNumber = prNumber,
                            idx = filteredFiles.indexOf(activeFile).coerceAtLeast(0),
                            file = activeFile,
                            fileQaState = fileQaState,
                            engineeringState = engineeringState,
                            isPersian = isPersian,
                            isCompactDensity = isCompactDensity,
                            fullMode = showFullPatch[activeFile.filename] == true,
                            onExpandFull = { showFullPatch[activeFile.filename] = true },
                            onSelectFileForQa = onSelectFileForQa,
                            onUpdateFileQuestion = onUpdateFileQuestion,
                            onAskGeminiAboutFile = onAskGeminiAboutFile,
                            onGenerateUnitTests = onGenerateUnitTests,
                            onRunSecurityAudit = onRunSecurityAudit,
                            onCopyToCommentDraft = onCopyToCommentDraft,
                            onSaveArtifactToVault = onSaveArtifactToVault
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredFiles.forEachIndexed { idx, file ->
                        val isExpanded = expandedFiles[file.filename] ?: (idx == 0)
                        val statusColor = when (file.status.lowercase()) {
                            "added" -> VoidemSuccess
                            "removed" -> VoidemDanger
                            "renamed" -> VoidemNeonCyan
                            else -> VoidemWarning
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pr_diff_file_card_$idx"),
                            shape = RoundedCornerShape(12.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { expandedFiles[file.filename] = !isExpanded }
                                        .padding(horizontal = 10.dp, vertical = if (isCompactDensity) 4.dp else 8.dp)
                                        .testTag("pr_diff_file_header_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = statusColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = file.status.uppercase().take(3),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = file.filename,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "+${file.additions}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = VoidemSuccess,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "-${file.deletions}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = VoidemDanger,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = if (isExpanded) "Collapse file diff" else "Expand file diff",
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = fadeIn() + expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
                                    exit = fadeOut() + shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy))
                                ) {
                                    PrDiffFileBodyContent(
                                        prNumber = prNumber,
                                        idx = idx,
                                        file = file,
                                        fileQaState = fileQaState,
                                        engineeringState = engineeringState,
                                        isPersian = isPersian,
                                        isCompactDensity = isCompactDensity,
                                        fullMode = showFullPatch[file.filename] == true,
                                        onExpandFull = { showFullPatch[file.filename] = true },
                                        onSelectFileForQa = onSelectFileForQa,
                                        onUpdateFileQuestion = onUpdateFileQuestion,
                                        onAskGeminiAboutFile = onAskGeminiAboutFile,
                                        onGenerateUnitTests = onGenerateUnitTests,
                                        onRunSecurityAudit = onRunSecurityAudit,
                                        onCopyToCommentDraft = onCopyToCommentDraft,
                                        onSaveArtifactToVault = onSaveArtifactToVault
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrDiffFileBodyContent(
    prNumber: Int,
    idx: Int,
    file: GitHubPullRequestDiffFile,
    fileQaState: PrFileAiQaState,
    engineeringState: PrEngineeringSuiteUiState,
    isPersian: Boolean,
    isCompactDensity: Boolean,
    fullMode: Boolean,
    onExpandFull: () -> Unit,
    onSelectFileForQa: (String?) -> Unit,
    onUpdateFileQuestion: (String) -> Unit,
    onAskGeminiAboutFile: (GitHubPullRequestDiffFile) -> Unit,
    onGenerateUnitTests: ((GitHubPullRequestDiffFile) -> Unit)?,
    onRunSecurityAudit: ((GitHubPullRequestDiffFile) -> Unit)?,
    onCopyToCommentDraft: ((String) -> Unit)?,
    onSaveArtifactToVault: ((String, String) -> Unit)?
) {
    val cs = MaterialTheme.colorScheme
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val maxLines = if (fullMode) 600 else PrDiffParser.DEFAULT_PREVIEW_LINES
    val (parsedLines, isTruncated) = remember(file.filename, file.patch, maxLines) {
        PrDiffParser.parsePatch("${prNumber}_${file.filename}", file.patch, maxLines)
    }
    val isQaActive = fileQaState.activeFilename == file.filename
    val isEngActive = engineeringState.activeFilename == file.filename
    val codeFontSize = if (isCompactDensity) 9.5.sp else 11.sp
    val lineVertPad = if (isCompactDensity) 0.dp else 1.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (parsedLines.isNotEmpty()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = cs.surface,
                    border = BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 6.dp)
                    ) {
                        parsedLines.forEach { diffLine ->
                            val bgColor = when (diffLine.type) {
                                PrDiffLineType.ADD -> VoidemSuccess.copy(alpha = 0.14f)
                                PrDiffLineType.REMOVE -> VoidemDanger.copy(alpha = 0.14f)
                                PrDiffLineType.HUNK_HEADER -> VoidemNeonCyan.copy(alpha = 0.12f)
                                PrDiffLineType.CONTEXT -> Color.Transparent
                            }
                            val textColor = when (diffLine.type) {
                                PrDiffLineType.ADD -> VoidemSuccess
                                PrDiffLineType.REMOVE -> VoidemDanger
                                PrDiffLineType.HUNK_HEADER -> VoidemNeonCyan
                                PrDiffLineType.CONTEXT -> cs.onSurface.copy(alpha = 0.88f)
                            }
                            val prefix = when (diffLine.type) {
                                PrDiffLineType.ADD -> "+"
                                PrDiffLineType.REMOVE -> "-"
                                PrDiffLineType.HUNK_HEADER -> ""
                                PrDiffLineType.CONTEXT -> " "
                            }
                            val oldNum = diffLine.oldLineNumber?.toString()?.padStart(3, ' ') ?: "   "
                            val newNum = diffLine.newLineNumber?.toString()?.padStart(3, ' ') ?: "   "

                            Row(
                                modifier = Modifier
                                    .background(bgColor)
                                    .padding(horizontal = 8.dp, vertical = lineVertPad),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (diffLine.type == PrDiffLineType.HUNK_HEADER) "   │   " else "$oldNum $newNum",
                                    fontFamily = MonoFontFamily,
                                    fontSize = if (isCompactDensity) 8.5.sp else 10.sp,
                                    color = cs.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$prefix${diffLine.content}",
                                    fontFamily = MonoFontFamily,
                                    fontSize = codeFontSize,
                                    color = textColor,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Text(
                text = if (isPersian) "تفاوت متنی برای این فایل موجود نیست (احتمالاً فایل باینری)." else "No textual patch available (binary or metadata change).",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (isTruncated && !fullMode) {
            OutlinedButton(
                onClick = onExpandFull,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pr_diff_expand_full_$idx")
            ) {
                Text(
                    text = if (isPersian) "نمایش خطوط بیشتر" else "Show More Lines",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // Wave 19: Automated Unit Tests & Structured Security Audit actions
        if (onGenerateUnitTests != null || onRunSecurityAudit != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onGenerateUnitTests != null) {
                    OutlinedButton(
                        onClick = { onGenerateUnitTests(file) },
                        enabled = !(isEngActive && engineeringState.isGeneratingTests),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pr_diff_generate_tests_$idx"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.6f))
                    ) {
                        if (isEngActive && engineeringState.isGeneratingTests) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VoidemSuccess)
                        } else {
                            Icon(Icons.Outlined.Science, contentDescription = null, tint = VoidemSuccess, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isPersian) "تولید تست" else "Unit Tests",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoidemSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onRunSecurityAudit != null) {
                    OutlinedButton(
                        onClick = { onRunSecurityAudit(file) },
                        enabled = !(isEngActive && engineeringState.isAuditingSecurity),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pr_diff_security_audit_$idx"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.65f))
                    ) {
                        if (isEngActive && engineeringState.isAuditingSecurity) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VoidemWarning)
                        } else {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = VoidemWarning, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isPersian) "بررسی امنیتی" else "Security",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoidemWarning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isEngActive && !engineeringState.errorMessage.isNullOrBlank()) {
            Text(engineeringState.errorMessage, style = MaterialTheme.typography.bodySmall, color = VoidemDanger)
        }

        // Security Audit Findings Card
        if (isEngActive && engineeringState.securityReport != null) {
            val report = engineeringState.securityReport
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pr_diff_security_report_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${if (isPersian) "گزارش امنیتی" else "Security Audit"} • ${report.findings.size} • ${report.modelUsed} • ${report.latencyMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = VoidemWarning,
                        fontWeight = FontWeight.Bold
                    )
                    Text(report.summary, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    report.findings.forEach { finding ->
                        val sevColor = when (finding.severity) {
                            SecurityFindingSeverity.HIGH -> VoidemDanger
                            SecurityFindingSeverity.MEDIUM -> VoidemWarning
                            SecurityFindingSeverity.LOW -> VoidemNeonCyan
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = sevColor.copy(alpha = 0.1f),
                            border = BorderStroke(0.5.dp, sevColor.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "[${if (isPersian) finding.severity.labelFa else finding.severity.labelEn}] ${finding.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sevColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(finding.reason, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                                Text(
                                    text = "${if (isPersian) "راهکار" else "Fix"}: ${finding.fix}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoidemSuccess
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onCopyToCommentDraft != null) {
                            TextButton(
                                onClick = { onCopyToCommentDraft(report.toMarkdownReport(isPersian)) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("pr_security_copy_comment_button")
                            ) {
                                Text(if (isPersian) "انتقال به کامنت" else "To Comment", fontSize = 11.sp)
                            }
                        }
                        if (onSaveArtifactToVault != null) {
                            TextButton(
                                onClick = {
                                    onSaveArtifactToVault(
                                        "Security • ${file.filename.substringAfterLast('/')}",
                                        report.toMarkdownReport(isPersian)
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("pr_security_save_vault_button")
                            ) {
                                Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPersian) "ذخیره در خزانه" else "Save to Vault", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Generated Unit Tests Card
        if (isEngActive && engineeringState.generatedTests != null) {
            val tests = engineeringState.generatedTests
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pr_diff_generated_tests_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${if (isPersian) "تست‌های واحد تولیدشده" else "Generated Unit Tests"} • ${tests.modelUsed} • ${tests.latencyMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = VoidemSuccess,
                        fontWeight = FontWeight.Bold
                    )
                    DevenRichMarkdownText(markdown = tests.testCode, isPersian = isPersian)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = { clipboard.setText(AnnotatedString(tests.testCode)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pr_tests_copy_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPersian) "کپی تست" else "Copy", fontSize = 11.sp)
                        }
                        if (onSaveArtifactToVault != null) {
                            TextButton(
                                onClick = {
                                    onSaveArtifactToVault(
                                        "Tests • ${file.filename.substringAfterLast('/')}",
                                        tests.testCode
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("pr_tests_save_vault_button")
                            ) {
                                Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPersian) "ذخیره در خزانه" else "Vault", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Per-File Ask Gemini 4 toggle
        OutlinedButton(
            onClick = { if (isQaActive) onSelectFileForQa(null) else onSelectFileForQa(file.filename) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("pr_diff_ask_gemini_toggle_$idx"),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.6f))
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = VoidemPrimaryAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isPersian) {
                    if (isQaActive) "بستن پرسش از Gemini" else "پرسش از Gemini درباره این فایل"
                } else {
                    if (isQaActive) "Hide File Q&A" else "Ask Gemini About This File"
                },
                style = MaterialTheme.typography.labelSmall,
                color = VoidemPrimaryAccent
            )
        }

        if (isQaActive) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fileQaState.questionInput,
                    onValueChange = onUpdateFileQuestion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pr_diff_file_question_input"),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = if (isPersian) "مثلاً: آیا این تغییر باعث نشتی حافظه می‌شود؟" else "e.g. Any null-safety or memory risks here?",
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily
                        )
                    },
                    shape = RoundedCornerShape(10.dp)
                )
                Button(
                    onClick = { onAskGeminiAboutFile(file) },
                    enabled = !fileQaState.isAsking,
                    colors = ButtonDefaults.buttonColors(containerColor = VoidemPrimaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pr_diff_file_ask_submit_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (fileQaState.isAsking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = cs.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPersian) "در حال تحلیل فایل..." else "Analyzing file diff...")
                    } else {
                        Text(if (isPersian) "تحلیل فایل با Gemini 4" else "Analyze File with Gemini 4")
                    }
                }
                fileQaState.errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = VoidemDanger)
                }
                if (fileQaState.answerMarkdown.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surface,
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pr_diff_file_qa_result")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${fileQaState.modelUsed} • ${fileQaState.latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = VoidemSuccess
                            )
                            DevenRichMarkdownText(
                                markdown = fileQaState.answerMarkdown,
                                isPersian = isPersian
                            )
                        }
                    }
                }
            }
        }
    }
}
