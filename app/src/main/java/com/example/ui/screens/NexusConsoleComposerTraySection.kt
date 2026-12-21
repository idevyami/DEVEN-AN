package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.CommandDispatchRoute
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Modularized expandable "+" Composer Tools Tray extracted from [NexusConsoleScreen].
 */
@Composable
internal fun NexusConsoleComposerToolsTray(
    visible: Boolean,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    isTtsSpeaking: Boolean,
    hasPendingDocument: Boolean,
    hasPendingAudio: Boolean,
    isAudioRecording: Boolean,
    isAiImageStudioExpanded: Boolean,
    activeCommandRoute: CommandDispatchRoute,
    quickDirectives: List<String>,
    onAttachPhoto: () -> Unit,
    onToggleReadAloud: () -> Unit,
    onAttachDocument: () -> Unit,
    onToggleImageStudio: () -> Unit,
    onToggleVoiceMemo: () -> Unit,
    onAttachAudio: () -> Unit,
    onSelectCommandRoute: (CommandDispatchRoute) -> Unit,
    onSelectQuickDirective: (String) -> Unit,
    onOpenLiveCamera: () -> Unit = {}
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("central_command_dispatch_router_panel"),
            shape = RoundedCornerShape(18.dp),
            color = VoidemSurface,
            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("multimodal_voice_command_bar"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAttachPhoto() }
                            .testTag("visual_media_attach_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = if (isPersian) "پیوست تصویر" else "Attach Photo",
                                tint = VoidemSecondaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "پیوست تصویر" else "Attach Photo",
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleReadAloud() }
                            .testTag("tts_read_aloud_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isTtsSpeaking) VoidemSuccess.copy(alpha = 0.16f) else VoidemSurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isPersian) "قرائت صوتی" else "Read Aloud",
                                tint = if (isTtsSpeaking) VoidemSuccess else VoidemNeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isTtsSpeaking) {
                                    if (isPersian) "توقف قرائت" else "Stop Reading"
                                } else {
                                    if (isPersian) "قرائت پاسخ" else "Read Aloud"
                                },
                                color = if (isTtsSpeaking) VoidemSuccess else VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }

                // PDF / Code File Attachment & Live AI Image Studio shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAttachDocument() }
                            .testTag("console_attach_doc_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasPendingDocument) {
                            VoidemNeonCyan.copy(alpha = 0.16f)
                        } else {
                            VoidemSurfaceElevated
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = if (isPersian) "پیوست فایل PDF یا کد" else "Attach PDF or Code",
                                tint = VoidemNeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "پیوست PDF / کد" else "Attach PDF / Code",
                                color = VoidemPrimaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleImageStudio() }
                            .testTag("console_toggle_image_studio_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAiImageStudioExpanded) {
                            VoidemSecondaryAccent.copy(alpha = 0.18f)
                        } else {
                            VoidemSurfaceElevated
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brush,
                                contentDescription = if (isPersian) "استودیو تصویر هوشمند" else "AI Image Studio",
                                tint = VoidemSecondaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) "تولید تصویر AI" else "AI Image Studio",
                                color = VoidemPrimaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Voice Memo Recorder & Audio File Attachment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleVoiceMemo() }
                            .testTag("console_record_audio_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAudioRecording) VoidemDanger.copy(alpha = 0.2f) else VoidemSurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isAudioRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                                contentDescription = if (isPersian) "ضبط یادداشت صوتی جلسه" else "Record voice memo",
                                tint = VoidemDanger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isAudioRecording) {
                                    if (isPersian) "توقف ضبط" else "Stop Rec"
                                } else {
                                    if (isPersian) "ضبط جلسه" else "Voice Memo"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAttachAudio() }
                            .testTag("console_attach_audio_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasPendingAudio) VoidemWarning.copy(alpha = 0.18f) else VoidemSurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AudioFile,
                                contentDescription = if (isPersian) "پیوست فایل صوتی" else "Attach audio file",
                                tint = VoidemWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isPersian) "پیوست صوت" else "Attach Audio",
                                color = VoidemPrimaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Wave 18: Live CameraX Vision Multimodal Button
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenLiveCamera() }
                        .testTag("console_live_camera_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemNeonCyan.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, VoidemNeonCyan.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = if (isPersian) "دوربین زنده و دید مهندسی" else "Live Camera Vision",
                            tint = VoidemNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPersian) "دوربین زنده و تحلیل تصویری Gemini 4" else "Live Camera Vision (Gemini 4)",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                // Wave 18: Live CameraX Vision Multimodal Button
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenLiveCamera() }
                        .testTag("console_live_camera_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemNeonCyan.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, VoidemNeonCyan.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = if (isPersian) "دوربین زنده و دید مهندسی" else "Live Camera Vision",
                            tint = VoidemNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPersian) "دوربین زنده و تحلیل تصویری Gemini 4" else "Live Camera Vision (Gemini 4)",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                Text(
                    text = if (isPersian) "روش پاسخ‌دهی:" else "Response Mode:",
                    color = VoidemSecondaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CommandDispatchRoute.entries, key = { it.name }) { route ->
                        val selected = activeCommandRoute == route
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .clickable { onSelectCommandRoute(route) }
                                .testTag("cmd_route_chip_${route.name.lowercase()}"),
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) VoidemPrimaryAccent.copy(alpha = 0.18f) else VoidemSurfaceElevated
                        ) {
                            Text(
                                text = if (isPersian) route.titleFa else route.titleEn,
                                color = if (selected) VoidemPrimaryAccent else VoidemPrimaryText,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickDirectives, key = { it }) { preset ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .clickable { onSelectQuickDirective(preset) },
                            shape = RoundedCornerShape(11.dp),
                            color = VoidemSurfaceElevated
                        ) {
                            Text(
                                text = preset,
                                color = VoidemSecondaryText,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
