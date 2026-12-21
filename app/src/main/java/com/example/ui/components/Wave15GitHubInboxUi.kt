package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.GitHubInboxState
import com.example.models.GitHubLiveInboxItem
import com.example.models.GitHubPullRequestDiffFile
import com.example.models.PrEngineeringSuiteUiState
import com.example.models.PrFileAiQaState
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemWarning

/**
 * Live GitHub PR & Issue Inbox with real PR Diff viewer, Gemini 4 AI Diff Code Review,
 * and live authenticated comment posting (`POST /repos/{owner}/{repo}/issues/{number}/comments`).
 */
@Composable
fun Wave15GitHubPrAndIssueInboxSection(
    inboxState: GitHubInboxState,
    defaultRepoSlug: String,
    hasSessionPat: Boolean,
    isPersian: Boolean,
    onLoadInbox: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onSelectItem: (GitHubLiveInboxItem) -> Unit,
    onRunAiDiffReview: () -> Unit,
    onCommentDraftChange: (String) -> Unit,
    onUseAiReviewAsComment: () -> Unit,
    onPostLiveComment: () -> Unit,
    modifier: Modifier = Modifier,
    fileQaState: PrFileAiQaState = PrFileAiQaState(),
    onSelectFileForQa: (String?) -> Unit = {},
    onUpdateFileQuestion: (String) -> Unit = {},
    onAskGeminiAboutFile: (GitHubPullRequestDiffFile) -> Unit = {},
    engineeringState: PrEngineeringSuiteUiState = PrEngineeringSuiteUiState(),
    isCompactDensity: Boolean = false,
    onToggleCompactDensity: (() -> Unit)? = null,
    onGenerateUnitTests: ((GitHubPullRequestDiffFile) -> Unit)? = null,
    onRunSecurityAudit: ((GitHubPullRequestDiffFile) -> Unit)? = null,
    onSaveArtifactToVault: ((String, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val effectiveSlug = inboxState.repoSlug.ifBlank { defaultRepoSlug }
    val filteredItems = inboxState.items.filter { item ->
        when (inboxState.filterMode) {
            "PR" -> item.isPullRequest
            "ISSUE" -> !item.isPullRequest
            else -> true
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wave15_github_inbox_section"),
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "صندوق زنده PR و Issue گیت‌هاب + نقد کد AI" else "Live GitHub PR & Issue Inbox + AI Diff Review",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Text(
                        text = effectiveSlug.ifBlank { if (isPersian) "مخزن را در بالا مشخص کنید" else "Enter owner/repo above" },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = VoidemSecondaryAccent
                    )
                }
                Button(
                    onClick = { onLoadInbox(effectiveSlug) },
                    enabled = !inboxState.isLoadingItems && effectiveSlug.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VoidemSecondaryAccent),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("github_load_inbox_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (inboxState.isLoadingItems) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.onPrimary)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "بارگذاری بازها" else "Load Open",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            // Filter Pills: ALL | PR | ISSUE
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("ALL", if (isPersian) "همه (${inboxState.items.size})" else "All (${inboxState.items.size})", "github_filter_all"),
                    Triple("PR", "PR (${inboxState.items.count { it.isPullRequest }})", "github_filter_pr"),
                    Triple("ISSUE", "Issue (${inboxState.items.count { !it.isPullRequest }})", "github_filter_issue")
                ).forEach { (mode, label, tag) ->
                    val active = inboxState.filterMode == mode
                    Surface(
                        onClick = { onFilterChange(mode) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) VoidemSecondaryAccent.copy(alpha = 0.2f) else cs.surfaceContainerHigh,
                        border = if (active) BorderStroke(1.dp, VoidemSecondaryAccent) else null,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 40.dp)
                            .testTag(tag)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) VoidemSecondaryAccent else cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            if (!inboxState.loadError.isNullOrBlank()) {
                Text(
                    text = inboxState.loadError,
                    style = MaterialTheme.typography.bodySmall,
                    color = VoidemDanger
                )
            }

            if (filteredItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredItems.take(10).forEach { item ->
                        val isSelected = inboxState.selectedItem?.number == item.number
                        val itemAccent = if (item.isPullRequest) VoidemPrimaryAccent else VoidemWarning
                        Surface(
                            onClick = { onSelectItem(item) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) itemAccent.copy(alpha = 0.14f) else cs.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) itemAccent else cs.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_inbox_item_${item.number}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isPullRequest) Icons.AutoMirrored.Outlined.MergeType else Icons.Outlined.BugReport,
                                    contentDescription = if (item.isPullRequest) "Pull Request" else "Issue",
                                    tint = itemAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${item.number} ${item.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${item.authorLogin} • ${item.commentsCount} comments • ${item.updatedAt}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val selected = inboxState.selectedItem
            if (selected != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_selected_item_detail"),
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (selected.isPullRequest) "PR" else "Issue"} #${selected.number}",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = VoidemPrimaryAccent
                            )
                            OutlinedButton(
                                onClick = {
                                    com.example.nativeops.DevenSafeExternalActions.openWebUrlSafely(
                                        context = context,
                                        rawUrl = selected.htmlUrl,
                                        isPersian = isPersian
                                    )
                                },
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("GitHub", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Text(
                            text = selected.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )

                        if (inboxState.isLoadingDiff) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = if (isPersian) "در حال دریافت Diff فایل‌های PR..." else "Fetching live PR diff files...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        if (!inboxState.diffError.isNullOrBlank()) {
                            Text(text = inboxState.diffError, style = MaterialTheme.typography.bodySmall, color = VoidemDanger)
                        }

                        if (inboxState.diffFiles.isNotEmpty()) {
                            Wave18PrDiffViewer(
                                prNumber = selected.number,
                                diffFiles = inboxState.diffFiles,
                                fileQaState = fileQaState,
                                isPersian = isPersian,
                                onSelectFileForQa = onSelectFileForQa,
                                onUpdateFileQuestion = onUpdateFileQuestion,
                                onAskGeminiAboutFile = onAskGeminiAboutFile,
                                engineeringState = engineeringState,
                                isCompactDensity = isCompactDensity,
                                onToggleCompactDensity = onToggleCompactDensity,
                                onGenerateUnitTests = onGenerateUnitTests,
                                onRunSecurityAudit = onRunSecurityAudit,
                                onCopyToCommentDraft = onCommentDraftChange,
                                onSaveArtifactToVault = onSaveArtifactToVault
                            )
                        }

                        Button(
                            onClick = onRunAiDiffReview,
                            enabled = !inboxState.isReviewingDiff,
                            colors = ButtonDefaults.buttonColors(containerColor = VoidemPrimaryAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("github_ai_review_diff_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (inboxState.isReviewingDiff) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isPersian) "در حال نقد کد با Gemini 4..." else "Reviewing Diff with Gemini 4...")
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isPersian) "نقد کد هوشمند با Gemini 4" else "AI Code Review with Gemini 4"
                                )
                            }
                        }

                        if (!inboxState.reviewError.isNullOrBlank()) {
                            Text(text = inboxState.reviewError, style = MaterialTheme.typography.bodySmall, color = VoidemDanger)
                        }

                        if (inboxState.aiReviewMarkdown.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.surfaceContainerLow,
                                border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("github_ai_review_result")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${inboxState.aiReviewModelUsed} • ${inboxState.aiReviewLatencyMs}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = VoidemSuccess
                                    )
                                    DevenRichMarkdownText(
                                        markdown = inboxState.aiReviewMarkdown,
                                        isPersian = isPersian
                                    )
                                    OutlinedButton(
                                        onClick = onUseAiReviewAsComment,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("github_copy_review_to_comment_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (isPersian) "قرار دادن نقد در کادر کامنت GitHub" else "Copy AI Review into Comment Box",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }

                        // Live Authenticated Comment Posting
                        OutlinedTextField(
                            value = inboxState.commentDraft,
                            onValueChange = onCommentDraftChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_comment_input"),
                            minLines = 2,
                            maxLines = 5,
                            label = {
                                Text(
                                    if (isPersian) "متن کامنت واقعی روی #${selected.number} (نیازمند PAT)"
                                    else "Live GitHub comment on #${selected.number} (requires PAT)"
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        )

                        if (!hasSessionPat) {
                            Text(
                                text = if (isPersian) {
                                    "برای ثبت کامنت واقعی، ابتدا توکن موقت (PAT) خود را در بخش Explorer بالا تنظیم کنید."
                                } else {
                                    "Set your RAM-only session PAT in the Explorer above to post live comments."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = VoidemWarning
                            )
                        }

                        Button(
                            onClick = onPostLiveComment,
                            enabled = !inboxState.isPostingComment && inboxState.commentDraft.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = VoidemSuccess),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("github_post_comment_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (inboxState.isPostingComment) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isPersian) "در حال ثبت روی GitHub..." else "Posting to GitHub...")
                            } else {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isPersian) "ثبت کامنت واقعی روی GitHub" else "Post Live Comment to GitHub")
                            }
                        }

                        if (!inboxState.commentError.isNullOrBlank()) {
                            Text(text = inboxState.commentError, style = MaterialTheme.typography.bodySmall, color = VoidemDanger)
                        }

                        if (inboxState.lastPostedCommentUrl.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "کامنت ثبت شد:" else "Comment posted:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoidemSuccess,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    onClick = {
                                        com.example.nativeops.DevenSafeExternalActions.openWebUrlSafely(
                                            context = context,
                                            rawUrl = inboxState.lastPostedCommentUrl,
                                            isPersian = isPersian
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text(inboxState.lastPostedCommentUrl.take(44), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
