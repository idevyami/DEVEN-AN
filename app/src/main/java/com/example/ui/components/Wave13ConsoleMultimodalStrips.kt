package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.ContinuousVoiceLoopState
import com.example.models.ContinuousVoicePhase
import com.example.models.PendingConsoleImage
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Displays the live thumbnail preview of a photo/screenshot selected via Android Photo Picker
 * before sending it to live Gemini 4 multimodal streaming in Nexus Console.
 */
@Composable
fun ConsolePendingPhotoPreviewStrip(
    pendingImage: PendingConsoleImage?,
    isPersian: Boolean,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = pendingImage != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        if (pendingImage != null) {
            val imageBitmap = remember(pendingImage.bitmap) { pendingImage.bitmap.asImageBitmap() }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("console_pending_image_preview")
            ) {
                Row(
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = if (isPersian) "پیش‌نمایش تصویر پیوست‌شده" else "Attached image preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pendingImage.label,
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPersian) {
                                "آماده تحلیل زنده Gemini 4 • ${pendingImage.widthPx}×${pendingImage.heightPx} (${pendingImage.estimatedKb}KB)"
                            } else {
                                "Ready for Live Gemini 4 Vision • ${pendingImage.widthPx}x${pendingImage.heightPx} (${pendingImage.estimatedKb}KB)"
                            },
                            color = VoidemNeonCyan,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("console_clear_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "حذف تصویر پیوست‌شده" else "Remove attached image",
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Displays the live phase banner for hands-free continuous voice conversation:
 * LISTENING -> THINKING (Gemini 4) -> SPEAKING (TTS) -> LISTENING.
 */
@Composable
fun ConsoleContinuousVoiceLoopStrip(
    voiceState: ContinuousVoiceLoopState,
    isPersian: Boolean,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = voiceState.isActive || !voiceState.errorMessage.isNullOrBlank()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        val accent = when {
            !voiceState.isActive && !voiceState.errorMessage.isNullOrBlank() -> VoidemWarning
            voiceState.phase == ContinuousVoicePhase.LISTENING -> VoidemNeonCyan
            voiceState.phase == ContinuousVoicePhase.THINKING -> VoidemPrimaryAccent
            voiceState.phase == ContinuousVoicePhase.SPEAKING -> VoidemSuccess
            else -> VoidemPrimaryAccent
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.48f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .testTag("console_continuous_voice_strip")
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (voiceState.phase == ContinuousVoicePhase.THINKING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    Icon(
                        imageVector = when (voiceState.phase) {
                            ContinuousVoicePhase.LISTENING -> Icons.Default.Mic
                            ContinuousVoicePhase.SPEAKING -> Icons.AutoMirrored.Filled.VolumeUp
                            else -> Icons.Default.GraphicEq
                        },
                        contentDescription = if (isPersian) "وضعیت مکالمه صوتی پیوسته" else "Continuous voice loop status",
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (voiceState.isActive) {
                                if (isPersian) voiceState.phase.titleFa else voiceState.phase.titleEn
                            } else {
                                if (isPersian) "مکالمه صوتی متوقف شد" else "Voice Loop Paused"
                            },
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (voiceState.turnsCompleted > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "• #${voiceState.turnsCompleted}",
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                    val subline = when {
                        !voiceState.errorMessage.isNullOrBlank() -> voiceState.errorMessage
                        voiceState.partialTranscript.isNotBlank() -> voiceState.partialTranscript
                        voiceState.lastHeardTranscript.isNotBlank() -> voiceState.lastHeardTranscript
                        else -> if (isPersian) "مکالمه رفت‌وبرگشتی زنده (${voiceState.localeTag})" else "Hands-free live loop (${voiceState.localeTag})"
                    }
                    Text(
                        text = subline,
                        color = VoidemPrimaryText,
                        fontSize = 10.5.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidemDanger.copy(alpha = 0.16f))
                        .testTag("stop_continuous_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = if (isPersian) "توقف مکالمه صوتی" else "Stop continuous voice loop",
                        tint = VoidemDanger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
