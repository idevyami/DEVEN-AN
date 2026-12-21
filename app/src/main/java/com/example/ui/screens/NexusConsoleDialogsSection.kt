package com.example.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppFontFamily

/**
 * Extracted from NexusConsoleScreen.kt (Wave 22 modularization & M3 token pass).
 * Houses the Rename Chat Thread and Edit & Resend Message dialogs using Material 3 tokens.
 */
@Composable
internal fun NexusConsoleDialogsSection(
    editingThreadId: String?,
    editThreadTitle: String,
    onEditThreadTitleChange: (String) -> Unit,
    onDismissRenameThread: () -> Unit,
    onSaveRenameThread: (threadId: String, newTitle: String) -> Unit,
    editingMessageId: String?,
    editingMessageText: String,
    onEditingMessageTextChange: (String) -> Unit,
    onDismissEditMessage: () -> Unit,
    onConfirmEditMessage: (messageId: String, newContent: String) -> Unit,
    isPersian: Boolean
) {
    val colors = MaterialTheme.colorScheme

    if (editingThreadId != null) {
        AlertDialog(
            onDismissRequest = onDismissRenameThread,
            containerColor = colors.surfaceContainerHigh,
            title = {
                Text(
                    text = if (isPersian) "تغییر نام رشته گفتگو" else "Rename Chat Thread",
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            },
            text = {
                OutlinedTextField(
                    value = editThreadTitle,
                    onValueChange = onEditThreadTitleChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_chat_thread_input"),
                    label = {
                        Text(
                            text = if (isPersian) "عنوان رشته" else "Thread Title",
                            fontFamily = AppFontFamily
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editThreadTitle.isNotBlank()) {
                            onSaveRenameThread(editingThreadId, editThreadTitle)
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("rename_chat_thread_save")
                ) {
                    Text(if (isPersian) "ذخیره" else "Save", fontFamily = AppFontFamily)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissRenameThread,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (isPersian) "انصراف" else "Cancel",
                        color = colors.onSurfaceVariant,
                        fontFamily = AppFontFamily
                    )
                }
            }
        )
    }

    if (editingMessageId != null) {
        AlertDialog(
            onDismissRequest = onDismissEditMessage,
            containerColor = colors.surfaceContainerHigh,
            title = {
                Text(
                    text = if (isPersian) "ویرایش پیام و دریافت پاسخ تازه" else "Edit & Resend Message",
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            },
            text = {
                OutlinedTextField(
                    value = editingMessageText,
                    onValueChange = onEditingMessageTextChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_console_message_input"),
                    label = {
                        Text(
                            text = if (isPersian) "متن پیام" else "Prompt text",
                            fontFamily = AppFontFamily
                        )
                    },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editingMessageText.isNotBlank()) {
                            onConfirmEditMessage(editingMessageId, editingMessageText)
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_console_message_confirm")
                ) {
                    Text(if (isPersian) "ارسال مجدد" else "Resend", fontFamily = AppFontFamily)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissEditMessage,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (isPersian) "انصراف" else "Cancel",
                        color = colors.onSurfaceVariant,
                        fontFamily = AppFontFamily
                    )
                }
            }
        )
    }
}
