package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.PendingConsoleAudio
import com.example.models.PendingConsoleDocument
import com.example.models.PendingConsoleImage
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated

/**
 * Single-row pill composer bar extracted from NexusConsoleScreen.
 */
@Composable
internal fun NexusConsoleComposerBarSection(
    commandInput: String,
    onCommandInputChange: (String) -> Unit,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    isComposerToolsExpanded: Boolean,
    isWebSearchEnabled: Boolean,
    isContinuousVoiceActive: Boolean,
    isConsoleStreaming: Boolean,
    pendingConsoleImage: PendingConsoleImage?,
    pendingConsoleDocument: PendingConsoleDocument?,
    pendingConsoleAudio: PendingConsoleAudio?,
    onToggleComposerTools: () -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleContinuousVoice: () -> Unit,
    onLaunchVoiceStt: () -> Unit,
    onCancelStream: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onToggleComposerTools,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isComposerToolsExpanded) VoidemPrimaryAccent.copy(alpha = 0.16f)
                        else VoidemSurfaceElevated
                    )
                    .testTag("composer_tools_toggle_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (isPersian) "ابزارها و حالت پاسخ" else "Tools & Modes",
                    tint = if (isComposerToolsExpanded) VoidemPrimaryAccent else VoidemPrimaryText,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onToggleWebSearch,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isWebSearchEnabled) VoidemSecondaryAccent.copy(alpha = 0.2f)
                        else Color.Transparent
                    )
                    .testTag("console_web_search_toggle")
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = if (isPersian) "جستجوی زنده وب با Gemini" else "Toggle live web search",
                    tint = if (isWebSearchEnabled) VoidemSecondaryAccent else VoidemSecondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (commandInput.isEmpty()) {
                    Text(
                        text = when {
                            pendingConsoleAudio != null && isPersian -> "دستور تحلیل صوت ${pendingConsoleAudio.displayName}..."
                            pendingConsoleAudio != null -> "Analyze ${pendingConsoleAudio.displayName}..."
                            pendingConsoleDocument != null && isPersian -> "سوال درباره فایل ${pendingConsoleDocument.fileName}..."
                            pendingConsoleDocument != null -> "Ask about ${pendingConsoleDocument.fileName}..."
                            pendingConsoleImage != null && isPersian -> "سوال درباره تصویر (یا ارسال مستقیم)..."
                            pendingConsoleImage != null -> "Ask about this photo (or send)..."
                            isWebSearchEnabled && isPersian -> "جستجوی زنده وب با Gemini 4..."
                            isWebSearchEnabled -> "Search the live web with Gemini 4..."
                            isPersian -> "پیام به Gemini 4 یا /web..."
                            else -> "Ask Gemini 4 or /web..."
                        },
                        color = VoidemMutedText,
                        fontSize = 13.5.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = commandInput,
                    onValueChange = onCommandInputChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("console_command_input"),
                    textStyle = TextStyle(
                        color = VoidemPrimaryText,
                        fontSize = 14.sp,
                        fontFamily = AppFontFamily
                    ),
                    cursorBrush = SolidColor(VoidemPrimaryAccent),
                    maxLines = 3
                )
            }

            IconButton(
                onClick = onToggleContinuousVoice,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isContinuousVoiceActive) VoidemNeonCyan.copy(alpha = 0.2f)
                        else Color.Transparent
                    )
                    .testTag("console_live_voice_loop_button")
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = if (isPersian) "مکالمه صوتی رفت‌وبرگشتی پیوسته" else "Continuous live voice loop",
                    tint = if (isContinuousVoiceActive) VoidemNeonCyan else VoidemSecondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onLaunchVoiceStt,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_stt_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = if (isPersian) "فرمان صوتی" else "Voice Input",
                    tint = VoidemSecondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (isConsoleStreaming) {
                IconButton(
                    onClick = onCancelStream,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VoidemDanger)
                        .testTag("console_stop_stream_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = if (isPersian) "توقف دریافت پاسخ" else "Stop streaming",
                        tint = VoidemOnAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onSend,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VoidemPrimaryAccent)
                        .testTag("console_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = if (isPersian) "ارسال" else "Send",
                        tint = VoidemOnAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
