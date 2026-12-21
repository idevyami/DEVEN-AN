package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.nativeops.DocumentExportFormat
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

/**
 * Interactive GitHub REST API v3 file-tree navigator, raw file viewer, optional RAM-only PAT
 * settings, and Live Gemini 4 Code & Security Review studio with one-tap PDF/Markdown export.
 */
@Composable
fun Wave13GitHubCodeExplorerSection(
    viewModel: MainViewModel,
    repoSlugInput: String,
    branchInput: String,
    isPersian: Boolean,
    modifier: Modifier = Modifier
) {
    val explorer by viewModel.githubExplorerState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPatInput by remember { mutableStateOf(false) }
    var patDraft by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("github_code_explorer_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Optional RAM-only GitHub PAT header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { showPatInput = !showPatInput },
                modifier = Modifier.testTag("github_pat_toggle_button"),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = if (isPersian) "توکن موقت GitHub" else "GitHub Session Token",
                    tint = if (explorer.hasSessionPat) VoidemSuccess else VoidemSecondaryText,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (explorer.hasSessionPat) {
                        if (isPersian) "توکن نشست فعال (${explorer.sessionPatMasked})" else "Session PAT Active (${explorer.sessionPatMasked})"
                    } else {
                        if (isPersian) "افزودن توکن اختیاری نشست (مخزن خصوصی)" else "Optional Session PAT (Private / Rate Limit)"
                    },
                    color = if (explorer.hasSessionPat) VoidemSuccess else VoidemSecondaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily
                )
            }
            if (explorer.hasSessionPat) {
                TextButton(
                    onClick = {
                        viewModel.clearGitHubSessionPat()
                        patDraft = ""
                    },
                    modifier = Modifier.testTag("github_pat_clear_button")
                ) {
                    Text(
                        text = if (isPersian) "پاک‌کردن" else "Clear",
                        color = VoidemWarning,
                        fontSize = 10.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        AnimatedVisibility(visible = showPatInput) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = patDraft,
                    onValueChange = { patDraft = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_pat_input"),
                    placeholder = { Text("ghp_... (RAM only)", fontSize = 10.sp) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Button(
                    onClick = {
                        viewModel.setGitHubSessionPat(patDraft)
                        patDraft = ""
                        showPatInput = false
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("github_pat_apply_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isPersian) "اعمال" else "Set",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        // Navigable Directory Breadcrumb & Entry List
        if (explorer.entries.isNotEmpty() || explorer.isLoadingDirectory || explorer.directoryError != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_file_tree_panel"),
                shape = RoundedCornerShape(10.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, VoidemBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "/${explorer.currentPath}",
                            color = VoidemNeonCyan,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (explorer.currentPath.isNotBlank()) {
                            OutlinedButton(
                                onClick = { viewModel.navigateUpGitHubDirectory() },
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .testTag("github_dir_up_button"),
                                border = BorderStroke(1.dp, VoidemNeonCyan),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (isPersian) "پوشه قبلی" else "Parent folder",
                                    tint = VoidemNeonCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "بازگشت" else "Up",
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (explorer.isLoadingDirectory) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VoidemNeonCyan)
                            Text(
                                text = if (isPersian) "در حال بارگذاری فایل‌ها..." else "Loading directory...",
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    explorer.directoryError?.let { dirErr ->
                        LiveErrorStrip(
                            message = dirErr,
                            testTag = "github_dir_error_banner",
                            onRetry = {
                                viewModel.browseGitHubDirectory(repoSlugInput, branchInput, explorer.currentPath)
                            },
                            retryLabel = if (isPersian) "تلاش مجدد" else "Retry"
                        )
                    }

                    explorer.entries.take(16).forEachIndexed { idx, node ->
                        val isSelected = node.path == explorer.selectedFilePath
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) VoidemPrimaryAccent.copy(alpha = 0.16f)
                                    else VoidemSurfaceElevated
                                )
                                .clickable { viewModel.openGitHubFile(node) }
                                .padding(horizontal = 8.dp, vertical = 9.dp)
                                .testTag("github_node_item_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (node.isDirectory) Icons.Default.Folder else Icons.Default.Description,
                                    contentDescription = null,
                                    tint = if (node.isDirectory) VoidemWarning else VoidemNeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (node.isDirectory) "${node.name}/" else node.name,
                                    color = VoidemPrimaryText,
                                    fontSize = 11.sp,
                                    fontFamily = MonoFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!node.isDirectory && node.sizeBytes > 0L) {
                                Text(
                                    text = if (node.sizeBytes >= 1024L) "${node.sizeBytes / 1024}KB" else "${node.sizeBytes}B",
                                    color = VoidemMutedText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected Raw File Viewer + Live Gemini 4 Code Review Trigger
        if (explorer.selectedFilePath.isNotBlank() || explorer.isLoadingFile || explorer.fileError != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_file_preview_panel"),
                shape = RoundedCornerShape(10.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = explorer.selectedFilePath,
                            color = VoidemPrimaryAccent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (explorer.selectedFileSizeBytes > 0L) {
                            Text(
                                text = "${explorer.selectedFileSizeBytes}B",
                                color = VoidemMutedText,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }

                    if (explorer.isLoadingFile) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VoidemPrimaryAccent)
                            Text(
                                text = if (isPersian) "در حال دریافت کد فایل از GitHub..." else "Fetching raw source file from GitHub...",
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    explorer.fileError?.let { fErr ->
                        LiveErrorStrip(message = fErr, testTag = "github_file_error_banner")
                    }

                    if (explorer.selectedFileContent.isNotBlank()) {
                        val previewSnippet = remember(explorer.selectedFileContent) {
                            explorer.selectedFileContent.lines().take(28).joinToString("\n")
                        }
                        Text(
                            text = previewSnippet,
                            color = VoidemPrimaryText,
                            fontSize = 9.5.sp,
                            lineHeight = 14.sp,
                            fontFamily = MonoFontFamily,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(VoidemBorderSubtle.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                .border(0.5.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        )
                        if (explorer.isSelectedFileTruncated) {
                            Text(
                                text = if (isPersian) "نمایش خلاصه‌شده برای فایل‌های بزرگ" else "Preview truncated for large file",
                                color = VoidemWarning,
                                fontSize = 9.sp,
                                fontFamily = AppFontFamily
                            )
                        }

                        Button(
                            onClick = { viewModel.reviewSelectedGitHubFileWithGemini4() },
                            enabled = !explorer.isCodeReviewLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("github_review_code_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (explorer.isCodeReviewLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = VoidemOnAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = if (explorer.isCodeReviewLoading) {
                                    if (isPersian) "در حال نقد کد و امنیت با Gemini 4..." else "Reviewing code & security with Gemini 4..."
                                } else {
                                    if (isPersian) "نقد کد، باگ و امنیت این فایل با Gemini 4" else "Review Code & Security with Live Gemini 4"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    explorer.codeReviewError?.let { revErr ->
                        LiveErrorStrip(
                            message = revErr,
                            testTag = "github_code_review_error_banner",
                            onRetry = { viewModel.reviewSelectedGitHubFileWithGemini4() },
                            retryLabel = if (isPersian) "تلاش مجدد" else "Retry"
                        )
                    }

                    if (explorer.codeReviewMarkdown.isNotBlank()) {
                        HorizontalDivider(color = VoidemBorderSubtle)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_code_review_panel"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) "گزارش زنده نقد کد Gemini 4" else "Live Gemini 4 Code Review",
                                    color = VoidemSuccess,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                VoidemBadge(
                                    text = "${explorer.codeReviewModelUsed.ifBlank { "gemini-4-hydrogen" }} • ${explorer.codeReviewLatencyMs}ms",
                                    color = VoidemSuccess
                                )
                            }
                            Text(
                                text = explorer.codeReviewMarkdown,
                                color = VoidemPrimaryText,
                                fontSize = 10.5.sp,
                                lineHeight = 16.sp,
                                fontFamily = AppFontFamily
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.exportGitHubCodeReviewDocument(context, DocumentExportFormat.PDF)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("github_export_review_pdf_button"),
                                    border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = VoidemPrimaryAccent, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isPersian) "خروجی PDF" else "Share PDF",
                                        color = VoidemPrimaryAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.exportGitHubCodeReviewDocument(context, DocumentExportFormat.MARKDOWN)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("github_export_review_md_button"),
                                    border = BorderStroke(1.dp, VoidemNeonCyan),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isPersian) "خروجی Markdown" else "Share .md",
                                        color = VoidemNeonCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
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
