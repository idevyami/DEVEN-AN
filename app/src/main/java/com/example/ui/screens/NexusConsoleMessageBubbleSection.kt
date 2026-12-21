package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AppScreen
import com.example.models.ConsoleMessage
import com.example.models.TaskPriority
import com.example.ui.components.ConsoleExtractedTasksBanner
import com.example.ui.components.ConsoleWebCitationsStrip
import com.example.ui.components.DevenRichMarkdownText
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemPanel
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

/**
 * Modularized Console Chat Message Card extracted from [NexusConsoleScreen] to isolate
 * per-message recomposition and keep the primary screen lean and fast.
 */
@Composable
internal fun NexusConsoleMessageCard(
    msg: ConsoleMessage,
    isPersian: Boolean,
    isPro: Boolean,
    context: Context,
    clipboard: ClipboardManager,
    viewModel: MainViewModel,
    onStartEditMessage: (ConsoleMessage) -> Unit,
    isCompactDensity: Boolean = false
) {
    val contentGap = if (isCompactDensity) 6.dp else 10.dp
    var isMoreMenuExpanded by remember(msg.id) { mutableStateOf(false) }
    val messageAccent = when {
        msg.isError -> VoidemDanger
        msg.isUser -> VoidemSecondaryAccent
        else -> VoidemPrimaryAccent
    }
    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_message_card_${msg.id}"),
        accentColor = messageAccent
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(messageAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                msg.isError -> Icons.Default.ErrorOutline
                                msg.isUser -> Icons.Default.Terminal
                                else -> Icons.Default.AutoAwesome
                            },
                            contentDescription = if (msg.isUser) {
                                if (isPersian) "پیام کاربر" else "User message"
                            } else {
                                if (isPersian) "پاسخ دستیار هوشمند" else "Assistant reply"
                            },
                            tint = messageAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = msg.sender,
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (msg.isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(14.dp)
                                .testTag("chat_msg_streaming_${msg.id}"),
                            strokeWidth = 2.dp,
                            color = VoidemPrimaryAccent
                        )
                    }
                    if (msg.isPinned) {
                        VoidemBadge(
                            text = if (isPersian) "پین‌شده" else "PINNED",
                            color = VoidemWarning
                        )
                    }
                    Text(
                        text = msg.timestamp,
                        color = VoidemMutedText,
                        fontSize = 10.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(contentGap))
            val renderedContent = msg.content.ifEmpty {
                if (msg.isStreaming) {
                    if (isPersian) "در حال دریافت پاسخ زنده از Gemini 4..." else "Streaming live response from Gemini 4..."
                } else {
                    ""
                }
            }
            if (msg.isUser || msg.isError) {
                Text(
                    text = renderedContent,
                    color = if (msg.isError) VoidemDanger else VoidemSecondaryText,
                    fontSize = 13.5.sp,
                    lineHeight = 22.sp,
                    fontFamily = AppFontFamily
                )
            } else {
                DevenRichMarkdownText(
                    markdown = renderedContent,
                    isPersian = isPersian,
                    textColor = VoidemPrimaryText,
                    onCodeCopied = {
                        viewModel.notifyBanner(
                            if (isPersian) "بلوک کد در حافظه کپی شد." else "Code block copied to clipboard."
                        )
                    }
                )
            }

            if (msg.webCitations.isNotEmpty() || msg.webSearchQueries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                ConsoleWebCitationsStrip(
                    citations = msg.webCitations,
                    queries = msg.webSearchQueries,
                    isPersian = isPersian
                )
            }

            if (msg.extractedActionItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                ConsoleExtractedTasksBanner(
                    actionItems = msg.extractedActionItems,
                    isPersian = isPersian,
                    onAddAllTasksToProject = {
                        viewModel.addExtractedActionItemsToActiveProject(msg.extractedActionItems)
                    },
                    onSaveSummaryToVault = {
                        viewModel.saveConsoleMessageToObsidianVault(msg)
                    }
                )
            }

            if (!msg.codeSnippet.isNullOrBlank() && (isPro || msg.isUser)) {
                Spacer(modifier = Modifier.height(10.dp))
                DevenRichMarkdownText(
                    markdown = "```kotlin\n${msg.codeSnippet}\n```",
                    isPersian = isPersian,
                    onCodeCopied = {
                        viewModel.notifyBanner(
                            if (isPersian) "کد در حافظه کپی شد." else "Code copied to clipboard."
                        )
                    }
                )
            }

            if (!msg.actionTitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.selectScreen(AppScreen.WORKFLOWS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = if (isPersian) "اجرای اقدام پیشنهادی" else "Run suggested action",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = msg.actionTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            // Tidy single-row action strip: 3 primary actions inline + overflow menu for secondary actions
            Spacer(modifier = Modifier.height(contentGap))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!msg.isUser && !msg.isStreaming) {
                        ChatMessageActionPill(
                            icon = Icons.Default.Refresh,
                            label = if (isPersian) "بازتولید" else "Regen",
                            contentDesc = if (isPersian) "بازتولید پاسخ هوش مصنوعی" else "Regenerate AI response",
                            accent = VoidemPrimaryAccent,
                            modifier = Modifier.testTag("chat_msg_regenerate_${msg.id}"),
                            onClick = { viewModel.regenerateConsoleResponse(msg.id) }
                        )
                    }
                    if (msg.isUser) {
                        ChatMessageActionPill(
                            icon = Icons.Default.Edit,
                            label = if (isPersian) "ویرایش" else "Edit",
                            contentDesc = if (isPersian) "ویرایش و ارسال مجدد پیام" else "Edit and resend message",
                            accent = VoidemPrimaryAccent,
                            modifier = Modifier.testTag("chat_msg_edit_${msg.id}"),
                            onClick = { onStartEditMessage(msg) }
                        )
                    }
                    ChatMessageActionPill(
                        icon = Icons.Default.AddTask,
                        label = if (isPersian) "وظیفه" else "Task",
                        contentDesc = if (isPersian) "تبدیل پیام به وظیفه پروژه" else "Create project task from message",
                        accent = VoidemNeonCyan,
                        modifier = Modifier.testTag("chat_msg_task_${msg.id}"),
                        onClick = {
                            viewModel.openQuickTaskConverter(
                                sourceType = com.example.models.QuickTaskConversionSource.CHAT_MESSAGE,
                                initialTitle = msg.content.lines().firstOrNull().orEmpty().ifBlank { msg.content },
                                sourceExcerpt = msg.content
                            )
                        }
                    )
                    ChatMessageActionPill(
                        icon = Icons.Default.ContentCopy,
                        label = if (isPersian) "کپی" else "Copy",
                        contentDesc = if (isPersian) "کپی متن پیام" else "Copy message text",
                        accent = VoidemSecondaryText,
                        modifier = Modifier.testTag("chat_msg_copy_${msg.id}"),
                        onClick = {
                            val fullCopy = buildString {
                                append(msg.content)
                                if (!msg.codeSnippet.isNullOrBlank()) {
                                    append("\n\n")
                                    append(msg.codeSnippet)
                                }
                            }
                            clipboard.setText(AnnotatedString(fullCopy))
                            viewModel.notifyBanner(
                                if (isPersian) "متن پیام در حافظه کپی شد." else "Message copied to clipboard."
                            )
                        }
                    )
                }

                Box {
                    IconButton(
                        onClick = { isMoreMenuExpanded = true },
                        modifier = Modifier.testTag("chat_msg_more_${msg.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = if (isPersian) "اقدامات بیشتر پیام" else "More message actions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = isMoreMenuExpanded,
                        onDismissRequest = { isMoreMenuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (msg.isPinned) {
                                        if (isPersian) "برداشتن پین" else "Unpin message"
                                    } else {
                                        if (isPersian) "پین کردن پیام" else "Pin message"
                                    },
                                    fontFamily = AppFontFamily
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = null,
                                    tint = if (msg.isPinned) VoidemWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier.testTag("chat_msg_pin_${msg.id}"),
                            onClick = {
                                isMoreMenuExpanded = false
                                viewModel.togglePinConsoleMessage(msg.id)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isPersian) "ذخیره در خزانه دانش" else "Save to Vault",
                                    fontFamily = AppFontFamily
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = null,
                                    tint = VoidemSuccess
                                )
                            },
                            modifier = Modifier.testTag("chat_msg_vault_${msg.id}"),
                            onClick = {
                                isMoreMenuExpanded = false
                                viewModel.saveConsoleMessageToObsidianVault(msg)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isPersian) "ارسال به میزگرد" else "Send to Roundtable",
                                    fontFamily = AppFontFamily
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    tint = VoidemSecondaryAccent
                                )
                            },
                            modifier = Modifier.testTag("chat_msg_roundtable_${msg.id}"),
                            onClick = {
                                isMoreMenuExpanded = false
                                viewModel.launchRoundtableWithTopic(msg.content)
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isPersian) "اشتراک‌گذاری" else "Share message",
                                    fontFamily = AppFontFamily
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = VoidemPrimaryAccent
                                )
                            },
                            modifier = Modifier.testTag("chat_msg_share_${msg.id}"),
                            onClick = {
                                isMoreMenuExpanded = false
                                viewModel.shareTextToSystemApps(
                                    context = context,
                                    title = msg.sender,
                                    content = msg.content
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
